package com.union.campus.ui.common

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismIconButton
import com.union.campus.ui.prism.PrismMotion
import com.union.campus.ui.prism.PrismSkeletonList
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.surfaceColorOf
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.rememberPrismMotion

/** 统一页面框架：透明顶栏 + Page 底色；tab 页自带页头，不使用这里的顶栏。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnionScreenScaffold(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        containerColor = surfaceColorOf(SurfaceLevel.Page),
        // 外层 PrismNavigationScaffold 已消费系统栏 insets；详情页内层不再重复消费，
        // 否则标题会被双重状态栏内边距下推。
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(title, style = headlineStyle())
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
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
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

/** 列表页通用状态渲染：Loading / Failed / Empty / 内容，切换时淡入淡出。 */
@Composable
fun <T> StateContent(
    state: UiState<T>,
    modifier: Modifier = Modifier,
    emptyIcon: ImageVector? = null,
    emptyTitle: String = "暂无数据",
    emptyAction: (@Composable () -> Unit)? = null,
    // 鉴权失败（登录失效）时的额外动作，通常是「去登录」；与空态动作分开，
    // 因为登录失效要能从错误态直接跳到凭证中心，而不是只提示一句 hint。
    authAction: (@Composable () -> Unit)? = null,
    retryText: String = "重试",
    onRetry: () -> Unit = {},
    ready: @Composable (T) -> Unit,
) {
    val motion = rememberPrismMotion()
    Box(modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = state,
            contentKey = { it::class },
            transitionSpec = {
                fadeIn(motion.tween(PrismMotion.Quick)) togetherWith
                    fadeOut(motion.tween(PrismMotion.Fast))
            },
            label = "state-content",
            modifier = Modifier.fillMaxSize(),
        ) { current ->
            when (current) {
                is UiState.Loading -> PrismSkeletonList(
                    modifier = Modifier.fillMaxSize().padding(top = 8.dp),
                    rows = 4,
                )
                is UiState.Failed -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    com.union.campus.ui.prism.PrismErrorState(
                        message = current.message,
                        hint = if (current.isAuth) "到「我的 → 凭证中心」重新登录教务" else null,
                        onRetry = onRetry,
                        action = if (current.isAuth) authAction else null,
                    )
                }
                is UiState.Empty -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    NullStatus(
                        icon = emptyIcon ?: Icons.Rounded.Inbox,
                        title = emptyTitle,
                        subtitle = current.hint,
                        action = emptyAction,
                    )
                }
                is UiState.Ready -> ready(current.data)
            }
        }
    }
}
