package com.union.campus

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.union.campus.navigation.Screen
import com.union.campus.ui.prism.PrismDock
import com.union.campus.ui.theme.UnionTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * PrismDock 选中胶囊几何回归：胶囊用 `indicatorOffset = itemWidth * selectedIndex`
 * 定位（[com.union.campus.ui.prism.PrismDock]），用 `animateDpAsState` 驱动位移。
 *
 * 上一轮审查指出：只测静态 tab 节点位置（不随选中态变化）无法鉴别"指示器被删除
 * 或固定在 0"这类回归——因为那些断言与指示器本身无关，永远通过。这里改成直接
 * 读指示器节点自己的边界（[PrismDock.kt] 新增的 testTag("dock-indicator")），
 * 与当前选中 tab 的真实边界比较，两者水平中心应重合。
 */
@RunWith(AndroidJUnit4::class)
class PrismDockGeometryTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val tabs = Screen.Tabs
    private val tolerance = 2.dp

    @Test
    fun indicator_tracksSelectedTab_acrossSelectionChanges() {
        var current by mutableStateOf(tabs.first())

        composeRule.setContent {
            UnionTheme {
                PrismDock(
                    tabs = tabs,
                    current = current,
                    onSelect = { current = it },
                )
            }
        }
        composeRule.waitForIdle()

        tabs.forEach { tab ->
            composeRule.runOnIdle { current = tab }
            composeRule.waitForIdle()
            // 位移是 spring 动画；等到稳定后再测量，避免读到动画中间帧。
            composeRule.mainClock.advanceTimeBy(2_000)
            composeRule.waitForIdle()

            val indicatorBounds = composeRule
                .onNodeWithTag("dock-indicator", useUnmergedTree = true)
                .getBoundsInRoot()
            val tabBounds = composeRule
                .onNodeWithTag("dock-tab-${tabs.indexOf(tab)}", useUnmergedTree = true)
                .getBoundsInRoot()

            val indicatorCenterX = indicatorBounds.left + (indicatorBounds.right - indicatorBounds.left) / 2
            val tabCenterX = tabBounds.left + (tabBounds.right - tabBounds.left) / 2

            assertTrue(
                "选中 ${tab.title} 后，指示器中心应与该 tab 中心重合，实际指示器=$indicatorCenterX，tab=$tabCenterX",
                kotlin.math.abs((indicatorCenterX - tabCenterX).value) < tolerance.value,
            )
        }
    }

    @Test
    fun indicator_hasNonZeroWidth_matchingOneTabSlot() {
        // 退化成「指示器宽度为 0」或「指示器被删除导致节点不存在」同样应该失败。
        composeRule.setContent {
            UnionTheme {
                PrismDock(
                    tabs = tabs,
                    current = tabs.first(),
                    onSelect = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitForIdle()

        val indicatorBounds = composeRule
            .onNodeWithTag("dock-indicator", useUnmergedTree = true)
            .getBoundsInRoot()
        val tabBounds = composeRule
            .onNodeWithTag("dock-tab-0", useUnmergedTree = true)
            .getBoundsInRoot()

        val indicatorWidth = indicatorBounds.right - indicatorBounds.left
        val tabWidth = tabBounds.right - tabBounds.left

        assertTrue(
            "指示器宽度应接近单个 tab 槅宽，实际指示器宽=$indicatorWidth，tab 槅宽=$tabWidth",
            kotlin.math.abs((indicatorWidth - tabWidth).value) < tolerance.value,
        )
    }
}
