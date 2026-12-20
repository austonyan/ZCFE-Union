package com.union.campus.ui.screens.life

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ChevronLeft
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.X
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.union.campus.domain.TeachingBuilding
import com.union.campus.ui.prism.PrismAlpha
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismShape
import com.union.campus.ui.prism.SelectableOptionRow
import com.union.campus.ui.prism.PrismSnapSheet
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.caption1Style
import com.union.campus.ui.prism.caption2Style
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.pageTitleStyle
import com.union.campus.ui.prism.rememberPrismHaptics
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.prismPressScale
import com.union.campus.ui.prism.surfaceColorOf
import com.union.campus.ui.prism.withAlpha
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.PrismIconSize
import com.union.campus.ui.prism.PrismSection
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

// ---------------- 筛选栏 ----------------

internal val WeekdayLabels = listOf("一", "二", "三", "四", "五", "六", "日")

private val SectionPresets = listOf(
    "上午" to (1..4).toSet(),
    "下午" to (5..8).toSet(),
    "晚上" to (9..10).toSet(),
    "全天" to (1..10).toSet(),
)

internal fun LocalDate.toUtcMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun utcMillisToLocalDate(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

@Composable
internal fun DateFilterControl(
    weekday: String,
    dateText: String,
    isToday: Boolean,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = remember { PrismShape(Float.MAX_VALUE) }
    val accent = MaterialTheme.colorScheme.primary
    val dateInteraction = remember { MutableInteractionSource() }
    val haptics = rememberPrismHaptics()
    Surface(
        modifier = modifier.minimumInteractiveComponentSize(),
        shape = shape,
        color = surfaceColorOf(SurfaceLevel.Inset),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DateArrow(Lucide.ChevronLeft, "前一天", canGoBack, onBack)
            // 日期在上、周几在下；只有"今天"用主色高亮，不再写"今天"两个字。
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .clickable(
                        interactionSource = dateInteraction,
                        indication = LocalIndication.current,
                        role = Role.Button,
                        onClickLabel = "选择日期",
                        onClick = {
                            haptics.tap()
                            onClick()
                        },
                    )
                    .prismPressScale(dateInteraction)
                    .heightIn(min = 48.dp)
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    dateText,
                    style = caption1Style(),
                    color = if (isToday) accent else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    weekday,
                    style = caption2Style(),
                    color = if (isToday) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            DateArrow(Lucide.ChevronRight, "下一天", canGoForward, onForward)
        }
    }
}

@Composable
private fun DateArrow(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val haptics = rememberPrismHaptics()
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
            ) {
                haptics.tap()
                onClick()
            }
            .prismPressScale(interaction, enabled = enabled),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = if (enabled) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.withAlpha(PrismAlpha.Disabled)
            },
            modifier = Modifier.size(PrismIconSize.Chevron),
        )
    }
}

/** 实心/描边筛选胶囊；选中态可带 ✕ 直接清除。 */
@Composable
internal fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onClear: (() -> Unit)? = null,
    fillWidth: Boolean = false,
    toggleable: Boolean = false,
    accessibleLabel: String? = null,
) {
    val haptics = rememberPrismHaptics()
    val shape = remember { PrismShape(Float.MAX_VALUE) }
    val pillInteraction = remember { MutableInteractionSource() }
    val clearInteraction = remember { MutableInteractionSource() }
    val container = if (selected) MaterialTheme.colorScheme.secondaryContainer else surfaceColorOf(SurfaceLevel.Inset)
    val content = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        modifier = modifier.minimumInteractiveComponentSize(),
        shape = shape,
        color = container,
    ) {
        Row(
            modifier = if (fillWidth) Modifier.fillMaxWidth() else Modifier,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = caption1Style(),
                color = content,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                textAlign = if (fillWidth) TextAlign.Center else TextAlign.Start,
                modifier = Modifier
                    .then(if (fillWidth) Modifier.weight(1f) else Modifier)
                    .heightIn(min = 48.dp)
                    .clip(shape)
                    .then(
                        if (toggleable) {
                            // 节次多选：复选框角色，读屏能播报“已选中/未选中”，名称是“第 N 节”。
                            Modifier
                                .toggleable(
                                    value = selected,
                                    role = Role.Checkbox,
                                    interactionSource = pillInteraction,
                                    indication = LocalIndication.current,
                                ) {
                                    haptics.select()
                                    onClick()
                                }
                                .semantics {
                                    if (accessibleLabel != null) contentDescription = accessibleLabel
                                }
                        } else {
                            // 打开筛选面板的按钮：声明当前是“已筛选”还是“未筛选”。
                            Modifier
                                .clickable(
                                    interactionSource = pillInteraction,
                                    indication = LocalIndication.current,
                                    role = Role.Button,
                                ) {
                                    haptics.select()
                                    onClick()
                                }
                                .semantics {
                                    stateDescription = if (selected) "已筛选" else "未筛选"
                                }
                        },
                    )
                    .prismPressScale(pillInteraction)
                    .padding(
                        start = PrismSpace.Item,
                        end = if (onClear != null) 6.dp else PrismSpace.Item,
                        top = 8.dp,
                        bottom = 8.dp,
                    ),
            )
            if (onClear != null) {
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .semantics(mergeDescendants = true) {}
                        .clickable(
                            interactionSource = clearInteraction,
                            indication = LocalIndication.current,
                            role = Role.Button,
                        ) {
                            haptics.tap()
                            onClear()
                        }
                        .prismPressScale(clearInteraction),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Lucide.X,
                        contentDescription = "立即清除$label",
                        tint = content,
                        modifier = Modifier.size(PrismIconSize.Chevron),
                    )
                }
            }
        }
    }
}

