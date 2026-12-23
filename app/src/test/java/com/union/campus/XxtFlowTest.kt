package com.union.campus

import com.union.campus.core.AppError
import com.union.campus.data.remote.xxt.XxtClient
import com.union.campus.data.remote.xxt.XxtCookieJar
import com.union.campus.data.remote.xxt.XxtEndpoints
import com.union.campus.data.repo.XxtRepository
import com.union.campus.data.store.CredentialAccess
import com.union.campus.data.store.CredentialStore
import com.union.campus.domain.XxtHomeworkSnapshot
import com.union.campus.domain.XxtReminderSettings
import com.union.campus.work.runXxtReminders
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.ServerSocket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

/**
 * 端到端链路回归：本机起一个极简 HTTP 服务，按学习通真实响应形状回包，
 * 让真实 OkHttp 客户端走完「登录 → 会话 → 课程 → 作业列表 → 详情 → 通知」。
 * 不依赖账号，也不替代对真实服务器的登录验证（见 docs/record/record-verification-v0.2.52-2026-11-27.md）。
 */
class XxtFlowTest {

    private lateinit var server: MiniServer
    private val responses = ConcurrentHashMap<String, Pair<Int, String>>()
    private val requests = CopyOnWriteArrayList<String>()
    private var settings = XxtReminderSettings(enabled = true, homework = true, notices = true)
    private val cache = MemoryEntityCache(now = { System.currentTimeMillis() })
    private val credentials = object : CredentialAccess {
        var value = CredentialStore.Credentials(xxtAccount = "fixture", xxtCookies = "JSESSIONID=fixture")
        override fun load() = value
        override fun save(credentials: CredentialStore.Credentials) { value = credentials }
    }

    private val courseHtml = """
        <div class="course">
          <a href="https://mooc1.chaoxing.com/visit/stucoursemiddle?courseid=2001&amp;clazzid=3001&amp;cpi=4001">
            <span class="course-name" title="高等数学">高等数学</span>
            <p class="overHidden2">张三</p>
          </a>
        </div>
    """.trimIndent()

    /** 列表条目的 data 属性就是详情直链，必须带上 mock 服务的端口。 */
    private fun workHtml(port: Int) = """
        <div><span>1/2</span></div>
        <ul>
          <li class="clearfix" goTask="true" data="http://127.0.0.1:$port/work/detail?workId=999">
            <p class="overHidden2">第三章作业</p><p class="status">未提交</p>
          </li>
          <li class="clearfix" goTask="true" data="http://127.0.0.1:$port/work/detail?workId=1000">
            <p class="overHidden2">第二章作业</p><p class="status">已提交</p>
          </li>
        </ul>
    """.trimIndent()

    private val detailHtml = """
        <div>作业详情<h1>第三章作业</h1>
        <p>题量：5</p><p>满分：100</p>
        <p>作答时间：11-20 08:00 至 11-28 23:59</p></div>
    """.trimIndent()

    private val noticeJson = """
        {"status":true,"notices":{"lastGetId":"9","lastPage":true,"list":[
          {"id":"n1","title":"期末考试安排","content":"<p>本周五确认考场</p>",
           "createrName":"教务处","completeTime":"1795000000000","isread":false}
        ]}}
    """.trimIndent()

