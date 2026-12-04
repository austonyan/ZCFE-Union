package com.union.campus

import com.union.campus.domain.BuildingGroup
import com.union.campus.domain.CourseCell
import com.union.campus.domain.MorningSlot
import com.union.campus.domain.TimetableScheduleConfig
import com.union.campus.work.ClassReminderPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** 上课提醒排课计算：提前量、唯一课次、触发后重排。 */
class ClassReminderPlanTest {

    // J1–J6 用 10:20 的第 3 节；第 5 节 14:30（两套作息相同）。
    private val config = TimetableScheduleConfig(
        j1ToJ6Slot = MorningSlot.Early,
        fallbackGroup = BuildingGroup.J1ToJ6,
    )

    private fun cell(id: String, startSection: Int = 3) = CourseCell(
        id = id,
        name = "高等数学",
        teacher = "张老师",
        location = "J1-101",
        day = dayOfWeekNow(),
        sections = "${startSection}节",
        startSection = startSection,
        endSection = startSection,
        weeks = "1-16",
    )

    private fun at(hour: Int, minute: Int): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun dayOfWeekNow(): Int {
        val d = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        return if (d == Calendar.SUNDAY) 7 else d - 1
    }

    @Test
    fun thirtyMinutesBeforeClassWithTenMinuteLeadFiresInTwentyMinutes() {
        val now = at(9, 50) // 第 3 节 10:20 开始 → 距上课 30 分钟
        val target = ClassReminderPlan.targets(listOf(cell("a")), config, now, 10, "20260", 3).single()
        assertEquals(20L * 60_000L, ClassReminderPlan.delayMillis(target, now))
    }

    @Test
    fun sameSessionKeepsSameUniqueKeyAcrossRecomputes() {
        val now = at(9, 50)
        val first = ClassReminderPlan.targets(listOf(cell("a")), config, now, 10, "20260", 3).single()
        val later = ClassReminderPlan.targets(
            listOf(cell("a")), config, now + TimeUnit.MINUTES.toMillis(5), 10, "20260", 3,
        ).single()
        assertEquals(first.key, later.key)
    }

    @Test
    fun nextSkipsFiredSessionsAndReschedulesAfterCurrent() {
        val now = at(9, 50)
        val targets = ClassReminderPlan.targets(
            listOf(cell("a"), cell("b", startSection = 5)),
            config, now, 10, "20260", 3,
        )
        val first = ClassReminderPlan.next(targets, now)!!
        val second = ClassReminderPlan.next(targets, now, fired = setOf(first.key))!!
        assertTrue(second.startAt > first.startAt)

        // 触发某节后：严格排到它之后的课，不会把这一节再排一遍。
        val afterFirst = ClassReminderPlan.next(targets, now, afterStartAt = first.startAt)!!
        assertEquals(second.key, afterFirst.key)
        assertNotEquals(first.key, afterFirst.key)

        // 全部提醒过 → 今天不再排。
        assertNull(ClassReminderPlan.next(targets, now, fired = targets.map { it.key }.toSet()))
    }
}
