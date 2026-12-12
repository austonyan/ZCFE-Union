package com.union.campus.ui.prism

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt

/** 引导流程进度轨：段数即步骤数，已完成段填充主色。 */
@Composable
fun PrismProgressRail(
    step: Int,
    total: Int,
    modifier: Modifier = Modifier,
    labels: List<String> = emptyList(),
) {
    val density = LocalDensity.current
    val shape = remember(density.density) { PrismShape(2f * density.density) }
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
    // 减少动效时 spec 退化为 snap：段落颜色直接切换，不再逐段淡变。
    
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
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp).clearAndSetSemantics {},
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                labels.forEachIndexed { index, label ->
                    Text(
                        text = label,
                        style = footnoteStyle(),
                        color = if (index < step) MaterialTheme.colorScheme.onSurface
                        else prismTextFaint(),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** 顶部细进度条：用于表单页的轻量步骤提示。 */
@Composable
fun PrismStepBar(step: Int, total: Int, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val shape = remember(density.density) { PrismShape(2f * density.density) }
    val motion = rememberPrismMotion()
    val progress = animateFloatAsState(
        targetValue = step.toFloat() / total.coerceAtLeast(1) + 0.0001f,
        animationSpec = motion.defaultSpatial(),
        label = "step-progress",
    )
    val fill = MaterialTheme.colorScheme.primary
    Box(
        modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .drawBehind {
                // 与 fillMaxWidth(fraction) 相同的整数像素宽度及 PrismShape；不逐帧改约束/重测。
                val width = (size.width * progress.value.coerceIn(0f, 1f)).roundToInt().toFloat()
                if (width > 0f) {
                    // 原 Box 默认 TopStart；RTL 下仍从右侧开始，不把绘制优化变成方向变化。
                    val left = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
                    translate(left = left) {
                        drawOutline(shape.createOutline(Size(width, size.height), layoutDirection, this), fill)
                    }
                }
            },
    )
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
