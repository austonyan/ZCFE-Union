package com.union.campus.ui.screens.life

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismSkeleton
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.metricStyle
import com.union.campus.ui.prism.prismTextMuted
import com.union.campus.ui.prism.subheadlineStyle

/**
 * 生活入口：位置、实时读数和下一步分层，不把长名称挤进指标行。
 *
 * 字阶全部走 Prism 角色（headline / subheadline / metric / footnote），
 * 指标数字与单位拆成两段并按基线对齐，调整 Prism token 时整卡同步。
 * 首屏等待时用骨架占位，读数区不留「—」这种既像失败又像空数据的灰字。
 */
@Composable
internal fun LifeServiceCard(
    title: String,
    location: String,
    value: String,
    detail: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    container: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    onContainer: Color = MaterialTheme.colorScheme.onSurface,
    status: String? = null,
    statusIcon: ImageVector = icon,
    statusAction: (@Composable () -> Unit)? = null,
    loading: Boolean = false,
) {
    PrismCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        containerColor = container,
        corner = PrismShapeRole.Hero,
        contentPadding = PaddingValues(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, null, tint = onContainer, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = headlineStyle(), color = onContainer)
                Text(location, style = subheadlineStyle(), color = prismTextMuted(onContainer))
            }
            if (onClick != null) Icon(Icons.Rounded.ChevronRight, null, tint = onContainer)
        }
        if (loading) {
            // 等待占位：形状贴近读数区，加载完成时卡片高度不跳。
            Spacer(Modifier.height(16.dp))
            PrismSkeleton(Modifier.width(140.dp).height(36.dp))
            Spacer(Modifier.height(10.dp))
            PrismSkeleton(Modifier.fillMaxWidth(0.6f).height(14.dp))
        } else if (value != "—") {
            Spacer(Modifier.height(16.dp))
            // 数字与单位拆开：数字用指标字阶，单位降到说明字阶并按基线对齐。
            val (number, unit) = splitMetric(value)
            // 数字与单位合并成一条语义节点：读屏一次读出「12.34 度」，不会被拆成两段。
            Row(
                Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {},
            ) {
                Text(
                    text = number,
                    style = metricStyle(),
                    color = onContainer,
                    maxLines = 1,
                    modifier = Modifier.alignByBaseline(),
                )
                if (unit.isNotBlank()) {
                    Text(
                        text = unit,
                        style = subheadlineStyle(),
                        color = prismTextMuted(onContainer),
                        maxLines = 1,
                        modifier = Modifier
                            .padding(start = 6.dp)
                            .alignByBaseline(),
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(detail, style = footnoteStyle(), color = prismTextMuted(onContainer))
        } else {
            // Missing data is guidance, not a giant metric; keep the next service in view.
            Spacer(Modifier.height(12.dp))
            Text(detail, style = footnoteStyle(), color = prismTextMuted(onContainer))
        }
        status?.let {
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = onContainer.copy(alpha = 0.18f))
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(statusIcon, null, tint = onContainer, modifier = Modifier.size(20.dp))
                Text(
                    text = it,
                    style = footnoteStyle(),
                    color = onContainer,
                    modifier = Modifier.weight(1f),
                )
                statusAction?.invoke()
            }
        }
    }
}

/** 把「12.34 度」「3 个空闲」拆成数字与单位；没有单位时单位段为空。 */
private fun splitMetric(value: String): Pair<String, String> {
    val text = value.trim()
    val split = text.lastIndexOf(' ')
    if (split <= 0 || split == text.lastIndex) return text to ""
    return text.substring(0, split) to text.substring(split + 1)
}
