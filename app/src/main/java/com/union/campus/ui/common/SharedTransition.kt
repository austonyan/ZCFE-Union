package com.union.campus.ui.common

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SharedTransitionScope.ResizeMode
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import com.union.campus.ui.prism.PrismMotion
import com.union.campus.ui.prism.rememberPrismMotion

/**
 * 共享元素（Round 3）跨路由转场的两个作用域。
 *
 * 只在两条真实路由上用：成绩行 → 成绩详情、通知行 → 通知详情。
 * 课程详情仍是 Dialog 窗口，不做跨窗口共享（见计划说明）。
 *
 * 为什么用 CompositionLocal 而不是把 [SharedTransitionScope] 一路传参：
 * 列表行在若干层页面内部，逐层透传会把共享动画的管道扩散到无关组件。
 * 根部 [SharedTransitionLayout] 一次提供，行/详情就近取用即可。
 *
 * 两个 local 均可为 null（预览、测试、独立渲染或尚未装布局时），
 * 此时 [prismSharedBounds] 原样返回 Modifier，退化为纯静态布局，绝不影响可读性。
 */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope: ProvidableCompositionLocal<SharedTransitionScope?> =
    compositionLocalOf { null }

/** 当前路由的 [AnimatedVisibilityScope]（导航 composable 的 AnimatedContentScope）。 */
val LocalSharedVisibilityScope: ProvidableCompositionLocal<AnimatedVisibilityScope?> =
    compositionLocalOf { null }

/**
 * 在共享元素的两端套同一 key，做 `sharedBounds` 边界转场。
 *
 * 用 `sharedBounds`（而非 `sharedElement`）：两端是两种不同的排版（列表行 vs 详情 Hero），
 * 需要的是「边界的平滑生长 + 内容交叉淡入淡出」，而不是把同一段元素硬缩放、拉糊文字。
 * [ResizeMode.RemeasureToBounds] 让内容按当前动画尺寸重新测量，避免 `ScaleToBounds`
 * 把文字整体拉伸导致的模糊/错位；转场本身以短淡入淡出承接，读屏与命中区域不变。
 *
 * 降级策略（任一满足即原样返回，即退化为静态布局）：
 *  - 系统关闭动效（`rememberPrismMotion().enabled == false`，含无障碍减少动效）；
 *  - 没有根部 [SharedTransitionLayout]（[LocalSharedTransitionScope] 为 null）；
 *  - 没有当前路由的可见性作用域（[LocalSharedVisibilityScope] 为 null）。
 *
 * @param key 两端必须完全一致的稳定标识（同一个数据对象派生，避免列表复用串 key）。
 */
/**
 * 默认进入/退出过渡提到顶层常量：`prismSharedBounds` 默认参数此前每次调用都会新建
 * `fadeIn`/`fadeOut` 过渡对象（成绩列表每行每次重组都调一次），这里复用同一份，避免逐行分配。
 */
private val PrismSharedEnter: EnterTransition = fadeIn(animationSpec = tween(PrismMotion.Quick))
private val PrismSharedExit: ExitTransition = fadeOut(animationSpec = tween(PrismMotion.Instant))

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.prismSharedBounds(
    key: Any,
    enter: EnterTransition = PrismSharedEnter,
    exit: ExitTransition = PrismSharedExit,
    resizeMode: ResizeMode = ResizeMode.RemeasureToBounds,
): Modifier {
    if (!rememberPrismMotion().enabled) return this
    val sharedScope = LocalSharedTransitionScope.current ?: return this
    val visibilityScope = LocalSharedVisibilityScope.current ?: return this
    return with(sharedScope) {
        this@prismSharedBounds.sharedBounds(
            sharedContentState = rememberSharedContentState(key = key),
            animatedVisibilityScope = visibilityScope,
            enter = enter,
            exit = exit,
            resizeMode = resizeMode,
        )
    }
}
