package com.union.campus.ui.screens.study

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.union.campus.domain.SemesterGradePoint
import com.union.campus.domain.formatCredits
import com.union.campus.ui.prism.GpaRulerBands
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismCopy
import com.union.campus.ui.prism.PrismLineChart
import com.union.campus.ui.prism.PrismLinePoint
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.PrismSegmented
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.footnoteStyle
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor

private const val METRIC_GPA = 0
private const val METRIC_WEIGHTED = 1

/**
 * 学业进展页的跨学期成绩趋势：默认画绩点，可一键切加权均分。
 *
 * 学分不画线，只作为每个点下的副标签（N 门 · X 学分）；缺口学期显示「未加载」并断开折线。
 * 数据来自页面同一次全学期有效成绩取数，本组件不触发任何网络请求。
 */
@Composable
fun GradeTrendSection(
    points: List<SemesterGradePoint>,
    loading: Boolean,
    partialFailure: Boolean,
    metricIndex: Int,
    onMetricChange: (Int) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val metric = if (metricIndex == METRIC_GPA) METRIC_GPA else METRIC_WEIGHTED
    val values = points.mapNotNull { it.metricValue(metric) }
    val hasValues = values.isNotEmpty()

    PrismSection(title = "成绩趋势", modifier = modifier) {
        PrismSegmented(
            options = listOf("绩点", "加权均分"),
            selectedIndex = metric,
            onSelect = onMetricChange,
            groupLabel = "成绩趋势指标",
        )
        if (partialFailure && hasValues) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "部分学期未加载",
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                PrismTextButton(onClick = onRetry) { Text("重试") }
            }
        }
        when {
            loading && points.isEmpty() -> Text(
                PrismCopy.Loading,
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            points.isEmpty() -> NullStatus(
                icon = Icons.AutoMirrored.Rounded.TrendingUp,
                title = "暂无成绩趋势",
                subtitle = "出成绩后可查看各学期走势",
            )

            !hasValues -> {
                // 全部缺口 = 本学期列表都取数失败；有成功学期但没有该指标可折算成绩时
                // 只提示该指标暂无数据，不误报成网络不可用。
                val allFailed = points.all { it.failed }
                NullStatus(
                    icon = Icons.AutoMirrored.Rounded.TrendingUp,
                    title = if (allFailed) "成绩趋势暂不可用" else "暂无可展示的成绩",
                    subtitle = if (allFailed) "请检查教务连接后重试" else "该指标暂无可折算成绩",
                    action = if (allFailed) {
                        { PrismTextButton(onClick = onRetry) { Text("重试") } }
                    } else {
                        null
                    },
                )
            }

            else -> {
                val yRange = gradeTrendYRange(metric, values)
                PrismLineChart(
                    points = points.map { point ->
                        PrismLinePoint(
                            label = point.label,
                            value = point.metricValue(metric),
                            detail = if (point.failed) {
                                "未加载"
                            } else {
                                "${point.courseCount} 门 · ${formatCredits(point.earnedCredits)} 学分"
                            },
                        )
                    },
                    yRange = yRange,
                    yTicks = gradeTrendYTicks(metric, yRange),
                    bandEdges = if (metric == METRIC_GPA) {
                        listOf(
                            0f,
                            GpaRulerBands.Medium / GpaRulerBands.Max,
                            GpaRulerBands.Excellent / GpaRulerBands.Max,
                            1f,
                        )
                    } else {
                        emptyList()
                    },
                    valueFormat = { value -> formatTrendValue(metric, value) },
                    description = gradeTrendDescription(metric, points),
                )
                if (values.size == 1) {
                    Text(
                        "仅一个学期，暂无趋势",
                        style = footnoteStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun SemesterGradePoint.metricValue(metricIndex: Int): Double? =
    if (metricIndex == METRIC_GPA) gpa else weightedAverage

/**
 * 绩点固定 0–4；加权均分按实际值取动态区间，向 10 的整数倍取整并留出边距，兜底 0–100。
 * 动态区间至少 20 分跨度，避免单学期/相邻学期挤成一条平线。
 */
internal fun gradeTrendYRange(metricIndex: Int, values: List<Double>): ClosedFloatingPointRange<Double> {
    if (metricIndex == METRIC_GPA) return 0.0..GpaRulerBands.Max.toDouble()
    val finite = values.filter { it.isFinite() }
    if (finite.isEmpty()) return 0.0..100.0
    val min = finite.min()
    val max = finite.max()
    val span = max - min
    val pad = if (span < 10.0) 5.0 else (span * 0.15).coerceAtLeast(5.0)
    var lower = (floor((min - pad) / 10.0) * 10.0).coerceAtLeast(0.0)
    var upper = (ceil((max + pad) / 10.0) * 10.0).coerceAtMost(100.0)
    if (upper - lower < 20.0) {
        val center = (lower + upper) / 2.0
        lower = (center - 10.0).coerceAtLeast(0.0)
        upper = (center + 10.0).coerceAtMost(100.0)
        if (upper - lower < 20.0) {
            if (lower <= 0.0) upper = 20.0 else lower = 80.0
        }
    }
    return lower..upper
}

internal fun gradeTrendYTicks(metricIndex: Int, range: ClosedFloatingPointRange<Double>): List<Double> =
    if (metricIndex == METRIC_GPA) {
        // 与绩点尺的 2/3 分档对齐，色带边界上有刻度。
        listOf(0.0, GpaRulerBands.Medium.toDouble(), GpaRulerBands.Excellent.toDouble(), GpaRulerBands.Max.toDouble())
    } else {
        listOf(range.start, (range.start + range.endInclusive) / 2.0, range.endInclusive).distinct()
    }

private fun formatTrendValue(metricIndex: Int, value: Double): String =
    String.format(Locale.ROOT, if (metricIndex == METRIC_GPA) "%.2f" else "%.1f", value)

private fun gradeTrendDescription(metricIndex: Int, points: List<SemesterGradePoint>): String {
    val metric = if (metricIndex == METRIC_GPA) "绩点" else "加权均分"
    return buildString {
        append("成绩趋势折线图，指标：").append(metric)
        append("，共 ").append(points.size).append(" 个学期。")
        points.forEach { point ->
            append(point.label).append("：")
            val value = point.metricValue(metricIndex)
            when {
                point.failed -> append("未加载")
                value == null -> append("暂无成绩")
                else -> {
                    append(formatTrendValue(metricIndex, value))
                    append("，").append(point.courseCount).append(" 门，")
                    append(formatCredits(point.earnedCredits)).append(" 学分")
                }
            }
            append("；")
        }
    }
}