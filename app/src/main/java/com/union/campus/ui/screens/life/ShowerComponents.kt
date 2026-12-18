package com.union.campus.ui.screens.life

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shower
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.union.campus.core.AppError
import com.union.campus.core.userFacingMessage
import com.union.campus.data.repo.ShowerRepository
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.ShowerArea
import com.union.campus.domain.ShowerBuilding
import com.union.campus.domain.ShowerDevice
import com.union.campus.domain.ShowerOrg
import com.union.campus.domain.ShowerReservation
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismActionRow
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismCopy
import com.union.campus.ui.prism.PrismErrorState
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismIconSize
import com.union.campus.ui.prism.PrismLoadingIndicator
import com.union.campus.ui.prism.PrismMessageTone
import com.union.campus.ui.prism.PrismMessenger
import com.union.campus.ui.prism.SkeletonCard
import com.union.campus.ui.prism.SkeletonGrid
import com.union.campus.ui.prism.SkeletonRow
import com.union.campus.ui.prism.PrismSnapSheet
import com.union.campus.ui.prism.SelectableOptionRow
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.PrismValueChip
import com.union.campus.ui.prism.SectionHeader
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.pageTitleStyle
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.ui.prism.rememberPrismHaptics
import com.union.campus.ui.prism.PrismSpec
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.surfaceColorOf
import com.union.campus.ui.prism.MetaChip
import com.union.campus.ui.prism.PrismShapeRole
import java.util.Locale

internal const val SHOWER_STATUS_IDLE = "空闲"
internal const val SHOWER_STATUS_IN_USE = "使用中"
internal const val SHOWER_STATUS_RESERVED = "已预约"
internal const val SHOWER_STATUS_FAULT = "故障"

/** 楼栋名为空时的统一兜底：仅用于独立楼栋字段/标题，不塞进拼接描述句。 */
internal const val SHOWER_UNNAMED_BUILDING = "未命名楼栋"

internal const val SHOWER_RESERVATION_EXPIRED_MESSAGE =
    "预约已超时，已尝试取消，请稍后查看预约状态。"
private const val SHOWER_START_FAILURE_TEMPLATE =
    "启动失败：%s。请确认设备与预约状态后再操作。"
