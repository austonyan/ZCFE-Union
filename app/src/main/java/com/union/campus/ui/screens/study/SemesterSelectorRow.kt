package com.union.campus.ui.screens.study

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.union.campus.ui.prism.PrismIconSize
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismSnapSheet
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.prismRecordGroup
import com.union.campus.ui.prism.prismRecordItems
import com.union.campus.ui.prism.bodyStyle
import com.union.campus.ui.prism.prismFocusRing
import com.union.campus.ui.prism.prismPressScale
import com.union.campus.ui.prism.prismShape
import com.union.campus.ui.prism.rememberPrismMotion

/**
 * 学期选择行（成绩/校历/培养方案共用）：显示当前学期，点开抽屉单选。
 * minHeight 48 保触摸，clip 与 focusRing 同用 GroupInner 圆角；长学期名允许两行。
 */
@Composable
fun SemesterSelectorRow(
    termTitle: String,
    pickerOpen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = rememberPrismMotion()
    val arrowAngle by animateFloatAsState(
        targetValue = if (pickerOpen) 180f else 0f,
        animationSpec = motion.defaultSpatial(),
        label = "semester-selector-arrow",
    )
    val interaction = remember { MutableInteractionSource() }
    val shape = prismShape(PrismShapeRole.GroupInner)
    androidx.compose.foundation.layout.Row(
        modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "选择学期，当前为 $termTitle"
            }
            .clip(shape)
            .prismPressScale(interaction)
            .prismFocusRing(interaction, shape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClickLabel = "选择学期",
                onClick = onClick,
            )
            .defaultMinSize(minHeight = 48.dp)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = termTitle,
            style = bodyStyle(),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Icon(
            Icons.Rounded.ArrowDropDown,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(PrismIconSize.Chevron).rotate(arrowAngle),
        )
    }
}

/**
 * 学期选择抽屉（成绩/校历/课表设置/培养方案共用外壳）：抽屉标题、列表内边距与
 * 单选分组语义收在一起，各屏只给数据、图标与点击副作用；[header] 供课表设置在
 * 列表上方放当前学期标签。选中判定与点击副作用仍由调用方决定。
 */
@Composable
fun <T> SemesterPickerSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    items: List<T>,
    leading: ImageVector,
    title: (T) -> String,
    detail: (T) -> String,
    selected: (T) -> Boolean,
    key: (T) -> String,
    onItemClick: (T) -> Unit,
    header: (@Composable () -> Unit)? = null,
) {
    PrismSnapSheet(visible = visible, onDismiss = onDismiss, paneTitle = "选择学期") {
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(horizontal = PrismSpace.Page, vertical = 8.dp)
                .prismRecordGroup(count = items.size, selectable = true),
        ) {
            if (header != null) {
                item(key = "current-semester-label") {
                    header()
                }
            }
            prismRecordItems(
                items = items,
                leading = leading,
                title = title,
                detail = detail,
                selected = selected,
                key = key,
                onItemClick = onItemClick,
            )
        }
    }
}
