package com.union.campus.ui.prism

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleOut
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PrismPredictiveBackTest {
    @Test
    fun disabledPredictionIsExplicitlyNoneInBothDirections() {
        val motion = PrismMotionConfig(false)
        assertEquals(EnterTransition.None, PrismSpec.predictivePopEnter(motion))
        assertEquals(ExitTransition.None, PrismSpec.predictivePopExit(motion))
    }

    @Test
    fun enabledPredictionUsesStableOpaqueBackgroundAndMildSeekableScale() {
        val motion = PrismMotionConfig(true)
        assertEquals(
            fadeIn(initialAlpha = 1f, animationSpec = motion.tween(PrismMotion.Standard, LinearEasing)),
            PrismSpec.predictivePopEnter(motion),
        )
        assertEquals(
            scaleOut(targetScale = 0.96f, animationSpec = motion.tween(PrismMotion.Standard, LinearEasing)),
            PrismSpec.predictivePopExit(motion),
        )
        assertNotEquals(PrismSpec.popExit(motion), PrismSpec.predictivePopExit(motion))
    }
}
