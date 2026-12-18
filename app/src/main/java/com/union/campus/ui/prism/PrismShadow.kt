package com.union.campus.ui.prism

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.innerShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

/**
 * 阴影档位：None 明确不加；Card 为主卡/标准卡；Control 为按钮/分段等小控制件；
 * Floating 为 Dock / Sheet / Dialog 等浮层（落影更大更重）。
 */
enum class PrismElevation { None, Card, Control, Floating }

/**
 * 统一材质阴影：官方 [Modifier.dropShadow] 画两层落影（环境影 + 贴地影），
 * 暗色再叠一层 [Modifier.innerShadow] 顶边高光。
 *
 * 约定：必须排在 Surface / background 之前，dropShadow 才有可被遮挡的内容；
 * innerShadow 会画在内容（背景）之上，因此顶边高光落在卡片表面而不是被背景盖住。
 * 参数全部静态（半径/偏移不随帧变化），仅"是否深色"决定 alpha，自然遵守减少动效。
 *
 * 注：官方 ShadowScope 的 radius/spread 为像素 Float、offset 为像素 Offset，
 * 这里统一从 Dp 令牌按当前 density 换算成像素。
 */
@Composable
fun Modifier.prismShadow(
    shape: Shape,
    elevation: PrismElevation = PrismElevation.Card,
): Modifier {
    if (elevation == PrismElevation.None) return this
    val dark = LocalPrismDark.current
    // M3 ColorScheme 没有独立 shadow 位，scrim 即标准投影黑（各预设一致）。
    val shadowColor = MaterialTheme.colorScheme.scrim

    val ambientRadius = when (elevation) {
        PrismElevation.Control -> PrismShadow.ControlAmbientRadius
        PrismElevation.Floating -> PrismShadow.FloatingAmbientRadius
        else -> PrismShadow.AmbientRadius
    }
    val ambientOffsetY = when (elevation) {
        PrismElevation.Control -> PrismShadow.ControlAmbientOffsetY
        PrismElevation.Floating -> PrismShadow.FloatingAmbientOffsetY
        else -> PrismShadow.AmbientOffsetY
    }
    val ambientAlpha = (
        if (dark) PrismShadow.AmbientAlphaDark else PrismShadow.AmbientAlphaLight
        ) + if (elevation == PrismElevation.Floating) {
        if (dark) PrismShadow.FloatingExtraAlphaDark else PrismShadow.FloatingExtraAlphaLight
    } else {
        0f
    }

    val groundedRadius = if (elevation == PrismElevation.Control) {
        PrismShadow.ControlGroundedRadius
    } else {
        PrismShadow.GroundedRadius
    }
    val groundedOffsetY = if (elevation == PrismElevation.Control) {
        PrismShadow.ControlGroundedOffsetY
    } else {
        PrismShadow.GroundedOffsetY
    }
    val groundedAlpha = if (dark) PrismShadow.GroundedAlphaDark else PrismShadow.GroundedAlphaLight
    val highlightAlpha = if (dark) PrismShadow.EdgeHighlightAlphaDark else PrismShadow.EdgeHighlightAlphaLight

    val withShadows = this
        .dropShadow(shape) {
            radius = ambientRadius.toPx()
            spread = PrismShadow.AmbientSpread.toPx()
            offset = Offset(0f, ambientOffsetY.toPx())
            color = shadowColor
            alpha = ambientAlpha.coerceIn(0f, 1f)
        }
        .dropShadow(shape) {
            radius = groundedRadius.toPx()
            spread = PrismShadow.GroundedSpread.toPx()
            offset = Offset(0f, groundedOffsetY.toPx())
            color = shadowColor
            alpha = groundedAlpha.coerceIn(0f, 1f)
        }
    // 顶边高光：亮色用纯白细边给彩色容器的受光感，暗色用半透明白提亮顶缘。
    return withShadows.innerShadow(shape) {
        radius = PrismShadow.EdgeHighlightRadius.toPx()
        spread = PrismShadow.EdgeHighlightSpread.toPx()
        offset = Offset(0f, PrismShadow.EdgeHighlightOffsetY.toPx())
        color = Color.White
        alpha = highlightAlpha.coerceIn(0f, 1f)
    }
}

/**
 * 内凹阴影：沿形状内缘压一圈深色，用于未选分段、内嵌容器等"陷进去"的位置。
 *
 * 必须排在 background 之后调用（内阴影画在内容之上才可见）。
 * [alpha] 为空时按亮/暗自动取 [PrismShadow.InsetAlphaLight] / [PrismShadow.InsetAlphaDark]。
 */
@Composable
fun Modifier.prismInset(
    shape: Shape,
    insetAlpha: Float? = null,
): Modifier {
    val dark = LocalPrismDark.current
    val shadowColor = MaterialTheme.colorScheme.scrim
    val resolved = insetAlpha ?: if (dark) PrismShadow.InsetAlphaDark else PrismShadow.InsetAlphaLight
    return innerShadow(shape) {
        radius = PrismShadow.InsetRadius.toPx()
        spread = PrismShadow.InsetSpread.toPx()
        offset = Offset(0f, PrismShadow.InsetOffsetY.toPx())
        color = shadowColor
        alpha = resolved.coerceIn(0f, 1f)
    }
}
