package com.union.campus.domain

import com.union.campus.data.repo.isTodoExpired
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** 直接测试两条待办聚合路径使用的培养方案派生，不只测落后判断而绕过已修过滤与退路选择。 */
class AcademicProgressTodoTest {
    private val current = AcademicProgressCalc.termIndexFromDm("20260")!!

    private fun requiredData(gap: Double = 3.5) = AcademicProgressData(
        categories = listOf(AcademicProgressCategory("必修", notObtainedCredits = gap)),
    )

    private fun requiredCourse(name: String, term: String = "") = TrainingCourse(
        name = name,
        category = "必修",
        suggestedTermRaw = term,
    )

    @Test
    fun parseableCurrentTermWithPositiveGapProducesCurrentNotObtainedTodo() {
        val plan = listOf(requiredCourse("当前必修", "20260"))
        assertEquals("必修当前未获 3.5 学分", AcademicProgressCalc.todoItem(requiredData(), plan, emptySet(), current)?.title)
    }

    @Test
    fun parseableFutureTermWithPositiveGapProducesCurrentNotObtainedTodo() {
        val plan = listOf(requiredCourse("未来必修", "20261"))
        assertEquals("必修当前未获 3.5 学分", AcademicProgressCalc.todoItem(requiredData(), plan, emptySet(), current)?.title)
    }

    @Test
    fun parseableOverdueProducesMainTodoWithEarliestCourseAndStableDeepLink() {
        val plan = listOf(
            requiredCourse("较晚必修", "20251"),
            requiredCourse("最早必修", "20250"),
            requiredCourse("当前必修", "20260"),
        )
        val todo = requireNotNull(AcademicProgressCalc.todoItem(requiredData(), plan, emptySet(), current))
        assertEquals("2 门必修已过建议学期未修", todo.title)
        assertEquals("最早必修", todo.subtitle)
        assertEquals("academic_progress", todo.id)
        assertEquals("jw", todo.source)
        assertEquals("progress", todo.type)
        assertEquals("academic-progress", todo.deepLink)
        assertEquals(0L, todo.deadlineAt)
        assertFalse(isTodoExpired(todo, LocalDate.of(2030, 1, 1)))
    }

    @Test
    fun noParseableRequiredSuggestedTermWithGapProducesFallbackTodo() {
        val plan = listOf(
            requiredCourse("相对学期必修", "第3学期"),
            requiredCourse("学期未知必修"),
        )
        val todo = requireNotNull(AcademicProgressCalc.todoItem(requiredData(), plan, emptySet(), current))
        assertEquals("必修当前未获 3.5 学分", todo.title)
        assertEquals("查看学业进展", todo.subtitle)
    }

    @Test
    fun unknownCurrentTermWithGapAllowsFallbackEvenWhenSuggestedTermParses() {
        val plan = listOf(requiredCourse("建议学期可解析", "20250"))
        assertEquals("必修当前未获 3.5 学分", AcademicProgressCalc.todoItem(requiredData(), plan, emptySet(), null)?.title)
    }

    @Test
    fun mixedParseableCurrentOrFutureAndUnknownTermsWithPositiveGapProduceCurrentNotObtainedTodo() {
        listOf("20260", "20261").forEach { term ->
            val plan = listOf(
                requiredCourse("可解析必修", term),
                requiredCourse("相对学期必修", "大二上"),
                requiredCourse("学期未知必修"),
            )
            assertEquals(term, "必修当前未获 3.5 学分", AcademicProgressCalc.todoItem(requiredData(), plan, emptySet(), current)?.title)
        }
    }

    @Test
    fun mixedOverdueAndUnknownTermsCountOnlyParseableOverdueRequiredCourses() {
        val plan = listOf(
            requiredCourse("落后必修", "20251"),
            requiredCourse("学期未知必修"),
            TrainingCourse(name = "选修不计入", category = "任选", suggestedTermRaw = "20250"),
            TrainingCourse(name = "环节不计入", category = "环节", suggestedTermRaw = "20250"),
        )
        val todo = requireNotNull(AcademicProgressCalc.todoItem(requiredData(), plan, emptySet(), current))
        assertEquals("1 门必修已过建议学期未修", todo.title)
        assertEquals("落后必修", todo.subtitle)
    }

