package com.union.campus

import com.union.campus.core.TimeText
import com.union.campus.data.repo.TodoRemindFlags
import com.union.campus.data.repo.TodoSourceInputs
import com.union.campus.data.repo.aggregateTodos
import com.union.campus.data.repo.homeworkTodo
import com.union.campus.data.repo.lowElectricTodo
import com.union.campus.domain.AcademicProgressCalc
import com.union.campus.domain.AcademicProgressCategory
import com.union.campus.domain.AcademicProgressData
import com.union.campus.domain.ElectricBalance
import com.union.campus.domain.ElectricDates
import com.union.campus.domain.ElectricRoom
import com.union.campus.domain.ElectricUsageDay
import com.union.campus.domain.EvaluationItem
import com.union.campus.domain.Exam
import com.union.campus.domain.LowElectricMode
import com.union.campus.domain.LowElectricSettings
import com.union.campus.domain.TodoItem
import com.union.campus.domain.TrainingCourse
import com.union.campus.domain.XxtHomework
import com.union.campus.domain.XxtHomeworkSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date
import java.util.Locale

/** [aggregateTodos] / [homeworkTodo] / [lowElectricTodo] 纯聚合回归。 */
class TodoAggregateTest {

    private val zone: ZoneId = ZoneId.systemDefault()
    private val now: Long = LocalDateTime.of(2026, 11, 16, 12, 0)
        .atZone(zone).toInstant().toEpochMilli()
    private val currentTermIndex: Int = AcademicProgressCalc.termIndexFromDm("20260")!!

    private fun evaluation(courseStatusCode: String, courseName: String = "高等数学") = EvaluationItem(
        xnxq = "20260",
        evaluationRoundCode = "",
        courseCode = courseName,
        teacherCode = "",
        evaluationTypeCode = "",
        evaluationStatusCode = "",
        courseStatusCode = courseStatusCode,
        courseName = courseName,
        teacher = "",
        credits = "",
        evaluationType = "",
        semesterName = "",
        roundName = "",
        startsAt = "",
        endsAt = "",
    )

    private fun exam(time: String, courseName: String = "软件工程") = Exam(
        id = "e1",
        courseName = courseName,
        time = time,
        location = "机房",
        seatNo = "1",
    )

    private fun requiredData(gap: Double = 3.5) = AcademicProgressData(
        categories = listOf(AcademicProgressCategory("必修", notObtainedCredits = gap)),
    )

    private fun requiredCourse(name: String, term: String = "20250") = TrainingCourse(
        name = name,
        category = "必修",
        suggestedTermRaw = term,
    )

    private fun homeworkItem(
        key: String,
        title: String,
        courseName: String,
        deadlineAt: Long,
        done: Boolean = false,
    ) = XxtHomework(
        key = key,
        courseId = "c1",
        clazzId = "z1",
        courseName = courseName,
        title = title,
        status = if (done) "已提交" else "未提交",
        url = "https://example.com/$key",
        done = done,
        deadlineAt = deadlineAt,
    )

    private val room = ElectricRoom(roomVerify = "B", fullName = "fixture B")

    private fun balance(kwh: String = "5", fetchedAt: Long = now) = ElectricBalance(
        roomVerify = "B",
        fullName = "fixture B",
        kwh = kwh,
        price = "0.5",
        todayUse = "0",
        fetchedAt = fetchedAt,
    )

    private fun fullInputs() = TodoSourceInputs(
        evaluations = listOf(evaluation("0"), evaluation("0", "大学英语"), evaluation("1", "已评课程")),
        exams = listOf(exam("2026-11-20 09:00-11:00")),
        progress = requiredData(),
        plan = listOf(requiredCourse("当前必修", "20260")),
        earnedCourseNames = emptySet(),
        currentTermIndex = currentTermIndex,
        lowElectric = lowElectricTodo(
            room, balance(),
            LowElectricSettings(LowElectricMode.KWH, kwhThreshold = 20),
            now,
        ),
        homework = XxtHomeworkSnapshot(
            items = listOf(homeworkItem("h1", "第一章作业", "高等数学", now + 86_400_000L)),
        ),
    )

