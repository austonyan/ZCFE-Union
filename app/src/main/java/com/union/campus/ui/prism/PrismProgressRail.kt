package com.union.campus.ui.prism

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer

/** 引导流程进度轨：段数即步骤数，已完成段填充主色。 */
@Composable
fun PrismProgressRail(
    step: Int,
    total: Int,
    modifier: Modifier = Modifier,
    labels: List<String> = emptyList(),
) {
    val shape = prismShape(PrismHairlineRadius)
    val steps = total.coerceAtLeast(1)
    val current = step.coerceIn(1, steps)
    val currentLabel = labels.getOrNull(current - 1)
    // 段与标签只是装饰：整条轨合并成一个进度节点，读屏才知道「第几步 / 共几步」。
    val description = buildString {
        append("第 ")
        append(current)
        append(" 步，共 ")
        append(steps)
        append(" 步")
        if (!currentLabel.isNullOrBlank()) {
            append("，当前为")
            append(currentLabel)
        }
    }
    // 减少动效时 spec 退化为：段落颜色直接切换，不再逐段淡变。
    val motion = rememberPrismMotion()
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelStyle = footnoteStyle()
    Column(
        modifier.semantics(mergeDescendants = true) {
            // 百分比要与已填充段数一致：第 step 步即 step/steps 段已完成。
            // 起点用 0 而不是 1：1..steps 会把第 1 步读成 0%、第 2 步读成 25%，
            // 与「已填充 1/5、2/5 段」以及上面的「第 N 步，共 M 步」互相矛盾。
            progressBarRangeInfo = ProgressBarRangeInfo(
                current = current.toFloat(),
                range = 0f..steps.toFloat(),
            )
            contentDescription = description
        },
    ) {
        Row(
            Modifier.fillMaxWidth().clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            repeat(steps) { index ->
                val active = index < step
                val color by animateColorAsState(
                    targetValue = if (active) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceContainerHighest,
                    animationSpec = motion.defaultEffects(),
                    label = "progress-segment",
                )
                Box(
                    Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(shape)
                        .background(color),
                )
            }
        }
        if (labels.isNotEmpty()) {
            BoxWithConstraints(
                Modifier.fillMaxWidth().padding(top = 8.dp).clearAndSetSemantics {},
            ) {
                // Row 先逐个取整间距，再按整数像素分配各列；以最窄列决定是否折叠。
                val gapPx = with(density) { 6.dp.roundToPx() }
                val slotPx = (constraints.maxWidth - gapPx * (labels.size - 1)) / labels.size
                val compact = labels.any {
                    measurer.measure(it, labelStyle, softWrap = false).size.width > slotPx
                }
                if (compact) {
                    Text(
                        text = "第 $current/$steps 步" + currentLabel?.let { " · $it" }.orEmpty(),
                        style = labelStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        labels.forEachIndexed { index, label ->
                            Text(
                                text = label,
                                style = labelStyle,
                                color = if (index < step) MaterialTheme.colorScheme.onSurface else prismTextFaint(),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 状态色的小圆点。 */
@Composable
fun PrismStatusDot(
    color: Color,
    modifier: Modifier = Modifier,
    size: Int = 8,
) {
    Box(
        modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(color),
    )
}