    @Test
    fun parseableElectiveTermDoesNotDisableFallbackForUnknownRequiredTerms() {
        val plan = listOf(
            requiredCourse("学期未知必修"),
            TrainingCourse(name = "选修建议学期", category = "任选", suggestedTermRaw = "20261"),
        )
        assertEquals("必修当前未获 3.5 学分", AcademicProgressCalc.todoItem(requiredData(), plan, emptySet(), current)?.title)
    }

    @Test
    fun practiceGapIsNotSilentlyIncludedInRequiredGapFallback() {
        val data = AcademicProgressData(categories = listOf(AcademicProgressCategory("环节", notObtainedCredits = 10.0)))
        assertNull(AcademicProgressCalc.todoItem(data, emptyList(), emptySet(), current))
        assertNull(AcademicProgressCalc.todoItem(data, emptyList(), emptySet(), null))
    }

    @Test
    fun emptyPlanCanUseCurrentNotObtainedFallbackAndClearedAmountRemovesTodo() {
        assertEquals("必修当前未获 3 学分", AcademicProgressCalc.todoItem(requiredData(gap = 3.0), emptyList(), emptySet(), current)?.title)
        assertNull(AcademicProgressCalc.todoItem(requiredData(gap = 0.0), emptyList(), emptySet(), current))
        assertNull(AcademicProgressCalc.todoItem(requiredData(gap = 0.0), emptyList(), emptySet(), null))
        assertNull(AcademicProgressCalc.todoItem(AcademicProgressData(), emptyList(), emptySet(), current))
    }

    @Test
    fun earnedRequiredPlanCourseWithPositiveGapProducesCurrentNotObtainedTodo() {
        val plan = listOf(requiredCourse("已修必修", "20250"))
        assertEquals("必修当前未获 3.5 学分", AcademicProgressCalc.todoItem(requiredData(), plan, setOf("已修必修"), current)?.title)
    }

    @Test
    fun earnedCourseNamesRemoveCompletedCourseBeforeCountingAndChoosingEarliest() {
        val plan = listOf(
            requiredCourse("已修最早必修", "20240"),
            requiredCourse("未修必修", "20251"),
        )
        val todo = requireNotNull(AcademicProgressCalc.todoItem(requiredData(), plan, setOf("已修最早必修"), current))
        assertEquals("1 门必修已过建议学期未修", todo.title)
        assertEquals("未修必修", todo.subtitle)
    }

    @Test
    fun planOverdueCourseIsDetectedEvenWhenProgressHasNoRemainingListOrNotObtainedCredits() {
        val plan = listOf(requiredCourse("方案落后必修", "20251"))
        val todo = requireNotNull(AcademicProgressCalc.todoItem(requiredData(gap = 0.0), plan, emptySet(), current))
        assertEquals("1 门必修已过建议学期未修", todo.title)
        assertEquals("方案落后必修", todo.subtitle)
    }

    @Test
    fun remainingCoursesDoNotReplaceMissingTrainingPlanForOverdueDetection() {
        val data = AcademicProgressData(categories = listOf(
            AcademicProgressCategory(
                name = "必修",
                notObtainedCredits = 3.5,
                remainingCourses = listOf(RemainingCourse(name = "上游剩余课程", suggestedTermRaw = "20250")),
            ),
        ))
        val todo = requireNotNull(AcademicProgressCalc.todoItem(data, emptyList(), emptySet(), current))
        assertEquals("必修当前未获 3.5 学分", todo.title)
    }

