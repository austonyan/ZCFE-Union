package com.union.campus.ui.prism

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.union.campus.navigation.LocalScreenTitle

/**
 * Tab 页统一页头：大标题 + 一行说明，作为首个内容项随页面滚动。
 * 与今天页保持同一套结构，不再使用会收放的折叠顶栏——
 * 顶栏高度不变，滚动时就不会出现标题忽大忽小、底色忽明忽暗的闪烁。
 *
 * 沉浸式顶栏：全宽垂直渐变（top → transparent）由外层 [PrismNavigationScaffold] 的根 Box
 * 从屏幕 y=0（含状态栏）全宽绘制，本页头不再自己画任何背景/光晕，只负责把标题内容
 * 下移到状态栏下方（[statusBarsPadding]）。这样全面屏下渐变能覆盖状态栏，页内也不会
 * 出现旧的径向椭圆光带或矩形/椭圆硬边。
 */
@Composable
fun PrismPageHeader(
    modifier: Modifier = Modifier,
    // 标题来源可省略：默认读导航层按当前路由注入的 Screen 标题；
    // 显式传入的 title 仍优先，保持既有调用方行为不变。
    title: String = LocalScreenTitle.current,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = pageTitleStyle(),
                // 页头叠在 Scaffold 透明容器之上：显式取 onSurface，避免深色模式下
                // 依赖 LocalContentColor 回落到默认黑色而融进深色背景（与副标题 onSurfaceVariant 呼应）。
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                // TalkBack 可按标题跳转到各 Tab 页标题。
                modifier = Modifier.semantics { heading() },
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    // 学期名较长时宁可换行，也不要显示成「2026-2027学年第…」。
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        actions()
    }
}
