package com.union.campus.ui.prism

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 只测原有 >0 && >0 判定；Settings 读取、默认值和 ContentObserver 的时机未移入测试。 */
class PrismAnimationScalesTest {
    @Test
    fun bothPositiveEnablesAnimations() {
        assertTrue(animationScalesEnabled(animatorScale = 1f, transitionScale = 1f))
    }

    @Test
    fun zeroAnimatorDisablesAnimations() {
        assertFalse(animationScalesEnabled(animatorScale = 0f, transitionScale = 1f))
    }

    @Test
    fun zeroTransitionDisablesAnimations() {
        assertFalse(animationScalesEnabled(animatorScale = 1f, transitionScale = 0f))
    }

    @Test
    fun bothZeroDisablesAnimations() {
        assertFalse(animationScalesEnabled(animatorScale = 0f, transitionScale = 0f))
    }

    @Test
    fun positiveMultipliersAreOnlyAnOnOffGate() {
        listOf(0.5f, 1f, 2f).forEach { animator ->
            listOf(0.5f, 1f, 2f).forEach { transition ->
                assertTrue(animationScalesEnabled(animator, transition))
            }
        }
    }

    @Test
    fun negativeValuesAndNegativeZeroRemainDisabled() {
        listOf(-1f, -0.0f).forEach { scale ->
            assertFalse(animationScalesEnabled(scale, 1f))
            assertFalse(animationScalesEnabled(1f, scale))
        }
    }

    @Test
    fun nonFiniteValuesKeepTheExistingFloatComparisonSemantics() {
        // 不新增有限值校验：NaN/负无穷不大于 0，正无穷仍大于 0，锁住既有表达式语义。
        listOf(Float.NaN, Float.NEGATIVE_INFINITY).forEach { scale ->
            assertFalse(animationScalesEnabled(scale, 1f))
            assertFalse(animationScalesEnabled(1f, scale))
        }
        assertTrue(animationScalesEnabled(Float.POSITIVE_INFINITY, 1f))
        assertTrue(animationScalesEnabled(1f, Float.POSITIVE_INFINITY))
    }
}
