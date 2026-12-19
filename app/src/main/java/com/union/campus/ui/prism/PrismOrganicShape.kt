package com.union.campus.ui.prism

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toPath
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon

/**
 * 有机形状（Tier 1 Prism 材质核心）。
 *
 * 只在少量"点缀位"使用（空态图标底 / Dock 选中指示器 / Hero 徽标），
 * 不替换全站卡片的 [PrismShape] 连续圆角，避免整站质感漂移。
 * 形状取自 Material3 1.5 的 [MaterialShapes]，形变来自 graphics-shapes 的 [Morph]。
 */

/** 记住一个 MaterialShapes 有机形状（静态）。 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun rememberPrismOrganicShape(
    polygon: RoundedPolygon = MaterialShapes.Cookie6Sided,
    startAngle: Int = 0,
): Shape {
    // material3 1.5 的 RoundedPolygon.toShape() 是 @Composable（内部已按 polygon/startAngle 经
    // Composer.rememberedValue 记忆化），无法放进普通 remember 的惰性计算块里调用。这里先在组合期
    // 取到（几何等价）Shape，再用 remember 以同一组 key 固定实例，做到真正的「记住」：
    // 相同 polygon/startAngle 反复重组时向外总是同一个 Shape 实例，只有 key 变化才更新。
    val shape = polygon.toShape(startAngle = startAngle)
    return remember(polygon, startAngle) { shape }
}

/**
 * 形变形状：在 [start] 与 [end] 两个 RoundedPolygon 之间按 [progress]（0..1）插值。
 *
 * [progress] 由调用方用 `animateFloatAsState` 驱动，并须按 `rememberPrismMotion().enabled`
 * 决定是否动画（关闭动效传固定值即可）。路径在布局期按当前尺寸缩放并居中，
 * 与 Material3 `RoundedPolygon.toShape()` 的缩放/对齐规则一致。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
class PrismMorphShape internal constructor(
    private val morph: Morph,
    private val progress: Float,
    private val startAngle: Int,
) : Shape {
    private var workPath: Path? = null
    private var lastSize: Size = Size.Unspecified

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        if (size.width <= 0f || size.height <= 0f) {
            return Outline.Rectangle(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
        }
        val path: Path
        if (size != lastSize || workPath == null) {
            lastSize = size
            path = Path()
            workPath = path
        } else {
            path = workPath!!
            path.rewind()
        }
        morph.toPath(progress = progress, path = path, startAngle = startAngle)
        val scaleMatrix = Matrix().apply { scale(x = size.width, y = size.height) }
        path.transform(scaleMatrix)
        path.translate(size.center - path.getBounds().center)
        return Outline.Generic(path)
    }
}

/** 记住一个形变形状；[progress] 变化时重建 Shape，下一帧布局即按新路径绘制。 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun rememberPrismMorphShape(
    start: RoundedPolygon,
    end: RoundedPolygon,
    progress: Float,
    startAngle: Int = 0,
): Shape {
    // Morph 只在两端多边形变化时重建；progress 逐帧变化只换轻量 Shape 包装，
    // 不再每帧重新插值构建 Morph（此前 progress 也是 key，整段形变动画每帧建一次 Morph）。
    val morph = remember(start, end) { Morph(start, end) }
    return remember(morph, progress, startAngle) { PrismMorphShape(morph, progress, startAngle) }
}
