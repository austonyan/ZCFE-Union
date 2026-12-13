package com.union.campus

import com.union.campus.app.notificationDeepLinkTarget
import com.union.campus.core.AppError
import com.union.campus.data.repo.isShowerQueueTurn
import com.union.campus.data.repo.shouldNotifyShowerTurn
import com.union.campus.data.repo.showerIdleCount
import com.union.campus.data.repo.showerQueueAtArea
import com.union.campus.domain.ShowerArea
import com.union.campus.domain.ShowerDevice
import com.union.campus.domain.ShowerQueue
import com.union.campus.navigation.Screen
import com.union.campus.work.ShowerQueueContext
import com.union.campus.work.ShowerQueueOutcome
import com.union.campus.work.ShowerQueueWatch
import com.union.campus.work.finishShowerQueuePoll
import com.union.campus.work.pollShowerQueue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 复用 Worker 的单轮入口。请求、时间、有效加入编号和系统投递都在本地模拟。 */
class ShowerQueueWorkerTest {
    private val watch = ShowerQueueWatch("session-a", "campus", "875", joinedAt = 1_800_000_000_000L)
    private val front = ShowerQueue("875", "东区", position = 1, queueNum = 3, waitMinutes = 0)
    private val initial = ShowerQueueContext(
        enabled = true, remindQueue = true, campus = "campus", area = "875", areaName = "东区",
        session = "session-a", occupied = false, active = true, canPost = true,
    )
    private var state = initial
    private var now = watch.joinedAt + 60_000L
    private var requests = 0
    private var sent = 0
    private var scheduled = 0
    private var activeJoin: String? = "join-1"

    private suspend fun poll(
        queue: () -> ShowerQueue? = { front },
        idle: () -> Int? = { 1 },
        fallback: () -> ShowerArea? = { error("设备非空时不应查区域") },
        occupied: () -> Boolean = { false },
        key: String = "join-1",
    ) = pollShowerQueue(
        watch = watch,
        current = { state.copy(active = state.active && key == activeJoin) },
        queue = { requests++; queue() },
        devices = {
            val count = idle()
            if (count == null) emptyList() else List(count.coerceAtLeast(1)) {
                ShowerDevice("d$it", "$it", state = if (count == 0) 1 else 0)
            }
        },
        area = fallback,
        occupied = occupied,
        now = { now },
    ).also { outcome ->
        finishShowerQueuePoll(
            key, activeJoin, outcome,
            reschedule = { scheduled++ },
            consume = {
                activeJoin = null
                true
            },
            notify = { sent++ },
        )
    }

    @Test
    fun waitingUntilIdleThenOnlyOneNotificationPerJoin() = runBlocking {
        assertEquals(ShowerQueueOutcome.Wait, poll(queue = { front.copy(position = 3) }, idle = { error("不应查设备") }))
        assertEquals(ShowerQueueOutcome.Wait, poll(idle = { 0 }))
        assertEquals(ShowerQueueOutcome.Notify, poll())
        val calls = requests
        assertEquals(ShowerQueueOutcome.Stop, poll())
        assertEquals(calls, requests)
        assertEquals(1, sent)
        assertEquals(2, scheduled)
        activeJoin = "join-2"
        assertEquals(ShowerQueueOutcome.Stop, poll())
        assertEquals(ShowerQueueOutcome.Notify, poll(key = "join-2"))
        assertEquals(2, sent)
    }

    @Test
    fun expiredWindowMakesNoRequestsAndNeverRenews() = runBlocking {
        now = watch.joinedAt + 120 * 60_000L
        assertEquals(ShowerQueueOutcome.Stop, poll())
        assertEquals(0, requests)
        now -= 1
        activeJoin = "join-1"
        assertEquals(ShowerQueueOutcome.Stop, poll(idle = { 0 }))
        assertEquals(1, requests)
        assertEquals(0, sent)
    }

    @Test
    fun windowCanExpireDuringFinalRead() = runBlocking {
        assertEquals(ShowerQueueOutcome.Stop, poll(queue = {
            if (requests == 2) now = watch.joinedAt + 120 * 60_000L
            front
        }))
        assertEquals(2, requests)
        assertEquals(0, sent)
    }

