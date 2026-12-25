package com.union.campus

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.union.campus.ui.prism.LocalPrismMotionConfig
import com.union.campus.ui.prism.PrismMotionConfig
import com.union.campus.ui.prism.PrismSnapSheet
import com.union.campus.ui.prism.SnapSheetDefaults
import com.union.campus.ui.theme.UnionTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PrismSheetMotion080Test {
    @get:Rule val rule = createComposeRule()
    private var enabled by mutableStateOf(true)
    private var visible by mutableStateOf(true)
    private var dismissals = 0
    private var hidden = 0
    private val panel get() = rule.onNodeWithTag("sheet", useUnmergedTree = true)
    private fun height() = panel.fetchSemanticsNode().size.height.toFloat()

    private fun open() {
        rule.setContent {
            UnionTheme {
                CompositionLocalProvider(LocalPrismMotionConfig provides PrismMotionConfig(enabled)) {
                    PrismSnapSheet(
                        visible = visible,
                        onDismiss = { dismissals++ },
                        onHidden = { hidden++ },
                        panelTestTag = "sheet",
                    ) {}
                }
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
    }

    private fun settle(label: String) {
        val action = panel.fetchSemanticsNode().config[SemanticsActions.CustomActions].single { it.label == label }
        rule.runOnIdle { assertTrue(action.action()) }
    }

    private fun disableMotion() {
        rule.runOnIdle { enabled = false }
        repeat(2) { rule.mainClock.advanceTimeByFrame() }
        rule.waitForIdle()
    }

    @Test
    fun disablingMidSpringFinishesImmediatelyAndNeverDismisses() {
        open()
        val half = height()
        val full = half * SnapSheetDefaults.Full / SnapSheetDefaults.Half
        settle("展开面板")
        rule.mainClock.advanceTimeBy(64)
        val moving = height()
        assertTrue(moving > half && moving < full - 2f)
        disableMotion()
        assertEquals(full, height(), 2f)
        val snapped = height()
        repeat(5) {
            rule.mainClock.advanceTimeByFrame()
            assertEquals(snapped, height(), 0f)
        }
        settle("收起面板")
        rule.mainClock.advanceTimeByFrame()
        assertEquals(half, height(), 0f)
        rule.mainClock.advanceTimeBy(1000)
        assertEquals(half, height(), 0f)
        assertEquals(0, dismissals)
        assertEquals(0, hidden)
        rule.runOnIdle { visible = false }
        rule.mainClock.advanceTimeBy(500)
        panel.assertDoesNotExist()
        assertEquals(1, hidden)
    }

    @Test
    fun disablingAfterReversalFinishesOnlyTheNewestSpring() {
        open()
        val half = height()
        settle("展开面板")
        rule.mainClock.advanceTimeBy(144)
        val expanded = height()
        settle("收起面板")
        rule.mainClock.advanceTimeBy(64)
        val returning = height()
        assertTrue(returning > half && returning < expanded)
        disableMotion()
        assertEquals(half, height(), 0f)
        rule.mainClock.advanceTimeBy(1000)
        assertEquals(half, height(), 0f)
        assertEquals(0, dismissals)
        assertEquals(0, hidden)
    }

    @Test
    fun dragTakesOverSpringAndKeepsControlAcrossMotionChange() {
        open()
        val half = height()
        settle("展开面板")
        rule.mainClock.advanceTimeBy(96)
        val beforeDrag = height()
        panel.performTouchInput {
            down(center)
            moveTo(center + Offset(0f, half * 0.15f))
        }
        rule.mainClock.advanceTimeByFrame()
        val held = height()
        assertTrue(held > half && held < beforeDrag)
        disableMotion()
        rule.mainClock.advanceTimeBy(500)
        assertEquals(held, height(), 0f)
        panel.performTouchInput { moveTo(center - Offset(0f, half * 0.1f)) }
        rule.mainClock.advanceTimeByFrame()
        assertTrue(height() > held)
        panel.performTouchInput { up() }
        rule.mainClock.advanceTimeBy(500)
        assertEquals(0, dismissals)
        assertEquals(0, hidden)
    }
}
