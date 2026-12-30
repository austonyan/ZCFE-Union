package com.union.campus.ui.screens.life

import com.union.campus.domain.ShowerDevice
import com.union.campus.domain.ShowerReservation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 首页和详情共用的确认控制器。手动送达核验结果，不创建仓库或设备客户端。 */
class ShowerStartConfirmation080Test {
    private val target = ShowerDevice(uuid = "fake-a", name = "01", state = 2)
    private val booking = ShowerReservation(target.uuid, target.name, "测试区", 60, 60_000L)
    private val events = mutableListOf<String>()
    private val starts = mutableListOf<ShowerDevice>()
    private val dialog = ShowerStartConfirmation(target) { events += "close" }

    private fun confirm() = dialog.confirm { events += "submit" }

    private suspend fun deliver(current: ShowerReservation?, now: Long = 59_999L) {
        dialog.startIfValid(
            reservation = current,
            now = now,
            onInvalid = { events += "invalid" },
            start = { starts += it },
        )
    }

    @Test fun dismissalConsumesDialogAndIgnoresLateConfirmation() = runBlocking {
        dialog.dismiss()
        confirm()
        dialog.dismiss()
        deliver(booking)
        assertEquals(listOf("close"), events)
        assertTrue(starts.isEmpty())
    }

    @Test fun homeRequiresExplicitConfirmationAndStartsCurrentDeviceOnlyOnce() = runBlocking {
        deliver(booking)
        assertTrue(starts.isEmpty())
        confirm()
        confirm()
        assertEquals(listOf("close", "submit"), events)
        assertTrue(starts.isEmpty())
        deliver(booking)
        confirm()
        deliver(booking)
        assertEquals(listOf(target), starts)
        assertEquals(listOf("close", "submit"), events)
    }

    @Test fun homeRejectsExpiryAtDeadlineEvenBeforeLocalReservationIsCleared() = runBlocking {
        confirm()
        deliver(booking, now = booking.expiresAt)
        assertEquals(listOf("close", "submit", "invalid"), events)
        assertTrue(starts.isEmpty())
    }

    @Test fun clearedReservationCannotStart() = runBlocking {
        confirm()
        deliver(null)
        assertEquals(listOf("close", "submit", "invalid"), events)
        assertTrue(starts.isEmpty())
    }

    @Test fun detailAcceptsRefreshedDeadlineForSameDeviceOnce() = runBlocking {
        confirm()
        confirm()
        val refreshed = booking.copy(expiresAt = 61_000L)
        deliver(refreshed, now = 60_000L)
        deliver(refreshed, now = 60_001L)
        assertEquals(listOf("close", "submit"), events)
        assertEquals(listOf(target), starts)
    }

    @Test fun detailRejectsDifferentUuidEvenWithSameNameAndIgnoresLateSuccess() = runBlocking {
        confirm()
        deliver(booking.copy(deviceUuid = "fake-b"))
        deliver(booking)
        assertEquals(listOf("close", "submit", "invalid"), events)
        assertTrue(starts.isEmpty())
    }
}
