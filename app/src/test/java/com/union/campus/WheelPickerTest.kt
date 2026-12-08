package com.union.campus

import com.union.campus.ui.prism.wheelIndexAt
import com.union.campus.ui.prism.wheelIndexForValue
import com.union.campus.ui.prism.wheelSnapIndex
import com.union.campus.ui.prism.wheelStepTarget
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 滚轮落点纯函数：选中的是哪一格只由「偏移 / 行高」决定，
 * 与 Compose 吸附实现里 contentPadding 的坐标差异无关。
 */
class WheelPickerTest {

    private val item = 44f

    @Test
    fun indexFollowsOffsetInWholeRows() {
        assertEquals(0, wheelIndexAt(0f, item, 59))
        assertEquals(3, wheelIndexAt(3 * item, item, 59))
        // 半格以内算前一行，超过半格进下一行。
        assertEquals(3, wheelIndexAt(3 * item + 21f, item, 59))
        assertEquals(4, wheelIndexAt(3 * item + 23f, item, 59))
    }

    @Test
    fun indexClampsToRange() {
        assertEquals(0, wheelIndexAt(-200f, item, 59))
        assertEquals(59, wheelIndexAt(200 * item, item, 59))
    }

    @Test
    fun flickVelocityCarriesPastNearestRow() {
        // 停在 1.2 格、向下甩（负速度）：先按速度预判再吸附，落到更靠前的一格。
        val slow = wheelSnapIndex(1.2f * item, 0f, item, 59)
        assertEquals(1, slow)
        val flung = wheelSnapIndex(1.2f * item, -600f, item, 59)
        assertEquals(3, flung)
    }

    @Test
    fun fourPlatformsShareOneWheelRange() {
        // 课前提醒、低电费阈值、自动锁定都用 1..60，落点在同一区间内闭合。
        listOf(1, 10, 60).forEach { value ->
            val index = wheelIndexAt((value - 1) * item, item, 59)
            assertEquals(value, index + 1)
        }
    }

    @Test
    fun accessibilityStepsMoveOneRowAndStayInsideRange() {
        // TalkBack「上一项 / 下一项」整格步进，首尾不越界。
        assertEquals(2, wheelStepTarget(1, 1, 59))
        assertEquals(0, wheelStepTarget(0, -1, 59))
        assertEquals(59, wheelStepTarget(59, 1, 59))
        assertEquals(0, wheelStepTarget(0, -1, 59))
    }

    @Test
    fun progressValueSnapsToWholeCell() {
        // setProgress 的浮点目标值四舍五入到最近一格，再夹在区间内。
        assertEquals(0, wheelIndexForValue(1f, 1, 59))
        assertEquals(9, wheelIndexForValue(10.2f, 1, 59))
        assertEquals(59, wheelIndexForValue(60f, 1, 59))
        assertEquals(59, wheelIndexForValue(99f, 1, 59))
        assertEquals(0, wheelIndexForValue(0f, 1, 59))
    }
}