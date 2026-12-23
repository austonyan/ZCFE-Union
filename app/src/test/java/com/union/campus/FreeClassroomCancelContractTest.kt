package com.union.campus

import com.union.campus.core.AppError
import com.union.campus.data.remote.readCancellable
import com.union.campus.data.repo.ClassroomQueries
import com.union.campus.data.repo.RepositorySessionIdentity
import com.union.campus.domain.FreeClassroom
import com.union.campus.ui.screens.life.ClassroomResults
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart.UNDISPATCHED
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Call
import okhttp3.EventListener
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test

class FreeClassroomCancelContractTest {
    private val identity = RepositorySessionIdentity()
    private val account = identity.snapshot { "a" }!!

    // 在应用拦截器终止请求，真实 OkHttp Call 不会触达 DNS 或外网。
    private class FakeHttp {
        val calls = AtomicInteger()
        val started = CompletableDeferred<Call>()
        val cancelled = CompletableDeferred<Unit>()
        val release = CountDownLatch(1)
        private val client = OkHttpClient.Builder()
            .eventListener(object : EventListener() {
                override fun canceled(call: Call) { cancelled.complete(Unit) }
            })
            .addInterceptor { chain ->
                calls.incrementAndGet()
                started.complete(chain.call())
                release.await(5, TimeUnit.SECONDS)
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(200).message("OK").body("101".toResponseBody()).build()
            }.build()
        val queries = ClassroomQueries { _, _ ->
            val request = Request.Builder().url("https://example.invalid/").build()
            listOf(FreeClassroom(client.readCancellable(request)))
        }
    }

    @Test fun sharedCallSurvivesOneCancellationAndIsNotCached() = runBlocking {
        val http = FakeHttp()
        val first = async(start = UNDISPATCHED) { http.queries.query(account, "today", "A") }
        val call = withTimeout(5000) { http.started.await() }
        val second = async(start = UNDISPATCHED) { http.queries.query(account, "today", "A") }
        first.cancelAndJoin()
        assertFalse(call.isCanceled())
        http.release.countDown()
        assertEquals("101", second.await().single().name)
        assertEquals(1, http.calls.get())
        http.queries.query(account, "today", "A")
        assertEquals(2, http.calls.get())
    }

    @Test fun lastCancellationReachesOkHttpWithoutWaitingForResponse() = runBlocking {
        val http = FakeHttp()
        try {
            val reader = launch { http.queries.query(account, "today", "A") }
            val call = withTimeout(5000) { http.started.await() }
            reader.cancelAndJoin()
            withTimeout(3000) { http.cancelled.await() }
            assertTrue(call.isCanceled())
        } finally {
            http.release.countDown()
        }
    }

    @Test fun differentAccountsDatesAndBuildingsIssueSeparateCalls() = runBlocking {
        val http = FakeHttp()
        val other = identity.snapshot { "b" }!!
        val jobs = listOf(
            Triple(account, "today", "A"), Triple(other, "today", "A"),
            Triple(account, "tomorrow", "A"), Triple(account, "today", "B"),
        ).map { (session, day, building) ->
            async(start = UNDISPATCHED) { http.queries.query(session, day, building) }
        }
        http.release.countDown()
        jobs.forEach { it.await() }
        assertEquals(4, http.calls.get())
    }

    @Test fun pendingAndRetryOnlyTouchVisibleFailures() = runBlocking {
        val state = ClassroomResults()
        val targets = listOf("A", "B", "C")
        assertTrue(state.pending("today", emptyList()).isEmpty())
        state.load("today", "A") { _, _ -> emptyList() }
        state.load("tomorrow", "A") { _, _ -> listOf(FreeClassroom("201")) }
        for (day in listOf("today", "tomorrow")) {
            for (building in listOf("B", "C")) {
                state.load(day, building) { _, _ -> throw AppError.Network("offline") }
            }
        }
        assertTrue(state.pending("today", targets).isEmpty())
        state.retry(setOf("B" to "today"))
        assertEquals(listOf("B"), state.pending("today", targets))
        assertTrue(state.pending("tomorrow", targets).isEmpty())
        assertEquals(emptyList<FreeClassroom>(), state.results["A" to "today"])
        assertEquals("201", state.results["A" to "tomorrow"]!!.single().name)
    }

    @Test fun cancelledLateSuccessOrFailureCannotOverwriteNewResult() = runBlocking {
        for (fail in listOf(false, true)) {
            val state = ClassroomResults()
            val old = launch(start = UNDISPATCHED) {
                state.load("today", "A") { _, _ ->
                    try {
                        kotlinx.coroutines.awaitCancellation()
                    } catch (_: kotlinx.coroutines.CancellationException) {
                        if (fail) throw AppError.Network("late")
                        listOf(FreeClassroom("late"))
                    }
                }
            }
            old.cancel()
            state.load("today", "A") { _, _ -> listOf(FreeClassroom("new")) }
            old.join()
            assertTrue(old.isCancelled)
            assertTrue(state.failures.isEmpty())
            assertEquals("new", state.results["A" to "today"]!!.single().name)
        }
    }
}
