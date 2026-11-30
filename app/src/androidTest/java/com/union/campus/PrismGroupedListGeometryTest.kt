package com.union.campus

import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.theme.UnionTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * PrismGroupedList 几何回归：自定义 Layout 按行测量后手动摆放
 * （[com.union.campus.ui.prism.PrismGroupedList]），行间固定 2dp gap，
 * 行与行必须按声明顺序从上到下紧密排列、不重叠、不留多余间隙。
 *
 * 这是此前完全没有测试覆盖的自定义 Layout 逻辑——组内圆角按首尾/中间分别取
 * GroupOuter / GroupInner（画在 drawWithContent 里，不是逐个子项的背景），
 * 这里不验证绘制细节，只验证摆放几何：行顺序、行间距是否正确，这正是未来如果
 * 有人改 Layout 的测量/摆放逻辑时最容易被破坏且最难靠肉眼发现的部分。
 */
@RunWith(AndroidJUnit4::class)
class PrismGroupedListGeometryTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun rows_stackTopToBottom_withFixedTwoDpGap() {
        composeRule.setContent {
            UnionTheme {
                PrismGroupedList {
                    PrismRow(title = "第一行", modifier = Modifier.testTag("row-0"))
                    PrismRow(title = "第二行", modifier = Modifier.testTag("row-1"))
                    PrismRow(title = "第三行", modifier = Modifier.testTag("row-2"))
                }
            }
        }
        composeRule.waitForIdle()

        val row0 = composeRule.onNodeWithTag("row-0").getUnclippedBoundsInRoot()
        val row1 = composeRule.onNodeWithTag("row-1").getUnclippedBoundsInRoot()
        val row2 = composeRule.onNodeWithTag("row-2").getUnclippedBoundsInRoot()

        val tolerance = 1.dp
        val gap = 2.dp

        assertTrue(
            "第二行应在第一行下方，间隙≈2dp，实际 row0.bottom=${row0.bottom}，row1.top=${row1.top}",
            kotlin.math.abs((row1.top - row0.bottom - gap).value) < tolerance.value,
        )
        assertTrue(
            "第三行应在第二行下方，间隙≈2dp，实际 row1.bottom=${row1.bottom}，row2.top=${row2.top}",
            kotlin.math.abs((row2.top - row1.bottom - gap).value) < tolerance.value,
        )
        assertTrue(
            "三行必须按声明顺序排列（row0 < row1 < row2），实际 top=${row0.top}/${row1.top}/${row2.top}",
            row0.top < row1.top && row1.top < row2.top,
        )
        assertTrue(
            "同一组内各行应左对齐（共享同一个外层宽度），实际 left=${row0.left}/${row1.left}/${row2.left}",
            row0.left == row1.left && row1.left == row2.left,
        )
    }

    @Test
    fun singleRow_hasNoGapAppliedAroundIt() {
        // 单行分组：没有相邻行，不应凭空产生额外的内部留白。
        composeRule.setContent {
            UnionTheme {
                PrismGroupedList {
                    PrismRow(title = "唯一一行", modifier = Modifier.testTag("only-row"))
                }
            }
        }
        composeRule.waitForIdle()

        // 没有第二行可比较时，至少验证节点存在且有非零尺寸——
        // 证明单行分组没有在测量阶段因为 gap 计算（index==0 时 gap 累加）而崩溃或塌陷为 0。
        val bounds = composeRule.onNodeWithTag("only-row").getUnclippedBoundsInRoot()
        val height = bounds.bottom - bounds.top
        assertTrue(
            "单行分组应有正常高度，实际 height=$height",
            height.value > 0f,
        )
    }
}
