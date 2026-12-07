package com.union.campus.ui.screens.life

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shower
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.union.campus.domain.ShowerArea
import com.union.campus.domain.ShowerBuilding
import com.union.campus.domain.ShowerDevice
import com.union.campus.domain.ShowerOrg
import com.union.campus.domain.ShowerReservation
import com.union.campus.ui.prism.PrismAlpha
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismActionRow
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismCheckMark
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSnapSheet
import com.union.campus.ui.prism.PrismMotion
import com.union.campus.ui.prism.PrismStatus
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.SectionHeader
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.caption2Style
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.pageTitleStyle
import com.union.campus.ui.prism.rememberPrismHaptics
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.ui.prism.surfaceColorOf
import com.union.campus.ui.prism.withAlpha

internal fun buildingLabel(name: String): String {
    val n = name.trim()
    return when {
        n.isBlank() -> "未命名楼栋"
        n.contains("楼") -> n
        n.endsWith("#") -> "${n.dropLast(1)}号楼"
        n.endsWith("号") -> "${n}楼"
        n.all { it.isDigit() } -> "${n}号楼"
        else -> n
    }
}

internal fun areaLabel(area: ShowerArea): String {
    val floor = when {
        area.floor.isBlank() -> ""
        area.floor.contains("层") -> area.floor
        else -> "${area.floor}层"
    }
    val gender = when (area.genderLimit.lowercase()) {
        "male", "1", "男" -> "男"
        "female", "2", "女" -> "女"
        else -> ""
    }
    val prefix = listOf(floor, gender).filter { it.isNotBlank() }.joinToString(" ")
    return if (prefix.isBlank()) area.name else "$prefix ${area.name}"
}

