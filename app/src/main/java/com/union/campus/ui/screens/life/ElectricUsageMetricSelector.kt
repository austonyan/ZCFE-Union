package com.union.campus.ui.screens.life

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.caption1Style
import com.union.campus.ui.prism.prismFocusRing
import com.union.campus.ui.prism.rememberPrismHaptics
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.surfaceColorOf

/** S7a: only the daily-usage card, not the narrower weekly selector or PrismSegmented itself. */
@Composable
internal fun ElectricUsageMetricSelector(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = rememberPrismMotion()
    val haptics = rememberPrismHaptics()
    val interactions = remember { List(2) { MutableInteractionSource() } }
    ButtonGroup(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        overflowIndicator = { state ->
            // This must never be measured in the supported 320dp / 2x-font layout (contract test).
            ButtonGroupDefaults.OverflowIndicator(state, Modifier.testTag("electric-metric-overflow"))
        },
    ) {
        listOf("用量", "费用").forEachIndexed { index, label ->
            customItem(
                buttonGroupContent = {
                    val selected = selectedIndex == index
                    val interaction = interactions[index]
                    val pressed by interaction.collectIsPressedAsState()
                    val corner by animateFloatAsState(
                        targetValue = when {
                            pressed -> PrismShapeRole.PressedControl
                            selected -> PrismShapeRole.SelectedControl
                            else -> PrismShapeRole.GroupInner
                        },
                        animationSpec = motion.fastSpatial(),
                        label = "electric-metric-inner",
                    )
                    val outer by animateFloatAsState(
                        targetValue = when {
                            pressed -> PrismShapeRole.PressedControl
                            selected -> PrismShapeRole.SelectedControl
                            else -> PrismShapeRole.GroupOuter
                        },
                        animationSpec = motion.fastSpatial(),
                        label = "electric-metric-outer",
                    )
                    val shape = RoundedCornerShape(
                        topStart = (if (index == 0) outer else corner).dp,
                        bottomStart = (if (index == 0) outer else corner).dp,
                        topEnd = (if (index == 1) outer else corner).dp,
                        bottomEnd = (if (index == 1) outer else corner).dp,
                    )
                    val container by animateColorAsState(
                        if (selected) MaterialTheme.colorScheme.secondaryContainer else surfaceColorOf(SurfaceLevel.Inset),
                        motion.defaultEffects(),
                        label = "electric-metric-container",
                    )
                    val content by animateColorAsState(
                        if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        motion.defaultEffects(),
                        label = "electric-metric-content",
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            // Native animateWidth uses theme FastSpatial, not the Prism snap bridge.
                            // Removing its node when T or A is zero also discards in-flight width state.
                            .then(if (motion.enabled) Modifier.animateWidth(interaction, compressionLimit = 8.dp) else Modifier)
                            .clip(shape)
                            .background(container)
                            .prismFocusRing(interaction, shape)
                            .selectable(
                                selected = selected,
                                role = Role.RadioButton,
                                interactionSource = interaction,
                                indication = LocalIndication.current,
                            ) {
                                if (!selected) {
                                    haptics.select()
                                    onSelect(index)
                                }
                            }
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            style = caption1Style(),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = content,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                },
                menuContent = {}, // Supported layout must keep both radio choices inline, never in a menu.
            )
        }
    }
}
