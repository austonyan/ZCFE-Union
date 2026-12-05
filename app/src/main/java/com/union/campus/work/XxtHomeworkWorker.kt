package com.union.campus.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.HomeworkReminder
import com.union.campus.domain.XxtHomeworkRules
import com.union.campus.widget.UnionWidgetRefreshWorker
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * 学习通作业后台同步：每 2 小时串行拉一次，按 24h / 6h / 1h 分档提醒。
 *
 * 与低电费 Worker 一样遵守系统后台限制：不保证准时，系统省电时会顺延。
 * 读接口缓存优先：无绑定或提醒关闭时直接返回，不产生任何网络请求。
 */
class XxtHomeworkWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val settings = ServiceLocator.settings
        if (!settings.remindEnabled.first() || !settings.remindXxtHomework.first()) {
            return Result.success()
        }
        val repo = ServiceLocator.xxtRepository
        if (!repo.isBound()) return Result.success()

        val snapshot = try {
            repo.sync()
        } catch (_: Exception) {
            return Result.success() // 后台失败不打扰，等下一轮
        }
        // 作业缓存刚更新：桌面小组件的待办区块跟着重建（内部去重，无实例时 no-op）。
        UnionWidgetRefreshWorker.requestRefresh(applicationContext)
        if (snapshot.items.isEmpty()) return Result.success()

        val now = System.currentTimeMillis()
        val sent = repo.journal().keys.toMutableSet()
        val noticesOn = settings.remindXxtNotice.first()
        val reminders = buildList {
            addAll(XxtHomeworkRules.newHomeworkReminders(snapshot.pending, now, sent))
            addAll(XxtHomeworkRules.dueReminders(snapshot.pending, now, alreadySent = sent))
            if (noticesOn) addAll(XxtHomeworkRules.newNoticeReminders(snapshot.unreadNotices, sent))
        }
        if (reminders.isEmpty()) return Result.success()

        val delivered = mutableListOf<Pair<String, String>>()
        reminders.forEach { reminder ->
            if (notify(reminder)) delivered += reminder.key to reminder.tag
        }
        repo.markReminded(delivered)
        return Result.success()
    }

    private fun notify(reminder: HomeworkReminder): Boolean =
        XxtNotifications.notify(applicationContext, reminder)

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