    @Before
    fun setUp() {
        server = MiniServer { method, path ->
            requests += path
            responses[path] ?: when {
                method == "POST" && path == "/fanyalogin" -> 200 to """{"status":true,"msg2":"登录成功"}"""
                path == "/base" -> 200 to "<html><title>个人空间</title><script>var fid = '427';</script></html>"
                path.startsWith("/courselistdata") -> 200 to courseHtml
                path.startsWith("/stucoursemiddle") -> 200 to
                    """<input type="hidden" id="enc" value="E1"><input type="hidden" id="openc" value="O1">""" +
                        """<input type="hidden" id="workEnc" value="W1">"""
                path.startsWith("/mooc2/work/list") -> 200 to workHtml(server.port)
                path.startsWith("/work/detail") -> 200 to detailHtml
                method == "POST" && path == "/notice" -> 200 to noticeJson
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

    @Test
    fun walksLoginCoursesHomeworkDetailAndNotices() = runBlocking {
        val jar = XxtCookieJar()
        val client = XxtClient(jar, endpoints())

        client.login("202400000001", "not-a-real-password")
        assertTrue("登录后应有会话 cookie", jar.export().contains("JSESSIONID"))
        assertTrue("会话探测应判定为已登录", client.checkLogin())

        val courses = client.fetchCourses()
        assertEquals(1, courses.size)
        assertEquals("高等数学", courses[0].name)
        assertEquals("张三", courses[0].teacher)

        val page = client.fetchHomeworkList(courses[0])
        assertEquals(2, page.items.size)
        assertEquals("第三章作业", page.items[0].title)
        assertEquals("未提交", page.items[0].status)
        assertTrue(page.items[0].url.contains("workId=999"))

        val detail = client.fetchHomeworkDetail(page.items[0].url)
        assertEquals(5, detail.questionCount)
        assertEquals("11-20 08:00", detail.startRaw)
        assertEquals("11-28 23:59", detail.deadlineRaw)

        val notices = client.fetchNotices()
        assertEquals(1, notices.size)
        assertEquals("期末考试安排", notices[0].title)
        assertEquals("本周五确认考场", notices[0].content)
        assertEquals(false, notices[0].read)
    }

    private fun repository(): XxtRepository {
        // 保持截止时间未知，避免固定 fixture 恰好处在某个截止提醒档位。
        responses["/work/detail"] = 200 to "<h1>第三章作业</h1>"
        return XxtRepository(XxtClient(endpoints = endpoints()), cache, credentials) { settings }
    }

    private fun notices(vararg ids: String) {
        val list = ids.joinToString(",") { """{"id":"$it","title":"通知 $it","isread":false}""" }
        responses["/notice"] = 200 to """{"status":true,"notices":{"lastPage":true,"list":[$list]}}"""
    }

    /** 走 Worker 同一轮询入口；只替换最终系统投递，记录实际尝试的 key 和档位。 */
    private suspend fun poll(repo: XxtRepository, allowed: Boolean = true): List<String> {
        val sent = mutableListOf<String>()
        runXxtReminders(repo) {
            sent += "${it.key}|${it.tag}"
            allowed
        }
        return sent
    }

    @Test
    fun concurrentLoadsRefreshAndWorkersShareOneRoundThenExplicitRefreshStartsAnother() = runBlocking {
        val repo = repository()
        val loads = List(4) { async(start = CoroutineStart.UNDISPATCHED) { repo.snapshot() } }
        val refresh = async(start = CoroutineStart.UNDISPATCHED) { repo.sync() }
        val baseline = async(start = CoroutineStart.UNDISPATCHED) { poll(repo) }
        val first = refresh.await()
        assertEquals(List(4) { first }, loads.awaitAll())
        assertTrue(baseline.await().isEmpty())
        assertTrue("2001:3001:999|new" in repo.journal())
        assertEquals(first, repo.snapshot())
        assertEquals(1, requests.count { it == "/courselistdata" })
        assertEquals(1, requests.count { it == "/notice" })

        responses["/mooc2/work/list"] = 200 to workHtml(server.port).replace("workId=999", "workId=1001")
        notices("new", "n1")
        val manual = async(start = CoroutineStart.UNDISPATCHED) { repo.snapshot(refresh = true) }
        val sent = List(3) { async(start = CoroutineStart.UNDISPATCHED) { poll(repo) } }.awaitAll().flatten()
        assertEquals(listOf("2001:3001:1001|new", "new|notice"), sent.sorted())
        assertEquals(manual.await(), repo.cached())
        assertEquals(2, requests.count { it == "/courselistdata" })
        assertEquals(2, requests.count { it == "/notice" })
    }

    @Test
    fun noticeOnlyRoundCannotSatisfyFullRefresh() = runBlocking {
        settings = XxtReminderSettings(true, false, true)
        val repo = repository()
        val worker = async(start = CoroutineStart.UNDISPATCHED) { poll(repo) }
        val full = repo.snapshot(refresh = true)
        assertTrue(worker.await().isEmpty())
        assertTrue(full.items.isNotEmpty())
        assertEquals(2, requests.count { it == "/notice" })
        assertEquals(1, requests.count { it == "/courselistdata" })
    }

    @Test
    fun concurrentDirectoryFailureStillDeliversNoticesAndReportsForegroundError() = runBlocking {
        val repo = repository()
        responses["/courselistdata"] = 200 to ""
        repo.sync()
        responses["/courselistdata"] = 503 to "offline"
        notices("fresh")
        val worker = async(start = CoroutineStart.UNDISPATCHED) { poll(repo) }
        assertTrue(runCatching { repo.sync() }.exceptionOrNull() is AppError.Network)
        assertEquals(listOf("fresh|notice"), worker.await())
        assertEquals(2, requests.count { it == "/courselistdata" })

        notices("later")
        val manual = async(start = CoroutineStart.UNDISPATCHED) { runCatching { repo.sync() }.exceptionOrNull() }
        assertEquals(listOf("later|notice"), poll(repo))
        assertTrue(manual.await() is AppError.Network)
        assertEquals(3, requests.count { it == "/courselistdata" })
        assertEquals(3, requests.count { it == "/notice" })
    }

    @Test
    fun queuedRequestsCannotReuseResultsAfterLogoutOrRebind() = runBlocking {
        val repo = repository()
        responses["/courselistdata"] = 200 to ""
        val owner = async(start = CoroutineStart.UNDISPATCHED) { repo.sync() }
        val logout = async(start = CoroutineStart.UNDISPATCHED) { repo.logout() }
        val worker = async(start = CoroutineStart.UNDISPATCHED) { poll(repo) }
        val login = async(start = CoroutineStart.UNDISPATCHED) { repo.login("another", "fixture", false) }
        val stale = runCatching { repo.sync() }.exceptionOrNull()
        owner.await()
        logout.await()
        login.await()
        assertTrue(stale is AppError.AuthExpired)
        assertTrue(worker.await().isEmpty())
        assertTrue(repo.journal().isEmpty())
        assertEquals(null, repo.cached())
        assertEquals(1, requests.count { it == "/notice" })
        notices("other")
        assertEquals("other", repo.snapshot().notices.single().noticeId)
    }

    @Test
    fun noticeOnlySkipsHomeworkAndDeduplicatesAcrossRestarts() = runBlocking {
        settings = XxtReminderSettings(enabled = true, homework = false, notices = true)
        val repo = repository()
        notices("old")
        assertTrue(poll(repo).isEmpty())
        val first = requireNotNull(repo.cached())
        assertTrue(first.items.isEmpty())
        assertEquals(0L, first.homeworkSyncedAt)
        assertTrue(first.noticesSyncedAt > 0L)
        notices("new", "new", "old")
        assertEquals(listOf("new|notice"), poll(repo))
        assertEquals(first.notices.single().firstSeenAt, repo.cached()!!.notices.last().firstSeenAt)
        assertTrue(poll(repository()).isEmpty())
        assertEquals(3, requests.count { it == "/notice" })
        assertTrue(requests.all { it == "/base" || it == "/notice" })
    }

    @Test
    fun emptyHomeworkDoesNotBlockNoticesAndBothCanDeliverInOneRun() = runBlocking {
        val repo = repository()
        responses["/mooc2/work/list"] = 200 to "<ul></ul>"
        notices()
        assertTrue(poll(repo).isEmpty())
        notices("n1")
        assertEquals(listOf("n1|notice"), poll(repo))
        responses.remove("/mooc2/work/list")
        notices("n2", "n1")
        assertEquals(setOf("2001:3001:999|new", "n2|notice"), poll(repo).toSet())
        assertTrue(poll(repo).isEmpty())
    }

    @Test
    fun homeworkOnlyPreservesNoticesAndDisabledRunsHaveNoRequests() = runBlocking {
        val repo = repository()
        responses["/mooc2/work/list"] = 200 to "<ul></ul>"
        val initial = repo.snapshot(refresh = true)
        settings = XxtReminderSettings(enabled = true, homework = true, notices = false)
        responses.remove("/mooc2/work/list")
        requests.clear()
        assertEquals(listOf("2001:3001:999|new"), poll(repo))
        assertFalse("/notice" in requests)
        assertEquals(initial.notices, repo.cached()!!.notices)
        assertEquals(initial.noticesSyncedAt, repo.cached()!!.noticesSyncedAt)
        requests.clear()
        settings = XxtReminderSettings(enabled = true, homework = false, notices = false)
        assertTrue(poll(repo).isEmpty())
        settings = XxtReminderSettings(enabled = false, homework = true, notices = true)
        assertTrue(poll(repo).isEmpty())
        assertTrue(requests.isEmpty())
    }

    @Test
    fun failedSourceKeepsItsDataAndTimeAndCannotDeliverStaleReminders() = runBlocking {
        val repo = repository()
        val initial = repo.snapshot(refresh = true)
        responses["/courselistdata"] = 503 to "offline"
        notices("fresh")
        assertEquals(listOf("fresh|notice"), poll(repo, allowed = false))
        assertFalse("fresh|notice" in repo.journal())
        val partial = requireNotNull(repo.cached())
        assertEquals(initial.items, partial.items)
        assertEquals(initial.courseCount, partial.courseCount)
        assertEquals(initial.homeworkSyncedAt, partial.homeworkSyncedAt)
        assertTrue(partial.noticesSyncedAt > initial.noticesSyncedAt)
        // 今天页显式刷新仍报告课程错误，不把通知成功当作作业成功。
        assertTrue(runCatching { repo.snapshot(refresh = true) }.exceptionOrNull() is AppError.Network)
        responses.remove("/courselistdata")
        responses["/mooc2/work/list"] = 200 to workHtml(server.port).replace("workId=999", "workId=1001")
        responses["/notice"] = 200 to """{"status":false}"""
        assertEquals(listOf("2001:3001:1001|new"), poll(repo))
        val latest = requireNotNull(repo.cached())
        assertEquals(partial.notices, latest.notices)
        assertEquals(partial.noticesSyncedAt, latest.noticesSyncedAt)
        assertTrue(latest.homeworkSyncedAt > partial.homeworkSyncedAt)
        assertEquals(partial.noticesSyncedAt, latest.syncedAt)
    }

    @Test
    fun firstSuccessfulNoticeSyncAfterFailureReenableAndRebindOnlySeedsHistory() = runBlocking {
        val repo = repository()
        responses["/notice"] = 200 to "not json"
        val failed = repo.snapshot(refresh = true)
        assertEquals(0L, failed.noticesSyncedAt)
        assertTrue(failed.pending.isNotEmpty())
        settings = XxtReminderSettings(enabled = true, homework = false, notices = true)
        notices("old", "older")
        assertTrue(poll(repo).isEmpty())
        assertTrue("old|notice" in repo.journal())
        // 两轮之间关开：提醒中心在写回「开」之前按旧值重置基线。
        settings = XxtReminderSettings(enabled = true, homework = false, notices = false)
        repo.resetDisabledReminderBaselines()
        settings = XxtReminderSettings(enabled = true, homework = false, notices = true)
        notices("during-pause", "old")
        assertTrue(poll(repository()).isEmpty())
        notices("after", "during-pause", "old")
        assertEquals(listOf("after|notice"), poll(repo))
        settings = XxtReminderSettings(enabled = false, homework = false, notices = true)
        assertTrue(poll(repo).isEmpty())
        settings = XxtReminderSettings(enabled = true, homework = false, notices = true)
        notices("during-master-off")
        assertTrue(poll(repo).isEmpty())
        repo.login("another-fixture", "not-a-real-password", remember = false)
        notices("other-account")
        assertTrue(poll(repo).isEmpty())
        assertEquals(setOf("other-account|notice"), repo.journal().keys)
    }

    @Test
    fun manualRefreshWhileDisabledStillLoadsBothAndReopeningCannotReplayThem() = runBlocking {
        settings = XxtReminderSettings(enabled = false, homework = true, notices = true)
        val repo = repository()
        val manual = repo.snapshot(refresh = true)
        assertEquals(1, manual.pending.size)
        assertEquals(1, manual.unreadNotices.size)
        assertTrue(manual.syncedAt > 0L)
        settings = XxtReminderSettings(enabled = true, homework = true, notices = true)
        notices("more", "n1")
        assertTrue(poll(repo).isEmpty())
        assertTrue(repo.journal().keys.containsAll(listOf("2001:3001:999|new", "n1|notice", "more|notice")))
    }

    @Test
    fun legacyEmptySnapshotIsABaselineUnlessItsFirstSyncFailed() = runBlocking {
        settings = XxtReminderSettings(enabled = true, homework = false, notices = true)
        val repo = repository()
        cache.values["xxt.homework"] = """{"syncedAt":1000,"courseCount":1}"""
        notices("after-empty")
        assertEquals(listOf("after-empty|notice"), poll(repo))
        cache.values["xxt.homework"] = """{"syncedAt":2000,"errors":["学习通通知未更新"]}"""
        notices("history")
        assertTrue(poll(repo).isEmpty())
        assertTrue("history|notice" in repo.journal())
    }

    @Test
    fun trimmingExpiredHomeworkTagsKeepsPreviouslyDeliveredNoticeIds() = runBlocking {
        settings = XxtReminderSettings(enabled = true, homework = false, notices = true)
        val repo = repository()
        cache.values["xxt.reminder.journal"] = """{"outside|notice":1,"old|h24":1}"""
        repo.markReminded(listOf("recent" to "notice"), XxtHomeworkSnapshot())
        assertEquals(setOf("outside|notice", "recent|notice"), repo.journal().keys)
        notices()
        assertTrue(poll(repo).isEmpty())
        notices("outside", "new")
        assertEquals(listOf("new|notice"), poll(repo))
    }

    /** 极简 HTTP/1.1 服务：顺序处理、每请求一连接、固定 Set-Cookie。 */
    private class MiniServer(private val routes: (String, String) -> Pair<Int, String>) : AutoCloseable {
        private val socket = ServerSocket(0)
        val port: Int get() = socket.localPort
        private var worker: Thread? = null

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
