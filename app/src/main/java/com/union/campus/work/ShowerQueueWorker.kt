package com.union.campus.work

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.Operation
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.await
import androidx.work.workDataOf
import com.union.campus.core.AppError
import com.union.campus.data.repo.isShowerQueueFront
import com.union.campus.data.repo.isShowerQueueTurn
import com.union.campus.data.repo.shouldNotifyShowerTurn
import com.union.campus.data.repo.showerIdleCount
import com.union.campus.data.repo.showerQueueAtArea
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.ShowerArea
import com.union.campus.domain.ShowerDevice
import com.union.campus.domain.ShowerQueue
import com.union.campus.navigation.Screen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * 只在本机成功加入时启动。一次性任务的延迟是下限，Doze 等可能使整轮错过叫号。
 * 系统通知权限暂时不可用只推迟投递、不终止轮询链；瞬时读取失败在窗口内重试，
 * 只有会话失效、开关/区域/账号变化、服务端退队、已预约/洗浴中或窗口到期才终止。
 */
class ShowerQueueWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        val key = inputData.getString(KEY_JOIN) ?: return Result.failure()
        if (key != activeJoin(context)) return Result.success()
        val watch = ShowerQueueWatch(
            session = inputData.getString(KEY_SESSION).orEmpty(),
            campus = inputData.getString(KEY_CAMPUS).orEmpty(),
            area = inputData.getString(KEY_AREA).orEmpty(),
            joinedAt = inputData.getLong(KEY_JOINED_AT, 0L),
        )
        val repo = ServiceLocator.showerRepository
        val settings = ServiceLocator.settings
        val outcome = pollShowerQueue(
            watch = watch,
            current = {
                ShowerQueueContext(
                    enabled = settings.remindEnabled.first(),
                    remindQueue = settings.remindShowerQueue.first(),
                    campus = settings.lastShowerOrgArea.first(),
                    area = settings.lastShowerAreaId.first(),
                    areaName = settings.lastShowerArea.first(),
                    session = repo.queueSessionKey(),
                    occupied = repo.reservation.value != null || repo.activeSession.value != null,
                    active = !isStopped && key == activeJoin(context),
                    canPost = UnionNotifications.canPost(context),
                )
            },
            queue = repo::myQueue,
            devices = { repo.devices(watch.area, forceRefresh = true) },
            area = {
                repo.areasWithState(watch.campus, forceRefresh = true).firstOrNull { it.id == watch.area }
            },
            occupied = repo::hasDeviceForQueue,
        )
        currentCoroutineContext().ensureActive()
        // 与新加入、主动取消互斥。旧任务既不能投递，也不能把下一轮接到新队列上。
        var next: Operation? = null
        synchronized(Companion) {
            if (isStopped) return Result.success()
            finishShowerQueuePoll(
                key, activeJoin(context), outcome,
                reschedule = {
                    // KEEP 会被正在执行的自己挡住，REPLACE 会取消自己。APPEND 等本轮成功后再计时。
                    next = WorkManager.getInstance(context).enqueueUniqueWork(
                        NAME, ExistingWorkPolicy.APPEND, request(inputData),
                    )
                },
                consume = {
                    // ktx edit 不返回 commit 结果：先同步落盘并截住返回值作「只发一次」门槛，
                    // 随后的 apply 重写同一状态，无副作用。
                    var committed = false
                    prefs(context).edit {
                        remove(KEY_JOIN)
                        committed = commit()
                    }
                    committed
                },
                notify = {
                    if (isStopped || !watch.inWindow(System.currentTimeMillis()) || repo.queueSessionKey() != watch.session ||
                        !UnionNotifications.canPost(context)
                    ) {
                        return@finishShowerQueuePoll
                    }
                    UnionNotifications.notify(
                        context = context,
                        id = NOTIFICATION_ID,
                        title = "洗浴排队已到号",
                        text = "点击查看当前排队状态，及时预约空闲设备。",
                        deepLink = Screen.Shower.route,
                        urgent = true,
                    )
                },
            )
        }
        next?.await()
        val output = workDataOf("outcome" to outcome.name)
        return when (outcome) {
            // ReadFailed 已在窗口内重排下一轮；只有会话失效才以失败终止、不再续排。
            ShowerQueueOutcome.AuthFailed -> Result.failure(output)
            else -> Result.success(output)
        }
    }

    companion object {
        private const val NAME = "union_shower_queue"
        private const val NOTIFICATION_ID = 2002
        private const val KEY_JOIN = "join"
        private const val KEY_SESSION = "session"
        private const val KEY_CAMPUS = "campus"
        private const val KEY_AREA = "area"
        private const val KEY_JOINED_AT = "joined_at"

        private fun prefs(context: Context) = context.getSharedPreferences("${NAME}_state", Context.MODE_PRIVATE)

        internal fun activeJoin(context: Context): String? = prefs(context).getString(KEY_JOIN, null)

        private fun request(data: Data) = OneTimeWorkRequestBuilder<ShowerQueueWorker>()
            .setInitialDelay(QUEUE_INTERVAL_MS, TimeUnit.MILLISECONDS)
            .setInputData(data)
            .build()

        @Synchronized
        internal fun start(context: Context, watch: ShowerQueueWatch) {
            val key = UUID.randomUUID().toString()
            val data = workDataOf(
                KEY_JOIN to key,
                KEY_SESSION to watch.session,
                KEY_CAMPUS to watch.campus,
                KEY_AREA to watch.area,
                KEY_JOINED_AT to watch.joinedAt,
            )
            prefs(context).edit { putString(KEY_JOIN, key) }
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
            WorkManager.getInstance(context).enqueueUniqueWork(NAME, ExistingWorkPolicy.REPLACE, request(data))
        }

        @Synchronized
        internal fun stop(context: Context, expected: String? = null) {
            val key = activeJoin(context)
            if (expected != null && key != expected) return
            if (key != null) {
                prefs(context).edit { remove(KEY_JOIN) }
                WorkManager.getInstance(context).cancelUniqueWork(NAME)
            }
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
        }
    }
}

