package com.union.campus

import androidx.compose.material3.DatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.union.campus.ui.screens.life.ClassroomDateFilterSheet
import com.union.campus.ui.screens.life.ClassroomFilterDraft
import com.union.campus.ui.screens.life.SectionFilterSheet
import com.union.campus.ui.screens.life.resetClassroomDateDraft
import com.union.campus.ui.screens.life.toUtcMillis
import com.union.campus.ui.theme.UnionTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

/** Fake local state only: no credentials, repository calls or account writes. */
@OptIn(ExperimentalMaterial3Api::class)
class ClassroomFilterDraftInteractionTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun sections_cancelClearReopenAndApply_preserveArbitraryMultiSelection() {
        var committed = listOf(2, 3)
        val draft = ClassroomFilterDraft(emptySet<Int>()).apply { open(committed.toSet()) }
        rule.setContent {
            UnionTheme(dynamicColor = false) {
                SectionFilterSheet(
                    visible = draft.visible,
                    draft = draft.value,
                    onDraftChange = { draft.value = it },
                    onApply = { committed = it },
                    onDismiss = draft::close,
                )
            }
        }
        rule.onNodeWithText("下午").performClick().assertIsOn()
        rule.runOnIdle { assertEquals(listOf(2, 3), committed) }
        rule.onNodeWithText("取消").performScrollTo().performClick()
        rule.runOnIdle {
            assertFalse(draft.visible)
            draft.open(committed.toSet())
        }
        rule.onNodeWithContentDescription("第 2 节").assertIsOn()
        rule.onNodeWithText("下午").assertIsOff()
        rule.onNodeWithText("清空").performScrollTo().performClick()
        rule.runOnIdle { assertEquals(listOf(2, 3), committed) }
        rule.onNodeWithText("取消").performScrollTo().performClick()
        rule.runOnIdle { draft.open(committed.toSet()) }
        rule.onNodeWithContentDescription("第 2 节").assertIsOn()
        rule.onNodeWithText("全天").performScrollTo().performClick()
        rule.onNodeWithContentDescription("第 2 节").performScrollTo().performClick()
        rule.onNodeWithText("全天").assertIsOff()
        rule.onNodeWithText("应用筛选").performScrollTo().performClick()
        rule.runOnIdle {
            assertEquals((1..10).filter { it != 2 }, committed)
            assertFalse(draft.visible)
            draft.open(committed.toSet())
        }
        rule.onNodeWithContentDescription("第 2 节").assertIsOff()
        rule.onNodeWithContentDescription("第 10 节").assertIsOn()
    }

    @Test
    fun date_cancelDoesNotCommit_applyCommits_andOpenEventResetsSelectionAndMonth() {
        val original = LocalDate.of(2026, 12, 16)
        val edited = original.plusDays(1)
        var committed = original
        var visible by mutableStateOf(true)
        lateinit var picker: DatePickerState
        rule.setContent {
            picker = rememberDatePickerState(initialSelectedDateMillis = original.toUtcMillis())
            UnionTheme(dynamicColor = false) {
                ClassroomDateFilterSheet(
                    visible = visible,
                    pickerState = picker,
                    onApply = { committed = it },
                    onDismiss = { visible = false },
                )
            }
        }
        rule.runOnIdle { picker.selectedDateMillis = edited.toUtcMillis() }
        rule.onNodeWithText("取消").performClick()
        rule.runOnIdle {
            assertEquals(original, committed)
            // 未清空退场内容；重开动作立即恢复，而不是等 mounted=false。
            assertEquals(edited.toUtcMillis(), picker.selectedDateMillis)
            picker.displayedMonthMillis = original.plusMonths(1).toUtcMillis()
            picker.resetClassroomDateDraft(committed)
            visible = true
            assertEquals(original.toUtcMillis(), picker.selectedDateMillis)
            assertEquals(original.withDayOfMonth(1).toUtcMillis(), picker.displayedMonthMillis)
        }
        rule.runOnIdle { picker.selectedDateMillis = edited.toUtcMillis() }
        rule.onNodeWithText("应用筛选").performClick()
        rule.runOnIdle {
            assertEquals(edited, committed)
            assertFalse(visible)
            picker.resetClassroomDateDraft(committed)
            visible = true
            assertEquals(edited.toUtcMillis(), picker.selectedDateMillis)
        }
    }
}
