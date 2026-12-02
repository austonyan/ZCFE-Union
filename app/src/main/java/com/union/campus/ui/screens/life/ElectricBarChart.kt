package com.union.campus.ui.screens.life

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.union.campus.domain.ElectricStats
import com.union.campus.ui.prism.PrismAlpha
import com.union.campus.ui.prism.PrismShape
import com.union.campus.ui.prism.prismTextFaint
import com.union.campus.ui.prism.prismTextMuted
import com.union.campus.ui.prism.caption2Style
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.rememberPrismHaptics
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.withAlpha
import androidx.compose.ui.unit.Constraints
import kotlin.math.ceil
import kotlin.math.roundToInt

/** 柱状图上的一个数据点。 */
data class ElectricBar(val label: String, val value: Double)

/**
 * 轻量柱状图：不依赖图表库，按可用宽度均分柱子。
 * 支持点按/横向拖动查看某一天，柱子入场逐根生长。
 */
@Composable
fun ElectricBarChart(
    bars: List<ElectricBar>,
    modifier: Modifier = Modifier,
    valueSuffix: String = "度",
    valueFormat: (Double) -> String = { ElectricStats.formatKwh(it) },
    barColor: Color = MaterialTheme.colorScheme.primary,
    highlightIndex: Int? = bars.lastIndex.takeIf { bars.isNotEmpty() },
    showValueLabels: Boolean = bars.size <= 10,
) {
    if (bars.isEmpty()) {
        Text(
            "暂无用量数据",
            style = footnoteStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier,
        )
        return
    }

    val maxValue = bars.maxOf { it.value }.takeIf { it > 0.0 } ?: 1.0
    val gridColor = MaterialTheme.colorScheme.outlineVariant.withAlpha(PrismAlpha.Hint)
    // 轴标签/数值标签是文字：不叠二次 alpha；网格线与柱体仍是上面的非文字 alpha。
    val labelColor = prismTextMuted()
    val valueColor = prismTextFaint()
    val haptics = rememberPrismHaptics()
    val motion = rememberPrismMotion()
    val density = LocalDensity.current
    val barShape = remember(density.density) {
        PrismShape(
            0f,
            corners = floatArrayOf(
                4f * density.density, 4f * density.density, 0f, 0f,
            ),
        )
    }
    var selected by remember(bars) { mutableStateOf<Int?>(null) }
    val activeIndex = selected ?: highlightIndex
    val activeBar = activeIndex?.let { bars.getOrNull(it) }

    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "峰值 ${valueFormat(maxValue)}$valueSuffix",
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            if (activeBar != null) {
                Text(
                    "${activeBar.label} · ${valueFormat(activeBar.value)}$valueSuffix",
                    style = footnoteStyle(),
                    fontWeight = FontWeight(600),
                    color = barColor,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(180.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                for (index in 0..3) {
                    val y = size.height * index / 3f
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(bars) {
                        detectTapGestures { offset ->
                            selected = indexAt(offset.x, size.width, bars.size)
                            haptics.tap()
                        }
                    }
                    .pointerInput(bars) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                selected = indexAt(offset.x, size.width, bars.size)
                                haptics.tap()
                            },
                            onHorizontalDrag = { change, _ ->
                                selected = indexAt(change.position.x, size.width, bars.size)
                                change.consume()
                            },
                        )
                    },
                verticalAlignment = Alignment.Bottom,
            ) {
                bars.forEachIndexed { index, bar ->
                    Column(
                        Modifier.weight(1f).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (showValueLabels) {
                            Text(
                                if (bar.value > 0.0) valueFormat(bar.value) else "",
                                style = caption2Style(),
                                color = valueColor,
                                maxLines = 1,
                                overflow = TextOverflow.Clip,
                            )
                        }
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .background(
                                    if (activeIndex == index) barColor.withAlpha(PrismAlpha.Border)
                                    else Color.Transparent,
                                ),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            val target = (bar.value / maxValue).toFloat().coerceIn(0f, 1f)
                            val animation = remember { Animatable(0f) }
                            LaunchedEffect(target) {
                                // 入场逐根生长的手感保留；数据变化时柱子平滑过渡。
                                // 规格统一经 rememberPrismMotion()：系统减少动效时退化为 snap。
                                if (motion.enabled && index > 0) {
                                    kotlinx.coroutines.delay((index * 30L).coerceAtMost(180L))
                                }
                                animation.animateTo(
                                    targetValue = target,
                                    animationSpec = motion.springSmooth(),
                                )
                            }
                            Box(
                                Modifier
                                    .fillMaxWidth(0.56f)
                                    .fillMaxHeight(animation.value)
                                    .clip(barShape)
                                    .background(
                                        if (activeIndex == index) barColor
                                        else barColor.withAlpha(PrismAlpha.Hint),
                                    ),
                            )
                        }
                        // 轴标签统一由 AxisLabelRow 画在下方；这里只给文字留出高度。
                        Spacer(Modifier.height(20.dp))
                    }
                }
            }
            AxisLabelRow(
                bars = bars,
                color = labelColor,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(20.dp),
            )
        }
    }
}

