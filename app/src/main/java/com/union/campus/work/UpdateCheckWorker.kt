package com.union.campus.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.union.campus.BuildConfig
import com.union.campus.data.remote.update.UpdateCheckDecision
import com.union.campus.data.remote.update.UpdateCheckResult
import com.union.campus.data.remote.update.UpdateChecker
import com.union.campus.data.remote.update.decideUpdateCheck
import com.union.campus.data.remote.update.normalizeUpdateIntervalHours
import com.union.campus.di.ServiceLocator
import com.union.campus.navigation.Screen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * 自动检查更新：按用户设置的间隔周期拉取 GitHub 最新 Release，发现新版本时发系统通知。
 *
 * 与手动检查共用 [UpdateChecker]；区别只在投递与去重：
 * - 关闭自动检查时直接结束，不产生网络请求；
 * - 已是最新 / 同一版本已通知过：只更新检查时间，不打扰用户；
 * - 新版本且未通知过：发通知，通知真正送达后才记「已通知版本」，未送达则下一轮重试；
 * - 通知未授权时不崩溃、静默跳过（自动检查仍照常运行）；
 * - 网络/解析失败按后台约定静默吞掉，等下一轮。
 *
 * 后台提醒受系统省电限制，不保证准时。
 */
class UpdateCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val settings = ServiceLocator.settings
        if (!settings.autoUpdateCheckEnabled.first()) return Result.success()

        return try {
            val result = UpdateChecker.check(BuildConfig.VERSION_NAME)
            val now = System.currentTimeMillis()
            when (val decision = decideUpdateCheck(result, settings.lastNotifiedUpdateVersion.first())) {
                is UpdateCheckDecision.UpToDate,
                is UpdateCheckDecision.AlreadyNotified -> {
                    settings.setLastUpdateCheckAt(now)
                }

                is UpdateCheckDecision.Notify -> {
                    // Notify 只可能来自 NewerAvailable，安全取出发布信息拼通知文案。
                    val release = (result as UpdateCheckResult.NewerAvailable).release
                    val delivered = UnionNotifications.notifyUpdate(
                        context = applicationContext,
                        id = UPDATE_NOTIFICATION_ID,
                        title = "发现新版本 v${release.version}",
                        text = "点击前往关于页检查并更新",
                        deepLink = Screen.About.route,
                    )
                    settings.setLastUpdateCheckAt(now)
                    // 只有真正送达才记「已通知版本」；被系统拦截时保持旧值，下一轮仍会重试。
                    if (delivered) settings.setLastNotifiedUpdateVersion(decision.version)
                }
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success() // 后台检查失败不打扰
        }
    }

    companion object {
        private const val UNIQUE_NAME = "union_update_check"
        private const val ONE_SHOT_NAME = "union_update_check_once"

        /** 更新通知的固定 id，与提醒类通知（2001–2004）错开。 */
        const val UPDATE_NOTIFICATION_ID = 2010

        /**
         * 应用启动时同步调度：开关打开时按当前间隔保底排一个周期任务（KEEP，不打断已有排期），
         * 关闭时取消。读设置失败不应影响启动，由 [com.union.campus.UnionApplication] 用 runCatching 兜住。
         */
        suspend fun ensureScheduled(context: Context) {
            val settings = ServiceLocator.settings
            if (settings.autoUpdateCheckEnabled.first()) {
                enqueuePeriodic<UpdateCheckWorker>(
                    context,
                    UNIQUE_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    normalizeUpdateIntervalHours(settings.autoUpdateCheckIntervalHours.first()).toLong(),
                    TimeUnit.HOURS,
                )
            } else {
                WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_NAME)
            }
        }

        /**
         * 设置变更后重排：开启时按新间隔 UPDATE 覆盖旧排期，关闭时取消。
         * 与 [ensureScheduled] 的区别只在策略——用户主动改设置时应当立即用新间隔生效。
         */
        suspend fun reschedule(context: Context) {
            val settings = ServiceLocator.settings
            if (settings.autoUpdateCheckEnabled.first()) {
                enqueuePeriodic<UpdateCheckWorker>(
                    context,
                    UNIQUE_NAME,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    normalizeUpdateIntervalHours(settings.autoUpdateCheckIntervalHours.first()).toLong(),
                    TimeUnit.HOURS,
                )
            } else {
                WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_NAME)
            }
        }

        /** 立即一次性检查（用户重新开启自动检查时触发）；同名 REPLACE，避免叠加多次。 */
        fun requestRun(context: Context) {
            enqueueOnce<UpdateCheckWorker>(context, ONE_SHOT_NAME, ExistingWorkPolicy.REPLACE)
        }
    }
}
