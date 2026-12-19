package com.union.campus

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 课表左右滑动翻周的源码契约（回归护栏）。
 *
 * 背景：`TimetableGrid` 内曾包过一层横向滚动容器 + 340dp 最小宽（commit 33388da），
 * 它与外层周切换 draggable 同向竞争——内层先把横向手势消费掉（窄屏下仅约 20dp 溢出），
 * 外层收不到足够拖动量，翻周永远走不到 onCommit，用户真机反馈左右滑翻不了周。
 *
 * 契约：网格区域只能有竖向滚动，横向手势的唯一所有者是外层 draggable。这里直接对
 * `TimetableGrid` 函数体断言，防止有人再把横向滚动容器加回来把翻周吃掉。
 * 真实手势时序仍需设备/模拟器验证，本测试只锁「不重新引入同向竞争者」这一结构性前提。
 */
class TimetableGridGestureContractTest {

    @Test
    fun timetableGridKeepsOnlyVerticalScrollSoWeekDragOwnsHorizontal() {
        val src = source("ui/screens/study/TimetableScreen.kt")
        val start = src.indexOf("private fun TimetableGrid(")
        val end = src.indexOf("private fun BreakBand(")
        assertTrue("TimetableGrid 与 BreakBand 的相对位置变了，契约提取失效", start in 0 until end)
        val grid = src.substring(start, end)

        assertFalse(
            "TimetableGrid 内不应再有横向滚动容器：它会与周切换 draggable 同向竞争并吃掉翻周手势",
            grid.contains("horizontalScroll"),
        )
        assertFalse(
            "TimetableGrid 内不应再用 340dp 最小宽撑出横向溢出（横向溢出＝内层可消费横向手势）",
            grid.contains("coerceAtLeast(340.dp)"),
        )
        assertTrue(
            "TimetableGrid 必须保留竖向滚动以滚动课表内容",
            grid.contains(".verticalScroll(rememberScrollState())"),
        )
    }

    @Test
    fun weekSwitchDragStaysHorizontalOnTheOuterContainer() {
        val src = source("ui/screens/study/TimetableScreen.kt")
        assertTrue("周切换仍应由 followDragFloat 外层驱动", src.contains(".followDragFloat("))
        assertTrue("周切换拖拽必须仍是横向", src.contains("axis = Orientation.Horizontal"))
    }

    private fun source(path: String): String {
        val relative = "src/main/java/com/union/campus/$path"
        return listOf(File(relative), File("app/$relative")).first { it.isFile }.readText()
    }
}
