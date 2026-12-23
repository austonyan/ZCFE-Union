package com.union.campus

import com.union.campus.data.remote.jw.JwClient
import com.union.campus.data.remote.jw.JwEndpoints
import com.union.campus.data.remote.jw.UnionCookieJar
import com.union.campus.data.remote.xxt.XxtClient
import com.union.campus.data.remote.xxt.XxtEndpoints
import com.union.campus.data.repo.JwRepository
import com.union.campus.data.repo.JwRepositorySettings
import com.union.campus.data.repo.TodoRepository
import com.union.campus.data.repo.TodoSettingsAccess
import com.union.campus.data.repo.TodoSnapshot
import com.union.campus.data.repo.TodoSource
import com.union.campus.data.repo.XxtRepository
import com.union.campus.data.store.CredentialAccess
import com.union.campus.data.store.CredentialStore
import com.union.campus.domain.LowElectricSettings
import com.union.campus.domain.XxtReminderSettings
import java.net.URLDecoder
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Real Todo -> JW/XXT repositories -> clients -> concurrent loopback HTTP, no fake JW. */
class TodoRepository075IntegrationTest {
    @Test fun successfulEmptyEvaluationPermanentlyClearsBaselineAcrossAnotherSourcesFailure() = runBlocking {
        Fixture().use { f ->
            f.login("account-a")
            f.evaluations = pending(1)
            assertEquals(listOf("evaluation"), f.todos().types())

            f.evaluations = EMPTY
            f.failHomework = true
            val second = f.todos()
            assertEquals(setOf(TodoSource.Homework), second.errors.map { it.source }.toSet())
            assertTrue(second.items.isEmpty())

            f.failHomework = false
            f.failEvaluation = true
            val third = f.todos()
            assertEquals(setOf(TodoSource.Evaluation), third.errors.map { it.source }.toSet())
            assertTrue("本来源成功空已永久替换基线，后来失败不得复活旧评教", third.items.isEmpty())
        }
    }

    @Test fun successfulEmptyHomeworkPermanentlyClearsBaselineAcrossEvaluationFailure() = runBlocking {
        Fixture().use { f ->
            f.login("account-a")
            f.hasHomework = true
            assertEquals(listOf("homework"), f.todos().types())

            f.hasHomework = false
            f.failEvaluation = true
            val second = f.todos()
            assertEquals(setOf(TodoSource.Evaluation), second.errors.map { it.source }.toSet())
            assertTrue(second.items.isEmpty())

            f.failEvaluation = false
            f.failHomework = true
            val third = f.todos()
            assertEquals(setOf(TodoSource.Homework), third.errors.map { it.source }.toSet())
            assertTrue("作业成功空以后，本来源失败也不能复活旧作业", third.items.isEmpty())
        }
    }

    @Test fun logoutAndBindBDiscardsAEvaluationAndFallbackWithoutRefreshingB() = runBlocking {
        Fixture().use { f ->
            f.login("account-a")
            f.evaluations = pending(1)
            assertEquals(listOf("evaluation"), f.todos().types())
            f.jw.logout()
            f.login("account-b")
            assertTrue("B只读缓存不能得到A评教", f.todos(refresh = false).items.isEmpty())
            f.failEvaluation = true
            assertTrue("B刷新失败也不能沿用A的成功基线", f.todos().items.isEmpty())
        }
    }

    @Test fun externalAuthoritativeEmptyCacheClearsFallbackOnCacheReadAndLaterFailure() = runBlocking {
        Fixture().use { f ->
            f.login("account-a")
            f.hasHomework = true
            assertEquals(listOf("homework"), f.todos().types())
            f.hasHomework = false
            assertTrue("外部同步成功空", f.xxt.snapshot(refresh = true).items.isEmpty())
            assertTrue("返回今天页只读缓存", f.todos(refresh = false).items.isEmpty())
            f.failHomework = true
            val failed = f.todos()
            assertEquals(setOf(TodoSource.Homework), failed.errors.map { it.source }.toSet())
            assertTrue("权威空缓存必须永久作废旧待办兜底", failed.items.isEmpty())
            f.clearHomeworkCache()
            assertTrue("空基线已记住，之后缓存缺失也不能复活旧项", f.todos().items.isEmpty())
        }
    }

