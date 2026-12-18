package com.union.campus.ui.screens.study

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.union.campus.domain.CourseCell
import com.union.campus.domain.TimetableSchedule
import com.union.campus.domain.TimetableScheduleConfig
import com.union.campus.ui.prism.LocalPrismDark
import com.union.campus.ui.prism.PrismAlpha
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.PrismSpec
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.courseInfoLabelStyle
import com.union.campus.ui.prism.courseInfoTimeStyle
import com.union.campus.ui.prism.courseInfoTitleStyle
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.prismCourseOnContainer
import com.union.campus.ui.prism.prismShape
import com.union.campus.ui.prism.prismTextMuted
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.ui.prism.surfaceColorOf
import com.union.campus.ui.prism.withAlpha
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 课表与今天页共用的纯信息浮卡。只由来源页的临时状态承载，不入返回栈、不恢复课程快照。
 * 原生 Dialog 负责模态焦点、外部点击与返回键，Surface 沿用 Prism 对话框的卡面与窗口阴影。
 */
@Composable
fun CourseInfoDialog(
    cell: CourseCell,
    config: TimetableScheduleConfig,
    onDismiss: () -> Unit,
) {
    val motion = rememberPrismMotion()
    val scope = rememberCoroutineScope()
    val visibility = remember { MutableTransitionState(!motion.enabled) }
    LaunchedEffect(Unit) { visibility.targetState = true }

    fun close() {
        if (!visibility.targetState) return
        visibility.targetState = false
        scope.launch {
            if (motion.enabled) snapshotFlow { visibility.isIdle && !visibility.currentState }.first { it }
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = ::close,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val dark = LocalPrismDark.current
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        DisposableEffect(window, dark) {
            // 只播 Prism 转场，避免平台窗口动画叠加；减少动效时也不会残留一层窗口淡入。
            window?.setWindowAnimations(0)
            window?.setDimAmount(if (dark) PrismAlpha.ScrimDark else PrismAlpha.ScrimLight)
            onDispose { }
        }
        BoxWithConstraints {
            // 不给 Dialog 根节点加外边距/铺满屏幕：可点击外部区域必须仍由原生窗口识别。
            val cardWidth = minOf(300.dp, (maxWidth - PrismSpace.Page * 2).coerceAtLeast(0.dp))
            val cardHeight = minOf(400.dp, (maxHeight - PrismSpace.SectionHeaderTop * 2).coerceAtLeast(0.dp))
            AnimatedVisibility(
                visibleState = visibility,
                enter = PrismSpec.dialogEnter(motion),
                exit = PrismSpec.dialogExit(motion),
            ) {
                Surface(
                    modifier = Modifier
                        .width(cardWidth)
                        .heightIn(max = cardHeight)
                        .semantics {
                            paneTitle = "课程信息"
                            isTraversalGroup = true
                            dismiss { close(); true }
                        },
                    shape = prismShape(PrismShapeRole.Hero),
                    color = surfaceColorOf(SurfaceLevel.Card),
                ) {
                    Column(
                        Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = PrismSpace.Card, vertical = PrismSpace.CourseInfoVertical),
                    ) {
                        val time = remember(cell, config) { courseInfoTimeText(cell, config) }
                        CourseInfoHeader(cell.name.ifBlank { "—" }, time, prismCourseOnContainer(cell.name))
                        Spacer(Modifier.height(6.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(PrismSpace.Item),
                        ) {
                            Text(
                                text = courseInfoScheduleText(cell),
                                style = footnoteStyle(),
                                color = prismTextMuted(),
                                modifier = Modifier.weight(1f).alignByBaseline().semantics { traversalIndex = 2f },
                            )
                            val weeks = cell.weeks.ifBlank { "—" }
                            Text(
                                text = weeks,
                                style = footnoteStyle(),
                                color = prismTextMuted(),
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f).alignByBaseline().clearAndSetSemantics {
                                    contentDescription = "上课周次，$weeks"
                                    traversalIndex = 3f
                                },
                            )
                        }
                        Spacer(Modifier.height(PrismSpace.Card))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(PrismSpace.Card),
                        ) {
                            CourseInfoField("教室", cell.location, 4f, Modifier.weight(1f))
                            CourseInfoField("教师", cell.teacher, 5f, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * 首行实测扣除时段宽度，后续行恢复全宽，等价于预览的右浮动时间，而非把长课名锁在窄列。
 * 同一 TextMeasurer 同时测字与绘字，色带不参与测量：左伸 8dp，止于前四个 Unicode 字符的实测宽。
 */
@Composable
private fun CourseInfoHeader(name: String, time: String?, courseColor: Color) {
    val textMeasurer = rememberTextMeasurer()
    val titleStyle = courseInfoTitleStyle()
    val timeStyle = courseInfoTimeStyle()
    val titleColor = MaterialTheme.colorScheme.onSurface
    val dark = LocalPrismDark.current
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = constraints.maxWidth.coerceAtLeast(1)
        val gap = with(density) { PrismSpace.Item.roundToPx() }
        val timeInset = with(density) { 4.dp.roundToPx() }
        val timeLayout = time?.let { textMeasurer.measure(it, timeStyle, softWrap = false) }
        val prefixEnd = name.offsetByCodePoints(0, minOf(4, name.codePointCount(0, name.length)))
        val prefixLayout = textMeasurer.measure(name.substring(0, prefixEnd), titleStyle, softWrap = false)
        val prefixWidth = prefixLayout.getLineRight(0) - prefixLayout.getLineLeft(0)
        val firstWidth = width - (timeLayout?.size?.width?.plus(gap) ?: 0)
        // 极大字号/窄屏放不下前四字时，课程名整体落到时间下方，不挤碎四字色带或覆盖时段。
        val titleTop = if (timeLayout != null && firstWidth < prefixWidth) timeLayout.size.height + timeInset * 2 else 0
        val leadingWidth = if (titleTop > 0) width else firstWidth.coerceAtLeast(1)
        val constrained = textMeasurer.measure(name, titleStyle, constraints = Constraints(maxWidth = leadingWidth))
        val firstEnd = constrained.getLineEnd(0)
        val firstLine = textMeasurer.measure(
            name.substring(0, firstEnd).trimEnd('\n', '\r'),
            titleStyle,
            softWrap = false,
        )
        val remaining = name.substring(firstEnd).takeIf { it.isNotEmpty() }?.let {
            textMeasurer.measure(it, titleStyle, constraints = Constraints(maxWidth = width))
        }
        val titleHeight = firstLine.size.height + (remaining?.size?.height ?: 0)
        val headerHeight = maxOf(titleTop + titleHeight, (timeLayout?.size?.height ?: 0) + timeInset)
        val bandInset = with(density) { 8.dp.toPx() }
        val bandCorner = with(density) { PrismShapeRole.PressedControl.dp.toPx() }
        val bandAlpha = if (dark) PrismAlpha.CourseTitleBandDark else PrismAlpha.CourseTitleBandLight
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(with(density) { headerHeight.toDp() })
                .semantics {
                    // 绘制由两段实测布局组成；完整名称作为一个标题朗读，避免拆段重复或漏字。
                    contentDescription = name
                    heading()
                    traversalIndex = 0f
                },
        ) {
            val band = Path().apply {
                addRoundRect(
                    RoundRect(
                        left = -bandInset,
                        top = titleTop.toFloat(),
                        right = prefixWidth,
                        bottom = (titleTop + titleHeight).toFloat(),
                        topLeftCornerRadius = CornerRadius(bandCorner),
                        bottomLeftCornerRadius = CornerRadius(bandCorner),
                    ),
                )
            }
            drawPath(
                band,
                Brush.horizontalGradient(
                    listOf(courseColor.withAlpha(bandAlpha), courseColor.withAlpha(0f)),
                    startX = -bandInset,
                    endX = prefixWidth,
                ),
            )
            drawText(firstLine, color = titleColor, topLeft = Offset(0f, titleTop.toFloat()))
            remaining?.let {
                drawText(it, color = titleColor, topLeft = Offset(0f, (titleTop + firstLine.size.height).toFloat()))
            }
        }
        if (time != null) {
            Text(
                text = time,
                style = timeStyle,
                color = courseColor,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 4.dp).semantics { traversalIndex = 1f },
            )
        }
    }
}

@Composable
private fun CourseInfoField(label: String, rawValue: String, order: Float, modifier: Modifier = Modifier) {
    val value = rawValue.ifBlank { "—" }
    Column(modifier.clearAndSetSemantics { contentDescription = "$label，$value"; traversalIndex = order }) {
        Text(label, style = courseInfoLabelStyle(), color = prismTextMuted())
        Spacer(Modifier.height(2.dp))
        Text(value, style = subheadlineStyle(), color = MaterialTheme.colorScheme.onSurface)
    }
}

private fun CourseCell.hasValidSectionRange(): Boolean =
    startSection in 1..TimetableSchedule.MAX_SECTION && endSection in startSection..TimetableSchedule.MAX_SECTION

internal fun courseInfoSectionsText(cell: CourseCell): String = when {
    !cell.hasValidSectionRange() -> cell.sections.ifBlank { "—" }
    cell.startSection == cell.endSection -> "第 ${cell.startSection} 节"
    else -> "第 ${cell.startSection}–${cell.endSection} 节"
}

internal fun courseInfoScheduleText(cell: CourseCell): String =
    listOf(dayName(cell.day), courseInfoSectionsText(cell)).filter { it.isNotBlank() }.joinToString("　")

internal fun courseInfoTimeText(cell: CourseCell, config: TimetableScheduleConfig): String? =
    if (!cell.hasValidSectionRange()) null else TimetableSchedule.courseSchedule(cell, config)
        ?.takeIf { it.start.isNotBlank() && it.end.isNotBlank() && it.start < it.end }
        ?.let { "${it.start}–${it.end}" }
