package com.union.campus

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.prism.GpaReadouts
import com.union.campus.ui.prism.PrismGpaRuler
import com.union.campus.ui.prism.PrismProgressRail
import com.union.campus.ui.screens.study.AcademicProgressMetrics
import com.union.campus.ui.theme.UnionTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Offline render fixtures: no ServiceLocator, saved credentials, HTTP or business writes.
 * Run on Auston's device/MuMu; these tests have not been run merely by adding them.
 * Fixed 320dp fixtures exercise the compact boundary without changing device font settings.
 */
@RunWith(AndroidJUnit4::class)
class VisualPolishSyntheticLayoutTest {
    @get:Rule val composeRule = createComposeRule()
    private var statusBarInset = 0.dp

    private fun render(scale: Float, dark: Boolean = false, content: @Composable () -> Unit) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                UnionTheme(darkTheme = dark) {
                    val effectiveDensity = LocalDensity.current
                    statusBarInset = with(effectiveDensity) {
                        WindowInsets.statusBars.getTop(effectiveDensity).toDp()
                    }
                    Box(Modifier.requiredWidth(320.dp)) { content() }
                }
            }
        }
    }

    private fun textNode(text: String) = composeRule.onNodeWithText(
        text, substring = false, ignoreCase = false, useUnmergedTree = true,
    )

    private fun assertSingleLine(text: String) {
        composeRule.onAllNodesWithText(text, substring = false, ignoreCase = false, useUnmergedTree = true)
            .assertCountEquals(1)
        val results = mutableListOf<TextLayoutResult>()
        val node = textNode(text)
        node
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
            it(results)
        }
        val bounds = node.getUnclippedBoundsInRoot()
        val details = results.joinToString("\n") {
            "requested=[$text] actual=[${it.layoutInput.text.text}] lines=${it.lineCount} " +
                "didOverflowWidth=${it.didOverflowWidth} didOverflowHeight=${it.didOverflowHeight} " +
                "size=${it.size} paragraph=${it.multiParagraph.width}x${it.multiParagraph.height} " +
                "bounds=$bounds constraints=${it.layoutInput.constraints} " +
                "constraintWidth=${it.layoutInput.constraints.maxWidth}"
        }
        android.util.Log.i("VisualPolishLayout", details)
        // One exact Text owns one result. Never validate a merged subtree's unrelated labels.
        assertEquals("Expected exactly one layout for [$text]: $details", 1, results.size)
        val result = results.single()
        assertEquals(details, text, result.layoutInput.text.text)
        assertEquals(details, 1, result.lineCount)
        // API34 redroid evidence: uncut "成绩" was 80px wide under a 480px maximum
        // constraint, yet didOverflowWidth=true (also "180": 77px). Keep that flag
        // diagnostic only; hasVisualOverflow includes it and is equally unsuitable here.
        // This Compose version exposes isLineEllipsized, not an aggregate isEllipsized.
        // Verify actual allocation, the complete single line and absence of ellipsis.
        assertTrue(details, result.size.width > 0)
        assertTrue(details, result.size.width <= result.layoutInput.constraints.maxWidth)
        assertTrue(details, bounds.right - bounds.left > 0.dp)
        assertFalse("Ellipsized: $details", result.isLineEllipsized(0))
        // Clip keeps the full logical text and line end without adding an ellipsis.
        // Inspect the actual horizontal line extents, not the constrained layout size.
        // Allow one physical pixel for paragraph/IntSize rounding at fractional densities.
        val left = result.getLineLeft(0)
        val right = result.getLineRight(0)
        assertTrue("Clipped horizontal line [$left, $right]: $details",
            left >= -1f && right <= result.size.width + 1f)
        assertFalse(details, result.didOverflowHeight)
        assertEquals(details, text.length, result.getLineEnd(0))
    }

    @Test fun singleLineAssertionRejectsClipWithoutEllipsisOrMissingLogicalText() {
        val text = "Clip must not hide the rest of this long single line"
        render(1f) {
            // Use the annotated layout path: this Compose version's String fast-path
            // semantics reports max-line/height overflow for this same fixture instead.
            // Here the old logical-text/height/ellipsis checks must all genuinely pass.
            Text(AnnotatedString(text), modifier = Modifier.requiredWidth(32.dp), softWrap = false,
                maxLines = 1, overflow = TextOverflow.Clip)
        }
        val layouts = mutableListOf<TextLayoutResult>()
        textNode(text).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        // These old checks all pass for a genuinely clipped line.
        assertEquals(1, layout.lineCount)
        assertFalse(layout.didOverflowHeight)
        assertFalse(layout.isLineEllipsized(0))
        assertEquals(text.length, layout.getLineEnd(0))
        assertTrue(layout.getLineRight(0) > layout.size.width + 1f)
        val failure = runCatching { assertSingleLine(text) }.exceptionOrNull()
        assertTrue("Clip fixture must fail the horizontal extent assertion: $failure",
            failure is AssertionError && failure.message.orEmpty().contains("Clipped horizontal line"))
    }

    @Test fun singleLineAssertionRejectsEllipsis() {
        val text = "Ellipsis must not pass as a complete single line"
        render(1f) {
            Text(AnnotatedString(text), modifier = Modifier.requiredWidth(32.dp), softWrap = false,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val failure = runCatching { assertSingleLine(text) }.exceptionOrNull()
        assertTrue("Ellipsis fixture must fail the ellipsis assertion: $failure",
            failure is AssertionError && failure.message.orEmpty().contains("Ellipsized"))
    }

    private fun metrics(scale: Float) {
        render(scale) {
            Column(Modifier.fillMaxWidth().padding(20.dp)) {
                AcademicProgressMetrics(180.0, 128.5, 51.5)
            }
        }
        listOf("180", "128.5", "51.5", "当前应修", "已获学分", "未获学分").forEach(::assertSingleLine)
        val first = textNode("180").getUnclippedBoundsInRoot()
        val second = textNode("128.5").getUnclippedBoundsInRoot()
        val third = textNode("51.5").getUnclippedBoundsInRoot()
        if (scale == 1f) assertEquals(first.top.value, second.top.value, 1f)
        else {
            assertTrue("Metrics must stack: first=$first second=$second", second.top > first.bottom)
            assertTrue("Metrics must stack: second=$second third=$third", third.top > second.bottom)
        }
    }

    @Test fun normalMetricsKeepThreeColumns() = metrics(1f)
    @Test fun largeMetricsStackWithoutSplittingNumbers() = metrics(2f)

    @Test fun zeroAndSmallCreditValuesRemainReadableAtLargeScale() {
        render(2f) { AcademicProgressMetrics(9.5, 0.0, 1.0) }
        listOf("9.5", "0", "1", "当前应修", "已获学分", "未获学分").forEach(::assertSingleLine)
        val first = textNode("9.5").getUnclippedBoundsInRoot()
        val second = textNode("0").getUnclippedBoundsInRoot()
        assertTrue("Large labels require stacking: first=$first second=$second", second.top > first.bottom)
    }

    private fun gpa(scale: Float) {
        render(scale, dark = true) {
            Box(Modifier.fillMaxWidth().padding(20.dp)) { GpaReadouts("4.00", "加权平均 100.00") }
        }
        assertSingleLine("4.00")
        assertSingleLine("加权平均 100.00")
        val primary = textNode("4.00").getUnclippedBoundsInRoot()
        val secondary = textNode("加权平均 100.00").getUnclippedBoundsInRoot()
        if (scale == 1f) assertTrue(secondary.left > primary.right)
        else assertTrue(secondary.top >= primary.bottom)
    }

    @Test fun normalGpaKeepsBaselineRow() = gpa(1f)
    @Test fun largeGpaStacksWholeSecondaryReadout() = gpa(2f)

    private fun productionGpaCard(scale: Float) {
        render(scale, dark = true) {
            // Production geometry: 320dp page - 2×16dp page padding - 2×20dp
            // PrismGpaRuler card padding = 248dp available to the readouts.
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                PrismGpaRuler(gpa = 4.0, weightedAverage = "100.00")
            }
        }
        val summary = "绩点 4.00，满分 4.0，等级：优秀；加权平均 100.00"
        composeRule.onAllNodesWithContentDescription(summary).assertCountEquals(1)
        // The merged accessibility tree exposes the summary, not duplicate readouts.
        composeRule.onAllNodesWithText("4.00").assertCountEquals(0)
        composeRule.onAllNodesWithText("加权平均 100.00").assertCountEquals(0)

        // Inspect visual Text layouts through the unmerged test tree, retaining the real
        // card's clearAndSetSemantics rather than replacing its accessibility behavior.
        assertSingleLine("4.00")
        assertSingleLine("加权平均 100.00")
        val card = composeRule.onNodeWithContentDescription(summary).getUnclippedBoundsInRoot()
        assertEquals("Production card must be 288dp wide", 288f, (card.right - card.left).value, 1f)
        val primary = textNode("4.00").getUnclippedBoundsInRoot()
        val secondary = textNode("加权平均 100.00")
            .getUnclippedBoundsInRoot()
        listOf(primary, secondary).forEach { bounds ->
            assertTrue("Readout exceeds left card padding: $bounds", bounds.left >= card.left + 20.dp)
            assertTrue("Readout exceeds right card padding: $bounds", bounds.right <= card.right - 20.dp)
            assertTrue("Readout exceeds card height: $bounds", bounds.top >= card.top && bounds.bottom <= card.bottom)
        }
        if (scale == 1f) assertTrue(secondary.left >= primary.right)
        else assertTrue(secondary.top >= primary.bottom)
    }

    @Test fun productionGpaCardAtNormalScalePreservesReadoutsAndSummary() = productionGpaCard(1f)
    @Test fun productionGpaCardAtLargeScalePreservesReadoutsAndSummary() = productionGpaCard(2f)

    @Test fun largeTwoLineToolbarLeavesBodyBelowSubtitle() {
        render(2f) {
            UnionScreenScaffold(title = "成绩", subtitle = "12.22 12:30 更新", onBack = {}) {
                Text("合成正文")
            }
        }
        assertSingleLine("成绩")
        assertSingleLine("12.22 12:30 更新")
        val title = textNode("成绩").getUnclippedBoundsInRoot()
        val subtitle = textNode("12.22 12:30 更新").getUnclippedBoundsInRoot()
        val body = textNode("合成正文").getUnclippedBoundsInRoot()
        val geometry = "title=$title subtitle=$subtitle body=$body statusBarInset=$statusBarInset"
        assertTrue(geometry, title.top >= statusBarInset)
        assertTrue(geometry, subtitle.top >= title.bottom)
        assertTrue(geometry, body.top >= subtitle.bottom)
        assertSingleLine("合成正文")
    }

    @Test fun normalTwoLineToolbarKeepsStandardHeight() {
        render(1f) {
            UnionScreenScaffold(title = "成绩", subtitle = "合成更新时间", onBack = {}) {
                Text("合成正文")
            }
        }
        val title = textNode("成绩").getUnclippedBoundsInRoot()
        val subtitle = textNode("合成更新时间").getUnclippedBoundsInRoot()
        val body = textNode("合成正文").getUnclippedBoundsInRoot()
        val geometry = "title=$title subtitle=$subtitle body=$body statusBarInset=$statusBarInset"
        // Compare relative geometry so device status-bar insets do not affect the assertion.
        assertTrue(geometry, body.top - title.top < 64.dp)
        assertTrue(geometry, title.top >= statusBarInset)
        assertTrue(geometry, subtitle.top >= title.bottom)
        assertTrue(geometry, body.top >= subtitle.bottom)
        assertSingleLine("成绩")
        assertSingleLine("合成更新时间")
        assertSingleLine("合成正文")
    }

    @Test fun normalOnboardingRailKeepsCompactFiveLabelRow() {
        render(1f) {
            PrismProgressRail(3, 5, labels = listOf("欢迎", "教务", "学习通", "洗浴", "电费"))
        }
        val bounds = composeRule.onNodeWithContentDescription("第 3 步，共 5 步，当前为学习通")
            .getUnclippedBoundsInRoot()
        assertTrue(bounds.bottom - bounds.top < 40.dp)
    }

    @Test fun largeOnboardingRailUsesOneCurrentStepLine() {
        render(2f) {
            PrismProgressRail(3, 5, labels = listOf("欢迎", "教务", "学习通", "洗浴", "电费"))
        }
        val bounds = composeRule.onNodeWithContentDescription("第 3 步，共 5 步，当前为学习通")
            .getUnclippedBoundsInRoot()
        // 4dp track + 8dp gap + one 36dp label line; the old uneven label row exceeded this.
        assertTrue("Current step should occupy one line: $bounds", bounds.bottom - bounds.top < 60.dp)
    }
}
