package com.union.campus.ui.screens.life

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.union.campus.domain.ElectricStats
import com.union.campus.ui.prism.LocalPrismDark
import com.union.campus.ui.prism.PrismAlpha
import com.union.campus.ui.prism.PrismAnimatedText
import com.union.campus.ui.prism.PrismMotion
import com.union.campus.ui.prism.PrismSpec
import com.union.campus.ui.prism.PrismShape
import com.union.campus.ui.prism.prismTextFaint
import com.union.campus.ui.prism.prismTextMuted
import com.union.campus.ui.prism.caption2Style
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.rememberPrismHaptics
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.withAlpha
import com.union.campus.ui.prism.caption1Style
import androidx.compose.ui.unit.Constraints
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
            "暂无用量记录",
            style = footnoteStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier,
        )
        return
    }

    // L17：真实峰值与绘图分母分开。actualMax 只用于文案/读屏汇总（全零区间就是 0），
    // scaleMax 仅用于柱高归一化（全零时回退 1.0，避免除零，也不再让标题凭空显示「峰值 1」）。
    val (actualMax, scaleMax) = electricChartScale(bars)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.withAlpha(PrismAlpha.Hint)
    // 登记例外（K4）：仅必要柱体局部提高 alpha；装饰网格仍用 Hint，不改全局 PrismAlpha.Hint。
    val inactiveBarAlpha = if (LocalPrismDark.current) PrismAlpha.Hint else 0.75f
    // 轴标签/数值标签是文字：不叠二次 alpha；网格线与柱体仍是上面的非文字 alpha。
    val labelColor = prismTextMuted()
    val valueColor = prismTextFaint()
    val haptics = rememberPrismHaptics()
    val motion = rememberPrismMotion()
    val density = LocalDensity.current
    // 图表是固定尺寸例外：180dp 绘图区与 20dp 轴带都是按 dp 算死的，
    // 标签字号按 dp 锁死（除以实际 fontScale），系统字号拉到 2.0 也不会把日期/数值撑出轴带。
    // 登记例外（Q7）：有效字号可低于 Caption2 的 11sp 下限，为固定尺寸图表豁免。
    val chartFontScale = density.fontScale.coerceAtLeast(0.01f)
    val chartLabelStyle = caption2Style().copy(
        fontSize = (11f / chartFontScale).sp,
        lineHeight = (14f / chartFontScale).sp,
    )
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
    val chartSummary = electricChartSummary(bars, valueSuffix, valueFormat, activeIndex)

    Column(modifier.fillMaxWidth()) {
        // 视觉部分（柱高、轴标签、数值标签）对读屏只报一句汇总：
        // 逐条数据不逐个朗读，避免 30 根柱子各念一遍。
        Column(
            Modifier
                .fillMaxWidth()
                .clearAndSetSemantics {
                    contentDescription = chartSummary
                    liveRegion = LiveRegionMode.Polite
                    if (activeBar != null) {
                        // 日期和读数已在摘要中；极值只需指明对应哪一项。
                        val point = when (activeBar) {
                            bars.maxByOrNull { it.value } -> "，峰值"
                            bars.minByOrNull { it.value } -> "，最低"
                            else -> ""
                        }
                        stateDescription = "第 ${activeIndex + 1}/${bars.size} 项$point"
                    }
                    customActions = buildList {
                        if (activeIndex == null || activeIndex > 0) {
                            add(CustomAccessibilityAction("查看上一项") {
                                selected = adjacentElectricBar(activeIndex, bars.size, -1)
                                true
                            })
                        }
                        if (activeIndex == null || activeIndex < bars.lastIndex) {
                            add(CustomAccessibilityAction("查看下一项") {
                                selected = adjacentElectricBar(activeIndex, bars.size, 1)
                                true
                            })
                        }
                    }
                },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PrismAnimatedText(
                    text = "峰值 ${electricChartValue(actualMax, valueSuffix, valueFormat)}",
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                if (activeBar != null) {
                    PrismAnimatedText(
                        text = "${activeBar.label} · ${electricChartValue(activeBar.value, valueSuffix, valueFormat)}",
                        style = caption1Style(),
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
                                if (bar.value > 0.0) {
                                    AnimatedContent(
                                        targetState = electricChartValue(bar.value, valueSuffix, valueFormat),
                                        transitionSpec = { PrismSpec.fadeContentTransform(motion) },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = "electric-bar-value",
                                    ) { text ->
                                        Text(
                                            text,
                                            style = chartLabelStyle,
                                            color = valueColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Clip,
                                        )
                                    }
                                }
                            }
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .background(
                                        if (activeIndex == index) barColor.withAlpha(PrismAlpha.ContainerTint)
                                        else Color.Transparent,
                                    ),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                val target = (bar.value / scaleMax).toFloat().coerceIn(0f, 1f)
                                val animation = remember { Animatable(0f) }
                                var entered by remember { mutableStateOf(false) }
                                val tint by animateColorAsState(
                                    targetValue = if (activeIndex == index) barColor
                                    else barColor.withAlpha(inactiveBarAlpha),
                                    animationSpec = motion.defaultEffects(),
                                    label = "electric-bar-color",
                                )
                                LaunchedEffect(target, motion) {
                                    // 仅首次入场逐根生长；切换用量/费用时直接平滑过渡。
                                    // 柱高是 spatial 规格；配置变化取消旧动画，关闭动效时立即 snap。
                                    val firstEntry = !entered
                                    entered = true
                                    if (motion.enabled && firstEntry && index > 0) {
                                        // 首次入场的柱间错峰：步进统一走 PrismMotion.ChartStagger，
                                        // 这是等待多久的时长语义，不入格；数据切换不再重复等待。
                                        kotlinx.coroutines.delay(
                                            (index.toLong() * PrismMotion.ChartStagger).coerceAtMost(180L),
                                        )
                                    }
                                    animation.animateTo(
                                        targetValue = target,
                                        animationSpec = motion.defaultSpatial(),
                                    )
                                }
                                Box(
                                    Modifier
                                        .fillMaxWidth(0.56f)
                                        .fillMaxHeight(animation.value)
                                        .clip(barShape)
                                        .background(
                                            tint,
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
}

/**
 * 图表的两个量：真实峰值与绘图分母。
 *
 * [Pair.first] 是数据里的真实最大值（负值按 0 处理），标题与读屏汇总都用它；
 * [Pair.second] 只用于柱高归一化，全零区间回退 1.0——否则「峰值 1 度/1.00 元」
 * 会和读屏里的 0 自相矛盾。
 */
internal fun electricChartScale(bars: List<ElectricBar>): Pair<Double, Double> {
    val actualMax = bars.maxOfOrNull { it.value }?.coerceAtLeast(0.0) ?: 0.0
    return actualMax to (actualMax.takeIf { it > 0.0 } ?: 1.0)
}

/**
 * 图表汇总：读屏一次听完「共几项 + 峰值 + 最低 + 当前」，
 * 不再逐根朗读柱高与轴标签。空数据由调用方提前返回，这里仅兜底。
 */
internal fun electricChartSummary(
    bars: List<ElectricBar>,
    valueSuffix: String,
    valueFormat: (Double) -> String,
    activeIndex: Int? = null,
): String {
    if (bars.isEmpty()) return "柱状图，暂无用量数据"
    val peak = bars.maxByOrNull { it.value } ?: return "柱状图，暂无用量数据"
    val low = bars.minByOrNull { it.value } ?: return "柱状图，暂无用量数据"
    val text = StringBuilder("柱状图，共 ${bars.size} 项")
    text.append("，峰值 ${electricChartValue(peak.value, valueSuffix, valueFormat)}（${peak.label}）")
    // 只有一个数据点时峰谷同一根，不重复播报。
    if (low !== peak) {
        text.append("，最低 ${electricChartValue(low.value, valueSuffix, valueFormat)}（${low.label}）")
    }
    val active = activeIndex?.let { bars.getOrNull(it) }
    if (active != null && active !== peak && active !== low) {
        text.append("，当前 ${active.label} ${electricChartValue(active.value, valueSuffix, valueFormat)}")
    }
    return text.toString()
}

/** 可见数值标签与读屏共用格式：度数空格分隔，费用改用币符前缀。 */
private fun electricChartValue(value: Double, suffix: String, valueFormat: (Double) -> String): String =
    if (suffix == "元") "¥${valueFormat(value)}" else "${valueFormat(value)} $suffix".trimEnd()

internal fun adjacentElectricBar(current: Int?, count: Int, direction: Int): Int? {
    if (count <= 0) return null
    if (current == null) return if (direction < 0) count - 1 else 0
    return (current + direction).coerceIn(0, count - 1)
}

private fun indexAt(x: Float, width: Int, count: Int): Int {
    if (width <= 0 || count <= 0) return 0
    return (x / width * count).toInt().coerceIn(0, count - 1)
}

/** 横轴最多显示几个刻度：再多就只标整数周/整数天，避免密到读不出。 */
internal const val MAX_AXIS_LABELS = 8

/**
 * 在 `[0, count-1]` 上均匀取 [labels] 个下标，且一定包含首尾。
 *
 * 日期轴不能像「只从最后一天往前数」那样把左侧留空：本函数让首日与最新日
 * 都成为刻度，中间按 `(count-1)/(labels-1)` 取整，因此相邻间隔最多只差一格，
 * 视觉上等距、左右对称。取整可能产生重复下标，用 distinct 去重。
 */
internal fun axisTickIndicesEven(count: Int, labels: Int): List<Int> {
    if (count <= 0) return emptyList()
    if (count == 1) return listOf(0)
    val n = labels.coerceIn(2, count)
    val span = count - 1
    return (0 until n)
        .map { i -> (span.toFloat() * i / (n - 1)).roundToInt() }
        .distinct()
}

/**
 * 轴标签层：标签独立于柱子排版，不再被单根柱子的窄宽度裁掉。
 *
 * 先按「最宽标签 + 间隙」算出当前宽度真正放得下几张，再让刻度覆盖
 * 第一天到最后一天并沿整条横轴均匀铺开：首尾贴边、左右对称，不会被
 * 右侧裁掉，也不会像旧实现那样左侧空一大段。窄屏放不下时自动减少数量。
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
        // 轴标签与柱状图同属固定尺寸例外：按 dp 锁死，2.0 倍系统字号也不会压字或溢出 20dp 轴带（Q7 豁免登记同上）。
        val axisFontScale = LocalDensity.current.fontScale.coerceAtLeast(0.01f)
        val style = caption2Style().copy(
            fontSize = (11f / axisFontScale).sp,
            lineHeight = (14f / axisFontScale).sp,
        )
        val gap = with(LocalDensity.current) { 6.dp.roundToPx() }
        // 先量出最宽的日期。按「最宽标签 + 间隙」算当前宽度能放几张：
        // 这个上限同时把首尾两张也计入，保证不靠裁掉端点来换空间。
        val widest = remember(bars) {
            bars.maxOfOrNull { measurer.measure(it.label, style).size.width } ?: 0
        }
        val maxFit = if (widest <= 0) {
            MAX_AXIS_LABELS
        } else {
            ((widthPx - widest).coerceAtLeast(0) / (widest + gap).coerceAtLeast(1)) + 1
        }
        val labelCount = maxFit.coerceIn(1, minOf(MAX_AXIS_LABELS, bars.size))
        // 只组合真正要显示的刻度，读屏也不会把 30 个日期全念一遍。
        val ticks = remember(bars, labelCount) {
            axisTickIndicesEven(bars.size, labelCount)
        }

        Layout(
            content = {
                ticks.forEach { index ->
                    Text(
                        bars[index].label,
                        style = style,
                        color = color,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                    )
                }
            },
            modifier = Modifier.fillMaxSize(),
        ) { measurables, constraints ->
            val placeables = measurables.map { it.measure(Constraints()) }
            layout(constraints.maxWidth, constraints.maxHeight) {
                if (placeables.isEmpty()) return@layout
                val totalWidth = constraints.maxWidth
                val count = bars.size
                if (placeables.size == 1) {
                    val only = placeables.first()
                    only.place(((totalWidth - only.width) / 2).coerceAtLeast(0), 0)
                    return@layout
                }
                // 与柱子同一坐标系：柱子按 weight(1f) 均分槽位，第 tick 根柱子的
                // 中心 = (tick + 0.5) / count × 宽度。标签就压在这个中心上，
                // 7 天全标时也逐根对齐，不再整体偏移对不齐。
                var lastRight = Int.MIN_VALUE
                placeables.forEachIndexed { i, placeable ->
                    val tick = ticks.getOrElse(i) { i }
                    val center = (tick + 0.5f) / count * totalWidth
                    val x = (center - placeable.width / 2f).roundToInt()
                        .coerceIn(0, (totalWidth - placeable.width).coerceAtLeast(0))
                    // 理论间距已由 maxFit 保证；这里只兜底极端字体缩放下的压字。
                    if (x < lastRight + gap) return@forEachIndexed
                    placeable.place(x, 0)
                    lastRight = x + placeable.width
                }
            }
        }
    }
}
