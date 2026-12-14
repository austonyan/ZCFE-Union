package com.union.campus.ui.screens.life

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WaterDrop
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
import com.union.campus.data.repo.formatShowerEpoch
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.ShowerDevice
import com.union.campus.domain.ShowerReservation
import kotlinx.coroutines.flow.first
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
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismMessageTone
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.pageTitleStyle
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismIconSize
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.common.UiFailure
import com.union.campus.ui.common.UiFailureBanner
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
    val messenger = LocalPrismMessenger.current
    val motion = rememberPrismMotion()
    var reserveConfirm by remember { mutableStateOf(false) }
    // 初次预约提交防重：提交前同步置位，整段请求 finally 释放。
    var reserving by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var buildingName by remember { mutableStateOf("") }
    var reservation by remember { mutableStateOf<ShowerReservation?>(null) }
    var reservationBusy by remember { mutableStateOf(false) }
    var expiredGuard by remember { mutableStateOf<String?>(null) }
    val activeSession by shower.activeSession.collectAsState(initial = null)
    // 设备状态以最近成功快照为准；释放后按钮随快照同步，失败不清空已显示内容。
    // 快照按 UUID 记忆：同一实例换到另一台设备时不能沿用上一台的快照。
    var deviceState by remember(device.uuid) { mutableStateOf(device) }
    var refreshing by remember { mutableStateOf(false) }
    var refreshError by remember(device.uuid) { mutableStateOf<String?>(null) }
    var refreshedAt by remember(device.uuid) { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        buildingName = settings.lastShowerBuilding.first()
        reservation = runCatching { shower.refreshReservation() }.getOrNull()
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
                // 预约状态：一次网络抖动不误解锁，只有本地倒计时也已结束才退出锁定页。
                try {
                    val latest = shower.refreshReservation()
                    if (latest != null) {
                        reservation = latest
                    } else if ((reservation?.expiresAt ?: 0L) <= System.currentTimeMillis()) {
                        reservation = null
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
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

    fun cancelReservation() {
        val r = reservation ?: return
        if (reservationBusy) return
        reservationBusy = true
        launchUi {
            try {
                shower.cancelReserve(r.deviceUuid)
                reservation = null
                expiredGuard = null
                messenger.info("已取消预约")
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: AppError) {
                result = e.userMessage
            } catch (e: Exception) {
                result = "取消预约失败：${e.userFacingMessage()}"
            } finally {
                reservationBusy = false
            }
        }
    }

    fun reservationExpired() {
        val r = reservation ?: return
        if (expiredGuard == r.deviceUuid) return
        // 与启动/取消共用同一个操作状态：启动请求在途时不要并发发出取消，
        // 否则取消先落地会让本次有效启动回落到“请先预约”。
        if (reservationBusy) return
        expiredGuard = r.deviceUuid
        reservationBusy = true
        launchUi {
            try {
                runCatching { shower.cancelReserve(r.deviceUuid) }
                reservation = runCatching { shower.refreshReservation() }.getOrNull()
                messenger.warning(SHOWER_RESERVATION_EXPIRED_MESSAGE)
            } finally {
                reservationBusy = false
            }
        }
    }

    /**
     * 全屏锁定页的「启动设备」：用预约数据启动被预约的那台设备。
     *
     * 从详情页进入锁定页后当前设备可能已不是预约设备（例如先预约 A、再打开 B 的详情），
     * 因此这里只依赖预约里的 uuid/name 构造启动目标，不读取区域设备列表。
     */
    fun startLockedReservation() {
        if (reservationBusy) return
        reservationBusy = true
        launchUi {
            try {
                val latest = shower.refreshReservation()
                if (latest == null) {
                    reservation = null
                    result = "预约已超时或取消，请重新预约"
                    return@launchUi
                }
                reservation = latest
                val target = ShowerDevice(
                    uuid = latest.deviceUuid,
                    name = latest.deviceName,
                    state = 2,
                )
                shower.startShower(target, latest.areaName.ifBlank { areaName }, buildingName)
                reservation = null
                expiredGuard = null
                messenger.feedback(PrismMessageTone.Success)
                onOpenSession()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: AppError) {
                result = showerStartFailureMessage(e.userMessage)
                reservation = runCatching { shower.refreshReservation() }.getOrNull()
            } catch (e: Exception) {
                result = showerStartFailureMessage(e.userFacingMessage())
                reservation = runCatching { shower.refreshReservation() }.getOrNull()
            } finally {
                reservationBusy = false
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
                if (!reserving) {
                    reserveConfirm = false
                    reserving = true
                    launchUi {
                        try {
                            val r = shower.reserveDevice(device, areaName)
                            reservation = r
                            expiredGuard = null
                            if (r != null) {
                                messenger.success("预约成功，请在倒计时内启动设备")
                            } else {
                                messenger.info("预约已提交，结果待确认。稍后查看预约状态，勿重复预约。")
                            }
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: AppError) {
                            result = e.userMessage
                        } catch (e: Exception) {
                            result = "预约失败：${e.userFacingMessage()}"
                        } finally {
                            reserving = false
                        }
                    }
                }
            },
            onDismiss = { reserveConfirm = false },
        )
    }
    if (result != null) {
        PrismAlertDialog(title = "洗浴操作结果", body = result ?: "", confirmText = "关闭", dismissText = null,
            onConfirm = { result = null }, onDismiss = { result = null })
    }

    // 预约存在时整页切换为全屏锁定页：与洗浴中页共用同一骨架，系统返回也只提示。
    // 启动走 startLockedReservation()，以预约数据定位设备，而不是详情页当前的 device。
    val lockedReservation = reservation
    if (lockedReservation != null) {
        // 按 Q19 暂定，锁定页接管时刻意硬切：立即移除可操作的设备详情，观感复核后再统一决定是否淡变。
        ShowerReservationScreen(
            reservation = lockedReservation,
            buildingName = buildingName,
            busy = reservationBusy,
            onStart = ::startLockedReservation,
            onCancel = ::cancelReservation,
            onExpired = ::reservationExpired,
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
            refreshing = refreshing,
            onRefresh = { refreshDeviceStatus() },
            modifier = Modifier.padding(padding),
        ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                // 预约卡/提示条出现或消失时整页高度平滑让位，避免下方内容被硬顶一下。
                .animateContentSize(motion.defaultSpatial())
                .padding(start = PrismSpace.Page, end = PrismSpace.Page, bottom = PrismSpace.Bottom),
            verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
        ) {
            val (deviceContainer, deviceOnContainer, deviceIcon) = deviceStatusColors(deviceState.state, reservedHere)
            PrismCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = deviceContainer,
                corner = PrismShapeRole.Hero,
                contentPadding = PaddingValues(PrismSpace.CardHero),
            ) {
                Icon(deviceIcon, null, tint = deviceOnContainer, modifier = Modifier.size(PrismIconSize.Row))
                Spacer(Modifier.height(12.dp))
                Text(deviceState.name, style = pageTitleStyle(), color = deviceOnContainer)
                Spacer(Modifier.height(4.dp))
                Text(
                    "$areaName · " + when {
                        reservedHere -> "$SHOWER_STATUS_RESERVED · 等待启动"
                        deviceState.state == 0 -> "$SHOWER_STATUS_IDLE · 可预约"
                        else -> showerDeviceStatusText(deviceState.state)
                    },
                    style = subheadlineStyle(),
                    color = deviceOnContainer,
                )
            }
            if (activeSession != null) {
                PrismNoticeBanner(
                    title = "洗浴中",
                    message = "返回洗浴页，进入本次洗浴后结束。",
                    tone = PrismNoticeTone.Warning,
                    icon = Icons.Rounded.WaterDrop,
                )
            }
            val otherReservation = reservation
            if (!reservedHere && otherReservation != null) {
                PrismNoticeBanner(
                    title = "已在 ${otherReservation.deviceName} 预约",
                    message = "请先启动或取消该预约。",
                    tone = PrismNoticeTone.Info,
                    icon = Icons.Rounded.Schedule,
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
                    "设备状态更新于 ${formatShowerEpoch(refreshedAt.toString())}",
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
                }, leading = { IconBadge(Icons.Rounded.WaterDrop) })
                if (remainingLabel != null && deviceState.remainingText.isNotBlank()) {
                    PrismRow(
                        title = remainingLabel,
                        subtitle = deviceState.remainingText,
                        leading = { IconBadge(Icons.Rounded.Schedule) },
                    )
                }
                // 只有服务端给出真正的历史使用记录时才展示“最近使用”。
                if (deviceState.lastUsed.isNotBlank()) {
                    PrismRow(
                        title = "最近使用",
                        subtitle = deviceState.lastUsed,
                        leading = { IconBadge(Icons.Rounded.History) },
                    )
                }
                PrismRow(title = "故障信息", subtitle = if (deviceState.state !in 0..2) "设备异常，请更换设备或联系管理人员" else "暂无故障码", leading = { IconBadge(Icons.Rounded.Info) })
            }
            }
            when {
                deviceState.state == 0 -> PrismButton(
                    onClick = { if (!reserving) reserveConfirm = true },
                    enabled = activeSession == null && otherReservation == null && !reserving,
                    loading = reserving,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Schedule, null, modifier = Modifier.size(PrismIconSize.Row))
                    Text(
                        when {
                            activeSession != null -> "洗浴中"
                            otherReservation != null -> "先启动或取消其他预约"
                            else -> "预约此设备"
                        },
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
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
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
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
