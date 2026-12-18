package com.union.campus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 跨学期成绩趋势纯函数：排序、GPA/均分数值化、已获学分与失败缺口。 */
class GradeTrendTest {

    private fun grade(
        name: String,
        score: String = "80",
        gpa: String = "",
        credits: String = "3.0",
    ) = Grade(
        courseCode = "",
        courseName = name,
        credits = credits,
        score = score,
        gpa = gpa,
        category = "必修",
    )

    private fun data(dm: String, vararg grades: Grade) = GradesData(dm, true, grades.toList(), 0L)

    @Test
    fun trendSortsBySemesterAndNumericizesGpaAndWeightedAverage() {
        val trend = buildGradeTrend(
            listOf(
                SemesterGradeEntry(
                    semesterDm = "20241",
                    label = semesterTrendLabel("20241"),
                    data = data("20241", grade("春优", "优秀", credits = "3.0"), grade("春良", "良好", credits = "2.0")),
                ),
                SemesterGradeEntry(
                    semesterDm = "20240",
                    label = semesterTrendLabel("20240"),
                    data = data("20240", grade("秋90", "90", credits = "4.0"), grade("秋80", "80", credits = "2.0")),
                ),
            ),
        )

        // 输入乱序，输出必须按 dm 升序；标签用紧凑学年。
        assertEquals(listOf("20240", "20241"), trend.map { it.semesterDm })
        assertEquals(listOf("24 秋", "25 春"), trend.map { it.label })

        val autumn = trend[0]
        assertEquals(3.67, autumn.gpa!!, 0.0001)
        assertEquals(86.7, autumn.weightedAverage!!, 0.0001)
        assertEquals(6.0, autumn.earnedCredits, 0.0001)
        assertEquals(2, autumn.courseCount)
        assertTrue(autumn.hasGrades)
        assertFalse(autumn.failed)

        // 等级制课程有 GPA、无数字均分：均分记 null，不伪造 0。
        val spring = trend[1]
        assertEquals(3.60, spring.gpa!!, 0.0001)
        assertNull(spring.weightedAverage)
        assertEquals(5.0, spring.earnedCredits, 0.0001)
        assertEquals(2, spring.courseCount)
    }

    @Test
    fun earnedCreditsOnlyCountsPassingCoursesWithParsableCredits() {
        val trend = buildGradeTrend(
            listOf(
                SemesterGradeEntry(
                    semesterDm = "20240",
                    label = "24 秋",
                    data = data(
                        "20240",
                        grade("及格", "及格", credits = "3.0"),
                        grade("良好", "85", credits = "2.5"),
                        grade("挂科", "59", credits = "4.0"),
                        grade("缺考", "缺考", credits = "3.0"),
                        grade("缓考", "缓考", credits = "2.0"),
                        grade("待定", "待定", credits = "2.0"),
                        grade("空学分", "及格", credits = ""),
                        grade("不可解析", "及格", credits = "abc"),
                        grade("负学分", "及格", credits = "-1"),
                    ),
                ),
            ),
        ).single()

        assertEquals(5.5, trend.earnedCredits, 0.0001)
        // 门数按成绩条数统计，缺考/缓考等未折算课程仍属于该学期。
        assertEquals(9, trend.courseCount)
    }

    @Test
    fun emptySuccessfulSemesterIsDroppedWhileFailedSemesterStaysAsGap() {
        val trend = buildGradeTrend(
            listOf(
                SemesterGradeEntry("20240", "24 秋", data("20240")),
                SemesterGradeEntry("20241", "25 春", null),
                SemesterGradeEntry("20242", "25 夏", data("20242", grade("夏课", "88"))),
            ),
        )

        assertEquals(listOf("20241", "20242"), trend.map { it.semesterDm })
        val gap = trend[0]
        assertTrue(gap.failed)
        assertFalse(gap.hasGrades)
        assertNull(gap.gpa)
        assertNull(gap.weightedAverage)
        assertEquals(0.0, gap.earnedCredits, 0.0001)
        assertEquals(0, gap.courseCount)
        assertFalse(trend[1].failed)
    }

    @Test
    fun allAbsentSemesterKeepsNoGpaAndNoEarnedCredits() {
        val trend = buildGradeTrend(
            listOf(
                SemesterGradeEntry(
                    "20240",
                    "24 秋",
                    data("20240", grade("缺考", "缺考", credits = "3.0"), grade("缓考", "缓考", credits = "2.0")),
                ),
            ),
        ).single()

        assertFalse(trend.failed)
        assertTrue(trend.hasGrades)
        assertNull(trend.gpa)
        assertNull(trend.weightedAverage)
        assertEquals(0.0, trend.earnedCredits, 0.0001)
        assertEquals(2, trend.courseCount)
    }

    @Test
    fun semesterTrendLabelCompactsKnownDmAndLeavesUnknownAlone() {
        assertEquals("24 秋", semesterTrendLabel("20240"))
        assertEquals("25 春", semesterTrendLabel("20241"))
        assertEquals("25 夏", semesterTrendLabel("20242"))
        // 扩展 dm 取尾位，不把中间四位当学期号。
        assertEquals("25 春", semesterTrendLabel("202420241"))
        assertEquals("2024", semesterTrendLabel("2024"))
        assertEquals("bad", semesterTrendLabel("bad"))
        assertEquals("", semesterTrendLabel(""))
    }

    @Test
    fun gpaMatchesExistingComputeGpaSummaryWithoutChangingIt() {
        val grades = listOf(
            grade("甲", "90", credits = "4.0"),
            grade("乙", "80", credits = "2.0"),
            grade("丙", "59", credits = "3.0"),
        )
        val summary = computeGpa(grades)
        val trend = buildGradeTrend(
            listOf(SemesterGradeEntry("20240", "24 秋", data("20240", *grades.toTypedArray()))),
        ).single()

        assertEquals(summary.gpa.toDoubleOrNull(), trend.gpa)
        assertEquals(summary.weightedAverage.toDoubleOrNull(), trend.weightedAverage)
    }
}