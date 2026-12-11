package com.union.campus

import com.union.campus.ui.screens.life.ElectricBar
import com.union.campus.ui.screens.life.MAX_AXIS_LABELS
import com.union.campus.ui.screens.life.axisLabelStep
import com.union.campus.ui.screens.life.axisTickIndices
import com.union.campus.ui.screens.life.axisTickIndicesEven
import com.union.campus.ui.screens.life.electricChartScale
import com.union.campus.ui.screens.life.electricChartSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 电费柱状图横轴：保留旧步长算法覆盖，并验证界面实际使用的均匀首尾刻度。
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

    @Test
    fun evenTicksHandleEmptyData() {
        assertEquals(emptyList<Int>(), axisTickIndicesEven(0, 8))
        assertEquals(emptyList<Int>(), axisTickIndicesEven(-1, 8))
    }

    @Test
    fun evenTicksKeepSingleItemRegardlessOfBudget() {
        for (labels in listOf(0, 1, 2, 8)) {
            assertEquals(listOf(0), axisTickIndicesEven(1, labels))
        }
    }

    @Test
    fun evenTicksKeepBothEndpointsWithOneLabelBudget() {
        // 当前算法至少返回首尾两个候选刻度；不把预算 1 误断言为只返回一个。
        assertEquals(listOf(0, 29), axisTickIndicesEven(30, 1))
    }

    @Test
    fun evenTicksIncludeFirstAndLastWithEvenSpacing() {
        val ticks = axisTickIndicesEven(30, 8)
        assertEquals(listOf(0, 4, 8, 12, 17, 21, 25, 29), ticks)
        val gaps = ticks.zipWithNext { a, b -> b - a }
        assertTrue(gaps.max() - gaps.min() <= 1)
    }

    @Test
    fun evenTicksKeepEveryLabelWhenBudgetAllows() {
        assertEquals((0..6).toList(), axisTickIndicesEven(7, 7))
        assertEquals((0..6).toList(), axisTickIndicesEven(7, 20))
    }

    @Test
    fun evenTicksAreUniqueOrderedAndWithinBounds() {
        for (count in 2..64) {
            for (labels in -1..count + 2) {
                val ticks = axisTickIndicesEven(count, labels)
                val context = "count=$count labels=$labels ticks=$ticks"
                assertEquals(context, 0, ticks.first())
                assertEquals(context, count - 1, ticks.last())
                assertEquals(context, ticks.distinct(), ticks)
                assertTrue(context, ticks.zipWithNext().all { (a, b) -> a < b })
                assertTrue(context, ticks.all { it in 0 until count })
                assertEquals(context, labels.coerceIn(2, count), ticks.size)
            }
        }
    }

    @Test
    fun evenTicksHandleBudgetFromExtremelyNarrowWidths() {
        val count = 30
        val widestLabelPx = 108
        val gapPx = 6
        for (widthPx in listOf(0, 1, 12, widestLabelPx - 1)) {
            // 按 AxisLabelRow 当前宽度预算公式构造输入；这里仅测候选索引，不测试布局放置。
            val maxFit = ((widthPx - widestLabelPx).coerceAtLeast(0) /
                (widestLabelPx + gapPx).coerceAtLeast(1)) + 1
            val labels = maxFit.coerceIn(1, minOf(MAX_AXIS_LABELS, count))
            assertEquals(1, labels)
            assertEquals("widthPx=$widthPx", listOf(0, 29), axisTickIndicesEven(count, labels))
        }
    }

    @Test
    fun chartSummaryNamesPeakLowAndSelection() {
        // 读屏整块图表只念一句：项数 + 峰值 + 最低 + 当前点选，逐条数据交给数据表。
        val bars = listOf(
            ElectricBar("07-01", 3.1),
            ElectricBar("07-02", 12.3),
            ElectricBar("07-03", 5.0),
        )
        assertEquals(
            "柱状图，共 3 项，峰值 12.3 度（07-02），最低 3.1 度（07-01），当前 07-03 5.0 度",
            electricChartSummary(bars, "度", { it.toString() }, activeIndex = 2),
        )
    }

    @Test
    fun chartSummarySkipsSelectedPeak() {
        // 当前选中的就是峰值那一根时，不重复播报「当前」。
        val bars = listOf(ElectricBar("07-02", 12.3), ElectricBar("07-01", 3.1))
        assertEquals(
            "柱状图，共 2 项，峰值 12.3 度（07-02），最低 3.1 度（07-01）",
            electricChartSummary(bars, "度", { it.toString() }, activeIndex = 0),
        )
    }

    @Test
    fun chartSummaryKeepsSingleBarShort() {
        // 只有一个数据点时峰谷是同一根，只念一次。
        val bars = listOf(ElectricBar("07-01", 4.0))
        assertEquals(
            "柱状图，共 1 项，峰值 4.0 度（07-01）",
            electricChartSummary(bars, "度", { it.toString() }),
        )
    }

    @Test
    fun chartSummaryHandlesEmptyInput() {
        assertEquals("柱状图，暂无用量数据", electricChartSummary(emptyList(), "度", { it.toString() }))
    }

    @Test
    fun allZeroRangeKeepsRealPeakZero() {
        // 全零区间：绘图分母回退 1.0，但标题/读屏用的真实峰值必须是 0，
        // 不能凭空显示「峰值 1 度」而数据表和读屏都念 0。
        val bars = listOf(ElectricBar("07-01", 0.0), ElectricBar("07-02", 0.0))
        val (actualMax, scaleMax) = electricChartScale(bars)
        assertEquals(0.0, actualMax, 0.0)
        assertEquals(1.0, scaleMax, 0.0)
        // 读屏与数据表本来就读 0，标题必须一致（同值时峰谷同一根，只念一次峰值）。
        assertEquals(
            "柱状图，共 2 项，峰值 0.0 度（07-01）",
            electricChartSummary(bars, "度", { it.toString() }),
        )
    }

    @Test
    fun nonZeroRangeUsesRealPeakForBoth() {
        val bars = listOf(ElectricBar("07-01", 3.1), ElectricBar("07-02", 12.3))
        val (actualMax, scaleMax) = electricChartScale(bars)
        assertEquals(12.3, actualMax, 0.0)
        assertEquals(12.3, scaleMax, 0.0)
    }

    @Test
    fun negativeValuesNeverProduceNegativePeak() {
        val bars = listOf(ElectricBar("07-01", -2.0))
        val (actualMax, scaleMax) = electricChartScale(bars)
        assertEquals(0.0, actualMax, 0.0)
        assertEquals(1.0, scaleMax, 0.0)
    }
}