// ---------------- 筛选面板 ----------------

/** 每次打开显式复制已提交值；关闭仅隐藏，保留退场中的可见内容。 */
internal class ClassroomFilterDraft<T>(initialValue: T) {
    var value by mutableStateOf(initialValue)
    var visible by mutableStateOf(false)
        private set

    fun open(committedValue: T) {
        value = committedValue
        visible = true
    }

    fun close() {
        visible = false
    }
}

/** 节次是多选草稿：面板内修改草稿，点击「应用筛选」后提交并关闭。 */
@Composable
internal fun SectionFilterSheet(
    visible: Boolean,
    draft: Set<Int>,
    onDraftChange: (Set<Int>) -> Unit,
    onApply: (List<Int>) -> Unit,
    onDismiss: () -> Unit,
) {
    PrismSnapSheet(visible = visible, onDismiss = onDismiss, paneTitle = SectionFilterTitle) {
        val motion = rememberPrismMotion()
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .animateContentSize(motion.defaultSpatial())
                .padding(horizontal = PrismSpace.Page, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
        ) {
            Text(SectionFilterTitle, style = pageTitleStyle())
            Text(
                "所选节次须同时空闲",
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SectionPresetFilters(draft = draft, onDraftChange = onDraftChange)
            listOf(1..5, 6..10).forEach { rowSections ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowSections.forEach { section ->
                        Box(Modifier.weight(1f)) {
                            FilterPill(
                                label = section.toString(),
                                selected = section in draft,
                                onClick = {
                                    onDraftChange(if (section in draft) draft - section else draft + section)
                                },
                                fillWidth = true,
                                toggleable = true,
                                accessibleLabel = "第 $section 节",
                            )
                        }
                    }
                }
            }
            Text(
                "清空仅修改本次选择，应用后生效；取消不更改筛选。",
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // 纵向操作区：主操作「应用筛选」整行在上，清空/取消在下并排；48dp 命中由按钮自带。
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PrismButton(
                    onClick = {
                        onApply(draft.sorted())
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("应用筛选")
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrismTextButton(
                        onClick = { onDraftChange(emptySet()) },
                        modifier = Modifier.weight(1f),
                    ) { Text("清空") }
                    PrismTextButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    ) { Text("取消") }
                }
            }
        }
    }
}

/** S7b: only the preset row changes; numbered sections and the explicit Apply action stay intact. */
@Composable
internal fun SectionPresetFilters(
    draft: Set<Int>,
    onDraftChange: (Set<Int>) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Q5：预设行并入自研 FilterPill（toggleable），与下方数字节次胶囊同一口径，不再用原生 Tonal 按钮。
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionPresets.forEach { (label, sections) ->
            FilterPill(
                label = label,
                selected = draft == sections,
                onClick = { onDraftChange(if (draft == sections) emptySet() else sections) },
                modifier = Modifier.weight(1f),
                fillWidth = true,
                toggleable = true,
            )
        }
    }
}

/** 教学楼是单选即时：点击一个选项立即生效并关闭面板。 */
@Composable
internal fun BuildingFilterSheet(
    visible: Boolean,
    buildings: List<TeachingBuilding>,
    selectedId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    PrismSnapSheet(visible = visible, onDismiss = onDismiss, paneTitle = BuildingFilterTitle) {
        val motion = rememberPrismMotion()
        val current = buildings.firstOrNull { it.dm == selectedId }
        val rest = buildings.filter { it.dm != selectedId }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .animateContentSize(motion.defaultSpatial())
                .padding(horizontal = PrismSpace.Page, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
        ) {
            Text(BuildingFilterTitle, style = pageTitleStyle())
            PrismGroupedList(Modifier.selectableGroup()) {
                BuildingSelectRow(
                    title = "全部教学楼",
                    selected = selectedId.isBlank(),
                    onClick = {
                        onSelect("")
                        onDismiss()
                    },
                )
            }
            if (current != null) {
                PrismGroupedList(Modifier.selectableGroup()) {
                    BuildingSelectRow(
                        title = current.name,
                        subtitle = current.campus.takeIf { it.isNotBlank() },
                        selected = true,
                        onClick = {
                            onSelect(current.dm)
                            onDismiss()
                        },
                    )
                }
            }
            rest.groupBy { it.campus.ifBlank { "其他校区" } }.forEach { (campus, list) ->
                // S5：校区分组走 PrismSection 单一实现（自带 T24/B8），不再手动叠 SectionHeader。
                PrismSection(title = campus) {
                    PrismGroupedList(Modifier.selectableGroup()) {
                        list.forEach { building ->
                            BuildingSelectRow(
                                title = building.name,
                                selected = false,
                                onClick = {
                                    onSelect(building.dm)
                                    onDismiss()
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 教学楼单选项行：对齐 RecordTable 规范模式——行带单选择义（Role.RadioButton），
 * 外层 PrismGroupedList 已补 selectableGroup；勾选图标对读屏隐藏以免重复朗读，
 * 视觉仍是原来的「未选箭头 / 选中对勾」，点选即生效并关闭面板（由 onClick 承担）。
 */
@Composable
private fun BuildingSelectRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    subtitle: String? = null,
) {
    // 单选行外观/语义/触觉统一走 SelectableOptionRow（外层已补 selectableGroup，点选即生效并关面板仍由 onClick 承担）。
    SelectableOptionRow(
        title = title,
        subtitle = subtitle,
        selected = selected,
        onClick = onClick,
    )
}

private const val SectionFilterTitle = "选择节次"
private const val BuildingFilterTitle = "选择教学楼"
