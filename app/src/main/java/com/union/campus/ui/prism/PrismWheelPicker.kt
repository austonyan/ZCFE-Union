package com.union.campus.ui.prism

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** 滚轮行高下限：一行至少 44dp，1.0 倍字号下维持原来的手感。 */
private val WheelItemHeight = 44.dp

/** 常规高度下滚轮期望可见的行数。 */
private const val WheelRows = 5

/**
 * 滚轮行高：跟随系统字号放大。
 *
 * 居中行用 headline（17/22），2.0 倍字号时行高本身就是 44dp，固定 44dp 的行会把
 * 相邻文字压在一起、居中行也贴着上下边界；按实测行高 × 1.5 起算，2.0 倍时约 66dp。
 */
@Composable
private fun wheelItemHeight(): Dp {
    val density = LocalDensity.current
    val lineHeight = headlineStyle().lineHeight
    return maxOf(WheelItemHeight, with(density) { lineHeight.toDp() } * 1.5f)
}

/**
 * 当前项居中所需的顶部留白。
 *
 * 只由「实测视口高度」和「行高」决定：(viewportHeight - itemHeight) / 2。
 * 旧实现按固定的「五行 × 44dp」推算 88dp，视口被压到 166dp 时高亮带仍在真实中心，
 * 数字却偏下 27dp —— 所见值与保存值因此可能对不上。
 */
