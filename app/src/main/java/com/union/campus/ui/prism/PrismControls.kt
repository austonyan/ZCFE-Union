package com.union.campus.ui.prism

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.CircleAlert
import com.composables.icons.lucide.Lucide

/** 选中控件的容器色与内容色配对，始终成对缓动、成对替换。 */
internal data class PrismSelectedColorPair(
    val container: Color,
    val content: Color,
)

/**
 * 选中配色动画：禁用优先（onSurface 12% 底 / 38% 内容），其次选中色对，
 * 未选回落中性色对；四项具体颜色可由调用方注入，null 时用本函数默认档。
 * 两路动画均取 defaultEffects，[label] 为动画名前缀（容器为 "$label-container"、内容为 "$label-content"）。
 */
@Composable
internal fun rememberPrismSelectedColors(
    selected: Boolean,
    enabled: Boolean = true,
    selectedContainer: Color? = null,
    selectedContent: Color? = null,
    unselectedContainer: Color? = null,
    unselectedContent: Color? = null,
    label: String = "selected",
): PrismSelectedColorPair {
    val motion = rememberPrismMotion()
    val selectedContainerColor = selectedContainer ?: MaterialTheme.colorScheme.secondaryContainer
    val selectedContentColor = selectedContent ?: MaterialTheme.colorScheme.onSecondaryContainer
    val unselectedContainerColor = unselectedContainer ?: surfaceColorOf(SurfaceLevel.Inset)
    val unselectedContentColor = unselectedContent ?: MaterialTheme.colorScheme.onSurfaceVariant
    val container by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.Track)
            selected -> selectedContainerColor
            else -> unselectedContainerColor
        },
        animationSpec = motion.defaultEffects(),
        label = "$label-container",
    )
    val content by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.Disabled)
            selected -> selectedContentColor
            else -> unselectedContentColor
        },
        animationSpec = motion.defaultEffects(),
        label = "$label-content",
    )
    return PrismSelectedColorPair(container = container, content = content)
}

