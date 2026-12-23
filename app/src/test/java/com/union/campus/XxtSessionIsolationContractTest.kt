package com.union.campus

import com.union.campus.core.AccountCheckState
import com.union.campus.core.AppError
import com.union.campus.data.remote.xxt.XxtClient
import com.union.campus.data.remote.xxt.XxtCookieJar
import com.union.campus.data.remote.xxt.XxtEndpoints
import com.union.campus.data.repo.XxtRepository
import com.union.campus.data.repo.XxtRepository.SessionState
import com.union.campus.data.store.CredentialAccess
import com.union.campus.data.store.CredentialStore
import com.union.campus.domain.XxtReminderSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.ServerSocket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * 学习通会话账号隔离回归契约（审计 X-01 / X-02）。
 *
 * 覆盖两条 P1：
 * - X-01：登录失败 / 中途取消后，共享 CookieJar 与已保存凭证必须回到登录前的旧会话，
 *   不能让旧账号继续使用新账号 Cookie。
 * - X-02：退登后，旧代次在途响应写回的 Cookie、persistSession 的凭证写回、
 *   `_sessionState = VALID` 都必须因代次/账号不匹配而被丢弃。
 *
 * 同时用源码契约锁定「退登/登录纳入 syncLock + 代次校验」的关键结构，防止后续删除。
 */
class XxtSessionIsolationContractTest {

    private lateinit var server: MiniServer
    private val responses = ConcurrentHashMap<String, Pair<Int, String>>()
    private val cache = MemoryEntityCache(now = { System.currentTimeMillis() })
    private val settings = XxtReminderSettings(enabled = true, homework = true, notices = true)

    private val credentials = object : CredentialAccess {
        @Volatile var value = CredentialStore.Credentials(
            xxtAccount = "old-account",
            xxtPassword = "old-password",
            xxtCookies = "JSESSIONID=old",
        )

        override fun load() = value
        override fun save(credentials: CredentialStore.Credentials) { value = credentials }
    }

    @Before
    fun setUp() {
        server = MiniServer { method, path ->
            responses[path] ?: when {
                method == "POST" && path == "/fanyalogin" -> 200 to """{"status":true,"msg2":"登录成功"}"""
                path == "/base" -> 200 to "<html><title>个人空间</title>个人空间首页</html>"
                else -> 404 to "not found"
            }
        }
        server.start()
    }

    @After
    fun tearDown() = server.close()

    private fun endpoints() = XxtEndpoints(
        login = "http://127.0.0.1:${server.port}/fanyalogin",
        base = "http://127.0.0.1:${server.port}/base",
        courseList = "http://127.0.0.1:${server.port}/courselistdata",
        courseMiddle = "http://127.0.0.1:${server.port}/stucoursemiddle",
        workList = "http://127.0.0.1:${server.port}/mooc2/work/list",
        notices = "http://127.0.0.1:${server.port}/notice",
        noticeReferer = "http://127.0.0.1:${server.port}/notice",
    )

    private fun clientWithOldSession(): XxtClient {
        val client = XxtClient(XxtCookieJar(), endpoints())
        client.restoreCookies("JSESSIONID=old")
        return client
    }

    private fun repository(client: XxtClient) =
        XxtRepository(client, cache, credentials) { settings }

    // ---------------------------------------------------------------- X-01

    @Test
    fun rejectedLoginRollsBackJarAndLeavesCredentialsUntouched() = runBlocking {
        responses["/fanyalogin"] = 200 to """{"status":false,"msg2":"账号或密码错误"}"""
        val client = clientWithOldSession()
        val repo = repository(client)

        val error = runCatching { repo.login("new-account", "new-password", remember = false) }
            .exceptionOrNull()

        assertTrue("登录被拒应抛 BadCredentials", error is AppError.BadCredentials)
        assertEquals("共享 Jar 必须回到旧账号会话", "JSESSIONID=old", client.cookieJar.export())
        assertFalse("新账号 Cookie 不得残留", client.cookieJar.export().contains("test-session"))
        assertEquals("凭证仍是旧账号", "old-account", credentials.load().xxtAccount)
        assertEquals("凭证 Cookie 不变", "JSESSIONID=old", credentials.load().xxtCookies)
        assertEquals("登录失败不得把状态置为 VALID", SessionState.UNKNOWN, repo.sessionState.value)
    }

