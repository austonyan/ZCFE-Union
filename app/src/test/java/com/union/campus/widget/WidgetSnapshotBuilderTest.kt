package com.union.campus.widget

import com.union.campus.domain.BuildingGroup
import com.union.campus.domain.CourseCell
import com.union.campus.domain.ElectricBalance
import com.union.campus.domain.MorningSlot
import com.union.campus.domain.TimetableScheduleConfig
import com.union.campus.domain.TodoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** 小组件快照构建：当前/下一节课、楼栋作息、低电量判断与待办截断。 */
class WidgetSnapshotBuilderTest {

    // J1–J6 用 10:20 的第 3 节（Early 作息）；第 5 节 14:30 两套作息相同。
    private val config = TimetableScheduleConfig(
        j1ToJ6Slot = MorningSlot.Early,
        fallbackGroup = BuildingGroup.J1ToJ6,
    )

    private fun cell(
        id: String,
        startSection: Int,
        endSection: Int = startSection,
        location: String = "J1-101",
    ) = CourseCell(
        id = id,
        name = "高等数学$id",
        teacher = "张老师",
        location = location,
        day = 1,
        sections = "$startSection-$endSection 节",
        startSection = startSection,
        endSection = endSection,
        weeks = "1-16",
    )

    private fun at(hour: Int, minute: Int): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun balance(kwh: String) = ElectricBalance(
        roomVerify = "room",
        fullName = "J1 公寓 501",
        kwh = kwh,
        price = "0.56",
        todayUse = "2.1",
        fetchedAt = at(8, 0),
    )

    private fun todo(id: String) = TodoItem(
        id = id,
        source = "xxt",
        type = "homework",
        title = "待办$id",
        subtitle = "三天内截止",
        deepLink = "homework",
    )

    @Test
    fun beforeClassStartsNextIsEarliestAndCountsRemaining() {
        val now = at(9, 50) // 第 3 节 10:20 → next；第 5 节 14:30 → 还剩 1 节
        val snapshot = WidgetSnapshotBuilder.build(
            todayCells = listOf(cell("a", 5), cell("b", 3)), // 乱序传入
            hasTimetableCache = true,
            config = config,
            now = now,
            balance = null,
            lowThreshold = 20,
            todos = emptyList(),
            hasTodoCache = false,
            weekText = "第 8 周",
            day = 1,
            updatedAt = now,
        )
        assertNull(snapshot.courses.current)
        assertEquals("高等数学b", snapshot.courses.next?.name)
        assertEquals("10:20", snapshot.courses.next?.startText)
        assertEquals("11:05", snapshot.courses.next?.endText)
        assertEquals(2, snapshot.courses.remainingCount)
        assertEquals(2, snapshot.courses.totalCount)
    }

    @Test
    fun inProgressCourseIsCurrentAndNextIsLaterOne() {
        val now = at(10, 30) // 第 3 节 10:20–11:05 进行中
        val snapshot = WidgetSnapshotBuilder.build(
            todayCells = listOf(cell("b", 3), cell("a", 5)),
            hasTimetableCache = true,
            config = config,
            now = now,
            balance = null,
            lowThreshold = 20,
            todos = emptyList(),
            hasTodoCache = false,
            weekText = "第 8 周",
            day = 1,
            updatedAt = now,
        )
        assertEquals("高等数学b", snapshot.courses.current?.name)
        assertEquals("14:30", snapshot.courses.next?.startText)
        assertEquals(1, snapshot.courses.remainingCount)
    }

    @Test
    fun buildingLocationPicksItsOwnSchedule() {
        // S 楼课程走另一套作息：J 组 Early → S 组 Late，第 3 节 10:40 开始
        val now = at(9, 50)
        val snapshot = WidgetSnapshotBuilder.build(
            todayCells = listOf(cell("s", 3, location = "S2-201")),
            hasTimetableCache = true,
            config = config,
            now = now,
            balance = null,
            lowThreshold = 20,
            todos = emptyList(),
            hasTodoCache = false,
            weekText = "第 8 周",
            day = 1,
            updatedAt = now,
        )
        assertEquals("10:40", snapshot.courses.next?.startText)
    }

