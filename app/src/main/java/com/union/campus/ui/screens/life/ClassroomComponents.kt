package com.union.campus.ui.screens.life

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.union.campus.domain.FreeClassroom
import com.union.campus.domain.TeachingBuilding
import com.union.campus.ui.prism.CardHeader
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismAlpha
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismSkeleton
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.SectionHeader
import com.union.campus.ui.prism.bodyStyle
import com.union.campus.ui.prism.caption2Style
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.rememberPrismHaptics
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.ui.prism.withAlpha
import com.union.campus.ui.prism.PrismSectionHeaderPadding
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.surfaceColorOf
import com.union.campus.ui.prism.PrismIconSize

// ---------------- 列表与状态 ----------------

private const val ClassroomColumns = 10

/** 只检查实际绘制的 10 节；短列表缺失项与显式 null 一样都是未知。 */
internal fun hasUnknownClassroomSections(sections: List<Boolean?>): Boolean =
    (1..ClassroomColumns).any { sections.getOrNull(it - 1) == null }

internal fun allClassroomSectionsFree(sections: List<Boolean?>): Boolean =
    (1..ClassroomColumns).all { sections.getOrNull(it - 1) == true }

/**
 * 节次方块配色与尺寸集中在这里：
 * 空闲 = 白底 + 描边、有课 = onSurface 28% 灰、我的冲突 = 主色、未知 = 描边空心。
 * 登记例外：2dp 微方块圆角属数据图元，不走卡片圆角档。
 */
private object ClassroomCellStyle {
    val Size: Dp = 10.dp
    val Gap: Dp = 2.dp
    val Corner: Dp = 2.dp
    val BorderWidth: Dp = 1.dp

    /** 占用/未知的对比描边：10dp 方块本身太小，靠描边补到 3:1。occupiedAlpha 为数据格专用例外（K4）。 */
    val ContrastBorderWidth: Dp = 1.5.dp
    const val OccupiedAlpha = 0.28f
}

private enum class ClassroomCellState { Free, Occupied, Mine, Unknown }

/** 读屏用的状态名：状态色含义不变，只把颜色翻成文字。 */
private fun ClassroomCellState.label(): String = when (this) {
    ClassroomCellState.Free -> "空闲"
    ClassroomCellState.Occupied -> "有课"
    ClassroomCellState.Mine -> "我的课"
    ClassroomCellState.Unknown -> "未知"
}

private fun sectionState(sections: List<Boolean?>, mySections: Set<Int>, section: Int): ClassroomCellState {
    // 「我的冲突」只在“这间空着、但我这一节有课”时才算（见 redesign-classroom 4.7、图例 hasMine），
    // 占用节次仍按「有课」显示，否则整节的所有方块都会变成主色、空闲/占用信息被抹掉。
    val free = sections.getOrNull(section - 1) ?: return ClassroomCellState.Unknown
    return when {
        free && section in mySections -> ClassroomCellState.Mine
        free -> ClassroomCellState.Free
        else -> ClassroomCellState.Occupied
    }
}

/** 整条节次的状态摘要：每节的状态由下面的逐节操作展开。 */
private fun sectionSummary(sections: List<Boolean?>, mySections: Set<Int>): String {
    val states = (1..ClassroomColumns).map { sectionState(sections, mySections, it) }
    val free = states.count { it == ClassroomCellState.Free }
    val occupied = states.count { it == ClassroomCellState.Occupied }
    val mine = states.count { it == ClassroomCellState.Mine }
    val unknown = states.count { it == ClassroomCellState.Unknown }
    return buildList {
        add("共 $ClassroomColumns 节")
        add("空闲 $free 节")
        if (occupied > 0) add("有课 $occupied 节")
        if (mine > 0) add("我的课 $mine 节")
        if (unknown > 0) add("未知 $unknown 节")
    }.joinToString("，")
}

@Composable
internal fun ClassroomLegend(
    showFree: Boolean,
    showOccupied: Boolean,
    showMine: Boolean,
    showUnknown: Boolean,
) {
    FlowRow(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(PrismSpace.Item),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (showFree) LegendItem(ClassroomCellState.Free, "空闲")
        if (showOccupied) LegendItem(ClassroomCellState.Occupied, "有课")
        if (showMine) LegendItem(ClassroomCellState.Mine, "我的课")
        if (showUnknown) LegendItem(ClassroomCellState.Unknown, "未知")
    }
}

