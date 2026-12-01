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
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.union.campus.ui.screens.life.ElectricBar
import com.union.campus.ui.screens.life.ElectricBarChart
import com.union.campus.ui.screens.life.MAX_AXIS_LABELS
import com.union.campus.ui.theme.UnionTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 横轴标签：7 天全标；30 天抽稀但仍保留最新一天，且不再铺满 30 个。 */
@RunWith(AndroidJUnit4::class)
class ChartLabelRenderTest {
    @get:Rule val composeRule = createComposeRule()

    private fun bars(count: Int) = (0 until count).map { i ->
        ElectricBar(label = "09.%02d".format(i + 1), value = 1.0 + i % 5)
    }

    /** 只匹配「09.07」这种纯日期标签，排除标题行里的「09.07 · 1.0 度」。 */
    private fun dateLabelMatcher() = SemanticsMatcher("date-axis-label") { node ->
        node.config.getOrNull(SemanticsProperties.Text)?.any { it.text.matches(Regex("""09\.\d{2}""")) } == true
    }

    @Test
    fun sevenDaysShowEveryDate() {
        composeRule.setContent {
            UnionTheme {
                ElectricBarChart(bars = bars(7), modifier = Modifier.fillMaxWidth().padding(16.dp))
            }
        }
        val labels = composeRule.onAllNodes(dateLabelMatcher()).fetchSemanticsNodes().size
        assertTrue("7 天应标出 7 个日期，实际 $labels", labels == 7)
    }

    @Test
    fun thirtyDaysThinLabelsButKeepNewest() {
        composeRule.setContent {
            UnionTheme {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    ElectricBarChart(bars = bars(30), modifier = Modifier.fillMaxWidth())
                }
            }
        }
        composeRule.onNodeWithText("09.30").assertIsDisplayed()
        val nodes = composeRule.onAllNodes(dateLabelMatcher()).fetchSemanticsNodes()
        assertTrue("30 天不应铺满标签，实际 ${nodes.size}", nodes.size in 2..MAX_AXIS_LABELS)
        // 标签之间不能互相压住：按左边界排序后，前一个的右边不能越过下一个的左边。
        val bounds = nodes.map { it.boundsInRoot }.sortedBy { it.left }
        bounds.zipWithNext().forEach { (left, right) ->
            assertTrue("日期标签重叠：${left.right} > ${right.left}", left.right <= right.left + 1f)
        }
    }
}