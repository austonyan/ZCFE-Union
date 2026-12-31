package com.union.campus.ui.prism

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 阴影档位：None 明确不加；Card 为 Hero 主卡（标准卡默认不投影，走 tonal + prismEdge 高光边）；
 * Control 为按钮/分段等小控制件；Floating 为 Dock / Sheet / Dialog 等浮层（落影更大更重）：
 * 只有 Hero 主卡与浮层保留硬件落影。
 */
enum class PrismElevation { None, Card, Control, Floating }

/**
 * 统一材质阴影：官方 [Modifier.shadow] 走 RenderNode 硬件阴影。
 *
 * 早前版本用软件绘制落影 + 内阴影，会在真机上把阴影画成
 * 方块/硬边，且每张卡首绘要软件生成 Alpha8 阴影位图，耗时且缓存多。改为原生硬件阴影后：
 * - 形状跟随 [shape]（PrismShape 的连续圆角路径，不再退化成矩形）；
 * - 无软件位图，滚动/大卡片几乎零额外开销；
 * - 不再叠内阴影顶边高光（[Modifier.prismEdge] 已有 1px 渐变高光边，避免双重描边）。
 *
 * 约定：落在 Surface / background 之前（硬件阴影画在节点外圈），clip = false 交给
 * Surface 自己的形状裁剪，避免裁掉子内容（子卡片阴影）。
 */
@Composable
fun Modifier.prismShadow(
    shape: Shape,
    elevation: PrismElevation = PrismElevation.Card,
): Modifier {
    if (elevation == PrismElevation.None) return this
    val dark = LocalPrismDark.current
    // M3 ColorScheme 没有独立 shadow / ambient 位，scrim 即标准投影黑（各预设一致）。
    val shadowColor = MaterialTheme.colorScheme.scrim

    val depth: Dp = when (elevation) {
        PrismElevation.Control -> 1.dp
        PrismElevation.Floating -> 10.dp
        PrismElevation.Card -> 2.dp
        PrismElevation.None -> 0.dp
    }
    // 原生阴影的透明度由颜色的 alpha 决定；按亮暗/层级给一档适中值，既保留层次又不糊。
    // 标准卡现在默认不再落影（见 PrismCard.elevated）；Card 档仅给 Hero 主卡用，收敛到
    // 2dp + 亮 0.12 / 暗 0.38，比旧的 3dp/0.18/0.48 更精致、不糊成一圈灰。
    val alpha = when (elevation) {
        PrismElevation.Control -> if (dark) 0.40f else 0.14f
        PrismElevation.Floating -> if (dark) 0.60f else 0.24f
        PrismElevation.Card -> if (dark) 0.38f else 0.12f
        PrismElevation.None -> 0f
    }
    val tinted = shadowColor.copy(alpha = alpha.coerceIn(0f, 1f))

    return shadow(
        elevation = depth,
        shape = shape,
        clip = false,
        ambientColor = tinted,
        spotColor = tinted,
    )
}

/**
 * 内凹观感：沿形状内缘压一条极细低透明边，用于未选分段、内嵌容器等"陷进去"的位置。
 *
 * 旧实现用内阴影（软件位图 + 多层模糊），成本高且真机有硬边。这里改为轻量的
 * [drawWithCache]：内容画完后按 [shape] 轮廓描一条 1 物理像素的低透明边，只表达边界，
 * 不做模糊/位图。必须排在 background 之后调用。
 * [insetAlpha] 为空时按亮/暗自动取 [PrismShadow.InsetAlphaLight] / [PrismShadow.InsetAlphaDark]。
 */
@Composable
fun Modifier.prismInset(
    shape: Shape,
    insetAlpha: Float? = null,
): Modifier {
    val dark = LocalPrismDark.current
    val shadowColor = MaterialTheme.colorScheme.scrim
    val resolved = insetAlpha ?: if (dark) PrismShadow.InsetAlphaDark else PrismShadow.InsetAlphaLight
    val color = shadowColor.copy(alpha = resolved.coerceIn(0f, 1f))
    // 轮廓与线宽只随尺寸变化：drawWithCache 复用，避免每个重绘帧重建 Outline/Stroke。
    // 记住 drawWithCache modifier 元素本身，宿主重组时保持缓存节点；键覆盖形状/亮暗/颜色。
    val insetModifier = remember(shape, dark, color) {
        Modifier.drawWithCache {
            val stroke = Stroke(width = Dp.Hairline.toPx())
            val outline = shape.createOutline(size, layoutDirection, this)
            onDrawWithContent {
                drawContent()
                drawOutlineHairline(outline, color, stroke)
            }
        }
    }
    return then(insetModifier)
}

/** Outline 没有内置描边 API，这里按三种形态各画一次极细边。 */
private fun DrawScope.drawOutlineHairline(outline: Outline, color: Color, stroke: Stroke) {
    when (outline) {
        is Outline.Generic -> drawPath(outline.path, color = color, style = stroke)
        is Outline.Rounded -> {
            val r = outline.roundRect
            drawRoundRect(
                color = color,
                topLeft = Offset(r.left, r.top),
                size = Size(r.right - r.left, r.bottom - r.top),
                cornerRadius = r.topLeftCornerRadius,
                style = stroke,
            )
        }
        is Outline.Rectangle -> drawRect(
            color = color,
            topLeft = outline.rect.topLeft,
            size = outline.rect.size,
            style = stroke,
        )
    }
}
