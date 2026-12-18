package com.union.campus.ui.common

import androidx.annotation.RawRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.union.campus.ui.prism.rememberPrismMotion

/**
 * 轻量 Lottie 微动效封装（Tier 1 装饰素材）。
 *
 * 约定：
 * - 只用于**装饰性**插画（欢迎页、空态），调用方给 `contentDescription = null`，不进读屏导航；
 *   若确有语义，显式传 contentDescription 才会挂到 semantics。
 * - 遵守 [rememberPrismMotion] 的 `enabled`：系统/应用关闭动效时**不循环播放**，只停在首帧静止；
 *   开启时按 [iterations] 循环。
 * - 加载失败或素材为空时安全回退：只保留同尺寸的空容器，绝不 Crash、不改变布局节奏。
 * - 尺寸完全由调用方 `modifier` 决定（如 `Modifier.size(96.dp)`），内部按 Fit 缩放。
 */
@Composable
fun PrismLottie(
    @RawRes resId: Int,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    iterations: Int = LottieConstants.IterateForever,
    speed: Float = 1f,
) {
    val motion = rememberPrismMotion()
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(resId))
    // 关闭动效时不播放：isPlaying=false 让进度停在 0（首帧），不会循环。
    val playing = motion.enabled
    val progress by animateLottieCompositionAsState(
        composition = composition,
        iterations = iterations,
        isPlaying = playing,
        restartOnPlay = false,
        speed = speed,
    )
    val a11yModifier = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }
    Box(
        modifier = modifier.then(a11yModifier),
        contentAlignment = Alignment.Center,
    ) {
        val loaded = composition
        if (loaded != null) {
            LottieAnimation(
                composition = loaded,
                progress = { progress },
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
        }
        // composition 为 null（尚未就绪或加载失败）时保持空容器，尺寸不塌陷。
    }
}