    @Test
    fun fiveSourcesKeepOrderAndNearestExamEnd() {
        val result = aggregateTodos(fullInputs(), TodoRemindFlags(), now)

        assertEquals(
            listOf("evaluation", "exam", "progress", "lowElectric", "homework"),
            result.items.map { it.type },
        )
        assertEquals(listOf("evaluations", "exam_countdown", "academic_progress", "low_electric", "xxt_homework"),
            result.items.map { it.id })
        assertEquals("2 门课程待评", result.items[0].title)
        assertEquals("evaluation", result.items[0].deepLink)
        assertEquals("exams", result.items[1].deepLink)
        assertEquals("electric", result.items[3].deepLink)
        assertEquals("homework", result.items[4].deepLink)
        val expectedEnd = LocalDateTime.of(2026, 11, 20, 11, 0)
            .atZone(zone).toInstant().toEpochMilli()
        assertEquals(expectedEnd, result.nearestExamEndMs ?: -1L)
    }

    @Test
    fun zeroCountsProduceNoItems() {
        val result = aggregateTodos(
            TodoSourceInputs(
                evaluations = listOf(evaluation("1")),
                exams = listOf(exam("2026-11-01 09:00-11:00")),
                progress = requiredData(gap = 0.0),
                plan = listOf(requiredCourse("当前必修", "20260")),
                earnedCourseNames = emptySet(),
                currentTermIndex = currentTermIndex,
                lowElectric = null,
                homework = XxtHomeworkSnapshot(
                    items = listOf(
                        homeworkItem("done", "已交作业", "高等数学", now + 86_400_000L, done = true),
                    ),
                ),
            ),
            TodoRemindFlags(),
            now,
        )

        assertTrue(result.items.isEmpty())
        assertNull(result.nearestExamEndMs)
        assertTrue(aggregateTodos(TodoSourceInputs(), TodoRemindFlags(), now).items.isEmpty())
    }

    @Test
    fun unavailableEarnedNamesFallsBackWithoutFalseOverdueButCompleteEmptySetDetectsOverdue() {
        val plan = listOf(requiredCourse("落后必修", "20250"))

        val unavailable = aggregateTodos(
            TodoSourceInputs(
                progress = requiredData(),
                plan = plan,
                earnedCourseNames = null,
                currentTermIndex = currentTermIndex,
            ),
            TodoRemindFlags(),
            now,
        )
        assertEquals(listOf("必修当前未获 3.5 学分"), unavailable.items.map { it.title })
        assertEquals("查看学业进展", unavailable.items.single().subtitle)

        val complete = aggregateTodos(
            TodoSourceInputs(
                progress = requiredData(),
                plan = plan,
                earnedCourseNames = emptySet(),
                currentTermIndex = currentTermIndex,
            ),
            TodoRemindFlags(),
            now,
        )
        assertEquals(listOf("1 门必修已过建议学期未修"), complete.items.map { it.title })
        assertEquals("落后必修", complete.items.single().subtitle)
    }

