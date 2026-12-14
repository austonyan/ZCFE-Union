package com.union.campus.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * 小组件刷新兜底：周期（默认 30 分钟）重跑一次 [TimetableWidget.provideGlance]、
 * [LifeWidget.provideGlance] 与 [TodoWidget.provideGlance]，从缓存重建三个组件。
 *
 * 小组件自身不联网，数据全靠 App 内同步写入缓存；这个 Worker 的价值是让「时间」保持新鲜——
 * 跨天、上下课时刻切换、系统清理后，桌面上的「下一节 / 还剩几节」不至于停留在旧状态。
 * App 内同步完成时也会顺手 [requestRefresh] 一次（去重合并，多来源同时更新只跑一轮）。
 *
 * 与 work/ 包其它 Worker 相同：WorkManager 周期任务不保证准时，Doze 下会顺延，可接受。
 */
class UnionWidgetRefreshWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // 无已放置实例时 updateAll 是 no-op，不白跑组合；三个组件各自重建，互不影响。
        TimetableWidget().updateAll(applicationContext)
        LifeWidget().updateAll(applicationContext)
        TodoWidget().updateAll(applicationContext)
        return Result.success()
    }

    companion object {
        private const val PERIODIC_NAME = "union_widget_refresh"
        private const val ONE_SHOT_NAME = "union_widget_refresh_once"

        /** 兜底周期 + 启动即刷一次（应用进程被拉起时保证小组件尽快对上缓存）。 */
        fun schedule(context: Context) {
            val wm = WorkManager.getInstance(context)
            val periodic = PeriodicWorkRequestBuilder<UnionWidgetRefreshWorker>(30, TimeUnit.MINUTES)
                .build()
            // UPDATE：调整周期时对已存在的排期也生效（对齐 ClassReminderWorker 的做法）。
            wm.enqueueUniquePeriodicWork(PERIODIC_NAME, ExistingPeriodicWorkPolicy.UPDATE, periodic)

            val kick = OneTimeWorkRequestBuilder<UnionWidgetRefreshWorker>().build()
            wm.enqueueUniqueWork("$ONE_SHOT_NAME.kick", ExistingWorkPolicy.REPLACE, kick)
        }

        /**
         * App 内某块缓存刚更新完，请小组件重建一次。
         * 用 REPLACE 去重：今天页刷新 + 学习通 Worker + 低电费 Worker 挤在一起时只跑一轮。
         */
        fun requestRefresh(context: Context) {
            val request = OneTimeWorkRequestBuilder<UnionWidgetRefreshWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                ONE_SHOT_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }
}
