package com.union.campus

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.union.campus.domain.Grade
import com.union.campus.domain.GradesData
import com.union.campus.domain.computeGpa
import com.union.campus.ui.screens.study.GradesContent
import com.union.campus.ui.theme.UnionTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 成绩分段：独立展开状态，切换或过滤不影响其它分段，过滤后恢复仍保留折叠。 */
@RunWith(AndroidJUnit4::class)
class GradesSection080Test {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun sectionToggleIsIndependentAndPersistsAcrossFilter() {
        val grades = listOf(
            grade("高等数学", "必修"),
            grade("线性代数", "必修"),
            grade("大学物理", "任选"),
            grade("体育", "任选"),
            grade("大学英语", "通识"),
        )
        var visible by mutableStateOf(grades)
        val summary = computeGpa(grades)
        compose.setContent {
            UnionTheme(darkTheme = false, dynamicColor = false) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    GradesContent(
                        data = GradesData("20241", true, grades, 0L),
                        summary = summary,
                        rawFailCodes = emptySet(),
                        visibleGrades = visible,
                        filtering = false,
                        onClearFilters = {},
                        onOpenGrade = {},
                    )
                }
            }
        }
        compose.onNodeWithText("高等数学").fetchSemanticsNode()
        compose.onNodeWithText("大学物理").fetchSemanticsNode()

        compose.onNodeWithText("必修").performClick()
        compose.waitForIdle()
        waitForText("高等数学", expected = false)
        compose.onNodeWithText("大学物理").fetchSemanticsNode()

        compose.runOnIdle { visible = grades.filter { it.category == "任选" } }
        waitForText("高等数学", expected = false)
        compose.runOnIdle { visible = grades }
        waitForText("高等数学", expected = false)

        compose.onNodeWithText("必修").performClick()
        waitForText("高等数学", expected = true)
        compose.onNodeWithText("线性代数").fetchSemanticsNode()
    }

    private fun waitForText(text: String, expected: Boolean, timeoutMillis: Long = 5_000) {
        compose.waitUntil(timeoutMillis) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() == expected
        }
    }

    private fun grade(name: String, category: String) = Grade(
        courseCode = name,
        courseName = name,
        credits = "2.0",
        score = "85",
        gpa = "3.5",
        category = category,
    )
}
