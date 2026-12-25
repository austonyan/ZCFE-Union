package com.union.campus.ui.prism

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.composables.icons.lucide.Hourglass
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RefreshCw

/**
 * 独立或固定顶栏按钮默认承担进度，减少动效时改用沙漏。滚动页头指定 PullIndicator，
 * 由容器承担进度，按钮只禁用。始终传入稳定的 [contentDescription]（如「刷新成绩」）。
 */
@Composable
fun PrismRefreshButton(
    refreshing: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    enabled: Boolean = true,
    feedbackMode: RefreshFeedbackMode = RefreshFeedbackMode.Toolbar,
) {
    val motion = rememberPrismMotion()
    val showProgress = refreshing && feedbackMode == RefreshFeedbackMode.Toolbar
    val angle = if (showProgress && motion.enabled) {
        val transition = rememberInfiniteTransition(label = "prism-refresh")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = motion.refreshRotationSpec,
            label = "prism-refresh-rotation",
        )
    } else {
        null
    }

    PrismIconButton(
        icon = if (showProgress && !motion.enabled) Lucide.Hourglass else Lucide.RefreshCw,
        contentDescription = contentDescription,
        modifier = Modifier
            // State 直到图层阶段才读取，不在 if 表达式里提前解包成每帧重组的 Float。
            .graphicsLayer { rotationZ = angle?.value ?: 0f }
            .then(if (showProgress) Modifier.semantics { refreshingSemantics() } else Modifier),
        onClick = { if (enabled && !refreshing) onClick() },
        enabled = enabled && !refreshing,
    )
}

internal const val RefreshingLabel = "正在刷新"

internal fun SemanticsPropertyReceiver.refreshingSemantics() {
    stateDescription = RefreshingLabel
    progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
}