    @Test
    fun electricLowFlagFollowsThreshold() {
        val now = at(9, 50)
        val low = WidgetSnapshotBuilder.build(
            todayCells = emptyList(),
            hasTimetableCache = false,
            config = config,
            now = now,
            balance = balance("15.5"),
            lowThreshold = 20,
            todos = emptyList(),
            hasTodoCache = false,
            weekText = "第 8 周",
            day = 1,
            updatedAt = now,
        )
        assertTrue(low.electric?.isLow == true)
        assertEquals("15.5", low.electric?.kwhText)
        assertEquals(15.5, low.electric?.kwhValue!!, 0.001)

        val enough = WidgetSnapshotBuilder.build(
            todayCells = emptyList(),
            hasTimetableCache = false,
            config = config,
            now = now,
            balance = balance("30"),
            lowThreshold = 20,
            todos = emptyList(),
            hasTodoCache = false,
            weekText = "第 8 周",
            day = 1,
            updatedAt = now,
        )
        assertFalse(enough.electric?.isLow == true)
    }

    @Test
    fun unparsableBalanceKeepsTextWithoutLowFlag() {
        val now = at(9, 50)
        val snapshot = WidgetSnapshotBuilder.build(
            todayCells = emptyList(),
            hasTimetableCache = false,
            config = config,
            now = now,
            balance = balance(""),
            lowThreshold = 20,
            todos = emptyList(),
            hasTodoCache = false,
            weekText = "第 8 周",
            day = 1,
            updatedAt = now,
        )
        assertEquals("—", snapshot.electric?.kwhText)
        assertNull(snapshot.electric?.kwhValue)
        assertFalse(snapshot.electric?.isLow == true)
    }

    @Test
    fun todosAreCappedToThree() {
        val now = at(9, 50)
        val snapshot = WidgetSnapshotBuilder.build(
            todayCells = emptyList(),
            hasTimetableCache = false,
            config = config,
            now = now,
            balance = null,
            lowThreshold = 20,
            todos = listOf(todo("1"), todo("2"), todo("3"), todo("4"), todo("5")),
            hasTodoCache = true,
            weekText = "第 8 周",
            day = 1,
            updatedAt = now,
        )
        assertEquals(WidgetSnapshotBuilder.MAX_TODOS, snapshot.todos.items.size)
        assertEquals("待办1", snapshot.todos.items.first().title)
        assertTrue(snapshot.todos.hasCache)
    }

    @Test
    fun allEmptyWhenNothingCached() {
        val now = at(9, 50)
        val snapshot = WidgetSnapshotBuilder.build(
            todayCells = emptyList(),
            hasTimetableCache = false,
            config = config,
            now = now,
            balance = null,
            lowThreshold = 20,
            todos = emptyList(),
            hasTodoCache = false,
            weekText = "第 8 周",
            day = 1,
            updatedAt = now,
        )
        assertFalse(snapshot.courses.hasCache)
        assertNull(snapshot.electric)
        assertFalse(snapshot.todos.hasCache)
        assertTrue(snapshot.allEmpty)
    }

    @Test
    fun cachePresentButNoCoursesTodayIsNotAllEmpty() {
        val now = at(9, 50)
        val snapshot = WidgetSnapshotBuilder.build(
            todayCells = emptyList(),
            hasTimetableCache = true,
            config = config,
            now = now,
            balance = balance("40"),
            lowThreshold = 20,
            todos = emptyList(),
            hasTodoCache = true,
            weekText = "第 8 周",
            day = 1,
            updatedAt = now,
        )
        assertFalse(snapshot.allEmpty)
        assertNull(snapshot.courses.current)
        assertNull(snapshot.courses.next)
    }
}
