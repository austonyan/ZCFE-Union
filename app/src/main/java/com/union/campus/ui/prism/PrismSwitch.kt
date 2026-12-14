package com.union.campus.ui.prism

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/**
 * 52×32 胶囊开关，状态、尺寸与颜色全部对齐 material3 `Switch`：
 *
 * - 轨道 52×32、滑块 24，四周留 4dp；按下时滑块临时长到 28（M3 的 pressed handle）。
 * - 选中 / 未选中 / 禁用的轨道、滑块、描边、图标颜色直接取 [SwitchDefaults.colors]，
 *   不再自定义「禁用选中保留 38% primary」——实测那套会让禁用行看起来像未选中，
 *   且与官方 disabled token 不一致。
 * - 未选中时按 M3 画 2dp outline 描边；选中不画描边。
 * - 选中时滑块内画一个 16dp 对勾（M3「带图标开关」），只画图形、不参与读屏。
 * - 触控区固定 52×48，视觉轨道仍是 52×32（上下各留 8dp）。
 * - [interactive] = false 时只作指示，由外层 PrismToggleRow 承接整行点击，
 *   同时清空自身语义，避免读屏出现两个指向同一状态的节点。
 */
@Composable
fun PrismSwitch(
    checked: Boolean,
    modifier: Modifier = Modifier,
    onCheckedChange: (Boolean) -> Unit = {},
    enabled: Boolean = true,
    interactive: Boolean = true,
    thumbIcon: Boolean = true,
    interactionSource: MutableInteractionSource? = null,
    /**
     * 仅供测试寻址滑块真实渲染位置（如 [com.union.campus.PrismSwitchGeometryTest]），
     * 不参与无障碍语义、不影响任何现有调用方（默认 null 即不打标签）。
     */
    thumbTestTag: String? = null,
) {
    val haptics = rememberPrismHaptics()
    val motion = rememberPrismMotion()
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val showPressed = pressed && enabled
    val pill = prismShape(PrismPillRadius)
    val colors = SwitchDefaults.colors()

    val targetTrack = when {
        !enabled && checked -> colors.disabledCheckedTrackColor
        !enabled -> colors.disabledUncheckedTrackColor
        checked -> colors.checkedTrackColor
        else -> colors.uncheckedTrackColor
    }
    val trackColor by animateColorAsState(
        targetValue = targetTrack,
        animationSpec = motion.defaultEffects(),
        label = "switch-track",
    )

    val targetThumb = when {
        !enabled && checked -> colors.disabledCheckedThumbColor
        !enabled -> colors.disabledUncheckedThumbColor
        checked -> colors.checkedThumbColor
        else -> colors.uncheckedThumbColor
    }
    val thumbColor by animateColorAsState(
        targetValue = targetThumb,
        animationSpec = motion.defaultEffects(),
        label = "switch-thumb",
    )

    val iconColor by animateColorAsState(
        targetValue = if (enabled) colors.checkedIconColor else colors.disabledCheckedIconColor,
        animationSpec = motion.defaultEffects(),
        label = "switch-icon",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            !enabled && checked -> colors.disabledCheckedBorderColor
            !enabled -> colors.disabledUncheckedBorderColor
            checked -> colors.checkedBorderColor
            else -> colors.uncheckedBorderColor
        },
        animationSpec = motion.defaultEffects(),
        label = "switch-border",
    )

    // M3：按下时 handle 24 → 28；位置与尺寸分开动画，避免两者互相追着改目标。
    val targetThumbSize = if (showPressed) 28.dp else 24.dp
    val thumbSize by animateDpAsState(
        targetValue = targetThumbSize,
        animationSpec = motion.fastSpatial(),
        label = "switch-thumb-size",
    )
    val thumbOffset by animateDpAsState(
        targetValue = switchThumbOffsetDp(checked, targetThumbSize),
        animationSpec = motion.fastSpatial(),
        label = "switch-thumb-offset",
    )
    // 对勾微状态成对取格：alpha 用 effects、缩放用 spatial；首次组合直接落目标，不重播入场。
    val checkAlpha by animateFloatAsState(
        targetValue = if (thumbIcon && checked) 1f else 0f,
        animationSpec = motion.fastEffects(),
        label = "switch-thumb-icon-alpha",
    )
    val checkProgress by animateFloatAsState(
        targetValue = if (thumbIcon && checked) 1f else 0f,
        animationSpec = motion.fastSpatial(),
        label = "switch-thumb-icon",
    )
    val density = LocalDensity.current
    val thumbOffsetPx = with(density) { thumbOffset.roundToPx() }
    // 父 Box 是 CenterStart：垂直方向已经居中，offset 只负责水平位移。
    // 再叠加 (32 - 滑块)/2 会把滑块压到轨道下沿（旧版本的居中 bug）。

    Box(
        modifier = modifier
            .size(width = 52.dp, height = 48.dp)
            .then(
                if (interactive) {
                    Modifier.toggleable(
                        value = checked,
                        enabled = enabled,
                        role = Role.Switch,
                        interactionSource = source,
                        // 刻意不叠 ripple：自绘轨道/滑块及按压扩张已表达状态变化，开关触觉仍保留。
                        indication = null,
                    ) { on ->
                        haptics.toggle()
                        onCheckedChange(on)
                    }
                } else {
                    // 整行已经有 role=Switch；这里只画状态，不进无障碍树。
                    Modifier.clearAndSetSemantics { }
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 52.dp, height = 32.dp)
                .clip(pill)
                .background(trackColor)
                // M3：未选中时 2dp 描边，选中描边色为透明；颜色动画过渡避免描边硬切。
                .border(2.dp, borderColor, pill)
                .prismFocusRing(source, pill, enabled = enabled && interactive),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .offset { IntOffset(thumbOffsetPx, 0) }
                    .size(thumbSize)
                    .shadow(2.dp, CircleShape)
                    .clip(CircleShape)
                    .background(thumbColor)
                    .then(if (thumbTestTag != null) Modifier.testTag(thumbTestTag) else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                if (thumbIcon) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier
                            .size(SwitchDefaults.IconSize)
                            .graphicsLayer {
                                alpha = checkAlpha
                                val s = 0.6f + 0.4f * checkProgress
                                scaleX = s
                                scaleY = s
                            },
                    )
                }
            }
        }
    }
}
