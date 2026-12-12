package com.union.campus.data.repo

import com.union.campus.data.store.EntityCache
import com.union.campus.data.store.EntityStore
import com.union.campus.domain.Grade
import com.union.campus.domain.GradesData
import com.union.campus.domain.Semester
import kotlinx.serialization.KSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AcademicProgressEarnedNamesTest {
    private class Cache : EntityCache {
        private val entries = mutableMapOf<String, EntityStore.Entry<*>>()
        val reads = mutableListOf<String>()
        var writes = 0
        var removals = 0

        fun put(key: String, value: Any) {
            entries[key] = EntityStore.Entry(value, 1L) // 过期时间不影响只读缓存。
        }

        @Suppress("UNCHECKED_CAST")
        override fun <T> read(key: String, serializer: KSerializer<T>): EntityStore.Entry<T>? {
            reads += key
            return entries[key] as? EntityStore.Entry<T>
        }

        override fun <T> write(key: String, serializer: KSerializer<T>, data: T) { writes++ }
        override fun remove(key: String) { removals++ }
        override fun removeByPrefix(prefix: String) { removals++ }
    }

    private fun grade(name: String, score: String = "80", gpa: String = "") = Grade(
        courseCode = "not-used",
        courseName = name,
        credits = "3.0",
        score = score,
        gpa = gpa,
        category = "必修",
    )

    @Test
    fun effectivePassedNameSetUsesSameNumericTextMakeupAndGpaRulesAsGradesPage() {
        val data = listOf(
            GradesData("20240", true, listOf(
                grade(" 数字及格 ", "60"),
                grade("优秀课", "优秀"),
                grade("合格课", "合格"),
                grade("绩点回退课", "", "1.0"),
                grade("挂科", "59"),
                grade("不合格", "不合格"),
                grade("缺考", "缺考", "4.0"),
                grade("缓考", "缓考", "4.0"),
                grade("未知", "待定"),
                grade("未知课程"),
                grade(" "),
            ), 0L),
            GradesData("20241", true, listOf(grade("数字及格", "90"), grade("补考后有效通过", "通过")), 0L),
            GradesData("20241", false, listOf(grade("原始成绩独有", "100"), grade("补考后有效通过", "0")), 0L),
        )
        assertEquals(setOf("数字及格", "优秀课", "合格课", "绩点回退课", "补考后有效通过"), academicEarnedCourseNames(data))
        assertTrue(academicEarnedCourseNames(emptyList()).isEmpty())
    }

    @Test
    fun cacheReadNeedsSemesterListAndEveryEffectiveSemesterSnapshot() {
        val cache = Cache()
        assertNull(readCachedAcademicEarnedCourseNames(cache))
        cache.put("jw.semesters", listOf(Semester("20240", "入学秋"), Semester("20241", "入学春")))
        cache.put("jw.grades.20240.1", GradesData("20240", true, listOf(grade("秋课")), 0L))
        cache.put("jw.grades.20241.0", GradesData("20241", false, listOf(grade("原始春课")), 0L))
        assertNull(readCachedAcademicEarnedCourseNames(cache)) // 原始成绩缓存不能补有效成绩缺失。
        cache.put("jw.grades.20241.1", GradesData("20241", true, listOf(grade("春课")), 0L))
        assertEquals(setOf("秋课", "春课"), readCachedAcademicEarnedCourseNames(cache))
        assertTrue(cache.reads.none { it.endsWith(".0") })
        assertEquals(0, cache.writes)
        assertEquals(0, cache.removals)
    }

    @Test
    fun wrongSemesterOrRawDataUnderEffectiveKeyIsNotACompleteSnapshot() {
        val cache = Cache()
        cache.put("jw.semesters", listOf(Semester("20240", "入学秋")))
        cache.put("jw.grades.20240.1", GradesData("20241", true, listOf(grade("错学期")), 0L))
        assertNull(readCachedAcademicEarnedCourseNames(cache))
        cache.put("jw.grades.20240.1", GradesData("20240", false, listOf(grade("原始误存")), 0L))
        assertNull(readCachedAcademicEarnedCourseNames(cache))
    }

    @Test
    fun completeKnownEmptyGradeCacheIsEmptySetButUnknownSemesterListIsNull() {
        val cache = Cache()
        cache.put("jw.semesters", emptyList<Semester>())
        assertNull(readCachedAcademicEarnedCourseNames(cache))
        cache.put("jw.semesters", listOf(Semester("20240", "入学秋")))
        cache.put("jw.grades.20240.1", GradesData("20240", true, emptyList(), 0L))
        assertEquals(emptySet<String>(), readCachedAcademicEarnedCourseNames(cache))
    }

    @Test
    fun duplicateAndBlankSemesterDictionaryEntriesNeverCreateExtraReads() {
        val cache = Cache()
        cache.put("jw.semesters", listOf(Semester("", "坏条目"), Semester("20240", "入学秋"), Semester("20240", "重复")))
        cache.put("jw.grades.20240.1", GradesData("20240", true, listOf(grade("有效课")), 0L))
        assertEquals(setOf("有效课"), readCachedAcademicEarnedCourseNames(cache))
        assertEquals(listOf("jw.semesters", "jw.grades.20240.1"), cache.reads)
    }
}
