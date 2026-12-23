package com.union.campus.ui.common

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ArrowLeft
import com.composables.icons.lucide.Inbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import com.union.campus.R
import com.union.campus.navigation.LocalScreenTitle
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.LocalPrismDark
import com.union.campus.ui.prism.LocalPrismBottomInset
import com.union.campus.ui.prism.PrismCopy
import com.union.campus.ui.prism.PrismIconButton
import com.union.campus.ui.prism.PrismMesh
import com.union.campus.ui.prism.PrismMeshBackground
import com.union.campus.ui.prism.PrismNoticeBanner
import com.union.campus.ui.prism.PrismNoticeTone
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismSkeletonList
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.detailBarTitleStyle
import com.union.campus.ui.prism.prismShape
import com.union.campus.ui.prism.surfaceColorOf
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.rememberPrismMotion

/**
 * 运行于 [com.union.campus.ui.prism.PrismNavigationScaffold] 内：外层不再下发系统栏 padding
 * （NavHost 铺满全屏），详情页顶栏自己消费状态栏 inset，底部留白由各页面用
 * [LocalPrismBottomInset] 追加。
 * 统一页面框架：全宽垂直渐变顶栏 + Page 底色；tab 页自带页头，不使用这里的顶栏。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnionScreenScaffold(
    modifier: Modifier = Modifier,
    // 导航层逐路由注入当前页面标题；显式传参仍优先，页面可覆盖状态型标题。
    title: String = LocalScreenTitle.current,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    // 顶栏全宽垂直渐变：顶部一层柔和主题色低 alpha，向下渐隐到透明；只从 colorScheme 取色。
    val topAccent = MaterialTheme.colorScheme.primary
    val topTintAlpha = if (LocalPrismDark.current) 0.14f else 0.08f
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Both lines are measured at the effective system font scale. Keep the normal M3 bar
    // height, but allow its title slot to grow instead of clipping a two-line title at 2×.
    val titleHeight = textMeasurer.measure(title, detailBarTitleStyle(), maxLines = 1).size.height
    val subtitleHeight = subtitle?.takeIf { it.isNotBlank() }?.let {
        textMeasurer.measure(it, footnoteStyle(), maxLines = 1).size.height
    } ?: 0
    val barHeight = maxOf(
        TopAppBarDefaults.TopAppBarExpandedHeight,
        with(density) { (titleHeight + subtitleHeight).toDp() } + 16.dp,
    )
    Scaffold(
        modifier = modifier,
        containerColor = surfaceColorOf(SurfaceLevel.Page),
        // 外层 PrismNavigationScaffold 现在把 NavHost 铺满全屏（content padding = 0），
        // 本页的系统栏 inset 由顶栏自己消费：TopAppBar 用 WindowInsets.statusBars 抬高，
        // 顶栏高度（含状态栏）即为内容起始偏移；底部则靠页面自身追加 LocalPrismBottomInset。
        contentWindowInsets = WindowInsets(0),
        topBar = {
            if (!subtitle.isNullOrBlank()) {
                // A subtitle is not a second M3 single-row title. Give both lines an
                // explicit content-height container outside TopAppBar's title slot.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .drawWithCache {
                            val brush = Brush.verticalGradient(
                                listOf(topAccent.copy(alpha = topTintAlpha),
                                    topAccent.copy(alpha = topTintAlpha * 0.4f), Color.Transparent),
                            )
                            onDrawBehind { drawRect(brush) }
                        }
                        .statusBarsPadding()
                        .heightIn(min = barHeight)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onBack != null) {
                        PrismIconButton(icon = Lucide.ArrowLeft, contentDescription = "返回", onClick = onBack)
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(title, style = detailBarTitleStyle(), color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() })
                        Text(subtitle, style = footnoteStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    actions()
                }
            } else {
            TopAppBar(
                // 全宽垂直渐变：顶部柔和主题色 → 半程 → 透明底部，画满整个顶栏（含状态栏），
                // 不是水平/径向渐变；containerColor 仍保持透明。
                modifier = Modifier.drawWithCache {
                    val brush = Brush.verticalGradient(
                        colors = listOf(
                            topAccent.copy(alpha = topTintAlpha),
                            topAccent.copy(alpha = topTintAlpha * 0.4f),
                            Color.Transparent,
                        ),
                    )
                    onDrawBehind { drawRect(brush) }
                },
                // TopAppBar 自己消费状态栏 inset，把标题内容抬到状态栏下方。
                windowInsets = WindowInsets.statusBars,
                expandedHeight = barHeight,
                title = {
                    Column {
                        Text(
                            text = title,
                            style = detailBarTitleStyle(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() },
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = footnoteStyle(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                navigationIcon = {
                    if (onBack != null) {
                        PrismIconButton(
                            icon = Lucide.ArrowLeft,
                            contentDescription = "返回",
                            onClick = onBack,
                        )
                    }
                },
                actions = actions,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                ),
            )
            }
        },
    ) { padding ->
        // 平板/折叠屏展开时限制正文宽度，避免超长行宽不可读（M3: 840–1040dp 上限）
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .pageWidth(),
            ) {
                content(PaddingValues())
            }
        }
    }
}

/**
 * 页面滚动列：消费 Scaffold 的 [padding] 后依次接键盘避让（可选）、纵向滚动、
 * 尺寸动画（可选），最后落 Page 横边距与底部留白；条目间距统一走 [PrismSpace.Item]。
 * 登录类页面传 `ime = true` 保持风险提示/按钮不被键盘遮挡，需要高度变化平滑的页面传 `animateSize = true`。
 */
