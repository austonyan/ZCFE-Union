package com.union.campus

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.union.campus.domain.Grade
import com.union.campus.domain.GradesData
import com.union.campus.domain.computeGpa
import com.union.campus.ui.screens.study.GradesContent
import com.union.campus.ui.theme.UnionTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * GR-3：60 门/3 分段的成绩长列表惰性化回归。
 * 屏外远行不进入语义树，滚动后才组合；分段折叠/展开仍只影响自己，过滤恢复保留折叠状态。
 */
@RunWith(AndroidJUnit4::class)
class GradesLazy080Test {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun longGradesListIsLazy_andSectionStateSurvivesFiltering() {
        val grades = buildList {
            repeat(2) { index -> add(grade("必修-$index", "必修")) }
            repeat(2) { index -> add(grade("任选-$index", "任选")) }
            repeat(56) { index -> add(grade("通识-$index", "通识")) }
        }
        var visible by mutableStateOf(grades)
        var filtering by mutableStateOf(false)
        val summary = computeGpa(grades)
        compose.setContent {
            UnionTheme(darkTheme = false, dynamicColor = false) {
                GradesContent(
                    data = GradesData("20241", true, grades, 0L),
                    summary = summary,
                    rawFailCodes = emptySet(),
                    visibleGrades = visible,
                    filtering = filtering,
                    onClearFilters = {
                        visible = grades
                        filtering = false
                    },
                    onOpenGrade = {},
                )
            }
        }

        // 首屏只组合可见行：最后的通识行远在屏外，尚未进入语义树。
        compose.onNodeWithText("必修-0").assertIsDisplayed()
        compose.onNodeWithText("通识-55").assertDoesNotExist()
        assertTrue(
            "列表容器应保留 CollectionInfo 语义",
            compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.CollectionInfo))
                .fetchSemanticsNodes().isNotEmpty(),
        )
        compose.onNodeWithText("任选-0")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.CollectionItemInfo))

        // 折叠必修只影响必修：任选分段保持展开。
        compose.onNodeWithText("必修").performClick()
        waitForText("必修-0", expected = false)
        compose.onNodeWithText("任选-0").assertExists()
        compose.onNodeWithText("任选-1").assertExists()

        // 过滤掉必修再恢复：必修的折叠状态应保留，不被重建回展开。
        compose.runOnIdle {
            visible = grades.filter { it.category == "任选" }
            filtering = true
        }
        waitForText("必修", expected = false)
        compose.onNodeWithText("任选-0").assertExists()
        compose.runOnIdle {
            visible = grades
            filtering = false
        }
        waitForText("必修", expected = true)
        waitForText("必修-0", expected = false)
        compose.onNodeWithText("任选-0").assertExists()

        // 再展开必修，不影响任选；随后滚动到远行，确认惰性项按需出现。
        compose.onNodeWithText("必修").performClick()
        waitForText("必修-0", expected = true)
        compose.onNodeWithText("任选-0").assertExists()

        compose.onNode(hasScrollAction()).performScrollToNode(hasText("通识-55"))
        compose.onNodeWithText("通识-55").assertIsDisplayed()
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
