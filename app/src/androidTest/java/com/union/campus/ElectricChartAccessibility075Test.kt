package com.union.campus

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.union.campus.ui.screens.life.ElectricBar
import com.union.campus.ui.screens.life.ElectricBarChart
import com.union.campus.ui.theme.UnionTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ElectricChartAccessibility075Test {
    @get:Rule val compose = createComposeRule()

    @Test fun customActionsVisitEveryPointWithoutCoordinatesAndStopAtBoundaries() {
        compose.setContent {
            UnionTheme {
                ElectricBarChart(
                    listOf(ElectricBar("01.01", 1.0), ElectricBar("01.02", 2.0), ElectricBar("01.03", 3.0)),
                    highlightIndex = null,
                    valueFormat = { it.toInt().toString() },
                )
            }
        }
        fun node() = compose.onNodeWithContentDescription("柱状图，共 3 项", substring = true).fetchSemanticsNode()
        fun action(label: String) {
            val action = node().config[SemanticsActions.CustomActions].single { it.label == label }
            compose.runOnIdle { action.action() }
            compose.waitForIdle()
        }
        action("查看下一项")
        assertEquals("第 1/3 项，01.01，1 度", node().config[SemanticsProperties.StateDescription])
        assertFalse(node().config[SemanticsActions.CustomActions].any { it.label == "查看上一项" })
        action("查看下一项")
        assertEquals("第 2/3 项，01.02，2 度", node().config[SemanticsProperties.StateDescription])
        action("查看下一项")
        assertEquals("第 3/3 项，01.03，3 度", node().config[SemanticsProperties.StateDescription])
        assertFalse(node().config[SemanticsActions.CustomActions].any { it.label == "查看下一项" })
        action("查看上一项")
        assertEquals("第 2/3 项，01.02，2 度", node().config[SemanticsProperties.StateDescription])
    }
}
