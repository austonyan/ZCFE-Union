package com.union.campus.ui.prism

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 绩点尺分档阈值：按学校分数段对齐（70 分≈2.0、80 分≈3.0）。
 * 等分 1.33/2.67 会把 2.79 判成"优秀"，明显不合理。
 */
object GpaRulerBands {
    const val Max = 4f

    /** 较差 → 中等 的分界（约 70 分）。 */
    const val Medium = 2f

    /** 中等 → 优秀 的分界（约 80 分）。 */
    const val Excellent = 3f

    fun labelOf(gpa: Double): String = when {
        gpa >= Excellent -> "优秀"
        gpa >= Medium -> "中等"
        else -> "较差"
    }
}

/**
 * 绩点尺：页面唯一的高光。
 *
 * 左侧 Display 读数、右侧加权平均；下方三段中性色带 + 三档标签，
 * 指针用 primary 圆点与竖线标出当前绩点。无数据时保留色带、隐藏指针。
 */
@Composable
fun PrismGpaRuler(
    gpa: Double?,
    weightedAverage: String,
    modifier: Modifier = Modifier,
) {
    val motion = rememberPrismMotion()
    val animations = motion.enabled
    val targetFraction = gpa
        ?.takeIf { it.isFinite() }
        ?.let { (it / GpaRulerBands.Max.toDouble()).coerceIn(0.0, 1.0).toFloat() }
        ?: 0f
    var landing by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(gpa, animations) {
        landing = 0f
        if (gpa != null && animations) {
            // 停在 0 一帧，指针才会真正从起点落位。
            withFrameNanos { }
        }
        landing = targetFraction
    }
    val pointerState = animateFloatAsState(
        targetValue = landing,
        animationSpec = motion.defaultSpatial(),
        label = "gpa-ruler-pointer",
    )
    // 指针位置以 lambda 下沉到 RulerTrack 的 offset 放置阶段读取：指针 spring 动画期间只失效放置，
    // 不再每帧重组整张绩点尺卡（PrismCard / 两段 Text / 轨道 / 指针内容）。
    val pointer: () -> Float = if (animations) ({ pointerState.value }) else ({ targetFraction })

    val weighted = weightedAverage.takeIf { it.isNotBlank() && it != "—" }
    val description = buildString {
        if (gpa == null || !gpa.isFinite()) {
            append("暂无绩点数据")
        } else {
            append("绩点 ${formatGpa(gpa)}，满分 4.0，等级：${GpaRulerBands.labelOf(gpa)}")
        }
        if (weighted != null) append("；加权平均 $weighted")
    }

    PrismCard(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = description },
        contentPadding = PaddingValues(PrismSpace.CardHero),
    ) {
        GpaReadouts(
            gpa?.let { formatGpa(it) } ?: "—",
            "加权平均 ${formatGpa(weightedAverage.ifBlank { "—" })}",
        )
        Spacer(Modifier.height(10.dp))
        RulerTrack(gpa = gpa?.takeIf { it.isFinite() }, pointer = pointer)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            RulerLabel("较差", Modifier.weight(GpaRulerBands.Medium))
            RulerLabel("中等", Modifier.weight(GpaRulerBands.Excellent - GpaRulerBands.Medium))
            RulerLabel("优秀", Modifier.weight(GpaRulerBands.Max - GpaRulerBands.Excellent))
        }
    }
}

/** Isolated from the ruler's merged accessibility summary for synthetic layout tests. */
@Composable
internal fun GpaReadouts(gpaText: String, weightedText: String) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val primaryStyle = metricStyle()
    val secondaryStyle = subheadlineStyle()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Match Row's integer measurement: padding rounds independently, and the weighted
        // secondary receives only what remains after measuring the unweighted primary.
        val primaryPx = measurer.measure(gpaText, primaryStyle, softWrap = false).size.width
        val secondaryPx = measurer.measure(weightedText, secondaryStyle, softWrap = false).size.width
        val secondaryAvailablePx = constraints.maxWidth - primaryPx - with(density) { 12.dp.roundToPx() }
        if (secondaryPx > secondaryAvailablePx) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(gpaText, style = primaryStyle, color = MaterialTheme.colorScheme.onSurface)
                Text(weightedText, style = secondaryStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else Row(Modifier.fillMaxWidth()) {
            Text(
                text = gpaText,
                style = primaryStyle,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.alignByBaseline(),
            )
            Text(
                text = weightedText,
                style = secondaryStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp)
                    .alignByBaseline(),
            )
        }
    }
}

/** 8dp 圆头轨道 + 三段中性色带；指针圆点 12dp、竖线 2dp。 */
@Composable
private fun RulerTrack(gpa: Double?, pointer: () -> Float) {
    val pill = prismShape(Float.MAX_VALUE)
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(20.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .align(Alignment.Center)
                .clip(pill),
        ) {
            val surface = MaterialTheme.colorScheme.onSurface
            // 段宽按阈值比例：0–2.0 占一半，2.0–3.0 与 3.0–4.0 各占四分之一。
            Box(Modifier.weight(GpaRulerBands.Medium).fillMaxHeight().background(surface.withAlpha(PrismAlpha.ChartBandLow)))
            Box(
                Modifier
                    .weight(GpaRulerBands.Excellent - GpaRulerBands.Medium)
                    .fillMaxHeight()
                    .background(surface.withAlpha(PrismAlpha.ChartBandMid)),
            )
            Box(
                Modifier
                    .weight(GpaRulerBands.Max - GpaRulerBands.Excellent)
                    .fillMaxHeight()
                    .background(surface.withAlpha(PrismAlpha.ChartBandHigh)),
            )
        }
        if (gpa != null) {
            Box(
                modifier = Modifier
                    // 圆点右缘与轨道右端对齐，避免 4.0 时指针越界。
                    .offset { IntOffset(((maxWidth - 12.dp).toPx() * pointer()).roundToInt(), 0) }
                    .align(Alignment.CenterStart)
                    .width(12.dp)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primary),
                )
                Box(
                    Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}

@Composable
private fun RulerLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = caption2Style(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = modifier,
    )
}

/**
 * 共享契约：把字符串读数规范成两位小数（能解析才格式化，否则原样返回）。
 * 供绩点尺大读数与「加权平均」共用；其它组也依赖此 internal 入口。
 */
internal fun formatGpa(raw: String): String =
    raw.trim().toDoubleOrNull()?.let { formatGpa(it) } ?: raw

private fun formatGpa(value: Double): String = when {
    !value.isFinite() -> "—"
    kotlin.math.abs(value) >= 1e6 -> String.format(Locale.ROOT, "%.2e", value)
    else -> String.format(Locale.ROOT, "%.2f", value).let { if (it == "-0.00") "0.00" else it }
}
