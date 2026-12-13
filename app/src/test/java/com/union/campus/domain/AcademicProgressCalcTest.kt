package com.union.campus.domain

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AcademicProgressCalcTest {
    private val calc = AcademicProgressCalc

    @Test
    fun v3ModelsHaveEmptyDefaultsAndCurrentRequiredFieldRoundTrips() {
        assertEquals("", RemainingCourse().suggestedTermRaw)
        assertEquals(emptyMap<String, String>(), RemainingCourse().raw)
        assertEquals(0.0, AcademicProgressCategory("必修").currentRequiredCredits, 0.0)
        assertEquals(emptyList<AcademicProgressCategory>(), AcademicProgressData().categories)
        assertEquals("", TrainingCourse().code)
        assertEquals(OverdueInfo(0, ""), OverdueInfo())
        val data = AcademicProgressData(
            gradeYearRaw = "2024",
            majorRaw = "示例专业",
            categories = listOf(AcademicProgressCategory(
                name = "必修",
                currentRequiredCredits = 84.5,
                obtainedCredits = 80.5,
                notObtainedCredits = 3.0,
                remainingCourses = listOf(RemainingCourse(name = "示例当前未获课", credits = 3.0, raw = mapOf("xf" to "3.0"))),
            )),
            fetchedAt = 123L,
        )
        val encoded = Json.encodeToString(AcademicProgressData.serializer(), data)
        assertTrue(encoded.contains("currentRequiredCredits"))
        assertFalse(encoded.contains("takenCredits"))
        assertEquals(data, Json.decodeFromString(AcademicProgressData.serializer(), encoded))
        val course = TrainingCourse(name = "示例课程", credits = 3.0, category = "必修", suggestedTermRaw = "2024-2025学年第一学期")
        assertEquals(course, Json.decodeFromString(TrainingCourse.serializer(), Json.encodeToString(TrainingCourse.serializer(), course)))
    }

    @Test
    fun obtainedFractionUsesCurrentRequiredFieldNotObtainedPlusNotObtained() {
        val category = AcademicProgressCategory(
            name = "必修",
            currentRequiredCredits = 99.0,
            obtainedCredits = 80.5,
            notObtainedCredits = 9.0,
            remainingCourses = listOf(RemainingCourse(credits = 2.0)),
        )
        assertEquals(99.0, calc.currentRequiredCredits(category), 0.0)
        assertEquals((80.5 / 99.0).toFloat(), calc.obtainedFraction(category), 0.00001f)
    }

    @Test
    fun obtainedFractionClampsAndDoesNotInventMissingCurrentRequiredCredits() {
        val category = AcademicProgressCategory("必修", currentRequiredCredits = 8.0, obtainedCredits = 10.0)
        assertEquals(1f, calc.obtainedFraction(category), 0f)
        assertEquals(8.0, calc.currentRequiredCredits(category), 0.0)
        assertEquals(10.0, category.obtainedCredits, 0.0)
        assertEquals(0f, calc.obtainedFraction(AcademicProgressCategory("任选", obtainedCredits = 4.0)), 0f)
        assertEquals(0f, calc.obtainedFraction(category.copy(currentRequiredCredits = -2.0)), 0f)
        assertEquals(0f, calc.obtainedFraction(category.copy(obtainedCredits = -2.0)), 0f)
        assertEquals(0f, calc.obtainedFraction(category.copy(obtainedCredits = Double.NaN)), 0f)
        assertEquals(0f, calc.obtainedFraction(category.copy(currentRequiredCredits = Double.POSITIVE_INFINITY)), 0f)
    }

    @Test
    fun totalsKeepOfficialCurrentRequiredAndObtainedSeparateAcrossDynamicCategories() {
        val data = AcademicProgressData(categories = listOf(
            AcademicProgressCategory("必修", currentRequiredCredits = 84.5, obtainedCredits = 84.5),
            AcademicProgressCategory("限选", currentRequiredCredits = 3.0, obtainedCredits = 3.0),
            AcademicProgressCategory("任选", obtainedCredits = 4.0),
            AcademicProgressCategory("环节", currentRequiredCredits = 2.0, obtainedCredits = 2.0),
        ))
        assertEquals(93.5, calc.totalObtained(data), 0.0)
        assertEquals(89.5, calc.totalCurrentRequired(data), 0.0)
        assertEquals(0.0, calc.totalObtained(AcademicProgressData()), 0.0)
        assertEquals(0.0, calc.totalCurrentRequired(AcademicProgressData()), 0.0)
    }

    @Test
    fun dmUsesThreeSlotsAndPreviousSummerCannotCollideWithFollowingAutumn() {
        assertEquals(6078, calc.termIndexFromDm("20260"))
        assertEquals(6079, calc.termIndexFromDm("20261"))
        assertEquals(6080, calc.termIndexFromDm("20262"))
        assertEquals(6079, calc.termIndexFromDm(" 202620261 "))
        assertTrue(calc.termIndexFromDm("20252")!! < calc.termIndexFromDm("20260")!!)
        assertEquals(1, calc.termIndexFromDm("20260")!! - calc.termIndexFromDm("20252")!!)
        listOf("", "2026", "1", "20263", "20260x", "00000", "2026-2027-1").forEach {
            assertNull(it, calc.termIndexFromDm(it))
        }
    }

    @Test
    fun absoluteSuggestedTermsIncludeOfficialSummerAndNormalizeOntoSameDmScale() {
        val autumn = listOf("20260", "2026-2027-1", "2026-2027学年第一学期", "2026学年第一学期", " 2026 学年 第 1 学期 ", "2026—2027 学年度 第一学期", "2026/2027/1", "2026年上学期")
        autumn.forEach { assertEquals(it, calc.termIndexFromDm("20260"), calc.suggestedTermIndex(it)) }
        val spring = listOf("20261", "202620261", "2026-2027-2", "2026学年第二学期", "2026-2027学年春季学期")
        spring.forEach { assertEquals(it, calc.termIndexFromDm("20261"), calc.suggestedTermIndex(it)) }
        val summer = listOf("20262", "2026-2027-3", "2026-2027学年第三学期", "2026学年夏季学期")
        summer.forEach { assertEquals(it, calc.termIndexFromDm("20262"), calc.suggestedTermIndex(it)) }
    }

    @Test
    fun relativeSuggestedTermsUseEnrollmentYearAndThreeSlotsPerSchoolYear() {
        val dmByTerm = listOf("20240", "20241", "20242", "20250", "20251", "20252", "20260", "20261", "20262", "20270")
        dmByTerm.forEachIndexed { index, dm ->
            assertEquals(dm, calc.termIndexFromDm(dm), calc.suggestedTermIndex("第${index + 1}学期", "2024"))
        }
        assertEquals(calc.termIndexFromDm("20242"), calc.suggestedTermIndex("第三学期", "2024"))
        assertEquals(calc.termIndexFromDm("20270"), calc.suggestedTermIndex("第十学期", "2024"))
        assertEquals(calc.termIndexFromDm("20271"), calc.suggestedTermIndex("第十一学期", "2024"))
        assertEquals(calc.termIndexFromDm("20261"), calc.suggestedTermIndex(" 第 八 学期 ", " 2024 "))
    }

    @Test
    fun relativeTermsNeedValidBaseYearAndUnknownOrInconsistentFormsStayUnknown() {
        listOf("", "202", "0000", "待定").forEach { assertNull(calc.suggestedTermIndex("第3学期", it)) }
        listOf("", "1", "2", "大二上", "2026", "2026-2028-1", "2026学年第四学期", "第0学期", "第100学期", "待定", "x20260").forEach {
            assertNull(it, calc.suggestedTermIndex(it, "2024"))
        }
    }

    @Test
    fun currentNotObtainedDetailsStillUseStrictBeforeAndParentCategoryFallbackOnlyForDisplay() {
        val current = calc.termIndexFromDm("20260")!!
        val old = RemainingCourse(name = "示例当前未获课", suggestedTermRaw = "20251")
        assertTrue(calc.isOverdue(old, "专业必修", current))
        assertTrue(calc.isOverdue(old.copy(category = "  "), "必修", current))
        assertFalse(calc.isOverdue(old.copy(suggestedTermRaw = "20260"), "必修", current))
        assertFalse(calc.isOverdue(old.copy(suggestedTermRaw = "20261"), "必修", current))
        assertFalse(calc.isOverdue(old.copy(category = "任选"), "必修", current))
        assertTrue(calc.isOverdue(old.copy(category = "公共必修课"), "任选", current))
        assertTrue(calc.isOverdue(old.copy(suggestedTermRaw = "第3学期"), "必修", current, "2024"))
    }

    @Test
    fun notObtainedDetailSummaryCanParseRelativeTermsWithProgressEnrollmentYear() {
        val data = AcademicProgressData(gradeYearRaw = "2024", categories = listOf(
            AcademicProgressCategory("必修", remainingCourses = listOf(
                RemainingCourse(name = "较晚未获", suggestedTermRaw = "20251"),
                RemainingCourse(name = "最早未获", suggestedTermRaw = "第3学期"),
                RemainingCourse(name = "当前未获", suggestedTermRaw = "20260"),
                RemainingCourse(name = "选修未获", category = "任选", suggestedTermRaw = "20240"),
            )),
        ))
        assertEquals(OverdueInfo(2, "最早未获"), calc.overdueRequired(data, calc.termIndexFromDm("20260")!!))
        assertEquals(OverdueInfo(), calc.overdueRequired(AcademicProgressData(), 6078))
    }

    @Test
    fun notObtainedRequiredCreditsUsesOnlyRequiredCategoriesNotGraduateGapOrDetailSum() {
        val data = AcademicProgressData(categories = listOf(
            AcademicProgressCategory("专业必修", notObtainedCredits = 3.5),
            AcademicProgressCategory("公共必修课", notObtainedCredits = 2.0),
            AcademicProgressCategory("环节", notObtainedCredits = 8.0, remainingCourses = listOf(RemainingCourse(category = "必修", credits = 99.0))),
        ))
        assertEquals(5.5, calc.notObtainedRequiredCredits(data), 0.0)
        assertEquals(0.0, calc.notObtainedRequiredCredits(data.copy(categories = data.categories.takeLast(1))), 0.0)
        assertEquals(0.0, calc.notObtainedRequiredCredits(AcademicProgressData()), 0.0)
    }

    @Test
    fun overduePlanCoursesExcludeEarnedNamesCurrentFutureUnknownAndNonRequiredPractice() {
        val plan = listOf(
            TrainingCourse(name = "已获课", category = "公共课/必修课", suggestedTermRaw = "20240"),
            TrainingCourse(name = "较晚未获", category = "专业必修", suggestedTermRaw = "20251"),
            TrainingCourse(name = "最早未获", category = "必修", suggestedTermRaw = "第3学期"),
            TrainingCourse(name = "当前课", category = "必修", suggestedTermRaw = "20260"),
            TrainingCourse(name = "未来课", category = "必修", suggestedTermRaw = "20261"),
            TrainingCourse(name = "未知课", category = "必修"),
            TrainingCourse(name = "选修课", category = "限选", suggestedTermRaw = "20240"),
            TrainingCourse(name = "非必修环节", category = "集中实践", suggestedTermRaw = "20240"),
            TrainingCourse(name = "必修环节", category = "环节必修", suggestedTermRaw = "20251"),
        )
        val overdue = calc.overduePlanCourses(plan, setOf("已获课"), calc.termIndexFromDm("20260")!!, "2024")
        assertEquals(listOf("最早未获", "较晚未获", "必修环节"), overdue.map { it.name })
        assertTrue(calc.overduePlanCourses(emptyList(), emptySet(), 6078).isEmpty())
    }

    @Test
    fun earnedNameMatchIsExactAfterTrimAndDoesNotUseCourseCodeOrFuzzyMatching() {
        val plan = listOf(
            TrainingCourse(code = "IGNORE", name = " 数据结构 ", category = "必修", suggestedTermRaw = "20250"),
            TrainingCourse(code = "IGNORE", name = "数据结构实验", category = "必修", suggestedTermRaw = "20250"),
            TrainingCourse(name = " ", category = "必修", suggestedTermRaw = "20250"),
        )
        assertEquals(listOf("数据结构实验"), calc.overduePlanCourses(plan, setOf(" 数据结构 "), 6078).map { it.name })
    }

    @Test
    fun todoUsesTrainingPlanEvenWhenCurrentNotObtainedAndDetailsAreZero() {
        val data = AcademicProgressData(gradeYearRaw = "2024", categories = listOf(AcademicProgressCategory("必修")))
        val plan = listOf(TrainingCourse(name = "方案落后课", category = "必修", suggestedTermRaw = "第3学期"))
        assertEquals("方案落后课", calc.todoItem(data, plan, emptySet(), 6078)?.subtitle)
        assertNull(calc.todoItem(data, plan, setOf("方案落后课"), 6078))
    }

    @Test
    fun positiveCurrentNotObtainedProducesTodoEvenWhenPlanIsParseableWithoutOverdueCourses() {
        val data = AcademicProgressData(categories = listOf(AcademicProgressCategory("必修", notObtainedCredits = 3.5)))
        val currentPlan = listOf(TrainingCourse(name = "当前课", category = "必修", suggestedTermRaw = "20260"))
        assertEquals("必修当前未获 3.5 学分", calc.todoItem(data, currentPlan, emptySet(), 6078)?.title)
        assertEquals("必修当前未获 3.5 学分", calc.todoItem(data, currentPlan, emptySet(), null)?.title)
        assertEquals("查看学业进展", calc.todoItem(data, emptyList(), emptySet(), 6078)?.subtitle)
        assertNull(calc.todoItem(AcademicProgressData(), emptyList(), emptySet(), null))
    }
}
