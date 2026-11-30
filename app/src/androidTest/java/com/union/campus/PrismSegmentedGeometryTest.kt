package com.union.campus

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.union.campus.ui.prism.PrismSegmented
import com.union.campus.ui.theme.UnionTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * PrismSegmented 几何回归：当任一选项文本量测宽度超过可用槅宽时，组件从横排
 * Row 切换为纵排 Column（[com.union.campus.ui.prism.PrismSegmented]:60-74）。
 *
 * 上一轮审查指出：宿主宽度与字号未受控，`vertical` 判断依赖 `BoxWithConstraints`
 * 的 `maxWidth` 与实际测量的文本像素宽度，两者在不同设备/模拟器配置下会变——
 * 宽屏设备上同一组文本仍可能横排，导致期望纵排的测试误判失败。这里用固定宽度
 * 的宿主 Box 包裹组件，并把密度/字号钉死为 1，让超宽判定与设备配置无关。
 */
@RunWith(AndroidJUnit4::class)
class PrismSegmentedGeometryTest {

    @get:Rule
    val composeRule = createComposeRule()

    /** 固定宿主宽度与字号为 1，让横/纵排判定只取决于传入的文本内容，不取决于设备。 */
    private val fixedDensity = Density(density = 1f, fontScale = 1f)
    private val hostWidth = 240.dp

    @Test
    fun shortLabels_layOutHorizontally_onSameRow() {
        val options = listOf("周", "月")
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides fixedDensity) {
                UnionTheme {
                    Box(Modifier.width(hostWidth)) {
                        PrismSegmented(options = options, selectedIndex = 0, onSelect = {})
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val first = composeRule.onAllNodesWithText("周")[0].getBoundsInRoot()
        val second = composeRule.onAllNodesWithText("月")[0].getBoundsInRoot()

        assertTrue(
            "在 240dp 固定宽度下，短选项应横排在同一行，实际 top 分别为 ${first.top} / ${second.top}",
            kotlin.math.abs((first.top - second.top).value) < 4f,
        )
        assertTrue(
            "横排时第二个选项应在第一个选项右侧，实际 left=${second.left}（第一个 right=${first.right}）",
            second.left >= first.right,
        )
    }

    @Test
    fun longLabel_forcesVerticalLayout_whenItOverflowsTheFixedWidthSlot() {
        // 240dp 固定宽度下，两个选项各自可用槅宽约 112dp（扣除 2dp 间隙与左右 16dp
        // 内边距）；这段长文本在 1x 密度/字号下量测宽度必然超过该槅宽，触发纵排分支，
        // 不依赖测试运行时设备的真实屏幕宽度或系统字号。
        val options = listOf(
            "短",
            "这是一段故意很长很长很长很长很长很长的选项标签文字",
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides fixedDensity) {
                UnionTheme {
                    Box(Modifier.width(hostWidth)) {
                        PrismSegmented(options = options, selectedIndex = 0, onSelect = {})
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val firstBounds = composeRule.onNodeWithText("短").getBoundsInRoot()
        val secondBounds = composeRule
            .onNodeWithText("这是一段故意很长很长很长很长很长很长的选项标签文字")
            .getBoundsInRoot()

        assertTrue(
            "超宽选项应触发纵排，第二项应落在第一项下方（第一项 bottom=${firstBounds.bottom}，" +
                "第二项 top=${secondBounds.top}）",
            secondBounds.top >= firstBounds.bottom,
        )
    }
}