    @Test
    fun disabledOrStaleJobsStopBeforeNetwork() = runBlocking {
        for (change in listOf(
            initial.copy(enabled = false), initial.copy(remindQueue = false), initial.copy(active = false),
            initial.copy(occupied = true), initial.copy(session = "session-b"),
            initial.copy(area = "876"), initial.copy(campus = "other"),
        )) {
            state = change
            activeJoin = "join-1"
            assertEquals(ShowerQueueOutcome.Stop, poll())
        }
        activeJoin = "join-1"
        state = initial.copy(session = null)
        assertEquals(ShowerQueueOutcome.AuthFailed, poll())
        assertEquals(0, requests)
        assertEquals(0, sent)
    }

    @Test
    fun bothSwitchesAndAccountAreRecheckedAfterRemoteReads() = runBlocking {
        for (change in listOf(
            initial.copy(enabled = false), initial.copy(remindQueue = false),
            initial.copy(session = "session-b"), initial.copy(area = "876"), initial.copy(occupied = true),
        )) {
            state = initial
            activeJoin = "join-1"
            val read = requests
            assertEquals(ShowerQueueOutcome.Stop, poll(queue = {
                if (requests == read + 2) state = change
                front
            }))
            assertEquals(read + 2, requests)
        }
        assertEquals(0, sent)
    }

    @Test
    fun cancelledDuringRequestAndOldRunCannotReplaceNewJoin() = runBlocking {
        assertEquals(ShowerQueueOutcome.Stop, poll(idle = { activeJoin = null; 1 }, occupied = { error("已退队") }))
        assertEquals(ShowerQueueOutcome.Stop, poll())
        activeJoin = "join-1"
        assertEquals(ShowerQueueOutcome.Stop, poll(occupied = { activeJoin = "join-2"; false }))
        assertEquals(2, requests)
        assertEquals("join-2", activeJoin)
        assertEquals(0, sent)
    }

    @Test
    fun noFurtherReadsAfterSwitchingAccountOrDisablingReminders() = runBlocking {
        assertEquals(ShowerQueueOutcome.Stop, poll(
            queue = { state = initial.copy(session = "session-b"); front },
            idle = { error("旧任务不应使用新账号读取设备") },
        ))
        activeJoin = "join-1"
        state = initial
        assertEquals(ShowerQueueOutcome.Stop, poll(
            idle = { state = initial.copy(remindQueue = false); null },
            fallback = { error("关闭提醒后不应再读取区域") },
        ))
        assertEquals(2, requests)
        assertEquals(0, scheduled)
        assertEquals(0, sent)
    }

    @Test
    fun staleResultsAndFailedPersistenceCannotPostOrContinue() {
        var writes = 0
        fun finish(active: String?, result: ShowerQueueOutcome) {
            finishShowerQueuePoll(
                "join-1", active, result,
                reschedule = { scheduled++ },
                consume = { writes++; false },
                notify = { sent++ },
            )
        }
        finish(null, ShowerQueueOutcome.Notify)
        finish("join-2", ShowerQueueOutcome.Notify)
        finish("join-2", ShowerQueueOutcome.Wait)
        assertEquals(0, writes)
        finish("join-1", ShowerQueueOutcome.Notify)
        assertEquals(1, writes)
        assertEquals(0, scheduled)
        assertEquals(0, sent)
        // 终止结果同样消费编号（清除残留活动标记），但不投递、不续排。
        finish("join-1", ShowerQueueOutcome.Stop)
        finish("join-1", ShowerQueueOutcome.AuthFailed)
        assertEquals(3, writes)
        assertEquals(0, scheduled)
        assertEquals(0, sent)
        // 瞬时读失败不消费编号、续排下一轮，等待恢复后仍有机会投递。
        finish("join-1", ShowerQueueOutcome.ReadFailed)
        assertEquals(3, writes)
        assertEquals(1, scheduled)
        assertEquals(0, sent)
    }

