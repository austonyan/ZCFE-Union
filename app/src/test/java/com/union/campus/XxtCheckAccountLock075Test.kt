package com.union.campus

import com.union.campus.core.AccountCheckState
import com.union.campus.core.crypto.XxtCrypto
import com.union.campus.data.remote.xxt.XxtClient
import com.union.campus.data.remote.xxt.XxtEndpoints
import com.union.campus.data.repo.XxtRepository
import com.union.campus.data.store.CredentialAccess
import com.union.campus.data.store.CredentialStore
import com.union.campus.domain.XxtReminderSettings
import java.net.URLDecoder
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Concurrent handlers + explicitly released invalid A probe exercise automatic login(A). */
class XxtCheckAccountLock075Test {
    @Test fun heldInvalidCheckAutoRenewsAThenQueuedSwitchBRemainsFinalSessionAndCourseIdentity() = runBlocking {
        Fixture().use { f ->
            val check = async(Dispatchers.IO) { f.repo.checkAccount() }
            f.probeEntered.await075()
            // UNDISPATCHED reaches the repository Mutex before this call returns; no scheduler-only negative assertion.
            val switch = async(start = CoroutineStart.UNDISPATCHED) {
                f.repo.login("account-b", "synthetic-password-b", remember = false)
            }
            try {
                // Independent concurrent handler proves the server is not serializing requests behind the probe.
                assertEquals("pong", withTimeout(5_000) {
                    kotlinx.coroutines.withContext(Dispatchers.IO) { java.net.URI("${f.server.root}/ping").toURL().readText() }
                })
                assertNull("B cannot finish while checkAccount owns the repository lock", withTimeoutOrNull(3_000) { switch.await(); true })
            } finally { f.releaseProbe.countDown() }
            assertEquals(AccountCheckState.OK, withTimeout(10_000) { check.await() }.state)
            withTimeout(10_000) { switch.await() }
            assertEquals("check must really auto-login A before queued B", listOf("account-a", "account-b"), f.logins.toList())
            assertEquals("account-b", f.credentials.load().xxtAccount)
            assertTrue(f.client.cookieJar.export().contains("JSESSIONID=account-b"))
            withTimeout(10_000) { f.repo.snapshot(refresh = true) }
            assertEquals("course request must use B jar after automatic A renewal", listOf("JSESSIONID=account-b"), f.courseCookies.toList())
        }
    }

    @Test fun cancelledCheckReleasesSyncLockForLogout() = runBlocking {
        Fixture().use { f ->
            val check = async(Dispatchers.IO) { f.repo.checkAccount() }
            try {
                f.probeEntered.await075()
                check.cancel()
            } finally { f.releaseProbe.countDown() }
            withTimeout(10_000) { check.join(); f.repo.logout() }
            assertTrue(check.isCancelled)
            assertEquals("", f.credentials.load().xxtAccount)
            assertTrue(f.client.cookieJar.isEmpty())
            assertTrue("cancelled invalid probe cannot auto-login A", f.logins.isEmpty())
        }
    }

    private class Fixture : AutoCloseable {
        val probeEntered = CountDownLatch(1)
        val releaseProbe = CountDownLatch(1)
        val logins = CopyOnWriteArrayList<String>()
        val courseCookies = CopyOnWriteArrayList<String>()
        private val firstProbe = AtomicBoolean(true)
        val credentials = object : CredentialAccess {
            @Volatile private var value = CredentialStore.Credentials(
                xxtAccount = "account-a", xxtPassword = "synthetic-password-a", xxtCookies = "JSESSIONID=old-a",
            )
            override fun load() = value
            override fun save(credentials: CredentialStore.Credentials) { value = credentials }
        }
        val server = LocalHttp075Fixture { request ->
            when (request.path) {
                "/ping" -> LocalHttp075Fixture.Response("pong")
                "/base" -> if (firstProbe.compareAndSet(true, false)) {
                    probeEntered.countDown()
                    releaseProbe.await075()
                    LocalHttp075Fixture.Response("<title>用户登录</title>")
                } else LocalHttp075Fixture.Response("<title>个人空间</title><script>var fid = '427';</script>")
                "/login" -> {
                    val encryptedAccount = request.body.split('&').first { it.startsWith("uname=") }.substringAfter('=')
                    val account = when (URLDecoder.decode(encryptedAccount, "UTF-8")) {
                        XxtCrypto.loginEncrypt("account-a") -> "account-a"
                        XxtCrypto.loginEncrypt("account-b") -> "account-b"
                        else -> error("unexpected synthetic account")
                    }
                    logins += account
                    LocalHttp075Fixture.Response("""{"status":true}""", headers = listOf("Set-Cookie: JSESSIONID=$account; Path=/"))
                }
                "/courses" -> {
                    courseCookies += request.headers["cookie"].orEmpty()
                    LocalHttp075Fixture.Response("")
                }
                "/notices" -> LocalHttp075Fixture.Response("""{"status":true,"notices":{"lastPage":true,"list":[]}}""")
                else -> error("unexpected local endpoint ${request.path}")
            }
        }
        val client = XxtClient(endpoints = XxtEndpoints(
            login = "${server.root}/login", base = "${server.root}/base", courseList = "${server.root}/courses",
            courseMiddle = "${server.root}/middle", workList = "${server.root}/works",
            notices = "${server.root}/notices", noticeReferer = "${server.root}/notices",
        )).apply { restoreCookies("JSESSIONID=old-a") }
        val repo = XxtRepository(client, MemoryEntityCache(now = { System.currentTimeMillis() }), credentials) {
            XxtReminderSettings(true, true, true)
        }
        override fun close() { releaseProbe.countDown(); server.close() }
    }
}
