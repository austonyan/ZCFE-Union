package com.union.campus

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.union.campus.ui.screens.life.ElectricBar
import com.union.campus.ui.screens.life.ElectricBarChart
import com.union.campus.ui.theme.UnionTheme
import org.junit.Assert.assertTrue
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

    /** 只匹配「09.07」这种纯日期标签，排除数值行。 */
    private fun dateLabelMatcher() = SemanticsMatcher("date-label") { node ->
        node.config.getOrNull(SemanticsProperties.Text)?.any { it.text.matches(Regex("""09\.\d{2}""")) } == true
    }

    @Test
    fun sevenDaysExposeSummaryAndTable() {
        composeRule.setContent {
            UnionTheme {
                ElectricBarChart(bars = bars(7), modifier = Modifier.fillMaxWidth().padding(16.dp))
            }
        }
        composeRule.onNode(summaryMatcher(7)).assertIsDisplayed()
        composeRule.onNodeWithText("数据表").performClick()
        val rows = composeRule.onAllNodes(dateLabelMatcher()).fetchSemanticsNodes()
        assertTrue("展开数据表后应逐条列出 7 天，实际 ${rows.size}", rows.size == 7)
    }

    @Test
    fun thirtyDaysKeepNewestInTable() {
        composeRule.setContent {
            UnionTheme {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    ElectricBarChart(bars = bars(30), modifier = Modifier.fillMaxWidth())
                }
            }
        }
        composeRule.onNode(summaryMatcher(30)).assertIsDisplayed()
        composeRule.onNodeWithText("数据表").performClick()
        // 最新一天必须出现在数据表里；横轴抽稀只影响视觉刻度，不影响明细完整性。
        composeRule.onNodeWithText("09.30").assertIsDisplayed()
        val rows = composeRule.onAllNodes(dateLabelMatcher()).fetchSemanticsNodes()
        assertTrue("数据表应列出全部 30 天，实际 ${rows.size}", rows.size == 30)
    }
}