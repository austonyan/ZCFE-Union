package com.union.campus.ui.screens.life

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shower
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.union.campus.core.AppError
import com.union.campus.core.logDebugDetail
import com.union.campus.core.userFacingMessage
import com.union.campus.data.repo.isShowerQueueTurn
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.ShowerArea
import com.union.campus.domain.ShowerBuilding
import com.union.campus.domain.ShowerDevice
import com.union.campus.domain.ShowerLastBooking
import com.union.campus.domain.ShowerLedgerSummary
import com.union.campus.domain.ShowerOrg
import com.union.campus.domain.ShowerQueue
import com.union.campus.domain.ShowerReservation
import kotlinx.coroutines.flow.first
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismAlertDialog
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismActionRow
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismErrorState
import com.union.campus.ui.prism.PrismIconButton
import com.union.campus.ui.prism.PrismNoticeBanner
import com.union.campus.ui.prism.PrismNoticeTone
import com.union.campus.ui.prism.PrismMotion
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.CardHeader
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismSkeletonList
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.SectionHeader
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.bodyStyle
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.rememberPrismHaptics
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.ui.prism.surfaceColorOf

// ---------------- 洗浴首页 ----------------

/** 洗浴设备区的呈现阶段：仅用于状态淡入淡出，不承载业务判断。 */
private sealed interface ShowerDevicesPhase {
    data object Loading : ShowerDevicesPhase
    data class Error(val message: String) : ShowerDevicesPhase
    data object Unbound : ShowerDevicesPhase
    data class Empty(val deviceError: String?) : ShowerDevicesPhase
    data object Ready : ShowerDevicesPhase
}