@Composable
private fun LegendItem(state: ClassroomCellState, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ClassroomCell(state)
        Text(label, style = caption2Style(), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 节次表头：1…10 与下方方块同宽、居中。 */
@Composable
internal fun SectionNumbersHeader(modifier: Modifier = Modifier) {
    // 节次数字是固定方块上的文字：按 dp 锁死（除以实际 fontScale），不随系统字号撑出方块。
    // 登记例外（Q7）：有效 8sp 低于最小注记 11sp，为固定方块对齐豁免；横距 = 页面边距 + 本内边距，方块右缘与行内方块对齐。
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(0.01f)
    val numberStyle = caption2Style().copy(
        fontSize = (8f / fontScale).sp,
        lineHeight = (10f / fontScale).sp,
    )
    Row(
        modifier
            .fillMaxWidth()
            .clearAndSetSemantics {}
            .padding(horizontal = PrismSpace.Card, vertical = 4.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(ClassroomCellStyle.Gap)) {
            for (section in 1..ClassroomColumns) {
                Box(
                    Modifier.width(ClassroomCellStyle.Size),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        section.toString(),
                        style = numberStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
internal fun ClassroomList(
    groups: List<Pair<TeachingBuilding, List<FreeClassroom>>>,
    singleBuilding: Boolean,
    filtered: Boolean,
    filterLabel: String,
    mySections: Set<Int>,
    onCellClick: (FreeClassroom, Int) -> Unit,
) {
    val motion = rememberPrismMotion()
    // 登记例外（Q6/C3）：LazyColumn 无法套用非懒 PrismGroupedList 的整组测量，
    // 故保留首尾 20dp 圆角 + 发丝分隔的逐项形状；节奏与底色已对齐统一口径。
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = PrismSpace.Bottom),
    ) {
        groups.forEach { (building, rooms) ->
            if (!singleBuilding) {
                item(key = "building-${building.dm}") {
                    SectionHeader(
                        building.name,
                        Modifier
                            .animateItem(
                                fadeInSpec = motion.defaultEffects(),
                                placementSpec = motion.defaultSpatial(),
                                fadeOutSpec = motion.fastEffects(),
                            ),
                    )
                }
            }
            rooms.groupBy { it.type.ifBlank { "其他教室" } }.forEach { (type, list) ->
                item(key = "type-${building.dm}-$type") {
                    val modifier = Modifier.animateItem(
                        fadeInSpec = motion.defaultEffects(),
                        placementSpec = motion.defaultSpatial(),
                        fadeOutSpec = motion.fastEffects(),
                    )
                    if (singleBuilding) {
                        SectionHeader(type, modifier)
                    } else {
                        TypeHeader(type, modifier)
                    }
                }
                val sorted = list.sortedBy { it.name }
                itemsIndexed(sorted, key = { index, room -> "${building.dm}-$type-$index-${room.name}" }) { index, room ->
                    // item 里只能有一个根节点，行和分隔线要包在 Column 里。
                    val topCorner = if (index == 0) PrismShapeRole.Card.dp else 0.dp
                    val bottomCorner = if (index == sorted.lastIndex) PrismShapeRole.Card.dp else 0.dp
                    Column(
                        Modifier
                            .animateItem(
                                fadeInSpec = motion.defaultEffects(),
                                placementSpec = motion.defaultSpatial(),
                                fadeOutSpec = motion.fastEffects(),
                            )
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(topStart = topCorner, topEnd = topCorner, bottomStart = bottomCorner, bottomEnd = bottomCorner))
                            .background(surfaceColorOf(SurfaceLevel.Card)),
                    ) {
                        ClassroomRow(
                            room = room,
                            filtered = filtered,
                            filterLabel = filterLabel,
                            mySections = mySections,
                            onCellClick = { section -> onCellClick(room, section) },
                        )
                        if (index < sorted.lastIndex) RoomDivider()
                    }
                }
            }
        }
    }
}

/** 房间之间的细分隔线：从文字端缩进，和分组列表的观感一致。 */
@Composable
private fun RoomDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp)
            .height(Dp.Hairline)
            .background(MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.DividerSoft)),
    )
}

