package com.union.campus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Calendar
import java.util.concurrent.atomic.AtomicInteger

/**
 * 「此刻/明天」解析器离线回放矩阵：上午首课前、课间、午休、进行中、全结束见明天、
 * 周日跨周、缺失与已加载空的区分、跨学期边界、未知作息、两套楼栋作息互换。
 * 锚点：2026-09-07（周一）为第 1 周周一；第 8 周周三 2026-10-28、周日 2026-11-01；
 * 第 16 周周日 2026-12-27。
 */
class NowTomorrowResolverTest {

    // 两套作息互换各跑一遍：A = J 组 Early(10:20)、B = J 组 Late(10:40)。
    private val configJEarly = TimetableScheduleConfig(
        j1ToJ6Slot = MorningSlot.Early,
        fallbackGroup = BuildingGroup.J1ToJ6,
    )
    private val configJLate = TimetableScheduleConfig(
        j1ToJ6Slot = MorningSlot.Late,
        fallbackGroup = BuildingGroup.J1ToJ6,
    )

    private val anchorMs = LocalDate.of(2026, 9, 7)
        .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun at(date: LocalDate, hour: Int, minute: Int): Long =
        Calendar.getInstance().apply {
            set(Calendar.YEAR, date.year)
            set(Calendar.MONTH, date.monthValue - 1)
            set(Calendar.DAY_OF_MONTH, date.dayOfMonth)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun cell(
        id: String,
        name: String = id,
        day: Int,
        startSection: Int,
        endSection: Int = startSection,
        location: String = "J1-101",
    ) = CourseCell(
        id = id,
        name = name,
        teacher = "老师",
        location = location,
        day = day,
        sections = "$startSection-$endSection 节",
        startSection = startSection,
        endSection = endSection,
        weeks = "1-16",
    )

    private fun weekData(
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

    private fun snapshot(
        currentSemesterDm: String = "20260",
        timetableSemesterDm: String = "",
        config: TimetableScheduleConfig = configJEarly,
    ) = ResolverSnapshot(currentSemesterDm, timetableSemesterDm, anchorMs, config)

    private fun fetchFrom(
        weeks: Map<Pair<String, Int>, TimetableData?>,
    ): (String, Int) -> TimetableData? = { sem, week -> weeks[sem to week] }

    private val wed = LocalDate.of(2026, 10, 28) // 第 8 周周三
    private val thu = LocalDate.of(2026, 10, 29)
    private val sunW8 = LocalDate.of(2026, 11, 1) // 第 8 周周日
    private val monW9 = LocalDate.of(2026, 11, 2)

    @Test
    fun beforeFirstClassNextIsSectionOneAndTomorrowSameWeek() {
        val now = at(wed, 7, 0)
        val data = weekData(
            "20260", 8,
            mapOf(
                3 to listOf(cell("t1", day = 3, startSection = 1), cell("t5", day = 3, startSection = 5)),
                4 to listOf(cell("m2", day = 4, startSection = 2), cell("m1", day = 4, startSection = 1)),
            ),
        )
        val r = NowTomorrowResolver.resolve(snapshot(), now, fetchFrom(mapOf(("20260" to 8) to data)))
        assertEquals(8, r.today.week)
        assertEquals(3, r.today.day)
        assertEquals(wed, r.today.date)
        assertEquals(DayDataStatus.Loaded, r.today.status)
        assertNull(r.current)
        assertEquals("t1", r.next?.cell?.id)
        assertEquals(at(wed, 8, 20), r.next?.startAt)
        // 明天同周四：乱序传入也按开始时刻取首课，且时刻绑在明天日期上。
        assertEquals("20260" to 8, r.tomorrow.semesterDm to r.tomorrow.week)
        assertEquals(thu, r.tomorrow.date)
        assertEquals(4, r.tomorrow.day)
        assertEquals("m1", r.tomorrowFirstCell?.id)
        assertEquals(at(thu, 8, 20), r.tomorrowFirstTimed?.startAt)
    }

    @Test
    fun betweenClassesNextFollowsBuildingSlotBothConfigs() {
        for ((config, thirdStart) in listOf(configJEarly to "10:20", configJLate to "10:40")) {
            val now = at(wed, 9, 10) // 第 1 节 08:20–09:05 已结束，课间
            val data = weekData(
                "20260", 8,
                mapOf(3 to listOf(cell("t1", day = 3, startSection = 1), cell("t3", day = 3, startSection = 3))),
            )
            val r = NowTomorrowResolver.resolve(snapshot(config = config), now, fetchFrom(mapOf(("20260" to 8) to data)))
            assertNull(r.current)
            assertEquals("t3", r.next?.cell?.id)
            assertEquals(thirdStart, r.next?.info?.start)
        }
    }

    @Test
    fun lunchGapNextIsAfternoonFirstSection() {
        val now = at(wed, 13, 0) // 午休空档：第 4 节 12:00/12:20 后、第 5 节 14:30 前
        val data = weekData(
            "20260", 8,
            mapOf(
                3 to listOf(
                    cell("t3", day = 3, startSection = 3, endSection = 4),
                    cell("t5", day = 3, startSection = 5),
                ),
            ),
        )
        val r = NowTomorrowResolver.resolve(snapshot(), now, fetchFrom(mapOf(("20260" to 8) to data)))
        assertNull(r.current)
        assertEquals("t5", r.next?.cell?.id)
        assertEquals(at(wed, 14, 30), r.next?.startAt)
    }

    @Test
    fun lastClassInProgressIsCurrentAndNoNextToday() {
        val now = at(wed, 18, 40) // 第 9 节 18:30–19:15 进行中
        val data = weekData(
            "20260", 8,
            mapOf(
                3 to listOf(cell("t9", day = 3, startSection = 9)),
                4 to listOf(cell("m1", day = 4, startSection = 1)),
            ),
        )
        val r = NowTomorrowResolver.resolve(snapshot(), now, fetchFrom(mapOf(("20260" to 8) to data)))
        assertEquals("t9", r.current?.cell?.id)
        assertEquals(at(wed, 19, 15), r.current?.endAt)
        assertNull(r.next)
        assertEquals(listOf("t9"), r.todayRemaining.map { it.cell.id })
        assertEquals("m1", r.tomorrowFirstCell?.id)
    }

    @Test
    fun allEndedTodayRemainingEmptyAndTomorrowFirstVisible() {
        val now = at(wed, 20, 30) // 第 10 节 20:10 已结束
        val data = weekData(
            "20260", 8,
            mapOf(
                3 to listOf(cell("t1", day = 3, startSection = 1), cell("t10", day = 3, startSection = 10)),
                4 to listOf(cell("m1", day = 4, startSection = 1)),
            ),
        )
        val r = NowTomorrowResolver.resolve(snapshot(), now, fetchFrom(mapOf(("20260" to 8) to data)))
        assertNull(r.current)
        assertNull(r.next)
        assertTrue(r.todayRemaining.isEmpty())
        assertEquals(DayDataStatus.Loaded, r.today.status)
        assertEquals("m1", r.tomorrowFirstCell?.id)
        assertEquals(at(thu, 8, 20), r.tomorrowFirstTimed?.startAt)
    }

    @Test
    fun todayLoadedEmptyAndTomorrowLoadedIsDistinctFromNotSynced() {
        val now = at(wed, 9, 0)
        val data = weekData(
            "20260", 8,
            mapOf(4 to listOf(cell("m1", day = 4, startSection = 1))),
        )
        val r = NowTomorrowResolver.resolve(snapshot(), now, fetchFrom(mapOf(("20260" to 8) to data)))
        assertEquals(DayDataStatus.Empty, r.today.status)
        assertEquals(DayDataStatus.Loaded, r.tomorrow.status)
        assertEquals("m1", r.tomorrowFirstCell?.id)
    }

    @Test
    fun missingWeekDataIsNotSyncedNotEmpty() {
        val now = at(wed, 9, 0)
        val r = NowTomorrowResolver.resolve(snapshot(), now, fetchFrom(emptyMap()))
        assertEquals(DayDataStatus.NotSynced, r.today.status)
        assertEquals(DayDataStatus.NotSynced, r.tomorrow.status)
        assertTrue(r.today.cells.isEmpty())
        assertNull(r.current)
        assertNull(r.tomorrowFirstCell)
    }

    @Test
    fun mismatchedWeekDataIsNotSynced() {
        val now = at(wed, 9, 0)
        val wrong = weekData("20260", 9, mapOf(3 to listOf(cell("t1", day = 3, startSection = 1))))
        val r = NowTomorrowResolver.resolve(snapshot(), now, fetchFrom(mapOf(("20260" to 8) to wrong)))
        assertEquals(DayDataStatus.NotSynced, r.today.status)
    }

    @Test
    fun sundayNightCrossesToNextWeekMonday() {
        val now = at(sunW8, 21, 0)
        val weeks = mapOf(
            ("20260" to 8) to weekData("20260", 8, mapOf(7 to listOf(cell("su1", day = 7, startSection = 1)))),
            ("20260" to 9) to weekData("20260", 9, mapOf(1 to listOf(cell("m1", day = 1, startSection = 1)))),
        )
        val r = NowTomorrowResolver.resolve(snapshot(), now, fetchFrom(weeks))
        assertEquals(8, r.today.week)
        assertEquals("20260" to 9, r.tomorrow.semesterDm to r.tomorrow.week)
        assertEquals(monW9, r.tomorrow.date)
        assertEquals(1, r.tomorrow.day)
        assertEquals("m1", r.tomorrowFirstCell?.id)
        assertEquals(at(monW9, 8, 20), r.tomorrowFirstTimed?.startAt)
    }

    @Test
    fun sundayNextWeekMissingIsNotSyncedAndEmptyLoadedIsEmpty() {
        val now = at(sunW8, 21, 0)
        val todayWeek = weekData("20260", 8, mapOf(7 to listOf(cell("su1", day = 7, startSection = 1))))

        val missing = NowTomorrowResolver.resolve(
            snapshot(), now, fetchFrom(mapOf(("20260" to 8) to todayWeek)),
        )
        assertEquals(DayDataStatus.NotSynced, missing.tomorrow.status)
        assertNull(missing.tomorrowFirstCell)

        val emptyLoaded = NowTomorrowResolver.resolve(
            snapshot(), now,
            fetchFrom(mapOf(("20260" to 8) to todayWeek, ("20260" to 9) to weekData("20260", 9))),
        )
        assertEquals("20260" to 9, emptyLoaded.tomorrow.semesterDm to emptyLoaded.tomorrow.week)
        assertEquals(DayDataStatus.Empty, emptyLoaded.tomorrow.status)
        assertNull(emptyLoaded.tomorrowFirstCell)
    }

    @Test
    fun crossSemesterSundayOfLastWeekGoesToNextTermWeekOne() {
        val sunW16 = LocalDate.of(2026, 12, 27)
        val now = at(sunW16, 21, 0)
        val weeks = mapOf(
            ("20260" to 16) to weekData(
                "20260", 16,
                mapOf(7 to listOf(cell("su1", day = 7, startSection = 1))),
                maxWeek = 16,
            ),
            ("20261" to 1) to weekData("20261", 1, mapOf(1 to listOf(cell("nm1", day = 1, startSection = 3)))),
        )
        val r = NowTomorrowResolver.resolve(snapshot(), now, fetchFrom(weeks))
        assertEquals(16, r.today.week)
        assertEquals("20261" to 1, r.tomorrow.semesterDm to r.tomorrow.week)
        assertEquals(LocalDate.of(2026, 12, 28), r.tomorrow.date)
        assertEquals("nm1", r.tomorrowFirstCell?.id)
        assertEquals(DayDataStatus.Loaded, r.tomorrow.status)
    }

    @Test
    fun crossSemesterNextTermMissingIsNotSyncedWithoutFabrication() {
        val sunW16 = LocalDate.of(2026, 12, 27)
        val now = at(sunW16, 21, 0)
        val weeks = mapOf(
            ("20260" to 16) to weekData("20260", 16, maxWeek = 16),
        )
        val r = NowTomorrowResolver.resolve(snapshot(), now, fetchFrom(weeks))
        assertEquals("20261" to 1, r.tomorrow.semesterDm to r.tomorrow.week)
        assertEquals(DayDataStatus.NotSynced, r.tomorrow.status)
        assertTrue(r.tomorrow.cells.isEmpty())
        assertNull(r.tomorrowFirstCell)
    }

    @Test
    fun nextSemesterDmRollsTermSlotsAndKeepsFormat() {
        assertEquals("20261", NowTomorrowResolver.nextSemesterDm("20260"))
        assertEquals("20262", NowTomorrowResolver.nextSemesterDm("20261"))
        assertEquals("20270", NowTomorrowResolver.nextSemesterDm("20262"))
        assertEquals("202720280", NowTomorrowResolver.nextSemesterDm("202620262"))
    }

    @Test
    fun buildingSchedulesDecideCurrentAtSameInstantBothConfigs() {
        val cellsToday = listOf(
            cell("j3", name = "J楼课", day = 3, startSection = 3, location = "J1-101"),
            cell("s3", name = "S楼课", day = 3, startSection = 3, location = "S2-201"),
        )
        val data = weekData("20260", 8, mapOf(3 to cellsToday))
        val now = at(wed, 10, 30) // 一套已开课 10:20、另一套 10:40 未开

        val earlyJ = NowTomorrowResolver.resolve(
            snapshot(config = configJEarly), now, fetchFrom(mapOf(("20260" to 8) to data)),
        )
        assertEquals("j3", earlyJ.current?.cell?.id)
        assertEquals("s3", earlyJ.next?.cell?.id)
        assertEquals("10:40", earlyJ.next?.info?.start)

        val lateJ = NowTomorrowResolver.resolve(
            snapshot(config = configJLate), now, fetchFrom(mapOf(("20260" to 8) to data)),
        )
        assertEquals("s3", lateJ.current?.cell?.id)
        assertEquals("j3", lateJ.next?.cell?.id)
        assertEquals("10:40", lateJ.next?.info?.start)
    }

    @Test
    fun unknownScheduleNeverBecomesTimedCurrentOrNext() {
        val now = at(wed, 8, 0)
        val data = weekData(
            "20260", 8,
            mapOf(
                3 to listOf(
                    cell("bad0", day = 3, startSection = 0, endSection = 0),
                    cell("bad11", day = 3, startSection = 11, endSection = 11),
                    cell("t5", day = 3, startSection = 5),
                ),
                4 to listOf(cell("mbad", day = 4, startSection = 0, endSection = 0)),
            ),
        )
        val r = NowTomorrowResolver.resolve(snapshot(), now, fetchFrom(mapOf(("20260" to 8) to data)))
        assertNull(r.current)
        assertEquals("t5", r.next?.cell?.id)
        assertEquals(listOf("bad0", "bad11"), r.today.unknown.map { it.id })
        assertTrue(r.hasUnknownToday)
        // 明天只有未知作息课：无定时首课，按节次顺序给出首个未知课，不冒充默认时刻。
        assertEquals(DayDataStatus.Loaded, r.tomorrow.status)
        assertNull(r.tomorrowFirstTimed)
        assertEquals("mbad", r.tomorrowFirstUnknown?.id)
        assertEquals("mbad", r.tomorrowFirstCell?.id)
    }

    @Test
    fun timetableBrowsingSemesterDoesNotMoveResolution() {
        val now = at(wed, 9, 0)
        val requests = mutableListOf<Pair<String, Int>>()
        val data = weekData("20260", 8, mapOf(3 to listOf(cell("t1", day = 3, startSection = 1))))
        NowTomorrowResolver.resolve(
            snapshot(timetableSemesterDm = "20251"), now,
        ) { sem, week ->
            requests += sem to week
            data
        }
        assertTrue(requests.isNotEmpty())
        assertTrue(requests.all { it.first == "20260" })

        // 现行学期缺失时按月份估算：2026 年 10 月属 20260 秋季学期。
        assertEquals("20260", snapshot(currentSemesterDm = "").effectiveSemesterDm(now))
    }

    @Test
    fun sameWeekFetchesOnceCrossWeekFetchesTwice() {
        val calls = AtomicInteger(0)
        val wedData = weekData("20260", 8, mapOf(3 to listOf(cell("t1", day = 3, startSection = 1))))
        NowTomorrowResolver.resolve(snapshot(), at(wed, 9, 0)) { _, _ ->
            calls.incrementAndGet()
            wedData
        }
        assertEquals(1, calls.get())

        calls.set(0)
        val sunData = weekData("20260", 8, mapOf(7 to listOf(cell("su", day = 7, startSection = 1))))
        val monData = weekData("20260", 9, mapOf(1 to listOf(cell("m1", day = 1, startSection = 1))))
        NowTomorrowResolver.resolve(snapshot(), at(sunW8, 21, 0)) { sem, week ->
            calls.incrementAndGet()
            if (week == 9) monData else sunData
        }
        assertEquals(2, calls.get())
    }

    @Test
    fun exactEndInstantIsNotCurrent() {
        val now = at(wed, 9, 5) // 第 1 节结束时刻
        val data = weekData(
            "20260", 8,
            mapOf(3 to listOf(cell("t1", day = 3, startSection = 1), cell("t3", day = 3, startSection = 3))),
        )
        val r = NowTomorrowResolver.resolve(snapshot(), now, fetchFrom(mapOf(("20260" to 8) to data)))
        assertNull(r.current)
        assertEquals("t3", r.next?.cell?.id)
        assertNotNull(r.todayRemaining.firstOrNull { it.cell.id == "t3" })
    }
}
