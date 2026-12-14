package com.union.campus.ui.prism

import androidx.compose.foundation.background
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** 明细表的一行：左列时间/日期，中间细节，右列金额（没有就留空）。 */
data class PrismRecordEntry(
    val title: String,
    val detail: String,
    val amount: String? = null,
    val selected: Boolean = false,
    val key: String? = null,
)

/**
 * 用量/消费明细表：电费每日明细与洗浴订单共用一套行式表格。
 *
 * 时间在左、细节居中、金额右对齐；金额放在独立列，明细里不再重复「¥ 0.5」，
 * 两个页面的表格因此长得完全一致，后续新增消费类页面直接复用。
 *
 * 这里仍是「一次组合完」的整表实现，只适合行数固定的短列表（每日明细、房间选项）。
 * 会不断追加的长列表（分页消费记录、大量绑定选项）请用 [prismRecordItems]，
 * 把行交给调用方的 LazyColumn 逐项组合。
 * 已知截断登记：行标题/明细沿用 PrismRow 至多 2 行省略，2.0 倍字号下长文案会截断（本轮不改行为）。
 */
@Composable
fun PrismRecordTable(
    entries: List<PrismRecordEntry>,
    leading: ImageVector,
    modifier: Modifier = Modifier,
    onEntryClick: ((PrismRecordEntry) -> Unit)? = null,
    subtitleMaxLines: Int = 2,
    titleMaxLines: Int = 2,
) {
    // 整张表是一组：读屏按「第 N 项，共 M 项」播报；可点选时再补单选分组语义。
    PrismGroupedList(modifier.prismRecordGroup(entries.size, selectable = onEntryClick != null)) {
        entries.forEachIndexed { index, entry ->
            PrismRecordRowContent(
                entry = entry,
                leading = leading,
                index = index,
                onEntryClick = onEntryClick,
                subtitleMaxLines = subtitleMaxLines,
                titleMaxLines = titleMaxLines,
            )
        }
    }
}

/**
 * 明细表的单行：自带连接式分组的首尾圆角与容器底色，
 * 供 LazyColumn 这类惰性容器逐项组合——增长中的记录不必把整表一次组合完。
 *
 * @param index 行在列表中的位置，决定首尾用大外角
 * @param count 列表总行数（1 行时四角都是外角）
 */
@Composable
fun PrismRecordRow(
    entry: PrismRecordEntry,
    leading: ImageVector,
    modifier: Modifier = Modifier,
    index: Int = 0,
    count: Int = 1,
    onEntryClick: ((PrismRecordEntry) -> Unit)? = null,
    subtitleMaxLines: Int = 2,
    titleMaxLines: Int = 2,
) {
    val first = index <= 0
    val last = index >= count - 1
    val density = LocalDensity.current
    val outer = PrismShapeRole.GroupOuter * density.density
    val inner = PrismShapeRole.GroupInner * density.density
    // 连接角走连续圆角（与整表 PrismGroupedList 同源）；radius=0 为占位，实际由 corners 决定。
    val shape = PrismShape(
        0f,
        corners = floatArrayOf(
            if (first) outer else inner,
            if (first) outer else inner,
            if (last) outer else inner,
            if (last) outer else inner,
        ),
    )
    PrismRecordRowContent(
        entry = entry,
        leading = leading,
        index = index,
        onEntryClick = onEntryClick,
        subtitleMaxLines = subtitleMaxLines,
        titleMaxLines = titleMaxLines,
        modifier = modifier
            .fillMaxWidth()
            // 行间 2dp 连接间隙：首行不留上缝、末行不留底缝，等价于整表间距（整表实现见 PrismGroupedList 的 gap，同一 2dp 两种实现，勿写第三种）。
            .padding(top = if (first) 0.dp else 1.dp, bottom = if (last) 0.dp else 1.dp)
            .clip(shape)
            .background(surfaceColorOf(SurfaceLevel.Card)),
    )
}

/**
 * 惰性明细表：把行交给调用方的 LazyColumn 逐项组合。
 *
 * 行 key 取调用方给的稳定 id（订单号、选项 id），缺失时才退回下标，
 * 分页追加不会让已显示的行按位置重排；短列表也可以直接用（不再外套 verticalScroll）。
 */
