package com.union.campus.ui.prism

import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight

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
    PrismGroupedList(modifier) {
        entries.forEach { entry ->
            val rowModifier = if (onEntryClick != null) {
                Modifier.selectable(
                    selected = entry.selected,
                    role = Role.RadioButton,
                    onClick = { onEntryClick(entry) },
                )
            } else {
                Modifier
            }
            val amount = entry.amount?.takeIf { it.isNotBlank() }
            val rowTrailing: (@Composable () -> Unit)? = when {
                amount != null -> {
                    {
                        Text(
                            amount,
                            style = bodyStyle(),
                            fontWeight = FontWeight(600),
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
    }
}
