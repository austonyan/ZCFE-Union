package com.union.campus.ui.screens.life

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.displayStyle
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.surfaceColorOf

/**
 * 全屏锁定页共享骨架。
 *
 * 预约等待页和洗浴中页共用同一套视觉节奏：Page 背景、20/16 外边距、16dp 分段间距、
 * 锁定头部（IconBadge + headline + footnote）、28 圆角主指标卡、details 卡片、
 * 主按钮在上/次按钮在下的按钮区，以及底部 footnote 说明。
 */
@Composable
internal fun ShowerLockedScaffold(
    icon: ImageVector,
    title: String,
    primaryMetric: @Composable ColumnScope.() -> Unit,
    actions: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    details: @Composable ColumnScope.() -> Unit = {},
    footer: String? = null,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(surfaceColorOf(SurfaceLevel.Page)),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 统一头部：图标、标题与可选说明。
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconBadge(
                    icon,
                    container = MaterialTheme.colorScheme.secondaryContainer,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Column(Modifier.weight(1f)) {
                    Text(title, style = headlineStyle(), color = MaterialTheme.colorScheme.onSurface)
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            subtitle,
                            style = footnoteStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            primaryMetric()
            details()

            // 按钮区：主操作在上、次操作在下的统一顺序，间距固定 12dp。
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                actions()
            }

            if (!footer.isNullOrBlank()) {
                Text(
                    footer,
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * 共享主指标卡：大号等宽数字 + 说明 + 环形进度。
 *
 * 预约页传剩余时间与剩余比例，洗浴页传已用时长与整圈；两页的卡片内边距、圆角、
 * 字号层级与颜色角色保持一致，只通过 [accent] 表达紧急态。
 */
@Composable
internal fun LockedMetricCard(
    value: String,
    label: String,
    progress: Float,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    supporting: String? = null,
    supportingAccent: Color? = null,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val sweep = progress.coerceIn(0f, 1f)
    PrismCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = surfaceColorOf(SurfaceLevel.Card),
        corner = 28f,
    ) {
        Box(
            modifier = Modifier
                .size(190.dp)
                .align(Alignment.CenterHorizontally),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 9.dp.toPx()
                val inset = stroke / 2f
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = 360f * sweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(value, style = displayStyle(), color = accent)
                Text(
                    label,
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (!supporting.isNullOrBlank()) {
            Spacer(Modifier.height(20.dp))
            Text(
                supporting,
                style = footnoteStyle(),
                color = supportingAccent ?: MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
