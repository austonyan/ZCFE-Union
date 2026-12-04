package com.union.campus.ui.prism

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 筛选芯片：中性未选中、secondaryContainer/onSecondaryContainer 配对选中；
 * 禁用态统一用 onSurface 12% 底色与 38% 内容色，不再叠加第二层选中透明度。
 * 预留勾选位置，切换不会改变宽度；按压沿用统一的 motion / haptics。
 */
@Composable
fun PrismChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptics = rememberPrismHaptics()
    val motion = rememberPrismMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val radius by animateFloatAsState(
        targetValue = when {
            pressed && enabled -> PrismShapeRole.PressedControl
            selected -> PrismShapeRole.SelectedControl
            else -> 24f
        },
        animationSpec = motion.springSnappy(),
        label = "chip-shape",
    )
    val pill = prismShape(radius)
    val container by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.Track)
            selected -> MaterialTheme.colorScheme.secondaryContainer
            else -> surfaceColorOf(SurfaceLevel.Inset)
        },
        animationSpec = motion.tween(PrismMotion.Fast),
        label = "chip-container",
    )
    val content by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.Disabled)
            selected -> MaterialTheme.colorScheme.onSecondaryContainer
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = motion.tween(PrismMotion.Fast),
        label = "chip-content",
    )
    WithPressLook(PressLook.Tint) {
        Surface(
            modifier = modifier
                .prismPressScale(interactionSource, target = 0.97f, enabled = enabled)
                .minimumInteractiveComponentSize()
                .clip(pill)
                // 单选筛选语义：TalkBack 读作「单选按钮，已选中/未选中」。
                // 调用方在外层 Row 上补 Modifier.selectableGroup() 即可获得分组语义。
                .selectable(
                    selected = selected,
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    enabled = enabled,
                    role = Role.RadioButton,
                    onClick = {
                        // 保持原行为：已选中的 chip 再次点击不重复触发。
                        if (enabled && !selected) {
                            haptics.select()
                            onClick()
                        }
                    },
                ),
            shape = pill,
            color = container,
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(Modifier.size(14.dp)) {
                    if (selected) Icon(Icons.Rounded.Check, null, tint = content, modifier = Modifier.size(14.dp))
                }
                Text(
                    text = label,
                    style = caption1Style(),
                    color = content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * 行内数值胶囊：开关开启时贴在开关旁边，只显示当前值（如「10 分钟」）。
 *
 * 和筛选用的 [PrismChip] 区分开：这里是动作入口而不是单选项，右侧带展开箭头，
 * 语义是按钮，点击打开底部的数值滚轮；高度压在 32dp，不改变同一分组里开关行的行高。
 */
@Composable
fun PrismValueChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptics = rememberPrismHaptics()
    val content = if (enabled) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.Disabled)
    }
    // 触控区按 48dp 算，视觉仍是 32dp 的小胶囊：多出来的 8dp 在上下，不撑高开关行。
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(prismShape(24f))
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = "修改",
                onClick = {
                    haptics.tap()
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = prismShape(24f),
            color = if (enabled) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.Track)
            },
        ) {
            Row(
                Modifier.padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = text,
                    style = caption1Style(),
                    color = content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/** Prism 滑杆：主色轨道 + 等宽数值，松手时给一次轻触感。 */
@Composable
fun PrismSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    enabled: Boolean = true,
) {
    val haptics = rememberPrismHaptics()
    val state = remember { SliderState(value = value, steps = steps, trackRange = valueRange) }
    LaunchedEffect(value) { if (state.value != value) state.value = value }
    Slider(
        state = state,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        onValueChangeFinished = { haptics.tap() },
        colors = SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.primary,
            activeTrackColor = MaterialTheme.colorScheme.primary,
            activeTickColor = MaterialTheme.colorScheme.onPrimary.withAlpha(PrismAlpha.Grip),
            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            inactiveTickColor = MaterialTheme.colorScheme.outlineVariant,
        ),
    )
}

/** 原生 Expressive 加载指示；减少动效时保留静态环，strokeWidth 控制静态环线宽。 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PrismLoadingIndicator(
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    strokeWidth: Dp = 2.dp,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val motion = rememberPrismMotion()
    if (!motion.enabled) {
        // A static partial ring retains the loading signal without an infinite animation.
        CircularProgressIndicator(
            progress = { 0.75f },
            modifier = modifier.size(size).clearAndSetSemantics {
                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            },
            color = color,
            strokeWidth = strokeWidth,
        )
        return
    }
    LoadingIndicator(
        modifier = modifier.size(size),
        color = color,
    )
}

@Composable
fun PrismLoadingBlock(
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(72.dp).clip(prismShape(PrismShapeRole.Hero))
                .background(MaterialTheme.colorScheme.secondaryContainer)
                // 加载块把 label 作为进度描述，读屏能听到"正在加载什么"。
                .semantics { if (!label.isNullOrBlank()) contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            PrismLoadingIndicator(size = 28.dp, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 统一错误态：图标 + 说明 + 次要重试按钮，替代各页面自行拼的文字块。 */