@Composable
internal fun ShowerLocationSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    orgs: List<ShowerOrg>,
    orgAreas: List<ShowerOrg>,
    buildings: List<ShowerBuilding>,
    areas: List<ShowerArea>,
    selectedOrgId: String,
    selectedOrgAreaId: String,
    selectedBuildingId: String,
    selectedAreaId: String,
    onSelectOrg: (String) -> Unit,
    onSelectOrgArea: (String) -> Unit,
    onSelectBuilding: (String) -> Unit,
    onSelectArea: (String) -> Unit,
) {
    val haptics = rememberPrismHaptics()
    val motion = rememberPrismMotion()
    PrismSnapSheet(visible = visible, onDismiss = onDismiss, paneTitle = "洗浴位置") {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "header") {
                Column(
                    Modifier.fillMaxWidth().animateItem(
                        fadeInSpec = motion.tween(PrismMotion.Quick),
                        placementSpec = motion.springSmooth(),
                        fadeOutSpec = motion.tween(PrismMotion.Fast),
                    ),
                ) {
                    Text("洗浴位置", style = pageTitleStyle())
                    Text(
                        "依次选择学校、校区、楼栋和区域",
                        style = footnoteStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (orgs.isNotEmpty()) {
                item(key = "org-header") {
                    SectionHeader(
                        "学校",
                        Modifier.animateItem(
                            fadeInSpec = motion.tween(PrismMotion.Quick),
                            placementSpec = motion.springSmooth(),
                            fadeOutSpec = motion.tween(PrismMotion.Fast),
                        ),
                    )
                }
                item(key = "org-list") {
                    PrismGroupedList(
                        modifier = Modifier.animateItem(
                            fadeInSpec = motion.tween(PrismMotion.Quick),
                            placementSpec = motion.springSmooth(),
                            fadeOutSpec = motion.tween(PrismMotion.Fast),
                        ),
                    ) {
                        orgs.forEach { org ->
                            LocationOption(
                                title = org.name,
                                selected = org.id == selectedOrgId,
                                onClick = { haptics.select(); onSelectOrg(org.id) },
                            )
                        }
                    }
                }
            }
            if (orgAreas.isNotEmpty()) {
                item(key = "area-header") {
                    SectionHeader(
                        "校区",
                        Modifier.animateItem(
                            fadeInSpec = motion.tween(PrismMotion.Quick),
                            placementSpec = motion.springSmooth(),
                            fadeOutSpec = motion.tween(PrismMotion.Fast),
                        ),
                    )
                }
                item(key = "area-list") {
                    PrismGroupedList(
                        modifier = Modifier.animateItem(
                            fadeInSpec = motion.tween(PrismMotion.Quick),
                            placementSpec = motion.springSmooth(),
                            fadeOutSpec = motion.tween(PrismMotion.Fast),
                        ),
                    ) {
                        orgAreas.forEach { item ->
                            LocationOption(
                                title = item.name,
                                selected = item.id == selectedOrgAreaId,
                                onClick = { haptics.select(); onSelectOrgArea(item.id) },
                            )
                        }
                    }
                }
            }
            if (buildings.isNotEmpty()) {
                item(key = "building-header") {
                    SectionHeader(
                        "楼栋",
                        Modifier.animateItem(
                            fadeInSpec = motion.tween(PrismMotion.Quick),
                            placementSpec = motion.springSmooth(),
                            fadeOutSpec = motion.tween(PrismMotion.Fast),
                        ),
                    )
                }
                item(key = "building-list") {
                    PrismGroupedList(
                        modifier = Modifier.animateItem(
                            fadeInSpec = motion.tween(PrismMotion.Quick),
                            placementSpec = motion.springSmooth(),
                            fadeOutSpec = motion.tween(PrismMotion.Fast),
                        ),
                    ) {
                        buildings.forEach { building ->
                            LocationOption(
                                title = buildingLabel(building.name),
                                selected = building.id == selectedBuildingId,
                                onClick = { haptics.select(); onSelectBuilding(building.id) },
                            )
                        }
                    }
                }
            }
            if (areas.isNotEmpty()) {
                item(key = "room-header") {
                    SectionHeader(
                        "区域",
                        Modifier.animateItem(
                            fadeInSpec = motion.tween(PrismMotion.Quick),
                            placementSpec = motion.springSmooth(),
                            fadeOutSpec = motion.tween(PrismMotion.Fast),
                        ),
                    )
                }
                item(key = "room-list") {
                    PrismGroupedList(
                        modifier = Modifier.animateItem(
                            fadeInSpec = motion.tween(PrismMotion.Quick),
                            placementSpec = motion.springSmooth(),
                            fadeOutSpec = motion.tween(PrismMotion.Fast),
                        ),
                    ) {
                        areas.forEach { area ->
                            LocationOption(
                                title = areaLabel(area),
                                subtitle = "空闲 ${area.idleNum}/${area.totalNum} · 排队 ${area.queueNum} 人",
                                selected = area.id == selectedAreaId,
                                onClick = { haptics.select(); onSelectArea(area.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocationOption(
    title: String,
    selected: Boolean,
    subtitle: String? = null,
    onClick: () -> Unit,
) {
    PrismRow(
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        trailing = if (selected) {
            {
                PrismCheckMark(checked = true)
            }
        } else {
            null
        },
    )
}

@Composable
private fun SelectorRow(
    label: String,
    value: String,
    options: List<Pair<String, String>>,
    enabled: Boolean = true,
    onSelect: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = footnoteStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        Box {
            PrismTextButton(onClick = { open = true }, enabled = enabled && options.isNotEmpty()) {
                Text(value.ifBlank { "请选择" }, style = subheadlineStyle())
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = "选择$label")
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { (id, text) ->
                    DropdownMenuItem(
                        text = { Text(text) },
                        onClick = {
                            open = false
                            onSelect(id)
                        },
                    )
                }
            }
        }
    }
}
/**
 * 设备与统计标签共用主题三态色：空闲 = 主色、预约 = 次色、洗浴中 = 第三色。
 * 故障/维护使用错误色，与正常洗浴状态区分。
 */
@Composable
internal fun deviceStatusColors(state: Int, reservedByMe: Boolean): Triple<Color, Color, ImageVector> = when {
    reservedByMe || state == 2 -> Triple(
        MaterialTheme.colorScheme.secondaryContainer,
        MaterialTheme.colorScheme.onSecondaryContainer,
        Icons.Rounded.Schedule,
    )
    state == 0 -> Triple(
        MaterialTheme.colorScheme.primaryContainer,
        MaterialTheme.colorScheme.onPrimaryContainer,
        Icons.Rounded.WaterDrop,
    )
    state == 1 -> Triple(
        MaterialTheme.colorScheme.tertiaryContainer,
        MaterialTheme.colorScheme.onTertiaryContainer,
        Icons.Rounded.Shower,
    )
    else -> Triple(
        MaterialTheme.colorScheme.errorContainer,
        MaterialTheme.colorScheme.onErrorContainer,
        Icons.Rounded.WarningAmber,
    )
}

@Composable
internal fun DeviceCard(
    device: ShowerDevice,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    reservedByMe: Boolean = false,
) {
    val haptics = rememberPrismHaptics()
    val motion = rememberPrismMotion()
    val (targetBadgeBg, targetBadgeTint, statusIcon) = deviceStatusColors(device.state, reservedByMe)
    // 卡片只保留三态：空闲 / 预约 / 洗浴。计时与剩余时间等细节留在设备详情页。
    val statusText = when {
        reservedByMe || device.state == 2 -> "预约"
        device.state == 0 -> "空闲"
        device.state == 1 -> "洗浴"
        else -> "故障"
    }
    val bg by animateColorAsState(
        targetValue = targetBadgeBg,
        animationSpec = motion.tween(PrismMotion.Standard),
        label = "device-bg",
    )
    val onBg by animateColorAsState(
        targetValue = targetBadgeTint,
        animationSpec = motion.tween(PrismMotion.Standard),
        label = "device-content",
    )
    PrismCard(
        onClick = {
            haptics.tap()
            onClick()
        },
        containerColor = surfaceColorOf(SurfaceLevel.Card),
        corner = if (reservedByMe) 28f else 16f,
        modifier = modifier,
        // 每行 4 张卡时列宽较窄，收紧内边距，图标/号码/状态统一水平居中。
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            IconBadge(statusIcon, container = bg, tint = onBg)
            Text(
                device.name,
                style = headlineStyle(),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            Surface(color = bg, shape = RoundedCornerShape(percent = 50)) {
                Text(
                    statusText,
                    style = caption2Style(),
                    color = onBg,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
    }
}

/** 预约剩余秒数：服务端 remainTime 作为起点，本地只负责每秒递减。 */
@Composable
internal fun rememberReservationRemaining(expiresAt: Long): Int {
    // 每秒递减的本地时钟：原生 Long 状态，避免每秒一次的自动装箱。
    var now by remember(expiresAt) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(expiresAt) {
        while (true) {
            now = System.currentTimeMillis()
            if (now >= expiresAt) break
            kotlinx.coroutines.delay(1000)
        }
    }
    return ((expiresAt - now) / 1000).toInt().coerceAtLeast(0)
}

/** 预约卡片：显示服务端下发的剩余时间，超时自动取消。 */
@Composable
internal fun ReservationCard(
    reservation: ShowerReservation,
    busy: Boolean,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onExpired: () -> Unit,
) {
    val remaining = rememberReservationRemaining(reservation.expiresAt)
    LaunchedEffect(remaining) {
        if (remaining <= 0) onExpired()
    }
    val motion = rememberPrismMotion()
    val urgent = remaining <= 60
    val timerColor = if (urgent) PrismStatus.warning() else MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.Track)
    val ringColor by animateColorAsState(
        targetValue = timerColor,
        animationSpec = motion.tween(PrismMotion.Standard),
        label = "reservation-ring",
    )
    val total = reservation.maxWaitSeconds.coerceAtLeast(1)
    val fraction = (remaining.toFloat() / total).coerceIn(0f, 1f)
    PrismCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = surfaceColorOf(SurfaceLevel.Card),
        corner = 28f,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 5.dp.toPx()
                    val inset = stroke / 2f
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * fraction,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
                Text(
                    text = "%d:%02d".format(remaining / 60, remaining % 60),
                    style = caption2Style().copy(fontFeatureSettings = "tnum"),
                    color = if (urgent) PrismStatus.warning() else MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "已预约 ${reservation.deviceName} · 等待启动",
                    style = headlineStyle(),
                    color = if (urgent) PrismStatus.warning() else MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    if (remaining > 0) {
                        "请在倒计时内启动设备，超时后应用会尝试取消 · ${reservation.areaName.ifBlank { "当前区域" }}"
                    } else {
                        "预约已过期，正在取消，请重新预约"
                    },
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "请在倒计时内手动启动设备。",
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        PrismActionRow {
            PrismButton(onClick = onStart, enabled = remaining > 0 && !busy, loading = busy) {
                Icon(Icons.Rounded.PlayArrow, null)
                Spacer(Modifier.width(6.dp))
                Text("启动设备", maxLines = 1, softWrap = false)
            }
            PrismTextButton(onClick = onCancel, enabled = !busy) {
                Text("取消预约", maxLines = 1, softWrap = false)
            }
        }
    }
}

private fun Modifier.align2(): Modifier = this.then(Modifier)