@Composable
private fun TypeHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        title,
        // Q6：与单楼栋 SectionHeader 同字体/同节奏（headline + T24/B8），两形态一致。
        style = headlineStyle(),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .fillMaxWidth()
            .padding(PrismSectionHeaderPadding),
    )
}

@Composable
private fun ClassroomRow(
    room: FreeClassroom,
    filtered: Boolean,
    filterLabel: String,
    mySections: Set<Int>,
    onCellClick: (Int) -> Unit,
) {
    if (filtered) {
        Row(
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 64.dp)
                .padding(horizontal = PrismSpace.Card, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.MeetingRoom, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(PrismIconSize.Row))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    room.name,
                    style = bodyStyle(),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(
                        seatText(room).takeIf { it.isNotBlank() },
                        "$filterLabel · 空闲",
                    ).joinToString(" · "),
                    style = caption2Style(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    } else {
        // 窄屏（可用宽 < 300dp）时把节次方块组移到教室名下一行，避免名称被方块挤成两行；
        // 方块组仍是同一个 SectionCells 容器，命中区与横向映射原样保留。
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .padding(horizontal = PrismSpace.Card, vertical = 8.dp),
        ) {
            if (maxWidth >= 300.dp) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            room.name,
                            style = bodyStyle(),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            seatText(room),
                            style = caption2Style(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    SectionCells(
                        sections = room.sections,
                        mySections = mySections,
                        onCellClick = onCellClick,
                    )
                }
            } else {
                Column(Modifier.fillMaxWidth()) {
                    Text(
                        room.name,
                        style = bodyStyle(),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        seatText(room),
                        style = caption2Style(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    SectionCells(
                        sections = room.sections,
                        mySections = mySections,
                        onCellClick = onCellClick,
                    )
                }
            }
        }
    }
}

internal fun seatText(room: FreeClassroom): String =
    room.capacity.trim().takeIf { it.isNotBlank() }?.let { "$it 座" } ?: ""

/** 10 个节次方块；整条可点，按横坐标定位节次（10dp 单块不适合做触控目标）。 */
@Composable
private fun SectionCells(
    sections: List<Boolean?>,
    mySections: Set<Int>,
    onCellClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberPrismHaptics()
    val motion = rememberPrismMotion()
    val density = LocalDensity.current
    val stepPx = with(density) { (ClassroomCellStyle.Size + ClassroomCellStyle.Gap).toPx() }
    val currentClick by rememberUpdatedState(onCellClick)
    var pressedSection by remember { mutableIntStateOf(0) }
    val cellsWidth = ClassroomCellStyle.Size * ClassroomColumns +
        ClassroomCellStyle.Gap * (ClassroomColumns - 1)
    Box(
        modifier = modifier
            .width(cellsWidth)
            // 整条 48dp 命中区：触屏按横坐标定位节次，非触屏用下面的 customActions 逐节操作。
            .height(48.dp)
            .pointerInput(ClassroomColumns) {
                detectTapGestures(
                    onPress = { offset ->
                        val section = (offset.x / stepPx).toInt() + 1
                        if (section in 1..ClassroomColumns) {
                            pressedSection = section
                            val released = tryAwaitRelease()
                            pressedSection = 0
                            if (released) {
                                haptics.tap()
                                currentClick(section)
                            }
                        }
                    },
                )
            }
            .semantics(mergeDescendants = true) {
                // 读屏拿不到横坐标手势，用状态摘要 + 逐节具名操作提供相同信息与动作。
                contentDescription = sectionSummary(sections, mySections)
                customActions = (1..ClassroomColumns).map { section ->
                    CustomAccessibilityAction(
                        "第 $section 节，${sectionState(sections, mySections, section).label()}",
                    ) {
                        currentClick(section)
                        true
                    }
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(ClassroomCellStyle.Gap)) {
            for (section in 1..ClassroomColumns) {
                val state = sectionState(sections, mySections, section)
                val scale by animateFloatAsState(
                    targetValue = if (pressedSection == section) 0.98f else 1f,
                    animationSpec = motion.fastSpatial(),
                    label = "classroom-cell-press",
                )
                ClassroomCell(state, Modifier.scale(scale))
            }
        }
    }
}

@Composable
private fun ClassroomCell(state: ClassroomCellState, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(ClassroomCellStyle.Corner)
    val base = Modifier
        .size(ClassroomCellStyle.Size)
        .then(modifier)
    // 状态色含义不变：空闲=白底描边、有课=灰底、我的课=主色、未知=虚线空心。
    // 10dp 方块上的占用与未知改为更高对比的描边/纹理，保证非文本图形达到 3:1。
    // 颜色在组合期取好：drawBehind 的 lambda 不是可组合上下文，读不到 MaterialTheme。
    val strongOutline = MaterialTheme.colorScheme.onSurfaceVariant
    when (state) {
        ClassroomCellState.Free -> Box(
            base
                .clip(shape)
                // 登记（Q9）：空闲方块保留 surfaceContainerLowest，本轮不改色，待真机深色验明暗方向。
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .border(
                    ClassroomCellStyle.BorderWidth,
                    MaterialTheme.colorScheme.outline,
                    shape,
                ),
        )

        ClassroomCellState.Occupied -> Box(
            base
                .clip(shape)
                .background(MaterialTheme.colorScheme.onSurface.withAlpha(ClassroomCellStyle.OccupiedAlpha))
                .border(
                    ClassroomCellStyle.ContrastBorderWidth,
                    strongOutline,
                    shape,
                ),
        )

        ClassroomCellState.Mine -> Box(
            base
                .clip(shape)
                .background(MaterialTheme.colorScheme.primary),
        )

        ClassroomCellState.Unknown -> Box(
            base.drawBehind {
                drawRoundRect(
                    color = strongOutline,
                    cornerRadius = CornerRadius(ClassroomCellStyle.Corner.toPx()),
                    style = Stroke(
                        width = ClassroomCellStyle.ContrastBorderWidth.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(2.dp.toPx(), 1.5.dp.toPx()),
                        ),
                    ),
                )
            },
        )
    }
}

@Composable
internal fun FailureRow(
    count: Int,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    failedBuildings: List<String> = emptyList(),
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "$count 栋查询失败",
                style = caption2Style(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (failedBuildings.isNotEmpty()) {
                Text(
                    failedBuildings.joinToString("、"),
                    style = caption2Style(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        PrismTextButton(onClick = onRetry) { Text("重试失败教学楼") }
    }
}

@Composable
internal fun FilteredEmptyState(onClear: () -> Unit) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        NullStatus(
            icon = Icons.Rounded.MeetingRoom,
            title = "暂无符合条件的教室",
            subtitle = ClassroomEmptySubtitle,
        )
        PrismButton(filled = false, onClick = onClear) { Text("清除筛选") }
    }
}

@Composable
internal fun NoClassroomsState(
    allBuildings: Boolean,
) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        NullStatus(
            icon = Icons.Rounded.CalendarMonth,
            title = if (allBuildings) "暂无教室数据" else "该教学楼暂无教室数据",
            subtitle = ClassroomEmptySubtitle,
        )
    }
}