    @Test
    fun admissionYearAllowsRelativeSuggestedTermToProduceOverdueTodo() {
        val data = requiredData().copy(gradeYearRaw = "2024")
        val plan = listOf(requiredCourse("相对学期必修", "第3学期"))
        val todo = requireNotNull(AcademicProgressCalc.todoItem(data, plan, emptySet(), current))
        assertEquals("1 门必修已过建议学期未修", todo.title)
        assertEquals("相对学期必修", todo.subtitle)
    }

    @Test
    fun relativeCurrentSuggestedTermWithAdmissionYearAndPositiveGapProducesCurrentNotObtainedTodo() {
        val data = requiredData().copy(gradeYearRaw = "2024")
        val plan = listOf(requiredCourse("当前相对学期必修", "第7学期"))
        assertEquals("必修当前未获 3.5 学分", AcademicProgressCalc.todoItem(data, plan, emptySet(), current)?.title)
    }

    @Test
    fun currentOrFutureRequiredCoursesWithZeroCurrentNotObtainedDoNotProduceTodo() {
        listOf("20260", "20261").forEach { term ->
            val plan = listOf(requiredCourse("未到期必修", term))
            assertNull(term, AcademicProgressCalc.todoItem(requiredData(gap = 0.0), plan, emptySet(), current))
        }
    }

    @Test
    fun otherCategoryCreditsAndFutureRequiredDetailsDoNotTriggerWhenRequiredCurrentNotObtainedIsZero() {
        val data = AcademicProgressData(categories = listOf(
            AcademicProgressCategory(
                name = "必修",
                notObtainedCredits = 0.0,
                remainingCourses = listOf(RemainingCourse(name = "未来必修", credits = 99.0, suggestedTermRaw = "20261")),
            ),
            AcademicProgressCategory("限选", notObtainedCredits = 8.0),
            AcademicProgressCategory("任选", notObtainedCredits = 4.0),
            AcademicProgressCategory("环节", notObtainedCredits = 10.0),
        ))
        val plan = listOf(requiredCourse("未来必修", "20261").copy(credits = 99.0))
        assertNull(AcademicProgressCalc.todoItem(data, plan, emptySet(), current))
        assertNull(AcademicProgressCalc.todoItem(data, plan, emptySet(), null))
    }

    @Test
    fun previousSummerIsOverdueInFollowingAutumnInsteadOfCollidingWithCurrentTerm() {
        val plan = listOf(requiredCourse("上学年夏季必修", "20252"))
        val todo = requireNotNull(AcademicProgressCalc.todoItem(requiredData(), plan, emptySet(), current))
        assertEquals("1 门必修已过建议学期未修", todo.title)
        assertEquals("上学年夏季必修", todo.subtitle)
    }

    @Test
    fun unavailableEarnedNamesStillProducesCurrentNotObtainedFallbackWithoutFalseOverdue() {
        // 已修完整集合不可用时调用方以「空方案 + 空已修」参与生成（见 TodoRepository）：
        // 不能拿未知已修冒充全部未修而误报落后，但必修当前未获兜底仍必须产出。
        val todo = requireNotNull(AcademicProgressCalc.todoItem(requiredData(gap = 3.5), emptyList(), emptySet(), current))
        assertEquals("必修当前未获 3.5 学分", todo.title)
        assertEquals("查看学业进展", todo.subtitle)
    }

    @Test
    fun completeEarnedSetPreservesOverdueDetectionInBothDirections() {
        val plan = listOf(requiredCourse("落后必修", "20250"))
        // 完整已修集合命中该课：不再报落后，回退到必修当前未获。
        assertEquals(
            "必修当前未获 3.5 学分",
            AcademicProgressCalc.todoItem(requiredData(), plan, setOf("落后必修"), current)?.title,
        )
        // 完整已修集合未命中：仍按严格完整口径报落后，行为不变。
        assertEquals(
            "1 门必修已过建议学期未修",
            AcademicProgressCalc.todoItem(requiredData(), plan, emptySet(), current)?.title,
        )
    }
}
