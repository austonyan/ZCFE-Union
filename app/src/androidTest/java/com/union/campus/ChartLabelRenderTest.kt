package com.union.campus

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.union.campus.ui.screens.life.ElectricBar
import com.union.campus.ui.screens.life.ElectricBarChart
import com.union.campus.ui.theme.UnionTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 柱状图读屏契约。
 *
 * 视觉部分（柱子、数值标签、轴标签）已经收成一句汇总 contentDescription，
 * 逐条数据改由「数据表」展开后提供，因此这里不再按轴标签 Text 节点数断言，
 * 轴刻度抽稀/不重叠的算法覆盖仍在 ChartAxisTest 单测里。
 */
@RunWith(AndroidJUnit4::class)
class ChartLabelRenderTest {
    @get:Rule val composeRule = createComposeRule()

    private fun bars(count: Int) = (0 until count).map { i ->
        ElectricBar(label = "09.%02d".format(i + 1), value = 1.0 + i % 5)
    }

    /** 汇总节点：读屏一次听完「共 N 项 + 峰值 + 最低」。 */
    private fun summaryMatcher(count: Int) = SemanticsMatcher("chart-summary-$count") { node ->
        node.config.getOrNull(SemanticsProperties.ContentDescription)
            ?.any { it.contains("共 $count 项") } == true
    }

    /** 只匹配包含完整日期文本的明细行；视觉轴标签已从读屏树隐藏。 */
    private fun dateLabelMatcher() = SemanticsMatcher("date-label") { node ->
        node.config.getOrNull(SemanticsProperties.Text)?.any { it.text.matches(Regex("""09\.\d{2}""")) } == true
    }

    private fun tableToggle(expanded: Boolean) = composeRule
        .onNodeWithTag("electric-chart-table-toggle")
        .performScrollTo()
        .assertIsDisplayed()
        .assertHasClickAction()
        .assertTextEquals(if (expanded) "收起数据表" else "展开数据表")
        .assert(SemanticsMatcher.expectValue(
            SemanticsProperties.StateDescription,
            if (expanded) "已展开" else "已收起",
        ))

    private fun assertTableRows(count: Int) {
        composeRule.onAllNodes(dateLabelMatcher()).assertCountEquals(count)
        bars(count).forEach { bar ->
            // 明细在可滚动容器中逐行检查，不能把存在于树中误当作屏幕上可见。
            composeRule.onNodeWithText(bar.label, substring = false)
                .performScrollTo()
                .assertIsDisplayed()
                .assertTextEquals(bar.label, "${bar.value} 度")
        }
    }

    @Test
    fun sevenDaysExposeSummaryAndTable() {
        composeRule.setContent {
            UnionTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                    ElectricBarChart(bars = bars(7), modifier = Modifier.fillMaxWidth())
                }
            }
        }
        composeRule.onNode(summaryMatcher(7)).assertIsDisplayed()
        composeRule.onAllNodes(dateLabelMatcher()).assertCountEquals(0)
        tableToggle(expanded = false).performClick()
        tableToggle(expanded = true)
        assertTableRows(7)
        tableToggle(expanded = true).performClick()
        tableToggle(expanded = false)
        composeRule.onAllNodes(dateLabelMatcher()).assertCountEquals(0)
    }

    @Test
    fun thirtyDaysKeepNewestInTable() {
        composeRule.setContent {
            UnionTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                    ElectricBarChart(bars = bars(30), modifier = Modifier.fillMaxWidth())
                }
            }
        }
        composeRule.onNode(summaryMatcher(30)).assertIsDisplayed()
        composeRule.onAllNodes(dateLabelMatcher()).assertCountEquals(0)
        tableToggle(expanded = false).performClick()
        tableToggle(expanded = true)
        // 包括最新一天在内，全部 30 行都必须滚到可见位置再断言日期与用量。
        assertTableRows(30)
        tableToggle(expanded = true).performClick()
        tableToggle(expanded = false)
        composeRule.onAllNodes(dateLabelMatcher()).assertCountEquals(0)
    }
}