    @Test fun failedRefreshReadsExternalEmptyCacheEvenWithoutIntermediateCacheAggregation() = runBlocking {
        Fixture().use { f ->
            f.login("account-a")
            f.hasHomework = true
            assertEquals(listOf("homework"), f.todos().types())
            f.hasHomework = false
            f.xxt.snapshot(refresh = true)
            f.failHomework = true
            assertTrue("不能要求外部成功空后先调用一次localTodos(false)", f.todos().items.isEmpty())
        }
    }

    @Test fun missingCacheIsNotAnAuthoritativeEmptySnapshot() = runBlocking {
        Fixture().use { f ->
            f.login("account-a")
            f.hasHomework = true
            assertEquals(listOf("homework"), f.todos().types())
            f.clearHomeworkCache()
            assertTrue(f.todos(refresh = false).items.isEmpty())
            f.failHomework = true
            assertEquals("缓存缺失不等于成功空，真正失败仍允许兜底", listOf("homework"), f.todos().types())
        }
    }

    @Test fun externalProgressCacheWithoutTodoInvalidatesOldProgressFallback() = runBlocking {
        Fixture().use { f ->
            f.login("account-a")
            f.settings.remindAcademicProgress.value = true
            f.progressResponse = """{"result":{"xdqk":[{"lb":"必修","dqwhxf":3.5}]}}"""
            assertEquals(listOf("progress"), f.todos().types())
            f.progressResponse = """{"result":{"xdqk":[]}}"""
            assertTrue(f.jw.academicProgress(forceRefresh = true).categories.isEmpty())
            assertTrue(f.todos(refresh = false).items.isEmpty())
            f.progressResponse = "<html>progress unavailable</html>"
            val failed = f.todos()
            assertEquals(setOf(TodoSource.Progress), failed.errors.map { it.source }.toSet())
            assertTrue("学业进展权威空缓存也必须作废本来源旧兜底", failed.items.isEmpty())
        }
    }

    @Test fun delayedAResponseAfterBLoginCannotEnterReturnOrOverwriteBInMemoryCaches() = runBlocking {
        Fixture().use { f ->
            f.login("account-a")
            f.evaluations = pending(1)
            assertEquals("1 门课程待评", f.todos().items.single().title)
            val gate = Gate()
            f.evaluationGate.set(gate)
            val delayedA = async(Dispatchers.IO) { f.todos() }
            try {
                gate.entered.await075()
                f.jw.logout()
                f.login("account-b")
                assertTrue(f.todos(refresh = false).items.isEmpty())
                f.evaluations = pending(2)
                assertEquals("2 门课程待评", f.todos().items.single().title)
            } finally {
                gate.release.countDown()
            }
            assertTrue("A迟到调用本身不返回旧数据", delayedA.await().items.isEmpty())
            assertEquals("迟到A不能覆盖B的lastEvaluations", "2 门课程待评", f.todos(refresh = false).items.single().title)
            f.failEvaluation = true
            assertEquals("迟到A不能覆盖B的失败兜底基线", "2 门课程待评", f.todos().items.single().title)
        }
    }

    @Test fun sameAccountRealReloginStartsNewTodoGeneration() = runBlocking {
        Fixture().use { f ->
            f.login("account-a")
            f.evaluations = pending(1)
            assertEquals(listOf("evaluation"), f.todos().types())
            val before = f.jw.todoSessionToken()
            f.login("account-a")
            assertNotEquals(before, f.jw.todoSessionToken())
            assertTrue(f.todos(refresh = false).items.isEmpty())
            f.failEvaluation = true
            assertTrue(f.todos().items.isEmpty())
        }
    }

    @Test fun legitimateFailedSourcesRetainOnlyTheirOwnBoundEnabledUnexpiredBaseline() = runBlocking {
        Fixture().use { f ->
            f.login("account-a")
            f.evaluations = pending(1)
            f.hasHomework = true
            assertEquals(setOf("evaluation", "homework"), f.todos().types().toSet())
            f.failEvaluation = true
            f.failHomework = true
            assertEquals(setOf("evaluation", "homework"), f.todos().types().toSet())

            f.settings.remindEvaluation.value = false
            assertEquals(listOf("homework"), f.todos().types())
            assertTrue("同账号仍绑定，但作业已到期也不能兜底", f.todos(now = System.currentTimeMillis() + 3 * 86_400_000L).items.isEmpty())
            f.settings.remindEvaluation.value = true
            f.jw.logout()
            assertEquals(listOf("homework"), f.todos().types())
            f.xxt.logout()
            assertTrue(f.todos().items.isEmpty())
        }
    }

