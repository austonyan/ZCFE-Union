package com.union.campus.ui.prism

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** 扫光带宽度与整程位移（px）：与改造前的观感一致——600px 渐变带扫过 1200px。 */
private const val ShimmerBandPx = 600f
private const val ShimmerTravelPx = 1200f

/**
 * 列表级共享的扫光进度。
 *
 * null 表示没有列表容器提供（单独使用一个骨架），块内再自建一条进度；
 * 有列表时整组骨架共用同一条 InfiniteTransition，不再每块各建一条。
 */
private val LocalPrismShimmerProgress = compositionLocalOf<State<Float>?> { null }

/**
 * 取扫光进度：关闭动效时固定在中点（退化为静态灰块）；列表里复用共享进度；
 * 单独使用时才自建。进度本身只在绘制期读取，不进入组合。
 */
@Composable
private fun rememberShimmerProgress(motion: PrismMotionConfig): State<Float> {
    val shared = LocalPrismShimmerProgress.current
    // 无限驱动关闭时不创建；绘制侧另保留静态灰块分支，进度仍只在绘制期读取。
    if (!motion.enabled) return remember { mutableFloatStateOf(0.5f) }
    if (shared != null) return shared
    val transition = rememberInfiniteTransition(label = "prism-skeleton")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = motion.tween(PrismMotion.Shimmer, LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "prism-shimmer",
    )
}

/** 轻量骨架块：默认 1500ms 线性扫光，系统关闭动画时退化为静态灰块。 */
@Composable
fun PrismSkeleton(
    modifier: Modifier = Modifier,
    corner: Float = PrismCorner.Sm,
) {
    val density = LocalDensity.current
    val shape = remember(density.density, corner) { PrismShape(corner * density.density) }
    val motion = rememberPrismMotion()
    val shimmer = rememberShimmerProgress(motion)
    val base = MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.Skeleton)
    val highlight = MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.SkeletonHighlight)
    Box(
        modifier
            .clip(shape)
            // 绘制资源（配色与渐变画刷）在 drawWithCache 里只建一次；
            // 每帧变化只走到 onDrawBehind 里读进度 + 平移，不重组、不新建 Brush。
            .drawWithCache {
                if (!motion.enabled) {
                    onDrawBehind { drawRect(base) }
                } else {
                    // 画刷几何固定在「进度 0」处，逐帧只把画布平移到当前进度。
                    val brush = Brush.linearGradient(
                        colors = listOf(base, highlight, base),
                        start = Offset(-ShimmerBandPx, 0f),
                        end = Offset(0f, 0f),
                    )
                    onDrawBehind {
                        val dx = shimmer.value * ShimmerTravelPx
                        translate(left = dx) {
                            // 反向补偿平移，让被绘制的矩形仍然铺满整块。
                            drawRect(brush, topLeft = Offset(-dx, 0f), size = size)
                        }
                    }
                }
            }
    )
}

/**
 * 页面级骨架：按真实页面形状排（主卡 → 双列指标 → 列表行）。
 *
 * 统一的大方块会让加载态看起来"卡住了"；骨架的形状越接近内容，
 * 加载完成时布局越不跳。
 *
 * 横向边距由调用方负责（页面列表的 contentPadding 或外层 Column 的 padding）；
 * 组件本身不加横向边距，否则会和列表边距叠加、骨架比内容窄一圈。独立使用且
 * 需要页边距时，由调用方补 [PrismSpace.Page]。
 */
@Composable
fun PrismSkeletonList(
    modifier: Modifier = Modifier,
    rows: Int = 4,
    showHero: Boolean = true,
    showMetricRow: Boolean = true,
) {
    // 整组骨架共用一条扫光进度：默认七块不再各自建 InfiniteTransition、各自逐帧重组。
    val motion = rememberPrismMotion()
    val shimmer = rememberShimmerProgress(motion)
    CompositionLocalProvider(LocalPrismShimmerProgress provides shimmer) {
        // 横向边距由调用方负责（页面列表的 contentPadding 或外层 Column），
        // 组件不再自带 16dp，避免与列表边距叠加成 32dp、骨架比内容窄一圈。
        Column(
            modifier = modifier
                .fillMaxWidth()
                // 骨架是加载态：暴露不确定进度，读屏不会把加载误当成空页面。
                .semantics(mergeDescendants = true) {
                    progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                },
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (showHero) {
                PrismSkeleton(
                    modifier = Modifier.fillMaxWidth().height(132.dp),
                    corner = PrismShapeRole.Hero,
                )
            }
            if (showMetricRow) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PrismSkeleton(
                        modifier = Modifier.weight(1f).height(96.dp),
                        corner = PrismShapeRole.Card,
                    )
                    PrismSkeleton(
                        modifier = Modifier.weight(1f).height(96.dp),
                        corner = PrismShapeRole.Card,
                    )
                }
            }
            repeat(rows.coerceAtLeast(1)) {
                PrismSkeleton(
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    corner = PrismShapeRole.Card,
                )
            }
        }
    }
}