    @Test
    fun acceptedLoginFailingSessionProbeRollsBackToOldSession() = runBlocking {
        // 账号密码校验通过，但主页探测仍返回登录页 —— checkLogin 失败也必须回滚。
        responses["/base"] = 200 to "<html><title>用户登录</title></html>"
        val client = clientWithOldSession()
        val repo = repository(client)

        val error = runCatching { repo.login("new-account", "new-password", remember = false) }
            .exceptionOrNull()

        assertTrue("探测失败应抛 BadCredentials", error is AppError.BadCredentials)
        assertEquals("共享 Jar 必须回到旧账号会话", "JSESSIONID=old", client.cookieJar.export())
        assertEquals("凭证仍是旧账号", "old-account", credentials.load().xxtAccount)
        assertEquals("凭证 Cookie 不变", "JSESSIONID=old", credentials.load().xxtCookies)
    }

    @Test
    fun cancellingLoginMidFlightRollsBackToOldSession() = runBlocking {
        val posted = CountDownLatch(1)
        responses["/fanyalogin"] = 200 to """{"status":true,"msg2":"登录成功"}"""
        server.setDelay("/fanyalogin") { posted.countDown(); Thread.sleep(700) }
        val client = clientWithOldSession()
        val repo = repository(client)

        val job = launch(Dispatchers.IO) {
            runCatching { repo.login("new-account", "new-password", remember = false) }
        }
        assertTrue("登录请求应已发出", posted.await(5, TimeUnit.SECONDS))
        job.cancel()
        job.join()

        assertTrue("取消后旧会话必须回滚", client.cookieJar.export().contains("JSESSIONID=old"))
        assertFalse("取消后新账号 Cookie 不得残留", client.cookieJar.export().contains("test-session"))
        assertEquals("凭证仍是旧账号", "old-account", credentials.load().xxtAccount)
        assertEquals("凭证 Cookie 不变", "JSESSIONID=old", credentials.load().xxtCookies)
    }

    // ---------------------------------------------------------------- X-02

    @Test
    fun jarIgnoresCookieWritesFromAStaleGenerationAfterClear() {
        val url = "https://i.chaoxing.com/".toHttpUrl()
        val jar = XxtCookieJar()
        jar.restore("JSESSIONID=old")

        // 同一代次内的响应照常写入。
        jar.withGeneration { jar.saveFromResponse(url, listOf(cookie("A", "1"))) }
        assertTrue("当前代次写入应生效", jar.export().contains("A=1"))

        // 请求进行中发生退登（代次递增），迟到的响应不得把旧 Cookie 塞回内存 Jar。
        jar.withGeneration {
            jar.clear()
            jar.saveFromResponse(url, listOf(cookie("JSESSIONID", "stale")))
        }
        assertEquals("退登后旧代次 Cookie 写入必须被丢弃", "", jar.export())
        assertTrue(jar.isEmpty())
    }

    @Test
    fun logoutDuringInFlightCheckDoesNotResurrectCookieOrValidState() = runBlocking {
        val probed = CountDownLatch(1)
        server.setDelay("/base") { probed.countDown(); Thread.sleep(600) }
        val client = clientWithOldSession()
        val repo = repository(client)

        val check = async(Dispatchers.IO) { repo.checkAccount() }
        assertTrue("会话探测应已发出", probed.await(5, TimeUnit.SECONDS))
        repo.logout()
        val result = check.await()

        assertEquals("退登后内存 Jar 必须保持为空", "", client.cookieJar.export())
        assertTrue("退登后不得残留会话 Cookie", client.cookieJar.isEmpty())
        assertEquals("退登后状态保持 NOT_BOUND", SessionState.NOT_BOUND, repo.sessionState.value)
        assertEquals("退登后凭证已清空", "", credentials.load().xxtAccount)
        assertEquals("退登后凭证 Cookie 已清空", "", credentials.load().xxtCookies)
        assertEquals("同锁串行后，体检先完成、退登随后完成；体检结论只代表退登前", AccountCheckState.OK, result.state)
    }

