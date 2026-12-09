package com.union.campus.ui.screens.life

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Payment
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.union.campus.core.AppError
import com.union.campus.core.TimeText
import com.union.campus.core.userFacingMessage
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.ElectricBalance
import com.union.campus.domain.ElectricLowState
import com.union.campus.domain.ElectricRoom
import com.union.campus.domain.ElectricStats
import com.union.campus.domain.ElectricUsage
import com.union.campus.domain.ElectricUsageDay
import com.union.campus.domain.ShowerOrder
import com.union.campus.domain.ShowerWallet
import com.union.campus.ui.common.ExternalLinks
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.common.openExternalLink
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismAnimatedText
import com.union.campus.ui.prism.PrismMotion
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.PrismAlertDialog
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismActionRow
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismChip
import com.union.campus.ui.prism.PrismErrorState
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismIconButton
import com.union.campus.ui.prism.PrismMessageTone
import com.union.campus.ui.prism.PrismStatus
import com.union.campus.ui.prism.PrismNoticeBanner
import com.union.campus.ui.prism.PrismNoticeTone
import com.union.campus.ui.prism.PrismRecordEntry
import com.union.campus.ui.prism.PrismRecordTable
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.prismRecordGroup
import com.union.campus.ui.prism.prismRecordItems
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.PrismSnapSheet
import com.union.campus.ui.prism.CardHeader
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismSegmented
import com.union.campus.ui.prism.PrismSkeletonList
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.pageTitleStyle
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.surfaceColorOf
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------------- 钱包与账单 ----------------

