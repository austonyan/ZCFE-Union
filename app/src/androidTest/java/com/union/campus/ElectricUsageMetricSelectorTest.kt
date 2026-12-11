package com.union.campus

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.union.campus.ui.screens.life.ElectricUsageMetricSelector
import com.union.campus.ui.theme.UnionTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Compiled for the S7 acceptance runner; no claim of a device/TalkBack run from compilation. */
@RunWith(Parameterized::class)
class ElectricUsageMetricSelectorTest(private val windowDp: Int, private val fontScale: Float) {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun dailySelector_keepsRadioSelectionLabelsAndTargets_evenWhenPressed() {
        var selected by mutableIntStateOf(0)
        var changes = 0
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                UnionTheme(dynamicColor = false) {
                    // Same 16dp page + 16dp card padding on each side as ElectricUsageScreen.
                    Box(Modifier.width((windowDp - 64).dp)) {
                        ElectricUsageMetricSelector(selected, { selected = it; changes++ }, Modifier.testTag("metrics"))
                    }
                }
            }
        }
        rule.onNodeWithTag("metrics")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.SelectableGroup, Unit))
        rule.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assertCountEquals(2)
        rule.onNodeWithText("用量").assertIsSelected()
        rule.onNodeWithText("费用").performClick().assertIsSelected().performClick()
        rule.onNodeWithText("用量").assertIsNotSelected()
        rule.runOnIdle { assertEquals(1, changes) }
        assertGeometryAndLabels()
        rule.onNodeWithText("费用").performTouchInput { down(center) }
        rule.waitForIdle()
        assertGeometryAndLabels()
        rule.onNodeWithText("费用").performTouchInput { up() }
    }

    private fun assertGeometryAndLabels() {
        // ButtonGroup always composes its overflow button, even when both choices fit inline.
        // Its presence is not overflow: it must remain zero-sized and undisplayed, including on press.
        // The unplaced slot has no density (Dp.Unspecified in dp assertions); inspect pixel bounds.
        val overflow = rule.onNodeWithTag("electric-metric-overflow").assertIsNotDisplayed()
            .fetchSemanticsNode().boundsInRoot
        assertEquals(0f, overflow.width, 0f)
        assertEquals(0f, overflow.height, 0f)
        val group = rule.onNodeWithTag("metrics").fetchSemanticsNode().boundsInRoot
        val bounds = listOf("用量", "费用").map { label ->
            rule.onNodeWithText(label)
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
                .assert(hasClickAction())
                .assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
            val option = rule.onNodeWithText(label).fetchSemanticsNode().boundsInRoot
            val text = rule.onNodeWithText(label, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            assertTrue(text.left >= option.left - 1f && text.right <= option.right + 1f)
            assertTrue(text.top >= option.top - 1f && text.bottom <= option.bottom + 1f)
            val layouts = mutableListOf<TextLayoutResult>()
            rule.onNodeWithText(label, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertTrue(layouts.isNotEmpty())
            layouts.forEach {
                assertEquals(1, it.lineCount)
                // Compose 1.12's plain-Text semantics rebuilds a paragraph at the parent's maxWidth
                // but retains the smaller rendered size (e.g. 111px vs 26px at 320dp/1x).
                // didOverflowWidth compares those unlike widths; check the visible line span instead.
                assertTrue("$label clips at ${windowDp}dp/${fontScale}x",
                    it.getLineRight(0) - it.getLineLeft(0) <= text.width + 1f)
                assertTrue(it.getLineBottom(0) - it.getLineTop(0) <= text.height + 1f)
                assertFalse(it.isLineEllipsized(0))
                assertEquals(label.length, it.getLineEnd(0, visibleEnd = true))
            }
            option.also {
                assertTrue(it.left >= group.left - 1f && it.right <= group.right + 1f)
            }
        }
        assertEquals(bounds[0].top, bounds[1].top, 1f)
        assertTrue(bounds[0].right <= bounds[1].left)
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}dp-{1}x")
        fun sizes(): List<Array<Any>> = listOf(320, 356, 400).flatMap { width ->
            listOf(1f, 2f).map { font -> arrayOf<Any>(width, font) }
        }
    }
}
