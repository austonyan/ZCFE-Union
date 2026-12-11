package com.union.campus.ui.prism

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription

/**
 * 顶栏刷新按钮：刷新进行中时，按钮内的刷新图标自己无限旋转。
 *
 * 不叠加第二层加载指示；减少动效时保持静态，忙碌状态改由语义承担：
 * 刷新中统一附带「正在刷新」状态描述和不确定进度，读屏不会只听到一个被禁用的按钮；
 * 刷新结束后随状态一起撤销，恢复成普通「刷新」动作。
 *
 * [contentDescription] 传稳定的动作标签（如「刷新成绩」），不要自己按 refreshing 改文案，
 * 否则忙碌状态会被读两遍。
 * 与 [PrismRefreshContainer] 共用 refreshing 时，本按钮是唯一的刷新进度出口，
 * 容器只提供下拉手势，不再叠加原生下拉指示器。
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
                animation = motion.tween(PrismMotion.RefreshRotation, LinearEasing),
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
        modifier = Modifier
            .graphicsLayer { rotationZ = angle }
            .then(if (refreshing) Modifier.refreshingSemantics() else Modifier),
        onClick = onClick,
        enabled = enabled && !refreshing,
    )
}

/** 忙碌语义：状态描述 + 不确定进度；关闭动效时这是唯一的「正在刷新」反馈。 */
private fun Modifier.refreshingSemantics(): Modifier = semantics {
    stateDescription = "正在刷新"
    progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
}
