package com.union.campus.work

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * 唯一名周期排队：唯一名与已有工作策略都由调用点显式传，不在此设统一默认策略
 * （各 Worker 有 KEEP / UPDATE 之分，统一默认值会改变排期语义）。
 *
 * @param initialDelayMillis 首次执行的延迟（毫秒）；不传则按周期自然起步。
 *   低电费每日任务的「推到次日 20:00」由调用点先算好再传入。
 */
inline fun <reified W : ListenableWorker> enqueuePeriodic(
    context: Context,
    uniqueName: String,
    policy: ExistingPeriodicWorkPolicy,
    interval: Long,
    unit: TimeUnit,
    initialDelayMillis: Long? = null,
) {
    val builder = PeriodicWorkRequestBuilder<W>(interval, unit)
    if (initialDelayMillis != null) {
        builder.setInitialDelay(initialDelayMillis, TimeUnit.MILLISECONDS)
    }
    WorkManager.getInstance(context).enqueueUniquePeriodicWork(uniqueName, policy, builder.build())
}

/**
 * 唯一名一次性排队（多为周期任务启动时的 kick 补跑一轮）：唯一名与策略同样由调用点显式传。
 *
 * 需要输入数据、初始延迟或 expedited 的任务经 [configure] 在 builder 上完成，
 * 例如上课提醒的 ClassReminderFireWorker；不需要时直接省略该参数。
 */
inline fun <reified W : ListenableWorker> enqueueOnce(
    context: Context,
    uniqueName: String,
    policy: ExistingWorkPolicy,
    configure: OneTimeWorkRequest.Builder.() -> Unit = {},
) {
    val builder = OneTimeWorkRequestBuilder<W>()
    builder.configure()
    WorkManager.getInstance(context).enqueueUniqueWork(uniqueName, policy, builder.build())
}
