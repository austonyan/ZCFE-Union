package com.union.campus.ui.prism

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon

/**
 * 圆角 token（对齐 FlClash prism_ui AppCorner）：
 * sm 8 / alert 34（对话框）/ sheet 38 / full 胶囊。
 *
 * 冻结登记：页面层以 [PrismShapeRole] 语义名为主要词汇，本组数值仅作地基内部兼容，
 * 不再新增引用；同一数值只在一处定义，Role 与 Corner 同值时以 Role 为准。
 */
object PrismCorner {
    const val Sm = 8f
    const val Alert = 34f
    const val Sheet = 38f
}

/** Semantic roles, independent of the legacy size aliases used by existing pages. */
object PrismShapeRole {
    const val Hero = 28f
    const val Card = 20f
    const val Field = 16f
    const val GroupOuter = 24f
    const val GroupInner = 6f
    const val SelectedControl = 16f
    const val PressedControl = 12f
}

/** 平滑度：iOS 视感 ≈ Figma 0.6；胶囊形用 0。 */
const val PrismSmoothing = 0.6f

/** 胶囊半径（内部）：任意不小于半高的大半径，[PrismShape] 内按 min(w,h)/2 钳制成真胶囊。 */
internal const val PrismPillRadius = 64f

/** 图标容器内角（内部）：40dp 容器配 12dp 内角（须小于外角，见指标卡注释）。 */
internal const val PrismIconBadgeRadius = 12f

/** 极细轨/把手圆角（内部）。 */
internal const val PrismHairlineRadius = 2f

/**
 * 连续圆角形状（RoundedSuperellipse 等价实现，基于 androidx.graphics-shapes，
 * 与 M3 Expressive / Flutter RoundedSuperellipseBorder 同源）。
 *
 * @param radius 圆角半径 dp（<=0 为直角；Float.MAX_VALUE 视作胶囊）
 * @param smoothing 0..1，0 为标准圆角，越大越"连续"
 * @param corners 四角半径（tl, tr, br, bl），为 null 时统一用 radius
 */
class PrismShape(
    private val radius: Float,
    private val smoothing: Float = PrismSmoothing,
    private val corners: FloatArray? = null,
) : Shape {

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return Outline.Rectangle(Rect(0f, 0f, w, h))
        val pillRadius = minOf(w, h) / 2f
        val isPill = radius >= pillRadius - 0.5f
        val perCorner = corners
        if (radius <= 0f && perCorner == null) return Outline.Rectangle(Rect(0f, 0f, w, h))

        val smoothingValue = if (isPill) 0f else smoothing
        val roundings: List<CornerRounding> = perCorner?.map {
            if (it <= 0f) CornerRounding.Unrounded else CornerRounding(it, smoothingValue)
        } ?: run {
            val r = radius.coerceAtMost(pillRadius)
            List(4) { CornerRounding(r, smoothingValue) }
        }
        val vertices = floatArrayOf(0f, 0f, w, 0f, w, h, 0f, h)
        return try {
            val polygon = RoundedPolygon(
                vertices = vertices,
                rounding = roundings.first(),
                perVertexRounding = roundings,
                centerX = w / 2f,
                centerY = h / 2f,
            )
            Outline.Generic(polygon.toComposePath(w, h))
        } catch (_: Exception) {
            // 退化：极小尺寸下多边形构建失败时回退直角
            Outline.Rectangle(Rect(0f, 0f, w, h))
        }
    }
}

private fun RoundedPolygon.toComposePath(w: Float, h: Float): Path {
    val path = Path()
    val cubics = cubics
    if (cubics.isEmpty()) return path
    path.moveTo(cubics.first().anchor0X, cubics.first().anchor0Y)
    for (c in cubics) {
        path.cubicTo(
            c.control0X, c.control0Y,
            c.control1X, c.control1Y,
            c.anchor1X, c.anchor1Y,
        )
    }
    path.close()
    return path
}

/**
 * 逐角形状（像素）：四角半径依次为左上、右上、右下、左下，0 为直角。
 * 底层工厂；像素入参，供已按 density 折算的调用方复用同一拼角逻辑。
 */
fun prismCornersShapePx(
    topLeftPx: Float,
    topRightPx: Float,
    bottomRightPx: Float,
    bottomLeftPx: Float,
    smoothing: Float = PrismSmoothing,
): PrismShape = PrismShape(
    radius = 0f,
    smoothing = smoothing,
    corners = floatArrayOf(topLeftPx, topRightPx, bottomRightPx, bottomLeftPx),
)

/**
 * 分段连接角（像素）：纵向排列时首段顶边、末段底边为外角，
 * 横向排列时首段左缘、末段右缘为外角，其余角为内角；单段时四角皆为外角。
 */
fun prismSegmentCornersPx(
    outerPx: Float,
    innerPx: Float,
    first: Boolean,
    last: Boolean,
    vertical: Boolean,
    smoothing: Float = PrismSmoothing,
): PrismShape = prismCornersShapePx(
    topLeftPx = if (first) outerPx else innerPx,
    topRightPx = if (if (vertical) first else last) outerPx else innerPx,
    bottomRightPx = if (last) outerPx else innerPx,
    bottomLeftPx = if (if (vertical) last else first) outerPx else innerPx,
    smoothing = smoothing,
)

/**
 * 连接式分组形状（dp）：首行顶角、末行底角为外角，其余为内角。
 * 与 [prismShape] 同风格：按 density 折算并 remember，密度变化时重建。
 */
@Composable
fun prismConnectedShape(
    first: Boolean,
    last: Boolean,
    outerDp: Float = PrismShapeRole.GroupOuter,
    innerDp: Float = PrismShapeRole.GroupInner,
    smoothing: Float = PrismSmoothing,
): PrismShape {
    val density = LocalDensity.current.density
    return remember(first, last, outerDp, innerDp, smoothing, density) {
        val outerPx = outerDp * density
        val innerPx = innerDp * density
        prismCornersShapePx(
            topLeftPx = if (first) outerPx else innerPx,
            topRightPx = if (first) outerPx else innerPx,
            bottomRightPx = if (last) outerPx else innerPx,
            bottomLeftPx = if (last) outerPx else innerPx,
            smoothing = smoothing,
        )
    }
}

// 常用均匀形状统一走 PrismTokens.prismShape(dp)；逐角/分段/连接角工厂收口于本文件，
// 不再另立第二套工厂。
