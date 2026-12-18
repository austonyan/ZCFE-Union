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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.union.campus.navigation.LocalScreenTitle

/** 页头 Mesh 氛围透明度：足够低，只做一层气韵，不影响标题/说明的对比度。 */
private const val PrismPageHeaderMeshAlpha = 0.12f

/**
 * Tab 页统一页头：大标题 + 一行说明，作为首个内容项随页面滚动。
 * 与今天页保持同一套结构，不再使用会收放的折叠顶栏——
 * 顶栏高度不变，滚动时就不会出现标题忽大忽小、底色忽明忽暗的闪烁。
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
    // 低透明 Mesh 氛围：只铺在页头这一行的绘制层，不改变排版/对比度（标题仍直接叠在 Page 底色上）。
    val meshPainter = rememberPrismMeshPainter(alpha = PrismPageHeaderMeshAlpha)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .prismMeshBackground(painter = meshPainter, shape = RectangleShape),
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