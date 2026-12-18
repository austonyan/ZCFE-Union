package com.union.campus

import android.view.KeyEvent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.union.campus.domain.CourseCell
import com.union.campus.domain.TimetableScheduleConfig
import com.union.campus.ui.screens.study.CourseInfoDialog
import com.union.campus.ui.theme.UnionTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Native-window checks: run on a connected device in addition to the JVM formatter/source contracts. */
@RunWith(AndroidJUnit4::class)
class CourseInfoDialogTest {
    @get:Rule val rule = createComposeRule()

    private val cell = CourseCell(
        "course", "高等数学", "张老师", "J3-205", 3, "1-2节", 1, 2, "第1–16周", "不应展示的课程说明",
    )
    private val pane = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "课程信息")

    @Test
    fun nativeDialogHasNoButtonsAndReadsAllFieldsInOrder() {
        rule.setContent {
            UnionTheme(dynamicColor = false) { CourseInfoDialog(cell, TimetableScheduleConfig(), {}) }
        }
        rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.IsDialog)).assertExists()
        rule.onNodeWithContentDescription(cell.name).assertIsDisplayed().assert(order(0f))
        rule.onNodeWithText("08:20–10:00").assertIsDisplayed().assert(order(1f))
        rule.onNodeWithText("周三　第1–2节").assertIsDisplayed().assert(order(2f))
        rule.onNodeWithContentDescription("上课周次，第1–16周").assertIsDisplayed().assert(order(3f))
        rule.onNodeWithContentDescription("教室，J3-205").assertIsDisplayed().assert(order(4f))
        rule.onNodeWithContentDescription("教师，张老师").assertIsDisplayed().assert(order(5f))
        assertTrue(rule.onAllNodes(hasClickAction()).fetchSemanticsNodes().isEmpty())
        rule.onNodeWithText(cell.note).assertDoesNotExist()
    }

    @Test
    fun storedScheduleChangesUpdateTimeAndUnknownSectionsRemoveIt() {
        var value by mutableStateOf(cell.copy(startSection = 3, endSection = 4))
        var config by mutableStateOf(TimetableScheduleConfig.fromStored(jLate = true, fallbackValue = 1))
        rule.setContent {
            UnionTheme(dynamicColor = false) { CourseInfoDialog(value, config, {}) }
        }
        rule.onNodeWithText("10:40–12:20").assertIsDisplayed()
        rule.runOnIdle { config = TimetableScheduleConfig.fromStored(jLate = false, fallbackValue = 1) }
        rule.onNodeWithText("10:20–12:00").assertIsDisplayed()
        rule.runOnIdle { value = cell.copy(startSection = 0, endSection = 0, sections = "节次待定") }
        rule.onNodeWithText("10:20–12:00").assertDoesNotExist()
        rule.onNodeWithText("周三　节次待定").assertIsDisplayed()
    }

    @Test
    fun nativeBackAndAccessibleDismissUnmountExactlyOnce() {
        var visible by mutableStateOf(true)
        var dismissals = 0
        rule.setContent {
            UnionTheme(dynamicColor = false) {
                if (visible) CourseInfoDialog(cell, TimetableScheduleConfig(), { dismissals++; visible = false })
            }
        }
        rule.onNode(pane).assertIsDisplayed()
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        rule.waitUntil(5_000) { rule.onAllNodes(pane).fetchSemanticsNodes().isEmpty() }
        rule.runOnIdle { assertEquals(1, dismissals); visible = true }
        rule.onNode(pane).performSemanticsAction(SemanticsActions.Dismiss) { assertTrue(it()) }
        rule.waitUntil(5_000) { rule.onAllNodes(pane).fetchSemanticsNodes().isEmpty() }
        rule.runOnIdle { assertEquals(2, dismissals) }
    }

    @Test
    fun longShortAndLargeTextReflowWithinTheSameCardWidthWithoutLosingFields() {
        val longName = "马克思主义基本原理与中国特色社会主义理论体系概论"
        var value by mutableStateOf(cell)
        var scale by mutableStateOf(1f)
        var pxPerDp = 1f
        rule.setContent {
            val density = LocalDensity.current.density
            SideEffect { pxPerDp = density }
            CompositionLocalProvider(LocalDensity provides Density(density, scale)) {
                UnionTheme(dynamicColor = false) { CourseInfoDialog(value, TimetableScheduleConfig(), {}) }
            }
        }
        val normal = rule.onNodeWithContentDescription(cell.name).fetchSemanticsNode().boundsInRoot
        val card = rule.onNode(pane).fetchSemanticsNode().boundsInRoot
        assertTrue(card.width <= 300 * pxPerDp + 1f)
        rule.runOnIdle { value = cell.copy(name = longName) }
        val long = rule.onNodeWithContentDescription(longName).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(long.height > normal.height)
        assertEquals(normal.width, long.width, 1f)
        rule.runOnIdle { value = cell.copy(name = "体育"); scale = 2f }
        rule.onNodeWithContentDescription("体育").assertIsDisplayed()
        rule.onNodeWithText("08:20–10:00").assertIsDisplayed()
        rule.onNodeWithContentDescription("教室，J3-205").assertIsDisplayed()
        rule.onNodeWithContentDescription("教师，张老师").assertIsDisplayed()
        val largeCard = rule.onNode(pane).fetchSemanticsNode().boundsInRoot
        assertEquals(card.width, largeCard.width, 1f)
    }

    private fun order(index: Float) = SemanticsMatcher.expectValue(SemanticsProperties.TraversalIndex, index)
}
