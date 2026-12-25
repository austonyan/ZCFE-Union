package com.union.campus.ui.prism

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.union.campus.ui.common.StateContent
import com.union.campus.ui.common.UiState
import com.union.campus.ui.common.dataOrNull

/**
 * 屏幕级统一状态：把 UiState 的四个阶段（Loading / Ready / Empty / Failed）与
 * 「正在刷新」「缓存时间」两件页面真正要用的信息包在一起。
 *
 * 只包一层，不改 ui/common/UiState.kt 的既有接口；渲染仍走 [PrismScreenStateContent]，
 * 页面只写一份 Ready 内容，避免各自维护 refreshing 与 updatedAt。
 */
data class PrismScreenState<T>(
    val phase: UiState<T> = UiState.Loading,
    val refreshing: Boolean = false,
) {
    val data: T? get() = phase.dataOrNull()

    /** 缓存/拉取时间：来自 Ready；其它阶段为 0（页头据此决定是否显示「xx 更新」）。 */
    val updatedAt: Long get() = (phase as? UiState.Ready<T>)?.updatedAt ?: 0L

    /** 换一个阶段（刷新标记原样保留）。 */
    fun withPhase(next: UiState<T>): PrismScreenState<T> = copy(phase = next)

    /** 只切刷新标记：已有内容时刷新不再把整页换成骨架屏。 */
    fun withRefreshing(value: Boolean): PrismScreenState<T> = copy(refreshing = value)
}

/**
 * 统一状态渲染：Loading / Empty / Failed 由 [StateContent] 收口，Ready 交给调用方。
 * 只做转发，保证各页面用同一套骨架与错误态。
 */
@Composable
fun <T> PrismScreenStateContent(
    state: PrismScreenState<T>,
    modifier: Modifier = Modifier,
    emptyIcon: ImageVector? = null,
    emptyTitle: String = PrismCopy.EmptyDefault,
    emptyAction: (@Composable () -> Unit)? = null,
    authAction: (@Composable () -> Unit)? = null,
    retryText: String = PrismCopy.Retry,
    onRetry: () -> Unit = {},
    // 透传给 StateContent：给定则整段替换默认骨架，缺省沿用默认骨架。
    loadingContent: (@Composable () -> Unit)? = null,
    ready: @Composable (T) -> Unit,
) {
    StateContent(
        state = state.phase,
        modifier = modifier,
        emptyIcon = emptyIcon,
        emptyTitle = emptyTitle,
        emptyAction = emptyAction,
        authAction = authAction,
        retryText = retryText,
        onRetry = onRetry,
        loadingContent = loadingContent,
        ready = ready,
    )
}

/** 容器和按钮共用同一策略和 refreshing。只有按钮始终可见时才选 Toolbar。 */
enum class RefreshFeedbackMode { PullIndicator, Toolbar }

/** 保留原签名（包括按位置传入 content 的调用），默认适合无按钮或滚动页头。 */
@Composable
fun PrismRefreshContainer(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) = PrismRefreshContainer(refreshing, onRefresh, modifier, RefreshFeedbackMode.PullIndicator, content)

@Composable
fun PrismRefreshContainer(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    feedbackMode: RefreshFeedbackMode,
    content: @Composable BoxScope.() -> Unit,
) {
    val state = rememberPullToRefreshState()
    val motion = rememberPrismMotion()
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { if (!refreshing) onRefresh() },
        modifier = modifier.fillMaxSize(),
        state = state,
        indicator = {
            // 拖拽仍由 M3 驱动；刷新期间仅主反馈节点提供进度语义。
            if (!refreshing || feedbackMode == RefreshFeedbackMode.PullIndicator) {
                Box(Modifier.align(Alignment.TopCenter).clearAndSetSemantics {
                    if (refreshing) refreshingSemantics()
                }) {
                    if (refreshing && !motion.enabled) {
                        Surface(Modifier.padding(top = 12.dp), shape = CircleShape, shadowElevation = 2.dp) {
                            Text(RefreshingLabel, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                        }
                    } else {
                        PullToRefreshDefaults.Indicator(state = state, isRefreshing = refreshing)
                    }
                }
            }
        },
        content = content,
    )
}
