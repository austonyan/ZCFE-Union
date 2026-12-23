package com.union.campus

import com.union.campus.data.repo.TodoRemindFlags
import com.union.campus.data.repo.TodoSource
import com.union.campus.data.repo.retainFailedCourseHomework
import com.union.campus.data.repo.todoFallbackEligible
import com.union.campus.data.repo.todoFallbackMatchesFailure
import com.union.campus.domain.TodoItem
import com.union.campus.domain.XxtHomework
import com.union.campus.ui.screens.life.showerStartConfirmationBody
import com.union.campus.ui.screens.life.adjacentElectricBar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InteractionResilience075Test {
    private fun work(course: String, clazz: String = "class") = XxtHomework(
        key = "$course:$clazz", courseId = course, clazzId = clazz,
        courseName = course, title = "作业", status = "未提交", url = "https://example.invalid/work",
        done = false,
    )

    @Test fun partialFailureKeepsOnlyFailedCourseIncludingClassIdentity() {
        val a = work("a")
        val b = work("b")
        val otherClass = work("b", "other")
        assertEquals(listOf(a, b), retainFailedCourseHomework(listOf(a), listOf(a, b, otherClass), setOf("b" to "class")))
    }

    @Test fun successfulEmptyCourseDeletesOldAssignments() {
        assertTrue(retainFailedCourseHomework(emptyList(), listOf(work("a")), emptySet()).isEmpty())
    }

    @Test fun allFailedCoursesKeepOldAssignments() {
        val old = listOf(work("a"), work("b"))
        assertEquals(old, retainFailedCourseHomework(emptyList(), old, setOf("a" to "class", "b" to "class")))
    }

    private val now = 1_800_000_000_000L
    private fun todo(type: String = "homework", deadline: Long = now + 60_000) = TodoItem(
        id = "fixture", source = if (type == "homework") "xxt" else "jw", type = type,
        title = "测试待办", subtitle = "", deepLink = "", deadlineAt = deadline,
    )

    @Test fun fallbackRespectsBindingFlagsAndExpiry() {
        assertTrue(todoFallbackEligible(todo(), TodoRemindFlags(), true, true, now))
        assertFalse(todoFallbackEligible(todo(), TodoRemindFlags(), true, false, now))
        assertFalse(todoFallbackEligible(todo(), TodoRemindFlags(homework = false), true, true, now))
        assertFalse(todoFallbackEligible(todo(deadline = now - 1), TodoRemindFlags(), true, true, now))
        assertFalse(todoFallbackEligible(todo("evaluation"), TodoRemindFlags(), false, true, now))
        assertFalse(todoFallbackEligible(todo("progress"), TodoRemindFlags(academicProgress = false), true, true, now))
    }

    @Test fun fallbackCannotReviveARecordWhenAnotherSourceFailed() {
        val evaluation = todo("evaluation")
        val homework = todo("homework")
        val flags = TodoRemindFlags()

        assertTrue(todoFallbackMatchesFailure(evaluation, flags, true, true, now, setOf(TodoSource.Evaluation)))
        assertTrue(todoFallbackMatchesFailure(homework, flags, true, true, now, setOf(TodoSource.Homework)))
        assertFalse(todoFallbackMatchesFailure(evaluation, flags, true, true, now, setOf(TodoSource.Homework)))
        assertFalse(todoFallbackMatchesFailure(homework, flags, true, true, now, setOf(TodoSource.Evaluation)))
    }

    @Test fun confirmationNamesTargetAndBillingConsequence() {
        assertEquals("设备 A · B栋 · C区\n启动设备将开始计费。", showerStartConfirmationBody("A", "B栋", "C区"))
    }

    @Test fun chartNavigationHasExplicitInitialAndBoundaryBehavior() {
        assertEquals(0, adjacentElectricBar(null, 3, 1))
        assertEquals(2, adjacentElectricBar(null, 3, -1))
        assertEquals(0, adjacentElectricBar(0, 3, -1))
        assertEquals(2, adjacentElectricBar(2, 3, 1))
        assertEquals(null, adjacentElectricBar(null, 0, 1))
    }
}