internal fun wheelLeadingPad(viewportHeightPx: Float, itemPx: Float): Float =
    ((viewportHeightPx - itemPx) / 2f).coerceAtLeast(0f)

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
    val itemHeight = wheelItemHeight()
    val density = LocalDensity.current
    val titleLine = pageTitleStyle().lineHeight
    val subtitleLine = footnoteStyle().lineHeight
    // 标题 + 说明 + 底部按钮的近似固定高度（字号已随系统放大），只用于判断
    // 「滚轮能不能完整放下」；放下就按剩余空间居中，放不下就整体滚动。
    val chromeHeight = with(density) {
        titleLine.toDp() + (if (subtitle.isNullOrBlank()) 0.dp else subtitleLine.toDp())
    } + 76.dp

    PrismSnapSheet(
        visible = visible,
        onDismiss = onDismiss,
        startAt = SnapSheetDefaults.Half,
        paneTitle = title,
        modifier = modifier,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // 极短窗口（横屏、分屏、大字号）：连「两行滚轮 + 标题 + 按钮」都放不下，
            // 这时让标题、滚轮和按钮一起滚动，当前值与保存按钮始终能滚到。
            // 空间够时按剩余高度收缩可见行数（居中留白按实测视口算），按钮保持贴底。
            val compact = maxHeight < itemHeight * 2 + chromeHeight
            val wheelHeight = itemHeight * 3
            // key 让滚轮跟着面板一起重置，避免「滚动 → 回写 draft → 又把轮盘滚回去」的自我打架。
            val wheel: @Composable () -> Unit = {
                key(visible) {
                    NumberWheel(
                        range = range,
                        selected = draft,
                        unit = unit,
                        onSelected = { draft = it },
                        itemHeight = itemHeight,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (compact) Modifier.height(wheelHeight) else Modifier),
                    )
                }
            }
            val buttons: @Composable () -> Unit = {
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
            }

            if (compact) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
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
                    Spacer(Modifier.height(8.dp))
                    wheel()
                    Spacer(Modifier.height(12.dp))
                    buttons()
                    Spacer(Modifier.height(12.dp))
                }
            } else {
                Column(
                    Modifier
                        .fillMaxSize()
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
                    // 定高滚轮在剩余空间里垂直居中、取消/保存按钮固定吸附底部：
                    // 标题贴顶、按钮贴底，中间用 weight 吃掉剩余高度并居中滚轮——半屏档与
                    // 全屏档下滚轮都稳定落在视觉中心，按钮也不会被滚轮高度顶得悬空。
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        wheel()
                    }
                    buttons()
                    Spacer(Modifier.height(12.dp))
                }
            }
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
    itemHeight: Dp = wheelItemHeight(),
    rows: Int = WheelRows,
) {
    val haptics = rememberPrismHaptics()
    val density = LocalDensity.current
    // 松手吸附的弹簧规格也走统一动效配置：减少动效时直接落位到整格。
    val motion = rememberPrismMotion()
    val itemPx = with(density) { itemHeight.toPx() }
    val lastIndex = range.last - range.first
    val maxOffset = lastIndex * itemPx
    val initialIndex = (selected - range.first).coerceIn(0, lastIndex)
    val offset = remember { Animatable(initialIndex * itemPx) }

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

    val currentValue = range.first + currentIndex
    val scope = rememberCoroutineScope()
    // 读屏调节直接吸附到目标格，不走弹簧：避免 TalkBack 把中间经过的每一格都播报一遍。
    fun snapToIndex(index: Int) {
        val target = index.coerceIn(0, lastIndex)
        scope.launch { offset.snapTo(target * itemPx) }
    }
    // 读屏动作可能连发：落点按「当前实际偏移」算，不用重组时捕获的旧下标。
    fun liveIndex(): Int = wheelIndexAt(offset.value, itemPx, lastIndex)

    BoxWithConstraints(
        modifier
            // 期望 5 行；父容器更矮（短窗口 / 大字号）时按实际高度收缩，
            // 居中留白与高亮带都以实测视口为准，不再假设视口就是「行数 × 行高」。
            .heightIn(max = itemHeight * rows)
            .fillMaxWidth()
            .clipToBounds()
            // 滚轮对外是一个「可调值」控件：clearAndSetSemantics 把 60 个 Text 收成一个节点，
            // 再用 progressBarRangeInfo + setProgress 让双指上下滑直接改值；
            // 「上一项/下一项」则给不支持调节手势的读屏留整格步进的入口。
            .clearAndSetSemantics {
                contentDescription = "数值滚轮"
                stateDescription = "$currentValue $unit"
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = currentValue.toFloat(),
                    range = range.first.toFloat()..range.last.toFloat(),
                    // 1..60 这类整数区间共 59 个间隔，步数扣除首尾两个端点。
                    steps = (lastIndex - 1).coerceAtLeast(0),
                )
                setProgress { target ->
                    snapToIndex(wheelIndexForValue(target, range.first, lastIndex))
                    true
                }
                customActions = listOf(
                    CustomAccessibilityAction("上一项") {
                        snapToIndex(wheelStepTarget(liveIndex(), -1, lastIndex))
                        true
                    },
                    CustomAccessibilityAction("下一项") {
                        snapToIndex(wheelStepTarget(liveIndex(), 1, lastIndex))
                        true
                    },
                )
            }
            // 跟手拖动 + 松手吸附：复用 PrismDragSnap 里的公共手势驱动。
            .followDrag(
                offset = offset,
                axis = Orientation.Vertical,
                bounds = 0f..maxOffset,
                dragSign = -1f,
            ) { velocity ->
                // 甩动时按速度多走一点，落点仍然吸附到整格。
                val target = wheelSnapIndex(offset.value, velocity, itemPx, lastIndex) * itemPx
                if (motion.enabled) {
                    offset.animateTo(target, motion.springSmooth(Spring.StiffnessMediumLow))
                } else {
                    // 减少动效：停掉可能还在跑的旧吸附，直接落到目标格。
                    offset.stop()
                    offset.snapTo(target)
                }
            },
    ) {
        // 实测视口高度：面板剩余空间不足时（短窗口、2.0 倍字号）可能小于「行数 × 行高」。
        val viewportHeightPx = if (constraints.hasBoundedHeight) {
            constraints.maxHeight.toFloat()
        } else {
            itemPx * rows
        }
        val leadingPad = wheelLeadingPad(viewportHeightPx, itemPx)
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
                layout(
                    placeable.width,
                    constraints.constrainHeight(viewportHeightPx.roundToInt()),
                ) {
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
): Int = wheelIndexAt(offsetPx - velocityPxPerSecond * DragFlickProjection, itemPx, lastIndex)

/** 读屏「上一项 / 下一项」的落点：整格步进，夹在区间内。 */
internal fun wheelStepTarget(index: Int, delta: Int, lastIndex: Int): Int =
    (index + delta).coerceIn(0, lastIndex)

/** 读屏 setProgress 的落点：把浮点目标值换成格子下标。 */
internal fun wheelIndexForValue(value: Float, first: Int, lastIndex: Int): Int =
    (value.roundToInt() - first).coerceIn(0, lastIndex)