/** 洗浴钱包与账单：余额、押金、最近 10 条订单与充值入口。 */
@Composable
fun WalletScreen(
    onBack: () -> Unit,
    onOpenAllOrders: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shower = ServiceLocator.showerRepository
    val messenger = LocalPrismMessenger.current
    var wallet by remember { mutableStateOf<ShowerWallet?>(null) }
    var orders by remember { mutableStateOf<List<ShowerOrder>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var topUpVisible by remember { mutableStateOf(false) }

    // 加载逻辑抽成可重入函数：首屏与错误态「重试」共用，重试时就地转圈重载。
    suspend fun loadWallet() {
        loading = true
        error = null
        try {
            wallet = shower.wallet()
            orders = shower.recentOrders(limit = 10)
        } catch (e: AppError) {
            error = e.userMessage
        } catch (e: Exception) {
            error = "钱包加载失败：${e.userFacingMessage()}"
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) { loadWallet() }

    if (topUpVisible) {
        PrismAlertDialog(
            title = "充值",
            body = ExternalLinks.TopUpTip,
            confirmText = "去充值", dismissText = null,
            onConfirm = {
                topUpVisible = false
                openExternalLink(ExternalLinks.ShowerTopUp, onFailure = { messenger.error("无法打开充值页面") })
            },
            onDismiss = { topUpVisible = false },
        )
    }

    UnionScreenScaffold(title = "钱包与账单", onBack = onBack, modifier = modifier) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when {
                loading -> PrismSkeletonList(Modifier.fillMaxWidth(), rows = 4)
                error != null -> PrismErrorState(
                    message = error ?: "",
                    hint = "账号未绑定或登录已失效时，到「我的 → 凭证中心」登录大白U帮",
                    onRetry = { launchUi { loadWallet() } },
                )
                else -> {
                    val w = wallet
                    PrismCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = surfaceColorOf(SurfaceLevel.Card),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
                    ) {
                        Text("余额 ¥ ${w?.balance ?: "—"}", style = pageTitleStyle(), color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "可用 ¥ ${w?.availableBalance ?: "—"} · 押金 ¥ ${w?.deposit ?: "—"}" +
                                (w?.giftBalance?.takeIf { it.isNotBlank() }?.let { " · 赠送 ¥ $it" } ?: ""),
                            style = subheadlineStyle(),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    PrismButton(
                        onClick = { topUpVisible = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Payment, null)
                        Spacer(Modifier.width(8.dp))
                        Text("充值")
                    }
                    PrismSection(
                        title = "最近消费记录",
                        action = {
                            PrismTextButton(onClick = onOpenAllOrders) {
                                Text("查看全部")
                            }
                        },
                    ) {
                        if (orders.isEmpty()) {
                            NullStatus(Icons.AutoMirrored.Rounded.ReceiptLong, "暂无消费记录", subtitle = "洗浴结束后显示账单")
                        } else {
                            PrismRecordTable(
                                entries = orders.map { o ->
                                    PrismRecordEntry(
                                        title = o.time,
                                        detail = "${o.deviceName} · ${o.durationText.ifBlank { "时长 —" }}",
                                        amount = "¥ ${o.amount}",
                                    )
                                },
                                leading = Icons.AutoMirrored.Rounded.ReceiptLong,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** 图表横轴与明细里的日期：`2026-09-30` → `09.30`；格式不明时原样显示。 */
private fun monthDayLabel(raw: String): String = TimeText.monthDayFromServerDate(raw) ?: raw

/** 全部洗浴订单：分页加载，展示所有消费记录。 */
@Composable
fun ShowerOrdersScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shower = ServiceLocator.showerRepository
    var orders by remember { mutableStateOf<List<ShowerOrder>>(emptyList()) }
    // 分页序号用 rememberSaveable：从详情返回后继续从已加载到的页码往后翻。
    var page by rememberSaveable { mutableIntStateOf(0) }
    var isLast by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun loadNext() {
        if (loading || isLast) return
        loading = true
        error = null
        launchUi {
            try {
                val result = shower.ordersPage(page)
                val known = orders.map { it.orderSn to it.time }.toSet()
                val fresh = result.items.filter { (it.orderSn to it.time) !in known }
                orders = orders + fresh
                page += 1
                isLast = result.isLast == true || result.items.isEmpty()
            } catch (e: AppError) {
                error = e.userMessage
            } catch (e: Exception) {
                error = "消费记录加载失败：${e.userFacingMessage()}"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        // 进程重建后 rememberSaveable 只恢复了 page，orders / isLast 是普通 remember 已经丢失：
        // 若仍从 page=N 继续往后翻，会跳过前面已加载的记录（列表第 1 页永远缺失）。
        // 所以进入时 orders 为空就把 page 归零，从头按同一套分页重新加载。
        if (orders.isEmpty() && page != 0) page = 0
        loadNext()
    }

    UnionScreenScaffold(title = "消费记录", onBack = onBack, modifier = modifier) { padding ->
        // 分页会不断追加记录：整页改由 LazyColumn 承载统计、明细行和尾项，
        // 只组合可见行；不再把整表放进 verticalScroll、也不再对整表做高度动画。
        // 行是同一集合的成员（原 PrismRecordTable 会自动补集合语义），
        // 改惰性渲染后要自己挂上，读屏才会按「第 N 项，共 M 项」播报。
        val recordGroup = if (orders.isEmpty()) {
            Modifier
        } else {
            Modifier.prismRecordGroup(count = orders.size, selectable = false)
        }
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .then(recordGroup),
        ) {
            when {
                orders.isEmpty() && loading -> item {
                    PrismSkeletonList(Modifier.fillMaxWidth(), rows = 6)
                }
                orders.isEmpty() && error != null -> item {
                    PrismErrorState(
                        message = error ?: "",
                        hint = "账号未绑定或登录已失效时，到「我的 → 凭证中心」登录大白U帮",
                        onRetry = { loadNext() },
                    )
                }
                orders.isEmpty() -> item {
                    NullStatus(
                        Icons.AutoMirrored.Rounded.ReceiptLong,
                        "暂无消费记录",
                        subtitle = "洗浴结束后显示账单",
                    )
                }
                else -> {
                    item {
                        Text(
                            "已加载 ${orders.size} 条消费记录",
                            style = footnoteStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 12.dp),
                        )
                    }
                    prismRecordItems(
                        items = orders,
                        leading = Icons.AutoMirrored.Rounded.ReceiptLong,
                        title = { it.time },
                        detail = { "${it.deviceName} · ${it.durationText.ifBlank { "时长 —" }}" },
                        amount = { "¥ ${it.amount}" },
                        // 订单号 + 时间才是唯一标识：同一订单可能有多条记录，追加后不能按位置重排。
                        key = { "${it.orderSn}·${it.time}" },
                    )
                    item {
                        Column(
                            Modifier.padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (!isLast) {
                                PrismButton(
                                    onClick = { loadNext() },
                                    loading = loading,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text("加载更多")
                                }
                            } else {
                                Text(
                                    "已显示全部消费记录",
                                    style = footnoteStyle(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            error?.let {
                                Text(it, color = MaterialTheme.colorScheme.error, style = subheadlineStyle())
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

// ---------------- 电费首页 ----------------

/** 电费首页的呈现阶段：仅用于状态淡入淡出，不承载业务判断。 */
private sealed interface ElectricPhase {
    data object Loading : ElectricPhase
    data class Error(val message: String) : ElectricPhase
    data object Unbound : ElectricPhase
    data object NoData : ElectricPhase
    data object Ready : ElectricPhase
}

/** 电费：余额、预计可用天数、近 7 天用量与充值引导。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ElectricScreen(
    onBack: () -> Unit,
    onOpenUsage: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenBind: () -> Unit = {},
) {
    val electric = ServiceLocator.electricRepository
    val settings = ServiceLocator.settings
    val messenger = LocalPrismMessenger.current
    val motion = rememberPrismMotion()
    val lowThreshold by settings.lowElectricThreshold.collectAsState(initial = ElectricLowState.DefaultThreshold)
    var rooms by remember { mutableStateOf<List<ElectricRoom>>(emptyList()) }
    var currentRoom by remember { mutableStateOf<ElectricRoom?>(null) }
    var balance by remember { mutableStateOf<ElectricBalance?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var roomMenu by remember { mutableStateOf(false) }
    var unbindConfirm by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var topUpVisible by remember { mutableStateOf(false) }

    // 已有内容时刷新失败不回退成整页错误态：保留当前余额，只用 snackbar 提示；
    // 只有完全没有任何内容（首屏失败）才交给 PrismErrorState。
    fun reportLoadFailure(message: String) {
        if (balance != null) {
            messenger.error(message)
        } else {
            error = message
        }
    }

    fun load(force: Boolean) {
        loading = true
        error = null
        launchUi {
            try {
                if (!electric.isBound()) {
                    error = "请先绑定电费房间"
                } else {
                    rooms = electric.rooms(force)
                    val lastRoomVerify = settings.lastElectricRoom.first()
                    currentRoom = rooms.firstOrNull { it.roomVerify == lastRoomVerify } ?: rooms.firstOrNull()
                    currentRoom?.let { balance = electric.balance(it.roomVerify, force) }
                }
            } catch (e: AppError) {
                reportLoadFailure(e.userMessage)
            } catch (e: Exception) {
                reportLoadFailure("电费加载失败：${e.userFacingMessage()}")
            } finally {
                loading = false
            }
        }
    }
    LaunchedEffect(Unit) { load(false) }

    if (unbindConfirm) {
        PrismAlertDialog(
            title = "解绑房间",
            body = "解绑后将无法查看该房间的余额与用量。",
            confirmText = "解绑", destructive = true,
            onConfirm = {
                unbindConfirm = false
                launchUi {
                    val room = currentRoom ?: return@launchUi
                    try {
                        electric.unbindRooms(listOf(room.roomVerify))
                    } catch (e: AppError) {
                        result = e.userMessage
                        return@launchUi
                    } catch (e: Exception) {
                        result = "解绑失败：${e.userFacingMessage()}"
                        return@launchUi
                    }

                    // 解绑已经成功；后续刷新失败不能再报成「解绑失败」。
                    // 刷新成功时按服务端重建列表，仍剩房间就落到下一间，避免停在“未选择房间”。
                    val refreshed = runCatching { electric.rooms(true) }.getOrNull()
                    if (refreshed != null) {
                        rooms = refreshed
                        val lastRoomVerify = settings.lastElectricRoom.first()
                        currentRoom = rooms.firstOrNull { it.roomVerify == lastRoomVerify }
                            ?: rooms.firstOrNull()
                        balance = runCatching {
                            currentRoom?.let { electric.balance(it.roomVerify, true) }
                        }.getOrNull()
                        messenger.show(
                            text = "已解绑房间",
                            tone = PrismMessageTone.Success,
                            actionLabel = "重新绑定",
                            onAction = onOpenBind,
                        )
                    } else {
                        // 至少把这一间从本地列表移除，切换菜单不再显示已解绑房间。
                        rooms = rooms.filterNot { it.roomVerify == room.roomVerify }
                        currentRoom = rooms.firstOrNull()
                        balance = null
                        messenger.show(
                            text = "已解绑房间，但房间列表刷新失败",
                            tone = PrismMessageTone.Warning,
                            actionLabel = "重新绑定",
                            onAction = onOpenBind,
                        )
                    }
                }
            },
            onDismiss = { unbindConfirm = false },
        )
    }
    if (result != null) {
        PrismAlertDialog(title = "解绑结果", body = result ?: "", confirmText = "关闭", dismissText = null,
            onConfirm = { result = null }, onDismiss = { result = null })
    }
    if (topUpVisible) {
        PrismAlertDialog(
            title = "充值",
            body = ExternalLinks.TopUpTip,
            confirmText = "去充值", dismissText = null,
            onConfirm = {
                topUpVisible = false
                openExternalLink(ExternalLinks.ElectricTopUp, onFailure = { messenger.error("无法打开充值页面") })
            },
            onDismiss = { topUpVisible = false },
        )
    }

    PrismSnapSheet(visible = roomMenu, onDismiss = { roomMenu = false }, paneTitle = "切换房间") {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("切换房间", style = pageTitleStyle())
            Text(
                "当前账号已绑定 ${rooms.size} 个房间",
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                PrismRecordTable(
                    entries = rooms.map { room ->
                        PrismRecordEntry(
                            title = room.fullName,
                            detail = room.roomNum.takeIf { it.isNotBlank() }
                                ?.let { "房间号 $it" }
                                .orEmpty(),
                            selected = room.roomVerify == currentRoom?.roomVerify,
                            key = room.roomVerify,
                        )
                    },
                    leading = Icons.Rounded.MeetingRoom,
                    modifier = Modifier.fillMaxWidth(),
                    onEntryClick = { entry ->
                        val room = rooms.firstOrNull { it.roomVerify == entry.key }
                        if (room != null) {
                            roomMenu = false
                            currentRoom = room
                            // 旧余额不属于当前选中的房间：先清空，失败时才能如实落回错误态，
                            // 而不是把上一间的余额挂在新房间名下。
                            balance = null
                            loading = true
                            error = null
                            launchUi {
                                try {
                                    settings.setLastElectricRoom(room.roomVerify)
                                    balance = electric.balance(room.roomVerify, true)
                                } catch (e: AppError) {
                                    error = e.userMessage
                                } catch (e: Exception) {
                                    error = "电量加载失败：${e.userFacingMessage()}"
                                } finally {
                                    loading = false
                                }
                            }
                        }
                    },
                )
            }
        }
    }

    UnionScreenScaffold(
        title = "电费",
        onBack = onBack,
        modifier = modifier,
        actions = {
            PrismRefreshButton(
                refreshing = loading,
                contentDescription = "刷新",
                onClick = { load(true) },
            )
            PrismIconButton(
                icon = Icons.Outlined.MoreVert,
                contentDescription = "更多",
                onClick = { menuOpen = true },
            )
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(text = { Text("添加房间") }, onClick = { menuOpen = false; onOpenBind() })
                // 没有当前房间时没有可解绑对象：禁用而不是点了无事发生。
                DropdownMenuItem(
                    text = { Text("解绑房间") },
                    enabled = currentRoom != null,
                    onClick = { menuOpen = false; unbindConfirm = true },
                )
            }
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
            PrismTextButton(
                onClick = { roomMenu = true },
                enabled = rooms.size > 1,
            ) {
                Text(
                    currentRoom?.fullName ?: "未选择房间",
                    style = subheadlineStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
                if (rooms.size > 1) {
                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = "切换房间")
                }
            }

            val phase: ElectricPhase = when {
                loading -> ElectricPhase.Loading
                // 未绑定时优先引导去绑定（error 里记的是同一件事）。
                !electric.isBound() -> ElectricPhase.Unbound
                // 只有「完全没有内容」的错误才切整页错误态；已有余额时错误已在 snackbar 里提示过。
                error != null && balance == null -> ElectricPhase.Error(error ?: "")
                balance == null -> ElectricPhase.NoData
                else -> ElectricPhase.Ready
            }
            AnimatedContent(
                targetState = phase,
                contentKey = { it::class },
                transitionSpec = {
                    fadeIn(motion.tween(PrismMotion.Quick)) togetherWith
                        fadeOut(motion.tween(PrismMotion.Fast))
                },
                label = "electric-state",
            ) { phaseState ->
            when {
                phaseState is ElectricPhase.Loading -> PrismSkeletonList(Modifier.fillMaxWidth(), rows = 4)
                phaseState is ElectricPhase.Error -> PrismErrorState(
                    message = phaseState.message,
                    onRetry = { load(true) },
                )
                phaseState is ElectricPhase.Unbound -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    NullStatus(Icons.Rounded.Bolt, "电费未绑定", subtitle = "绑定本人宿舍后查看余额与用量")
                    PrismButton(onClick = onOpenBind, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Link, null)
                        Spacer(Modifier.width(8.dp))
                        Text("绑定房间")
                    }
                }
                phaseState is ElectricPhase.NoData -> NullStatus(Icons.Rounded.Bolt, "暂无电量数据", subtitle = "检查房间绑定状态")
                else -> {
                    val b = balance
                    if (b != null) {
                    // AnimatedContent 的内容层是层叠容器，不继承外层 Column 的排版：
                    // ready 态的多张卡片必须自己用 Column 串起来，否则全部叠在同一位置。
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val price = ElectricStats.unitPrice(b)
                    val days = estimateDays(b)
                    val weekDays = b.weekUseList.takeLast(7).map { ElectricUsageDay(it.date, it.use) }
                    val weekTotal = ElectricStats.totalUse(weekDays)
                    val todayUseValue = ElectricStats.useValue(b.todayUse)
                    val todayCost = ElectricStats.cost(todayUseValue, price)?.takeIf { b.todayUse.isNotBlank() }
                    val weekCost = ElectricStats.totalCost(weekDays, price)?.takeIf { weekDays.isNotEmpty() }
                    val projectedCost = ElectricStats.projectedMonthlyCost(weekDays, price)?.takeIf { weekDays.isNotEmpty() }
                    val remainingValue = ElectricStats.remainingValue(b)
                    val isLow = ElectricLowState.isLow(b, lowThreshold)
                    var metric by rememberSaveable { mutableStateOf("use") }
                    val effectiveMetric = if (price == null) "use" else metric

                    LifeServiceCard(
                        title = "剩余电量",
                        location = b.fullName.ifBlank { currentRoom?.fullName ?: "当前房间" },
                        value = "${b.kwh} 度",
                        detail = buildString {
                            append("预计可用 $days 天 · 今日 ${b.todayUse.ifBlank { "—" }} 度")
                            if (price != null && remainingValue != null) {
                                append("\n单价 ¥${ElectricStats.formatMoney(price)}/度 · 剩余估值 ¥${ElectricStats.formatMoney(remainingValue)}")
                            } else {
                                append("\n暂无电价，暂不估算费用")
                            }
                        },
                        icon = Icons.Rounded.Bolt,
                        container = if (isLow) PrismStatus.warningContainer() else surfaceColorOf(SurfaceLevel.Card),
                        onContainer = if (isLow) PrismStatus.onWarningContainer() else MaterialTheme.colorScheme.onSurface,
                        status = if (isLow) "剩余电量低于 $lowThreshold 度" else null,
                        statusIcon = Icons.Rounded.WarningAmber,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    PrismActionRow {
                        PrismButton(onClick = { topUpVisible = true }) {
                            Icon(Icons.Rounded.Payment, null)
                            Spacer(Modifier.width(8.dp))
                            Text("充值", maxLines = 1, softWrap = false)
                        }
                        PrismTextButton(onClick = onOpenUsage) {
                            Text("查看用量", maxLines = 1, softWrap = false)
                        }
                    }

                    if (isLow) {
                        PrismNoticeBanner(
                            title = "剩余电量低于 $lowThreshold 度",
                            tone = PrismNoticeTone.Warning,
                            icon = Icons.Rounded.WarningAmber,
                            actionLabel = "充值",
                            onAction = { topUpVisible = true },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    if (price != null) {
                        PrismCard(modifier = Modifier.fillMaxWidth()) {
                            CardHeader("费用估算", icon = Icons.Rounded.Payment)
                            Spacer(Modifier.height(10.dp))
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CostCell("今日", todayCost, Modifier.weight(1f))
                                CostCell("近 7 天", weekCost, Modifier.weight(1f))
                                CostCell("预计 30 天", projectedCost, Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "按 ¥${ElectricStats.formatMoney(price)}/度估算",
                                style = footnoteStyle(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    PrismSection(title = "用量趋势") {
                        PrismCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                if (effectiveMetric == "cost") "近 7 天费用" else "近 7 天用量",
                                style = headlineStyle(),
                            )
                            if (price != null) {
                                Spacer(Modifier.height(8.dp))
                                PrismSegmented(
                                    options = listOf("用量", "费用"),
                                    selectedIndex = if (effectiveMetric == "cost") 1 else 0,
                                    onSelect = { index -> metric = if (index == 0) "use" else "cost" },
                                    modifier = Modifier.width(168.dp),
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            if (weekDays.isEmpty()) {
                                Text("暂无每日用量数据", style = subheadlineStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                ElectricBarChart(
                                    bars = weekDays.map { day ->
                                        val use = ElectricStats.useValue(day.use)
                                        ElectricBar(
                                            label = monthDayLabel(day.date),
                                            value = if (effectiveMetric == "cost") ElectricStats.cost(use, price) ?: 0.0 else use,
                                        )
                                    },
                                    valueSuffix = if (effectiveMetric == "cost") "元" else "度",
                                    valueFormat = if (effectiveMetric == "cost") {
                                        { ElectricStats.formatMoney(it) }
                                    } else {
                                        { ElectricStats.formatKwh(it) }
                                    },
                                    barColor = if (effectiveMetric == "cost") MaterialTheme.colorScheme.tertiary
                                    else MaterialTheme.colorScheme.primary,
                                    highlightIndex = weekDays.lastIndex,
                                )
                            }
                            if (weekTotal > 0 && price != null) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "近 7 天合计 ${ElectricStats.formatKwh(weekTotal)} 度 · 约 ¥${ElectricStats.formatMoney(weekCost ?: 0.0)}",
                                    style = footnoteStyle(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    val months = b.monthUseList.sortedBy { it.yearMonth }.takeLast(6)
                    if (months.isNotEmpty()) {
                        PrismSection(title = "近 6 个月") {
                            PrismCard(modifier = Modifier.fillMaxWidth()) {
                                ElectricBarChart(
                                    bars = months.map { month ->
                                        val use = ElectricStats.useValue(month.use)
                                        ElectricBar(
                                            label = TimeText.yearMonth(month.yearMonth),
                                            value = if (effectiveMetric == "cost") ElectricStats.cost(use, price) ?: 0.0 else use,
                                        )
                                    },
                                    valueSuffix = if (effectiveMetric == "cost") "元" else "度",
                                    valueFormat = if (effectiveMetric == "cost") {
                                        { ElectricStats.formatMoney(it) }
                                    } else {
                                        { ElectricStats.formatKwh(it) }
                                    },
                                    barColor = if (effectiveMetric == "cost") MaterialTheme.colorScheme.tertiary
                                    else MaterialTheme.colorScheme.primary,
                                    highlightIndex = months.lastIndex,
                                )
                            }
                        }
                    }

                    PrismGroupedList {
                        PrismRow(
                            title = "用量明细",
                            subtitle = "查看每日用量与费用估算",
                            leading = { IconBadge(Icons.Rounded.BarChart) },
                            onClick = onOpenUsage,
                        )
                    }
                    if (b.lineStatus.isNotBlank()) {
                        PrismCard {
                            CardHeader("线路状态")
                            Spacer(Modifier.height(6.dp))
                            Text(b.lineStatus, style = subheadlineStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    }
                    }
                }
            }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

// ---------------- 用量明细 ----------------

@Composable
private fun CostCell(
    label: String,
    value: Double?,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(
            label,
            style = footnoteStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(2.dp))
        PrismAnimatedText(
            text = if (value != null) "¥${ElectricStats.formatMoney(value)}" else "—",
            style = headlineStyle(),
        )
    }
}

@Composable
private fun MetricChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    PrismChip(
        label = label,
        selected = selected,
        onClick = onClick,
    )
}

/** 用量明细：本月总量、日均、预计可用天数与近 N 天逐日明细。 */
@Composable
fun UsageDetailScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val electric = ServiceLocator.electricRepository
    val settings = ServiceLocator.settings
    val motion = rememberPrismMotion()
    var range by rememberSaveable { mutableIntStateOf(7) } // 7 / 30 / 自定义
    var metric by rememberSaveable { mutableStateOf("use") }
    var showAll by rememberSaveable { mutableStateOf(false) }
    var usage by remember { mutableStateOf<ElectricUsage?>(null) }
    var price by remember { mutableStateOf<Double?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA)

    fun load() {
        loading = true
        error = null
        showAll = false
        launchUi {
            try {
                val roomVerify = settings.lastElectricRoom.first()
                val end = fmt.format(Date())
                val start = fmt.format(Date(System.currentTimeMillis() - range.toLong() * 24 * 3600_000))
                usage = electric.usageRange(roomVerify, start, end)
                price = try {
                    ElectricStats.unitPrice(electric.balance(roomVerify))
                } catch (_: Exception) {
                    null
                }
            } catch (e: AppError) {
                error = e.userMessage
            } catch (e: Exception) {
                error = "用量获取失败：${e.userFacingMessage()}"
            }
            loading = false
        }
    }
    LaunchedEffect(range) { load() }

    UnionScreenScaffold(title = "用量明细", onBack = onBack, modifier = modifier) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    // chip 是单选组：补分组语义，读屏会播报「第 N 项，共 M 项」。
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(7, 30, 84).forEach { r ->
                    PrismChip(
                        label = "近 $r 天",
                        selected = range == r,
                        onClick = { range = r },
                    )
                }
            }
            when {
                loading -> PrismSkeletonList(Modifier.fillMaxWidth(), rows = 4)
                error != null -> PrismErrorState(
                    message = error ?: "",
                    onRetry = { load() },
                )
                usage == null || usage!!.days.isEmpty() -> NullStatus(Icons.Rounded.BarChart, "暂无用量数据")
                else -> {
                    val u = usage!!
                    val effectiveMetric = if (price == null) "use" else metric
                    val totalUse = ElectricStats.totalUse(u.days)
                    val avg = ElectricStats.dailyAverage(u.days)
                    val totalCost = ElectricStats.totalCost(u.days, price)
                    val avgCost = ElectricStats.averageCost(u.days, price)
                    val maxDay = u.days.maxByOrNull { ElectricStats.useValue(it.use) }

                    PrismCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = surfaceColorOf(SurfaceLevel.Card),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
                    ) {
                        PrismAnimatedText(
                            text = "区间用电 ${ElectricStats.formatKwh(totalUse)} 度",
                            style = headlineStyle(),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            buildString {
                                append("日均 ${ElectricStats.formatKwh(avg)} 度 · ${u.days.size} 天有记录")
                                if (totalCost != null && avgCost != null) {
                                    append("\n估算 ¥${ElectricStats.formatMoney(totalCost)} · 日均 ¥${ElectricStats.formatMoney(avgCost)}")
                                } else {
                                    append("\n暂无电价，暂不估算费用")
                                }
                            },
                            style = subheadlineStyle(),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (maxDay != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "用量最高 ${monthDayLabel(maxDay.date)} · ${ElectricStats.formatKwh(ElectricStats.useValue(maxDay.use))} 度",
                                style = footnoteStyle(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    PrismCard(modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (effectiveMetric == "cost") "每日费用" else "每日用量",
                                style = headlineStyle(),
                            )
                            Spacer(Modifier.weight(1f))
                            if (price != null) {
                                MetricChip("用量", metric == "use") { metric = "use" }
                                Spacer(Modifier.width(6.dp))
                                MetricChip("费用", metric == "cost") { metric = "cost" }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        ElectricBarChart(
                            bars = u.days.map { day ->
                                val use = ElectricStats.useValue(day.use)
                                ElectricBar(
                                    label = monthDayLabel(day.date),
                                    value = if (effectiveMetric == "cost") ElectricStats.cost(use, price) ?: 0.0 else use,
                                )
                            },
                            valueSuffix = if (effectiveMetric == "cost") "元" else "度",
                            valueFormat = if (effectiveMetric == "cost") {
                                { ElectricStats.formatMoney(it) }
                            } else {
                                { ElectricStats.formatKwh(it) }
                            },
                            barColor = if (effectiveMetric == "cost") MaterialTheme.colorScheme.tertiary
                            else MaterialTheme.colorScheme.primary,
                            highlightIndex = u.days.lastIndex,
                        )
                    }

                    PrismSection(
                        title = "每日明细",
                        action = {
                            if (u.days.size > 7) {
                                PrismTextButton(onClick = { showAll = !showAll }) {
                                    Text(if (showAll) "收起" else "展开全部")
                                }
                            }
                        },
                    ) {
                        val sorted = u.days.sortedByDescending { it.date }
                        val visible = if (showAll) sorted else sorted.take(7)
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .animateContentSize(motion.tween(PrismMotion.Quick)),
                        ) {
                        PrismRecordTable(
                            entries = visible.map { d ->
                                val dayCost = ElectricStats.cost(ElectricStats.useValue(d.use), price)
                                PrismRecordEntry(
                                    title = TimeText.normalize(d.date),
                                    detail = buildString {
                                        append("${d.use} 度")
                                        if (d.balance.isNotBlank()) append(" · 剩余电量 ${d.balance} 度")
                                    },
                                    amount = dayCost?.let { "¥${ElectricStats.formatMoney(it)}" },
                                )
                            },
                            leading = Icons.Rounded.BarChart,
                        )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