    @Test
    fun homeworkTodoFoldsSoonItemsWithinThreeDays() {
        val nearestDeadline = now + 86_400_000L
        val snapshot = XxtHomeworkSnapshot(
            items = listOf(
                homeworkItem("far", "远期作业", "体育", now + 10 * 86_400_000L),
                homeworkItem("soon1", "作业一", "课程一", now + 2 * 86_400_000L),
                homeworkItem("soon2", "作业二", "课程二", nearestDeadline),
                homeworkItem("past", "过期作业", "课程三", now - 86_400_000L),
                homeworkItem("done", "已交作业", "课程四", now + 3_600_000L, done = true),
            ),
        )

        val todo = homeworkTodo(snapshot, now)

        assertEquals("学习通 2 项作业待交", todo?.title)
        assertEquals("课程二", todo?.subtitle)
        assertEquals(nearestDeadline, todo?.deadlineAt ?: -1L)
        assertEquals("homework", todo?.deepLink)
        assertEquals(
            SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date(nearestDeadline)),
            todo?.dueText,
        )
    }

    @Test
    fun homeworkTodoUsesSingleFarItemAndReturnsNullWithoutPendingFutureItems() {
        val farDeadline = now + 10 * 86_400_000L
        val far = XxtHomeworkSnapshot(
            items = listOf(homeworkItem("far", "远期作业", "体育", farDeadline)),
        )
        val todo = homeworkTodo(far, now)
        assertEquals("学习通作业：远期作业", todo?.title)
        assertEquals("体育", todo?.subtitle)
        assertEquals(farDeadline, todo?.deadlineAt ?: -1L)

        assertNull(homeworkTodo(null, now))
        assertNull(
            homeworkTodo(
                XxtHomeworkSnapshot(
                    items = listOf(homeworkItem("past", "过期作业", "体育", now - 1)),
                ),
                now,
            ),
        )
    }

    @Test
    fun lowElectricTodoKwhForm() {
        val todo = lowElectricTodo(
            room, balance(kwh = "5"),
            LowElectricSettings(LowElectricMode.KWH, kwhThreshold = 20),
            now,
        )

        assertEquals("剩余电量低于 20 度", todo?.title)
        assertEquals("fixture B · 剩余 5 度 · ${TimeText.dateTime(now)}", todo?.subtitle)
        assertEquals("low_electric", todo?.id)
        assertEquals("electric", todo?.source)
        assertEquals("lowElectric", todo?.type)
        assertEquals("electric", todo?.deepLink)
        assertNull(
            lowElectricTodo(
                room, balance(kwh = "100"),
                LowElectricSettings(LowElectricMode.KWH, kwhThreshold = 20),
                now,
            ),
        )
    }

    @Test
    fun lowElectricTodoDaysForm() {
        val daysNow = LocalDateTime.of(2026, 11, 16, 12, 0)
            .atZone(ElectricDates.Zone).toInstant().toEpochMilli()
        val range = ElectricDates.completedWeek(
            Clock.fixed(Instant.ofEpochMilli(daysNow), ElectricDates.Zone),
        )
        val daysBalance = balance(kwh = "10", fetchedAt = daysNow).copy(
            recentCompleteDays = range.dates.map { ElectricUsageDay(it.toString(), "2") },
        )

        val todo = lowElectricTodo(
            room, daysBalance,
            LowElectricSettings(LowElectricMode.DAYS, kwhThreshold = 20, daysThreshold = 10),
            daysNow,
        )

        assertEquals("电量预计可用 5 天", todo?.title)
        assertEquals("fixture B · 数据截至 ${TimeText.date(range.end)}", todo?.subtitle)
        assertEquals("electric", todo?.deepLink)
    }

    @Test
    fun eachFlagSuppressesOnlyItsOwnSource() {
        val inputs = fullInputs()
        val cases = listOf(
            TodoRemindFlags(evaluation = false) to "evaluation",
            TodoRemindFlags(exam = false) to "exam",
            TodoRemindFlags(academicProgress = false) to "progress",
            TodoRemindFlags(lowElectric = false) to "lowElectric",
            TodoRemindFlags(homework = false) to "homework",
        )
        for ((flags, suppressed) in cases) {
            val result = aggregateTodos(inputs, flags, now)
            assertTrue(
                "$suppressed should be suppressed",
                result.items.none { it.type == suppressed },
            )
            assertEquals(4, result.items.size)
            if (suppressed == "exam") assertNull(result.nearestExamEndMs)
        }
    }

    @Test
    fun expiredItemsAreFilteredAtAggregationEnd() {
        val expired = TodoItem(
            id = "low_electric",
            source = "electric",
            type = "lowElectric",
            title = "已过期低电费",
            subtitle = "fixture B",
            deepLink = "electric",
            deadlineAt = now - 86_400_000L,
        )
        val result = aggregateTodos(
            TodoSourceInputs(
                lowElectric = expired,
                homework = XxtHomeworkSnapshot(
                    items = listOf(homeworkItem("h1", "第一章作业", "高等数学", now + 86_400_000L)),
                ),
            ),
            TodoRemindFlags(),
            now,
        )

        assertEquals(listOf("homework"), result.items.map { it.type })
    }
}
