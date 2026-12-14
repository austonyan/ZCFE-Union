package com.union.campus

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.union.campus.ui.prism.LocalPrismMotionConfig
import com.union.campus.ui.prism.PrismMotionConfig
import com.union.campus.ui.prism.PrismProgressRail
import com.union.campus.ui.screens.onboarding.OnboardingCopy
import com.union.campus.ui.theme.UnionTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Controlled-config contracts only; real Settings scale/live-switch acceptance remains separate. */
@RunWith(Parameterized::class)
class WelcomeBindingProgressTest(private val windowDp: Int, private val fontScale: Float) {
    @get:Rule
    val rule = createComposeRule()

    private fun showStaticRail() {
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                UnionTheme(dynamicColor = false) {
                    CompositionLocalProvider(LocalPrismMotionConfig provides PrismMotionConfig(enabled = false)) {
                        Box(Modifier.width((windowDp - 32).dp)) {
                            PrismProgressRail(
                                step = 1,
                                total = 5,
                                labels = OnboardingCopy.StepLabels,
                                modifier = Modifier.testTag("welcome-progress"),
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun completion_remainsSingleDeterminateReadableNode_withoutAnAction() {
        showStaticRail()
        rule.onNodeWithTag("welcome-progress")
            .assertIsDisplayed()
            .assertContentDescriptionEquals("第 1 步，共 5 步，当前为欢迎")
            .assert(SemanticsMatcher.expectValue(
                SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(1f, 0f..5f),
            ))
        rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo), useUnmergedTree = true)
            .assertCountEquals(1)
        rule.onAllNodes(hasClickAction()).assertCountEquals(0)
    }

    @Test
    fun disabledConfig_keepsPixelsAndCompletionStatic_whenTheClockAdvances() {
        rule.mainClock.autoAdvance = false
        showStaticRail()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        val before = rule.onNodeWithTag("welcome-progress").captureToImage().toPixelMap()
        rule.mainClock.advanceTimeBy(1_000)
        val after = rule.onNodeWithTag("welcome-progress").captureToImage().toPixelMap()
        assertEquals(before.width, after.width)
        assertEquals(before.height, after.height)
        for (y in 0 until before.height) {
            for (x in 0 until before.width) {
                assertEquals("Static reduced-motion rail at ($x,$y)", before[x, y], after[x, y])
            }
        }
        rule.onNodeWithTag("welcome-progress").assert(SemanticsMatcher.expectValue(
            SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(1f, 0f..5f),
        ))
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}dp-{1}x")
        fun sizes(): List<Array<Any>> = listOf(320, 356, 400).flatMap { width ->
            listOf(1f, 2f).map { font -> arrayOf<Any>(width, font) }
        }
    }
}
