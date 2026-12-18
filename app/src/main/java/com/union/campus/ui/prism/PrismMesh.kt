package com.union.campus.ui.prism

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.MeshGradientPainter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter

/**
 * Mesh 渐变令牌（Tier 1 Prism 材质核心）。
 *
 * 用于 Hero / 欢迎页 / 空态 / 指标卡 / 页头这类"要一层气韵而不是一张实色"的地方。
 * 网格默认 2×2（4 个顶点），需要更柔的过渡用 3×3（9 个顶点）；顶点色取
 * `MaterialTheme.colorScheme` 的低透明度派生色，叠在页面/卡片底色上只做氛围。
 */
object PrismMesh {
    const val DefaultRows = 2
    const val DefaultColumns = 2

    /** 默认低透明度：只做氛围，不抢前景文字与图标的对比度。 */
    const val DefaultAlpha = 0.22f

    /** 大面积 surface（Hero/页头/欢迎页）再压一档，避免长文区被颜色干扰。 */
    const val SurfaceAlpha = 0.16f
}

/**
 * 从当前配色派生的网格顶点色：主色 / 第三色 / 次色 + 三个容器色循环取，
 * 全部压到 [alpha]，保证任意预设、亮暗都能得到低饱和的氛围色。
 */
@Composable
fun prismMeshColors(count: Int, alpha: Float = PrismMesh.DefaultAlpha): List<Color> {
    val scheme = MaterialTheme.colorScheme
    val seeds = listOf(
        scheme.primary,
        scheme.tertiary,
        scheme.secondary,
        scheme.primaryContainer,
        scheme.secondaryContainer,
        scheme.tertiaryContainer,
    )
    return List(count.coerceAtLeast(1)) { seeds[it % seeds.size].withAlpha(alpha) }
}

/**
 * 记住一个 [MeshGradientPainter]：2×2 / 3×3 顶点，`hasBicubicColor = true` 让顶点间
 * 双三次插值过渡更顺。顶点 block 由 painter 在**绘制期**求值（onDraw 内读取颜色），
 * 因此主题切换只重建 painter，绘制阶段再取色，不会每帧重建。
 */
@Composable
fun rememberPrismMeshPainter(
    rows: Int = PrismMesh.DefaultRows,
    columns: Int = PrismMesh.DefaultColumns,
    alpha: Float = PrismMesh.DefaultAlpha,
    colors: List<Color> = prismMeshColors(rows * columns, alpha),
): Painter {
    val r = rows.coerceAtLeast(2)
    val c = columns.coerceAtLeast(2)
    return remember(r, c, colors) {
        val maxRow = (r - 1).coerceAtLeast(1)
        val maxCol = (c - 1).coerceAtLeast(1)
        MeshGradientPainter(rows = r, columns = c, hasBicubicColor = true) {
            for (row in 0 until r) {
                for (col in 0 until c) {
                    setVertex(
                        row = row,
                        column = col,
                        position = Offset(
                            x = col / maxCol.toFloat(),
                            y = row / maxRow.toFloat(),
                        ),
                        color = colors[(row * c + col) % colors.size],
                    )
                }
            }
        }
    }
}

/**
 * Modifier 版 Mesh 背景：先裁到 [shape]（可选实色 [containerColor] 打底），
 * 再在绘制期把 painter 铺满当前节点尺寸。供已有容器就地加一层 Mesh，不必换组件。
 */
fun Modifier.prismMeshBackground(
    painter: Painter,
    shape: Shape = RectangleShape,
    containerColor: Color = Color.Unspecified,
): Modifier {
    var chain = this.clip(shape)
    if (containerColor != Color.Unspecified) {
        chain = chain.background(containerColor)
    }
    return chain.drawBehind {
        with(painter) { draw(size) }
    }
}

/**
 * Mesh 背景容器：把一个 Box 变成带 Mesh 氛围的底，内容叠在上层。
 * 适合空态、欢迎页插画底、Hero 局部装饰。
 */
@Composable
fun PrismMeshBackground(
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape,
    rows: Int = PrismMesh.DefaultRows,
    columns: Int = PrismMesh.DefaultColumns,
    alpha: Float = PrismMesh.DefaultAlpha,
    containerColor: Color = Color.Unspecified,
    colors: List<Color> = prismMeshColors(rows * columns, alpha),
    content: @Composable BoxScope.() -> Unit = {},
) {
    val painter = rememberPrismMeshPainter(rows = rows, columns = columns, alpha = alpha, colors = colors)
    Box(
        modifier = modifier.prismMeshBackground(
            painter = painter,
            shape = shape,
            containerColor = containerColor,
        ),
        content = content,
    )
}

/**
 * Mesh surface：实色底 + Mesh 氛围 + 纵向内容，供 Hero 卡 / 页头 / 欢迎页整块使用。
 * [containerColor] 传卡面色（如 `surfaceColorOf(SurfaceLevel.Card)`），Mesh 叠在其上。
 */
@Composable
fun PrismMeshSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape,
    rows: Int = PrismMesh.DefaultRows,
    columns: Int = PrismMesh.DefaultColumns,
    alpha: Float = PrismMesh.SurfaceAlpha,
    containerColor: Color = Color.Unspecified,
    colors: List<Color> = prismMeshColors(rows * columns, alpha),
    content: @Composable ColumnScope.() -> Unit,
) {
    val painter = rememberPrismMeshPainter(rows = rows, columns = columns, alpha = alpha, colors = colors)
    Column(
        modifier = modifier.prismMeshBackground(
            painter = painter,
            shape = shape,
            containerColor = containerColor,
        ),
        content = content,
    )
}
