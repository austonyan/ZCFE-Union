package com.union.campus

import com.union.campus.ui.screens.life.axisLabelStep
import com.union.campus.ui.screens.life.axisTickIndices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 电费柱状图横轴：7 天每天都标，30 天以上按宽度抽稀，
 * 且无论怎么抽，最新一天一定有标签。
 */
class ChartAxisTest {

    @Test
    fun sevenDaysKeepEveryLabel() {
        // 7 根柱子、1000px 宽、标签 120px、间隙 10px：一格约 143px，放得下。
        assertEquals(1, axisLabelStep(7, 1000, 120, 10))
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6), axisTickIndices(7, 1))
    }

    @Test
    fun thirtyDaysThinOutWithEvenSpacing() {
        // 30 根柱子：一格约 33px，放不下 120px 的日期，步长拉到 4。
        val step = axisLabelStep(30, 1000, 120, 10)
        assertEquals(4, step)
        val ticks = axisTickIndices(30, step)
        assertEquals(29, ticks.last())
        assertTrue(ticks.size <= 9)
        assertTrue(ticks.zipWithNext().all { (a, b) -> b - a == step })
    }

    @Test
    fun narrowScreenStillLeavesRoomForText() {
        // 360px 宽放 30 天：抽稀后相邻标签间距必须 >= 标签宽度 + 间隙。
        val width = 360
        val widest = 108
        val gap = 6
        val step = axisLabelStep(30, width, widest, gap)
        val ticks = axisTickIndices(30, step)
        val slot = width.toFloat() / 30
        assertTrue(step * slot >= widest + gap)
        assertTrue(ticks.contains(29))
    }

    @Test
    fun labelCountIsCapped() {
        // 60 天：不论屏幕多宽，刻度最多 8 个，且包含最后一天。
        val step = axisLabelStep(60, 1080, 120, 10)
        val ticks = axisTickIndices(60, step)
        assertTrue("刻度过多：${ticks.size}", ticks.size <= 8)
        assertEquals(59, ticks.last())
    }

    @Test
    fun monthChartKeepsNewestMonth() {
        // 近 6 个月：标签更宽（2026.09），一格 60px 放不下则抽稀，但最右侧月份保留。
        val step = axisLabelStep(6, 360, 60, 6)
        val ticks = axisTickIndices(6, step)
        assertEquals(5, ticks.last())
        assertTrue(ticks.size >= 2)
    }
}