fun <T> LazyListScope.prismRecordItems(
    items: List<T>,
    leading: ImageVector,
    title: (T) -> String,
    detail: (T) -> String = { "" },
    amount: (T) -> String? = { null },
    selected: (T) -> Boolean = { false },
    key: ((T) -> Any)? = null,
    onItemClick: ((T) -> Unit)? = null,
    subtitleMaxLines: Int = 2,
    titleMaxLines: Int = 2,
) {
    // key 在组合前一次算好：稳定 id 与下标混排，重复 id 退回下标，避免重复 key 崩溃。
    val keys = prismRecordKeys(items, key)
    itemsIndexed(
        items = items,
        key = { index, _ -> keys[index] },
    ) { index, item ->
        val motion = rememberPrismMotion()
        PrismRecordRow(
            entry = PrismRecordEntry(
                title = title(item),
                detail = detail(item),
                amount = amount(item),
                selected = selected(item),
            ),
            leading = leading,
            index = index,
            count = items.size,
            onEntryClick = if (onItemClick == null) {
                null
            } else {
                // 行对外只暴露自身条目，调用方拿到的仍是原始数据对象。
                { _: PrismRecordEntry -> onItemClick(item) }
            },
            subtitleMaxLines = subtitleMaxLines,
            titleMaxLines = titleMaxLines,
            // 分页追加项淡入、位移动画、移除淡出，与今天页/作业页同一规格。
            modifier = prismAnimateItem(Modifier, motion),
        )
    }
}

/**
 * 列表项入场/追加动画：新项淡入、位移动画、移除淡出。
 *
 * 淡入淡出用 effects，重排位移用 spatial；收口在组件层由
 * [prismRecordItems] 统一套用；系统关闭动效时由 [motion] 退化为 snap。
 */
@Suppress("ModifierFactoryExtensionFunction") // LazyItemScope 作用域内的 animateItem 规格封装，不是 Modifier 工厂。
internal fun LazyItemScope.prismAnimateItem(
    modifier: Modifier,
    motion: PrismMotionConfig,
): Modifier = modifier.animateItem(
    fadeInSpec = motion.defaultEffects(),
    placementSpec = motion.defaultSpatial(),
    fadeOutSpec = motion.defaultEffects(),
)

/**
 * 明细表的集合语义：集合数量 + 可点选时的单选分组。
 * 挂在承载 [prismRecordItems] 的 LazyColumn（或 Column）的 modifier 上，
 * 与整表 [PrismRecordTable] 的播报口径保持一致。
 */
fun Modifier.prismRecordGroup(count: Int, selectable: Boolean): Modifier =
    this
        .then(if (selectable) Modifier.selectableGroup() else Modifier)
        .semantics { collectionInfo = CollectionInfo(count, 1) }

/** 行的稳定 key：优先用调用方给的 id；重复或缺失时退回下标。 */
private fun <T> prismRecordKeys(items: List<T>, key: ((T) -> Any)?): List<Any> {
    if (key == null) return items.indices.toList()
    val seen = HashSet<Any>(items.size)
    return items.mapIndexed { index, item ->
        val explicit = key(item)
        if (seen.add(explicit)) explicit else index
    }
}

/** 行本体：集合位置、可点选时的单选语义与行内容；分组容器由调用方决定。 */
@Composable
private fun PrismRecordRowContent(
    entry: PrismRecordEntry,
    leading: ImageVector,
    index: Int,
    onEntryClick: ((PrismRecordEntry) -> Unit)?,
    subtitleMaxLines: Int,
    titleMaxLines: Int,
    modifier: Modifier = Modifier,
) {
    val click = onEntryClick
    val interaction = remember(entry.key, index) { MutableInteractionSource() }
    val haptics = rememberPrismHaptics()
    val rowModifier = modifier
        .semantics { collectionItemInfo = CollectionItemInfo(index, 1, 0, 1) }
        .then(
            if (click != null) {
                Modifier
                    .prismPressScale(interaction, target = PrismPressScale.CardRow)
                    .prismFocusRing(interaction, prismShape(PrismShapeRole.GroupInner))
                    .selectable(
                        selected = entry.selected,
                        interactionSource = interaction,
                        indication = LocalIndication.current,
                        role = Role.RadioButton,
                        onClick = {
                            haptics.select()
                            click(entry)
                        },
                    )
            } else {
                Modifier
            },
        )
    val amount = entry.amount?.takeIf { it.isNotBlank() }
    val rowTrailing: (@Composable () -> Unit)? = when {
        amount != null -> {
            {
                Text(
                    amount,
                    style = bodyEmphasizedStyle(),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        entry.selected -> {
            { PrismCheckMark(checked = true, modifier = Modifier.clearAndSetSemantics {}) }
        }
        else -> null
    }
    PrismRow(
        title = entry.title,
        subtitle = entry.detail,
        leading = { IconBadge(leading) },
        trailing = rowTrailing,
        modifier = rowModifier,
        subtitleMaxLines = subtitleMaxLines,
        titleMaxLines = titleMaxLines,
    )
}
