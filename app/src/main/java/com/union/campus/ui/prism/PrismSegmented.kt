package com.union.campus.ui.prism

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.union.campus.ui.theme.PrismType

/**
 * Connected single-select controls: 24dp outside / 6dp inside, with a 2dp seam.
 * Selection shares PrismChip's secondaryContainer/onSecondaryContainer tone and SelectedControl
 * shape; disabled colors use the same 12% onSurface fill / 38% onSurface content pair.
 * Every segment retains a 48dp touch target.
 * Minimum rather than fixed height allows the label to grow with the system font scale.
 */
@Composable
fun PrismSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    groupLabel: String? = null,
) {
    if (options.isEmpty()) return
    val index = selectedIndex.coerceIn(0, options.lastIndex)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelStyle = PrismType.SegmentLabelSelected // 量宽恒用最宽档（选中态 w700）
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .selectableGroup()
            // 分组标签：非空时作为整组内容描述，读屏在进入各段前先读出这组选项的用途。
            .semantics { if (groupLabel != null) contentDescription = groupLabel },
    ) {
        val slotWidth = (maxWidth - 2.dp * (options.size - 1)) / options.size - 16.dp
        val availablePx = with(density) { slotWidth.toPx() }
        val vertical = options.any {
            measurer.measure(it, style = labelStyle, maxLines = 1, softWrap = false).size.width > availablePx
        }
        if (vertical) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                options.forEachIndexed { i, label ->
                    PrismSegment(label, i == index, i == 0, i == options.lastIndex, true, enabled,
                        { onSelect(i) }, Modifier.fillMaxWidth())
                }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                options.forEachIndexed { i, label ->
                    PrismSegment(label, i == index, i == 0, i == options.lastIndex, false, enabled,
                        { onSelect(i) }, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PrismSegment(
    label: String,
    selected: Boolean,
    first: Boolean,
    last: Boolean,
    vertical: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier,
) {
    val haptics = rememberPrismHaptics()
    val motion = rememberPrismMotion()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val corner by animateFloatAsState(
        targetValue = when {
            pressed && enabled -> PrismShapeRole.PressedControl
            selected -> PrismShapeRole.SelectedControl
            else -> PrismShapeRole.GroupInner
        },
        animationSpec = motion.fastSpatial(),
        label = "segment-shape",
    )
    val outer by animateFloatAsState(
        targetValue = when {
            pressed && enabled -> PrismShapeRole.PressedControl
            selected -> PrismShapeRole.SelectedControl
            else -> PrismShapeRole.GroupOuter
        },
        animationSpec = motion.fastSpatial(),
        label = "segment-outer",
    )
    val density = LocalDensity.current
    // 连接角走连续圆角；radius=0 为占位，实际由 corners（tl,tr,br,bl）决定。
    val shape = PrismShape(
        0f,
        corners = floatArrayOf(
            (if (first) outer else corner) * density.density,
            (if (if (vertical) first else last) outer else corner) * density.density,
            (if (last) outer else corner) * density.density,
            (if (if (vertical) last else first) outer else corner) * density.density,
        ),
    )
    val container by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.Track)
            selected -> MaterialTheme.colorScheme.secondaryContainer
            else -> surfaceColorOf(SurfaceLevel.Inset)
        },
        animationSpec = motion.defaultEffects(),
        label = "segment-container",
    )
    val foreground by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.Disabled)
            selected -> MaterialTheme.colorScheme.onSecondaryContainer
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = motion.defaultEffects(),
        label = "segment-label",
    )
    Box(
        modifier = modifier
            .prismPressScale(interaction, target = PrismPressScale.Segmented, enabled = enabled)
            .clip(shape)
            .background(container)
            .prismFocusRing(interaction, shape, enabled = enabled)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                // 分段选择器是单选设置控件，不是页面 Tab：用单选组语义而非 tablist。
                role = Role.RadioButton,
                onClick = {
                    if (!selected) {
                        haptics.select()
                        onSelect()
                    }
                },
            )
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = if (selected) PrismType.SegmentLabelSelected else PrismType.SegmentLabelUnselected,
            textAlign = TextAlign.Center,
            color = foreground,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
