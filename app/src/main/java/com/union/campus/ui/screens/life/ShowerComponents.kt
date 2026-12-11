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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.mutableIntStateOf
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
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismAlpha
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismActionRow
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismCheckMark
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismLoadingIndicator
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSnapSheet
import com.union.campus.ui.prism.PrismMotion
import com.union.campus.ui.prism.PrismStatus
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.PrismValueChip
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
import java.util.Locale

internal const val SHOWER_STATUS_IDLE = "空闲"
internal const val SHOWER_STATUS_IN_USE = "使用中"
internal const val SHOWER_STATUS_RESERVED = "已预约"
internal const val SHOWER_STATUS_FAULT = "故障"

internal const val SHOWER_RESERVATION_EXPIRED_MESSAGE =
    "预约已超时，已尝试取消，请稍后查看预约状态"
private const val SHOWER_START_FAILURE_TEMPLATE =
    "启动失败：%s。请确认设备与预约状态后再操作"
private const val SHOWER_RESERVATION_CONFIRM_TEMPLATE =
    "设备 %s · %s %s\n请在倒计时内启动，超时会尝试取消。"

internal fun showerDeviceStatusText(state: Int): String = when (state) {
    0 -> SHOWER_STATUS_IDLE
    1 -> SHOWER_STATUS_IN_USE
    2 -> SHOWER_STATUS_RESERVED
    else -> SHOWER_STATUS_FAULT
}

internal fun showerStartFailureMessage(detail: String): String =
    String.format(Locale.ROOT, SHOWER_START_FAILURE_TEMPLATE, detail)

internal fun showerReservationConfirmBody(
    deviceName: String,
    buildingName: String,
    areaName: String,
): String = String.format(
    Locale.ROOT,
    SHOWER_RESERVATION_CONFIRM_TEMPLATE,
    deviceName,
    buildingName,
    areaName.ifBlank { "当前区域" },
)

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
    loading: Boolean = false,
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
    // 默认落在第一个未选层级；点上方已选摘要可回到任意已完成层级修改。
    val autoLevel = when {
        selectedOrgId.isBlank() -> 0
        selectedOrgAreaId.isBlank() -> 1
        selectedBuildingId.isBlank() -> 2
        else -> 3
    }
    var editLevel by remember(visible) { mutableIntStateOf(autoLevel) }
    val levelLabels = listOf("学校", "校区", "楼栋", "区域")
    val orgName = orgs.firstOrNull { it.id == selectedOrgId }?.name
    val orgAreaName = orgAreas.firstOrNull { it.id == selectedOrgAreaId }?.name
    val buildingName = buildings.firstOrNull { it.id == selectedBuildingId }
        ?.let { buildingLabel(it.name) }
    val areaName = areas.firstOrNull { it.id == selectedAreaId }?.let { areaLabel(it) }
    val hasSummary = (orgName != null && editLevel != 0) ||
        (orgAreaName != null && editLevel != 1) ||
        (buildingName != null && editLevel != 2) ||
        (areaName != null && editLevel != 3)

    PrismSnapSheet(visible = visible, onDismiss = onDismiss, paneTitle = "洗浴位置") {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("洗浴位置", style = pageTitleStyle())
            if (hasSummary) {
                PrismActionRow {
                    // 当前展开的层级由下方列表承载，摘要里只放已完成的层级。
                    if (orgName != null && editLevel != 0) {
                        PrismValueChip("学校 · $orgName", onClick = { editLevel = 0 })
                    }
                    if (orgAreaName != null && editLevel != 1) {
                        PrismValueChip("校区 · $orgAreaName", onClick = { editLevel = 1 })
                    }
                    if (buildingName != null && editLevel != 2) {
                        PrismValueChip("楼栋 · $buildingName", onClick = { editLevel = 2 })
                    }
                    if (areaName != null && editLevel != 3) {
                        PrismValueChip("区域 · $areaName", onClick = { editLevel = 3 })
                    }
                }
            }
            SectionHeader(levelLabels[editLevel])
            when (editLevel) {
                0 -> LocationOptionList(
                    options = orgs.map { it.id to it.name },
                    selectedId = selectedOrgId,
                    loading = loading,
                    onPick = { haptics.select(); onSelectOrg(it); editLevel = 1 },
                )
                1 -> LocationOptionList(
                    options = orgAreas.map { it.id to it.name },
                    selectedId = selectedOrgAreaId,
                    loading = loading,
                    onPick = { haptics.select(); onSelectOrgArea(it); editLevel = 2 },
                )
                2 -> LocationOptionList(
                    options = buildings.map { it.id to buildingLabel(it.name) },
                    selectedId = selectedBuildingId,
                    loading = loading,
                    onPick = { haptics.select(); onSelectBuilding(it); editLevel = 3 },
                )
                else -> if (areas.isEmpty()) {
                    // 加载中显示骨架/加载文案，不把"还没回来"误报成"暂无可选项"。
                    if (loading) LocationLoading() else LocationEmpty()
                } else {
                    PrismGroupedList {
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
private fun LocationOptionList(
    options: List<Pair<String, String>>,
    selectedId: String,
    loading: Boolean,
    onPick: (String) -> Unit,
) {
    if (options.isEmpty()) {
        // 加载中不显示"暂无可选项"：数据还没回来，空态是谎报。
        if (loading) {
            LocationLoading()
        } else {
            LocationEmpty()
        }
        return
    }
    PrismGroupedList {
        options.forEach { (id, title) ->
            LocationOption(
                title = title,
                selected = id == selectedId,
                onClick = { onPick(id) },
            )
        }
    }
}

/** 位置级联没有可选项时统一使用带图标的空态，避免与加载文本混用。 */
@Composable
private fun LocationEmpty() {
    NullStatus(
        Icons.Rounded.Shower,
        "暂无可选项",
        subtitle = "切换位置或稍后重试",
    )
}

/** 选项列表加载态：小环 + 文案，替代会误导的空态「暂无可选项」。 */
@Composable
private fun LocationLoading() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PrismLoadingIndicator(size = 16.dp)
        Text(
            "正在加载…",
            style = footnoteStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
 * 设备与统计标签共用主题四态色：空闲 = 主色、已预约 = 次色、使用中 = 第三色。
 * 故障使用错误色，与正常设备状态区分。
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
    // 卡片与详情共用四词设备状态；计时与剩余时间等细节留在设备详情页。
    val statusText = showerDeviceStatusText(if (reservedByMe) 2 else device.state)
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
                        "在倒计时内手动启动设备，超时会尝试取消 · ${reservation.areaName.ifBlank { "当前区域" }}"
                    } else {
                        "预约已超时，取消结果待确认，勿重复预约"
                    },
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
