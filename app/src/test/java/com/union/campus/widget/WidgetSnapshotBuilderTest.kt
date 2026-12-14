package com.union.campus.widget

import com.union.campus.domain.BuildingGroup
import com.union.campus.domain.CourseCell
import com.union.campus.domain.DayCourses
import com.union.campus.domain.DayDataStatus
import com.union.campus.domain.ElectricBalance
import com.union.campus.domain.MorningSlot
import com.union.campus.domain.NowTomorrowResolver
import com.union.campus.domain.ResolverSnapshot
import com.union.campus.domain.TimetableData
import com.union.campus.domain.TimetableScheduleConfig
import com.union.campus.domain.TodoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Calendar

/** 小组件快照构建：课程行序（当前→剩余→明天首课）与高度截取、楼栋作息、低电量判断与洗浴状态。 */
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

    // ---- 与今天页共用解析器的新入口：行序、截断、明天三态 ----

    private val anchorMs = LocalDate.of(2026, 9, 7)
        .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val wedW8 = LocalDate.of(2026, 10, 28)
    private val sunW8 = LocalDate.of(2026, 11, 1)

    private fun atDate(date: LocalDate, hour: Int, minute: Int): Long =
        Calendar.getInstance().apply {
            set(Calendar.YEAR, date.year)
            set(Calendar.MONTH, date.monthValue - 1)
            set(Calendar.DAY_OF_MONTH, date.dayOfMonth)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun cellAt(id: String, day: Int, startSection: Int, location: String = "J1-101") = CourseCell(
        id = id,
        name = "课程$id",
        teacher = "张老师",
        location = location,
        day = day,
        sections = "$startSection 节",
        startSection = startSection,
        endSection = startSection,
        weeks = "1-16",
    )

    private fun weekDataAt(
        semesterDm: String,
        week: Int,
        cellsByDay: Map<Int, List<CourseCell>> = emptyMap(),
        maxWeek: Int = 25,
    ) = TimetableData(
        semesterDm = semesterDm,
        week = week,
        days = (1..7).map { day -> DayCourses(day, cellsByDay[day].orEmpty()) },
        fetchedAt = 0L,
        maxWeek = maxWeek,
    )

    private fun buildFromResolution(
        now: Long,
        weeks: Map<Pair<String, Int>, TimetableData?>,
        config: TimetableScheduleConfig = this.config,
    ): WidgetSnapshot {
        val resolution = NowTomorrowResolver.resolve(
            ResolverSnapshot("20260", "", anchorMs, config), now,
        ) { sem, week -> weeks[sem to week] }
        return WidgetSnapshotBuilder.build(
            resolution = resolution,
            now = now,
            balance = null,
            lowThreshold = 20,
            weekText = "第 ${resolution.today.week} 周",
            day = resolution.today.day,
        )
    }

    @Test
    fun legacyBuildFiltersEndedCourses() {
        val now = at(10, 30) // 第 1 节已结束、第 3 节进行中（Early 作息）
        val snapshot = WidgetSnapshotBuilder.build(
            todayCells = listOf(cell("a", 1), cell("b", 3)),
            hasTimetableCache = true,
            config = config,
            now = now,
            balance = null,
            lowThreshold = 20,
            weekText = "第 8 周",
            day = 1,
        )
        assertEquals(listOf("高等数学b"), snapshot.courses.items.map { it.name })
        assertTrue(snapshot.courses.items.single().isCurrent)
    }

    @Test
    fun resolutionRowsAreCurrentThenRemainingThenTomorrowFirst() {
        val now = atDate(wedW8, 10, 30) // 第 3 节进行中（Early）
        val snapshot = buildFromResolution(
            now,
            mapOf(
                ("20260" to 8) to weekDataAt(
                    "20260", 8,
                    mapOf(
                        3 to listOf(cellAt("t1", 3, 1), cellAt("t3", 3, 3), cellAt("t5", 3, 5)),
                        4 to listOf(cellAt("m1", 4, 1)),
                    ),
                ),
            ),
        )
        // 已结束的第 1 节不再占行；当前课第一行，明天首课带日期前缀排最后。
        assertEquals(listOf("课程t3", "课程t5", "课程m1"), snapshot.courses.items.map { it.name })
        assertTrue(snapshot.courses.items[0].isCurrent)
        assertEquals(35, snapshot.courses.items[0].remainingMinutes)
        val tomorrowRow = snapshot.courses.items.last()
        assertTrue(tomorrowRow.isTomorrow)
        assertEquals("明天 · 周四", tomorrowRow.dayLabel)
        assertEquals("08:20", tomorrowRow.startText)
        assertFalse(tomorrowRow.isCurrent)
        assertNull(snapshot.courses.tomorrowMessage)
        assertEquals(DayDataStatus.Loaded, snapshot.courses.tomorrowStatus)
    }

    @Test
    fun truncationKeepsCurrentCourseVisibleInFirstRow() {
        // 四节课：上课时已是第 3 节（第 5 节进行中），旧口径截前 2 行会把当前课截掉。
        val now = atDate(wedW8, 14, 40) // 第 5 节 14:30–15:15 进行中
        val snapshot = buildFromResolution(
            now,
            mapOf(
                ("20260" to 8) to weekDataAt(
                    "20260", 8,
                    mapOf(
                        3 to listOf(
                            cellAt("t1", 3, 1), cellAt("t3", 3, 3),
                            cellAt("t5", 3, 5), cellAt("t7", 3, 7),
                        ),
                        4 to listOf(cellAt("m1", 4, 1)),
                    ),
                ),
            ),
        )
        assertEquals(listOf("课程t5", "课程t7", "课程m1"), snapshot.courses.items.map { it.name })
        val twoRows = snapshot.courses.visibleItems(2)
        assertEquals(2, twoRows.size)
        assertEquals("课程t5", twoRows.first().name)
        assertTrue(twoRows.first().isCurrent)
        assertEquals(3, snapshot.courses.visibleItems(4).size)
    }

    @Test
    fun allEndedAndTomorrowEmptyShowsTomorrowNoClassMessage() {
        val now = atDate(wedW8, 20, 30)
        val snapshot = buildFromResolution(
            now,
            mapOf(
                ("20260" to 8) to weekDataAt(
                    "20260", 8,
                    mapOf(3 to listOf(cellAt("t1", 3, 1))),
                ),
            ),
        )
        assertTrue(snapshot.courses.hasCache)
        assertTrue(snapshot.courses.items.isEmpty())
        assertEquals(DayDataStatus.Empty, snapshot.courses.tomorrowStatus)
        assertEquals("明天没有课", snapshot.courses.tomorrowMessage)
    }

    @Test
    fun allEndedSundayAndNextWeekMissingShowsTomorrowNotSynced() {
        val now = atDate(sunW8, 21, 0)
        val snapshot = buildFromResolution(
            now,
            mapOf(
                ("20260" to 8) to weekDataAt(
                    "20260", 8,
                    mapOf(7 to listOf(cellAt("su1", 7, 1))),
                ),
            ),
        )
        assertTrue(snapshot.courses.items.isEmpty())
        assertEquals(DayDataStatus.NotSynced, snapshot.courses.tomorrowStatus)
        assertEquals("明天课表未同步", snapshot.courses.tomorrowMessage)
    }

    @Test
    fun tomorrowMessageReservesLastRowOnlyWhenRowsRemain() {
        val now = atDate(wedW8, 9, 50)
        val oneLeft = buildFromResolution(
            now,
            mapOf(
                ("20260" to 8) to weekDataAt(
                    "20260", 8,
                    mapOf(3 to listOf(cellAt("t5", 3, 5))),
                ),
            ),
        )
        assertEquals("明天没有课", oneLeft.courses.tomorrowMessage)
        assertTrue(oneLeft.courses.reservesTomorrowRow(3))
        assertEquals(listOf("课程t5"), oneLeft.courses.visibleItems(3).map { it.name })
        assertFalse(oneLeft.courses.reservesTomorrowRow(1))
        assertEquals(listOf("课程t5"), oneLeft.courses.visibleItems(1).map { it.name })

        val full = buildFromResolution(
            now,
            mapOf(
                ("20260" to 8) to weekDataAt(
                    "20260", 8,
                    mapOf(
                        3 to listOf(cellAt("t3", 3, 3), cellAt("t5", 3, 5), cellAt("t7", 3, 7)),
                    ),
                ),
            ),
        )
        assertFalse(full.courses.reservesTomorrowRow(3))
        assertEquals(3, full.courses.visibleItems(3).size)
    }

    @Test
    fun sundayCrossWeekTomorrowRowUsesNextWeekMonday() {
        val now = atDate(sunW8, 21, 0)
        val snapshot = buildFromResolution(
            now,
            mapOf(
                ("20260" to 8) to weekDataAt(
                    "20260", 8,
                    mapOf(7 to listOf(cellAt("su1", 7, 1))),
                ),
                ("20260" to 9) to weekDataAt(
                    "20260", 9,
                    mapOf(1 to listOf(cellAt("m2", 1, 2))),
                ),
            ),
        )
        val row = snapshot.courses.items.single()
        assertTrue(row.isTomorrow)
        assertEquals("明天 · 周一", row.dayLabel)
        assertEquals("09:15", row.startText)
        assertEquals("课程m2", row.name)
    }

    @Test
    fun tomorrowUnknownOnlyStillGetsOneRowWithoutFakeStartTime() {
        val now = atDate(wedW8, 20, 30)
        val snapshot = buildFromResolution(
            now,
            mapOf(
                ("20260" to 8) to weekDataAt(
                    "20260", 8,
                    mapOf(
                        3 to listOf(cellAt("t1", 3, 1)),
                        4 to listOf(cellAt("mbad", 4, 0)),
                    ),
                ),
            ),
        )
        val row = snapshot.courses.items.single()
        assertTrue(row.isTomorrow)
        assertEquals("课程mbad", row.name)
        assertEquals("", row.startText)
        assertEquals(DayDataStatus.Loaded, snapshot.courses.tomorrowStatus)
        assertNull(snapshot.courses.tomorrowMessage)
    }

    @Test
    fun todayNotSyncedButTomorrowSyncedStillShowsTomorrowRow() {
        val now = atDate(sunW8, 21, 0)
        val snapshot = buildFromResolution(
            now,
            mapOf(
                ("20260" to 9) to weekDataAt(
                    "20260", 9,
                    mapOf(1 to listOf(cellAt("m1", 1, 1))),
                ),
            ),
        )
        assertFalse(snapshot.courses.hasCache)
        val row = snapshot.courses.items.single()
        assertTrue(row.isTomorrow)
        assertEquals("明天 · 周一", row.dayLabel)
    }

    @Test
    fun swappedBuildingConfigChangesTomorrowFirstStartText() {
        // 另一套配置：J 组 Late 时 S 组 Early，第 3 节 10:20；明天首课在 S 楼时按其作息显示。
        val swapped = TimetableScheduleConfig(
            j1ToJ6Slot = MorningSlot.Late,
            fallbackGroup = BuildingGroup.J1ToJ6,
        )
        val now = atDate(wedW8, 20, 30)
        val snapshot = buildFromResolution(
            now,
            mapOf(
                ("20260" to 8) to weekDataAt(
                    "20260", 8,
                    mapOf(
                        3 to listOf(cellAt("t1", 3, 1)),
                        4 to listOf(cellAt("ms", 4, 3, location = "S2-201")),
                    ),
                ),
            ),
            config = swapped,
        )
        assertEquals("10:20", snapshot.courses.items.single().startText)
    }

    // ---- 待办区块：纯缓存口径映射、高度截取与溢出计数 ----

    private fun todo(
        id: String,
        title: String = "待办$id",
        subtitle: String = "来源$id",
        dueText: String = "2026-11-02",
        deepLink: String = "homework",
    ) = TodoItem(
        id = id,
        source = "xxt",
        type = "homework",
        title = title,
        subtitle = subtitle,
        dueText = dueText,
        deepLink = deepLink,
    )

    @Test
    fun todosAreCarriedInOrderWithFieldsAndDeepLinks() {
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
            todos = listOf(
                todo("exam", title = "考试倒计时", subtitle = "高等数学 · 2026-11-05 09:00", dueText = "", deepLink = "exams"),
                todo("hw", title = " 学习通作业：实验报告 ", subtitle = " 软件工程 ", dueText = "2026-11-02"),
                // 深链为空时回落今天页，不落到未知路由；标题为空的行不展示。
                todo("blanklink", deepLink = "  "),
                todo("notitle", title = "   "),
            ),
        )
        assertEquals(listOf("考试倒计时", "学习通作业：实验报告", "待办blanklink"), snapshot.todos.map { it.title })
        assertEquals("exams", snapshot.todos[0].deepLink)
        assertEquals("", snapshot.todos[0].dueText)
        assertEquals("软件工程", snapshot.todos[1].subtitle)
        assertEquals("2026-11-02", snapshot.todos[1].dueText)
        assertEquals("homework", snapshot.todos[1].deepLink)
        assertEquals("today", snapshot.todos[2].deepLink)
    }

    @Test
    fun todoVisibilityTruncatesByRowsAndReportsOverflow() {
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
            todos = listOf(todo("a"), todo("b"), todo("c"), todo("d")),
        )
        assertEquals(listOf("待办a", "待办b", "待办c"), snapshot.visibleTodos(3).map { it.title })
        assertEquals(1, snapshot.todoOverflow(3))
        assertEquals(2, snapshot.visibleTodos(2).size)
        assertEquals(2, snapshot.todoOverflow(2))
        assertTrue(snapshot.visibleTodos(0).isEmpty())
        assertEquals(4, snapshot.todoOverflow(0))
        assertEquals(4, snapshot.visibleTodos(99).size)
        assertEquals(0, snapshot.todoOverflow(99))
    }

    @Test
    fun todosDefaultToEmptyWhenNotProvided() {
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
        )
        assertTrue(snapshot.todos.isEmpty())
        assertTrue(snapshot.visibleTodos(3).isEmpty())
        assertEquals(0, snapshot.todoOverflow(3))
    }
}