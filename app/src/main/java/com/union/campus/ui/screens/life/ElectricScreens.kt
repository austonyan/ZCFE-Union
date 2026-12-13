package com.union.campus.ui.screens.life

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.union.campus.core.AppError
import com.union.campus.core.TimeText
import com.union.campus.core.userFacingMessage
import com.union.campus.data.repo.ElectricRepository.SessionState
import com.union.campus.data.repo.ShowerRecordsPage
import com.union.campus.data.repo.dedupeKey
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.ElectricBalance
import com.union.campus.domain.ElectricLowState
import com.union.campus.domain.ElectricRoom
import com.union.campus.domain.ElectricStats
import com.union.campus.domain.ElectricUsageSummary
import com.union.campus.domain.ElectricTotalCheck
import com.union.campus.domain.ElectricUsage
import com.union.campus.domain.ElectricUsageDay
import com.union.campus.domain.ElectricDates
import com.union.campus.domain.ElectricDateRange
import com.union.campus.domain.ElectricNumber
import com.union.campus.domain.ElectricNumbers
import com.union.campus.domain.ShowerBalanceLog
import com.union.campus.domain.ShowerOrder
import com.union.campus.domain.ShowerWallet
import com.union.campus.ui.common.ExternalLinks
import com.union.campus.ui.common.StateContent
import com.union.campus.ui.common.UiFailure
import com.union.campus.ui.common.UiFailureBanner
import com.union.campus.ui.common.UiState
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.formatUpdatedAt
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.common.openExternalLink
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismAnimatedText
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
import com.union.campus.ui.prism.PrismRecordRow
import com.union.campus.ui.prism.PrismRecordTable
import com.union.campus.ui.prism.PrismPressScale
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismRefreshContainer
import com.union.campus.ui.prism.prismAnimateItem
import com.union.campus.ui.prism.prismFocusRing
import com.union.campus.ui.prism.prismPressScale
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
import com.union.campus.ui.prism.rememberPrismHaptics
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.surfaceColorOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ---------------- 钱包与账单 ----------------

private fun compactServerValue(raw: String?): String = raw.orEmpty().filterNot { it.isWhitespace() }

private fun parseServerNumber(raw: String?): Double? =
    ElectricNumbers.value(raw)

// Q02：只给可解析的纯数值加币符/单位；已带 ¥、元、度或其它不可解析文本只去空格，避免重复。
internal fun formatLifeMoney(raw: String?): String {
    val text = compactServerValue(raw)
    return parseServerNumber(raw)?.let { "¥${ElectricStats.formatMoney(it)}" } ?: text.ifEmpty { "—" }
}

internal fun formatElectricKwh(raw: String?): String {
    return ElectricNumbers.value(raw)?.let { "${ElectricStats.formatKwh(it)} 度" }
        ?: if (ElectricNumbers.parse(raw) == ElectricNumber.Invalid) "解析失败" else "暂无记录"
}

internal fun formatElectricUnitPrice(raw: String?): String {
    return ElectricStats.parseUnitPrice(raw)?.let { "¥${ElectricStats.formatMoney(it)}/度" } ?: "暂无电价"
}

private const val BIND_ROOM_LABEL = "绑定房间"
private const val NO_ELECTRIC_PRICE = "暂无电价"
internal const val ELECTRIC_UNBOUND_TITLE = "电费未绑定"
internal const val ELECTRIC_UNBOUND_SUBTITLE = "请绑定房间"
private const val ELECTRIC_USAGE_UNBOUND_SUBTITLE = "请绑定房间"
// 消费记录空态：钱包最近记录与消费记录页共用，两处不能各说各话。
private const val NO_RECORDS_TITLE = "暂无消费记录"

/** 仅缩短展示标签；覆盖数值与异常状态仍取同一份统计结果。 */
private fun ElectricUsageSummary.compactCoverageText(): String = buildList {
    add("有效 ${validDayCount} 天" + (range?.let { " / ${it.dayCount} 天" } ?: ""))
    if (missingDayCount > 0) add("缺失 ${missingDayCount} 天")
    if (invalidValueCount > 0) add("解析失败 ${invalidValueCount} 天")
    if (conflictCount > 0) add("冲突 ${conflictCount} 天")
    if (invalidDateCount > 0) add("无效日期 ${invalidDateCount} 条")
    if (outsideRangeCount > 0) add("区间外 ${outsideRangeCount} 条")
    if (duplicateCount > 0) add("重复 ${duplicateCount} 条")
    when (totalCheck) {
        ElectricTotalCheck.DIFFERS -> add("上游合计不符")
        ElectricTotalCheck.INVALID -> add("上游合计无效")
        ElectricTotalCheck.DETAILS_UNAVAILABLE -> add("无有效明细")
        else -> Unit
    }
    if (includesUnsettledToday) add("今日未结算")
}.joinToString(" · ")

@Composable
private fun TopUpDialog(
    url: String,
    onDismiss: () -> Unit,
) {
    val messenger = LocalPrismMessenger.current
    PrismAlertDialog(
        title = "充值",
        body = "前往支付宝充值？",
        confirmText = "去充值",
        onConfirm = {
            onDismiss()
            openExternalLink(url, onFailure = { messenger.error("无法打开充值页面") })
        },
        onDismiss = onDismiss,
    )
}

