package com.union.campus.ui.screens.me

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.ThemePreferences
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismDark
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.PrismSegmented
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.caption1Style
import com.union.campus.ui.prism.prismShape
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.prismFocusRing
import com.union.campus.ui.prism.prismPressScale
import com.union.campus.ui.prism.rememberPrismHaptics
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.ui.theme.ThemePresetMetadata
import com.union.campus.ui.theme.ThemePresets

/** 设置总页：外观、学习、通知、隐私与安全、支持五个分区。 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenTimetableSettings: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenHelp: () -> Unit = {},
) {
    val settings = ServiceLocator.settings
    val motion = rememberPrismMotion()
    // 首帧不让预设默认值冒充真实偏好：未就绪前主题控件禁用，避免用假值误操作。
    val themeMode: String? by settings.themeMode.collectAsState(initial = null)
    val dynamicColor: Boolean? by settings.dynamicColor.collectAsState(initial = null)
    val themeColorPreset: String? by settings.themeColorPreset.collectAsState(initial = null)
    val themeReady = themeMode != null && dynamicColor != null && themeColorPreset != null
    val supportsDynamicColor =
        android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
    val resolvedTheme = ThemePreferences.resolve(
        rawMode = themeMode,
        rawPresetId = themeColorPreset,
        requestedDynamicColor = dynamicColor ?: false,
        supportsDynamicColor = supportsDynamicColor,
        systemDark = LocalPrismDark.current,
    )

    UnionScreenScaffold(
        onBack = onBack,
        modifier = modifier,
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = PrismSpace.Page, end = PrismSpace.Page, bottom = PrismSpace.Bottom),
            verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
        ) {
            PrismSection("外观") {
                PrismCard(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        Text(
                            "主题模式",
                            style = subheadlineStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        PrismSegmented(
                            options = listOf("跟随系统", "浅色", "深色"),
                            selectedIndex = when (resolvedTheme.resolvedMode) {
                                "light" -> 1
                                "dark" -> 2
                                else -> 0
                            },
                            onSelect = { index ->
                                val mode = when (index) {
                                    1 -> "light"
                                    2 -> "dark"
                                    else -> "system"
                                }
                                launchUi { settings.setThemeMode(mode) }
                            },
                            enabled = themeReady,
                            groupLabel = "主题模式",
                        )
                        Spacer(Modifier.height(PrismSpace.Item))
                        Text(
                            "色彩来源",
                            style = subheadlineStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        if (supportsDynamicColor) {
                            PrismSegmented(
                                options = listOf("预设主题", "壁纸配色"),
                                selectedIndex = if (resolvedTheme.usesWallpaperColor) 1 else 0,
                                onSelect = { index ->
                                    launchUi { settings.setDynamicColor(index == 1) }
                                },
                                enabled = themeReady,
                                groupLabel = "色彩来源",
                            )
                        } else {
                            Text(
                                "预设主题",
                                style = subheadlineStyle(),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "当前系统不支持壁纸配色（需 Android 12 及以上）。",
                                style = footnoteStyle(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        // 来源切换沿用现有短 Crossfade，不新增整页或高度动画。
                        Crossfade(
                            targetState = resolvedTheme.usesWallpaperColor,
                            animationSpec = motion.defaultEffects(),
                            label = "theme-source",
                        ) { wallpaperPalette ->
                            if (wallpaperPalette) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MiniThemePreview(
                                        scheme = MaterialTheme.colorScheme,
                                        dark = LocalPrismDark.current,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Text(
                                        if (resolvedTheme.presetIsKnown) {
                                            "当前使用：${ThemePresets.labelFor(resolvedTheme.resolvedPresetId)}。切回预设时恢复。"
                                        } else {
                                            "当前使用：${ThemePresets.labelFor(resolvedTheme.resolvedPresetId)}。切回预设时使用（原主题暂不可用）。"
                                        },
                                        style = footnoteStyle(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (!resolvedTheme.presetIsKnown) {
                                        Text(
                                            "当前使用：${ThemePresets.labelFor(resolvedTheme.resolvedPresetId)}。原主题暂不可用。",
                                            style = footnoteStyle(),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else if (resolvedTheme.wallpaperRequestedButUnsupported) {
                                        Text(
                                            "当前使用：${ThemePresets.labelFor(resolvedTheme.resolvedPresetId)}。当前系统不支持壁纸配色，壁纸配色偏好已保留。",
                                            style = footnoteStyle(),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    ThemeColorPicker(
                                        selectedId = resolvedTheme.resolvedPresetId,
                                        onSelect = { id -> launchUi { settings.setThemeColorPreset(id) } },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            PrismSection("学习") {
                PrismGroupedList {
                    PrismRow(
                        title = "课表设置",
                        leading = { IconBadge(Icons.Outlined.Schedule) },
                        onClick = onOpenTimetableSettings,
                    )
                }
            }

            PrismSection("通知") {
                PrismGroupedList {
                    PrismRow(
                        title = "提醒中心",
                        leading = { IconBadge(Icons.Outlined.Notifications) },
                        onClick = onOpenReminders,
                    )
                }
            }

            PrismSection("隐私与安全") {
                PrismGroupedList {
                    PrismRow(
                        title = "隐私与安全",
                        leading = { IconBadge(Icons.Outlined.Lock) },
                        onClick = onOpenPrivacy,
                    )
                }
            }

            PrismSection("支持") {
                PrismGroupedList {
                    PrismRow(
                        title = "帮助与常见问题",
                        leading = { IconBadge(Icons.AutoMirrored.Outlined.HelpOutline) },
                        onClick = onOpenHelp,
                    )
                    PrismRow(
                        title = "关于",
                        leading = { IconBadge(Icons.Outlined.Info) },
                        onClick = onOpenAbout,
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeColorPicker(
    selectedId: String,
    onSelect: (String) -> Unit,
) {
    val dark = LocalPrismDark.current
    BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
        val fontScale = LocalDensity.current.fontScale
        val minCellWidth = when {
            fontScale >= 1.6f -> 124.dp
            fontScale >= 1.3f -> 104.dp
            else -> 84.dp
        }
        val columns = (maxWidth / minCellWidth).toInt().coerceIn(1, 3)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemePresets.metadata.chunked(columns).forEach { options ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    options.forEach { option ->
                        ThemePresetTile(
                            option = option,
                            selected = option.id == selectedId,
                            dark = dark,
                            modifier = Modifier.weight(1f),
                            onSelect = onSelect,
                        )
                    }
                    repeat(columns - options.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemePresetTile(
    option: ThemePresetMetadata,
    selected: Boolean,
    dark: Boolean,
    modifier: Modifier = Modifier,
    onSelect: (String) -> Unit,
) {
    val interaction = remember(option.id) { MutableInteractionSource() }
    val haptics = rememberPrismHaptics()
    val motion = rememberPrismMotion()
    val scheme = ThemePresets.scheme(option.id, dark)
    val shape = prismShape(PrismShapeRole.Field)
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = motion.fastEffects(),
        label = "theme-preset-border",
    )
    val checkBackground by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = motion.fastEffects(),
        label = "theme-preset-check-background",
    )
    Column(
        modifier
            .prismPressScale(interaction, target = 0.98f)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            // 选中态 2dp 边框为刻意强提示（与 prismEdge 发丝描边不同档），Transparent 占位防抖动。
            .border(2.dp, borderColor, shape)
            .prismFocusRing(interaction, shape)
            .selectable(
                selected = selected,
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.RadioButton,
                onClick = {
                    if (!selected) {
                        haptics.select()
                        onSelect(option.id)
                    }
                },
            )
            .defaultMinSize(minHeight = 48.dp)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth()) {
            MiniThemePreview(scheme = scheme, dark = dark, modifier = Modifier.fillMaxWidth())
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(checkBackground),
                contentAlignment = Alignment.Center,
            ) {
                Crossfade(
                    targetState = selected,
                    animationSpec = motion.fastEffects(),
                    label = "theme-preset-check",
                ) { isSelected ->
                    if (isSelected) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            option.label,
            style = caption1Style(),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 用候选/实际 scheme 的真实 Page、Card 与角色关系画统一迷你界面，不把种子色当最终效果。
 * 例外登记（P20）：内部 2/4/8dp 圆角是等比缩小的界面示意，非页面真圆角，保留 RoundedCornerShape。
 */
@Composable
private fun MiniThemePreview(
    scheme: ColorScheme,
    dark: Boolean,
    modifier: Modifier = Modifier,
) {
    val page = if (dark) scheme.surfaceDim else scheme.surfaceContainerHigh
    val card = if (dark) scheme.surfaceContainer else scheme.surfaceContainerLowest
    Box(modifier.background(page).padding(8.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(card)
                .padding(8.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth(0.68f)
                        .height(5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(scheme.onSurface)
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(scheme.primary)
                    )
                    Box(
                        Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(scheme.onSurfaceVariant)
                    )
                    Box(
                        Modifier
                            .size(width = 18.dp, height = 12.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(scheme.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(scheme.onSecondaryContainer)
                        )
                    }
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(scheme.tertiary)
                    )
                }
            }
        }
    }
}
