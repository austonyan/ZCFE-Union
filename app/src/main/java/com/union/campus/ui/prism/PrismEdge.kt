package com.union.campus.ui.prism

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp

/**
 * 卡片边缘：1 物理像素的渐变高光描边（左上亮、右下淡）。
 *
 * 纯 tonal 层级在浅色下只有约 1.2:1 的明度差，没有边界时卡片会"糊"在页面上；
 * 深色下卡片比页面亮，需要一条顶边高光来模拟受光，否则整块发平。
 *
 * 升级点：由单色 hairline 改为沿对角线（左上→右下）由亮到淡的 1px 描边。
 * 左上角受光偏亮、右下角渐隐，形成轻微倒角/材质感；亮暗两端都从 colorScheme 取色，
 * 动态取色与暗色预设都能参与。
 *
 * @param shape 与卡片相同的连续圆角，描边沿轮廓绘制
 * @param dark 深色主题走更亮的顶缘高光，浅色主题走白→outlineVariant 的柔和压边
 */
@Composable
fun Modifier.prismEdge(shape: Shape, dark: Boolean = LocalPrismDark.current): Modifier {
    // 亮端固定取白（受光面），暗端取配色方案的 outline（深色）/ outlineVariant（浅色），
    // 保证预设在任意色相下都保持"左上亮、右下淡"的方向感。
    val bright = Color.White
    val faint = if (dark) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant
    val brightAlpha = if (dark) 0.30f else 0.55f
    val faintAlpha = if (dark) 0.12f else PrismAlpha.BorderStrong
    // Outline / 渐变 Brush / Stroke 都是只随尺寸与主题变化的纯几何。放进 drawWithCache：
    // 尺寸与主题不变时（滚动、拖动、按压缩放等每帧重绘）复用同一份，只在真正变化时重建。
    // 此前在 drawWithContent 里每帧 createOutline + 新建渐变 Shader，是卡片边缘的绘制热点。
    // drawWithCache 的 modifier 元素本身也记住：宿主重组时若重建 lambda，CacheDrawModifierNode
    // 会失效并在下一次绘制重建 Outline/Brush；键覆盖形状与全部颜色/alpha，主题或深色切换会更新。
    val edgeModifier = remember(shape, dark, bright, faint, brightAlpha, faintAlpha) {
        Modifier.drawWithCache {
            val stroke = Stroke(width = Dp.Hairline.toPx())
            val brush = Brush.linearGradient(
                colors = listOf(bright.withAlpha(brightAlpha), faint.withAlpha(faintAlpha)),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            )
            val outline = shape.createOutline(size, layoutDirection, this)
            onDrawWithContent {
                drawContent()
                drawOutlineStroke(outline, brush, stroke)
            }
        }
    }
    // 仅记住绘制元素，保留调用方链接在当前 Modifier 上的其余节点（尺寸/布局等）。
    return then(edgeModifier)
}

/** Outline 没有内置的描边 API，这里按三种形态各画一次（渐变版本）。 */
private fun DrawScope.drawOutlineStroke(outline: Outline, brush: Brush, stroke: Stroke) {
    when (outline) {
        is Outline.Generic -> drawPath(outline.path, brush = brush, style = stroke)
        is Outline.Rounded -> {
            val r = outline.roundRect
            drawRoundRect(
                brush = brush,
                topLeft = Offset(r.left, r.top),
                size = Size(r.right - r.left, r.bottom - r.top),
                cornerRadius = r.topLeftCornerRadius,
                style = stroke,
            )
        }
        is Outline.Rectangle -> drawRect(
            brush = brush,
            topLeft = outline.rect.topLeft,
            size = outline.rect.size,
            style = stroke,
        )
    }
}