/**
 * 筛选芯片：中性未选中、secondaryContainer/onSecondaryContainer 配对选中；
 * 禁用态统一用 onSurface 12% 底色与 38% 内容色，不再叠加第二层选中透明度。
 * 勾选槽仅选中时展开、未选中收起为 0（宽度随内容平滑过渡，无硬跳）；
 * 按压沿用统一的 motion / haptics。
 * 已知截断登记：标签恒 1 行省略号，2.0 倍字号窄屏下长标签会截断（本轮不改行为）。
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
            else -> PrismPillRadius
        },
        animationSpec = motion.fastSpatial(),
        label = "chip-shape",
    )
    val pill = prismShape(radius)
    val selectedColors = rememberPrismSelectedColors(
        selected = selected,
        enabled = enabled,
        label = "chip",
    )
    val container = selectedColors.container
    val content = selectedColors.content
    WithPressLook(PressLook.Tint) {
        Surface(
            modifier = modifier
                .prismPressChain(
                    interactionSource,
                    pill,
                    target = PrismPressScale.Chip,
                    enabled = enabled,
                    afterPress = Modifier.minimumInteractiveComponentSize(),
                )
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
            ) {
                // 勾选槽只在选中时展开（14dp 图标 + 6dp 间距），未选中宽度收起为 0：
                // 未选芯片两侧留白重新对称、不再整体右偏；宽度走 fastSpatial 缓动并与淡入同步，
                // 切换时平滑过渡而不产生横向硬跳。
                AnimatedVisibility(
                    visible = selected,
                    enter = fadeIn(motion.fastEffects()) +
                        expandHorizontally(motion.fastSpatial()),
                    exit = fadeOut(motion.fastEffects()) +
                        shrinkHorizontally(motion.fastSpatial()),
                ) {
                    Box(Modifier.padding(end = 6.dp)) {
                        Icon(
                            Lucide.Check,
                            contentDescription = null,
                            tint = content,
                            modifier = Modifier.size(14.dp),
                        )
                    }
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
 * 已知截断登记：数值恒 1 行省略号，2.0 倍字号下长数值会截断（本轮不改行为）。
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
    // 启用的数值胶囊恒用选中色对，与 PrismChip 同口径缓动，避免开关切换时胶囊颜色硬跳。
    val selectedColors = rememberPrismSelectedColors(
        selected = true,
        enabled = enabled,
        label = "value-chip",
    )
    val container = selectedColors.container
    val content = selectedColors.content
    val named = purpose?.takeIf { it.isNotBlank() }
    val modifyLabel = if (named != null) "修改$named" else "修改"
    val interactionSource = remember { MutableInteractionSource() }
    // 触控区按 48dp 算，视觉仍是 32dp 的小胶囊：多出来的 8dp 在上下，不撑高开关行。
    Box(
        modifier = modifier
            .prismPressScale(interactionSource, target = PrismPressScale.Chip, enabled = enabled)
            .minimumInteractiveComponentSize()
            .clip(prismShape(PrismPillRadius))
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
                prismShape(PrismPillRadius),
                enabled = enabled,
            ),
            shape = prismShape(PrismPillRadius),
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
                    Lucide.ChevronDown,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/**
 * 状态大图标盒：72dp、[containerColor] 底居中。
 * 仅当 [contentDescription] 非空（非空白）时才挂语义，使盒身可作为状态描述节点被读屏定位。
 *
 * 默认用 MaterialShapes 有机形状（Cookie6Sided）替代圆角方块；[morphOnAppear] 时空态
 * 入场做一次 Cookie6Sided→Cookie9Sided 的轻微形变（关闭动效时直接静态，不占帧）。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PrismStateIconBox(
    containerColor: Color,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    organic: Boolean = true,
    morphOnAppear: Boolean = false,
    content: @Composable () -> Unit,
) {
    val description = contentDescription?.takeIf { it.isNotBlank() }
    val motion = rememberPrismMotion()
    val shape: Shape = if (!organic) {
        prismShape(PrismShapeRole.Hero)
    } else if (morphOnAppear && motion.enabled) {
        var started by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { started = true }
        val progress by animateFloatAsState(
            targetValue = if (started) 1f else 0f,
            animationSpec = motion.slowSpatial(),
            label = "state-icon-morph",
        )
        rememberPrismMorphShape(
            start = MaterialShapes.Cookie6Sided,
            end = MaterialShapes.Cookie9Sided,
            progress = progress,
        )
    } else {
        rememberPrismOrganicShape(MaterialShapes.Cookie6Sided)
    }
    Box(
        modifier = modifier
            .size(72.dp)
            .clip(shape)
            .background(containerColor)
            .then(
                if (description != null) {
                    val desc = description
                    Modifier.semantics { this.contentDescription = desc }
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
fun PrismLoadingBlock(
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 加载块把 label 作为进度描述，读屏能听到"正在加载什么"。
        PrismStateIconBox(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentDescription = label,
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
        PrismStateIconBox(containerColor = MaterialTheme.colorScheme.errorContainer) {
            Icon(
                Lucide.CircleAlert,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(32.dp),
            )
        }
        Text(
            text = message,
            style = headlineStyle(),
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
        // 减少动效：忽略 visible 的首帧，直接呈现内容，避免首帧空一帧。
        content()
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

/**
 * 对勾显隐动画：alpha 取 effects 档、缩放进度取 spatial 档，
 * 图形层双轴缩放 0.6→1.0；[label] 为进度动画名，alpha 动画名为 "$label-alpha"。
 */
@Composable
internal fun Modifier.prismCheckReveal(
    visible: Boolean,
    label: String = "check",
): Modifier {
    val motion = rememberPrismMotion()
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = motion.fastEffects(),
        label = "$label-alpha",
    )
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = motion.fastSpatial(),
        label = label,
    )
    return graphicsLayer {
        this.alpha = alpha
        val s = 0.6f + 0.4f * progress
        scaleX = s
        scaleY = s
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
        Lucide.Check,
        contentDescription = if (checked) "已选择" else null,
        tint = MaterialTheme.colorScheme.primary.withAlpha(alpha),
        modifier = modifier.size(20.dp).scale(scale),
    )
}

/**
 * 单选选项行：[PrismRow] 外观 + 按压/焦点环 + selectable 单选语义。
 * 选中尾部对勾、未选尾部 ChevronRight，尾部图标对读屏隐藏（选中态已由单选语义播报）；
 * 调用方在外层列表补 Modifier.selectableGroup()。点击先触发统一 select 触觉，再回调 [onClick]。
 */
@Composable
fun SelectableOptionRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val haptics = rememberPrismHaptics()
    val interaction = remember { MutableInteractionSource() }
    PrismRow(
        title = title,
        subtitle = subtitle,
        modifier = modifier
            .prismPressChain(
                interaction,
                prismShape(PrismShapeRole.GroupInner),
                target = PrismPressScale.CardRow,
                clipShape = null,
            )
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.RadioButton,
                onClick = {
                    haptics.select()
                    onClick()
                },
            ),
        trailing = if (selected) {
            {
                PrismCheckMark(checked = true, modifier = Modifier.clearAndSetSemantics {})
            }
        } else {
            {
                Icon(
                    Lucide.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(PrismIconSize.Chevron),
                )
            }
        },
    )
}
