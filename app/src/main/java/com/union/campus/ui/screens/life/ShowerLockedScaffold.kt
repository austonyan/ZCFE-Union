package com.union.campus.ui.screens.life

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.union.campus.navigation.LocalScreenTitle
import com.union.campus.ui.common.pageWidth
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.displayStyle
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.surfaceColorOf
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.LocalPrismBottomInset
import com.union.campus.ui.prism.PrismShapeRole

/**
 * 全屏锁定页共享骨架。
 *
 * 预约等待页和洗浴中页共用同一套视觉节奏：Page 背景、PrismSpace.Page 外边距、PrismSpace.Item 分段间距、
 * 锁定头部（IconBadge + headline + footnote）、28 圆角主指标卡、details 卡片、
 * 主按钮在上/次按钮在下的按钮区。
 */
@Composable
internal fun ShowerLockedScaffold(
    icon: ImageVector,
    primaryMetric: @Composable ColumnScope.() -> Unit,
    actions: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    // 导航层逐路由注入当前页面标题；显式传参仍优先，状态型标题（如「已预约」）可覆盖。
    title: String = LocalScreenTitle.current,
    subtitle: String? = null,
    details: @Composable ColumnScope.() -> Unit = {},
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(surfaceColorOf(SurfaceLevel.Page)),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                // 满屏外层保留（背景、手势热区仍是全屏），正文按普通详情页的 840dp 限宽居中，
                // 再套原有 20dp 内边距——宽窗口下卡片和按钮不再拉到屏幕两侧。
                .pageWidth()
                .fillMaxSize()
                // 背景仍全屏，只把滚动视口压到状态栏下方，标题不钻到状态栏里。
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                // Q1：不再保留仪式感边距，横边距与分段间距对齐全应用令牌；纵向 16 保留（页面内边距）。
                // 底部再追加全面屏 Dock/导航栏占用，末项可滚到 Dock 之上。
                .padding(
                    start = PrismSpace.Page,
                    end = PrismSpace.Page,
                    top = 16.dp,
                    bottom = 16.dp + LocalPrismBottomInset.current,
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
        ) {
            // 统一头部：图标、标题与可选说明。
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PrismSpace.Item),
            ) {
                IconBadge(
                    icon,
                    container = MaterialTheme.colorScheme.secondaryContainer,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Column(Modifier.weight(1f)) {
                    Text(title, style = headlineStyle(), color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() })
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
                verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
            ) {
                actions()
            }
        }
    }
}

/** 环形指标的最小直径：常规字号下的原始视觉尺寸。 */
private val MetricRingMinSize = 190.dp

/** 计时文字两侧在圆环内的留白。 */
private val MetricRingTextInset = 48.dp

/** 上下布局时环形只作进度提示，收到这个尺寸以内，纵向空间留给计时文字。 */
private val MetricRingStackedSize = 140.dp

/**
 * 共享主指标卡：大号等宽数字 + 说明 + 环形进度。
 *
 * 预约页传剩余时间与剩余比例，洗浴页传已用时长与整圈；两页的卡片内边距、圆角、
 * 字号层级与颜色角色保持一致，只通过 [accent] 表达紧急态。
 *
 * 尺寸按实测文本宽度决定，不再写死 190dp：2.0 倍字号下「100:00」约 250dp 宽，
 * 装不进圆环时环形进度与计时文字改成上下排布，字号缩放原样保留。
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
    val valueStyle = displayStyle()
    val labelStyle = footnoteStyle()
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    // 实测「计时值 / 说明」一行写完需要多宽，据此决定环形直径。
    // measurer 也要进 key：字号 / 字体解析器变化时它会被换掉，否则量出来的还是旧宽度。
    val textWidth = remember(value, label, valueStyle, labelStyle, density, measurer) {
        val valueWidth = measurer.measure(AnnotatedString(value), valueStyle, maxLines = 1).size.width
        val labelWidth = measurer.measure(AnnotatedString(label), labelStyle, maxLines = 1).size.width
        with(density) { maxOf(valueWidth, labelWidth).toDp() }
    }
    // 数值与「剩余时间 / 已用时长」合成一条语义，读屏一次读完，不再拆成两个节点。
    val spoken = "$label $value"
    PrismCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = surfaceColorOf(SurfaceLevel.Card),
        corner = PrismShapeRole.Hero,
        contentPadding = PaddingValues(PrismSpace.CardHero),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val boxWidth = maxWidth
            val ringMin = maxOf(MetricRingMinSize, textWidth + MetricRingTextInset)
            if (ringMin <= boxWidth) {
                MetricRing(
                    size = ringMin,
                    sweep = sweep,
                    accent = accent,
                    trackColor = trackColor,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clearAndSetSemantics { contentDescription = spoken },
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(value, style = valueStyle, color = accent)
                        Text(
                            label,
                            style = labelStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                // 窄屏 + 大字号：环形进度在上、计时在下，字号与行高都不压缩。
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clearAndSetSemantics { contentDescription = spoken },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    MetricRing(
                        size = minOf(MetricRingStackedSize, boxWidth),
                        sweep = sweep,
                        accent = accent,
                        trackColor = trackColor,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(value, style = valueStyle, color = accent)
                    Text(
                        label,
                        style = labelStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (!supporting.isNullOrBlank()) {
            Spacer(Modifier.height(16.dp))
            Text(
                supporting,
                style = footnoteStyle(),
                color = supportingAccent ?: MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 环形进度：轨道 + 进度弧；[content] 为圆环内居中的内容（上下布局时不传）。 */
@Composable
private fun MetricRing(
    size: Dp,
    sweep: Float,
    accent: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
    content: (@Composable () -> Unit)? = null,
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 8.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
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
        content?.invoke()
    }
}
