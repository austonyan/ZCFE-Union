package com.union.campus.ui.prism

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 数值滚轮底部面板：一个可拖动的定高列表 + 中央选中带，选定后一次回写。
 *
 * 选项多时不再平铺按钮（60 个分钟胶囊会撑爆一行），滚轮只占 5 行高度，
 * 相邻项按距离淡化，松手后弹簧回位到最近一格。
 *
 * @param range 可选的整数区间
 * @param value 打开面板时的当前值
 * @param unit 单位，用于拼「10 分钟」「20 度」
 */
@Composable
fun PrismNumberWheelSheet(
    visible: Boolean,
    title: String,
    unit: String,
    range: IntRange,
    value: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    confirmLabel: String = "保存",
) {
    val current = value.coerceIn(range.first, range.last)
    // 每次打开都从外部当前值起算，未保存的草稿不跨次保留。
    var draft by remember(visible) { mutableIntStateOf(current) }

    PrismSnapSheet(
        visible = visible,
        onDismiss = onDismiss,
        startAt = SnapSheetDefaults.Half,
        paneTitle = title,
        modifier = modifier,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Text(title, style = pageTitleStyle())
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(12.dp))
            // key 让滚轮跟着面板一起重置，避免「滚动 → 回写 draft → 又把轮盘滚回去」的自我打架。
            key(visible) {
                NumberWheel(
                    range = range,
                    selected = draft,
                    unit = unit,
                    onSelected = { draft = it },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PrismTextButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("取消", maxLines = 1)
                }
                PrismButton(
                    onClick = { onConfirm(draft) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(confirmLabel, maxLines = 1)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/**
 * 滚轮本体：不用 LazyColumn + snapFlingBehavior，而是自己持有像素偏移。
 *
 * 这样「选中的是哪一格」只由 [offset] 除以行高决定，不依赖吸附实现里
 * contentPadding 的坐标系差异；拖动直接改偏移，松手按速度预判后弹簧回位到整格。
 */
@Composable
private fun NumberWheel(
    range: IntRange,
    selected: Int,
    unit: String,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    itemHeight: Dp = 44.dp,
    rows: Int = 5,
) {
    val haptics = rememberPrismHaptics()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val itemPx = with(density) { itemHeight.toPx() }
    val lastIndex = range.last - range.first
    val maxOffset = lastIndex * itemPx
    val initialIndex = (selected - range.first).coerceIn(0, lastIndex)
    val offset = remember { Animatable(initialIndex * itemPx) }
    // 上下各留 rows/2 行空白，偏移为整格时当前项正好落在可视区中间。
    val leadingPad = itemPx * (rows / 2)

    val currentIndex by remember {
        derivedStateOf { wheelIndexAt(offset.value, itemPx, lastIndex) }
    }
    var emitted by remember { mutableIntStateOf(initialIndex) }
    LaunchedEffect(currentIndex) {
        if (currentIndex != emitted) {
            emitted = currentIndex
            haptics.tap()
            onSelected(range.first + currentIndex)
        }
    }

    Box(
        modifier
            .height(itemHeight * rows)
            .clipToBounds()
            .semantics {
                contentDescription = "数值选择，当前 ${range.first + currentIndex} $unit"
            }
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { delta ->
                    scope.launch {
                        offset.snapTo((offset.value - delta).coerceIn(0f, maxOffset))
                    }
                },
                onDragStopped = { velocity ->
                    // 甩动时按速度多走一点，落点仍然吸附到整格。
                    val target = wheelSnapIndex(offset.value, velocity, itemPx, lastIndex)
                    scope.launch {
                        offset.animateTo(
                            target * itemPx,
                            spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        )
                    }
                },
            ),
    ) {
        // 中央选中带画在最下层，不参与手势。
        Box(
            Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(itemHeight)
                .background(
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    RoundedCornerShape(14.dp),
                ),
        )
        Column(
            Modifier.layout { measurable, constraints ->
                // 整列 60 行，按需绘制可见的几行；offsets 由 offset 平移。
                val placeable = measurable.measure(
                    constraints.copy(minHeight = 0, maxHeight = Int.MAX_VALUE),
                )
                layout(placeable.width, constraints.maxHeight) {
                    val shift = (leadingPad - offset.value).roundToInt()
                    placeable.placeRelative(0, shift)
                }
            },
        ) {
            range.forEachIndexed { index, value ->
                val centered = index == currentIndex
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(itemHeight),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "$value $unit",
                        style = if (centered) headlineStyle() else bodyStyle(),
                        color = if (centered) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                alpha = (1f - abs(index - currentIndex) * 0.22f).coerceIn(0.35f, 1f),
                            )
                        },
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** 当前偏移对应第几格：四舍五入到最近一行，再夹到区间内。 */
internal fun wheelIndexAt(offsetPx: Float, itemPx: Float, lastIndex: Int): Int =
    (offsetPx / itemPx).roundToInt().coerceIn(0, lastIndex)

/** 松手后的落点：按甩动速度多走一点，再吸附到整格。 */
internal fun wheelSnapIndex(
    offsetPx: Float,
    velocityPxPerSecond: Float,
    itemPx: Float,
    lastIndex: Int,
): Int = wheelIndexAt(offsetPx - velocityPxPerSecond * FLICK_PROJECTION, itemPx, lastIndex)

private const val FLICK_PROJECTION = 0.12f