private const val ClassroomEmptySubtitle = "更换日期、节次或教学楼"

@Composable
internal fun AllFreeCard(
    roomCount: Int,
    allBuildings: Boolean,
    dateText: String,
    onShowDetails: () -> Unit,
) {
    PrismCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(PrismSpace.Card),
    ) {
        CardHeader("全天空闲")
        Spacer(Modifier.height(4.dp))
        Text(
            "$dateText · ${if (allBuildings) "已查询" else "本楼"} $roomCount 间教室",
            style = subheadlineStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        PrismTextButton(onClick = onShowDetails) { Text("查看教室列表") }
    }
}

@Composable
internal fun ClassroomSkeleton() {
    Column(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "教室列表正在加载"
                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            },
    ) {
        SectionNumbersHeader()
        // 登记例外：骨架条 4f 微圆角与节次方块 2dp 同步，属数据格镜像尺寸，不走卡片圆角档。
        repeat(3) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PrismSpace.Card, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PrismSkeleton(
                        Modifier
                            .fillMaxWidth(0.62f)
                            .height(12.dp),
                        corner = PrismShapeRole.GroupInner,
                    )
                    PrismSkeleton(
                        Modifier
                            .fillMaxWidth(0.28f)
                            .height(12.dp),
                        corner = 4f,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(ClassroomCellStyle.Gap)) {
                    repeat(ClassroomColumns) {
                        PrismSkeleton(
                            Modifier.size(ClassroomCellStyle.Size),
                            corner = 2f,
                        )
                    }
                }
            }
        }
    }
}
