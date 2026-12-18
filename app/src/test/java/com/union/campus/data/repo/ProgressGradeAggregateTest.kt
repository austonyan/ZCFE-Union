package com.union.campus.data.repo

import com.union.campus.MemoryEntityCache
import com.union.campus.domain.Grade
import com.union.campus.domain.GradesData
import com.union.campus.domain.Semester
import com.union.campus.domain.SemesterGradePoint
import java.io.IOException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.builtins.ListSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 学业进展单次全学期聚合与趋势只读缓存：一次取数同时产出已修名与趋势点，
 * 单学期失败隔离为缺口，缓存不完整时不冒充完整趋势。用 fake fetch / 内存缓存，不依赖网络。
 */
class ProgressGradeAggregateTest {

    private fun semesters(vararg dms: String) = dms.map { Semester(it, it) }

    private fun gradesFor(dm: String) = GradesData(
        dm,
        true,
        listOf(
            Grade(
                courseCode = "",
                courseName = "课-$dm",
                credits = "2.0",
                score = "80",
                gpa = "",
                category = "必修",
            ),
        ),
        0L,
    )

    private fun emptyGrades(dm: String) = GradesData(dm, true, emptyList(), 0L)

    @Test
    fun aggregateFetchesEachSemesterOnceAndKeepsFailedSemesterAsGap() = runBlocking {
        val semesters = semesters("20240", "20241", "20242")
        // 取数与回调在最多 3 路 IO 协程里并发执行，断言集合必须线程安全。
        val calls = java.util.Collections.synchronizedList(mutableListOf<String>())
        val earnedCallbacks = java.util.Collections.synchronizedList(mutableListOf<Set<String>>())
        val pointCallbacks = java.util.Collections.synchronizedList(mutableListOf<SemesterGradePoint>())

        val aggregate = aggregateProgressGrades(
            semesters = semesters,
            fetch = { dm ->
                calls += dm
                if (dm == "20241") throw IOException("boom")
                gradesFor(dm)
            },
            onSemesterEarnedNames = { earnedCallbacks += it },
            onSemesterGradePoint = { pointCallbacks += it },
        )

        // 每个学期恰好一次请求：趋势没有触发第二次全学期取数。
        assertEquals(3, calls.size)
        assertEquals(semesters.map { it.dm }.toSet(), calls.toSet())

        // 两个成功学期增量回调已修名与趋势点；失败学期不回调点。
        assertEquals(2, earnedCallbacks.size)
        assertEquals(setOf("20240", "20242"), pointCallbacks.map { it.semesterDm }.toSet())

        // 部分成功：complete=false，只并入成功学期的及格名。
        val earned = requireNotNull(aggregate.earned)
        assertFalse(earned.complete)
        assertEquals(setOf("课-20240", "课-20242"), earned.names)

        // 趋势仍覆盖全部学期，失败学期保留缺口点，排序稳定。
        assertEquals(listOf("20240", "20241", "20242"), aggregate.trend.map { it.semesterDm })
        assertTrue(aggregate.trend[1].failed)
        assertNull(aggregate.trend[1].gpa)
        assertFalse(aggregate.trend[0].failed)
        assertEquals(3.0, aggregate.trend[0].gpa!!, 0.0001)
        assertEquals(80.0, aggregate.trend[0].weightedAverage!!, 0.0001)
        assertEquals(2.0, aggregate.trend[0].earnedCredits, 0.0001)
    }

    @Test
    fun allSemestersFailingReturnsNullEarnedAndAllGapTrend() = runBlocking {
        val aggregate = aggregateProgressGrades(
            semesters = semesters("20240", "20241"),
            fetch = { throw IOException("offline") },
        )

        assertNull(aggregate.earned)
        assertEquals(listOf("20240", "20241"), aggregate.trend.map { it.semesterDm })
        assertTrue(aggregate.trend.all { it.failed })
    }

    @Test
    fun emptySemesterDictionaryMakesNoRequestsAndNoTrend() = runBlocking {
        var calls = 0
        val aggregate = aggregateProgressGrades(
            semesters = emptyList(),
            fetch = {
                calls++
                gradesFor(it)
            },
        )

        assertEquals(0, calls)
        assertNull(aggregate.earned)
        assertTrue(aggregate.trend.isEmpty())
    }

    @Test
    fun missingResultsAreTreatedAsGapsNotKnownEmptySemesters() {
        val trend = progressGradeTrend(
            semesters = semesters("20240", "20241", "20242"),
            results = listOf(Result.success(gradesFor("20240"))),
        )

        assertEquals(listOf("20240", "20241", "20242"), trend.map { it.semesterDm })
        assertFalse(trend[0].failed)
        assertTrue(trend[1].failed)
        assertTrue(trend[2].failed)
    }

    @Test
    fun cachedTrendNeedsEveryEffectiveSemesterSnapshotAndNeverWrites() {
        val cache = MemoryEntityCache(now = { 1L })
        assertNull(readCachedGradeTrend(cache))

        cache.write("jw.semesters", ListSerializer(Semester.serializer()), semesters("20240", "20241"))
        cache.write("jw.grades.20240.1", GradesData.serializer(), gradesFor("20240"))
        // 原始成绩缓存不能补有效成绩缺失。
        cache.write("jw.grades.20241.0", GradesData.serializer(), GradesData("20241", false, listOf(), 0L))
        assertNull(readCachedGradeTrend(cache))

        cache.write("jw.grades.20241.1", GradesData.serializer(), gradesFor("20241"))
        val writes = cache.writes
        val trend = requireNotNull(readCachedGradeTrend(cache))

        assertEquals(listOf("20240", "20241"), trend.map { it.semesterDm })
        assertEquals(listOf("24 秋", "25 春"), trend.map { it.label })
        assertEquals(3.0, trend[0].gpa!!, 0.0001)
        assertEquals(2.0, trend[0].earnedCredits, 0.0001)
        assertEquals(writes, cache.writes)
        assertTrue(cache.readKeys.none { it.endsWith(".0") })
    }

    @Test
    fun cachedTrendRejectsWrongSemesterUnderEffectiveKey() {
        val cache = MemoryEntityCache(now = { 1L })
        cache.write("jw.semesters", ListSerializer(Semester.serializer()), semesters("20240"))
        cache.write("jw.grades.20240.1", GradesData.serializer(), GradesData("20241", true, listOf(), 0L))
        assertNull(readCachedGradeTrend(cache))
    }

    @Test
    fun completeCacheWithOnlyEmptySemestersReturnsEmptyTrendNotNull() {
        val cache = MemoryEntityCache(now = { 1L })
        cache.write("jw.semesters", ListSerializer(Semester.serializer()), semesters("20240"))
        cache.write("jw.grades.20240.1", GradesData.serializer(), emptyGrades("20240"))
        val trend = requireNotNull(readCachedGradeTrend(cache))
        assertTrue(trend.isEmpty())
    }
}