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
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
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
 * 视觉部分（柱子、数值标签、轴标签）收成一句汇总 contentDescription；
 * 「展开数据表」入口已移除，不再逐条朗读明细，因此这里不按轴标签 Text 节点数断言。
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

    /** 视觉轴标签已从读屏树隐藏；数据表移除后不应再有任何完整日期明细行。 */
    private fun dateLabelMatcher() = SemanticsMatcher("date-label") { node ->
        node.config.getOrNull(SemanticsProperties.Text)?.any { it.text.matches(Regex("""09\.\d{2}""")) } == true
    }

    @Test
    fun sevenDaysExposeSingleSummary() {
        composeRule.setContent {
            UnionTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                    ElectricBarChart(bars = bars(7), modifier = Modifier.fillMaxWidth())
                }
            }
        }
        composeRule.onNode(summaryMatcher(7)).assertIsDisplayed()
        composeRule.onAllNodes(dateLabelMatcher()).assertCountEquals(0)
    }

    @Test
    fun thirtyDaysKeepSingleSummary() {
        composeRule.setContent {
            UnionTheme {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                    ElectricBarChart(bars = bars(30), modifier = Modifier.fillMaxWidth())
                }
            }
        }
        composeRule.onNode(summaryMatcher(30)).assertIsDisplayed()
        composeRule.onAllNodes(dateLabelMatcher()).assertCountEquals(0)
    }
}
