package com.union.campus

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.union.campus.ui.prism.PrismSwitch
import com.union.campus.ui.theme.UnionTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 回归锁：v0.2.56/57 的居中 bug 不是 [com.union.campus.ui.prism.switchThumbOffsetDp]
 * 算错了（那个纯函数本来就有 [PrismSwitchMetricsTest] 覆盖），而是组合时在父
 * Box 的 CenterStart 之上又叠加了一次 `(32 - 滑块)/2` 的竖直 offset，把滑块
 * 压到轨道下沿。纯函数单测看不到这类「值算对了，但组合时被再处理一次」的
 * 错误，因为它们都在 Composable 函数体内部，不走可单测的纯函数。
 *
 * 这里用 [PrismSwitch] 新增的 thumbTestTag（仅供测试寻址，默认 null，不影响任何
 * 现有调用方）读滑块在屏幕坐标系里的真实渲染边界，直接断言它与轨道的几何关系：
 * - 关闭态：滑块应纵向居中于轨道，且贴左侧 4dp
 * - 开启态：滑块应纵向居中于轨道，且贴右侧 4dp（不是和关闭态一样停在左侧/右侧）
 *
 * 查找滑块节点必须用 useUnmergedTree = true：外层 `Modifier.toggleable(role = Role.Switch)`
 * 会把子树语义合并到自身，滑块的 testTag 不会在合并树里单独可查。
 */
@RunWith(AndroidJUnit4::class)
class PrismSwitchGeometryTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val trackTag = "track"
    private val thumbTag = "thumb"

    /** 轨道视觉尺寸 52×32dp，是 [PrismSwitch] 文档注释里写死的常量。 */
    private val trackWidthDp = 52f
    private val trackHeightDp = 32f
    private val thumbSizeDp = 24f
    private val edgePaddingDp = 4f
    private val tolerance = 1.dp

    @Test
    fun uncheckedThumb_isCenteredVertically_andHugsStartWithFourDpPadding() {
        composeRule.setContent {
            UnionTheme {
                Box(Modifier.testTag(trackTag)) {
                    PrismSwitch(
                        checked = false,
                        thumbTestTag = thumbTag,
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val trackBounds = composeRule.onNodeWithTag(trackTag).getBoundsInRoot()
        val thumbBounds = composeRule
            .onNodeWithTag(thumbTag, useUnmergedTree = true)
            .getBoundsInRoot()

        // 触控区 52×48 在 track 节点内部纵向居中，视觉轨道 52×32 上下各留 8dp。
        val visualTrackTop = trackBounds.top + 8.dp
        val visualTrackCenterY = visualTrackTop + (trackHeightDp.dp / 2)
        val expectedThumbTop = visualTrackCenterY - (thumbSizeDp.dp / 2)
        val expectedThumbLeft = trackBounds.left + edgePaddingDp.dp

        assertTrue(
            "关闭态滑块应贴轨道左侧 4dp，实际 left=${thumbBounds.left}，期望≈$expectedThumbLeft",
            (thumbBounds.left - expectedThumbLeft).value in -tolerance.value..tolerance.value,
        )
        assertTrue(
            "关闭态滑块应纵向居中于轨道（曾经的回归：被压到下沿），实际 top=${thumbBounds.top}，期望≈$expectedThumbTop",
            (thumbBounds.top - expectedThumbTop).value in -tolerance.value..tolerance.value,
        )
    }

    @Test
    fun checkedThumb_isCenteredVertically_andHugsEndWithFourDpPadding() {
        composeRule.setContent {
            UnionTheme {
                Box(Modifier.testTag(trackTag)) {
                    PrismSwitch(
                        checked = true,
                        thumbTestTag = thumbTag,
                    )
                }
            }
        }
        composeRule.waitForIdle()

        val trackBounds = composeRule.onNodeWithTag(trackTag).getBoundsInRoot()
        val thumbBounds = composeRule
            .onNodeWithTag(thumbTag, useUnmergedTree = true)
            .getBoundsInRoot()

        val visualTrackTop = trackBounds.top + 8.dp
        val visualTrackCenterY = visualTrackTop + (trackHeightDp.dp / 2)
        val expectedThumbTop = visualTrackCenterY - (thumbSizeDp.dp / 2)
        // 开启态贴右侧，留 4dp：left = 轨道左 + 轨道宽 - 滑块宽 - 4dp。
        val expectedThumbLeft = trackBounds.left + trackWidthDp.dp - thumbSizeDp.dp - edgePaddingDp.dp

        assertTrue(
            "开启态滑块应贴轨道右侧 4dp（曾经的回归：开/关都停在右侧），实际 left=${thumbBounds.left}，期望≈$expectedThumbLeft",
            (thumbBounds.left - expectedThumbLeft).value in -tolerance.value..tolerance.value,
        )
        assertTrue(
            "开启态滑块应纵向居中于轨道，实际 top=${thumbBounds.top}，期望≈$expectedThumbTop",
            (thumbBounds.top - expectedThumbTop).value in -tolerance.value..tolerance.value,
        )
    }

    @Test
    fun checkedAndUnchecked_thumbPositionsDiffer_onHorizontalAxis() {
        // 最直接复现旧 bug 症状的断言：开/关的滑块水平位置必须不同。
        // 旧版 bug 恰恰是「两个状态都停在右侧」，这条测试会直接抓住这种退化。
        //
        // 同一个 Activity 只能 setContent 一次：这里只设置一次内容，通过可变
        // checked 状态驱动重组，而不是再调用 setContent（那样会抛
        // IllegalStateException，因为 Activity 已经有内容）。
        var checked by mutableStateOf(false)

        composeRule.setContent {
            UnionTheme {
                Box(Modifier.testTag(trackTag)) {
                    PrismSwitch(checked = checked, thumbTestTag = thumbTag)
                }
            }
        }
        composeRule.waitForIdle()
        val uncheckedLeft = composeRule
            .onNodeWithTag(thumbTag, useUnmergedTree = true)
            .getBoundsInRoot()
            .left

        composeRule.runOnIdle { checked = true }
        // 位移/尺寸都是 spring 动画；等到动画稳定后再测量，避免读到中间帧。
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()
        val checkedLeft = composeRule
            .onNodeWithTag(thumbTag, useUnmergedTree = true)
            .getBoundsInRoot()
            .left

        assertTrue(
            "开启态滑块必须比关闭态更靠右（关闭=$uncheckedLeft，开启=$checkedLeft）",
            checkedLeft > uncheckedLeft,
        )
    }
}
