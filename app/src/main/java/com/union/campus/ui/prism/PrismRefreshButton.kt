package com.union.campus.ui.prism

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * 顶栏刷新按钮：刷新进行中时，按钮内的刷新图标自己无限旋转。
 *
 * 不叠加第二层加载指示；减少动效时保持静态，仅以禁用态表示正在刷新。
 */
@Composable
fun PrismRefreshButton(
    refreshing: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    enabled: Boolean = true,
) {
    val motion = rememberPrismMotion()
    val angle = if (refreshing && motion.enabled) {
        val transition = rememberInfiniteTransition(label = "prism-refresh")
        val rotation by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
            ),
            label = "prism-refresh-rotation",
        )
        rotation
    } else {
        0f
    }

    PrismIconButton(
        icon = Icons.Rounded.Refresh,
        contentDescription = contentDescription,
        modifier = Modifier.graphicsLayer { rotationZ = angle },
        onClick = onClick,
        enabled = enabled && !refreshing,
    )
}
