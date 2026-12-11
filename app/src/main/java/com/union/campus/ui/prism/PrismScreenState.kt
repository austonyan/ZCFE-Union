package com.union.campus.ui.prism

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.union.campus.ui.common.StateContent
import com.union.campus.ui.common.UiState
import com.union.campus.ui.common.dataOrNull
import com.union.campus.ui.common.formatUpdatedAt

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

    /** 首次加载（没有内容、也没在下拉刷新）才铺骨架屏。 */
    val initialLoading: Boolean get() = phase is UiState.Loading && !refreshing

    /** 缓存/拉取时间：来自 Ready；其它阶段为 0（页头据此决定是否显示「xx 更新」）。 */
    val updatedAt: Long get() = (phase as? UiState.Ready<T>)?.updatedAt ?: 0L

    val updatedLabel: String get() = formatUpdatedAt(updatedAt)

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
        ready = ready,
    )
}

/**
 * 刷新容器：只提供下拉手势，必须与顶栏 [PrismRefreshButton] 共用同一个 refreshing。
 * 隐藏 M3 默认下拉指示器，只保留顶栏旋转；减少动效时由顶栏的忙碌语义反馈进度。
 * 内容自带的滚动/列表照旧，骨架与错误态由 [PrismScreenStateContent] 处理。
 *
 * 原生 M3 减少动效例外（10-M7）：默认 indicator 已移除，但 PullToRefreshBox 的
 * 手势/回位实现尚未接入 [PrismMotionConfig]；系统动画缩放为零及运行期切换待真机验证。
 */
@Composable
fun PrismRefreshContainer(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize(),
        indicator = {},
    ) {
        content()
    }
}
