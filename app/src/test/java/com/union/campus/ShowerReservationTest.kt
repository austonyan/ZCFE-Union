package com.union.campus

import com.union.campus.data.remote.shower.formatShowerCountdown
import com.union.campus.data.repo.canStartReservedShower
import com.union.campus.data.repo.parseShowerReservation
import com.union.campus.data.repo.ShowerReservations
import com.union.campus.core.AppError
import kotlinx.coroutines.runBlocking
import com.union.campus.domain.ShowerReservation
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 预约倒计时必须以服务端 remainTime 为准，不写死 5/8 分钟。 */
class ShowerReservationTest {

    private fun reservedState(remainTime: Int = 295, uuid: String = "controller_faucet_01") = buildJsonObject {
        put("userState", "reserved")
        put("remainTime", remainTime)
        put(
            "deviceInfo",
            buildJsonObject {
                put("device_key", uuid)
                put("device_name", "01")
                put("deviceAreaName", "11号楼一层")
                put("reserve_time", "1794215100")
                put("reserve_expires", "300")
                put("max_wait_time", "300")
            },
        )
    }

    @Test
    fun accountSwitchAndLogoutClearConfirmationAndPendingNotice() = runBlocking {
        val repo = ShowerReservations()
        val old = repo.query { reservedState() }!!
        repo.reset()
        assertNull(repo.current.value)
        val attempt = runCatching { repo.verifyStart(old.deviceUuid) { error("不能复用旧账号预约") } }
        assertTrue(attempt.exceptionOrNull() is AppError.Validation)
        repo.query("other") { null }
        assertTrue(repo.notice.value!!.contains("待确认"))
        repo.reset()
        assertNull(repo.current.value)
        assertNull(repo.notice.value)
    }

    @Test
    fun oldTimeoutDoesNotReleaseNewBookingOnSameDevice() = runBlocking {
        val repo = ShowerReservations()
        val first = repo.query { reservedState(1) }!!
        repo.expire(first, first.expiresAt)
        assertNull(repo.current.value)
        val second = repo.query { reservedState(200) }!!
        repo.expire(first, first.expiresAt)
        assertEquals(second, repo.current.value)
        repo.expire(second, second.expiresAt)
        assertNull(repo.current.value)
    }

    @Test
    fun failedQueryUnlocksAndRetryCanRecover() = runBlocking {
        val repo = ShowerReservations()
        repo.query { reservedState() }
        repo.query { throw java.io.IOException() }
        assertNull(repo.current.value)
        assertTrue(repo.notice.value!!.contains("重试"))
        val latest = repo.query { reservedState() }!!
        assertEquals(latest, repo.current.value)
        assertNull(repo.notice.value)
    }

    @Test
    fun startRequiresFreshMatchingServerConfirmation() = runBlocking {
        val repo = ShowerReservations()
        for (response in listOf(null, reservedState(0), reservedState(301), reservedState(uuid = "other"),
            buildJsonObject { put("userState", "using") }, buildJsonObject { put("userState", "normal") })) {
            val local = repo.query { reservedState() }!!
            val attempt = runCatching { repo.verifyStart(local.deviceUuid) { response } }
            assertTrue(attempt.exceptionOrNull() is AppError.Validation)
        }
        val valid = repo.query { reservedState() }!!
        var calls = 0
        repo.verifyStart(valid.deviceUuid) { calls++; reservedState(100) }
        assertEquals(1, calls)
    }

    @Test
    fun usesServerRemainTimeAsCountdown() {
        val before = System.currentTimeMillis()
        val reservation = parseShowerReservation(reservedState())!!
        val after = System.currentTimeMillis()

        assertEquals("controller_faucet_01", reservation.deviceUuid)
        assertEquals("01", reservation.deviceName)
        assertEquals("11号楼一层", reservation.areaName)
        assertEquals(300, reservation.maxWaitSeconds)
        assertTrue(reservation.expiresAt in (before + 295_000)..(after + 295_000))
    }

    @Test
    fun ignoresNonReservedState() {
        val normal = buildJsonObject {
            put("userState", "normal")
            put("remainTime", 0)
        }
        assertNull(parseShowerReservation(normal))
        assertNull(parseShowerReservation(null))
    }

    @Test
    fun explicitExpiryOverridesStillOpenAbsoluteWindow() {
        for (seconds in listOf(0, -1)) {
            val state = buildJsonObject {
                put("userState", "reserved")
                put("remainTime", seconds)
                put("deviceInfo", buildJsonObject {
                    put("device_key", "device")
                    put("reserve_time", System.currentTimeMillis() / 1000)
                    put("reserve_expires", 300)
                })
            }
            assertNull(parseShowerReservation(state))
        }
    }

    @Test
    fun fallsBackToReserveTimeAndWindow() {
        val nowSec = System.currentTimeMillis() / 1000
        val state = buildJsonObject {
            put("userState", "reserved")
            put(
                "deviceInfo",
                buildJsonObject {
                    put("device_key", "reserve_time_faucet_02")
                    put("reserve_time", (nowSec - 100).toString())
                    put("reserve_expires", "300")
                },
            )
        }
        val reservation = parseShowerReservation(state)!!
        assertTrue(reservation.expiresAt > System.currentTimeMillis())
        assertEquals(300, reservation.maxWaitSeconds)
    }

    @Test
    fun treatsExpiredAbsoluteWindowAsNoReservation() {
        val state = buildJsonObject {
            put("userState", "reserved")
            put("remainTime", 0)
            put(
                "deviceInfo",
                buildJsonObject {
                    put("device_key", "reserve_time_faucet_02")
                    put("reserve_time", "1000")
                    put("reserve_expires", "300")
                },
            )
        }
        assertNull(parseShowerReservation(state))
    }

    @Test
    fun formatsCountdownAsMinutesAndSeconds() {
        assertEquals("05:00", formatShowerCountdown(300))
        assertEquals("00:09", formatShowerCountdown(9))
        assertEquals("00:00", formatShowerCountdown(-1))
    }

    @Test
    fun startRequiresMatchingUnexpiredReservation() {
        val now = 1_000_000L
        val reservation = ShowerReservation(
            deviceUuid = "faucet_01",
            deviceName = "01",
            areaName = "3层",
            maxWaitSeconds = 300,
            expiresAt = now + 60_000,
        )
        assertTrue(canStartReservedShower(reservation, "faucet_01", now))
        assertFalse(canStartReservedShower(reservation, "faucet_02", now))
        assertFalse(canStartReservedShower(reservation, "faucet_01", now + 60_000))
        assertFalse(canStartReservedShower(null, "faucet_01", now))
    }
}
