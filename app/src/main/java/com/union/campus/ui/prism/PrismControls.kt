package com.union.campus.ui.prism

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
        animationSpec = motion.fastSpatial(),
        label = "chip-shape",
    )
    val pill = prismShape(radius)
    val container by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.Track)
            selected -> MaterialTheme.colorScheme.secondaryContainer
            else -> surfaceColorOf(SurfaceLevel.Inset)
        },
        animationSpec = motion.defaultEffects(),
        label = "chip-container",
    )
    val content by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.Disabled)
            selected -> MaterialTheme.colorScheme.onSecondaryContainer
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = motion.defaultEffects(),
        label = "chip-content",
    )
    // 对勾微状态成对取格：alpha 用 effects、缩放用 spatial；首次组合不重播入场。
    val checkAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = motion.fastEffects(),
        label = "chip-check-alpha",
    )
    val checkProgress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = motion.fastSpatial(),
        label = "chip-check",
    )
    WithPressLook(PressLook.Tint) {
        Surface(
            modifier = modifier
                .prismPressScale(interactionSource, target = PrismPressScale.Chip, enabled = enabled)
                .minimumInteractiveComponentSize()
                .clip(pill)
                .prismFocusRing(interactionSource, pill, enabled = enabled)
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
                    Icon(
                        Icons.Rounded.Check,
                        null,
                        tint = content,
                        modifier = Modifier
                            .size(14.dp)
                            .graphicsLayer {
                                alpha = checkAlpha
                                val s = 0.6f + 0.4f * checkProgress
                                scaleX = s
                                scaleY = s
                            },
                    )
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
 *
 * @param purpose 这个数值属于哪一项设置（如「课前提醒时间」「低电量提醒阈值」
 *   「自动锁定延迟」）。数值胶囊会独立聚焦，只有数字 + 泛化的「修改」时读屏
 *   无法判断改的是哪一项，因此调用方应声明用途：contentDescription 说明「改的
 *   是哪一项」，stateDescription 承载当前值，onClickLabel 说明「点了会修改什么」，
 *   例如「修改课前提醒时间」。
 */
@Composable
fun PrismValueChip(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    purpose: String? = null,
) {
    val haptics = rememberPrismHaptics()
    val motion = rememberPrismMotion()
    // 启停颜色与 PrismChip 同口径缓动，避免开关切换时胶囊颜色硬跳。
    val content by animateColorAsState(
        targetValue = if (enabled) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.Disabled)
        },
        animationSpec = motion.defaultEffects(),
        label = "value-chip-content",
    )
    val container by animateColorAsState(
        targetValue = if (enabled) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.Track)
        },
        animationSpec = motion.defaultEffects(),
        label = "value-chip-container",
    )
    val named = purpose?.takeIf { it.isNotBlank() }
    val modifyLabel = if (named != null) "修改$named" else "修改"
    val interactionSource = remember { MutableInteractionSource() }
    // 触控区按 48dp 算，视觉仍是 32dp 的小胶囊：多出来的 8dp 在上下，不撑高开关行。
    Box(
        modifier = modifier
            .prismPressScale(interactionSource, target = PrismPressScale.Chip, enabled = enabled)
            .minimumInteractiveComponentSize()
            .clip(prismShape(24f))
            .clickable(
                interactionSource = interactionSource,
                enabled = enabled,
                role = Role.Button,
                onClickLabel = modifyLabel,
                onClick = {
                    haptics.tap()
                    onClick()
                },
            )
            // 用途、当前值与动作分开声明：contentDescription 说明「改的是哪一项」，
            // stateDescription 承载当前值，读屏停在数值胶囊上就能判断这是什么设置。
            .semantics {
                contentDescription = named ?: text
                if (named != null) stateDescription = text
            },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.prismFocusRing(
                interactionSource,
                prismShape(24f),
                enabled = enabled,
            ),
            shape = prismShape(24f),
            color = container,
        ) {
            // 可见文字已经由 contentDescription/stateDescription 表达，避免重复朗读。
            Row(
                Modifier
                    .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
                    .clearAndSetSemantics { },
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

/**
 * Prism 滑杆：主色轨道 + 等宽数值，松手时给一次轻触感。
 * 原生 M3 减少动效例外（10-M7）：Slider 内部动画尚未接入 [PrismMotionConfig]。
 * 真机待验证：系统动画缩放为零及运行期切换时的滑块/轨道表现；不视为已适配。
 */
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

/**
 * 原生 Expressive 加载指示；减少动效时保留静态环。
 * @param strokeWidth 只控制减少动效分支的静态环线宽；Expressive 动效分支由原生组件定型。
 */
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
    retryText: String = PrismCopy.Retry,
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

/** 内容入场：[PrismMotion.StaggerStep] 步进 + 轻微上浮；系统关闭动画时直接展示。 */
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
        enter = fadeIn(motion.tween(PrismMotion.Standard, delayMillis = PrismMotion.StaggerStep * index)) +
            slideInVertically(
                motion.tween(PrismMotion.Standard, delayMillis = PrismMotion.StaggerStep * index),
            ) { it / 3 },
        exit = fadeOut(motion.tween(PrismMotion.Fast)),
    ) {
        content()
    }
}

/**
 * Prism 下拉字段：外观与 PrismTextField 一致，点整块打开选项。
 * S7d 仅试点原生单选菜单项；锚点/关闭行为不变，选中底色替代手写对勾。
 * S6 已登记：菜单进出场保留③（没有 spec 参数，未接入 [PrismMotionConfig]）；
 * 尾部图标为直接 rotate 的①销账项，不能与菜单本体混算。新单选项的有限形状/颜色过渡
 * 使用原生 scheme，减少动效运行时待验收；不以 S6 的旧菜单结论冒充新增项已验证。
 */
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
            modifier = Modifier.selectableGroup(),
        ) {
            options.forEachIndexed { index, option ->
                SelectableDropdownMenuItem(
                    selected = option == selected,
                    text = { Text(option) },
                    shapes = MenuDefaults.itemShape(index = index, count = options.size),
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = MenuDefaults.selectableItemColors(
                        containerColor = Color.Transparent,
                        textColor = MaterialTheme.colorScheme.onSurface,
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedTextColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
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
        animationSpec = motion.fastSpatial(),
        label = "check-scale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (checked) 1f else 0.28f,
        animationSpec = motion.fastEffects(),
        label = "check-alpha",
    )
    Icon(
        Icons.Rounded.Check,
        contentDescription = if (checked) "已选择" else null,
        tint = MaterialTheme.colorScheme.primary.withAlpha(alpha),
        modifier = modifier.size(20.dp).scale(scale),
    )
}
