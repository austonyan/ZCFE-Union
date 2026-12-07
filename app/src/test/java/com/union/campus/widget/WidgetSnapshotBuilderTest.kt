package com.union.campus.widget

import com.union.campus.domain.BuildingGroup
import com.union.campus.domain.CourseCell
import com.union.campus.domain.ElectricBalance
import com.union.campus.domain.MorningSlot
import com.union.campus.domain.TimetableScheduleConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** 小组件快照构建：课程列表/当前课、楼栋作息、低电量判断与洗浴状态。 */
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

    @Test
    fun coursesAreSortedByStartTime() {
        val now = at(9, 50) // 第 3 节 10:20，第 5 节 14:30
        val snapshot = WidgetSnapshotBuilder.build(
            todayCells = listOf(cell("a", 5), cell("b", 3)), // 乱序传入
            hasTimetableCache = true,
            config = config,
            now = now,
            balance = null,
            lowThreshold = 20,
            weekText = "第 8 周",
            day = 1,
        )
        assertEquals(
            listOf("高等数学b", "高等数学a"),
            snapshot.courses.items.map { it.name },
        )
        assertEquals("10:20", snapshot.courses.items[0].startText)
        assertEquals("14:30", snapshot.courses.items[1].startText)
        assertFalse(snapshot.courses.items[0].isCurrent)
        assertEquals(0, snapshot.courses.items[0].remainingMinutes)
    }

    @Test
    fun inProgressCourseIsCurrentWithRemainingMinutes() {
        val now = at(10, 30) // 第 3 节 10:20–11:05 进行中
        val snapshot = WidgetSnapshotBuilder.build(
            todayCells = listOf(cell("b", 3), cell("a", 5)),
            hasTimetableCache = true,
            config = config,
            now = now,
            balance = null,
            lowThreshold = 20,
            weekText = "第 8 周",
            day = 1,
        )
        val current = snapshot.courses.items.first { it.isCurrent }
        assertEquals("高等数学b", current.name)
        assertEquals(35, current.remainingMinutes)
        assertEquals("14:30", snapshot.courses.items.last().startText)
        assertFalse(snapshot.courses.items.last().isCurrent)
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
            weekText = "第 8 周",
            day = 1,
        )
        val course = snapshot.courses.items.single()
        assertEquals("10:40", course.startText)
        assertFalse(course.isCurrent)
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
            weekText = "第 8 周",
            day = 1,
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
            weekText = "第 8 周",
            day = 1,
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
            weekText = "第 8 周",
            day = 1,
        )
        assertEquals("—", snapshot.electric?.kwhText)
        assertNull(snapshot.electric?.kwhValue)
        assertFalse(snapshot.electric?.isLow == true)
    }

    @Test
    fun showerStateIsCarriedIntoSnapshot() {
        val now = at(9, 50)
        val snapshot = WidgetSnapshotBuilder.build(
            todayCells = emptyList(),
            hasTimetableCache = false,
            config = config,
            now = now,
            balance = null,
            lowThreshold = 20,
            weekText = "第 8 周",
            day = 1,
            shower = WidgetShower(
                inSession = true,
                deviceName = "一号设备",
                areaName = "测试区域",
                elapsedSec = 120,
            ),
        )
        assertTrue(snapshot.shower?.inSession == true)
        assertEquals("一号设备", snapshot.shower?.deviceName)
        assertEquals(120, snapshot.shower?.elapsedSec)
    }

    @Test
    fun cachePresentButNoCoursesTodayHasEmptyItems() {
        val now = at(9, 50)
        val snapshot = WidgetSnapshotBuilder.build(
            todayCells = emptyList(),
            hasTimetableCache = true,
            config = config,
            now = now,
            balance = balance("40"),
            lowThreshold = 20,
            weekText = "第 8 周",
            day = 1,
        )
        assertTrue(snapshot.courses.hasCache)
        assertTrue(snapshot.courses.items.isEmpty())
        assertFalse(snapshot.electric?.isLow == true)
    }
}