package com.union.campus.data.repo

import com.union.campus.data.store.EntityCache
import com.union.campus.data.store.EntityStore
import com.union.campus.core.AppError
import com.union.campus.core.userFacingMessage
import com.union.campus.domain.AcademicProgressCalc
import com.union.campus.domain.Grade
import com.union.campus.domain.GradesData
import com.union.campus.domain.Semester
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    fun tolerantAggregationKeepsPassedNamesWhenOneSemesterFetchFails() {
        // 回归真机全学期零 tag：旧聚合对全学期字典顺序 map{ grades }，任一学期请求失败即整体抛错，
        // 页面吞错后已获集合恒为 null。逐学期隔离后，成功学期的及格名仍应进入已获集合供肯定打标。
        val results = listOf(
            Result.success(GradesData("20240", true, listOf(grade("秋课")), 0L)),
            Result.failure(RuntimeException("boom")),
            Result.success(GradesData("20241", true, listOf(grade("春课")), 0L)),
        )
        assertEquals(setOf("秋课", "春课"), academicEarnedCourseNamesTolerant(results))
    }

    @Test
    fun tolerantAggregationIsNullWhenNoSemesterSucceeds() {
        // 全部失败（含字典为空）仍不可用：页面保留 null 的零 tag 降级，不冒充已知空集合。
        assertNull(academicEarnedCourseNamesTolerant(listOf(
            Result.failure(RuntimeException("x")),
            Result.failure(RuntimeException("y")),
        )))
        assertNull(academicEarnedCourseNamesTolerant(emptyList()))
    }

    @Test
    fun strictAggregationThrowsOnAnyFailureAndOnEmptyDictionary() {
        // 今日待办的落后判定需要完整集合：任一失败或字典为空都整体抛错，绝不拿部分/空集合冒充完整。
        val ok = GradesData("20240", true, listOf(grade("秋课")), 0L)
        assertEquals(setOf("秋课"), academicEarnedCourseNamesStrict(1, listOf(Result.success(ok))))
        val failed = runCatching {
            academicEarnedCourseNamesStrict(2, listOf(Result.success(ok), Result.failure(RuntimeException("boom"))))
        }
        assertEquals("boom", failed.exceptionOrNull()?.message)
        assertTrue(runCatching { academicEarnedCourseNamesStrict(0, emptyList()) }.isFailure)
    }

    @Test
    fun emptyCachedSemesterDictionaryIsNeverUsable() {
        // 空字典落盘 30 天会让聚合把「未知」当「已知空」：抽屉显示已修 0/N 且恒零 tag。
        val semesters = listOf(Semester("20240", "入学秋"))
        assertEquals(semesters, usableSemesterCache(semesters, fresh = true))
        assertNull(usableSemesterCache(semesters, fresh = false))
        assertNull(usableSemesterCache(emptyList(), fresh = true))
        assertNull(usableSemesterCache(null, fresh = true))
    }

    @Test
    fun fixturePlanCoursesTagOnlyPassedTheoryCoursesThroughTolerantChain() {
        val element = Json.parseToJsonElement(
            requireNotNull(javaClass.getResource("/academic_progress/pyfa_grouped_anonymous.json")).readText(),
        )
        val courses = parseTrainingPlanCourses(element)
        assertEquals(4, courses.size)
        assertTrue(courses.take(3).none { it.isPractice })
        assertTrue(courses[3].isPractice)
        val earned = academicEarnedCourseNamesTolerant(listOf(
            Result.success(GradesData("20240", true, listOf(
                grade("示例理论必修甲", "88"),
                grade("示例理论选修乙", "55"),
            ), 0L)),
            Result.failure(RuntimeException("unavailable")),
        ))
        assertEquals(setOf("示例理论必修甲"), earned)
        assertTrue(AcademicProgressCalc.isEarnedTrainingCourse(courses[0], earned))
        assertFalse(AcademicProgressCalc.isEarnedTrainingCourse(courses[1], earned))
        assertFalse(AcademicProgressCalc.isEarnedTrainingCourse(courses[2], earned))
        assertFalse(AcademicProgressCalc.isEarnedTrainingCourse(courses[3], earned))
        assertEquals(1, AcademicProgressCalc.earnedTrainingCourseCount(courses, earned))
    }

    @Test
    fun duplicateAndBlankSemesterDictionaryEntriesNeverCreateExtraReads() {
        val cache = Cache()
        cache.put("jw.semesters", listOf(Semester("", "坏条目"), Semester("20240", "入学秋"), Semester("20240", "重复")))
        cache.put("jw.grades.20240.1", GradesData("20240", true, listOf(grade("有效课")), 0L))
        assertEquals(setOf("有效课"), readCachedAcademicEarnedCourseNames(cache))
        assertEquals(listOf("jw.semesters", "jw.grades.20240.1"), cache.reads)
    }

    @Test
    fun tolerantSnapshotMarksCompletenessAndOnlyMergesSuccessfulSemesters() {
        val ok1 = GradesData("20240", true, listOf(grade("秋课")), 0L)
        val ok2 = GradesData("20241", true, listOf(grade("春课")), 0L)
        // 全成功：complete=true，两学期都并入。
        assertEquals(
            EarnedNamesSnapshot(setOf("秋课", "春课"), complete = true),
            academicEarnedSnapshotTolerant(listOf(Result.success(ok1), Result.success(ok2))),
        )
        // 部分失败：complete=false，只并入成功项，不把失败学期当成已知空。
        assertEquals(
            EarnedNamesSnapshot(setOf("秋课"), complete = false),
            academicEarnedSnapshotTolerant(listOf(Result.success(ok1), Result.failure(RuntimeException("boom")))),
        )
        // 全失败/空字典：不可用返回 null（与容忍聚合「无一成功」语义一致）。
        assertNull(academicEarnedSnapshotTolerant(listOf(Result.failure(RuntimeException("x")))))
        assertNull(academicEarnedSnapshotTolerant(emptyList()))
    }

    @Test
    fun strictEmptyDictionaryThrowsUserFacingAppErrorInsteadOfUnknown() {
        val error = runCatching { academicEarnedCourseNamesStrict(0, emptyList()) }.exceptionOrNull()
        assertTrue(error is AppError)
        // 不能落到「操作失败，请稍后重试」（Unknown 兜底文案）。
        assertFalse(error!!.userFacingMessage() == "操作失败，请稍后重试")
        assertTrue(error.userFacingMessage().isNotBlank())
    }

    @Test
    fun semesterListDecisionPrefersFreshFallsBackToStaleOnlyWhenEmptyAndKeepsBothEmptyEmpty() {
        val fresh = listOf(Semester("20261", "新"))
        val stale = listOf(Semester("20260", "旧"))
        // fresh 非空取 fresh。
        assertEquals(fresh, resolveSemesterList(fresh, stale))
        // fresh 空但旧缓存非空回退旧缓存。
        assertEquals(stale, resolveSemesterList(emptyList(), stale))
        // 皆空返空（null stale 同样为空）。
        assertTrue(resolveSemesterList(emptyList(), null).isEmpty())
        assertTrue(resolveSemesterList(emptyList(), emptyList()).isEmpty())
    }
}