    @Test fun failedAndCancelledRealJwLoginInvalidateOldTokenAndHideTransitionFromTodo() = runBlocking {
        Fixture().use { f ->
            f.login("account-a")
            f.evaluations = pending(1)
            f.todos()
            val first = f.jw.todoSessionToken()
            val rejectedGate = Gate()
            f.loginGate.set(rejectedGate)
            f.rejectLogin = true
            val rejected = async(Dispatchers.IO) { runCatching { f.login("account-b") }.exceptionOrNull() }
            try {
                rejectedGate.entered.await075()
                assertNull(f.jw.todoSessionToken())
                assertTrue(f.todos(refresh = false).items.isEmpty())
            } finally { rejectedGate.release.countDown() }
            assertNotNull(rejected.await())
            val afterFailure = f.jw.todoSessionToken()
            assertNotNull(afterFailure)
            assertNotEquals(first, afterFailure)
            assertTrue(f.todos(refresh = false).items.isEmpty())

            f.rejectLogin = false
            val cancelledGate = Gate()
            f.loginGate.set(cancelledGate)
            val cancelled = async(Dispatchers.IO, start = CoroutineStart.DEFAULT) { f.login("account-b") }
            try {
                cancelledGate.entered.await075()
                assertNull(f.jw.todoSessionToken())
                cancelled.cancel()
            } finally { cancelledGate.release.countDown() }
            withTimeout(10_000) { cancelled.join() }
            assertTrue(cancelled.isCancelled)
            assertNotNull(f.jw.todoSessionToken())
            assertNotEquals(first, f.jw.todoSessionToken())
            assertNotEquals(afterFailure, f.jw.todoSessionToken())
            assertTrue(f.todos(refresh = false).items.isEmpty())
        }
    }

    private fun TodoSnapshot.types() = items.map { it.type }

    private class Gate {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        fun hold() { entered.countDown(); release.await075() }
    }

    private class Settings : TodoSettingsAccess, JwRepositorySettings {
        override val remindEnabled = MutableStateFlow(true)
        override val remindEvaluation = MutableStateFlow(true)
        override val remindExam = MutableStateFlow(false)
        override val remindAcademicProgress = MutableStateFlow(false)
        override val remindLowElectric = MutableStateFlow(false)
        override val remindXxtHomework = MutableStateFlow(true)
        override val lowElectricSettings = MutableStateFlow(LowElectricSettings())
        override val currentSemesterDm = MutableStateFlow("20260")
        override suspend fun setCurrentSemesterDm(value: String) { currentSemesterDm.value = value }
        override suspend fun setFirstWeekStart(value: Long) { error("not a timetable test") }
    }