/** 洗浴钱包与账单：余额、押金、近期消费与余额流水入口。 */
@Composable
fun WalletScreen(
    onBack: () -> Unit,
    onOpenBalanceLog: () -> Unit,
    onOpenAllOrders: () -> Unit,
    onOpenOrder: (ShowerOrder) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shower = ServiceLocator.showerRepository
    val motion = rememberPrismMotion()
    var wallet by remember { mutableStateOf<ShowerWallet?>(null) }
    var orders by remember { mutableStateOf<List<ShowerOrder>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    // 钱包错误是否属于鉴权失效：只有鉴权时才提示「请登录大白U帮」，普通失败不误导。
    var walletAuth by remember { mutableStateOf(false) }
    var topUpVisible by remember { mutableStateOf(false) }

    // 加载逻辑抽成可重入函数：首屏与错误态「重试」共用，重试时就地转圈重载。
    suspend fun loadWallet() {
        loading = true
        error = null
        walletAuth = false
        try {
            wallet = shower.wallet()
            orders = shower.recentOrders(limit = 10)
        } catch (e: AppError) {
            walletAuth = e is AppError.AuthExpired
            error = e.userMessage
        } catch (e: Exception) {
            error = "钱包加载失败：${e.userFacingMessage()}"
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) { loadWallet() }

    if (topUpVisible) {
        // 与电费侧共用同一个充值弹窗：标题/提示/「去充值」/失败兜底只有一份。
        TopUpDialog(url = ExternalLinks.ShowerTopUp, onDismiss = { topUpVisible = false })
    }

    UnionScreenScaffold(
        onBack = onBack,
        modifier = modifier,
        actions = {
            // 与全应用同型的顶栏刷新：已有内容刷新只让按钮转，不整页骨架。
            PrismRefreshButton(
                refreshing = loading && wallet != null,
                enabled = !loading,
                contentDescription = "刷新钱包",
                onClick = { launchUi { loadWallet() } },
            )
            PrismTextButton(onClick = onOpenBalanceLog) { Text("余额流水") }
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
            val phase: LifeContentPhase = when {
                // 只有首屏（还没有钱包内容）才整页骨架；已有内容刷新只转顶栏按钮。
                loading && wallet == null -> LifeContentPhase.Loading
                error != null -> LifeContentPhase.Error(error ?: "")
                else -> LifeContentPhase.Ready
            }
            AnimatedContent(
                targetState = phase,
                contentKey = { it::class },
                transitionSpec = {
                    if (motion.enabled) {
                        (fadeIn(motion.defaultEffects()) togetherWith fadeOut(motion.fastEffects()))
                            .using(SizeTransform { _, _ -> motion.defaultSpatial() })
                    } else {
                        (EnterTransition.None togetherWith ExitTransition.None).using(null)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                label = "wallet-state",
            ) { phaseState ->
            when (phaseState) {
                LifeContentPhase.Loading -> PrismSkeletonList(Modifier.fillMaxWidth(), rows = 4)
                is LifeContentPhase.Error -> PrismErrorState(
                    message = phaseState.message,
                    hint = if (walletAuth) "请登录大白U帮" else null,
                    onRetry = { launchUi { loadWallet() } },
                )
                else -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val w = wallet
                    PrismCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = surfaceColorOf(SurfaceLevel.Card),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
                    ) {
                        Text("余额 ${formatLifeMoney(w?.balance)}", style = pageTitleStyle(), color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "可用 ${formatLifeMoney(w?.availableBalance)} · 押金 ${formatLifeMoney(w?.deposit)}" +
                                (w?.giftBalance?.takeIf { it.isNotBlank() }?.let { " · 赠送 ${formatLifeMoney(it)}" } ?: ""),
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
                        title = "最近消费",
                        action = {
                            PrismTextButton(onClick = onOpenAllOrders) {
                                Text("查看全部")
                            }
                        },
                    ) {
                        if (orders.isEmpty()) {
                            NullStatus(Icons.AutoMirrored.Rounded.ReceiptLong, NO_RECORDS_TITLE)
                        } else {
                            Column(Modifier.prismRecordGroup(orders.size, selectable = false)) {
                                orders.forEachIndexed { index, order ->
                                    ShowerOrderRow(order, index, orders.size, onOpenOrder)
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

/** 图表横轴与明细里的日期：统一走 TimeText 清洗成 `MM.dd`（兼容缺年份的 MM-dd/M月d日）。 */
private fun monthDayLabel(raw: String): String = TimeText.monthDayFlexible(raw)

/** 两个入口共用整行的按钮语义，不把导航操作标为单选。 */
@Composable
private fun ShowerOrderRow(
    order: ShowerOrder,
    index: Int,
    count: Int,
    onOpenOrder: (ShowerOrder) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberPrismHaptics()
    // 对齐规范行：内建单一 InteractionSource，按压/焦点/点击共享同一条交互流。
    val interaction = remember { MutableInteractionSource() }
    // 行圆角与 PrismRecordRow 的连接式分组一致（首尾大外角、中间内角），裁剪不改变视觉。
    val outer = PrismShapeRole.GroupOuter.dp
    val inner = PrismShapeRole.GroupInner.dp
    val first = index <= 0
    val last = index >= count - 1
    val rowShape = RoundedCornerShape(
        topStart = if (first) outer else inner,
        topEnd = if (first) outer else inner,
        bottomStart = if (last) outer else inner,
        bottomEnd = if (last) outer else inner,
    )
    PrismRecordRow(
        entry = PrismRecordEntry(
            title = order.time,
            detail = "${order.deviceName} · ${order.durationText.ifBlank { "时长 —" }}",
            amount = formatLifeMoney(order.amount),
        ),
        leading = Icons.AutoMirrored.Rounded.ReceiptLong,
        index = index,
        count = count,
        modifier = modifier
            .prismPressScale(interaction, target = PrismPressScale.CardRow)
            .clip(rowShape)
            .prismFocusRing(interaction, rowShape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClickLabel = "查看订单详情",
            ) {
                haptics.tap()
                onOpenOrder(order)
            },
    )
}

@Composable
fun ShowerOrdersScreen(
    onBack: () -> Unit,
    onOpenOrder: (ShowerOrder) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shower = ServiceLocator.showerRepository
    ShowerRecordsScreen(
        onBack = onBack,
        modifier = modifier,
        emptyTitle = NO_RECORDS_TITLE,
        loadPage = { shower.ordersPage(it) },
        keyOf = ShowerOrder::dedupeKey,
    ) { orders ->
        itemsIndexed(orders, key = { _, order -> order.dedupeKey() }) { index, order ->
            ShowerOrderRow(
                order, index, orders.size, onOpenOrder,
                modifier = prismAnimateItem(Modifier, rememberPrismMotion()),
            )
        }
    }
}

@Composable
fun ShowerBalanceLogScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val shower = ServiceLocator.showerRepository
    ShowerRecordsScreen(
        onBack = onBack,
        modifier = modifier,
        emptyTitle = "暂无余额流水",
        loadPage = { shower.balanceLogPage(it) },
        keyOf = ShowerBalanceLog::logId,
        loadOnScroll = true,
    ) { logs ->
        prismRecordItems(
            items = logs,
            leading = Icons.AutoMirrored.Rounded.ReceiptLong,
            title = { it.handleType.ifBlank { "余额变动" } },
            detail = { log ->
                listOfNotNull(
                    log.time.takeIf { it.isNotBlank() },
                    log.balance.takeIf { it.isNotBlank() }?.let { "余额 ${formatLifeMoney(it)}" },
                ).joinToString(" · ")
            },
            amount = { log -> log.amount.takeIf { it.isNotBlank() }?.let(::formatLifeMoney) },
            key = ShowerBalanceLog::logId,
        )
    }
}

/** 页码与记录同属当前返回栈项。详情返回时保留两者，进程重建后一起重置。 */
internal class ShowerRecordPager<T>(private val keyOf: (T) -> String) : ViewModel() {
    var state by mutableStateOf<UiState<List<T>>>(UiState.Loading)
        private set
    var isLast by mutableStateOf(false)
        private set
    var loading by mutableStateOf(false)
        private set
    var moreError by mutableStateOf<String?>(null)
        private set
    private var page = 0
    private val seen = mutableSetOf<String>()
    private var previousPage = emptyList<T>()

    suspend fun loadNext(loadPage: suspend (Int) -> ShowerRecordsPage<T>) {
        if (loading || isLast) return
        loading = true
        moreError = null
        val records = (state as? UiState.Ready)?.data.orEmpty()
        if (records.isEmpty()) state = UiState.Loading
        try {
            val result = loadPage(page)
            // 无流水 ID 时同一时间、同额的两笔交易也可能都有效，只阻止重复整页。
            val fresh = if (result.items == previousPage) emptyList() else result.items.filter {
                val key = keyOf(it)
                key.isBlank() || seen.add(key)
            }
            previousPage = result.items
            val all = records + fresh
            state = if (all.isEmpty()) UiState.Empty() else UiState.Ready(all)
            isLast = result.isLast == true || fresh.isEmpty()
            page++
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (records.isEmpty()) {
                state = UiState.Failed(e.userFacingMessage(), isAuth = e is AppError.AuthExpired)
            } else {
                moreError = e.userFacingMessage()
            }
        } finally {
            loading = false
        }
    }
}

@Composable
private fun <T> ShowerRecordsScreen(
    onBack: () -> Unit,
    emptyTitle: String,
    loadPage: suspend (Int) -> ShowerRecordsPage<T>,
    keyOf: (T) -> String,
    modifier: Modifier = Modifier,
    loadOnScroll: Boolean = false,
    rows: LazyListScope.(List<T>) -> Unit,
) {
    val pager = viewModel { ShowerRecordPager(keyOf) }
    val scope = rememberCoroutineScope()
    fun loadNext() {
        scope.launch { pager.loadNext(loadPage) }
    }
    LaunchedEffect(pager) {
        if (pager.state == UiState.Loading) pager.loadNext(loadPage)
    }

    UnionScreenScaffold(onBack = onBack, modifier = modifier) { padding ->
        StateContent(
            state = pager.state,
            modifier = Modifier.padding(padding).padding(horizontal = 16.dp),
            emptyIcon = Icons.AutoMirrored.Rounded.ReceiptLong,
            emptyTitle = emptyTitle,
            onRetry = ::loadNext,
        ) { records ->
            val listState = rememberLazyListState()
            if (loadOnScroll && !pager.isLast) {
                LaunchedEffect(records.size) {
                    // 第一项是总数。尾项进入可见区再翻页，失败后只由用户重试。
                    snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
                        .first { it == records.size + 1 }
                    if (pager.moreError == null) loadNext()
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().prismRecordGroup(records.size, selectable = false),
            ) {
                item {
                    // 分页未到底时显示「已加载 N 条」，全部加载后才报总数；沿用现有分页状态，不新增取数。
                    val countText = if (pager.isLast) {
                        "${records.size} 条记录"
                    } else {
                        "已加载 ${records.size} 条记录"
                    }
                    Text(
                        countText,
                        style = footnoteStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
                rows(records)
                item {
                    Column(
                        Modifier.padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (pager.isLast) {
                            Text("已全部加载", style = footnoteStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            pager.moreError?.let {
                                Text(it, color = MaterialTheme.colorScheme.error, style = subheadlineStyle())
                            }
                            PrismButton(
                                onClick = ::loadNext,
                                loading = pager.loading,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(if (pager.moreError == null) "加载更多" else "重试")
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------- 电费首页 ----------------

/** 本文件各生活详情页的呈现阶段：仅用于状态淡入淡出，不承载业务判断。 */
private sealed interface LifeContentPhase {
    data object Loading : LifeContentPhase
    data class Error(val message: String) : LifeContentPhase
    data object Unbound : LifeContentPhase
    data object NoData : LifeContentPhase
    data object Ready : LifeContentPhase
}

/** 电费：余额、预计可用天数、本周用量与充值引导。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ElectricScreen(
    onBack: () -> Unit,
    onOpenUsage: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenBind: () -> Unit = {},
    refreshKey: Long = 0L,
) {
    val electric = ServiceLocator.electricRepository
    val settings = ServiceLocator.settings
    val messenger = LocalPrismMessenger.current
    val motion = rememberPrismMotion()
    val haptics = rememberPrismHaptics()
    val lowThreshold by settings.lowElectricThreshold.collectAsState(initial = ElectricLowState.DefaultThreshold)
    val session by electric.sessionState.collectAsState()
    var rooms by remember { mutableStateOf<List<ElectricRoom>>(emptyList()) }
    var currentRoom by remember { mutableStateOf<ElectricRoom?>(null) }
    var balance by remember { mutableStateOf<ElectricBalance?>(null) }
    var roomsLoading by remember { mutableStateOf(true) }
    var balanceLoading by remember { mutableStateOf(false) }
    // 是否已绑定：凭证解密是磁盘 IO，不在组合里读，由房间查询协程在 IO 上取一次。
    var bound by remember { mutableStateOf(true) }
    var loadedIdentity by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    // 已有内容时刷新失败：保留 Ready，由统一横幅展示原因并区分鉴权失效。
    var staleNote by remember { mutableStateOf<UiFailure?>(null) }
    // 查询代数：房间列表与余额各自一条。点刷新/解绑后 +1 会让对应的 LaunchedEffect
    // 以新键重启，旧协程被取消，慢响应无法再写回数据。
    var roomsTick by remember { mutableIntStateOf(0) }
    var balanceTick by remember { mutableIntStateOf(0) }
    val loading = roomsLoading || balanceLoading
    var menuOpen by remember { mutableStateOf(false) }
    var roomMenu by remember { mutableStateOf(false) }
    var unbindConfirm by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var topUpVisible by remember { mutableStateOf(false) }

    // 已有内容时刷新失败不回退成整页错误态：保留当前剩余电量，只用页内提示；
    // 只有完全没有任何内容（首屏失败）才交给 PrismErrorState。
    fun reportLoadFailure(message: String, isAuth: Boolean = false) {
        if (balance != null) {
            staleNote = UiFailure(message = message, isAuth = isAuth)
        } else {
            error = message
        }
    }

    /** 刷新入口：两条查询的代数一起 +1，房间与余额都强制重取。 */
    fun refresh() {
        if (loading) return
        roomsTick += 1
        balanceTick += 1
    }

    // L06：房间列表查询以「代数」为不可变键。LaunchedEffect 在键变化时取消旧协程，
    // 因此快速切房间/连点刷新时，先发的请求不会再写回 rooms 或 currentRoom。
    LaunchedEffect(roomsTick, refreshKey) {
        error = null
        roomsLoading = true
        try {
            val identity = withContext(Dispatchers.IO) { electric.verifiedIdentityKey() }
            if (identity != loadedIdentity) {
                // “读取失败保留旧数据”只限同一主体，换身份不能保留上一人的内存结果。
                rooms = emptyList()
                currentRoom = null
                balance = null
                staleNote = null
                loadedIdentity = identity
            }
            bound = identity != null
            if (!bound) {
                rooms = emptyList()
                currentRoom = null
                balance = null
                staleNote = null
                return@LaunchedEffect
            }
            val cachedRoom = withContext(Dispatchers.IO) { electric.cachedRoom() }
            if (currentRoom?.roomVerify != cachedRoom?.roomVerify) {
                balance = null
                currentRoom = cachedRoom
                staleNote = null
            }
            val selected = electric.resolveRoom(forceRefresh = roomsTick > 0 || refreshKey != 0L)
            val list = electric.rooms()
            rooms = list
            if (selected?.roomVerify != currentRoom?.roomVerify) {
                // 房间变了：旧余额不属于新房间，先清空，让余额查询重新走一次
                // （失败时也只会落到「暂无数据/错误」，不会把上一间的数字挂到新房间名下）。
                balance = null
                currentRoom = selected
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: AppError) {
            reportLoadFailure("剩余电量加载失败：${e.userFacingMessage()}", isAuth = e is AppError.AuthExpired)
        } catch (e: Exception) {
            reportLoadFailure("剩余电量加载失败：${e.userFacingMessage()}")
        } finally {
            roomsLoading = false
        }
    }

    // L06：余额查询键 = 房间 + 代数。捕获不可变的 key，返回时再核对一次当前房间，
    // 只有仍匹配当前查询的完整结果才提交（取消 + 键校验双保险）。
    LaunchedEffect(currentRoom?.roomVerify, balanceTick, refreshKey) {
        val key = currentRoom?.roomVerify
        // 没有房间可查或未绑定：这条协程不发请求，但必须把「上一间房留下的加载中」清掉。
        // 否则 balanceLoading 永远为真，派生出的 loading 让首屏骨架再也退不出去，
        // Unbound / NoData / Error 都被挡在后面（解绑最后一间房时就是这样）。
        if (key == null || !bound) {
            balanceLoading = false
            return@LaunchedEffect
        }
        balanceLoading = true
        error = null
        try {
            val loaded = electric.balance(key, forceRefresh = balanceTick > 0)
            if (currentRoom?.roomVerify == key) {
                balance = loaded
                staleNote = null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: AppError) {
            if (currentRoom?.roomVerify == key) {
                reportLoadFailure("剩余电量加载失败：${e.userFacingMessage()}", isAuth = e is AppError.AuthExpired)
            }
        } catch (e: Exception) {
            if (currentRoom?.roomVerify == key) reportLoadFailure("剩余电量加载失败：${e.userFacingMessage()}")
        } finally {
            if (currentRoom?.roomVerify == key) balanceLoading = false
        }
    }

    if (unbindConfirm) {
        PrismAlertDialog(
            title = "解绑房间",
            body = currentRoom?.fullName.orEmpty(),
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
                    // 本地先摘掉这间（切换菜单立刻不再显示），再让房间查询以新代数重取；
                    // 剩有房间时按共享规则落到下一间，避免停在“未选择房间”。
                    rooms = rooms.filterNot { it.roomVerify == room.roomVerify }
                    currentRoom = null
                    balance = null
                    staleNote = null
                    roomsTick += 1
                    messenger.show(
                        text = "已解绑房间",
                        tone = PrismMessageTone.Success,
                        actionLabel = "重新绑定",
                        onAction = onOpenBind,
                    )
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
        TopUpDialog(url = ExternalLinks.ElectricTopUp, onDismiss = { topUpVisible = false })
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
                "${rooms.size} 个房间",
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
                                ?.let { "房号 $it" }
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
                            launchUi {
                                try {
                                    electric.selectCurrentRoom(room.roomVerify)
                                    if (room.roomVerify != currentRoom?.roomVerify) {
                                        // 旧余额不属于当前选中的房间，清空再按新房间读取。
                                        balance = null
                                        staleNote = null
                                        error = null
                                        currentRoom = room
                                    }
                                } catch (e: Exception) {
                                    if (e is CancellationException) throw e
                                    messenger.error(e.userFacingMessage())
                                }
                            }
                        }
                    },
                )
            }
        }
    }

    UnionScreenScaffold(
        onBack = onBack,
        modifier = modifier,
        actions = {
            PrismRefreshButton(
                // 保留内容时顶栏旋转与下拉指示器同步显示进度，首屏只显示骨架。
                refreshing = loading && balance != null,
                enabled = !loading,
                contentDescription = "刷新电费",
                onClick = { refresh() },
            )
            PrismIconButton(
                icon = Icons.Outlined.MoreVert,
                contentDescription = "更多",
                onClick = { menuOpen = true },
            )
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(BIND_ROOM_LABEL) },
                    onClick = { haptics.tap(); menuOpen = false; onOpenBind() },
                )
                // 没有当前房间时没有可解绑对象：禁用而不是点了无事发生。
                DropdownMenuItem(
                    text = { Text("解绑房间") },
                    enabled = currentRoom != null && session != SessionState.PENDING,
                    onClick = { haptics.tap(); menuOpen = false; unbindConfirm = true },
                )
            }
        },
    ) { padding ->
        PrismRefreshContainer(
            refreshing = loading && balance != null,
            onRefresh = { refresh() },
            modifier = Modifier.padding(padding),
        ) {
        Column(
            Modifier
                .fillMaxSize()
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

            val phase: LifeContentPhase = when {
                // L13：只有首屏（还没有任何余额）才铺骨架。已有内容时刷新保持 Ready，
                // 进度由下拉容器显示，图表、指标切换和滚动位置都不会被卸载。
                loading && balance == null -> LifeContentPhase.Loading
                // 未绑定时优先引导去绑定（error 里记的是同一件事）。
                !bound || (rooms.isEmpty() && error == null) -> LifeContentPhase.Unbound
                // 只有「完全没有内容」的错误才切整页错误态；已有内容时只保留页内标注。
                error != null && balance == null -> LifeContentPhase.Error(error ?: "")
                balance == null -> LifeContentPhase.NoData
                else -> LifeContentPhase.Ready
            }
            AnimatedContent(
                targetState = phase,
                contentKey = { it::class },
                transitionSpec = {
                    if (motion.enabled) {
                        (fadeIn(motion.defaultEffects()) togetherWith fadeOut(motion.fastEffects()))
                            .using(SizeTransform { _, _ -> motion.defaultSpatial() })
                    } else {
                        (EnterTransition.None togetherWith ExitTransition.None).using(null)
                    }
                },
                label = "electric-state",
            ) { phaseState ->
            when {
                phaseState is LifeContentPhase.Loading -> PrismSkeletonList(Modifier.fillMaxWidth(), rows = 4)
                phaseState is LifeContentPhase.Error -> PrismErrorState(
                    message = phaseState.message,
                    onRetry = { refresh() },
                )
                phaseState is LifeContentPhase.Unbound -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    NullStatus(
                        Icons.Rounded.Bolt,
                        if (!bound) "电费未绑定" else if (session == SessionState.PENDING) "绑定待核实" else "暂无绑定房间",
                        subtitle = if (!bound) "请绑定房间"
                            else if (session == SessionState.PENDING) "请核对" else ELECTRIC_UNBOUND_SUBTITLE,
                    )
                    PrismButton(onClick = onOpenBind, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Link, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (session == SessionState.PENDING) "核对绑定" else BIND_ROOM_LABEL)
                    }
                }
                phaseState is LifeContentPhase.NoData -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    NullStatus(Icons.Rounded.Bolt, "暂无余额")
                    if (session == SessionState.PENDING) {
                        PrismButton(onClick = onOpenBind) { Text("核对绑定") }
                    }
                }
                else -> {
                    val b = balance
                    if (b != null) {
                    // AnimatedContent 的内容层是层叠容器，不继承外层 Column 的排版：
                    // ready 态的多张卡片必须自己用 Column 串起来，否则全部叠在同一位置。
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (session == SessionState.PENDING) {
                        PrismNoticeBanner(
                            title = "绑定待核实",
                            tone = PrismNoticeTone.Warning,
                            actionLabel = "只读核对",
                            onAction = onOpenBind,
                        )
                    }
                    if (ElectricLowState.of(b, lowThreshold) == ElectricLowState.State.UNKNOWN) {
                        PrismNoticeBanner(title = "余额未知")
                    }
                    val price = ElectricStats.unitPrice(b)
                    val prediction = ElectricStats.prediction(b)
                    val today = ElectricDates.today()
                    val weekRange = ElectricDateRange(today.minusDays(today.dayOfWeek.value.toLong() - 1), today)
                    val weekStats = ElectricStats.summarize(
                        b.weekUseList.map { ElectricUsageDay(it.date, it.use) }, weekRange,
                        shortDateAnchor = today,
                    )
                    val weekDays = weekStats.validRecords
                    val weekTotal = weekStats.total
                    val todayUseValue = ElectricStats.useValue(b.todayUse)
                    val todayCost = ElectricStats.cost(todayUseValue, price)
                    val weekCost = ElectricStats.cost(weekTotal, price)
                    val projectedCost = prediction?.projectedMonthlyCost
                    val remainingValue = ElectricStats.remainingValue(b)
                    val isLow = ElectricLowState.isLow(b, lowThreshold)
                    var metric by rememberSaveable { mutableStateOf("use") }
                    val effectiveMetric = if (price == null) "use" else metric

                    LifeServiceCard(
                        title = "剩余电量",
                        location = b.fullName.ifBlank { currentRoom?.fullName ?: "当前房间" },
                        value = formatElectricKwh(b.kwh),
                        detail = buildString {
                            if (prediction != null) append("预计 ${"%.0f".format(prediction.availableDays)} 天 · ")
                            append("今日 ${formatElectricKwh(b.todayUse)} · 未结算")
                            if (price != null) {
                                append("\n单价 ¥${ElectricStats.formatMoney(price)}/度 · ")
                                append(remainingValue?.let { "估值 ¥${ElectricStats.formatMoney(it)}" } ?: "估值未知")
                            } else {
                                append("\n$NO_ELECTRIC_PRICE")
                            }
                        },
                        icon = Icons.Rounded.Bolt,
                        container = if (isLow) PrismStatus.warningContainer() else surfaceColorOf(SurfaceLevel.Card),
                        onContainer = if (isLow) PrismStatus.onWarningContainer() else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    PrismActionRow {
                        PrismButton(onClick = { topUpVisible = true }) {
                            Icon(Icons.Rounded.Payment, null)
                            Spacer(Modifier.width(8.dp))
                            Text("充值", maxLines = 1, softWrap = false)
                        }
                        PrismTextButton(onClick = onOpenUsage) {
                            Text("查看明细", maxLines = 1, softWrap = false)
                        }
                    }

                    // C07：保留内容型失败只走统一横幅，对象说明与更新时间分两行。
                    val balanceFailure = staleNote
                    if (balanceFailure != null) {
                        UiFailureBanner(
                            failure = balanceFailure.copy(
                                message = listOf(balanceFailure.message, formatUpdatedAt(b.fetchedAt))
                                    .filter { it.isNotBlank() }.joinToString("\n"),
                            ),
                            onRetry = { refresh() },
                            // 鉴权失效走横幅既有「去登录」动作，接到本页既有绑定入口；
                            // 非鉴权失败保留横幅内置重试，不再额外叠一个右对齐「重试」按钮。
                            onLogin = onOpenBind,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Text(
                            text = formatUpdatedAt(b.fetchedAt),
                            style = footnoteStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (isLow) {
                        PrismNoticeBanner(
                            title = "低于 $lowThreshold 度",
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
                                CostCell("今日未结算", todayCost, Modifier.weight(1f))
                                CostCell("本周", weekCost, Modifier.weight(1f))
                                if (projectedCost != null) CostCell("预计 30 天", projectedCost, Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "单价 ¥${ElectricStats.formatMoney(price)}/度" +
                                    (prediction?.let {
                                        " · 样本 ${TimeText.range(it.range.start.toString(), it.range.end.toString())}"
                                    } ?: " · 暂无预测"),
                                style = footnoteStyle(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    PrismSection(title = "用量趋势") {
                        PrismCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                if (effectiveMetric == "cost") "本周费用" else "本周用量",
                                style = headlineStyle(),
                            )
                            if (price != null) {
                                Spacer(Modifier.height(8.dp))
                                PrismSegmented(
                                    options = listOf("用量", "费用"),
                                    selectedIndex = if (effectiveMetric == "cost") 1 else 0,
                                    onSelect = { index -> metric = if (index == 0) "use" else "cost" },
                                    modifier = Modifier.width(168.dp),
                                    groupLabel = if (effectiveMetric == "cost") "本周费用" else "本周用量",
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            if (weekDays.isEmpty()) {
                                Text("暂无有效记录", style = subheadlineStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                ElectricBarChart(
                                    bars = weekDays.mapNotNull { day ->
                                        val use = day.value!!
                                        val value = if (effectiveMetric == "cost") ElectricStats.cost(use, price) ?: return@mapNotNull null else use
                                        ElectricBar(
                                            label = monthDayLabel(day.date.toString()),
                                            value = value,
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
                            Text(weekStats.compactCoverageText(), style = footnoteStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(TimeText.range(weekRange.start.toString(), weekRange.end.toString()), style = footnoteStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (weekTotal != null && weekCost != null) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    "有效合计 ${ElectricStats.formatKwh(weekTotal)} 度 · 估算 ¥${ElectricStats.formatMoney(weekCost)}",
                                    style = footnoteStyle(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    val monthStats = ElectricStats.months(b.monthUseList)
                    val months = monthStats.records.takeLast(6)
                    if (b.monthUseList.isNotEmpty()) {
                        PrismSection(title = "近 6 个月") {
                            PrismCard(modifier = Modifier.fillMaxWidth()) {
                                ElectricBarChart(
                                    bars = months.mapNotNull { month ->
                                        val use = month.value
                                        val value = if (effectiveMetric == "cost") ElectricStats.cost(use, price) ?: return@mapNotNull null else use
                                        ElectricBar(
                                            label = TimeText.yearMonth(month.month.toString()),
                                            value = value,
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
                                if (monthStats.invalidCount > 0 || monthStats.conflictCount > 0) Text(
                                    "无效 ${monthStats.invalidCount} 条 · 冲突 ${monthStats.conflictCount} 月",
                                    style = footnoteStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    PrismGroupedList {
                        PrismRow(
                            title = "用量明细",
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

/** 用量明细：首尾包含的近 N 个自然日、有效明细合计与有效记录日均（非本月汇总）。 */
@Composable
fun UsageDetailScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    // 保留导航参数作查询重启键，但不覆盖仓库当前选择；所有表面必须解析同一当前房间。
    roomVerify: String? = null,
    // 绑定入口由调用方接线；没有接线时只给指引，不放一个点了没反应的按钮。
    onOpenBind: (() -> Unit)? = null,
    refreshKey: Long = 0L,
) {
    val electric = ServiceLocator.electricRepository
    val motion = rememberPrismMotion()
    val session by electric.sessionState.collectAsState()
    var identityVerified by remember { mutableStateOf(false) }
    var loadedIdentity by remember { mutableStateOf<String?>(null) }
    var range by rememberSaveable { mutableIntStateOf(7) } // 7 / 30 / 84
    var metric by rememberSaveable { mutableStateOf("use") }
    var showAll by rememberSaveable { mutableStateOf(false) }
    var usage by remember { mutableStateOf<ElectricUsage?>(null) }
    // 已提交结果对应的区间：只有区间匹配的完整结果才写进 usage/price，
    // 旧区间的慢响应一律丢弃（L06）。换区间时也知道「还没有这个区间的数据」。
    var loadedRange by remember { mutableIntStateOf(0) }
    var loadedWindow by remember { mutableStateOf<ElectricDateRange?>(null) }
    var currentRoom by remember { mutableStateOf<ElectricRoom?>(null) }
    // 未绑定或没有任何绑定房间：不再发用量请求，改给绑定/选择入口（L07）。
    var unbound by remember { mutableStateOf(false) }
    var price by remember { mutableStateOf<Double?>(null) }
    var updatedAt by remember { mutableLongStateOf(0L) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<UiFailure?>(null) }
    // 刷新代数：重试时 +1，让查询协程以新键重启并取消旧请求。
    var reloadTick by remember { mutableIntStateOf(0) }

    // 已有内容时刷新失败不清图表：只叠加提示；只有完全没有数据才整页错误。
    fun reportFailure(message: String, isAuth: Boolean = false) {
        error = UiFailure(message = message, isAuth = isAuth)
    }

    fun refresh() {
        if (!loading) reloadTick += 1
    }

    // L06：查询键 = 房间 + 区间 + 代数。键变化时 LaunchedEffect 取消旧协程，
    // 返回后再核对一次键，只有仍匹配当前查询的完整结果才提交。
    LaunchedEffect(roomVerify, range, reloadTick, refreshKey) {
        val rangeKey = range
        val tickKey = reloadTick
        loading = true
        error = null
        try {
            val identity = withContext(Dispatchers.IO) { electric.verifiedIdentityKey() }
            if (identity != loadedIdentity) {
                currentRoom = null
                usage = null
                price = null
                loadedRange = 0
                loadedIdentity = identity
            }
            identityVerified = identity != null
            if (!identityVerified) {
                unbound = true
                currentRoom = null
                usage = null
                price = null
                return@LaunchedEffect
            }
            // 导航参数不另建选房规则；首页选择已在仓库保存，所有表面都只解析当前主体的当前房间。
            val selected = withContext(Dispatchers.IO) { electric.resolveRoom(forceRefresh = tickKey > 0 || refreshKey != 0L) }
            if (selected == null) {
                unbound = true
                currentRoom = null
                usage = null
                price = null
                return@LaunchedEffect
            }
            unbound = false
            if (selected.roomVerify != currentRoom?.roomVerify) {
                usage = null
                price = null
                loadedRange = 0
                currentRoom = selected
            }
            // LocalDate 的 1..84 校验拒绝超限，不能按毫秒减 N 天或静默截断。
            val window = ElectricDates.recent(rangeKey)
            val loaded = electric.usageRange(selected.roomVerify, window)
            val unitPrice = try {
                ElectricStats.unitPrice(electric.balance(selected.roomVerify, forceRefresh = tickKey > 0))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            // 键校验：等待期间换了区间或点了刷新，这份结果已经过期，整份丢弃。
            if (rangeKey != range || tickKey != reloadTick) return@LaunchedEffect
            if (rangeKey != loadedRange) showAll = false
            unbound = false
            currentRoom = selected
            usage = loaded
            loadedRange = rangeKey
            loadedWindow = window
            price = unitPrice
            updatedAt = System.currentTimeMillis()
        } catch (e: CancellationException) {
            throw e
        } catch (e: AppError) {
            if (rangeKey == range && tickKey == reloadTick) {
                reportFailure("用量加载失败：${e.userFacingMessage()}", isAuth = e is AppError.AuthExpired)
            }
        } catch (e: Exception) {
            if (rangeKey == range && tickKey == reloadTick) {
                reportFailure("用量加载失败：${e.userFacingMessage()}")
            }
        } finally {
            if (rangeKey == range && tickKey == reloadTick) loading = false
        }
    }

    val hasRangeData = usage != null && loadedRange == range
    UnionScreenScaffold(
        onBack = onBack,
        modifier = modifier,
        actions = {
            PrismRefreshButton(
                refreshing = loading && hasRangeData,
                enabled = !loading,
                contentDescription = "刷新用量",
                onClick = { refresh() },
            )
        },
    ) { padding ->
        PrismRefreshContainer(
            refreshing = loading && hasRangeData,
            onRefresh = { refresh() },
            modifier = Modifier.padding(padding),
        ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // L07：明确标出这份用量属于哪间房——与首页指标、明细导航是同一间。
            if (session == SessionState.PENDING && onOpenBind != null) {
                PrismNoticeBanner(
                    title = "绑定待核实",
                    tone = PrismNoticeTone.Warning,
                    actionLabel = "只读核对",
                    onAction = onOpenBind,
                )
            }
            currentRoom?.let { room ->
                Text(
                    room.fullName.ifBlank { "当前房间" },
                    style = subheadlineStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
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
            loadedWindow?.takeIf { loadedRange == range }?.let { window ->
                Text(
                    "${TimeText.range(window.start.toString(), window.end.toString())} · ${window.dayCount} 天 · 今日未结算",
                    style = footnoteStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val phase: LifeContentPhase = when {
                loading && !hasRangeData -> LifeContentPhase.Loading
                unbound -> LifeContentPhase.Unbound
                error != null && !hasRangeData -> LifeContentPhase.Error(error?.message.orEmpty())
                usage == null -> LifeContentPhase.NoData
                else -> LifeContentPhase.Ready
            }
            AnimatedContent(
                targetState = phase,
                contentKey = { it::class },
                transitionSpec = {
                    if (motion.enabled) {
                        (fadeIn(motion.defaultEffects()) togetherWith fadeOut(motion.fastEffects()))
                            .using(SizeTransform { _, _ -> motion.defaultSpatial() })
                    } else {
                        (EnterTransition.None togetherWith ExitTransition.None).using(null)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                label = "electric-usage-state",
            ) { phaseState ->
            when (phaseState) {
                // 未绑定 / 一间房都没有：给绑定入口，不发空标识的用量请求。
                LifeContentPhase.Unbound -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    NullStatus(
                        Icons.Rounded.Bolt,
                        if (!identityVerified) "电费未绑定" else if (session == SessionState.PENDING) "绑定待核实" else "暂无绑定房间",
                        subtitle = if (!identityVerified) "请绑定房间" else ELECTRIC_USAGE_UNBOUND_SUBTITLE,
                    )
                    if (onOpenBind != null) {
                        PrismButton(onClick = onOpenBind, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Link, null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (session == SessionState.PENDING) "核对绑定" else BIND_ROOM_LABEL)
                        }
                    }
                }
                // L13：首屏或换区间（还没有该区间的数据）才铺骨架；
                // 同区间刷新保持 Ready，图表、指标切换与「展开全部」状态都不会被卸载。
                LifeContentPhase.Loading -> PrismSkeletonList(Modifier.fillMaxWidth(), rows = 4)
                is LifeContentPhase.Error -> PrismErrorState(
                    message = phaseState.message,
                    onRetry = { refresh() },
                )
                LifeContentPhase.NoData -> NullStatus(Icons.Rounded.BarChart, "暂无用量数据")
                LifeContentPhase.Ready -> {
                    val u = usage ?: return@AnimatedContent
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val effectiveMetric = if (price == null) "use" else metric
                    val stats = ElectricStats.summarize(u)
                    val validDays = stats.validRecords
                    val totalUse = stats.total
                    val avg = stats.average
                    val totalCost = ElectricStats.cost(totalUse, price)
                    val avgCost = ElectricStats.cost(avg, price)
                    val maxDay = validDays.maxByOrNull { it.value!! }

                    // C07：标题由通用横幅生成，用量失败原因与成功更新时间分两行。
                    error?.let { failure ->
                        UiFailureBanner(
                            failure = failure.copy(
                                message = listOf(failure.message, formatUpdatedAt(updatedAt))
                                    .filter { it.isNotBlank() }.joinToString("\n"),
                            ),
                            onRetry = { refresh() },
                            // 鉴权失效接到既有 onOpenBind（未接线时为空，横幅自然不给动作）；
                            // 非鉴权失败保留横幅内置重试，不再额外叠右对齐「重试」。
                            onLogin = onOpenBind,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    PrismCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = surfaceColorOf(SurfaceLevel.Card),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
                    ) {
                        PrismAnimatedText(
                            text = totalUse?.let { "有效用电 ${ElectricStats.formatKwh(it)} 度" } ?: "用电未知",
                            style = headlineStyle(),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            buildString {
                                append(avg?.let { "有效日均 ${ElectricStats.formatKwh(it)} 度" } ?: "日均未知")
                                append("\n${stats.compactCoverageText()}")
                                if (totalCost != null && avgCost != null) {
                                    append("\n估算 ¥${ElectricStats.formatMoney(totalCost)} · 日均 ¥${ElectricStats.formatMoney(avgCost)}")
                                } else if (price == null) {
                                    append("\n$NO_ELECTRIC_PRICE")
                                }
                            },
                            style = subheadlineStyle(),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (maxDay != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "最高 ${monthDayLabel(maxDay.date.toString())} · ${ElectricStats.formatKwh(maxDay.value!!)} 度",
                                style = footnoteStyle(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (updatedAt > 0) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                formatUpdatedAt(updatedAt),
                                style = footnoteStyle(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    PrismCard(modifier = Modifier.fillMaxWidth()) {
                        // S7a：固定两个短标签独占整行；ButtonGroup 试点不影响其他 PrismSegmented。
                        // 320dp / 2x 字号及按压压缩的完整标签、48dp 目标由专项契约覆盖。
                        Text(
                            if (effectiveMetric == "cost") "每日费用" else "每日用量",
                            style = headlineStyle(),
                        )
                        if (price != null) {
                            Spacer(Modifier.height(10.dp))
                            ElectricUsageMetricSelector(
                                selectedIndex = if (effectiveMetric == "cost") 1 else 0,
                                onSelect = { index -> metric = if (index == 0) "use" else "cost" },
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        ElectricBarChart(
                            bars = validDays.mapNotNull { day ->
                                val use = day.value!!
                                val value = if (effectiveMetric == "cost") ElectricStats.cost(use, price) ?: return@mapNotNull null else use
                                ElectricBar(
                                    label = monthDayLabel(day.date.toString()),
                                    value = value,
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
                            highlightIndex = validDays.lastIndex,
                        )
                    }

                    PrismSection(
                        title = "用量明细",
                        action = {
                            if (stats.records.size > 7) {
                                PrismTextButton(onClick = { showAll = !showAll }) {
                                    Text(if (showAll) "收起" else "展开全部")
                                }
                            }
                        },
                    ) {
                        val sorted = stats.records.sortedByDescending { it.date }
                        val visible = if (showAll) sorted else sorted.take(7)
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .animateContentSize(motion.defaultSpatial()),
                        ) {
                        PrismRecordTable(
                            entries = visible.map { d ->
                                val dayCost = ElectricStats.cost(d.value, price)
                                PrismRecordEntry(
                                    title = TimeText.normalize(d.date.toString()) + if (d.date == stats.today) " · 未结算" else "",
                                    detail = buildString {
                                        append(when {
                                            d.conflict -> "数值冲突"
                                            d.number == ElectricNumber.Missing -> "暂无记录"
                                            d.number == ElectricNumber.Invalid -> "解析失败"
                                            else -> "${ElectricStats.formatKwh(d.value!!)} 度"
                                        })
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
            }
            }
            Spacer(Modifier.height(12.dp))
        }
        }
    }
}
