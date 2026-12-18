package com.union.campus.ui.prism

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.ContinuousRoundedCornerShape
import dev.chrisbanes.haze.glass.GlassStyle

/**
 * 当前页面窗口的 Haze 模糊源状态。
 *
 * 由 [PrismNavigationScaffold] 创建并通过 CompositionLocal 向下提供，页面滚动内容
 * 以 `Modifier.hazeSource(state)` 注册为模糊源。Dialog（[PrismSnapSheet] /
 * [PrismAlertDialog]）是独立窗口，但 CompositionLocal 会随组合继承进 Dialog 内容，
 * 再以 `HazeInput.Sources(state)` 消费主窗口的源（Haze 2.2 明确支持跨窗口 source）。
 *
 * 默认 null：在 @Preview、单元测试或任何未包在 [PrismNavigationScaffold] 内的场景中，
 * 所有玻璃组件都必须据此退回原有实色 Surface，保证不依赖 GPU 模糊也可读、几何与语义不变。
 */
internal val LocalPrismHazeState = compositionLocalOf<HazeState?> { null }

/**
 * 构建并记住一个 Prism 卡片玻璃样式。
 *
 * 只做三件事，其余外观沿用 Haze 内置 [GlassStyle.regular]（其描边/光学/明暗自适应都已调校）：
 * - [shape]：用与 [PrismShape] 同参数的 [ContinuousRoundedCornerShape]（Haze 内部同为
 *   androidx.graphics.shapes，平滑度一致），让玻璃剪影与容器圆角吻合；
 * - [backgroundColor]/[tint]：半透明容器底色 + 极低透明度色，兼顾玻璃质感与正文可读性；
 * - [rimHighlight]：适度顶部/底部高光（sides=0，仅上下缘）。
 *
 * `GlassStyle` 按身份比较，必须 remember：以全部入参为键，避免每次重组替换样式
 * 使所有消费节点重算样式。性能模式留默认（Balanced）。
 */
@Composable
internal fun rememberPrismGlassStyle(
    shape: ContinuousRoundedCornerShape,
    backgroundColor: Color,
    tint: Color,
    rimIntensity: Float,
    rimWidth: Dp = 1.dp,
    fallbackColor: Color,
): GlassStyle = remember(shape, backgroundColor, tint, rimIntensity, rimWidth, fallbackColor) {
    GlassStyle.regular.then {
        shape(shape)
        backgroundColor(backgroundColor)
        tint(tint)
        // 设备不支持模糊时用实色 scrim 兜底，保证面板仍可读（视觉退回实色卡片）。
        fallbackColor(fallbackColor)
        rimHighlight(rimIntensity, rimWidth, 0f)
    }
}
