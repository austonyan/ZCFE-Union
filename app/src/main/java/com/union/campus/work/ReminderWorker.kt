package com.union.campus.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.union.campus.data.repo.ElectricRepository
import com.union.campus.data.store.CacheTtl
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.ElectricStats
import com.union.campus.domain.LowElectricMode
import com.union.campus.domain.LowElectricReminder
import com.union.campus.domain.LowElectricSettings
import com.union.campus.widget.UnionWidgetRefreshWorker
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * 低电费每日检查（默认 20:00 前后触发）：低于阈值时发系统通知。
 * 后台提醒受系统限制（power.md §4.4.2），不保证准时。
 */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val settings = ServiceLocator.settings
        val remindEnabled = settings.remindEnabled.first()
        val lowElectricOn = settings.remindLowElectric.first()
        if (!remindEnabled || !lowElectricOn) return Result.success()

        val electric = ServiceLocator.electricRepository
        if (!electric.isBound()) return Result.success()

        return try {
            checkLowElectric(
                electric, settings.lowElectricSettings.first(),
                onBalanceUpdated = { UnionWidgetRefreshWorker.requestRefresh(applicationContext) },
            ) { title, text, deepLink ->
                UnionNotifications.notify(
                    context = applicationContext,
                    id = 2001,
                    title = title,
                    text = text,
                    deepLink = deepLink,
                )
            }
            Result.success()
        } catch (_: Exception) {
            Result.success() // 后台检查失败不打扰
        }
    }

    companion object {
        /** 每日一次；尽量落在 20:00 前后（WorkManager 不保证准时）。 */
        fun schedule(context: Context) {
            val now = Calendar.getInstance()
            val target = now.clone() as Calendar
            target.set(Calendar.HOUR_OF_DAY, 20)
            target.set(Calendar.MINUTE, 0)
            if (target.before(now)) target.add(Calendar.DAY_OF_YEAR, 1)
            val delay = target.timeInMillis - now.timeInMillis
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "union_daily_reminders",
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}

/** 每日检查与 Android 通知投递分开，余额请求途中可能发生切房或换账号。 */
internal suspend fun checkLowElectric(
    electric: ElectricRepository,
    settings: LowElectricSettings,
    onBalanceUpdated: () -> Unit,
    notify: (title: String, text: String, deepLink: String) -> Unit,
) {
    val identity = electric.verifiedIdentityKey() ?: return
    val room = electric.resolveRoom() ?: return
    val balance = electric.balance(room.roomVerify, forceRefresh = settings.mode == LowElectricMode.DAYS) ?: return
    onBalanceUpdated()
    if (electric.verifiedIdentityKey() != identity || electric.cachedRoom()?.roomVerify != room.roomVerify) return
    val reminder = ElectricStats.lowElectricReminder(
        room.roomVerify, balance, settings, System.currentTimeMillis(), CacheTtl.ELECTRIC_BALANCE,
    ) ?: return
    val text = when (reminder) {
        is LowElectricReminder.Days -> "${room.fullName} · ${reminder.cutoff}，建议充值"
        is LowElectricReminder.Kwh -> "${room.fullName} 剩余 ${balance.kwh} 度，建议充值"
    }
    notify(reminder.title, text, "electric")
}
