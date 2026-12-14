package com.union.campus.ui.screens.life

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.union.campus.core.AppError
import com.union.campus.core.logDebugDetail
import com.union.campus.core.userFacingMessage
import com.union.campus.data.repo.isShowerQueueTurn
import com.union.campus.data.repo.shouldNotifyShowerTurn
import com.union.campus.data.repo.showerIdleCount
import com.union.campus.data.repo.showerQueueAtArea
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.ShowerArea
import com.union.campus.domain.ShowerBuilding
import com.union.campus.domain.ShowerDevice
import com.union.campus.domain.ShowerOrg
import com.union.campus.domain.ShowerQueue
import com.union.campus.domain.ShowerReservation
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismAlertDialog
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismActionRow
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismErrorState
import com.union.campus.ui.prism.MetaChip
import com.union.campus.ui.prism.PrismIconButton
import com.union.campus.ui.prism.PrismNoticeBanner
import com.union.campus.ui.prism.PrismNoticeTone
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismMessageTone
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismRefreshContainer
import com.union.campus.ui.prism.PrismSkeletonList
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.ui.prism.surfaceColorOf
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismIconSize
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.metricCompactStyle
import com.union.campus.work.ShowerQueueWatch
import com.union.campus.work.ShowerQueueWorker
import kotlinx.coroutines.flow.first

// ---------------- 洗浴首页 ----------------

/** 洗浴设备区的呈现阶段：仅用于状态淡入淡出，不承载业务判断。 */
private sealed interface ShowerDevicesPhase {
    data object Loading : ShowerDevicesPhase
    data class Error(val message: String) : ShowerDevicesPhase
    data object Unbound : ShowerDevicesPhase
    data class Empty(val title: String, val subtitle: String) : ShowerDevicesPhase
    data object Ready : ShowerDevicesPhase
}

private data class ShowerEmptyState(
    val title: String,
    val subtitle: String,
)