    @Test
    fun serverExitChangeOfAreaAndReservationSuppressTurn() = runBlocking {
        assertEquals(ShowerQueueOutcome.Stop, poll(queue = { null }))
        activeJoin = "join-1"
        assertEquals(ShowerQueueOutcome.Stop, poll(queue = { front.copy(areaId = "876") }))
        activeJoin = "join-1"
        assertEquals(ShowerQueueOutcome.Stop, poll(occupied = { true }))
        activeJoin = "join-1"
        val responses = listOf(front, null).iterator()
        assertEquals(ShowerQueueOutcome.Stop, poll(queue = responses::next))
        assertEquals(5, requests)
        assertEquals(0, scheduled)
        assertEquals(0, sent)
    }

    @Test
    fun authFailureStopsWithoutRetryButTransientReadFailureRetriesWithinWindow() = runBlocking {
        assertEquals(ShowerQueueOutcome.AuthFailed, poll(queue = { throw AppError.AuthExpired(AppError.Module.SHOWER) }))
        assertEquals(ShowerQueueOutcome.Stop, poll())
        assertEquals(0, scheduled)
        activeJoin = "join-1"
        assertEquals(ShowerQueueOutcome.AuthFailed, poll(occupied = { throw AppError.BadCredentials(AppError.Module.SHOWER) }))
        // 会话失效是终止结果：编号已被消费，不续排、不投递假通知。
        assertEquals(null, activeJoin)
        assertEquals(0, scheduled)
        activeJoin = "join-1"
        assertEquals(ShowerQueueOutcome.ReadFailed, poll(idle = { throw AppError.Network() }))
        assertEquals(3, requests)
        assertEquals(1, scheduled) // 瞬时失败续排下一轮
        assertEquals(0, sent)
        // 下一轮读通后仍可正常到号投递，链没有被一次断网杀死。
        assertEquals(ShowerQueueOutcome.Notify, poll())
        assertEquals(1, sent)
    }

    @Test
    fun notificationPermissionMissingDefersDeliveryWithoutStoppingChain() = runBlocking {
        // 到号但系统通知此刻不可投递：不发、不断链；恢复授权后在窗口内仍能投递一次。
        state = initial.copy(canPost = false)
        assertEquals(ShowerQueueOutcome.Wait, poll())
        assertEquals(1, scheduled)
        assertEquals(0, sent)
        state = initial
        assertEquals(ShowerQueueOutcome.Notify, poll())
        assertEquals(1, sent)
        // 请求途中收回系统权限同样不能投递，且轮询继续。
        activeJoin = "join-2"
        state = initial
        val read = requests
        assertEquals(ShowerQueueOutcome.Wait, poll(key = "join-2", queue = {
            if (requests == read + 2) state = initial.copy(canPost = false)
            front
        }))
        assertEquals(read + 2, requests)
        assertEquals(1, sent)
        assertEquals(2, scheduled)
    }

    @Test
    fun showerNotificationDeepLinkResolvesToShowerScreen() {
        assertEquals(Screen.Shower, notificationDeepLinkTarget("shower"))
        assertEquals("shower", Screen.Shower.route)
    }

    @Test(expected = CancellationException::class)
    fun workerCancellationIsPropagated() = runBlocking {
        poll(idle = { throw CancellationException() })
        Unit
    }

    @Test
    fun foregroundAndWorkerAgreeOnPositionAreaFallbackAndLiveDevices() = runBlocking {
        val area = ShowerArea("875", "东区", idleNum = 2, totalNum = 3, queueNum = 4)
        val busy = listOf(ShowerDevice("d1", "1", state = 1))
        assertEquals(0, showerIdleCount(busy, area))
        assertEquals(2, showerIdleCount(emptyList(), area))
        assertEquals(ShowerQueueOutcome.Notify, poll(idle = { null }, fallback = { area }))
        for (queue in listOf(
            front, front.copy(position = 0), front.copy(position = 2),
            front.copy(areaId = ""), front.copy(areaId = "", areaName = "西区"), null,
        )) {
            for (idle in listOf(0, 2)) {
                activeJoin = "join-1"
                val atArea = showerQueueAtArea(queue, area.id, area.name)
                val foreground = shouldNotifyShowerTurn(true, true, isShowerQueueTurn(atArea, idle), false)
                val outcome = poll(queue = { queue }, idle = { idle })
                assertEquals("$queue idle=$idle", foreground, outcome == ShowerQueueOutcome.Notify)
            }
        }
        assertTrue(sent > 0)
    }
}
