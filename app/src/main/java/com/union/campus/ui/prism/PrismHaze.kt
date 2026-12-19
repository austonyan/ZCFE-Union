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
 * 当前页面的 Haze 模糊源状态（仅底部 Dock 使用）。
 *
 * 由 [PrismNavigationScaffold] 创建并经 CompositionLocal 向下提供；页面内容在
 * compact 且 Dock 可见时注册为模糊源，Dock 以 `HazeInput.Sources(state)` 消费同一窗口的源。
 *
 * 与上一轮「全站 + 跨窗口 Dialog」方案的关键差异：
 * - 只在底部 Dock 栏做清透玻璃，SnapSheet / AlertDialog 等独立窗口一律保持静态，
 *   不再跨窗口采样主窗口内容（此前的掉帧与粉色斑块正来自这里）；
 * - 详情页 / 宽屏 Rail 不注册模糊源，模糊开销只落在可见 Dock 的那一小块区域。
 *
 * 默认 null：在 @Preview、单元测试或任何未包在 [PrismNavigationScaffold] 内的场景下，
 * 玻璃组件必须据此退回不透明实色 Surface，保证不依赖 GPU 模糊也可读、几何与语义不变。
 */
internal val LocalPrismHazeState = compositionLocalOf<HazeState?> { null }

/**
 * 构建并记住一个 Prism 清透玻璃样式。
 *
 * 以 [GlassStyle.clear]（清透基底）为起点，只做四件事，描边/光学/明暗自适应沿用内置调校：
 * - [shape]：与 [PrismShape] 同参数的 [ContinuousRoundedCornerShape]（Haze 内部同为
 *   androidx.graphics.shapes，平滑度一致），让玻璃剪影与 Dock 胶囊圆角吻合；
 * - [backgroundColor]/[tint]：半透明容器底色 + 极低透明度白色调，做出「清透」观感；
 * - [fallbackColor]：设备不支持模糊时的实色兜底，保证 Dock 仍可读（退回实色卡片底）；
 * - [rimHighlight]：上下缘高光（sides=0f 只画上下），补回高光边以替代 prismEdge。
 *
 * `GlassStyle` 按身份比较，必须 remember：以全部入参为键，避免每次重组替换样式使消费节点重算。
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
    GlassStyle.clear.then {
        shape(shape)
        backgroundColor(backgroundColor)
        tint(tint)
        // 设备不支持模糊时用实色 scrim 兜底，保证 Dock 仍可读（视觉退回实色卡片）。
        fallbackColor(fallbackColor)
        rimHighlight(rimIntensity, rimWidth, 0f)
    }
}
