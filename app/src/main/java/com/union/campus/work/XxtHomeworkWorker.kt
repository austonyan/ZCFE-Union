package com.union.campus.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.union.campus.data.repo.XxtRepository
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.HomeworkReminder
import com.union.campus.domain.XxtHomeworkRules
import com.union.campus.widget.UnionWidgetRefreshWorker
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/**
 * 学习通后台同步：每 2 小时按开关串行拉作业和通知，作业按 24h / 6h / 1h 分档提醒。
 *
 * 与低电费 Worker 一样遵守系统后台限制：不保证准时，系统省电时会顺延。
 * 读接口缓存优先：无绑定或提醒关闭时直接返回，不产生任何网络请求。
 */
class XxtHomeworkWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val homeworkUpdated = runXxtReminders(ServiceLocator.xxtRepository) {
            XxtNotifications.notify(applicationContext, it)
        }
        if (homeworkUpdated) UnionWidgetRefreshWorker.requestRefresh(applicationContext)
        return Result.success()
    }

    companion object {
        private const val UNIQUE_NAME = "union_xxt_homework"

        /** 每 2 小时一次；WorkManager 不保证准时，系统省电时会顺延。 */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<XxtHomeworkWorker>(2, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}

/** 返回作业缓存是否更新，供现有待办刷新链使用。系统未放行的条目不记为已送达。 */
internal suspend fun runXxtReminders(repo: XxtRepository, notify: (HomeworkReminder) -> Boolean): Boolean {
    val result = try {
        repo.syncForReminders() ?: return false
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        return false // 登录或网络失败，等下一轮
    }
    val reminders = XxtHomeworkRules.reminders(
        result.snapshot, result.fresh, System.currentTimeMillis(), repo.journal().keys,
    )
    val delivered = reminders.filter(notify).map { it.key to it.tag }
    repo.markReminded(delivered, result.snapshot)
    return result.fresh.homework
}