/** 洗浴：位置/设备、预约等待、排队叫号与钱包入口；启动必须经过预约。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShowerScreen(
    onBack: () -> Unit,
    onOpenWallet: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenBind: () -> Unit = {},
    onOpenDevice: (ShowerDevice, ShowerArea?) -> Unit,
    onOpenSession: () -> Unit,
) {
    val shower = ServiceLocator.showerRepository
    val settings = ServiceLocator.settings
    val messenger = LocalPrismMessenger.current
    val haptics = rememberPrismHaptics()
    val motion = rememberPrismMotion()

    var orgs by remember { mutableStateOf<List<ShowerOrg>>(emptyList()) }
    var orgAreas by remember { mutableStateOf<List<ShowerOrg>>(emptyList()) }
    var buildings by remember { mutableStateOf<List<ShowerBuilding>>(emptyList()) }
    var areas by remember { mutableStateOf<List<ShowerArea>>(emptyList()) }
    var devices by remember { mutableStateOf<List<ShowerDevice>>(emptyList()) }
    // 位置选择链保存 id：从设备详情返回后继续停在同一学校/校区/楼栋/区域。
    var orgId by rememberSaveable { mutableStateOf("") }
    var orgAreaId by rememberSaveable { mutableStateOf("") }
    var buildingId by rememberSaveable { mutableStateOf("") }
    var areaId by rememberSaveable { mutableStateOf("") }
    var queueInfo by remember { mutableStateOf<ShowerQueue?>(null) }
    var queueCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var deviceError by remember { mutableStateOf<String?>(null) }
    var startConfirm by remember { mutableStateOf<ShowerDevice?>(null) }
    var reserveTarget by remember { mutableStateOf<ShowerDevice?>(null) }
    var reserveBusy by remember { mutableStateOf(false) }
    var expiredGuard by remember { mutableStateOf<String?>(null) }
    var queueNotifiedFor by remember { mutableStateOf<String?>(null) }
    var queueConfirm by remember { mutableStateOf(false) }
    var cancelQueueConfirm by remember { mutableStateOf(false) }
    var queueBusy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    // StateFlow 直接在组合中 .value 会触发 lint 的 StateFlowValueCalledInComposition；
// collectAsState() 会订阅并在值变化时重组。
    val activeSession by shower.activeSession.collectAsState()
    val hasActiveSession = activeSession != null
    var reservation by remember { mutableStateOf<ShowerReservation?>(null) }
    var reservationBusy by remember { mutableStateOf(false) }
    var locationSheet by remember { mutableStateOf(false) }
    val remindShowerQueue by settings.remindShowerQueue.collectAsState(initial = true)
    // 上次成功预约的设备；「再来一次」入口据此显示。
    val lastBooking by settings.lastShowerBooking.collectAsState(initial = null)
    var reuseBusy by remember { mutableStateOf(false) }
    // 洗澡账本 · 本月：首次进入后台汇总，Loading/失败都只是 null，不影响整页。
    var ledgerSummary by remember { mutableStateOf<ShowerLedgerSummary?>(null) }

    fun loadOrgs() {
        loading = true
        error = null
        launchUi {
            try {
                val list = shower.orgs()
                orgs = list
                if (list.isEmpty()) {
                    // 列表为空或请求失败时，也优先沿用页面里已有的学校，避免返回后被清空。
                    val savedOrg = orgId.ifBlank { settings.lastShowerOrgId.first() }
                    if (savedOrg.isNotBlank() && savedOrg != "0") {
                        orgId = savedOrg
                        error = null
                    } else {
                        error = "未找到所属学校。到「我的 → 凭证中心」重新登录大白U帮"
                        loading = false
                    }
                    return@launchUi
                }
                val saved = settings.lastShowerOrgId.first()
                // 返回本页时优先用保存的学校；失效了再回落到上次记录/第一项。
                val target = list.firstOrNull { it.id == orgId }
                    ?: list.firstOrNull { it.id == saved }
                    ?: list.first()
                orgId = target.id
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: AppError) {
                if (e is AppError.AuthExpired || e is AppError.Network) {
                    error = e.userMessage
                    loading = false
                } else {
                    // 列表为空或请求失败时，也优先沿用页面里已有的学校，避免返回后被清空。
                    val savedOrg = orgId.ifBlank { settings.lastShowerOrgId.first() }
                    if (savedOrg.isNotBlank() && savedOrg != "0") {
                        orgId = savedOrg
                        error = null
                    } else {
                        // 原始细节只进日志；屏幕上一律只给可读文案。
                        e.logDebugDetail("ShowerOrgs")
                        error = "洗浴加载失败：${e.userMessage}"
                        loading = false
                    }
                }
            } catch (e: Exception) {
                error = "洗浴加载失败：${e.userFacingMessage()}"
                loading = false
            }
        }
    }

    fun reload() {
        orgId = ""
        orgAreaId = ""
        buildingId = ""
        areaId = ""
        areas = emptyList()
        devices = emptyList()
        queueInfo = null
        queueCounts = emptyMap()
        loadOrgs()
    }

    /** 手动刷新：复用整页重载；转圈只在手动刷新期间显示。 */
    fun refresh() {
        if (refreshing || loading) return
        refreshing = true
        reload()
    }

    LaunchedEffect(loading) {
        if (refreshing && !loading) refreshing = false
    }

    LaunchedEffect(Unit) {
        if (!shower.isBound()) {
            loading = false
        } else {
            loadOrgs()
            reservation = runCatching { shower.refreshReservation() }.getOrNull()
        }
    }

    // 洗澡账本 · 本月：仅首次进入时后台汇总一次，失败保持 null（不显示），不影响主流程。
    LaunchedEffect(Unit) {
        if (shower.isBound()) {
            ledgerSummary = shower.ledgerSummary()
        }
    }

    // 学校 -> 校区
    LaunchedEffect(orgId) {
        if (orgId.isBlank()) return@LaunchedEffect
        try {
            loading = true
            error = null
            val list = shower.orgAreas(orgId)
            orgAreas = list
            val saved = settings.lastShowerOrgArea.first()
            // 返回本页时保留已选校区；已不存在再按上次记录/第一项回落。
            val target = list.firstOrNull { it.id == orgAreaId }
                ?: list.firstOrNull { it.id == saved }
                ?: list.firstOrNull()
            if (target == null) {
                val fallback = orgAreaId.ifBlank { saved }
                if (fallback.isNotBlank() && fallback != "0") {
                    orgAreaId = fallback
                    error = null
                } else {
                    error = "该学校暂无洗浴校区"
                    loading = false
                }
            } else {
                orgAreaId = target.id
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: AppError) {
            if (e is AppError.AuthExpired || e is AppError.Network) {
                error = e.userMessage
                loading = false
            } else {
                // 校区列表接口异常时，直接用登录返回/上次保存的 orgArea 继续加载
                val fallback = orgAreaId.ifBlank { settings.lastShowerOrgArea.first() }
                if (fallback.isNotBlank() && fallback != "0") {
                    orgAreas = emptyList()
                    orgAreaId = fallback
                    error = null
                } else {
                    // 原始细节只进日志；屏幕上一律只给可读文案。
                    e.logDebugDetail("ShowerOrgAreas")
                    error = "校区加载失败：${e.userMessage}"
                    loading = false
                }
            }
        } catch (e: Exception) {
            error = "校区加载失败：${e.userFacingMessage()}"
            loading = false
        }
    }

    // 校区 -> 楼栋
    LaunchedEffect(orgAreaId) {
        if (orgAreaId.isBlank()) return@LaunchedEffect
        try {
            loading = true
            error = null
            val list = shower.buildings(orgAreaId)
            buildings = list
            val saved = settings.lastShowerBuildingId.first()
            val savedAreaName = settings.lastShowerArea.first()
            // 返回本页时优先保留已选楼栋，再按上次记录/区域名反查/第一栋回落。
            var target = list.firstOrNull { it.id == buildingId }
                ?: list.firstOrNull { it.id == saved }
            // 旧版本只存了区域名称：用区域反查它所在的楼栋，避免一律落在 1 号楼
            if (target == null && savedAreaName.isNotBlank()) {
                val match = runCatching { shower.areasWithState(orgAreaId) }
                    .getOrNull()
                    ?.firstOrNull { it.name == savedAreaName }
                target = list.firstOrNull { it.id == match?.buildingId }
            }
            target = target ?: list.firstOrNull()
            if (target == null) {
                // 楼栋接口不可用/为空时不阻塞区域加载，直接显示该校区全部区域
                buildings = emptyList()
                buildingId = ""
                error = null
            } else {
                buildingId = target.id
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: AppError) {
            if (e is AppError.AuthExpired || e is AppError.Network) {
                error = e.userMessage
                loading = false
            } else {
                buildings = emptyList()
                buildingId = ""
                error = null
            }
        } catch (e: Exception) {
            buildings = emptyList()
            buildingId = ""
            error = null
        }
    }

    // 楼栋 -> 区域
    LaunchedEffect(orgAreaId, buildingId) {
        if (orgAreaId.isBlank()) return@LaunchedEffect
        try {
            loading = true
            error = null
            val list = shower.areasForBuilding(orgAreaId, buildingId)
            areas = list
            val savedId = settings.lastShowerAreaId.first()
            val savedName = settings.lastShowerArea.first()
            // 返回本页时优先保留已选区域；已不存在再按上次记录/名称/第一项回落。
            val target = list.firstOrNull { it.id == areaId }
                ?: list.firstOrNull { it.id == savedId }
                ?: list.firstOrNull { it.name == savedName }
                ?: list.firstOrNull()
            if (target == null) {
                error = "暂无可选洗浴区域"
                loading = false
            } else {
                areaId = target.id
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: AppError) {
            error = e.userMessage
            loading = false
        } catch (e: Exception) {
            error = "区域加载失败：${e.userFacingMessage()}"
            loading = false
        }
    }

    // 区域 -> 设备 + 排队
    LaunchedEffect(areaId, orgAreaId) {
        if (areaId.isBlank() || orgAreaId.isBlank()) return@LaunchedEffect
        try {
            loading = true
            error = null
            deviceError = null
            devices = runCatching { shower.devices(areaId) }.getOrElse { ex ->
                if (ex is kotlinx.coroutines.CancellationException) throw ex
                if (ex is AppError.AuthExpired || ex is AppError.Network) throw ex
                // 设备接口异常（常见 code=139）不要让整页变成“数据源异常”
                deviceError = "切换区域或稍后重试"
                emptyList()
            }
            queueInfo = runCatching { shower.myQueue() }.getOrNull()
            queueCounts = runCatching { shower.queueCounts(orgAreaId) }.getOrDefault(emptyMap())
            val b = buildings.firstOrNull { it.id == buildingId }
            val a = areas.firstOrNull { it.id == areaId }
            if (a != null) {
                settings.setShowerSelection(
                    orgId = orgId,
                    orgAreaId = orgAreaId,
                    buildingId = buildingId,
                    buildingName = b?.name.orEmpty(),
                    areaId = a.id,
                    areaName = a.name,
                )
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: AppError) {
            error = e.userMessage
        } catch (e: Exception) {
            error = "设备加载失败：${e.userFacingMessage()}"
        } finally {
            loading = false
        }
    }

    // 排队进度与设备状态轮询
    LaunchedEffect(areaId, orgAreaId, buildingId) {
        if (areaId.isBlank() || orgAreaId.isBlank() || !shower.isBound()) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(15_000)
            runCatching { queueInfo = shower.myQueue() }
            runCatching { queueCounts = shower.queueCounts(orgAreaId) }
            runCatching { devices = shower.devices(areaId, forceRefresh = true) }
            reservation = runCatching { shower.refreshReservation() }.getOrNull()
            runCatching { shower.areasForBuilding(orgAreaId, buildingId, forceRefresh = true) }
                .getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?.let { areas = it }
        }
    }

    val selectedOrg = orgs.firstOrNull { it.id == orgId }
    val selectedOrgArea = orgAreas.firstOrNull { it.id == orgAreaId }
    val selectedBuilding = buildings.firstOrNull { it.id == buildingId }
    val selectedArea = areas.firstOrNull { it.id == areaId }
    val myQueueAtArea = queueInfo?.takeIf {
        it.areaId == areaId ||
            (it.areaId.isBlank() && (it.areaName.isBlank() || it.areaName == selectedArea?.name))
    }
    val queueNumAtArea = queueCounts[areaId] ?: queueCounts[""] ?: selectedArea?.queueNum ?: 0
    val idleCount = if (devices.isNotEmpty()) devices.count { it.state == 0 } else selectedArea?.idleNum ?: 0
    val queueTurn = isShowerQueueTurn(myQueueAtArea, idleCount)
    val queueTurnDevice = if (queueTurn) devices.firstOrNull { it.state == 0 } else null
    val queueElsewhere = queueInfo != null && queueInfo!!.areaId.isNotBlank() && queueInfo!!.areaId != areaId
    val canReserveNow = !hasActiveSession && reservation == null && !queueElsewhere &&
        (myQueueAtArea == null || queueTurn)
    val queueCancelAreaId = queueInfo?.areaId?.takeIf { it.isNotBlank() } ?: areaId

    // 叫号提醒：仅在洗浴页打开时轮询到“已轮到”时提示一次
    LaunchedEffect(queueTurn, remindShowerQueue, reservation?.deviceUuid, myQueueAtArea?.areaId, myQueueAtArea?.position) {
        if (queueTurn && remindShowerQueue && reservation == null) {
            val key = "${myQueueAtArea?.areaId ?: areaId}:${myQueueAtArea?.position ?: 0}"
            if (queueNotifiedFor != key) {
                queueNotifiedFor = key
                haptics.success()
                messenger.success("已到号，可预约空闲设备")
            }
        }
    }

    LaunchedEffect(myQueueAtArea?.areaId, myQueueAtArea?.position) {
        if (myQueueAtArea == null) queueNotifiedFor = null
    }

    // 服务端/手动预约成功后退出排队，避免同时占着队列和设备
    LaunchedEffect(reservation?.deviceUuid, queueInfo?.areaId) {
        if (reservation == null) return@LaunchedEffect
        val q = queueInfo ?: return@LaunchedEffect
        if (q.areaId.isNotBlank() || areaId.isNotBlank()) {
            runCatching { shower.cancelQueue(q.areaId.takeIf { it.isNotBlank() } ?: areaId) }
            queueInfo = null
        }
    }

    fun chooseOrg(id: String) {
        if (id == orgId) return
        orgId = id
        orgAreaId = ""
        buildingId = ""
        areaId = ""
        orgAreas = emptyList()
        buildings = emptyList()
        areas = emptyList()
        devices = emptyList()
        queueInfo = null
        queueCounts = emptyMap()
    }

    fun chooseOrgArea(id: String) {
        if (id == orgAreaId) return
        orgAreaId = id
        buildingId = ""
        areaId = ""
        buildings = emptyList()
        areas = emptyList()
        devices = emptyList()
        queueInfo = null
    }

    fun chooseBuilding(id: String) {
        if (id == buildingId) return
        buildingId = id
        areaId = ""
        areas = emptyList()
        devices = emptyList()
        queueInfo = null
    }

    fun chooseArea(id: String) {
        if (id == areaId) return
        areaId = id
        devices = emptyList()
        queueInfo = null
        launchUi {
            val b = buildings.firstOrNull { it.id == buildingId }
            val a = areas.firstOrNull { it.id == id }
            settings.setShowerSelection(
                orgId = orgId,
                orgAreaId = orgAreaId,
                buildingId = buildingId,
                buildingName = b?.name.orEmpty(),
                areaId = id,
                areaName = a?.name.orEmpty(),
            )
        }
    }

    fun joinQueue() {
        if (hasActiveSession) {
            result = "请先结束当前洗浴"
            return
        }
        if (queueInfo != null) {
            result = "已在排队，请勿重复加入"
            return
        }
        if (queueBusy || areaId.isBlank()) return
        queueBusy = true
        launchUi {
            try {
                shower.queueUp(areaId)
                queueInfo = runCatching { shower.myQueue() }.getOrNull()
                queueCounts = runCatching { shower.queueCounts(orgAreaId) }.getOrDefault(queueCounts)
                messenger.success("已加入排队，到号后可在本页预约设备")
                haptics.success()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: AppError) {
                result = e.userMessage
            } catch (e: Exception) {
                result = "加入排队失败：${e.userFacingMessage()}"
            } finally {
                queueBusy = false
            }
        }
    }

    fun cancelQueue() {
        if (queueBusy || queueCancelAreaId.isBlank()) return
        queueBusy = true
        launchUi {
            try {
                shower.cancelQueue(queueCancelAreaId)
                queueInfo = runCatching { shower.myQueue() }.getOrNull()
                queueCounts = runCatching { shower.queueCounts(orgAreaId) }.getOrDefault(queueCounts)
                messenger.info("已取消排队")
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: AppError) {
                result = e.userMessage
            } catch (e: Exception) {
                result = "取消排队失败：${e.userFacingMessage()}"
            } finally {
                queueBusy = false
            }
        }
    }

    /** 预约当前区域的一个空闲设备；成功后进入等待倒计时，不再直接启动。 */
    fun reserve(device: ShowerDevice) {
        if (hasActiveSession) {
            result = "请先结束当前洗浴"
            return
        }
        if (myQueueAtArea != null && !queueTurn) {
            result = "排队中，到号后可在本页预约设备"
            return
        }
        if (queueElsewhere) {
            result = "请先取消其他区域排队"
            return
        }
        if (reserveBusy || reservation != null) return
        reserveBusy = true
        val areaText = selectedArea?.name ?: "当前区域"
        launchUi {
            try {
                val r = shower.reserveDevice(device, areaText)
                reservation = r
                expiredGuard = null
                devices = runCatching { shower.devices(areaId, forceRefresh = true) }
                    .getOrDefault(devices)
                if (r != null) {
                    // 记录本次预约，供首页「再来一次」一键复用。
                    if (areaId.isNotBlank()) {
                        runCatching {
                            settings.setLastShowerBooking(
                                ShowerLastBooking(
                                    deviceUuid = device.uuid,
                                    deviceName = device.name,
                                    orgId = orgId,
                                    orgAreaId = orgAreaId,
                                    buildingId = buildingId,
                                    buildingName = selectedBuilding?.name.orEmpty(),
                                    areaId = areaId,
                                    areaName = r.areaName.ifBlank { selectedArea?.name.orEmpty() },
                                    savedAt = System.currentTimeMillis(),
                                ),
                            )
                        }
                    }
                    haptics.success()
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
                reserveBusy = false
            }
        }
    }

    /** 从预约卡片启动：先向服务端核对预约，再进入启动确认。 */
    fun startReserved() {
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
                val fresh = runCatching { shower.devices(areaId, forceRefresh = true) }
                    .getOrDefault(emptyList())
                if (fresh.isNotEmpty()) devices = fresh
                val device = fresh.firstOrNull { it.uuid == latest.deviceUuid }
                if (device != null) {
                    startConfirm = device
                } else {
                    result = "已预约 ${latest.areaName.ifBlank { "其他区域" }}，当前未找到该设备。稍后查看设备状态再启动。"
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: AppError) {
                result = e.userMessage
            } catch (e: Exception) {
                result = "预约状态刷新失败：${e.userFacingMessage()}"
            } finally {
                reservationBusy = false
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
                devices = runCatching { shower.devices(areaId, forceRefresh = true) }
                    .getOrDefault(devices)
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

    /**
     * 「再来一次」：定位上次预约的设备并预填预约确认，确认后仍走原有预约流程。
     * 设备不在当前区域时先拉取上次区域的设备，找到后切回原位置再确认。
     */
    fun reuseLastBooking() {
        val rec = lastBooking ?: return
        if (reuseBusy) return
        if (hasActiveSession) {
            result = "请先结束当前洗浴"
            return
        }
        reservation?.let {
            result = "请先启动或取消当前预约（${it.deviceName}）"
            return
        }
        val queuedElsewhere = queueInfo?.takeIf { it.areaId.isNotBlank() && it.areaId != rec.areaId }
        if (queuedElsewhere != null) {
            result = "请先取消其他区域排队"
            return
        }

        // 当前区域已加载：直接按 UUID 定位，与点击设备卡片进入同一确认流程。
        if (areaId == rec.areaId && !loading) {
            val device = devices.firstOrNull { it.uuid == rec.deviceUuid }
            when {
                device == null -> result = "上次设备不在当前区域，请在下方设备列表中选择"
                device.state != 0 -> result = "上次设备「${device.name}」当前不可用，请选择其他设备"
                myQueueAtArea != null && !queueTurn -> result = "排队中，到号后可在本页预约设备"
                else -> {
                    haptics.tap()
                    reserveTarget = device
                }
            }
            return
        }

        if (rec.areaId.isBlank()) {
            result = "上次设备缺少区域信息，请在下方设备列表中选择"
            return
        }
        reuseBusy = true
        launchUi {
            try {
                val list = shower.devices(rec.areaId, forceRefresh = true)
                val device = list.firstOrNull { it.uuid == rec.deviceUuid }
                when {
                    device == null -> result =
                        "上次设备已不在${rec.areaName.ifBlank { "原区域" }}，请在下方设备列表中选择"
                    device.state != 0 -> result = "上次设备「${device.name}」当前不可用，请选择其他设备"
                    else -> {
                        // 切回上次预约的位置；位置联动会重新加载校区/楼栋/区域与设备。
                        orgId = rec.orgId.ifBlank { orgId }
                        orgAreaId = rec.orgAreaId.ifBlank { orgAreaId }
                        buildingId = rec.buildingId
                        areaId = rec.areaId
                        devices = list
                        haptics.tap()
                        reserveTarget = device
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: AppError) {
                result = e.userMessage
            } catch (e: Exception) {
                result = "读取上次设备失败：${e.userFacingMessage()}"
            } finally {
                reuseBusy = false
            }
        }
    }

    /** 本地倒计时归零：主动释放预约并以服务端状态为准，避免占住设备。 */
    fun reservationExpired() {
        val r = reservation ?: return
        if (expiredGuard == r.deviceUuid) return
        expiredGuard = r.deviceUuid
        launchUi {
            runCatching { shower.cancelReserve(r.deviceUuid) }
            reservation = runCatching { shower.refreshReservation() }.getOrNull()
            devices = runCatching { shower.devices(areaId, forceRefresh = true) }
                .getOrDefault(devices)
            messenger.warning("预约已超时，已尝试取消；取消结果以预约卡片显示为准")
        }
    }

    if (reserveTarget != null) {
        val device = reserveTarget!!
        val areaText = selectedArea?.name ?: "当前区域"
        val buildingText = selectedBuilding?.let { buildingLabel(it.name) } ?: "当前楼栋"
        PrismAlertDialog(
            title = "预约洗浴设备",
            body = "设备 ${device.name} · $buildingText $areaText\n预约后请在倒计时内启动，超时会自动取消。",
            confirmText = "预约",
            onConfirm = {
                reserveTarget = null
                reserve(device)
            },
            onDismiss = { reserveTarget = null },
        )
    }
    if (startConfirm != null) {
        val device = startConfirm!!
        val areaText = selectedArea?.name ?: "当前区域"
        val buildingText = selectedBuilding?.let { buildingLabel(it.name) } ?: "当前楼栋"
        PrismAlertDialog(
            title = "启动设备",
            body = "设备 ${device.name} · $buildingText $areaText\n启动设备将开始计费。",
            confirmText = "启动设备",
            onConfirm = {
                startConfirm = null
                launchUi {
                    try {
                        shower.startShower(device, areaText, buildingText)
                        if (queueInfo != null && queueCancelAreaId.isNotBlank()) {
                            runCatching { shower.cancelQueue(queueCancelAreaId) }
                        }
                        reservation = null
                        expiredGuard = null
                        queueInfo = null
                        result = null
                        haptics.success()
                        onOpenSession()
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: AppError) {
                        result = e.userMessage
                        reservation = runCatching { shower.refreshReservation() }.getOrNull()
                    } catch (e: Exception) {
                        result = "启动失败：${e.userFacingMessage()}。请确认设备与预约状态后再操作"
                    }
                }
            },
            onDismiss = { startConfirm = null },
        )
    }
    if (queueConfirm) {
        PrismAlertDialog(
            title = "加入排队",
            body = "当前无空闲设备。排队需保持本页打开；到号后在本页预约，并在倒计时内启动。",
            confirmText = "加入排队",
            onConfirm = { queueConfirm = false; joinQueue() },
            onDismiss = { queueConfirm = false },
        )
    }
    if (cancelQueueConfirm) {
        PrismAlertDialog(
            title = "取消排队",
            body = "再次加入需重新排队。",
            confirmText = "取消排队",
            destructive = true,
            onConfirm = { cancelQueueConfirm = false; cancelQueue() },
            onDismiss = { cancelQueueConfirm = false },
        )
    }
    if (result != null) {
        PrismAlertDialog(title = "操作结果", body = result ?: "", confirmText = "确定", dismissText = null,
            onConfirm = { result = null }, onDismiss = { result = null })
    }

    UnionScreenScaffold(
        title = "洗浴",
        onBack = onBack,
        modifier = modifier,
        actions = {
            if (shower.isBound()) {
                PrismRefreshButton(
                    refreshing = refreshing,
                    contentDescription = if (refreshing) "正在刷新洗浴" else "刷新洗浴",
                    enabled = !loading,
                    onClick = { refresh() },
                )
            }
            PrismIconButton(
                icon = Icons.Outlined.AccountBalanceWallet,
                contentDescription = "查看钱包与账单",
                onClick = onOpenWallet,
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 洗澡账本 · 本月：紧凑汇总卡，靠近顶部；加载/失败不显示，count==0 给柔和空态。
            ledgerSummary?.let { ledger ->
                PrismCard(modifier = Modifier.fillMaxWidth()) {
                    CardHeader("洗澡账本 · 本月")
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (ledger.count > 0) {
                            "本月 ${ledger.count} 次 · 共 ${ledger.totalMinutes} 分钟 · ¥${ledger.totalAmount}"
                        } else {
                            "暂无本月洗澡记录"
                        },
                        style = subheadlineStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (hasActiveSession) {
                PrismCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = surfaceColorOf(SurfaceLevel.Card),
                onClick = onOpenSession,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(
                            Icons.Rounded.Shower,
                            container = MaterialTheme.colorScheme.tertiaryContainer,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("洗浴进行中 · 查看本次洗浴", style = subheadlineStyle(), color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }

            if (!hasActiveSession) {
                reservation?.let { r ->
                    ReservationCard(
                        reservation = r,
                        busy = reservationBusy,
                        onStart = ::startReserved,
                        onCancel = ::cancelReservation,
                        onExpired = ::reservationExpired,
                    )
                }
            }

            PrismCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = { locationSheet = true },
            ) {
                CardHeader("洗浴位置")
                Spacer(Modifier.height(6.dp))
                val path = listOfNotNull(
                    selectedOrg?.name,
                    selectedOrgArea?.name,
                    selectedBuilding?.let { buildingLabel(it.name) },
                    selectedArea?.let { areaLabel(it) },
                ).joinToString(" · ")
                Text(
                    path.ifBlank { "选择学校、校区、楼栋与区域" },
                    style = bodyStyle(),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    if (selectedArea != null) "空闲 ${selectedArea.idleNum}/${selectedArea.totalNum} · 更换位置" else "选择位置",
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (buildings.isEmpty() && areas.isNotEmpty()) {
                Text(
                    "当前显示本校区全部洗浴区域",
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // 「再来一次」：复用上次成功预约的设备，确认后走原预约流程。
            val lastReuse = lastBooking
            if (shower.isBound() && !hasActiveSession && reservation == null && lastReuse != null) {
                PrismCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = surfaceColorOf(SurfaceLevel.Card),
                    corner = 28f,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconBadge(
                            Icons.Rounded.Replay,
                            container = MaterialTheme.colorScheme.secondaryContainer,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                "再来一次",
                                style = headlineStyle(),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                "上次预约：${lastReuse.deviceName.ifBlank { "上次设备" }} · " +
                                    listOfNotNull(
                                        lastReuse.buildingName.takeIf { it.isNotBlank() }
                                            ?.let { buildingLabel(it) },
                                        lastReuse.areaName.takeIf { it.isNotBlank() },
                                    ).joinToString(" ").ifBlank { "上次区域" },
                                style = footnoteStyle(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    PrismButton(
                        onClick = { reuseLastBooking() },
                        enabled = !loading && !reuseBusy,
                        loading = reuseBusy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Replay, null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "预约上次设备",
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // 已在其他区域排队时给出提示，避免重复排队
            if (!loading && error == null && reservation == null && queueInfo != null && queueInfo!!.areaId.isNotBlank() && queueInfo!!.areaId != areaId) {
                val q = queueInfo!!
                PrismNoticeBanner(
                    title = "已在 ${q.areaName.ifBlank { "其他区域" }} 排队" +
                        if (q.position > 0) " · 第 ${q.position} 位" else "",
                    tone = PrismNoticeTone.Warning,
                    icon = Icons.Rounded.Schedule,
                    actionLabel = "取消排队",
                    onAction = { if (!queueBusy) cancelQueueConfirm = true },
                )
            }

            // 无空闲设备时提供排队入口；已排队时显示进度
            if (!loading && error == null && reservation == null && selectedArea != null && shower.isBound() &&
                !queueElsewhere && (idleCount == 0 || myQueueAtArea != null)
            ) {
                val queueBadgeContainer = if (queueTurn) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.tertiaryContainer
                val queueBadgeTint = if (queueTurn) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onTertiaryContainer
                PrismCard(
                    containerColor = surfaceColorOf(SurfaceLevel.Card),
                    corner = 28f,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconBadge(Icons.Rounded.Schedule, container = queueBadgeContainer, tint = queueBadgeTint)
                        Text("排队", style = headlineStyle(), color = MaterialTheme.colorScheme.onSurface)
                    }
                    Spacer(Modifier.height(6.dp))
                    if (myQueueAtArea != null) {
                        val pos = myQueueAtArea.position
                        Text(
                            if (queueTurn) "已到号" else if (pos > 0) "排队中 · 第 $pos 位" else "排队中",
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (queueTurn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                        val wait = myQueueAtArea.waitMinutes.takeIf { it > 0 }
                            ?: 0
                        Text(
                            when {
                                queueTurn -> "已有空闲设备，请预约并在倒计时内启动"
                                wait > 0 -> "预计等待 $wait 分钟。开启提醒且本页打开时，到号会提醒。"
                                else -> "到号后通知"
                            },
                            style = subheadlineStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (queueTurn) {
                            Spacer(Modifier.height(8.dp))
                            PrismButton(
                                onClick = {
                                    val device = queueTurnDevice
                                    if (device != null) {
                                        reserveTarget = device
                                    } else {
                                        result = "空闲设备加载中，请稍后重试"
                                    }
                                },
                                enabled = queueTurnDevice != null && !queueBusy && !reserveBusy && !hasActiveSession,
                                loading = reserveBusy,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    if (queueTurnDevice != null) "预约空闲设备" else "空闲设备加载中",
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                            }
                        }
                        PrismTextButton(onClick = { cancelQueueConfirm = true }, enabled = !queueBusy) {
                            Text("取消排队")
                        }
                    } else {
                        Text("当前区域无空闲设备", style = headlineStyle(), color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            if (queueNumAtArea > 0) "前方 $queueNumAtArea 人"
                            else "当前无人排队。加入后，开启提醒且本页打开时才会收到到号提醒。",
                            style = subheadlineStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val otherQueue = queueInfo != null && queueInfo!!.areaId.isNotBlank() && queueInfo!!.areaId != areaId
                        PrismButton(
                            onClick = { queueConfirm = true },
                            enabled = !queueBusy && !otherQueue && !hasActiveSession,
                            loading = queueBusy,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                when {
                                    otherQueue -> "请先取消其他区域排队"
                                    else -> "加入排队"
                                },
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Text(
                selectedArea?.let { "${it.name} · 空闲 ${it.idleNum}/${it.totalNum}" } ?: "洗浴区域",
                style = subheadlineStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            val devicesPhase: ShowerDevicesPhase = when {
                loading -> ShowerDevicesPhase.Loading
                error != null && shower.isBound() -> ShowerDevicesPhase.Error(error ?: "")
                !shower.isBound() -> ShowerDevicesPhase.Unbound
                devices.isEmpty() -> ShowerDevicesPhase.Empty(deviceError)
                else -> ShowerDevicesPhase.Ready
            }
            AnimatedContent(
                targetState = devicesPhase,
                contentKey = { it::class },
                transitionSpec = {
                    fadeIn(motion.tween(PrismMotion.Quick)) togetherWith
                        fadeOut(motion.tween(PrismMotion.Fast))
                },
                label = "shower-devices",
            ) { dp ->
            when {
                dp is ShowerDevicesPhase.Loading -> PrismSkeletonList(Modifier.fillMaxWidth(), rows = 4, showHero = false)
                dp is ShowerDevicesPhase.Error -> PrismErrorState(
                    message = dp.message,
                    onRetry = { reload() },
                )
                dp is ShowerDevicesPhase.Unbound -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    NullStatus(Icons.Rounded.Shower, "洗浴未绑定", subtitle = "登录大白U帮后查看空闲设备与排队状态")
                    PrismButton(onClick = onOpenBind, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Shower, null)
                        Spacer(Modifier.width(8.dp))
                        Text("登录大白U帮")
                    }
                }
                dp is ShowerDevicesPhase.Empty -> NullStatus(
                    Icons.Rounded.Shower,
                    if (dp.deviceError != null) "设备加载失败" else "暂无设备数据",
                    subtitle = dp.deviceError ?: "切换区域查看设备",
                )
                else -> {
                    // AnimatedContent 的内容层是层叠容器，不继承外层 Column 的排版：
                    // 提示行 / 设备标题 / 预约按钮 / 设备网格必须自己用 Column 串起来。
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val using = devices.count { it.state == 1 }
                    val reserved = devices.count { it.state == 2 }
                    PrismActionRow {
                        com.union.campus.ui.prism.MetaChip("空闲 $idleCount", color = MaterialTheme.colorScheme.primaryContainer)
                        com.union.campus.ui.prism.MetaChip("使用中 $using")
                        com.union.campus.ui.prism.MetaChip("已预约 $reserved")
                        if (queueNumAtArea > 0) {
                            com.union.campus.ui.prism.MetaChip("排队 $queueNumAtArea")
                        }
                    }
                    SectionHeader("设备")
                    if (canReserveNow && idleCount > 0 && myQueueAtArea == null) {
                        val firstIdle = devices.firstOrNull { it.state == 0 }
                        Spacer(Modifier.height(8.dp))
                        PrismButton(
                            onClick = {
                                if (firstIdle != null) {
                                    reserveTarget = firstIdle
                                } else {
                                    result = "空闲设备加载中，请稍后重试"
                                }
                            },
                            enabled = firstIdle != null && !reserveBusy && canReserveNow,
                            loading = reserveBusy,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.Schedule, null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (firstIdle != null) "预约空闲设备" else "空闲设备加载中",
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .animateContentSize(motion.tween(PrismMotion.Quick)),
                    ) {
                    devices.chunked(2).forEach { rowDevices ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            rowDevices.forEach { d ->
                                DeviceCard(
                                    device = d,
                                    reservedByMe = reservation?.deviceUuid == d.uuid,
                                    onClick = {
                                        if (hasActiveSession) {
                                            onOpenSession()
                                        } else {
                                            val r = reservation
                                            when {
                                                r != null && r.deviceUuid == d.uuid -> startConfirm = d
                                                r != null -> result = "请先启动或取消当前预约（${r.deviceName}）"
                                                d.state == 0 -> if (canReserveNow) {
                                                    reserveTarget = d
                                                } else if (queueElsewhere) {
                                                    result = "请先取消其他区域排队"
                                                } else if (myQueueAtArea != null && !queueTurn) {
                                                    result = "排队中，请到号后预约"
                                                } else {
                                                    result = "请先完成当前预约或洗浴"
                                                }
                                                else -> onOpenDevice(d, selectedArea)
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (rowDevices.size == 1) Spacer(Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    }
                    }
                }
            }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    ShowerLocationSheet(
        visible = locationSheet,
        onDismiss = { locationSheet = false },
        orgs = orgs,
        orgAreas = orgAreas,
        buildings = buildings,
        areas = areas,
        selectedOrgId = orgId,
        selectedOrgAreaId = orgAreaId,
        selectedBuildingId = buildingId,
        selectedAreaId = areaId,
        onSelectOrg = ::chooseOrg,
        onSelectOrgArea = ::chooseOrgArea,
        onSelectBuilding = ::chooseBuilding,
        onSelectArea = { id ->
            chooseArea(id)
            locationSheet = false
        },
    )
}