@Composable
fun ScrollablePageColumn(
    padding: PaddingValues,
    modifier: Modifier = Modifier,
    ime: Boolean = false,
    animateSize: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val motion = rememberPrismMotion()
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(padding)
            .then(if (ime) Modifier.imePadding() else Modifier)
            .verticalScroll(rememberScrollState())
            .then(if (animateSize) Modifier.animateContentSize(motion.defaultSpatial()) else Modifier)
            .padding(
                start = PrismSpace.Page,
                end = PrismSpace.Page,
                // 底部在常规留白之外追加全面屏 Dock/导航栏占用，末项能滚到 Dock 之上、不被遮。
                bottom = PrismSpace.Bottom + LocalPrismBottomInset.current,
            ),
        verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
        content = content,
    )
}

/**
 * 一次加载失败的提示。
 *
 * 页面已经有可展示的快照时，失败不该把整页换成错误态：内容照旧留着，
 * 只在内容上方叠一条横幅说明「这是上次的内容」并给出重试/重新登录动作。
 */
data class UiFailure(val message: String, val isAuth: Boolean = false) {
    /** 横幅标题：鉴权失效和普通失败要能一眼区分。 */
    val bannerTitle: String
        get() = if (isAuth) "登录已失效，显示上次内容" else "刷新失败，显示上次内容"
}

/**
 * 失败落到状态上的结果：新状态 + 需要叠加在内容上的失败提示（为 null 表示已整页失败）。
 */
data class UiLoadResult<T>(val state: UiState<T>, val failure: UiFailure? = null)

/**
 * 刷新失败必须保留已显示内容的统一契约：
 * 已有快照（[UiState.Ready]）就原样保留，只把失败提示交回页面叠加横幅；
 * 完全没有快照时才允许整页 [UiState.Failed]。
 *
 * 调用方一次赋值即可：`val r = state.failWith(...); state = r.state; failure = r.failure`。
 */
fun <T> UiState<T>.failWith(failure: UiFailure): UiLoadResult<T> =
    if (this is UiState.Ready<T>) {
        UiLoadResult(this, failure)
    } else {
        UiLoadResult(UiState.Failed(failure.message, isAuth = failure.isAuth), null)
    }

/**
 * 内容仍在时的失败横幅：一句话说明 + 重试/重新登录动作，不遮住已显示的内容。
 * 与整页错误态（PrismErrorState）分工：整页错误只用于完全没有快照的首次加载。
 */
