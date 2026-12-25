package com.union.campus

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import com.union.campus.ui.prism.LocalPrismMotionConfig
import com.union.campus.ui.prism.PrismMotionConfig
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismRefreshContainer
import com.union.campus.ui.prism.RefreshFeedbackMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PrismRefreshSemantics080Test {
    @get:Rule val rule = createComposeRule()

    @Test
    fun fixedToolbar_singleBusyNodeGuardsRepeatAndRestoresAction() {
        var busy by mutableStateOf(false)
        var enabled by mutableStateOf(true)
        var requests = 0
        val refresh = { requests++; busy = true }
        rule.setContent {
            Column {
                PrismRefreshButton(busy, refresh, "刷新教务", enabled)
                PrismRefreshContainer(busy, refresh, feedbackMode = RefreshFeedbackMode.Toolbar) {
                    Text("已有内容")
                }
            }
        }
        val button = rule.onNodeWithContentDescription("刷新教务")
        val progress = SemanticsMatcher.expectValue(
            SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo.Indeterminate,
        )
        val state = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "正在刷新")
        button.assertIsEnabled().performClick()
        button.assertIsNotEnabled().assert(progress).assert(state)
        rule.onAllNodes(progress).assertCountEquals(1)
        rule.onAllNodes(state).assertCountEquals(1)
        button.performClick()
        rule.runOnIdle {
            assertEquals(1, requests)
            busy = false
            enabled = false
        }
        button.assertIsNotEnabled().assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
        rule.onAllNodes(progress).assertCountEquals(0)
        rule.runOnIdle { enabled = true }
        button.assertIsEnabled().performClick()
        rule.runOnIdle { assertEquals(2, requests) }
    }

    @Test
    fun disablingMotionDuringRefresh_stopsRotationAndKeepsBusyState() {
        var animate by mutableStateOf(true)
        rule.setContent {
            CompositionLocalProvider(LocalPrismMotionConfig provides PrismMotionConfig(enabled = animate)) {
                PrismRefreshButton(true, {}, "刷新课表")
            }
        }
        rule.runOnIdle { animate = false }
        val button = rule.onNodeWithContentDescription("刷新课表")
        button.assertIsNotEnabled().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "正在刷新"))
        rule.mainClock.autoAdvance = false
        val before = button.captureToImage().toPixelMap()
        rule.mainClock.advanceTimeBy(377)
        val after = button.captureToImage().toPixelMap()
        for (y in 0 until before.height) for (x in 0 until before.width) {
            assertEquals(before[x, y], after[x, y])
        }
    }
}