    private class Fixture : AutoCloseable {
        val settings = Settings()
        @Volatile var evaluations = EMPTY
        @Volatile var failEvaluation = false
        @Volatile var failHomework = false
        @Volatile var hasHomework = false
        @Volatile var rejectLogin = false
        @Volatile var progressResponse = """{"result":{"xdqk":[]}}"""
        val evaluationGate = AtomicReference<Gate?>()
        val loginGate = AtomicReference<Gate?>()
        private val credentials = object : CredentialAccess {
            @Volatile private var value = CredentialStore.Credentials(xxtAccount = "fixture-xxt", xxtCookies = "JSESSIONID=fixture")
            override fun load() = value
            override fun save(credentials: CredentialStore.Credentials) { value = credentials }
        }
        private val server = LocalHttp075Fixture { request ->
            val response = when (request.path) {
                "/auth/login" -> if (request.method == "GET") {
                    LocalHttp075Fixture.Response("""<input id="pwdEncryptSalt" value="0123456789abcdef"><input id="execution" value="fixture">""")
                } else {
                    loginGate.getAndSet(null)?.hold()
                    val username = request.body.split('&').first { it.startsWith("username=") }.substringAfter('=')
                    if (rejectLogin) LocalHttp075Fixture.Response("""<span id="msg">账号或密码错误</span>""")
                    else LocalHttp075Fixture.Response("ok", headers = listOf("Set-Cookie: JSESSIONID=${URLDecoder.decode(username, "UTF-8")}; Path=/"))
                }
                "/auth/checkNeedCaptcha.htl" -> LocalHttp075Fixture.Response("""{"isNeed":false}""")
                "/frame/homes.html" -> LocalHttp075Fixture.Response("KINGOSOFT")
                "/wap/getxnxq_xl.action" -> LocalHttp075Fixture.Response("""{"resultSet":[{"dm":"20260","mc":"fixture","dqxq":"1"}]}""")
                "/wap/getXqjs.action" -> LocalHttp075Fixture.Response(progressResponse)
                "/wap/getPyfa.action", "/wap/MyCourseScore.action" -> LocalHttp075Fixture.Response(EMPTY)
                "/wap/getJxpj_wjs.action" -> {
                    val captured = evaluations
                    val fail = failEvaluation
                    evaluationGate.getAndSet(null)?.hold()
                    LocalHttp075Fixture.Response(if (fail) "fixture unavailable" else captured)
                }
                "/xxt/base" -> LocalHttp075Fixture.Response("<title>个人空间</title><script>var fid = '427';</script>")
                "/xxt/courses" -> if (failHomework) LocalHttp075Fixture.Response("offline", 503)
                    else LocalHttp075Fixture.Response(if (hasHomework) courseHtml() else "")
                "/xxt/middle" -> LocalHttp075Fixture.Response("""<input id="enc" value="E"><input id="openc" value="O"><input id="workEnc" value="W">""")
                "/xxt/works" -> LocalHttp075Fixture.Response("""<ul><li class="clearfix" goTask="true" data="${requestRoot(request)}/xxt/detail?workId=9001"><p class="overHidden2">fixture work</p><p class="status">未提交</p></li></ul>""")
                "/xxt/detail" -> {
                    val deadline = java.time.LocalDateTime.now().plusDays(1).format(java.time.format.DateTimeFormatter.ofPattern("MM-dd HH:mm"))
                    LocalHttp075Fixture.Response("<p>作答时间：01-01 00:00 至 $deadline</p>")
                }
                "/xxt/notices" -> LocalHttp075Fixture.Response("""{"status":true,"notices":{"lastPage":true,"list":[]}}""")
                else -> error("unexpected local endpoint ${request.path}")
            }
            response
        }
        val jw = JwRepository(
            JwClient(UnionCookieJar(), JwEndpoints("${server.root}/auth", server.root)),
            MemoryEntityCache(now = { System.currentTimeMillis() }), credentials, settings,
        )
        private val xxtCache = MemoryEntityCache(now = { System.currentTimeMillis() })
        fun clearHomeworkCache() = xxtCache.remove("xxt.homework")
        val xxt = XxtRepository(
            XxtClient(endpoints = XxtEndpoints(
                login = "${server.root}/xxt/login", base = "${server.root}/xxt/base", courseList = "${server.root}/xxt/courses",
                courseMiddle = "${server.root}/xxt/middle", workList = "${server.root}/xxt/works",
                notices = "${server.root}/xxt/notices", noticeReferer = "${server.root}/xxt/notices",
            )), xxtCache, credentials,
        ) { XxtReminderSettings(true, true, true) }
        private val todo = TodoRepository(jw, xxt, settings)
        suspend fun login(account: String) { jw.login(account, "synthetic-password") }
        suspend fun todos(refresh: Boolean = true, now: Long = System.currentTimeMillis()) =
            withTimeout(20_000) { todo.localTodos(refresh, now) }
        override fun close() {
            evaluationGate.getAndSet(null)?.release?.countDown()
            loginGate.getAndSet(null)?.release?.countDown()
            server.close()
        }
        private fun requestRoot(request: LocalHttp075Fixture.Request) = "http://${request.headers.getValue("host") }"
        private fun courseHtml() = """<div class="course"><a href="https://mooc1.chaoxing.com/visit/stucoursemiddle?courseid=2001&amp;clazzid=3001&amp;cpi=1"><span class="course-name" title="fixture">fixture</span></a></div>"""
    }

    companion object {
        private const val EMPTY = """{"resultSet":[]}"""
        private fun pending(count: Int) = """{"resultSet":[{"xnxqdm":"20260","pjlcdm":"fixture","kcSet":[""" +
            (1..count).joinToString(",") { """{"kcdm":"fixture-$it","kcmc":"course-$it","zt":"0"}""" } + "]}]}"
    }
}
