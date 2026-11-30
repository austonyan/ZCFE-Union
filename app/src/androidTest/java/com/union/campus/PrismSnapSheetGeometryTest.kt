package com.union.campus

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.union.campus.ui.prism.PrismSnapSheet
import com.union.campus.ui.prism.SnapSheetDefaults
import com.union.campus.ui.theme.UnionTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * PrismSnapSheet 几何回归：面板高度按 `startAt` 吸附到两档 detent——
 * Half（9/16 ≈ 56.25%）与 Full（90%）——乘以根容器高度
 * （[com.union.campus.ui.prism.PrismSnapSheet]、`SnapSheetDefaults`）。
 *
 * 历次审查修正记录：
 * 1. `PrismSnapSheet` 用 `Dialog` 承载内容，无限定的 `onRoot()` 面对 Activity
 *    根 + Dialog 根会歧义失败——不再使用 onRoot()。
 * 2. 面板几何必须测带 paneTitle 语义的面板节点本身（[PrismSnapSheet] 新增的
 *    panelTestTag），不能测 content() 内部（被把手留白/系统 padding 挤掉高度）。
 * 3. 比例分母必须与生产代码读的是同一个量：生产用
 *    `LocalWindowInfo.current.containerSize.height`（像素，包含系统栏）；
 *    旧版用宿主 Box 的 Compose 渲染边界做分母，在老版本 Android 上可能不含系统栏，
 *    导致几何完全正确的实现仍可能超出容差（审查给出的例子：800px 窗口减 72px
 *    系统栏，Full 面板会算出 ≈0.989，超过 0.9±0.08）。这里在 setContent 内部
 *    同样读取 LocalWindowInfo，与生产代码同源，避免分母定义不一致。
 *
 * 两档分别用独立的 @Test 方法验证，各自只 setContent 一次。
 * 不验证拖拽吸附手势（需要真实手势模拟，属于另一层覆盖，本次未做）。
 */
@RunWith(AndroidJUnit4::class)
class PrismSnapSheetGeometryTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val panelTag = "sheet-panel"
    /** 比例判定容差：留出动画/测量时序的余量，不再需要覆盖系统栏差异（分母已同源）。 */
    private val ratioTolerance = 0.05f

    @Test
    fun halfDetent_rendersAtApproximatelyHalfRootHeight() {
        var windowHeightPx by mutableFloatStateOf(0f)

        composeRule.setContent {
            // 与 PrismSnapSheet 内部读取的是同一个 LocalWindowInfo，保证分母同源。
            windowHeightPx = LocalWindowInfo.current.containerSize.height.toFloat()
            UnionTheme {
                Box(Modifier.fillMaxSize()) {
                    PrismSnapSheet(
                        visible = true,
                        onDismiss = {},
                        startAt = SnapSheetDefaults.Half,
                        panelTestTag = panelTag,
                    ) {
                        Text("内容")
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()

        val density = composeRule.density
        val windowHeightDp = with(density) { windowHeightPx.toDp() }.value
        val panelBounds = composeRule
            .onNodeWithTag(panelTag, useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val panelHeight = (panelBounds.bottom - panelBounds.top).value
        val ratio = panelHeight / windowHeightDp

        assertTrue(
            "Half detent 面板高度应≈窗口高度的 ${SnapSheetDefaults.Half}，实际比例=$ratio",
            kotlin.math.abs(ratio - SnapSheetDefaults.Half) < ratioTolerance,
        )
    }

    @Test
    fun fullDetent_rendersTallerThanHalfDetentRatio() {
        var windowHeightPx by mutableFloatStateOf(0f)

        composeRule.setContent {
            windowHeightPx = LocalWindowInfo.current.containerSize.height.toFloat()
            UnionTheme {
                Box(Modifier.fillMaxSize()) {
                    PrismSnapSheet(
                        visible = true,
                        onDismiss = {},
                        startAt = SnapSheetDefaults.Full,
                        panelTestTag = panelTag,
                    ) {
                        Text("内容")
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.waitForIdle()

        val density = composeRule.density
        val windowHeightDp = with(density) { windowHeightPx.toDp() }.value
        val panelBounds = composeRule
            .onNodeWithTag(panelTag, useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val panelHeight = (panelBounds.bottom - panelBounds.top).value
        val ratio = panelHeight / windowHeightDp

        assertTrue(
            "Full detent 面板高度应≈窗口高度的 ${SnapSheetDefaults.Full}，实际比例=$ratio",
            kotlin.math.abs(ratio - SnapSheetDefaults.Full) < ratioTolerance,
        )
        assertTrue(
            "Full 档应明显高于 Half 档（${SnapSheetDefaults.Full} > ${SnapSheetDefaults.Half}），实际比例=$ratio",
            ratio > SnapSheetDefaults.Half,
        )
    }
}
