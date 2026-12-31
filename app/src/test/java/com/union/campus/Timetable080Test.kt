package com.union.campus

import com.union.campus.domain.TimetableData
import com.union.campus.ui.screens.study.ClassTimetableDisplayCache
import com.union.campus.ui.screens.study.ClassTimetableDisplayKey
import com.union.campus.ui.screens.study.classTimetableDisplayData
import com.union.campus.ui.screens.study.shouldComposeTimetableGrid
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 0.8.0 课表性能结构与快照契约（JVM 侧）：
 * - TT-1 邻周组合门控函数：静止只当前周、拖动/吸附才邻周、退场层不组合邻周；
 * - TT-5 班级展示数据缓存键覆盖全部输入且有界；
 * - 源码契约锁定 derivedStateOf 快照、几何缓存 key、分钟时钟范围与 Ready.dayCount。
 */
class Timetable080Test {

    private val startMs = LocalDate.of(2026, 9, 7)
        .atStartOfDay(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli()

    private fun data(week: Int = 1, weekStart: String = "2026-09-07") = TimetableData(
        semesterDm = "20261",
        week = week,
        days = emptyList(),
        fetchedAt = 0L,
        maxWeek = 25,
        weekStart = weekStart,
        semesterName = "2026 秋",
    )

    @Test
    fun neighborGridGatingOnlyComposesNeighborsWhileSlidingAndNeverOnExitLayer() {
        // 静止：只有 contentWeek 自己的网格进入组合。
        assertTrue(shouldComposeTimetableGrid(pageWeek = 3, contentWeek = 3, isLiveContent = true, neighborPagesActive = false))
        assertFalse(shouldComposeTimetableGrid(pageWeek = 2, contentWeek = 3, isLiveContent = true, neighborPagesActive = false))
        assertFalse(shouldComposeTimetableGrid(pageWeek = 4, contentWeek = 3, isLiveContent = true, neighborPagesActive = false))

        // 拖动/吸附/相邻按钮翻周：实时层的邻周进入组合。
        assertTrue(shouldComposeTimetableGrid(pageWeek = 2, contentWeek = 3, isLiveContent = true, neighborPagesActive = true))
        assertTrue(shouldComposeTimetableGrid(pageWeek = 3, contentWeek = 3, isLiveContent = true, neighborPagesActive = true))
        assertTrue(shouldComposeTimetableGrid(pageWeek = 4, contentWeek = 3, isLiveContent = true, neighborPagesActive = true))

        // 跨周淡变退场层：即使门控为真也只保留自己的当前周。
        assertTrue(shouldComposeTimetableGrid(pageWeek = 3, contentWeek = 3, isLiveContent = false, neighborPagesActive = true))
        assertFalse(shouldComposeTimetableGrid(pageWeek = 2, contentWeek = 3, isLiveContent = false, neighborPagesActive = true))
        assertFalse(shouldComposeTimetableGrid(pageWeek = 4, contentWeek = 3, isLiveContent = false, neighborPagesActive = true))
    }

    @Test
    fun classDisplayDataUsesMyTimetableStartAnchorAndCachesByFullInputKey() {
        val cache = ClassTimetableDisplayCache(maxEntries = 4)
        val base = data()

        val week3 = classTimetableDisplayData(base, week = 3, firstWeekStartMs = startMs, semesterDm = "20261", cache = cache)
        assertEquals(3, week3.week)
        assertEquals("2026-09-21", week3.weekStart)
        assertSame(
            "相同输入必须命中缓存，不重复 copy 整周数据",
            week3,
            classTimetableDisplayData(base, week = 3, firstWeekStartMs = startMs, semesterDm = "20261", cache = cache),
        )

        val week4 = classTimetableDisplayData(base, week = 4, firstWeekStartMs = startMs, semesterDm = "20261", cache = cache)
        assertEquals("2026-09-28", week4.weekStart)
        assertNotSame(week3, week4)

        val movedAnchor = classTimetableDisplayData(
            base,
            week = 3,
            firstWeekStartMs = startMs + 7L * 24 * 60 * 60 * 1000,
            semesterDm = "20261",
            cache = cache,
        )
        assertEquals("2026-09-28", movedAnchor.weekStart)

        val changedData = base.copy(semesterName = "2026 春")
        val changed = classTimetableDisplayData(changedData, week = 3, firstWeekStartMs = startMs, semesterDm = "20261", cache = cache)
        assertEquals("2026 春", changed.semesterName)
    }

    @Test
    fun classDisplayCacheKeyIncludesEveryInputAndStaysBounded() {
        val base = data()
        val key = ClassTimetableDisplayKey(base, week = 2, firstWeekStartMs = startMs, semesterDm = "20261", zoneId = "Asia/Shanghai")
        assertNotEquals(key, key.copy(data = base.copy(semesterName = "other")))
        assertNotEquals(key, key.copy(week = 3))
        assertNotEquals(key, key.copy(firstWeekStartMs = startMs + 1))
        assertNotEquals(key, key.copy(semesterDm = "20262"))
        assertNotEquals(key, key.copy(zoneId = "UTC"))

        val cache = ClassTimetableDisplayCache(maxEntries = 2)
        var computed = 0
        val keys = (1..4).map { week ->
            ClassTimetableDisplayKey(base, week, startMs, "20261", "Asia/Shanghai")
        }
        keys.forEach { item ->
            cache.getOrPut(item) {
                computed++
                base.copy(week = item.week)
            }
        }
        assertEquals(4, computed)
        assertEquals("缓存必须限制增长", 2, cache.size)

        cache.getOrPut(keys.last()) { computed++; base }
        assertEquals("最近写入的键仍应命中", 4, computed)
        cache.getOrPut(keys.first()) { computed++; base }
        assertEquals("最早的键已被淘汰，重新计算", 5, computed)
        assertEquals(2, cache.size)
    }

    @Test
    fun timetableScreenKeepsSnapshotDerivedPagesAndCachesGeometryAndClock() {
        val src = source("ui/screens/study/TimetableScreen.kt")

        val pagesBlock = src.substringAfter("val visiblePages by remember(")
            .substringBefore("PrismRefreshContainer(")
        assertTrue("visiblePages 必须由 derivedStateOf 收敛", pagesBlock.contains("derivedStateOf"))
        assertTrue("我的课表在 derivedStateOf 内读取 SnapshotStateMap", pagesBlock.contains("weekPages.toMap()"))
        assertTrue("班级课表在 derivedStateOf 内读取 SnapshotStateMap", pagesBlock.contains("classWeekPages.entries"))
        assertTrue("学期/班级/开学日变化必须使 derivedState 重建", pagesBlock.contains("firstWeekStartMs"))

        val contentModel = src.substringAfter("private data class TimetableWeekContent(")
            .substringBefore("internal data class ClassTimetableDisplayKey")
        assertTrue("退场层依赖不可变 pages 快照", contentModel.contains("val pages: Map<Int, WeekPage>"))
        assertFalse("分钟时钟不应进入 targetState，否则每分钟重建整层内容", contentModel.contains("nowTick"))

        assertTrue("静止/拖动/退场层组合门控", src.contains("shouldComposeTimetableGrid("))
        assertTrue("拖动开始就打开邻周门控", src.contains("if (!neighborPagesActive) neighborPagesActive = true"))

        val geometryBlock = src.substringAfter("val geometry = remember(")
            .substringBefore("buildTimetableGridGeometry(")
        listOf("maxHeight", "gridScale", "fontScale", "density.fontScale", "visibleEnd", "displayedDays", "isCompact").forEach {
            assertTrue("几何 cache key 必须包含 $it", geometryBlock.contains(it))
        }
        assertTrue("dayCount 随 WeekPage.Ready 缓存", src.contains("val dayCount: Int = dayCountOf(data)"))
        assertTrue("weekRange 按日期 remember", src.contains("val weekRange = remember(weekStartDate)"))
        assertTrue("spoken 已在展示预计算中生成", src.contains("CellPresentation(bg, onBg, shownLocation, spoken)"))
    }

    private fun source(path: String): String {
        val relative = "src/main/java/com/union/campus/$path"
        return listOf(File(relative), File("app/$relative")).first { it.isFile }.readText()
    }
}
