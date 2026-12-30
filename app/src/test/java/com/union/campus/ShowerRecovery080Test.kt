package com.union.campus

import com.union.campus.app.showerAllowsDeepLink
import com.union.campus.app.showerLockedPage
import com.union.campus.data.repo.ShowerReservationRecovery
import com.union.campus.data.repo.ShowerReservations
import com.union.campus.navigation.Screen
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShowerRecovery080Test {
    private fun reserved(device: String, seconds: Int = 90) = buildJsonObject {
        put("userState", "reserved")
        put("remainTime", seconds)
        put("deviceInfo", buildJsonObject { put("device_key", device) })
    }

    private class Fixture {
        val reservations = ShowerReservations()
        val lock = Mutex()
        var active = false
        var account: String? = "A"
        val requests = mutableListOf<String?>()
        var response: suspend () -> JsonObject? = { null }
        val recovery = ShowerReservationRecovery(reservations, lock, { active }, { account != null }) {
            requests.add(account)
            response()
        }
    }

    @Test
    fun coldStartWaitsForLocalStateAndSkipsRestoredSession() = runBlocking {
        for (hasSession in listOf(false, true)) {
            val f = Fixture()
            f.response = { reserved("tap-A") }
            val pending = async(start = CoroutineStart.UNDISPATCHED) { f.recovery.recover() }
            assertFalse(pending.isCompleted)
            assertTrue(f.requests.isEmpty())
            f.recovery.restoreLocal { f.active = hasSession }
            withTimeout(5_000) { pending.await() }
            if (hasSession) {
                assertTrue(f.requests.isEmpty())
                assertNull(f.reservations.current.value)
            } else {
                assertEquals(listOf("A"), f.requests)
                assertEquals("tap-A", f.reservations.current.value?.deviceUuid)
            }
        }
    }

    @Test
    fun failedLocalLoadReleasesWaitersAndUnboundStateClearsNotice() = runBlocking {
        val f = Fixture()
        f.account = null
        f.reservations.query { null }
        assertTrue(f.reservations.notice.value!!.contains("重试"))
        val pending = async(start = CoroutineStart.UNDISPATCHED) { f.recovery.recover() }
        val failure = runCatching { f.recovery.restoreLocal { throw IOException() } }
        assertTrue(failure.exceptionOrNull() is IOException)
        withTimeout(5_000) { pending.await() }
        assertTrue(f.requests.isEmpty())
        assertNull(f.reservations.notice.value)
    }

    @Test
    fun eachResumeReconcilesFailureRetryAndServerExpiry() = runBlocking {
        val f = Fixture()
        f.recovery.restoreLocal {}
        f.response = { reserved("tap-A") }
        f.recovery.recover()
        val first = checkNotNull(f.reservations.current.value)
        f.response = { throw IOException() }
        f.recovery.recover()
        assertNull(f.reservations.current.value)
        assertTrue(f.reservations.notice.value!!.contains("重试"))
        f.response = { reserved("tap-A", 30) }
        f.recovery.recover()
        f.reservations.expire(first, first.expiresAt)
        assertEquals("tap-A", f.reservations.current.value?.deviceUuid)
        assertNull(f.reservations.notice.value)
        f.response = { reserved("tap-A", 0) }
        f.recovery.recover()
        assertNull(f.reservations.current.value)
        assertTrue(f.reservations.notice.value!!.contains("到期"))
        assertEquals(4, f.requests.size)
    }

    @Test
    fun backgroundCancellationReleasesLockForNextResume() = runBlocking {
        val f = Fixture()
        f.recovery.restoreLocal {}
        val suspended = CompletableDeferred<JsonObject?>()
        f.response = { suspended.await() }
        val pending = async(start = CoroutineStart.UNDISPATCHED) { f.recovery.recover() }
        assertTrue(f.lock.isLocked)
        pending.cancelAndJoin()
        assertFalse(f.lock.isLocked)
        assertNull(f.reservations.notice.value)
        f.response = { reserved("tap-A") }
        f.recovery.recover()
        assertEquals("tap-A", f.reservations.current.value?.deviceUuid)
        assertEquals(2, f.requests.size)
    }

    @Test
    fun queuedResumeRechecksBindingAndSessionAfterAccountWrite() = runBlocking {
        val f = Fixture()
        f.recovery.restoreLocal {}
        f.response = { reserved("tap-A") }
        f.recovery.recover()
        val switching = f.lock.withLock {
            val pending = async(start = CoroutineStart.UNDISPATCHED) { f.recovery.recover() }
            assertFalse(pending.isCompleted)
            f.reservations.reset()
            f.account = "B"
            f.response = { reserved("tap-B") }
            pending
        }
        withTimeout(5_000) { switching.await() }
        assertEquals(listOf("A", "B"), f.requests)
        assertEquals("tap-B", f.reservations.current.value?.deviceUuid)
        for (session in listOf(false, true)) {
            f.account = "B"
            val queued = f.lock.withLock {
                val pending = async(start = CoroutineStart.UNDISPATCHED) { f.recovery.recover() }
                assertFalse(pending.isCompleted)
                f.active = session
                f.account = if (session) "B" else null
                pending
            }
            withTimeout(5_000) { queued.await() }
            assertNull(f.reservations.current.value)
            assertEquals(listOf("A", "B"), f.requests)
        }
    }

    @Test
    fun sessionTakesPriorityAndDeepLinkWaitsForBothSnapshotsToUnlock() {
        assertEquals(Screen.ShowerSession, showerLockedPage(true, true))
        assertEquals(Screen.ShowerSession, showerLockedPage(true, false))
        assertEquals(Screen.Shower, showerLockedPage(false, true))
        assertNull(showerLockedPage(false, false))
        assertFalse(showerAllowsDeepLink(false, true, false, false, null))
        assertFalse(showerAllowsDeepLink(true, false, false, false, null))
        assertFalse(showerAllowsDeepLink(true, true, true, false, null))
        assertFalse(showerAllowsDeepLink(true, true, false, true, null))
        assertFalse(showerAllowsDeepLink(true, true, false, false, Screen.Shower))
        assertFalse(showerAllowsDeepLink(true, true, false, false, Screen.ShowerSession))
        assertTrue(showerAllowsDeepLink(true, true, false, false, null))
    }
}
