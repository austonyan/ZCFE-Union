package com.union.campus.ui.prism

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/**
 * Mesh 渐变令牌（Tier 1 Prism 材质核心）。
 *
 * 用于 Hero / 欢迎页 / 空态 / 指标卡 / 页头这类"要一层气韵而不是一张实色"的地方。
 * 顶点色取 `MaterialTheme.colorScheme` 的低透明度派生色，叠在页面/卡片底色上只做氛围。
 */
object PrismMesh {
    const val DefaultRows = 2
    const val DefaultColumns = 2

    /** 默认低透明度：只做氛围，不抢前景文字与图标的对比度。 */
    const val DefaultAlpha = 0.22f

    /** 大面积 surface（Hero/页头/欢迎页）再压一档，避免长文区被颜色干扰。 */
    const val SurfaceAlpha = 0.16f

    /** 彩色容器承载普通文字时，限制两层渐变合成后的亮度变化。 */
    const val TextContainerAlpha = 0.06f
}

/**
 * 从当前配色派生的网格顶点色：主色 / 第三色 / 次色 + 三个容器色循环取，
 * 全部压到 [alpha]，保证任意预设、亮暗都能得到低饱和的氛围色。
 */
@Composable
fun prismMeshColors(count: Int, alpha: Float = PrismMesh.DefaultAlpha): List<Color> {
    val scheme = MaterialTheme.colorScheme
    // 顶点色列表是纯派生值：按配色方案 / 数量 / alpha 缓存，避免调用方（默认参数）每次重组
    // 都重新分配一份 List<Color>；remember 的相等键保证主题切换时正确重建。
    return remember(scheme, count, alpha) {
        prismMeshColorList(
            seeds = listOf(
                scheme.primary,
                scheme.tertiary,
                scheme.secondary,
                scheme.primaryContainer,
                scheme.secondaryContainer,
                scheme.tertiaryContainer,
            ),
            count = count,
            alpha = alpha,
        )
    }
}

/**
 * 纯函数：把 [seeds] 循环取色、压到 [alpha]，得到 [count] 个顶点色。
 *
 * 抽出来便于 JVM 单测覆盖取模循环 / 数量下限 / 空种子边界，而无需构建 Composition。
 * [count] ≤ 0 时至少产出 1 个色；[seeds] 为空时返回空列表。
 */
internal fun prismMeshColorList(seeds: List<Color>, count: Int, alpha: Float): List<Color> {
    if (seeds.isEmpty()) return emptyList()
    return List(count.coerceAtLeast(1)) { seeds[it % seeds.size].withAlpha(alpha) }
}

/**
 * 轻量渐变 Painter：用缓存的 LinearGradient（+ 一层 RadialGradient 高光）按 size 生成
 * 一次 shader，onDraw 只做两次 drawRect。
 *
 * 旧实现用网格渐变 Painter（双三次插值顶点色，draw 期 CPU 细分），
 * Android 端每次 draw 都 CPU 细分成 drawVertices，滚动/大卡片很重。这里改为纯 paint 填充，
 * 顶点色仍来自 [prismMeshColors]，氛围与亮度接近，但绘制成本几乎为零。
 */
private class PrismGradientPainter(
    colors: List<Color>,
) : Painter() {
    // 顶点色与 ARGB 在构造期定死（颜色随 remember 键变化才重建）：
    // 绘制期不再复制/映射颜色列表，只按 size 建一次 shader。
    private val palette: List<Color> = colors.ifEmpty { listOf(Color.Transparent) }
    private val argb: IntArray = palette.map { it.toArgb() }.toIntArray()

    private var cachedSize: Size = Size.Unspecified
    private var linear: android.graphics.Shader? = null
    private var radial: android.graphics.Shader? = null
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)

    override val intrinsicSize: Size get() = Size.Unspecified

    override fun DrawScope.onDraw() {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return
        if (cachedSize != size || linear == null) {
            // 对角线性渐变：多顶点色自然过渡成一层柔和的斜向气韵。
            linear = android.graphics.LinearGradient(
                0f, 0f, w, h,
                argb, null,
                android.graphics.Shader.TileMode.CLAMP,
            )
            // 可选一层径向高光：中心偏左上，第一色渐隐到透明，避免整块发平。
            // 透明度减半叠在斜向渐变上，避免两层 alpha 叠加把氛围染得过重。
            val center = palette.first()
            radial = android.graphics.RadialGradient(
                w * 0.30f, h * 0.08f, maxOf(w, h),
                center.copy(alpha = center.alpha * 0.5f).toArgb(),
                android.graphics.Color.TRANSPARENT,
                android.graphics.Shader.TileMode.CLAMP,
            )
            cachedSize = size
        }
        val canvas = drawContext.canvas.nativeCanvas
        paint.shader = linear
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = radial
        canvas.drawRect(0f, 0f, w, h, paint)
    }
}

/**
 * 记住一个轻量渐变 [Painter]。保留原有 [rows] / [columns] / [alpha] / [colors] 参数
 * 以兼容既有调用方；实际绘制的顶点色仍由 [colors] 决定，绘制期只做 paint 填充。
 */
@Composable
fun rememberPrismMeshPainter(
    rows: Int = PrismMesh.DefaultRows,
    columns: Int = PrismMesh.DefaultColumns,
    alpha: Float = PrismMesh.DefaultAlpha,
    colors: List<Color> = prismMeshColors(rows * columns, alpha),
): Painter {
    return remember(rows, columns, alpha, colors) {
        PrismGradientPainter(colors)
    }
}

/**
 * Modifier 版 Mesh 背景：只把 **mesh 本身** 裁到 [shape]（[drawWithCache] 缓存的路径，
 * 仅对绘制做 clipPath），不裁剪子树——否则会给子树加裁剪层，把子卡片阴影裁掉。
 * 可选 [containerColor] 打底也在这里绘制。供已有容器就地加一层 Mesh，不必换组件。
 */
@Composable
fun Modifier.prismMeshBackground(
    painter: Painter,
    shape: Shape = RectangleShape,
    containerColor: Color = Color.Unspecified,
): Modifier {
    // 记住 drawWithCache modifier 元素本身：宿主重组（如 Hero 每秒 tick）不再使
    // CacheDrawModifierNode 失效，从而复用已构建的 shapePath；键覆盖 painter/shape/底色。
    val meshModifier = remember(painter, shape, containerColor) {
        Modifier.drawWithCache {
            val shapePath = buildShapePath(shape, size, layoutDirection, this)
            val hasContainer = containerColor != Color.Unspecified
            onDrawBehind {
                if (hasContainer) drawPath(shapePath, containerColor)
                clipPath(shapePath) {
                    with(painter) { draw(size) }
                }
            }
        }
    }
    return then(meshModifier)
}

/** 把任意 [Shape] 的 Outline 折成 [Path]，供 clipPath / drawPath 复用。 */
private fun buildShapePath(
    shape: Shape,
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
): Path {
    val outline = shape.createOutline(size, layoutDirection, density)
    return when (outline) {
        is Outline.Generic -> outline.path
        is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
        is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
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