    // ---------------------------------------------------------------- 源码契约

    @Test
    fun sourceKeepsGenerationGuardsForLoginLogoutAndPersist() {
        val repo = source("data/repo/XxtRepository.kt")
        val client = source("data/remote/xxt/XxtClient.kt")

        assertTrue("登录/退登各自递增会话代次", Regex("sessionGeneration\\+\\+").findAll(repo).count() >= 2)
        assertTrue("退登纳入 syncLock 串行", repo.contains("suspend fun logout() = syncLock.withLock"))
        assertTrue(
            "persist/状态落写前校验代次与账号",
            repo.contains("if (generation != sessionGeneration) return") &&
                repo.contains("if (credentials.load().xxtAccount != account) return"),
        )
        assertTrue("登录先快照旧会话", repo.contains("val previous = client.sessionSnapshot()"))
        assertTrue("登录失败/取消回滚旧会话", repo.contains("client.restoreSession(previous)"))
        assertTrue("取消先回滚再重抛", Regex("catch \\(e: CancellationException\\) \\{\\s+client\\.restoreSession\\(previous\\)\\s+throw e").containsMatchIn(repo))
        assertTrue(
            "Jar 忽略旧代次响应写入",
            client.contains("if (requestGen != null && requestGen != generation) return"),
        )
        assertTrue("请求执行时打代次标记", client.contains("cookieJar.withGeneration { chain.proceed(chain.request()) }"))
        assertTrue("登录前清旧 Jar 与签名缓存", client.contains("cookieJar.clear()\n            signatureCache.clear()"))
    }

    private fun cookie(name: String, value: String): Cookie = Cookie.Builder()
        .name(name)
        .value(value)
        .domain("chaoxing.com")
        .path("/")
        .build()

    private fun source(path: String): String {
        val relative = "src/main/java/com/union/campus/$path"
        return listOf(File(relative), File("app/$relative")).first { it.isFile }.readText()
    }

    /** 极简 HTTP/1.1 服务：顺序处理、每请求一连接、固定 Set-Cookie；可按路径注入延迟。 */
    private class MiniServer(private val routes: (String, String) -> Pair<Int, String>) : AutoCloseable {
        private val socket = ServerSocket(0)
        private val delays = ConcurrentHashMap<String, () -> Unit>()
        val port: Int get() = socket.localPort
        private var worker: Thread? = null

        fun setDelay(path: String, block: () -> Unit) {
            delays[path] = block
        }

        fun start() {
            worker = thread(isDaemon = true, name = "mini-http") { loop() }
        }

        private fun loop() {
            while (!socket.isClosed) {
                try {
                    socket.accept().use { conn ->
                        val reader = conn.getInputStream().bufferedReader()
                        val requestLine = reader.readLine() ?: return@use
                        val parts = requestLine.split(' ')
                        val method = parts.getOrElse(0) { "" }
                        val rawPath = parts.getOrElse(1) { "/" }
                        val path = rawPath.substringBefore('?')
                        var length = 0
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            if (line.startsWith("Content-Length:", ignoreCase = true)) {
                                length = line.substringAfter(':').trim().toIntOrNull() ?: 0
                            }
                        }
                        if (length > 0) {
                            val buffer = CharArray(length)
                            var read = 0
                            while (read < length) {
                                val n = reader.read(buffer, read, length - read)
                                if (n < 0) break
                                read += n
                            }
                        }
                        delays[path]?.invoke()
                        val (code, body) = routes(method, path)
                        val bytes = body.toByteArray(Charsets.UTF_8)
                        val head = "HTTP/1.1 $code OK\r\n" +
                            "Content-Type: text/html; charset=utf-8\r\n" +
                            "Set-Cookie: JSESSIONID=test-session; Path=/\r\n" +
                            "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                        conn.getOutputStream().apply {
                            write(head.toByteArray(Charsets.UTF_8))
                            write(bytes)
                            flush()
                        }
                    }
                } catch (_: Exception) {
                    if (socket.isClosed) return
                }
            }
        }

        override fun close() {
            socket.close()
            worker?.join(500)
        }
    }
}
