package com.union.campus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 培养方案学期抽屉的纯逻辑：已修精确匹配、计数一致、分组排序与默认学期规则。 */
class AcademicProgressTrainingPlanTest {
    private val calc = AcademicProgressCalc

    private fun theory(name: String, term: String = "20240") = TrainingCourse(
        name = name,
        category = "必修",
        suggestedTermRaw = term,
    )

    private fun practice(name: String, term: String = "20240") = TrainingCourse(
        name = name,
        category = "集中实践",
        suggestedTermRaw = term,
        isPractice = true,
    )

    @Test
    fun earnedTagMatchesTheoryNameExactlyAfterTrimOnly() {
        val earned = setOf(" 数据结构 ", "高等数学")
        assertTrue(calc.isEarnedTrainingCourse(theory("数据结构"), earned))
        assertTrue(calc.isEarnedTrainingCourse(theory(" 数据结构 "), earned))
        assertTrue(calc.isEarnedTrainingCourse(theory("高等数学"), earned))
        // 不匹配不打标：近似名、包含关系与空白名都不算已修，不显示未修 tag 的依据正在于此。
        assertFalse(calc.isEarnedTrainingCourse(theory("数据结构实验"), earned))
        assertFalse(calc.isEarnedTrainingCourse(theory("数据"), earned))
        assertFalse(calc.isEarnedTrainingCourse(theory("未修课"), earned))
        assertFalse(calc.isEarnedTrainingCourse(theory(" "), earned))
        assertFalse(calc.isEarnedTrainingCourse(theory(""), earned))
    }

    @Test
    fun practiceRowsNeverGetEarnedTagEvenWhenNameIsInEarnedSet() {
        val earned = setOf("毕业实习")
        assertFalse(calc.isEarnedTrainingCourse(practice("毕业实习"), earned))
        assertTrue(calc.isEarnedTrainingCourse(theory("毕业实习"), earned))
    }

    @Test
    fun missingEarnedSnapshotProducesZeroTagsAndZeroCount() {
        val courses = listOf(theory("数据结构"), theory("高等数学"), practice("毕业实习"))
        courses.forEach { assertFalse(calc.isEarnedTrainingCourse(it, null)) }
        assertEquals(0, calc.earnedTrainingCourseCount(courses, null))
        // 已知完整的空集合同样零命中，但与 null 的区别只在调用方是否展示计数。
        courses.forEach { assertFalse(calc.isEarnedTrainingCourse(it, emptySet())) }
        assertEquals(0, calc.earnedTrainingCourseCount(courses, emptySet()))
    }

    @Test
    fun earnedCountAgreesWithPerRowTagsInSameGroup() {
        val group = listOf(
            theory("已修甲"),
            theory("未修乙"),
            theory(" 已修丙 "),
            practice("已修甲"),
        )
        val earned = setOf("已修甲", "已修丙")
        assertEquals(
            group.count { calc.isEarnedTrainingCourse(it, earned) },
            calc.earnedTrainingCourseCount(group, earned),
        )
        assertEquals(2, calc.earnedTrainingCourseCount(group, earned))
    }

    @Test
    fun termGroupsSortByNormalizedIndexWithUnknownTermsLastInAppearanceOrder() {
        val courses = listOf(
            theory("春课", "2025-2026学年第二学期"),
            theory("秋课", "2024-2025学年第一学期"),
            theory("待定课", ""),
            theory("相对课", "第3学期"),
            theory("秋课二", "2024-2025学年第一学期"),
        )
        val groups = calc.trainingTermGroups(courses, "2024")
        // 第3学期在入学年 2024 归一为 20242，介于 20240 与 20251 之间；待定组（序号未知）排最后。
        assertEquals(
            listOf("2024-2025学年第一学期", "第3学期", "2025-2026学年第二学期", "建议学期待定"),
            groups.map { it.title },
        )
        assertEquals(listOf("秋课", "秋课二"), groups.first().courses.map { it.name })
        assertEquals(calc.termIndexFromDm("20240"), groups.first().termIndex)
        assertNull(groups.last().termIndex)
        assertEquals(listOf("待定课"), groups.last().courses.map { it.name })
        assertTrue(calc.trainingTermGroups(emptyList()).isEmpty())
    }

    @Test
    fun defaultTermPrefersCurrentTermWhenPresentInGroups() {
        val groups = calc.trainingTermGroups(
            listOf(
                theory("甲", "20240"),
                theory("乙", "20241"),
                theory("丙", "20242"),
            ),
        )
        assertEquals("20241", calc.defaultTrainingTermTitle(groups, calc.termIndexFromDm("20241")))
        // 同一dm序号的多种原文写法只命中排序后第一组。
        val mixed = calc.trainingTermGroups(
            listOf(theory("甲", "2024-2025学年第二学期"), theory("乙", "第2学期")),
            "2024",
        )
        assertEquals("2024-2025学年第二学期", calc.defaultTrainingTermTitle(mixed, calc.termIndexFromDm("20241")))
    }

    @Test
    fun defaultTermFallsBackToLatestPastThenEarliestFutureThenFirstGroup() {
        val groups = calc.trainingTermGroups(
            listOf(theory("甲", "20240"), theory("丙", "20242"), theory("丁", "20250")),
        )
        // 当前 20241 不在组内：取不超过当前的最大序号组。
        assertEquals("20240", calc.defaultTrainingTermTitle(groups, calc.termIndexFromDm("20241")))
        // 当前早于全部组：取最早的未来组。
        assertEquals("20240", calc.defaultTrainingTermTitle(groups, calc.termIndexFromDm("20230")))
        // 当前晚于全部组：最新一组就是最近的过去组。
        assertEquals("20250", calc.defaultTrainingTermTitle(groups, calc.termIndexFromDm("20261")))
        // 当前学期未知：取排序后第一组；各组序号未知时保持首次出现顺序的第一组。
        assertEquals("20240", calc.defaultTrainingTermTitle(groups, null))
        val unknown = calc.trainingTermGroups(listOf(theory("甲", "待定"), theory("乙", "")))
        assertEquals("待定", calc.defaultTrainingTermTitle(unknown, calc.termIndexFromDm("20241")))
        assertNull(calc.defaultTrainingTermTitle(emptyList(), calc.termIndexFromDm("20241")))
        assertNull(calc.defaultTrainingTermTitle(emptyList(), null))
    }

    @Test
    fun normalizedEarnedNamesTrimsAndDropsBlankNames() {
        assertEquals(setOf("甲", "乙"), calc.normalizedEarnedCourseNames(setOf(" 甲 ", "乙", " ", "")))
        assertTrue(calc.normalizedEarnedCourseNames(emptySet()).isEmpty())
    }

    @Test
    fun drawerDenominatorCountsOnlyTheoryCoursesSoRatioCanReachFull() {
        val group = listOf(
            theory("理论甲"),
            theory("理论乙"),
            practice("实践环节"),
        )
        val earned = setOf("理论甲", "理论乙")
        // 分母与分子同口径（仅 !isPractice）：实践环节不计入分母，2/2 可达标，不再被撑成 2/3 永不达标。
        assertEquals(2, calc.theoryCourseCount(group))
        assertEquals(2, calc.earnedTrainingCourseCount(group, earned))
        assertEquals(calc.theoryCourseCount(group), calc.earnedTrainingCourseCount(group, earned))
        // 全部课程数（含实践）与理论课数不同，证明抽屉分母没有再用 courses.size。
        assertEquals(3, group.size)
        assertEquals(0, calc.theoryCourseCount(emptyList()))
    }
}
