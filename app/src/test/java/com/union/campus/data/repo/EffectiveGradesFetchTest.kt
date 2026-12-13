package com.union.campus.data.repo

import com.union.campus.domain.Grade
import com.union.campus.domain.GradesData
import com.union.campus.domain.Semester
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * [fetchEffectiveGrades] 的可注入取数回归：分批并发上限、单学期失败隔离、取消上抛、
 * 空学期不崩、以及回调异常不改判取数结果。用 fake fetch，不依赖 JwClient / 网络 / Android。
 * 项目既有协程测试统一用 runBlocking（无 kotlinx-coroutines-test），这里沿用。
 */
class EffectiveGradesFetchTest {
    private fun semesters(vararg dms: String) = dms.map { Semester(it, it) }

    private fun gradesFor(dm: String) = GradesData(
        dm,
        true,
        listOf(Grade(courseCode = "", courseName = "课-$dm", credits = "2.0", score = "80", gpa = "", category = "必修")),
        0L,
    )

    @Test
    fun concurrencyIsCappedAndTotalRequestsMatchSemesterCount() = runBlocking {
        val dms = listOf("20240", "20241", "20242", "20250", "20251", "20252", "20260")
        val inFlight = AtomicInteger(0)
        val maxInFlight = AtomicInteger(0)
        val calls = AtomicInteger(0)
        val results = fetchEffectiveGrades(
            semesters(*dms.toTypedArray()),
            fetch = { dm ->
                calls.incrementAndGet()
                val now = inFlight.incrementAndGet()
                maxInFlight.updateAndGet { current -> maxOf(current, now) }
                try {
                    delay(30) // 制造重叠，确保并发上限可观测。
                    gradesFor(dm)
                } finally {
                    inFlight.decrementAndGet()
                }
            },
        )
        assertEquals("总请求数应等于学期数", dms.size, calls.get())
        assertEquals(dms.size, results.size)
        assertTrue(
            "并发上限应为 $EFFECTIVE_GRADES_CONCURRENCY，实际峰值 ${maxInFlight.get()}",
            maxInFlight.get() <= EFFECTIVE_GRADES_CONCURRENCY,
        )
        assertTrue("应是分批并行而非旧串行", maxInFlight.get() > 1)
        assertTrue(results.all { it.isSuccess })
        // 结果顺序与入参一致。
        assertEquals(dms, results.map { it.getOrThrow().semesterDm })
    }

    @Test
    fun oneSemesterIoExceptionOnlyFailsThatSlotAndPreservesOrder() = runBlocking {
        val dms = listOf("20240", "20241", "20242")
        val results = fetchEffectiveGrades(
            semesters(*dms.toTypedArray()),
            fetch = { dm ->
                if (dm == "20241") throw IOException("boom")
                gradesFor(dm)
            },
        )
        assertEquals(3, results.size)
        assertTrue(results[0].isSuccess)
        assertTrue(results[1].isFailure)
        assertTrue(results[1].exceptionOrNull() is IOException)
        assertTrue(results[2].isSuccess)
        assertEquals(
            listOf("20240", "20242"),
            listOf(results[0], results[2]).map { it.getOrThrow().semesterDm },
        )
    }

    @Test
    fun cancellationFromFetchPropagatesInsteadOfBeingRecordedAsFailure() = runBlocking {
        try {
            fetchEffectiveGrades(
                semesters("20240", "20241"),
                fetch = { dm ->
                    if (dm == "20241") throw CancellationException("cancel")
                    gradesFor(dm)
                },
            )
            fail("CancellationException 必须整体上抛，不能被吞成 Result.failure")
        } catch (_: CancellationException) {
            // 期望：取消照常上抛。
        }
    }

    @Test
    fun emptySemesterListReturnsEmptyWithoutCalls() = runBlocking {
        var calls = 0
        val results = fetchEffectiveGrades(
            emptyList(),
            fetch = { dm ->
                calls++
                gradesFor(dm)
            },
        )
        assertTrue(results.isEmpty())
        assertEquals(0, calls)
    }

    @Test
    fun throwingCallbackDoesNotTurnSuccessfulSemesterIntoFailure() = runBlocking {
        // 回调已移出取数 try：回调抛异常不得把成功学期改判为 failure。
        val results = fetchEffectiveGrades(
            semesters("20240", "20241"),
            fetch = { dm -> gradesFor(dm) },
            onSemesterLoaded = { data ->
                if (data.semesterDm == "20240") throw RuntimeException("callback boom")
            },
        )
        assertEquals(2, results.size)
        assertTrue(results.all { it.isSuccess })
        assertEquals(listOf("20240", "20241"), results.map { it.getOrThrow().semesterDm })
    }

    @Test
    fun concurrencyConstantIsConservative() {
        // 重要2：并发必须降为命名常量 3，不得残留旧 8 路。
        assertEquals(3, EFFECTIVE_GRADES_CONCURRENCY)
    }
}
