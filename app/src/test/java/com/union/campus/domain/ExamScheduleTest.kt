package com.union.campus.domain

import com.union.campus.data.repo.examTodo
import com.union.campus.data.repo.isTodoExpired
import com.union.campus.ui.screens.study.findExamConflict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ExamScheduleTest {
    private val day = LocalDate.of(2026, 12, 15)
    private fun at(hour: Int, minute: Int, days: Long = 0) = day.plusDays(days).atTime(hour, minute)
        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun exam(name: String, time: String) = Exam(name, name, time, "J1-101", "")
    private val morning = exam("软件工程", "2026-12-15(16周 星期二)09:00-11:00")
    private val afternoon = exam("微积分", "2026年12月15日 14:00–16:00")

    @Test
    fun nearestAndTodoKeepOngoingExamUntilExactEndThenAdvanceOnTheSameDay() {
        val exams = listOf(afternoon, morning)
        val end = at(11, 0)
        for (now in listOf(at(8, 59), at(9, 0), at(10, 30), end - 1)) {
            val groups = classifyExams(exams, now)
            assertEquals(morning, groups.nearest?.exam)
            assertTrue(groups.ended.isEmpty())
            val todo = requireNotNull(groups.examTodo())
            assertEquals("软件工程 · 2026.12.15(16周 星期二)09:00-11:00", todo.subtitle)
            assertEquals("exams", todo.deepLink)
            assertFalse(isTodoExpired(todo, day, now))
            assertTrue(isTodoExpired(todo, day, end))
        }
        val groups = classifyExams(exams, end)
        assertEquals(listOf(morning), groups.ended.map { it.exam })
        assertEquals(afternoon, groups.nearest?.exam)
        assertEquals("微积分 · 2026.12.15 14:00–16:00", groups.examTodo()?.subtitle)
    }

    @Test
    fun bothGroupsSortByStartAndAllEndedHasNoHeroOrTodo() {
        val yesterday = exam("英语", "2026/12/14 14:00-16:00")
        val tomorrow = exam("会计", "2026.12.16 8:00-10:00")
        val exams = listOf(yesterday, tomorrow, morning, afternoon)
        val today = classifyExams(exams, at(12, 0))
        assertEquals(listOf(afternoon, tomorrow), today.preparing.map { it.exam })
        assertEquals(listOf(morning, yesterday), today.ended.map { it.exam })
        val after = classifyExams(exams, at(10, 1, days = 1))
        assertEquals(listOf(tomorrow, afternoon, morning, yesterday), after.ended.map { it.exam })
        assertTrue(after.preparing.isEmpty())
        assertNull(after.nearest)
        assertNull(after.examTodo())
    }

    @Test
    fun unknownTimesRemainAvailableForDisplayOnly() {
        val unknown = listOf("", "时间待定", "9:00-10:00", "2026-12-15", "2026-12-15 9:00",
            "2026-02-30 09:00-10:00", "2026-12-15 09:60-10:00", "2026-12-15 09:00-09:00",
        ).map { exam("待确认", it) }
        val now = at(12, 0)
        val groups = classifyExams(unknown + morning, now)
        assertEquals(unknown, groups.unknown)
        assertEquals(morning, groups.ended.single().exam)
        assertNull(groups.nearest)
        assertNull(groups.examTodo())
        val withKnown = classifyExams(unknown + afternoon, now)
        assertEquals(afternoon, withKnown.nearest?.exam)
        assertEquals(listOf(afternoon) + unknown, withKnown.preparingRows)
    }

    @Test
    fun explicitlyCancelledRowsAreExcludedEvenIfTheirTimeIsStillPresent() {
        val cancelled = listOf(morning.copy(note = "考试已取消"), morning.copy(time = "${morning.time}（已取消）"))
        val now = at(8, 0)
        assertTrue(classifyExams(cancelled, now).isEmpty)
        assertNull(findExamConflict(cancelled + morning))
        val valid = afternoon.copy(note = "迟到取消考试资格")
        assertEquals(valid, classifyExams(cancelled + valid, now).nearest?.exam)
    }

    @Test
    fun overnightExamSurvivesMidnightAndUsesTheSameRangeForConflictChecks() {
        val overnight = exam("实训", "2026-12-14 23:00-01:00")
        val expected = ExamTimeRange(at(23, 0, days = -1), at(1, 0))
        assertEquals(expected, parseExamTimeRange(overnight.time))
        assertEquals(expected, parseExamTimeRange("2026年12月14日 23:00 至 2026年12月15日 01:00"))
        val now = at(0, 30)
        val groups = classifyExams(listOf(morning, overnight), now)
        assertEquals(overnight, groups.nearest?.exam)
        assertFalse(isTodoExpired(requireNotNull(groups.examTodo()), day, now))
        assertEquals(morning, classifyExams(listOf(overnight, morning), at(1, 0)).nearest?.exam)
        assertNotNull(findExamConflict(listOf(overnight, exam("重叠", "2026-12-15 00:59–02:00"))))
        assertNull(findExamConflict(listOf(overnight, exam("相接", "2026-12-15 01:00–02:00"))))
    }
}
