package com.union.campus.ui.screens.life

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Clock
import com.composables.icons.lucide.Droplet
import com.composables.icons.lucide.History
import com.composables.icons.lucide.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.union.campus.core.AppError
import com.union.campus.core.userFacingMessage
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.ShowerDevice
import com.union.campus.ui.prism.RefreshFeedbackMode
import kotlinx.coroutines.flow.first
import com.union.campus.ui.common.ScrollablePageColumn
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.prism.PrismRefreshContainer
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.PrismAlertDialog
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismNoticeBanner
import com.union.campus.ui.prism.PrismNoticeTone
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.pageTitleStyle
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismMesh
import com.union.campus.ui.prism.rememberPrismMeshPainter
import com.union.campus.ui.prism.PrismIconSize
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.common.UiFailure
import com.union.campus.ui.common.UiFailureBanner
import com.union.campus.ui.common.formatUpdatedAt
import androidx.compose.foundation.layout.size

// ---------------- 设备详情 ----------------

private fun deviceStatusRefreshFailureMessage(detail: String? = null): String =
    if (detail.isNullOrBlank()) {
        "设备状态刷新失败，当前显示最近成功快照"
    } else {
        "设备状态刷新失败：$detail，当前显示最近成功快照"
    }

/** 设备详情：设备状态、最近使用、预约与预约等待内启动。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceDetailScreen(
    device: ShowerDevice,
    areaName: String,
    onBack: () -> Unit,
    onOpenSession: () -> Unit,
    modifier: Modifier = Modifier,
    areaId: String = "",
) {
    val shower = ServiceLocator.showerRepository
    val settings = ServiceLocator.settings
    val ops = rememberShowerReservationOps()
    val reservation by shower.reservation.collectAsState()
    var reserveConfirm by remember { mutableStateOf(false) }
    var startConfirm by remember { mutableStateOf<Triple<ShowerDevice, String, String>?>(null) }
    var result by remember { mutableStateOf<String?>(null) }
    var buildingName by remember { mutableStateOf("") }
    val activeSession by shower.activeSession.collectAsState(initial = null)
    // 设备状态以最近成功快照为准；释放后按钮随快照同步，失败不清空已显示内容。
    // 快照按 UUID 记忆：同一实例换到另一台设备时不能沿用上一台的快照。
    var deviceState by remember(device.uuid) { mutableStateOf(device) }
    var refreshing by remember { mutableStateOf(false) }
    var refreshError by remember(device.uuid) { mutableStateOf<String?>(null) }
    var refreshedAt by remember(device.uuid) { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        buildingName = settings.lastShowerBuilding.first()
    }

    /** 手动刷新设备状态：失败保留最近成功快照并标示更新时间。 */
    fun refreshDeviceStatus() {
        if (refreshing) return
        refreshing = true
        launchUi {
            try {
                val latest = shower.deviceStatusByUuid(device.uuid, areaId)
                if (latest != null) {
                    deviceState = latest
                    refreshedAt = System.currentTimeMillis()
                    refreshError = null
                } else {
                    refreshError = deviceStatusRefreshFailureMessage()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: AppError) {
                refreshError = deviceStatusRefreshFailureMessage(e.userMessage)
            } catch (e: Exception) {
                refreshError = deviceStatusRefreshFailureMessage(e.userFacingMessage())
            } finally {
                refreshing = false
            }
        }
    }

    // 预约倒计时以服务端 remainTime 为准，定时回读，避免本地时钟/后台停留造成偏差。
    // 轮询只在页面 RESUMED 时跑：切到后台立即停，回到前台先立刻核对一次再按 15s 节奏回读。
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(device.uuid, areaId, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                shower.refreshReservation()
                // 设备状态：按 UUID 刷新，失败保留最近成功快照，不做整页失败。
                try {
                    val latestDevice = shower.deviceStatusByUuid(device.uuid, areaId)
                    if (latestDevice != null) {
                        deviceState = latestDevice
                        refreshedAt = System.currentTimeMillis()
                        refreshError = null
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    refreshError = deviceStatusRefreshFailureMessage(e.userFacingMessage())
                }
                kotlinx.coroutines.delay(15_000)
            }
        }
    }

    if (reserveConfirm) {
        val buildingText = buildingName.takeIf { it.isNotBlank() }?.let(::buildingLabel)
            ?: SHOWER_UNNAMED_BUILDING
        PrismAlertDialog(
            title = "预约洗浴设备",
            body = showerReservationConfirmBody(device.name, buildingText, areaName),
            confirmText = "预约",
            onConfirm = {
                // 提交前同步检查并置 reserving：请求在途时再次确认会被忽略，
                // 按钮显示 loading，整段请求结束才 finally 释放。
                if (!ops.reserving) {
                    reserveConfirm = false
                    ops.reserve(
                        device = device,
                        areaNameFor = { areaName },
                        onResult = { result = it },
                        requireNoExistingReservation = false,
                    )
                }
            },
            onDismiss = { reserveConfirm = false },
        )
    }
    startConfirm?.let { (target, areaText, buildingText) ->
        val confirmation = remember(target) { ShowerStartConfirmation(target) { startConfirm = null } }
        PrismAlertDialog(
            title = "启动设备",
            body = showerStartConfirmationBody(target.name, buildingText, areaText),
            confirmText = "启动设备",
            onConfirm = {
                confirmation.confirm {
                    // 确认时重新核对预约；busy 同步置位，连点不会提交第二次。
                    if (!ops.busy) ops.startFromLocked(
                        areaNameFor = { areaText },
                        buildingNameFor = { buildingText },
                        onResult = { result = it },
                        onReadyToConfirm = { latest, latestArea, latestBuilding ->
                            confirmation.startIfValid(
                                reservation = latest,
                                onInvalid = {
                                    result = if (latest.deviceUuid != target.uuid) {
                                        "预约设备已变化，请核对后重新启动"
                                    } else {
                                        "预约已超时或取消，请重新预约"
                                    }
                                },
                            ) { verified ->
                                ops.performStart(
                                    device = verified.copy(name = latest.deviceName),
                                    areaName = latestArea,
                                    buildingName = latestBuilding,
                                    onResult = { result = it },
                                    onOpenSession = onOpenSession,
                                    onFailure = {
                                        shower.refreshReservation()
                                    },
                                    refreshOnAnyFailure = true,
                                )
                            }
                        },
                    )
                }
            },
            onDismiss = confirmation::dismiss,
        )
    }
    LifeResultDialog(title = "洗浴操作结果", message = result, onDismiss = { result = null })

    // 只有当预约的正是当前详情这台设备时才整页切换为全屏锁定页：
    // 预约的是别的设备时不再劫持本页，改由下方「已在 X 预约」提示条说明，返回键也能正常退出，
    // 避免把用户困在错误设备的锁定页里。启动仍以预约数据定位设备，不读当前 device。
    val lockedReservation = reservation?.takeIf { it.deviceUuid == deviceState.uuid }
    if (lockedReservation != null) {
        // 按 Q19 暂定，锁定页接管时刻意硬切：立即移除可操作的设备详情，观感复核后再统一决定是否淡变。
        ShowerReservationScreen(
            reservation = lockedReservation,
            buildingName = buildingName,
            busy = ops.busy,
            onStart = {
                ops.startFromLocked(
                    areaNameFor = { areaName },
                    buildingNameFor = { buildingName },
                    onResult = { result = it },
                    onReadyToConfirm = { latest, areaText, buildingText ->
                        // 从详情页进入锁定页后当前设备可能已不是预约设备（例如先预约 A、再打开 B 的详情），
                        // 因此这里只依赖预约里的 uuid/name 构造启动目标，不读取区域设备列表。
                        val target = ShowerDevice(
                            uuid = latest.deviceUuid,
                            name = latest.deviceName,
                            state = 2,
                        )
                        startConfirm = Triple(target, areaText, buildingText)
                    },
                )
            },
            onCancel = {
                ops.cancel(
                    expected = lockedReservation,
                    onResult = { result = it },
                )
            },
            onExpired = { shower.expireReservation(lockedReservation) },
            modifier = Modifier.fillMaxSize(),
        )
        return
    }

    val reservedHere = reservation?.deviceUuid == deviceState.uuid

    UnionScreenScaffold(
        onBack = onBack,
        modifier = modifier,
        actions = {
            if (shower.isBound()) {
                PrismRefreshButton(
                    refreshing = refreshing,
                    contentDescription = "刷新设备状态",
                    enabled = !refreshing,
                    onClick = { refreshDeviceStatus() },
                )
            }
        },
    ) { padding ->
        PrismRefreshContainer(
            feedbackMode = if (shower.isBound()) RefreshFeedbackMode.Toolbar else RefreshFeedbackMode.PullIndicator,
            refreshing = refreshing,
            onRefresh = { refreshDeviceStatus() },
            modifier = Modifier.padding(padding),
        ) {
        // 预约卡/提示条出现或消失时整页高度平滑让位，避免下方内容被硬顶一下。
        ScrollablePageColumn(padding = PaddingValues(0.dp), animateSize = true) {
            ReservationRetry(shower)
            val (deviceContainer, deviceOnContainer, deviceIcon) = deviceStatusColors(deviceState.state, reservedHere)
            // 设备主 Hero：低透明 Mesh 氛围；底色仍为不透明设备状态色，Mesh 叠在卡内，阴影只在外圈。
            PrismCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = deviceContainer,
                corner = PrismShapeRole.Hero,
                contentPadding = PaddingValues(PrismSpace.CardHero),
                meshPainter = rememberPrismMeshPainter(alpha = PrismMesh.SurfaceAlpha),
            ) {
                Icon(deviceIcon, null, tint = deviceOnContainer, modifier = Modifier.size(PrismIconSize.Row))
                Spacer(Modifier.height(12.dp))
                Text(deviceState.name, style = pageTitleStyle(), color = deviceOnContainer)
                Spacer(Modifier.height(4.dp))
                val heroStatus = when {
                    reservedHere -> "$SHOWER_STATUS_RESERVED · 等待启动"
                    deviceState.state == 0 -> "$SHOWER_STATUS_IDLE · 可预约"
                    else -> showerDeviceStatusText(deviceState.state)
                }
                Text(
                    listOf(areaName, heroStatus)
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    style = subheadlineStyle(),
                    color = deviceOnContainer,
                )
            }
            if (activeSession != null) {
                PrismNoticeBanner(
                    title = "洗浴中",
                    message = "返回洗浴页，进入本次洗浴后结束。",
                    tone = PrismNoticeTone.Warning,
                    icon = Lucide.Droplet,
                )
            }
            val otherReservation = reservation
            if (!reservedHere && otherReservation != null) {
                PrismNoticeBanner(
                    title = "已在 ${otherReservation.deviceName} 预约",
                    message = "请先启动或取消该预约。",
                    tone = PrismNoticeTone.Info,
                    icon = Lucide.Clock,
                )
            }
            // 最近一次成功刷新快照的时间；刷新失败时把原因留在页内，不整页替换。
            if (refreshError != null) {
                // A3：刷新失败走持久横幅（liveRegion 播报由横幅组件承担），不整页替换快照。
                UiFailureBanner(
                    failure = UiFailure(message = refreshError ?: ""),
                    modifier = Modifier.fillMaxWidth(),
                )
            } else if (refreshedAt > 0) {
                Text(
                    formatUpdatedAt(refreshedAt),
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // S5：分组头走 PrismSection 单一实现（自带 T24/B8），不再手动叠 SectionHeader。
            PrismSection(title = "设备状态") {
            // 剩余时间按状态使用正确标签；空闲且无数据时隐藏，避免把剩余时间当历史。
            val remainingLabel = when {
                reservedHere || deviceState.state == 2 -> "预约剩余时间"
                deviceState.state == 1 -> "剩余时间"
                else -> null
            }
            PrismGroupedList {
                PrismRow(title = "当前状态", subtitle = when {
                    reservedHere -> "$SHOWER_STATUS_RESERVED · 请在倒计时内启动"
                    deviceState.state == 0 -> "$SHOWER_STATUS_IDLE · 可预约"
                    else -> showerDeviceStatusText(deviceState.state)
                }, leading = { IconBadge(Lucide.Droplet) })
                if (remainingLabel != null && deviceState.remainingText.isNotBlank()) {
                    PrismRow(
                        title = remainingLabel,
                        subtitle = deviceState.remainingText,
                        leading = { IconBadge(Lucide.Clock) },
                    )
                }
                // 只有服务端给出真正的历史使用记录时才展示“最近使用”。
                if (deviceState.lastUsed.isNotBlank()) {
                    PrismRow(
                        title = "最近使用",
                        subtitle = deviceState.lastUsed,
                        leading = { IconBadge(Lucide.History) },
                    )
                }
                PrismRow(title = "故障信息", subtitle = if (deviceState.state !in 0..2) "设备异常，请更换设备或联系管理人员" else "暂无故障码", leading = { IconBadge(Lucide.Info) })
            }
            }
            when {
                deviceState.state == 0 -> PrismButton(
                    onClick = { if (!ops.reserving) reserveConfirm = true },
                    enabled = activeSession == null && otherReservation == null && !ops.reserving,
                    loading = ops.reserving,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Lucide.Clock, null, modifier = Modifier.size(PrismIconSize.Row))
                    Text(
                        when {
                            activeSession != null -> "洗浴中"
                            otherReservation != null -> "先启动或取消其他预约"
                            else -> "预约此设备"
                        },
                    )
                }
                else -> {
                    // 设备不可用：保持禁用，并让状态描述说明"为什么不能预约"，
                    // 不能只靠灰色外观表达禁用。
                    val unavailableReason = when (deviceState.state) {
                        1 -> "设备使用中，暂不可预约"
                        2 -> "设备已被他人预约，暂不可用"
                        else -> "设备故障或维护中，暂不可用"
                    }
                    PrismButton(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { stateDescription = unavailableReason },
                    ) {
                        Text(
                            unavailableReason,
                        )
                    }
                }
            }
            if (!reservedHere && deviceState.state == 0) {
                Text(
                    "预约后，在倒计时内手动启动设备。",
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        }
    }
}
