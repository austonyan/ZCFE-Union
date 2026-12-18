package com.union.campus.work

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 常驻边界/刷新闹钟接收器：只做转发到 [ClassLiveScheduler] 的对账，
 * 接收器返回后进程可能被回收，所以用 goAsync + 协程把本次对账跑完；
 * 对账链的下一次重排在调度层内部完成，不依赖接收器存活。
 */
class ClassLiveAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in KNOWN_ACTIONS) return
        val app = context.applicationContext
        val delivered = intent
        val pending = goAsync()
        RECEIVER_SCOPE.launch {
            try {
                ClassLiveScheduler.handleBoundary(app, delivered)
            } catch (_: Exception) {
                // 对账失败不吞重试：下一次刷新链/周期兜底会重排；接收器内不抛，避免系统重试风暴。
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val RECEIVER_SCOPE = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val KNOWN_ACTIONS = setOf(
            ClassLiveScheduler.ACTION_TRIGGER,
            ClassLiveScheduler.ACTION_START,
            ClassLiveScheduler.ACTION_STARTED_END,
            ClassLiveScheduler.ACTION_END,
            ClassLiveScheduler.ACTION_REFRESH,
        )
    }
}

/**
 * 开机完成 / 应用更新 / 时间变更：系统会清掉全部闹钟或使绝对时间失真，
 * 必须当场重排全部边界闹钟与刷新链。应用启动时的 Kick 周期不覆盖这些时点。
 */
class ClassLiveBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            -> Unit

            else -> return
        }
        val app = context.applicationContext
        val pending = goAsync()
        RECEIVER_SCOPE.launch {
            try {
                ClassLiveScheduler.reconcile(app)
            } catch (_: Exception) {
                // 同上：兜底周期会再对账一次。
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val RECEIVER_SCOPE = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
