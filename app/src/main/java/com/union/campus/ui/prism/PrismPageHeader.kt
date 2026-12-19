package com.union.campus.ui.prism

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.union.campus.navigation.LocalScreenTitle

/**
 * Tab 页统一页头：大标题 + 一行说明，作为首个内容项随页面滚动。
 * 与今天页保持同一套结构，不再使用会收放的折叠顶栏——
 * 顶栏高度不变，滚动时就不会出现标题忽大忽小、底色忽明忽暗的闪烁。
 *
 * 沉浸式背景：行背后是一团从顶部中心向下、向四周柔和渐隐到透明的径向光晕，
 * 取代旧版 RectangleShape Mesh（真机上会在页头左右/底部留下粉色方块硬边）。
 * 因为本行位于 LazyColumn 的横向页边距内，光晕半径取半个行宽，保证左右边缘恰好淡出到 0，
 * 不会出现矩形边界；颜色只从 colorScheme 取（primary 低 alpha），亮暗与 9 套预设都自适应。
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
    val accent = MaterialTheme.colorScheme.primary
    val tintAlpha = if (LocalPrismDark.current) 0.16f else 0.10f
    Row(
        modifier = modifier
            .fillMaxWidth()
            .drawWithCache {
                // 中心在顶部正中，半径 = 半行宽：整个矩形边界都在半径之上 → 到处都渐隐到透明。
                val brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = tintAlpha), Color.Transparent),
                    center = Offset(size.width / 2f, 0f),
                    radius = (size.width * 0.5f).coerceAtLeast(1f),
                )
                onDrawBehind { drawRect(brush) }
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = pageTitleStyle(),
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
