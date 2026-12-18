package com.union.campus.ui.prism

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Prism 骨架积木：把「加载态骨架」从通用大方块，推进到「贴合真实排版」。
 *
 * 全部基于已有 [PrismSkeleton]（扫光 / 静态灰块都由它统一处理），
 * 只负责用 Row/Column 拼出与内容相近的尺寸与结构，本身不新建扫光、无副作用。
 *
 * 横向边距约定（与 [PrismSkeletonList] 一致）：默认由页面外层提供
 * （[ScrollablePageColumn] 已加 [PrismSpace.Page]，列表 contentPadding 等），
 * 直接替换既有骨架时传 `horizontalPadding = 0.dp`，避免双层叠加。
 */

/** 页面级骨架容器：纵向排布 + 统一 [PrismSpace.Item] 区间距，按需加页边距与顶部留白。 */
@Composable
fun SkeletonPage(
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = PrismSpace.Page,
    topPadding: Dp = 8.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = horizontalPadding, end = horizontalPadding, top = topPadding)
            // 加载态：暴露不确定进度，读屏不会把骨架误当成空页面。
            .semantics(mergeDescendants = true) {
                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            },
        verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
        content = content,
    )
}

/**
 * 通用行骨架：模仿 [PrismRow] 的信息密度。
 *
 * @param leading 左侧 40dp 方形图标块（真实行多为图标 + 标题）。
 * @param lines   中间文字行数（首行约 0.55 宽 / 14dp，次行约 0.35 宽 / 12dp）。
 * @param trailing 右侧 32dp 小块（分数 / 动作 / 徽标占位）。
 */
@Composable
fun SkeletonRow(
    modifier: Modifier = Modifier,
    leading: Boolean = true,
    lines: Int = 2,
    trailing: Boolean = false,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (leading) {
            PrismSkeleton(
                modifier = Modifier.size(40.dp),
                corner = PrismIconBadgeRadius,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(lines.coerceAtLeast(0)) { index ->
                val widthFraction = when (index) {
                    0 -> 0.55f
                    1 -> 0.35f
                    else -> 0.30f
                }
                PrismSkeleton(
                    modifier = Modifier
                        .fillMaxWidth(widthFraction)
                        .height(if (index == 0) 14.dp else 12.dp),
                    corner = PrismCorner.Sm,
                )
            }
        }
        if (trailing) {
            PrismSkeleton(
                modifier = Modifier.size(32.dp),
                corner = PrismCorner.Sm,
            )
        }
    }
}

/** 卡片形状占位：整块卡片（概览卡、成绩条目卡、任意圆角容器）。 */
@Composable
fun SkeletonCard(
    modifier: Modifier = Modifier,
    height: Dp = 96.dp,
    corner: Float = PrismShapeRole.Card,
) {
    PrismSkeleton(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        corner = corner,
    )
}

/** 等宽卡片行：一行 [count] 个卡片块（指标卡、学分账本三列等）。 */
@Composable
fun SkeletonStatRow(
    modifier: Modifier = Modifier,
    count: Int = 2,
    height: Dp = 96.dp,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(PrismSpace.Item),
    ) {
        repeat(count.coerceAtLeast(1)) {
            PrismSkeleton(
                modifier = Modifier
                    .weight(1f)
                    .height(height),
                corner = PrismShapeRole.Card,
            )
        }
    }
}

/** 胶囊筛选行：一行 [count] 枚小胶囊（学期选择 / 成绩口径 / 档位筛选 chip）。 */
@Composable
fun SkeletonChipRow(
    modifier: Modifier = Modifier,
    count: Int = 3,
    chipWidth: Dp = 72.dp,
    height: Dp = 32.dp,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(count.coerceAtLeast(1)) {
            PrismSkeleton(
                modifier = Modifier
                    .width(chipWidth)
                    .height(height),
                corner = PrismPillRadius,
            )
        }
    }
}

/** 网格块：洗浴设备四列、课表格子等，列间距 / 行间距统一 8dp。 */
@Composable
fun SkeletonGrid(
    modifier: Modifier = Modifier,
    columns: Int = 4,
    rows: Int = 3,
    cellHeight: Dp = 56.dp,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(rows.coerceAtLeast(1)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(columns.coerceAtLeast(1)) {
                    PrismSkeleton(
                        modifier = Modifier
                            .weight(1f)
                            .height(cellHeight),
                        corner = PrismShapeRole.Card,
                    )
                }
            }
        }
    }
}

/**
 * 卡片内图表骨架：上部一条标题线（0.4 宽 / 14dp），下部若干等宽竖向柱体（高矮交替）。
 * 用于绩点尺、成绩分布、各类统计卡等图表位。
 */
@Composable
fun SkeletonChartCard(
    modifier: Modifier = Modifier,
    height: Dp = 160.dp,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .padding(PrismSpace.Card),
        verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
    ) {
        PrismSkeleton(
            modifier = Modifier
                .fillMaxWidth(0.4f)
                .height(14.dp),
            corner = PrismCorner.Sm,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            val barFractions = floatArrayOf(0.45f, 0.70f, 0.55f, 0.85f, 0.60f, 0.75f)
            barFractions.forEach { fraction ->
                PrismSkeleton(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(fraction),
                    corner = PrismCorner.Sm,
                )
            }
        }
    }
}

/** 卡片内多行正文占位：末行略短，接近真实文段的收尾。 */
@Composable
fun SkeletonTextLines(
    modifier: Modifier = Modifier,
    lines: Int = 3,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(lines.coerceAtLeast(0)) { index ->
            PrismSkeleton(
                modifier = Modifier
                    .fillMaxWidth(if (index == lines - 1) 0.6f else 1f)
                    .height(12.dp),
                corner = PrismCorner.Sm,
            )
        }
    }
}
