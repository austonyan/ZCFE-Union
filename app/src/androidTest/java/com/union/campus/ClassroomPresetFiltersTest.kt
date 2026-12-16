package com.union.campus

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.union.campus.ui.screens.life.SectionPresetFilters
import com.union.campus.ui.theme.UnionTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** Device assertions for S7 acceptance: compilation is not a TalkBack/runtime verification. */
@RunWith(Parameterized::class)
class ClassroomPresetFiltersTest(private val windowDp: Int, private val fontScale: Float) {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun presets_reportCheckboxState_keepTargetsAndFullLabels_andOnlyChangeDraft() {
        val committed = setOf(2, 3)
        var draft by mutableStateOf(committed)
        var changes = 0
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
                UnionTheme(dynamicColor = false) {
                    Box(Modifier.width((windowDp - 32).dp)) {
                        SectionPresetFilters(draft, { draft = it; changes++ }, Modifier.testTag("presets"))
                    }
                }
            }
        }
        rule.onAllNodes(hasClickAction()).assertCountEquals(4)
        val group = rule.onNodeWithTag("presets").fetchSemanticsNode().boundsInRoot
        val bounds = listOf("上午", "下午", "晚上", "全天").map { label ->
            rule.onNodeWithText(label)
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
                .assertIsOff().assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            val option = rule.onNodeWithText(label).fetchSemanticsNode().boundsInRoot
            val text = rule.onNodeWithText(label, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            assertTrue(text.left >= option.left - 1f && text.right <= option.right + 1f)
            assertTrue(text.top >= option.top - 1f && text.bottom <= option.bottom + 1f)
            val layouts = mutableListOf<TextLayoutResult>()
            rule.onNodeWithText(label, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertTrue(layouts.isNotEmpty())
            layouts.forEach { layout ->
                assertTrue(layout.lineCount in 1..2)
                // Compose 1.12's plain-Text semantics rebuilds a paragraph at the parent's maxWidth
                // but keeps the smaller rendered size: 320dp/1x reports 38px vs 26px, 400dp/2x
                // 58px vs 51px. didOverflowWidth is true despite fully visible labels. Compare
                // each line span (not its center-aligned offset) with the actual Text frame.
                repeat(layout.lineCount) { line ->
                    assertTrue("$label clips at ${windowDp}dp/${fontScale}x, line $line",
                        layout.getLineRight(line) - layout.getLineLeft(line) <= text.width + 1f)
                    assertFalse(layout.isLineEllipsized(line))
                }
                assertTrue(layout.getLineBottom(layout.lineCount - 1) - layout.getLineTop(0) <= text.height + 1f)
                assertEquals(label.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
            }
            option.also {
                assertTrue(it.left >= group.left - 1 && it.right <= group.right + 1)
            }
        }
        bounds.zipWithNext().forEach { (a, b) ->
            assertTrue(a.right <= b.left)
            assertEquals(a.top, b.top, 1f)
        }
        rule.onNodeWithText("上午").performClick().assertIsOn()
        rule.runOnIdle { assertEquals((1..4).toSet(), draft) }
        rule.onNodeWithText("上午").performClick().assertIsOff()
        rule.runOnIdle { assertTrue(draft.isEmpty()) }
        rule.onNodeWithText("下午").performClick().assertIsOn()
        rule.runOnIdle { assertEquals((5..8).toSet(), draft) }
        rule.onNodeWithText("晚上").performClick().assertIsOn()
        rule.onNodeWithText("下午").assertIsOff()
        rule.runOnIdle { assertEquals(setOf(9, 10), draft) }
        rule.onNodeWithText("全天").performClick().assertIsOn()
        rule.onNodeWithText("下午").assertIsOff()
        rule.runOnIdle {
            assertEquals((1..10).toSet(), draft)
            assertEquals(setOf(2, 3), committed)
            assertEquals(5, changes)
        }
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}dp-{1}x")
        fun sizes(): List<Array<Any>> = listOf(320, 356, 400).flatMap { width ->
            listOf(1f, 2f).map { font -> arrayOf<Any>(width, font) }
        }
    }
}