@Composable
fun UiFailureBanner(
    failure: UiFailure,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    retryText: String = PrismCopy.Retry,
    onLogin: (() -> Unit)? = null,
) {
    val onAction = if (failure.isAuth) onLogin else onRetry
    PrismNoticeBanner(
        title = failure.bannerTitle,
        message = failure.message,
        tone = PrismNoticeTone.Error,
        actionLabel = when {
            onAction == null -> null
            failure.isAuth -> "去登录"
            else -> retryText
        },
        onAction = onAction,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

private val StateContentSkeletonTop = 8.dp

private const val StateContentSkeletonRows = 4

/**
 * 列表页通用状态渲染：Loading / Failed / Empty / 内容，切换时淡入淡出。
 * 骨架横距由调用方经页面边距补齐（PrismSkeletonList 不自带横距，见其注释）。
 */
@Composable
fun <T> StateContent(
    state: UiState<T>,
    modifier: Modifier = Modifier,
    emptyIcon: ImageVector? = null,
    emptyTitle: String = PrismCopy.EmptyDefault,
    emptyAction: (@Composable () -> Unit)? = null,
    // 鉴权失败（登录失效）时的额外动作，通常是「去登录」；与空态动作分开，
    // 因为登录失效要能从错误态直接跳到凭证中心，而不是只提示一句 hint。
    authAction: (@Composable () -> Unit)? = null,
    retryText: String = PrismCopy.Retry,
    onRetry: () -> Unit = {},
    // 给定则整段替换默认骨架（调用方自带进度行/页边距时用）；缺省 null 时现行默认骨架零影响。
    loadingContent: (@Composable () -> Unit)? = null,
    ready: @Composable (T) -> Unit,
) {
    val motion = rememberPrismMotion()
    Box(modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = state,
            contentKey = { it::class },
            transitionSpec = {
                if (motion.enabled) {
                    (fadeIn(motion.defaultEffects()) togetherWith fadeOut(motion.defaultEffects()))
                        .using(SizeTransform { _, _ -> motion.defaultSpatial() })
                } else {
                    // 四态直接替换，连 AnimatedContent 隐式的尺寸转场也停掉。
                    (EnterTransition.None togetherWith ExitTransition.None).using(null)
                }
            },
            label = "state-content",
            modifier = Modifier.fillMaxSize(),
        ) { current ->
            when (current) {
                is UiState.Loading -> if (loadingContent != null) {
                    loadingContent()
                } else {
                    PrismSkeletonList(
                        modifier = Modifier.fillMaxSize().padding(top = StateContentSkeletonTop),
                        rows = StateContentSkeletonRows,
                    )
                }
                is UiState.Failed -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    // 鉴权失效且有「去登录」动作时，只保留登录这一个出口：不再显示
                    // 重试按钮与路径 hint，避免把用户引导去反复重试注定失败的请求。
                    val authOnly = current.isAuth && authAction != null
                    com.union.campus.ui.prism.PrismErrorState(
                        message = current.message,
                        hint = if (current.isAuth && !authOnly) "登录入口：「我的 → 凭证中心」" else null,
                        // 调用方指定的重试标签要真正显示，否则各页写「重新加载」等文案全被吞掉。
                        retryText = retryText,
                        onRetry = if (authOnly) null else onRetry,
                        action = if (current.isAuth) authAction else null,
                    )
                }
                is UiState.Empty -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    // 低透明 Mesh 氛围 + 轻量 Lottie：只当作空态上方装饰，居中不变、语义（标题/说明/动作）不变。
                    PrismMeshBackground(
                        modifier = Modifier.fillMaxWidth(),
                        shape = prismShape(PrismShapeRole.Card),
                        alpha = PrismMesh.SurfaceAlpha,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            PrismLottie(
                                resId = R.raw.lottie_empty,
                                modifier = Modifier.size(88.dp),
                                contentDescription = null,
                            )
                            NullStatus(
                                icon = emptyIcon ?: Lucide.Inbox,
                                title = emptyTitle,
                                subtitle = current.hint,
                                action = emptyAction,
                            )
                        }
                    }
                }
                is UiState.Ready -> ready(current.data)
            }
        }
    }
}