private const val SHOWER_NO_ORG_MESSAGE = "未找到所属学校。到「我的 → 凭证中心」登录大白U帮。"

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
    val context = LocalContext.current.applicationContext
    val messenger = LocalPrismMessenger.current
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
    var emptyState by remember { mutableStateOf<ShowerEmptyState?>(null) }
    var startConfirm by remember { mutableStateOf<ShowerDevice?>(null) }
    // 启动确认的目标位置：用预约里的区域/楼栋，避免锁定页不能换区域时仍按当前浏览区域文案。
    var startConfirmArea by remember { mutableStateOf("") }
    var startConfirmBuilding by remember { mutableStateOf("") }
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
    // repo 预约流是服务端回填后的权威状态：进程重建/从详情返回时用它补回全屏锁定页。
    val repoReservation by shower.reservation.collectAsState(initial = null)
    var reservation by remember { mutableStateOf<ShowerReservation?>(null) }
    var reservationBusy by remember { mutableStateOf(false) }
    var locationSheet by remember { mutableStateOf(false) }
    val remindEnabled by settings.remindEnabled.collectAsState(initial = false)
    val remindShowerQueue by settings.remindShowerQueue.collectAsState(initial = false)

    fun loadOrgs() {
        loading = true
        error = null
        emptyState = null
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
                        error = SHOWER_NO_ORG_MESSAGE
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
        emptyState = null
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

    // 本地镜像为空时用 repo 流补齐；已存在时以页面里的实时倒计时为准。
    LaunchedEffect(repoReservation?.deviceUuid, repoReservation?.expiresAt) {
        val r = repoReservation ?: return@LaunchedEffect
        if (reservation == null) reservation = r
    }

    // 学校 -> 校区
    LaunchedEffect(orgId) {
        if (orgId.isBlank()) return@LaunchedEffect
        try {
            loading = true
            error = null
            emptyState = null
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
                    emptyState = ShowerEmptyState("暂无洗浴校区", "切换学校查看其他校区")
                    error = null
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
            emptyState = null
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
            emptyState = null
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
                emptyState = ShowerEmptyState("暂无可选洗浴区域", "返回上一级选择其他位置")
                error = null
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

    // 只用真实回读判断退队。首次加载、下拉刷新和离开页面时，界面清空不代表退出排队。
    suspend fun readQueue(): ShowerQueue? {
        val join = ShowerQueueWorker.activeJoin(context)
        val queue = try {
            shower.myQueue()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            if (join != null && (e is AppError.AuthExpired || e is AppError.BadCredentials)) {
                ShowerQueueWorker.stop(context, join)
            }
            throw e
        }
        if (join != null && showerQueueAtArea(queue, areaId, areas.firstOrNull { it.id == areaId }?.name) == null) {
            ShowerQueueWorker.stop(context, join)
        }
        return queue
    }

    // 区域 -> 设备 + 排队
    LaunchedEffect(areaId, orgAreaId) {
        if (areaId.isBlank() || orgAreaId.isBlank()) return@LaunchedEffect
        try {
            loading = true
            error = null
            emptyState = null
            deviceError = null
            devices = runCatching { shower.devices(areaId) }.getOrElse { ex ->
                if (ex is kotlinx.coroutines.CancellationException) throw ex
                if (ex is AppError.AuthExpired || ex is AppError.Network) throw ex
                // 设备读取失败与空数据分开呈现，仍继续读取排队和保存位置。
                deviceError = "设备加载失败：${ex.userFacingMessage()}"
                emptyList()
            }
            queueInfo = runCatching { readQueue() }.getOrNull()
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

    // 排队进度与设备状态轮询：只在页面 RESUMED 时跑，退到后台立即停；
    // 回到前台先立刻刷一次再按 15s 节奏轮询，避免后台醒来先看到旧数据。
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(areaId, orgAreaId, buildingId, lifecycleOwner) {
        if (areaId.isBlank() || orgAreaId.isBlank() || !shower.isBound()) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                runCatching { queueInfo = readQueue() }
                runCatching { queueCounts = shower.queueCounts(orgAreaId) }
                runCatching { devices = shower.devices(areaId, forceRefresh = true) }
                reservation = runCatching { shower.refreshReservation() }.getOrNull()
                runCatching { shower.areasForBuilding(orgAreaId, buildingId, forceRefresh = true) }
                    .getOrNull()
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { areas = it }
                kotlinx.coroutines.delay(15_000)
            }
        }
    }

    val selectedOrgArea = orgAreas.firstOrNull { it.id == orgAreaId }
    val selectedBuilding = buildings.firstOrNull { it.id == buildingId }
    val selectedArea = areas.firstOrNull { it.id == areaId }
    val myQueueAtArea = showerQueueAtArea(queueInfo, areaId, selectedArea?.name)
    val queueNumAtArea = queueCounts[areaId] ?: queueCounts[""] ?: selectedArea?.queueNum ?: 0
    val idleCount = showerIdleCount(devices, selectedArea)
    val queueTurn = isShowerQueueTurn(myQueueAtArea, idleCount)
    val queueElsewhere = queueInfo != null && queueInfo!!.areaId.isNotBlank() && queueInfo!!.areaId != areaId
    val canReserveNow = !hasActiveSession && reservation == null && !queueElsewhere &&
        (myQueueAtArea == null || queueTurn)
    val queueCancelAreaId = queueInfo?.areaId?.takeIf { it.isNotBlank() } ?: areaId

    // 页内提示独立于系统通知权限，仍受提醒总开关和排队开关约束。
    val notifyTurn = shouldNotifyShowerTurn(remindEnabled, remindShowerQueue, queueTurn, reservation != null)
    LaunchedEffect(notifyTurn, myQueueAtArea?.areaId, myQueueAtArea?.position) {
        if (notifyTurn) {
            val key = "${myQueueAtArea?.areaId ?: areaId}:${myQueueAtArea?.position ?: 0}"
            if (queueNotifiedFor != key) {
                queueNotifiedFor = key
                messenger.success("已到号，可在设备列表选择预约")
            }
        }
    }

    LaunchedEffect(myQueueAtArea?.areaId, myQueueAtArea?.position) {
        if (myQueueAtArea == null) queueNotifiedFor = null
    }

    // 服务端/手动预约成功后退出排队，避免同时占着队列和设备
    LaunchedEffect(reservation?.deviceUuid, queueInfo?.areaId) {
        if (reservation == null) return@LaunchedEffect
        ShowerQueueWorker.stop(context)
        val q = queueInfo ?: return@LaunchedEffect
        if (q.areaId.isNotBlank() || areaId.isNotBlank()) {
            runCatching { shower.cancelQueue(q.areaId.takeIf { it.isNotBlank() } ?: areaId) }
            queueInfo = null
        }
    }

    fun chooseOrg(id: String) {
        if (id == orgId) return
        ShowerQueueWorker.stop(context)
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
        emptyState = null
    }

    fun chooseOrgArea(id: String) {
        if (id == orgAreaId) return
        ShowerQueueWorker.stop(context)
        orgAreaId = id
        buildingId = ""
        areaId = ""
        buildings = emptyList()
        areas = emptyList()
        devices = emptyList()
        queueInfo = null
        emptyState = null
    }

    fun chooseBuilding(id: String) {
        if (id == buildingId) return
        ShowerQueueWorker.stop(context)
        buildingId = id
        areaId = ""
        areas = emptyList()
        devices = emptyList()
        queueInfo = null
        emptyState = null
    }

    fun chooseArea(id: String) {
        if (id == areaId) return
        ShowerQueueWorker.stop(context)
        areaId = id
        devices = emptyList()
        queueInfo = null
        emptyState = null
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
        val joiningArea = areaId
        val joiningCampus = orgAreaId
        val joiningSession = shower.queueSessionKey()
        launchUi {
            try {
                shower.queueUp(joiningArea)
                val joinedAt = System.currentTimeMillis()
                val queue = runCatching { shower.myQueue() }.getOrNull()
                if (joiningArea != areaId || joiningCampus != orgAreaId || joiningSession != shower.queueSessionKey()) {
                    return@launchUi
                }
                queueInfo = queue
                if (joiningSession != null && showerQueueAtArea(queue, joiningArea, selectedArea?.name) != null) {
                    // 调度失败不能把成功的排队写操作报成失败，也不能重提 queueUp。
                    try {
                        if (settings.remindEnabled.first() && settings.remindShowerQueue.first()) {
                            ShowerQueueWorker.start(context, ShowerQueueWatch(joiningSession, joiningCampus, joiningArea, joinedAt))
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        messenger.warning("已加入排队，后台提醒未能开启，请在本页查看进度")
                    }
                }
                queueCounts = runCatching { shower.queueCounts(orgAreaId) }.getOrDefault(queueCounts)
                messenger.success("已加入排队，到号后可在本页预约设备")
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
                ShowerQueueWorker.stop(context)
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

    /** 预约用户点选的具体设备；成功后进入等待倒计时，不再直接启动。 */
    fun reserve(device: ShowerDevice) {
        if (hasActiveSession) {
            result = "请先结束当前洗浴"
            return
        }
        if (myQueueAtArea != null && !queueTurn) {
            result = "排队中，到号后可预约"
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
                // 用最新预约的权威 UUID/名称/区域构造启动目标；当前区域列表只用于浏览，
                // 预约属于其他区域或列表请求失败时也能启动。
                startConfirm = ShowerDevice(
                    uuid = latest.deviceUuid,
                    name = latest.deviceName,
                    state = 2,
                )
                startConfirmArea = latest.areaName.ifBlank { selectedArea?.name ?: "当前区域" }
                startConfirmBuilding = selectedBuilding?.let { buildingLabel(it.name) } ?: SHOWER_UNNAMED_BUILDING
                // 只在成功时刷新浏览列表，不再用“列表里没有该设备”拦截启动。
                runCatching { shower.devices(areaId, forceRefresh = true) }
                    .getOrNull()
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { devices = it }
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
        val r = reservation ?: repoReservation ?: return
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

    /** 本地倒计时归零：主动释放预约并以服务端状态为准，避免占住设备。 */
    fun reservationExpired() {
        val r = reservation ?: repoReservation ?: return
        if (expiredGuard == r.deviceUuid) return
        if (reservationBusy) return
        expiredGuard = r.deviceUuid
        // 与启动/取消共用同一个操作状态：整段请求期间按钮保持 loading 并禁用重复提交。
        reservationBusy = true
        launchUi {
            try {
                runCatching { shower.cancelReserve(r.deviceUuid) }
                reservation = runCatching { shower.refreshReservation() }.getOrNull()
                runCatching { shower.devices(areaId, forceRefresh = true) }
                    .getOrNull()
                    ?.let { devices = it }
                messenger.warning(SHOWER_RESERVATION_EXPIRED_MESSAGE)
            } finally {
                reservationBusy = false
            }
        }
    }

    if (reserveTarget != null) {
        val device = reserveTarget!!
        val areaText = selectedArea?.name ?: "当前区域"
        val buildingText = selectedBuilding?.let { buildingLabel(it.name) } ?: SHOWER_UNNAMED_BUILDING
        PrismAlertDialog(
            title = "预约洗浴设备",
            body = showerReservationConfirmBody(device.name, buildingText, areaText),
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
        // 确认文案使用预约位置，而不是当前浏览区域。
        val areaText = startConfirmArea.ifBlank { selectedArea?.name ?: "当前区域" }
        val buildingText = startConfirmBuilding.ifBlank {
            selectedBuilding?.let { buildingLabel(it.name) } ?: SHOWER_UNNAMED_BUILDING
        }
        PrismAlertDialog(
            title = "启动设备",
            body = "设备 ${device.name} · $buildingText · $areaText\n启动设备将开始计费。",
            confirmText = "启动设备",
            onConfirm = {
                // 确认提交时同步置 busy，整段启动请求 finally 才释放；
                // 请求在途时再次确认会被忽略，不再重复发起 turnOn。
                if (!reservationBusy) {
                    startConfirm = null
                    reservationBusy = true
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
                            messenger.feedback(PrismMessageTone.Success)
                            onOpenSession()
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: AppError) {
                            result = showerStartFailureMessage(e.userMessage)
                            reservation = runCatching { shower.refreshReservation() }.getOrNull()
                        } catch (e: Exception) {
                            result = showerStartFailureMessage(e.userFacingMessage())
                        } finally {
                            reservationBusy = false
                            startConfirmArea = ""
                            startConfirmBuilding = ""
                        }
                    }
                }
            },
            onDismiss = { startConfirm = null; startConfirmArea = ""; startConfirmBuilding = "" },
        )
    }
    if (queueConfirm) {
        PrismAlertDialog(
            title = "加入排队",
            body = "当前无空闲设备。开启排队提醒并允许系统通知后，离开本页也能收到到号提醒。后台通知可能延迟，请及时查看排队进度。",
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
        PrismAlertDialog(title = "洗浴操作结果", body = result ?: "", confirmText = "关闭", dismissText = null,
            onConfirm = { result = null }, onDismiss = { result = null })
    }

    // 预约存在时整页切换为全屏锁定页：不渲染设备列表/排队，也不显示返回箭头。
    // 启动仍复用 startReserved()（先向服务端核对预约，再进入启动确认）。
    val lockedReservation = reservation ?: repoReservation
    if (lockedReservation != null) {
        // 按 Q19 暂定，锁定页接管时刻意硬切：立即移除可操作的设备列表，观感复核后再统一决定是否淡变。
        ShowerReservationScreen(
            reservation = lockedReservation,
            buildingName = selectedBuilding?.name.orEmpty(),
            busy = reservationBusy,
            onStart = ::startReserved,
            onCancel = ::cancelReservation,
            onExpired = ::reservationExpired,
            modifier = Modifier.fillMaxSize(),
        )
        return
    }

    UnionScreenScaffold(
        onBack = onBack,
        modifier = modifier,
        actions = {
            if (shower.isBound()) {
                PrismRefreshButton(
                    refreshing = refreshing,
                    contentDescription = "刷新洗浴",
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
        PrismRefreshContainer(
            refreshing = refreshing,
            onRefresh = { refresh() },
            modifier = Modifier.padding(padding),
        ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .animateContentSize(motion.defaultSpatial())
                .padding(start = PrismSpace.Page, end = PrismSpace.Page, bottom = PrismSpace.Bottom),
            verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
        ) {
            if (hasActiveSession) {
                PrismCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = surfaceColorOf(SurfaceLevel.Card),
                onClick = onOpenSession,
                contentPadding = PaddingValues(PrismSpace.Card),
            ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(
                            Icons.Rounded.Shower,
                            container = MaterialTheme.colorScheme.tertiaryContainer,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("洗浴中 · 查看本次洗浴", style = subheadlineStyle(), color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }

            // 预约状态由上方全屏锁定页承接，此处不再渲染内联预约卡片。

            // 位置卡只保留区域层面的信息，压缩到约 1.5 行高；楼栋/设备细节留给弹窗。
            // 未绑定时整张卡隐藏：没有位置可选，也不该显示 0 统计的假卡；
            // 登录入口由下方未绑定态（设备区）承接。
            if (shower.isBound()) {
                PrismCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { locationSheet = true },
                    // 登记例外（S4）：位置卡窄长内边距 16x8 保留，压缩为约 1.5 行高。
                    contentPadding = PaddingValues(horizontal = PrismSpace.Card, vertical = 8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 32.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "洗浴位置",
                            style = footnoteStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            selectedArea?.let { areaLabel(it) }
                                ?: selectedOrgArea?.name
                                ?: "选择区域",
                            style = subheadlineStyle(),
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (selectedArea != null) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "空闲 ${selectedArea.idleNum}/${selectedArea.totalNum}",
                                style = footnoteStyle(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                // A2：位置行空闲数允许换行，不再单行截断。
                            )
                        }
                    }
                    // 三态统计跟随位置卡，放在其下方并居中；设备网格上方不再重复。
                    if (selectedArea != null) {
                        Spacer(Modifier.height(8.dp))
                        PrismActionRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        ) {
                            listOf(0, 2, 1).forEach { state ->
                                val label = showerDeviceStatusText(state)
                                val (container, contentColor) = deviceStatusColors(state, reservedByMe = false)
                                MetaChip(
                                    "$label ${devices.count { it.state == state }}",
                                    color = container,
                                    contentColor = contentColor,
                                )
                            }
                        }
                    }
                }
            }

            if (buildings.isEmpty() && areas.isNotEmpty()) {
                Text(
                    "当前显示本校区全部洗浴区域",
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
                    corner = PrismShapeRole.Hero,
                    contentPadding = PaddingValues(PrismSpace.CardHero),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconBadge(Icons.Rounded.Schedule, container = queueBadgeContainer, tint = queueBadgeTint)
                        Text("排队", style = headlineStyle(), color = MaterialTheme.colorScheme.onSurface)
                    }
                    Spacer(Modifier.height(8.dp))
                    if (myQueueAtArea != null) {
                        val pos = myQueueAtArea.position
                        Text(
                            if (queueTurn) "已到号" else if (pos > 0) "排队中 · 第 $pos 位" else "排队中",
                            style = metricCompactStyle(),
                            color = if (queueTurn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                        val wait = myQueueAtArea.waitMinutes.takeIf { it > 0 }
                            ?: 0
                        Text(
                            when {
                                queueTurn -> "在下方设备列表预约空闲设备"
                                wait > 0 -> "预计等待 $wait 分钟。后台通知可能延迟，请及时查看进度。"
                                else -> "后台通知可能延迟，请及时查看进度。"
                            },
                            style = subheadlineStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        PrismTextButton(onClick = { cancelQueueConfirm = true }, enabled = !queueBusy) {
                            Text("取消排队")
                        }
                    } else {
                        Text("当前区域无空闲设备", style = headlineStyle(), color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            if (queueNumAtArea > 0) "前方 $queueNumAtArea 人"
                            else "当前无人排队。开启排队提醒并允许系统通知后，离开本页也能收到到号提醒。",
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

            // 区域名与空闲数已由上方位置卡承载，这里不再重复标题行。

            val devicesPhase: ShowerDevicesPhase = when {
                loading -> ShowerDevicesPhase.Loading
                error != null && shower.isBound() -> ShowerDevicesPhase.Error(error ?: "")
                !shower.isBound() -> ShowerDevicesPhase.Unbound
                emptyState != null -> ShowerDevicesPhase.Empty(
                    title = emptyState?.title.orEmpty(),
                    subtitle = emptyState?.subtitle.orEmpty(),
                )
                devices.isEmpty() && deviceError != null -> ShowerDevicesPhase.Error(deviceError.orEmpty())
                devices.isEmpty() -> ShowerDevicesPhase.Empty("暂无设备数据", "切换区域查看设备")
                else -> ShowerDevicesPhase.Ready
            }
            AnimatedContent(
                targetState = devicesPhase,
                contentKey = { it::class },
                transitionSpec = {
                    if (motion.enabled) {
                        (fadeIn(motion.defaultEffects()) togetherWith fadeOut(motion.fastEffects()))
                            .using(SizeTransform { _, _ -> motion.defaultSpatial() })
                    } else {
                        (EnterTransition.None togetherWith ExitTransition.None).using(null)
                    }
                },
                label = "shower-devices",
            ) { dp ->
            when {
                dp is ShowerDevicesPhase.Loading -> PrismSkeletonList(Modifier.fillMaxWidth(), rows = 4, showHero = false)
                dp is ShowerDevicesPhase.Error -> PrismErrorState(
                    message = dp.message,
                    hint = if (dp.message == SHOWER_NO_ORG_MESSAGE) "登录入口：「我的 → 凭证中心」" else null,
                    onRetry = { reload() },
                    action = if (dp.message == SHOWER_NO_ORG_MESSAGE) {
                        {
                            PrismButton(onClick = onOpenBind, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Rounded.Shower, null, modifier = Modifier.size(PrismIconSize.Row))
                                Text("登录大白U帮")
                            }
                        }
                    } else {
                        null
                    },
                )
                dp is ShowerDevicesPhase.Unbound -> Column(verticalArrangement = Arrangement.spacedBy(PrismSpace.Item)) {
                    NullStatus(Icons.Rounded.Shower, "洗浴未绑定", subtitle = "登录大白U帮后查看空闲设备与排队状态")
                    PrismButton(onClick = onOpenBind, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Shower, null, modifier = Modifier.size(PrismIconSize.Row))
                        Text("登录大白U帮")
                    }
                }
                dp is ShowerDevicesPhase.Empty -> NullStatus(
                    Icons.Rounded.Shower,
                    dp.title,
                    subtitle = dp.subtitle,
                )
                else -> {
                    // AnimatedContent 的内容层是层叠容器，不继承外层 Column 的排版：
                    // 提示行 / 设备标题 / 设备网格必须自己用 Column 串起来。
                    // S5：设备区走 PrismSection 单一实现（自带分组头节奏），不再手叠 SectionHeader。
                    PrismSection(title = "设备") {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .animateContentSize(motion.defaultSpatial()),
                    ) {
                    // 每行 4 张设备卡；末行不足 4 个时用等宽占位补齐，列宽保持一致。
                    devices.chunked(4).forEach { rowDevices ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                                r != null && r.deviceUuid == d.uuid -> {
                                                    // 从设备列表启动：位置用当前浏览的区域/楼栋，
                                                    // 先清掉预约启动留下的位置，避免沿用旧值。
                                                    startConfirmArea = ""
                                                    startConfirmBuilding = ""
                                                    startConfirm = d
                                                }
                                                r != null -> result = "请先启动或取消当前预约（${r.deviceName}）"
                                                d.state == 0 -> if (canReserveNow) {
                                                    reserveTarget = d
                                                } else if (queueElsewhere) {
                                                    result = "请先取消其他区域排队"
                                                } else if (myQueueAtArea != null && !queueTurn) {
                                                    result = "排队中，到号后可预约"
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
                            repeat(4 - rowDevices.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    }
                    }
                }
            }
            }
        }
        }
    }

    ShowerLocationSheet(
        visible = locationSheet,
        onDismiss = { locationSheet = false },
        loading = loading,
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
