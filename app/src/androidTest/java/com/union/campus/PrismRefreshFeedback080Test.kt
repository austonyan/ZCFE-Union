package com.union.campus

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import com.union.campus.ui.prism.LocalPrismMotionConfig
import com.union.campus.ui.prism.PrismMotionConfig
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismRefreshContainer
import com.union.campus.ui.prism.RefreshFeedbackMode
import org.junit.Rule
import org.junit.Assert.assertEquals
import org.junit.Test

class PrismRefreshFeedback080Test {
    @get:Rule val rule = createComposeRule()

    private val progress = SemanticsMatcher.expectValue(
        SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo.Indeterminate,
    )

    @Test
    fun pullWhileBusyDoesNotRepeatAndFailureKeepsCachedContent() {
        var busy by mutableStateOf(false)
        var failed by mutableStateOf(false)
        var requests = 0
        rule.setContent {
            PrismRefreshContainer(busy, { requests++; busy = true }) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    Text("已有缓存")
                    if (failed) Text("更新失败")
                    Spacer(Modifier.height(3000.dp))
                }
            }
        }
        rule.onRoot().performTouchInput { swipeDown() }
        rule.onAllNodes(progress).assertCountEquals(1)
        rule.onRoot().performTouchInput { swipeDown() }
        rule.runOnIdle {
            assertEquals(1, requests)
            failed = true
            busy = false
        }
        rule.onAllNodes(progress).assertCountEquals(0)
        rule.onNodeWithText("已有缓存").assertIsDisplayed()
        rule.onNodeWithText("更新失败").assertIsDisplayed()
    }

    @Test
    fun noButton_defaultIndicatorKeepsContentAndClearsOnCompletion() {
        var busy by mutableStateOf(false)
        rule.setContent {
            PrismRefreshContainer(busy, {}) { Text("已有缓存") }
        }
        rule.onNodeWithText("已有缓存").assertIsDisplayed()
        rule.runOnIdle { busy = true }
        rule.onNodeWithText("已有缓存").assertIsDisplayed()
        rule.onAllNodes(progress).assertCountEquals(1)
        rule.onNode(progress).assertIsDisplayed()
        rule.runOnIdle { busy = false }
        rule.onAllNodes(progress).assertCountEquals(0)
    }

    @Test
    fun scrollingHeader_offscreenButtonLeavesStaticFeedbackVisible() {
        rule.setContent {
            CompositionLocalProvider(LocalPrismMotionConfig provides PrismMotionConfig(enabled = false)) {
                PrismRefreshContainer(true, {}) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        PrismRefreshButton(true, {}, "刷新今日", feedbackMode = RefreshFeedbackMode.PullIndicator)
                        Spacer(Modifier.height(3000.dp))
                        Text("列表末尾")
                    }
                }
            }
        }
        val button = rule.onNodeWithContentDescription("刷新今日")
        button.assertIsNotEnabled()
        rule.onAllNodes(progress).assertCountEquals(1)
        rule.onNodeWithText("列表末尾").performScrollTo().assertIsDisplayed()
        button.assertIsNotDisplayed()
        rule.onNode(progress).assertIsDisplayed()
        rule.onNodeWithText("正在刷新", useUnmergedTree = true).assertIsDisplayed()
    }
}
