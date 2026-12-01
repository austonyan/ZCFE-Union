package com.union.campus

import com.union.campus.ui.prism.DragFlickProjection
import com.union.campus.ui.prism.settleTarget
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 课表左右滑动的落点判定（`settleTarget`）。
 *
 * 原来这段逻辑藏在 onSettle 闭包里，只能真机试手感；抽出来后这里把边界钉死：
 * 拖过半页一定翻、没到半页要甩得够快才翻、首末周由调用方夹住。
 */
class TimetableSwipeTest {

    private val page = 1000f

    @Test
    fun draggingPastHalfPageAlwaysTurns() {
        // 慢慢拖过一半再松手，即使没有甩速，也应该翻页。
        assertEquals(1, settleTarget(-560f, page, 0f))
        assertEquals(-1, settleTarget(560f, page, 0f))
    }

    @Test
    fun underHalfPageWithoutFlingSnapsBack() {
        assertEquals(0, settleTarget(-100f, page, 0f))
        assertEquals(0, settleTarget(100f, page, 0f))
        assertEquals(0, settleTarget(0f, page, 0f))
    }

    @Test
    fun fastFlingUnderHalfPageStillTurns() {
        // 只拖了 160px，但甩速 2000px/s：投影 160 + 240 = 400，
        // 超过半页的 60% 阈值 300，于是翻页。
        assertEquals(1, settleTarget(-160f, page, -2000f))
        assertEquals(-1, settleTarget(160f, page, 2000f))
    }

    @Test
    fun weakFlingUnderHalfPageSnapsBack() {
        // 拖 100px、甩速 500px/s：投影 160，远不到 300，回位。
        assertEquals(0, settleTarget(-100f, page, -500f))
        assertEquals(0, settleTarget(100f, page, 500f))
    }

    @Test
    fun flingOppositeToDragIsIgnoredOncePastHalf() {
        // 已经拖过一整页，反向甩不会把落点拉回 0：位移说了算。
        assertEquals(1, settleTarget(-700f, page, 400f))
    }

    @Test
    fun zeroWidthIsSafe() {
        // 首帧布局还没测出宽时不能崩，也不能误判翻页。
        assertEquals(0, settleTarget(-500f, 0f, -3000f))
    }

    @Test
    fun projectionConstantStaysInSaneRange() {
        // 预判系数太大等于无视位移、太小等于无视甩速，锁在 0.08–0.25 之间。
        assert(DragFlickProjection in 0.08f..0.25f)
    }
}