private fun indexAt(x: Float, width: Int, count: Int): Int {
    if (width <= 0 || count <= 0) return 0
    return (x / width * count).toInt().coerceIn(0, count - 1)
}

/** 横轴最多显示几个刻度：再多就只标整数周/整数天，避免密到读不出。 */
internal const val MAX_AXIS_LABELS = 8

/**
 * 每隔几根柱子标一个日期：先保证文字不重叠，再限制总量不超过 [MAX_AXIS_LABELS]。
 * 7 天时步长是 1（每天都标），30 天在手机宽度上会抽到 8 个左右。
 */
internal fun axisLabelStep(count: Int, widthPx: Int, widestLabelPx: Int, gapPx: Int): Int {
    if (count <= 0 || widthPx <= 0) return 1
    val slot = widthPx.toFloat() / count
    val byWidth = ceil((widestLabelPx + gapPx) / slot).toInt().coerceAtLeast(1)
    val byCount = ceil(count.toFloat() / MAX_AXIS_LABELS).toInt().coerceAtLeast(1)
    return maxOf(byWidth, byCount)
}

/** 要画标签的下标：从最后一天往前数，保证最新日期一定有一个。 */
internal fun axisTickIndices(count: Int, step: Int): List<Int> {
    if (count <= 0) return emptyList()
    val last = count - 1
    return (0 until count).filter { it == last || (last - it) % step == 0 }
}

/**
 * 轴标签层：标签独立于柱子排版，不再被单根柱子的窄宽度裁掉。
 *
 * 按「可用宽度 / 标签实际宽度」决定每隔几根标一次，并从最后一天往前数，
 * 保证最新日期一定有标签；放不下时宁可少标，也不让文字互相压住。
 */
@Composable
private fun AxisLabelRow(
    bars: List<ElectricBar>,
    color: Color,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        val widthPx = constraints.maxWidth
        val measurer = rememberTextMeasurer()
        val style = caption2Style()
        val gap = with(LocalDensity.current) { 6.dp.roundToPx() }
        // 先量出最宽的日期，再决定抽稀步长；只组合真正要显示的刻度，
        // 读屏也不会把 30 个日期全念一遍。
        val widest = remember(bars) {
            bars.maxOfOrNull { measurer.measure(it.label, style).size.width } ?: 0
        }
        val step = axisLabelStep(bars.size, widthPx, widest, gap)
        val ticks = remember(bars, step) { axisTickIndices(bars.size, step) }
        val slot = widthPx.toFloat() / bars.size.coerceAtLeast(1)

        Layout(
            content = {
                ticks.forEach { index ->
                    Text(
                        bars[index].label,
                        style = style,
                        color = color,
                        maxLines = 1,
                    )
                }
            },
            modifier = Modifier.fillMaxSize(),
        ) { measurables, constraints ->
            val placeables = measurables.map { it.measure(Constraints()) }
            layout(constraints.maxWidth, constraints.maxHeight) {
                var lastRight = Int.MIN_VALUE
                placeables.forEachIndexed { i, placeable ->
                    val center = ((ticks[i] + 0.5f) * slot).roundToInt()
                    val x = (center - placeable.width / 2)
                        .coerceIn(0, (constraints.maxWidth - placeable.width).coerceAtLeast(0))
                    if (x < lastRight + gap || x + placeable.width > constraints.maxWidth) {
                        return@forEachIndexed
                    }
                    placeable.place(x, 0)
                    lastRight = x + placeable.width
                }
            }
        }
    }
}