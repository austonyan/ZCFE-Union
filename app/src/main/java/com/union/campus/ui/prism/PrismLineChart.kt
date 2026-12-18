package com.union.campus.ui.prism

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.union.campus.ui.theme.PrismType
import java.util.Locale
import kotlin.math.max

/** 折线图上的一个学期点；[value] 为 null 表示缺口（失败/无该指标成绩），折线在此断开。 */
data class PrismLinePoint(
    val label: String,
    val value: Double?,
    val detail: String = "",
)

/**
 * 轻量折线图：不依赖图表库，Canvas 自绘点、线段与轴标签。
 *
 * - [yRange] 由调用方决定：绩点固定 0–4，加权均分用动态区间。
 * - [bandEdges] 为 0–1 的分段边界，绩点模式下叠 [GpaRulerBands] 的 2/3 三档底色。
 * - 学期多时按标签实测宽度定槽宽，整体横向滚动，标签不重叠。
 * - 缺口不画点、且只连接相邻的非空点，折线在失败学期处真正断开。
 * - 视觉层对读屏只报一句汇总，逐学期值在 [description]（或默认汇总）中一次说完。
 */
@Composable
fun PrismLineChart(
    points: List<PrismLinePoint>,
    yRange: ClosedFloatingPointRange<Double>,
    modifier: Modifier = Modifier,
    yTicks: List<Double> = listOf(
        yRange.start,
        (yRange.start + yRange.endInclusive) / 2,
        yRange.endInclusive,
    ),
    bandEdges: List<Float> = emptyList(),
    valueFormat: (Double) -> String = { String.format(Locale.ROOT, "%.2f", it) },
    description: String? = null,
) {
    if (points.isEmpty()) return
    val density = LocalDensity.current
    val fontScale = density.fontScale.coerceAtLeast(0.01f)
    // 固定尺寸图表例外（Q7）：轴/点标签按 dp 锁死，2.0 倍系统字号也不会压字或撑破轴带。
    val labelStyle = remember(fontScale) {
        PrismType.Caption2.copy(
            fontSize = (11f / fontScale).sp,
            lineHeight = (14f / fontScale).sp,
        )
    }
    val measurer = rememberTextMeasurer()
    val labelColor = prismTextMuted()
    val detailColor = prismTextFaint()
    val gridColor = MaterialTheme.colorScheme.outlineVariant.withAlpha(PrismAlpha.Hint)
    val bandColor = MaterialTheme.colorScheme.onSurface
    val dotHaloColor = MaterialTheme.colorScheme.surface
    val lineColor = MaterialTheme.colorScheme.primary
    val widestTick = remember(yTicks, labelStyle, valueFormat) {
        yTicks.maxOfOrNull {
            measurer.measure(valueFormat(it), labelStyle, softWrap = false).size.width
        } ?: 0
    }
    val slotWidthPx = remember(points, labelStyle) {
        val widest = points.maxOfOrNull { point ->
            val detail = point.detail.ifBlank { point.label }
            maxOf(
                measurer.measure(point.label, labelStyle, softWrap = false).size.width,
                measurer.measure(detail, labelStyle, softWrap = false).size.width,
            )
        } ?: 0
        max(with(density) { 64.dp.roundToPx() }, widest + with(density) { 12.dp.roundToPx() })
    }
    val gutterPx = widestTick + with(density) { 20.dp.roundToPx() }
    val rightPadPx = with(density) { 8.dp.roundToPx() }
    val topPadPx = with(density) { 8.dp.roundToPx() }
    val axisBandPx = with(density) { 42.dp.roundToPx() }
    val plotHeightPx = with(density) { 176.dp.roundToPx() }
    val chartHeightPx = topPadPx + plotHeightPx + axisBandPx
    val labelGapPx = with(density) { 8.dp.roundToPx().toFloat() }
    val xLabelTopGapPx = with(density) { 6.dp.roundToPx().toFloat() }
    val lineWidthPx = with(density) { 2.dp.toPx() }
    val dotRadiusPx = with(density) { 3.5.dp.toPx() }
    val haloRadiusPx = with(density) { 5.5.dp.toPx() }
    val resolvedDescription = description ?: lineChartSummary(points, valueFormat)
    val scroll = rememberScrollState()

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val availablePx = constraints.maxWidth.coerceAtLeast(1)
        val desiredPx = gutterPx + points.size * slotWidthPx + rightPadPx
        val contentPx = max(availablePx, desiredPx)
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(scroll),
        ) {
            Canvas(
                Modifier
                    .width(with(density) { contentPx.toDp() })
                    .height(with(density) { chartHeightPx.toDp() })
                    .clearAndSetSemantics { contentDescription = resolvedDescription },
            ) {
                val plotLeft = gutterPx.toFloat()
                val plotRight = (size.width - rightPadPx).coerceAtLeast(plotLeft + 1f)
                val plotTop = topPadPx.toFloat()
                val plotBottom = plotTop + plotHeightPx
                val plotWidth = plotRight - plotLeft
                val span = (yRange.endInclusive - yRange.start)
                    .takeIf { it.isFinite() && it > 0.0 } ?: 1.0

                fun yOf(value: Double): Float {
                    val normalized = ((value - yRange.start) / span).toFloat().coerceIn(0f, 1f)
                    return plotBottom - normalized * plotHeightPx
                }

                // 绩点模式的三档中性色带；加权均分不铺色带。
                if (bandEdges.size >= 2) {
                    val alphas = listOf(
                        PrismAlpha.ChartBandLow,
                        PrismAlpha.ChartBandMid,
                        PrismAlpha.ChartBandHigh,
                    )
                    bandEdges.zipWithNext().forEachIndexed { index, (start, end) ->
                        val top = plotBottom - end.coerceIn(0f, 1f) * plotHeightPx
                        val bottom = plotBottom - start.coerceIn(0f, 1f) * plotHeightPx
                        drawRect(
                            color = bandColor.withAlpha(alphas.getOrElse(index) { alphas.last() }),
                            topLeft = Offset(plotLeft, top),
                            size = Size(plotWidth, bottom - top),
                        )
                    }
                }

                // 横向网格与 y 轴刻度文字。
                yTicks.distinct().forEach { tick ->
                    val y = yOf(tick)
                    drawLine(
                        color = gridColor,
                        start = Offset(plotLeft, y),
                        end = Offset(plotRight, y),
                        strokeWidth = 1f,
                    )
                    val text = measurer.measure(valueFormat(tick), labelStyle, softWrap = false)
                    drawText(
                        textLayoutResult = text,
                        color = labelColor,
                        topLeft = Offset(
                            (plotLeft - labelGapPx - text.size.width).coerceAtLeast(0f),
                            (y - text.size.height / 2f)
                                .coerceIn(0f, size.height - text.size.height),
                        ),
                    )
                }

                val slot = plotWidth / points.size
                fun xOf(index: Int): Float = plotLeft + (index + 0.5f) * slot

                // 只连接相邻且两次都有值的点：缺口处折线真正断开，不跨学期补线。
                for (index in 0 until points.lastIndex) {
                    val start = points[index].value?.let { Offset(xOf(index), yOf(it)) }
                    val end = points[index + 1].value?.let { Offset(xOf(index + 1), yOf(it)) }
                    if (start != null && end != null) {
                        drawLine(
                            color = lineColor,
                            start = start,
                            end = end,
                            strokeWidth = lineWidthPx,
                            cap = StrokeCap.Round,
                        )
                    }
                }

                // 数据点：先铺页面底色的浅环，再叠主色圆点，压在色带/网格上也清楚。
                points.forEachIndexed { index, point ->
                    point.value?.let { value ->
                        val center = Offset(xOf(index), yOf(value))
                        drawCircle(dotHaloColor, haloRadiusPx, center)
                        drawCircle(lineColor, dotRadiusPx, center)
                    }
                }

                // x 轴：学期紧凑标签 + 点下副标签（N 门 · X 学分 / 未加载）。
                points.forEachIndexed { index, point ->
                    val centerX = xOf(index)
                    val label = measurer.measure(point.label, labelStyle, softWrap = false)
                    drawText(
                        textLayoutResult = label,
                        color = labelColor,
                        topLeft = Offset(
                            (centerX - label.size.width / 2f)
                                .coerceIn(0f, (size.width - label.size.width).coerceAtLeast(0f)),
                            plotBottom + xLabelTopGapPx,
                        ),
                    )
                    if (point.detail.isNotBlank()) {
                        val detail = measurer.measure(point.detail, labelStyle, softWrap = false)
                        drawText(
                            textLayoutResult = detail,
                            color = detailColor,
                            topLeft = Offset(
                                (centerX - detail.size.width / 2f)
                                    .coerceIn(0f, (size.width - detail.size.width).coerceAtLeast(0f)),
                                plotBottom + xLabelTopGapPx + label.size.height,
                            ),
                        )
                    }
                }
            }
        }
    }
}

/** 默认读屏汇总：一次说完各学期值，缺口明确读作「未加载」或「暂无数据」。 */
internal fun lineChartSummary(
    points: List<PrismLinePoint>,
    valueFormat: (Double) -> String,
): String = buildString {
    append("折线图，共 ").append(points.size).append(" 个点。")
    points.forEach { point ->
        append(point.label).append("：")
        val value = point.value
        if (value == null) {
            append(if (point.detail == "未加载") "未加载" else "暂无数据")
        } else {
            append(valueFormat(value))
            if (point.detail.isNotBlank()) append("，").append(point.detail)
        }
        append("；")
    }
}