package com.union.campus

import com.union.campus.domain.BuildingGroup
import com.union.campus.domain.ClassLivePlan
import com.union.campus.domain.ClassLiveTarget
import com.union.campus.domain.CourseCell
import com.union.campus.domain.MorningSlot
import com.union.campus.domain.TimetableScheduleConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** 上课常驻三态规划：课次目标、剩余/进度量化、分钟对账链下一次触发时刻。 */
class ClassLivePlanTest {

    // 第 3 节（Early 槽）10:20–11:05；第 5 节 14:30–15:15。
    private val config = TimetableScheduleConfig(
        j1ToJ6Slot = MorningSlot.Early,
        fallbackGroup = BuildingGroup.J1ToJ6,
    )

    private fun cell(id: String, startSection: Int = 3) = CourseCell(
        id = id,
        name = "高等数学",
        teacher = "张老师",
        location = "J1-101",
        day = 1,
        sections = "${startSection}节",
        startSection = startSection,
        endSection = startSection,
        weeks = "1-16",
    )

    private fun at(hour: Int, minute: Int, second: Int = 0, milli: Int = 0): Long =
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, second)
            set(Calendar.MILLISECOND, milli)
        }.timeInMillis

    private fun targetsAt(now: Long, lead: Int = 10) = ClassLivePlan.targets(
        listOf(cell("a"), cell("b", startSection = 5)), config, now, lead, "20260", 3,
    )

    @Test
    fun targetsCarryTriggerAndEndAndStableKey() {
        val now = at(9, 50)
        val targets = targetsAt(now)
        assertEquals(2, targets.size)
        val first = targets[0]
        assertEquals(at(10, 20), first.startAt)
        assertEquals(at(10, 10), first.triggerAt) // 提前 10 分钟进入倒计时窗口
        assertEquals(at(11, 5), first.endAt)
        assertEquals(at(14, 30), targets[1].startAt)
        assertTrue(first.endAt > first.startAt)

        // 同一课次重算得到同一键：旧提醒的去重记录可直接复用。
        val again = targetsAt(now + 5 * 60_000L)
        assertEquals(first.key, again[0].key)
    }

    @Test
    fun currentAndUpcomingBoundaries() {
        val targets = targetsAt(at(9, 50))
        assertNull(ClassLivePlan.currentAt(targets, at(10, 19)))
        assertEquals(targets[0], ClassLivePlan.currentAt(targets, at(10, 20)))
        assertEquals(targets[1], ClassLivePlan.nextUpcoming(targets, at(10, 20)))
        // 下课瞬间不再算正在上课，下一节接上。
        assertNull(ClassLivePlan.currentAt(targets, at(11, 5)))
        assertEquals(targets[1], ClassLivePlan.nextUpcoming(targets, at(11, 5)))
        assertNull(ClassLivePlan.nextUpcoming(targets, at(15, 15)))
    }

    @Test
    fun remainAndToStartRoundUpToMinutes() {
        val target = targetsAt(at(9, 50))[0]
        // 距上课 30 分钟整显示 30；差 30 分钟零 1 秒（29:59）向上取整仍显示 30，不提前跳字。
        assertEquals(30, ClassLivePlan.minutesToStart(target, at(9, 50)))
        assertEquals(30, ClassLivePlan.minutesToStart(target, at(9, 50, 1)))
        assertEquals(29, ClassLivePlan.minutesToStart(target, at(9, 51)))
        // 课中：11:05 下课，10:35 剩 30 分钟，10:35:01 仍显示 30。
        assertEquals(30, ClassLivePlan.remainMinutes(target, at(10, 35)))
        assertEquals(30, ClassLivePlan.remainMinutes(target, at(10, 35, 1)))
        assertEquals(0, ClassLivePlan.remainMinutes(target, at(11, 5)))
    }

    @Test
    fun progressIsClampedElapsedRatio() {
        val target = targetsAt(at(9, 50))[0] // 10:20–11:05，共 45 分钟
        assertEquals(0, ClassLivePlan.progress(target, at(10, 0)))
        assertEquals(0, ClassLivePlan.progress(target, at(10, 20)))
        assertEquals(50, ClassLivePlan.progress(target, at(10, 42, 30)))
        assertEquals(100, ClassLivePlan.progress(target, at(11, 5)))
        assertEquals(100, ClassLivePlan.progress(target, at(12, 0)))
    }

    @Test
    fun progressWithDegenerateDurationIsFull() {
        val target = ClassLiveTarget(
            key = "k", name = "x", location = "", sectionsText = "",
            startText = "10:20", endText = "10:20",
            startAt = at(10, 20), endAt = at(10, 20), triggerAt = at(10, 10),
        )
        assertEquals(100, ClassLivePlan.progress(target, at(10, 20)))
    }

    @Test
    fun nextMinuteBoundaryAlignsToClockMinute() {
        assertEquals(60_000L, ClassLivePlan.msUntilNextMinuteBoundary(at(10, 20, 0, 0)))
        assertEquals(29_500L, ClassLivePlan.msUntilNextMinuteBoundary(at(10, 20, 30, 500)))
        assertEquals(1L, ClassLivePlan.msUntilNextMinuteBoundary(at(10, 20, 59, 999)))
    }

    @Test
    fun refreshWhileInClassAlignsNextMinute() {
        val now = at(10, 20, 30)
        val targets = targetsAt(at(9, 50))
        val next = ClassLivePlan.nextRefreshAt(now, targets, targets[0].endAt, countdownActive = false)
        assertEquals(at(10, 21), next)
    }

    @Test
    fun refreshInPreClassWindowAlignsMinuteAndStart() {
        val targets = targetsAt(at(9, 50))
        // 已进入倒计时窗口：对齐下一分钟。
        assertEquals(
            at(10, 16),
            ClassLivePlan.nextRefreshAt(at(10, 15, 20), targets, null, countdownActive = true),
        )
        // 逼近上课瞬间：不越过上课时刻，保证归零切换不迟到一整分钟。
        assertEquals(
            at(10, 20),
            ClassLivePlan.nextRefreshAt(at(10, 19, 45), targets, null, countdownActive = true),
        )
    }

    @Test
    fun refreshWhenIdleFallsBackToThirtyMinutesOrEarlyWindow() {
        val targets = targetsAt(at(9, 50))
        // 远离上课：30 分钟兜底。
        assertEquals(
            at(8, 30),
            ClassLivePlan.nextRefreshAt(at(8, 0), targets, null, countdownActive = false),
        )
        // 距离提醒窗口只剩几分钟：提前到窗口前 5 分钟醒来对账。
        assertEquals(
            at(10, 5),
            ClassLivePlan.nextRefreshAt(at(10, 2), targets, null, countdownActive = false),
        )
    }

    @Test
    fun refreshIsCappedAtMidnightAndAlwaysFuture() {
        val targets = targetsAt(at(23, 0))
        val now = at(23, 50)
        val next = ClassLivePlan.nextRefreshAt(now, targets, null, countdownActive = false)
        val midnight = Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.DATE, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertEquals(midnight, next)
        assertTrue(next > now)
    }
}
