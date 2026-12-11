package com.union.campus

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocusable
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.union.campus.ui.prism.PrismDropdownField
import com.union.campus.ui.theme.UnionTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PrismDropdownFieldSemanticsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun dropdown_hasOneReadOnlyAnchor_andAnnouncesSelectedMenuItem() {
        val options = listOf("春季", "秋季")
        var selected by mutableStateOf(options.first())
        val selections = mutableListOf<Int>()
        composeRule.setContent {
            UnionTheme(dynamicColor = false) {
                PrismDropdownField(
                    label = "学期",
                    options = options,
                    selected = selected,
                    onSelected = { selections += it; selected = options[it] },
                )
            }
        }
        composeRule.onAllNodes(hasClickAction()).assertCountEquals(1)
        composeRule.onAllNodes(isFocusable(), useUnmergedTree = true).assertCountEquals(1)
        composeRule.onAllNodes(hasSetTextAction(), useUnmergedTree = true).assertCountEquals(0)
        val anchor = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList)
        composeRule.onNode(anchor).assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNode(hasText("春季") and SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
            .assertIsSelected()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText("秋季").assertIsNotSelected().performClick()
        composeRule.runOnIdle { assertEquals(listOf(1), selections) }
        composeRule.onNode(anchor).assert(hasText("秋季"))
        composeRule.onAllNodes(hasClickAction()).assertCountEquals(1)
    }

    @Test
    fun dropdown_disabledAndEmptyFields_offerNoMenuActionOrEditing() {
        composeRule.setContent {
            UnionTheme(dynamicColor = false) {
                Column {
                    PrismDropdownField(
                        label = "不可用",
                        options = listOf("选项"),
                        selected = "选项",
                        onSelected = { error("Disabled field must not select") },
                        enabled = false,
                    )
                    PrismDropdownField(
                        label = "暂无选项",
                        options = emptyList(),
                        selected = null,
                        onSelected = { error("Empty field must not select") },
                    )
                }
            }
        }
        composeRule.onNodeWithText("不可用").assertIsNotEnabled().performTouchInput { click() }
        composeRule.onNodeWithText("暂无选项").assertIsNotEnabled().performTouchInput { click() }
        // Disabled native text fields retain a no-op click semantics action, but no menu anchor.
        composeRule.onAllNodes(hasClickAction() and isEnabled()).assertCountEquals(0)
        composeRule.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList))
            .assertCountEquals(0)
        composeRule.onAllNodes(hasSetTextAction(), useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun nativeSingleSelection_exposesPopupSelectionAndDismissal_andTargetsAt320dpWithTwoTimesFont() {
        val options = listOf("早间作息", "晚间作息")
        var selected by mutableStateOf(options.first())
        val selections = mutableListOf<Int>()
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 2f)) {
                UnionTheme(dynamicColor = false) {
                    Box(Modifier.width(288.dp)) {
                        PrismDropdownField(
                            label = "作息",
                            options = options,
                            selected = selected,
                            onSelected = { selections += it; selected = options[it] },
                        )
                    }
                }
            }
        }
        val anchor = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList)
        val radio = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        val group = SemanticsMatcher.expectValue(SemanticsProperties.SelectableGroup, Unit)
        // M3 PrimaryNotEditable exposes DropdownList + click, not the StateDescription supplied
        // only to SecondaryEditable. Verify expansion through the actual popup/menu semantics.
        composeRule.onNode(isPopup()).assertDoesNotExist()
        composeRule.onAllNodes(group).assertCountEquals(0)
        composeRule.onAllNodes(radio).assertCountEquals(0)
        composeRule.onNode(anchor).assert(hasText("早间作息")).assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNode(isPopup()).assertIsDisplayed()
        composeRule.onNode(group).assert(hasAnyAncestor(isPopup())).assertIsDisplayed()
        composeRule.onAllNodes(radio).assertCountEquals(2)
        options.forEach { option ->
            composeRule.onNode(hasText(option) and radio)
                .assert(hasAnyAncestor(group)).assert(hasAnyAncestor(isPopup())).assertIsDisplayed()
                .assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        }
        composeRule.onNode(hasText("早间作息") and radio).assertIsSelected()
        composeRule.onNode(hasText("晚间作息") and radio).assertIsNotSelected().performClick()
        composeRule.runOnIdle { assertEquals(listOf(1), selections) }
        composeRule.onNode(isPopup()).assertDoesNotExist()
        composeRule.onAllNodes(group).assertCountEquals(0)
        composeRule.onAllNodes(radio).assertCountEquals(0)
        composeRule.onNode(anchor).assert(hasText("晚间作息"))
        // Reopening must expose exactly the new selection, not a stale manually drawn checkmark.
        composeRule.onNode(anchor).performClick()
        composeRule.onNode(isPopup()).assertIsDisplayed()
        composeRule.onNode(group).assert(hasAnyAncestor(isPopup())).assertIsDisplayed()
        composeRule.onAllNodes(radio).assertCountEquals(2)
        composeRule.onNode(hasText("晚间作息") and radio).assertIsSelected()
        composeRule.onNode(hasText("早间作息") and radio).assertIsNotSelected()
        composeRule.onAllNodes(radio and isFocusable()).assertCountEquals(2)
        // The anchor also collapses an open menu without selecting again or changing its value.
        composeRule.onNode(anchor).performClick()
        composeRule.onNode(isPopup()).assertDoesNotExist()
        composeRule.onAllNodes(group).assertCountEquals(0)
        composeRule.onAllNodes(radio).assertCountEquals(0)
        composeRule.onNode(anchor).assert(hasText("晚间作息"))
        composeRule.runOnIdle { assertEquals(listOf(1), selections) }
    }
}