private const val SHOWER_RESERVATION_CONFIRM_TEMPLATE =
    "设备 %s · %s · %s\n请在倒计时内启动，超时会尝试取消。"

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
        n.isBlank() -> SHOWER_UNNAMED_BUILDING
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
    val motion = rememberPrismMotion()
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
                .padding(horizontal = PrismSpace.Page, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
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
            AnimatedContent(
                targetState = editLevel,
                contentKey = { it },
                transitionSpec = { PrismSpec.fadeContentTransform(motion) },
                label = "shower-location-level",
            ) { level ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(levelLabels[level])
                    when (level) {
                        0 -> LocationOptionList(
                            options = orgs.map { it.id to it.name },
                            selectedId = selectedOrgId,
                            loading = loading,
                            onPick = { onSelectOrg(it); editLevel = 1 },
                        )
                        1 -> LocationOptionList(
                            options = orgAreas.map { it.id to it.name },
                            selectedId = selectedOrgAreaId,
                            loading = loading,
                            onPick = { onSelectOrgArea(it); editLevel = 2 },
                        )
                        2 -> LocationOptionList(
                            options = buildings.map { it.id to buildingLabel(it.name) },
                            selectedId = selectedBuildingId,
                            loading = loading,
                            onPick = { onSelectBuilding(it); editLevel = 3 },
                        )
                        else -> if (areas.isEmpty()) {
                            // 加载中显示骨架/加载文案，不把"还没回来"误报成"暂无可选项"。
                            if (loading) LocationLoading() else LocationEmpty()
                        } else {
                            PrismGroupedList(Modifier.selectableGroup()) {
                                areas.forEach { area ->
                                    LocationOption(
                                        title = areaLabel(area),
                                        subtitle = "空闲 ${area.idleNum}/${area.totalNum} · 排队 ${area.queueNum} 人",
                                        selected = area.id == selectedAreaId,
                                        onClick = { onSelectArea(area.id) },
                                    )
                                }
                            }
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
    PrismGroupedList(Modifier.selectableGroup()) {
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
    ShowerLoadingRow(PrismCopy.Loading)
}

@Composable
internal fun ShowerLoadingRow(label: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PrismLoadingIndicator(size = 16.dp)
        Text(
            label,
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
    // 单选行外观/语义/触觉统一走 SelectableOptionRow（外层列表已带 selectableGroup）。
    SelectableOptionRow(
        title = title,
        subtitle = subtitle,
        selected = selected,
        onClick = onClick,
    )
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
        animationSpec = motion.defaultEffects(),
        label = "device-bg",
    )
    val onBg by animateColorAsState(
        targetValue = targetBadgeTint,
        animationSpec = motion.defaultEffects(),
        label = "device-content",
    )
    PrismCard(
        onClick = {
            haptics.tap()
            onClick()
        },
        containerColor = surfaceColorOf(SurfaceLevel.Card),
        // Q3：同网格同排圆角统一 Card 档，状态差异只走底色（reservedByMe 底色逻辑不变）。
        corner = PrismShapeRole.Card,
        modifier = modifier,
        // 登记例外：每行 4 张卡时列宽较窄，收紧内边距 8x12，图标/号码/状态统一水平居中。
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
                // A2：四列窄卡内设备名允许两行，避免长名称被单行省略截断。
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            MetaChip(text = statusText, color = bg, contentColor = onBg)
        }
    }
}

/**
 * 设备信息卡（R3 共用）：预约页与洗浴中页/待确认页的设备名+楼栋区域行只维护这一份。
 * 卡内标题用 headline 档（Q2），扩展行（订单号、开始时间）按需传入。
 */
@Composable
internal fun ShowerDeviceInfoCard(
    deviceName: String,
    buildingName: String,
    areaName: String,
    modifier: Modifier = Modifier,
    orderSn: String? = null,
    startedText: String? = null,
) {
    PrismCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = surfaceColorOf(SurfaceLevel.Card),
        corner = PrismShapeRole.Hero,
        contentPadding = PaddingValues(PrismSpace.CardHero),
    ) {
        Text(deviceName, style = headlineStyle(), color = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(4.dp))
        Text(
            listOf(buildingName, areaName)
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .joinToString(" · "),
            style = subheadlineStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!orderSn.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text("订单号 $orderSn", style = footnoteStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!startedText.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(startedText, style = footnoteStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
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

// ---------------- 设备区阶段壳 ----------------

/** 洗浴设备区的呈现阶段：仅用于状态淡入淡出，不承载业务判断。 */
internal sealed interface ShowerDevicesPhase {
    data object Loading : ShowerDevicesPhase
    data class Error(val message: String) : ShowerDevicesPhase
    data object Unbound : ShowerDevicesPhase
    data class Empty(val title: String, val subtitle: String) : ShowerDevicesPhase
    data object Ready : ShowerDevicesPhase
}

internal const val SHOWER_NO_ORG_MESSAGE = "未找到所属学校。到「我的 → 凭证中心」登录大白U帮。"

/**
 * 洗浴设备区五态外壳：Loading / Error / Unbound / Empty / Ready 槽。
 * 转场（contentKey、label="shower-devices"）收在壳内，调用方只负责阶段推导与 Ready 内容。
 */
@Composable
internal fun ShowerDevicesPhaseContent(
    phase: ShowerDevicesPhase,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit,
    onOpenBind: (() -> Unit)? = null,
    loadingRows: Int = 3,
    ready: @Composable () -> Unit,
) {
    val motion = rememberPrismMotion()
    AnimatedContent(
        targetState = phase,
        modifier = modifier,
        contentKey = { it::class },
        transitionSpec = { PrismSpec.fadeContentTransform(motion) },
        label = "shower-devices",
    ) { dp ->
        when (dp) {
            is ShowerDevicesPhase.Loading -> ShowerDevicesSkeleton(loadingRows)
            is ShowerDevicesPhase.Error -> PrismErrorState(
                message = dp.message,
                hint = if (dp.message == SHOWER_NO_ORG_MESSAGE) "登录入口：「我的 → 凭证中心」" else null,
                onRetry = onRetry,
                action = if (dp.message == SHOWER_NO_ORG_MESSAGE) {
                    { LoginBindButton(onOpenBind) }
                } else {
                    null
                },
            )
            is ShowerDevicesPhase.Unbound -> Column(verticalArrangement = Arrangement.spacedBy(PrismSpace.Item)) {
                NullStatus(Icons.Rounded.Shower, "洗浴未绑定", subtitle = "登录大白U帮后查看空闲设备与排队状态")
                LoginBindButton(onOpenBind)
            }
            is ShowerDevicesPhase.Empty -> NullStatus(
                Icons.Rounded.Shower,
                dp.title,
                subtitle = dp.subtitle,
            )
            is ShowerDevicesPhase.Ready -> ready()
        }
    }
}

/**
 * 洗浴设备区加载骨架：贴合就绪态「设备」区排版——位置/区域卡 + 四列设备网格 + 状态行。
 * 每行 4 张设备卡、卡高约 112dp；横向边距由外层页面提供，这里不再另加。
 */
@Composable
private fun ShowerDevicesSkeleton(rows: Int = 3) {
    Column(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "设备加载中"
                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            },
        verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
    ) {
        // 位置/区域卡。
        SkeletonCard(height = 88.dp)
        // 四列设备网格。
        SkeletonGrid(columns = 4, rows = rows.coerceAtLeast(1), cellHeight = 112.dp)
        // 状态行（队列/统计摘要）。
        SkeletonRow(leading = false, lines = 1)
    }
}

@Composable
private fun LoginBindButton(onOpenBind: (() -> Unit)?) {
    PrismButton(onClick = { onOpenBind?.invoke() }, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Rounded.Shower, null, modifier = Modifier.size(PrismIconSize.Row))
        Text("登录大白U帮")
    }
}

// ---------------- 位置级联解析 ----------------

/**
 * 位置级联统一回落链：当前 → 保存 id → [candidateId]（惰性）→ 保存名称反查 → 第一项。
 * 保持现行解析语义，不对空白 id/名称额外加守卫。
 */
internal suspend fun <T> resolveShowerCascadeTarget(
    items: List<T>,
    currentId: String,
    savedId: String = "",
    savedName: String = "",
    candidateId: suspend () -> String? = { null },
    idOf: (T) -> String,
    nameOf: (T) -> String? = { null },
): T? {
    items.firstOrNull { idOf(it) == currentId }?.let { return it }
    items.firstOrNull { idOf(it) == savedId }?.let { return it }
    val candidate = candidateId()
    if (candidate != null) {
        items.firstOrNull { idOf(it) == candidate }?.let { return it }
    }
    if (nameOf != null) {
        items.firstOrNull { nameOf(it) == savedName }?.let { return it }
    }
    return items.firstOrNull()
}

/** 空列表/失败回落 id：当前非空优先，否则取保存；结果空白或 "0" 视为无效。 */
internal fun showerCascadeFallbackId(currentId: String, savedId: String): String? {
    val id = currentId.ifBlank { savedId }
    return if (id.isNotBlank() && id != "0") id else null
}

// ---------------- 预约操作 ----------------

/**
 * 洗浴首页与设备详情共用的预约操作器：只持有仓储与轻提示，页面差异全部经方法参数承接。
 * 入口均在调用线程同步置 busy/reserving 防重，再交给 [launchUi] 执行请求。
 */
@Stable
internal class ShowerReservationOps(
    private val repository: ShowerRepository,
    private val messenger: PrismMessenger,
) {
    var reservation by mutableStateOf<ShowerReservation?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var reserving by mutableStateOf(false)
        private set

    private var expiredGuard: String? = null

    fun syncReservation(value: ShowerReservation?) {
        reservation = value
    }

    fun syncReservationIfAbsent(value: ShowerReservation?) {
        if (reservation == null && value != null) reservation = value
    }

    fun beginBusy() {
        busy = true
    }

    fun endBusy() {
        busy = false
    }

    fun reserve(
        device: ShowerDevice,
        areaNameFor: () -> String,
        onResult: (String) -> Unit,
        requireNoExistingReservation: Boolean,
        precheck: () -> String? = { null },
        afterChanged: (suspend () -> Unit)? = null,
    ) {
        val blocked = precheck()
        if (blocked != null) {
            onResult(blocked)
            return
        }
        if (reserving) return
        if (requireNoExistingReservation && reservation != null) return
        reserving = true
        val areaText = areaNameFor()
        launchUi {
            try {
                val r = repository.reserveDevice(device, areaText)
                reservation = r
                expiredGuard = null
                afterChanged?.invoke()
                if (r != null) {
                    messenger.success("预约成功，请在倒计时内启动设备")
                } else {
                    messenger.info("预约已提交，结果待确认。稍后查看预约状态，勿重复预约。")
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: AppError) {
                onResult(e.userMessage)
            } catch (e: Exception) {
                onResult("预约失败：${e.userFacingMessage()}")
            } finally {
                reserving = false
            }
        }
    }

    fun cancel(
        onResult: (String) -> Unit,
        fallback: () -> ShowerReservation? = { null },
        afterChanged: (suspend () -> Unit)? = null,
    ) {
        val r = reservation ?: fallback() ?: return
        if (busy) return
        busy = true
        launchUi {
            try {
                repository.cancelReserve(r.deviceUuid)
                reservation = null
                expiredGuard = null
                afterChanged?.invoke()
                messenger.info("已取消预约")
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: AppError) {
                onResult(e.userMessage)
            } catch (e: Exception) {
                onResult("取消预约失败：${e.userFacingMessage()}")
            } finally {
                busy = false
            }
        }
    }

    fun expire(
        fallback: () -> ShowerReservation? = { null },
        afterChanged: (suspend () -> Unit)? = null,
    ) {
        val r = reservation ?: fallback() ?: return
        if (expiredGuard == r.deviceUuid) return
        if (busy) return
        expiredGuard = r.deviceUuid
        busy = true
        launchUi {
            try {
                runCatching { repository.cancelReserve(r.deviceUuid) }
                reservation = runCatching { repository.refreshReservation() }.getOrNull()
                afterChanged?.invoke()
                messenger.warning(SHOWER_RESERVATION_EXPIRED_MESSAGE)
            } finally {
                busy = false
            }
        }
    }

    fun startFromLocked(
        areaNameFor: () -> String,
        buildingNameFor: () -> String,
        onResult: (String) -> Unit,
        onReadyToConfirm: suspend (ShowerReservation, String, String) -> Unit,
        afterChanged: (suspend () -> Unit)? = null,
    ) {
        if (busy) return
        busy = true
        launchUi {
            try {
                val latest = repository.refreshReservation()
                if (latest == null) {
                    reservation = null
                    onResult("预约已超时或取消，请重新预约")
                    return@launchUi
                }
                reservation = latest
                val areaText = latest.areaName.ifBlank { areaNameFor() }
                val buildingText = buildingNameFor()
                onReadyToConfirm(latest, areaText, buildingText)
                afterChanged?.invoke()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: AppError) {
                onResult(e.userMessage)
            } catch (e: Exception) {
                onResult("预约状态刷新失败：${e.userFacingMessage()}")
            } finally {
                busy = false
            }
        }
    }

    suspend fun performStart(
        device: ShowerDevice,
        areaName: String,
        buildingName: String,
        onResult: (String) -> Unit,
        onOpenSession: () -> Unit,
        onFailure: suspend () -> Unit = {},
        refreshOnAnyFailure: Boolean = false,
        afterStartShower: suspend () -> Unit = {},
        afterCleared: () -> Unit = {},
    ) {
        try {
            repository.startShower(device, areaName, buildingName)
            afterStartShower()
            reservation = null
            expiredGuard = null
            afterCleared()
            messenger.feedback(PrismMessageTone.Success)
            onOpenSession()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: AppError) {
            onResult(showerStartFailureMessage(e.userMessage))
            onFailure()
        } catch (e: Exception) {
            onResult(showerStartFailureMessage(e.userFacingMessage()))
            if (refreshOnAnyFailure) onFailure()
        }
    }
}

@Composable
internal fun rememberShowerReservationOps(): ShowerReservationOps {
    val repository = ServiceLocator.showerRepository
    val messenger = LocalPrismMessenger.current
    return remember(repository, messenger) { ShowerReservationOps(repository, messenger) }
}
