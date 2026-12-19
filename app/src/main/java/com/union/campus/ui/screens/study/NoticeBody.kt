package com.union.campus.ui.screens.study

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.union.campus.core.NoticeBlock
import com.union.campus.core.NoticeSpan
import com.union.campus.ui.prism.PrismAlpha
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.readingStyle
import com.union.campus.ui.prism.withAlpha

/**
 * 通知正文：把 [NoticeBlock] 排成可读的版式。
 *
 * 段落用长文阅读字号；标题靠字重与上方留白分层；列表悬挂缩进、引用带左侧竖线、
 * 表格行按普通段落铺开；行内加粗/斜体/下划线与链接保留，链接交给系统浏览器。
 */
@Composable
fun NoticeBody(
    blocks: List<NoticeBlock>,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        blocks.forEach { block ->
            when (block) {
                is NoticeBlock.Heading -> Text(
                    text = block.spans.toNoticeAnnotatedString(),
                    style = headlineStyle(),
                    color = MaterialTheme.colorScheme.onSurface,
// 正文标题标 heading：长通知里读屏能按小标题逐段跳转。
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .semantics { heading() },
                )
                is NoticeBlock.Paragraph -> Text(
                    text = block.spans.toNoticeAnnotatedString(),
                    style = readingStyle(),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                is NoticeBlock.Bullet -> NoticeBulletLine(block)
                is NoticeBlock.Quote -> NoticeQuoteLine(block)
                NoticeBlock.Divider -> HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.DividerSoft),
                )
            }
        }
    }
}

/** 列表行：标记列固定最小宽度，换行后正文仍对齐在自己的列里。 */
@Composable
private fun NoticeBulletLine(block: NoticeBlock.Bullet) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
.padding(start = (block.depth.coerceAtMost(3) * 16).dp)
            // 一条列表项合并成一条语义节点：读屏把「标记 + 正文」整句读完。
            // 含链接的条目不能合并：合并会把行内链接的点击动作并进整行，
            // 一条里有两个链接时只剩第一个可达，读屏再也点不到其余链接。
            .then(
                if (block.spans.any { it.link != null }) {
                    Modifier
                } else {
                    Modifier.semantics(mergeDescendants = true) {}
                },
            ),
    ) {
        Text(
            text = block.marker,
            style = readingStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(min = 24.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = block.spans.toNoticeAnnotatedString(),
            style = readingStyle(),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 引用行：左侧竖线 + 略弱的正文色，长文也不抢主段落。 */
@Composable
private fun NoticeQuoteLine(block: NoticeBlock.Quote) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary),
        )
        Text(
            text = block.spans.toNoticeAnnotatedString(),
            style = readingStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 行内片段 → AnnotatedString：只映射有语义的样式，颜色统一走主题。 */
@Composable
private fun List<NoticeSpan>.toNoticeAnnotatedString(): AnnotatedString {
    val linkColor = MaterialTheme.colorScheme.primary
    // 长通知重排时避免每次重组都重建整段带样式文本：按片段列表与链接色缓存。
    return remember(this, linkColor) {
        buildAnnotatedString {
            this@toNoticeAnnotatedString.forEach { span ->
            withStyle(
                SpanStyle(
                    fontWeight = if (span.bold) FontWeight.SemiBold else null,
                    fontStyle = if (span.italic) FontStyle.Italic else null,
                    textDecoration = if (span.underline || span.link != null) TextDecoration.Underline else null,
                    color = if (span.link != null) linkColor else Color.Unspecified,
                ),
            ) {
                val link = span.link
                if (link != null) {
                    withLink(LinkAnnotation.Url(link)) { append(span.text) }
                } else {
                    append(span.text)
                }
            }
        }
        }
    }
}