@Composable
fun PrismErrorState(
    message: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    retryText: String = "重试",
    onRetry: (() -> Unit)? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(72.dp).clip(prismShape(PrismShapeRole.Hero))
                .background(MaterialTheme.colorScheme.errorContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(32.dp),
            )
        }
        Text(
            text = message,
            style = subheadlineStyle(),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        if (!hint.isNullOrBlank()) {
            Text(
                text = hint,
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (onRetry != null) {
            PrismButton(filled = false, onClick = onRetry) { Text(retryText) }
        }
        if (action != null) {
            action()
        }
    }
}

/** 内容入场：60ms 步进 + 轻微上浮；系统关闭动画时直接展示。 */
@Composable
fun PrismReveal(
    visible: Boolean,
    index: Int = 0,
    content: @Composable () -> Unit,
) {
    val motion = rememberPrismMotion()
    if (!motion.enabled) {
        if (visible) content()
        return
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(motion.tween(PrismMotion.Standard, delayMillis = 50 * index)) +
            slideInVertically(motion.tween(PrismMotion.Standard, delayMillis = 50 * index)) { it / 3 },
        exit = fadeOut(motion.tween(PrismMotion.Fast)),
    ) {
        content()
    }
}

/** 单值选项，用于锁定延迟等单选设置。 */
data class PrismOption(
    val key: String,
    val label: String,
    val subtitle: String? = null,
)

@Composable
fun PrismOptionSheet(
    visible: Boolean,
    title: String,
    options: List<PrismOption>,
    selectedKey: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    subtitle: String? = null,
) {
    val haptics = rememberPrismHaptics()
    PrismSnapSheet(visible = visible, onDismiss = onDismiss, paneTitle = title) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, style = pageTitleStyle(), modifier = Modifier.semantics { heading() })
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            PrismGroupedList(modifier = Modifier.selectableGroup()) {
                options.forEach { option ->
                    val selected = option.key == selectedKey
                    PrismRow(
                        title = option.label,
                        subtitle = option.subtitle,
                        modifier = Modifier.selectable(
                            selected = selected,
                            role = Role.RadioButton,
                            onClick = {
                                haptics.select()
                                onSelect(option.key)
                                onDismiss()
                            },
                        ),
                        trailing = if (selected) {
                            {
                                PrismCheckMark(checked = true, modifier = Modifier.clearAndSetSemantics {})
                            }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }
}

/** Prism 下拉字段：外观与 PrismTextField 一致，点整块打开选项。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrismDropdownField(
    label: String,
    options: List<String>,
    selected: String?,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    supportingText: String? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val canExpand = enabled && options.isNotEmpty()
    ExposedDropdownMenuBox(
        expanded = expanded && canExpand,
        onExpandedChange = { expanded = it && canExpand },
        modifier = modifier,
    ) {
        PrismTextField(
            value = selected.orEmpty(),
            onValueChange = {},
            label = label,
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = canExpand),
            leadingIcon = leadingIcon,
            supportingText = supportingText,
            enabled = canExpand,
            readOnly = true,
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded && canExpand)
            },
        )
        ExposedDropdownMenu(
            expanded = expanded && canExpand,
            onDismissRequest = { expanded = false },
        ) {
            options.forEachIndexed { index, option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    modifier = Modifier.semantics { this.selected = option == selected },
                    trailingIcon = if (option == selected) {
                        { Icon(Icons.Rounded.Check, contentDescription = null) }
                    } else null,
                    onClick = {
                        expanded = false
                        onSelected(index)
                    },
                )
            }
        }
    }
}

/** 选中态的小勾：缩放淡入，避免列表里状态切换显得生硬。 */
@Composable
fun PrismCheckMark(
    checked: Boolean,
    modifier: Modifier = Modifier,
) {
    val motion = rememberPrismMotion()
    val scale by animateFloatAsState(
        targetValue = if (checked) 1f else 0.72f,
        animationSpec = motion.springSnappy(),
        label = "check-scale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (checked) 1f else 0.28f,
        animationSpec = motion.tween(PrismMotion.Fast),
        label = "check-alpha",
    )
    Icon(
        Icons.Rounded.Check,
        contentDescription = if (checked) "已选择" else null,
        tint = MaterialTheme.colorScheme.primary.withAlpha(alpha),
        modifier = modifier.size(20.dp).scale(scale),
    )
}