private const val QUEUE_INTERVAL_MS = 60_000L

/** getMyQueueInfo 没有约定叫号截止时间。服务端退队立即停，另从加入起限时两小时，绝不按预估等待时间续期。 */
internal data class ShowerQueueWatch(
    val session: String,
    val campus: String,
    val area: String,
    val joinedAt: Long,
) {
    fun inWindow(now: Long) = joinedAt > 0 && now >= joinedAt && now - joinedAt < 120 * QUEUE_INTERVAL_MS
}

internal data class ShowerQueueContext(
    val enabled: Boolean,
    val remindQueue: Boolean,
    val campus: String,
    val area: String,
    val areaName: String,
    val session: String?,
    val occupied: Boolean,
    val active: Boolean,
    /** 系统通知此刻能否投递；不可用时只推迟到号投递，不终止轮询。 */
    val canPost: Boolean,
)

internal enum class ShowerQueueOutcome { Wait, Notify, Stop, AuthFailed, ReadFailed }

/**
 * 调用方持有调度锁。每次加入只保留一个有效编号：
 * Wait/ReadFailed 续排下一轮；Notify 先持久化消费再投递（只发一次）；
 * Stop/AuthFailed 是终止结果，同样消费编号，避免残留失效的「活动加入」误导前台对账。
 */
internal fun finishShowerQueuePoll(
    key: String,
    activeJoin: String?,
    outcome: ShowerQueueOutcome,
    reschedule: () -> Unit,
    consume: () -> Boolean,
    notify: () -> Unit,
) {
    if (key != activeJoin) return
    when (outcome) {
        ShowerQueueOutcome.Wait, ShowerQueueOutcome.ReadFailed -> reschedule()
        ShowerQueueOutcome.Notify -> if (consume()) notify()
        ShowerQueueOutcome.Stop, ShowerQueueOutcome.AuthFailed -> consume()
    }
}

/** 只读一轮。未到队首只查本人队列，可能叫号时才查实时空闲数、本人设备和最终的排队状态。 */
internal suspend fun pollShowerQueue(
    watch: ShowerQueueWatch,
    current: suspend () -> ShowerQueueContext,
    queue: suspend () -> ShowerQueue?,
    devices: suspend () -> List<ShowerDevice>,
    area: suspend () -> ShowerArea?,
    occupied: suspend () -> Boolean,
    now: () -> Long = System::currentTimeMillis,
): ShowerQueueOutcome {
    fun invalid(state: ShowerQueueContext): ShowerQueueOutcome? = when {
        !state.active || !state.enabled || !state.remindQueue || state.occupied -> ShowerQueueOutcome.Stop
        state.session.isNullOrBlank() -> ShowerQueueOutcome.AuthFailed
        watch.session != state.session || watch.campus != state.campus || watch.area != state.area -> ShowerQueueOutcome.Stop
        !watch.inWindow(now()) -> ShowerQueueOutcome.Stop
        else -> null
    }
    try {
        if (!watch.inWindow(now()) || watch.campus.isBlank() || watch.area.isBlank()) return ShowerQueueOutcome.Stop
        val before = current()
        invalid(before)?.let { return it }
        val initial = showerQueueAtArea(queue(), watch.area, before.areaName) ?: return ShowerQueueOutcome.Stop
        // 每次只在上次响应回来后才决定是否继续，防止用已切换的账号继续读取旧区域。
        val idle = if (isShowerQueueFront(initial)) {
            invalid(current())?.let { return it }
            val list = devices()
            val fallback = if (list.isEmpty()) {
                invalid(current())?.let { return it }
                area() ?: return ShowerQueueOutcome.ReadFailed
            } else null
            showerIdleCount(list, fallback)
        } else 0
        val latest = if (isShowerQueueTurn(initial, idle)) {
            invalid(current())?.let { return it }
            if (occupied()) return ShowerQueueOutcome.Stop
            invalid(current())?.let { return it }
            showerQueueAtArea(queue(), watch.area, before.areaName) ?: return ShowerQueueOutcome.Stop
        } else initial
        val after = current()
        invalid(after)?.let { return it }
        return when {
            // 系统权限只是投递关卡：到号但此刻发不出时继续轮询，窗口内恢复授权仍可投递。
            after.canPost &&
                shouldNotifyShowerTurn(after.enabled, after.remindQueue, isShowerQueueTurn(latest, idle), after.occupied) ->
                ShowerQueueOutcome.Notify
            watch.inWindow(now() + QUEUE_INTERVAL_MS) -> ShowerQueueOutcome.Wait
            else -> ShowerQueueOutcome.Stop
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: AppError.AuthExpired) {
        return ShowerQueueOutcome.AuthFailed
    } catch (_: AppError.BadCredentials) {
        return ShowerQueueOutcome.AuthFailed
    } catch (_: Exception) {
        return ShowerQueueOutcome.ReadFailed
    }
}
