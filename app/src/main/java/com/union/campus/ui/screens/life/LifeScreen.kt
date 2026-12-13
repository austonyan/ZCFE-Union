package com.union.campus.ui.screens.life

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.union.campus.core.userFacingMessage
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.ElectricBalance
import com.union.campus.domain.ElectricLowState
import com.union.campus.domain.ElectricStats
import com.union.campus.domain.ElectricNumbers
import com.union.campus.domain.ElectricNumber
import com.union.campus.domain.ShowerArea
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.common.pageWidth
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismPageHeader
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismRefreshContainer
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.PrismStatus
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.surfaceColorOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** 电费：已绑定但没有可用房间。卡片与刷新提示共用一句，两处不能各说各话。 */
private const val ELECTRIC_NO_ROOM = "没有可用的电费房间，请检查房间绑定"

/** 洗浴：已连接但没有可用区域。 */
private const val SHOWER_NO_AREA = "没有可用的洗浴区域，请检查区域设置"

/**
 * 生活：只放缴费类校园服务（洗浴、电费）的状态总览，含低余额告警。
 *
 * 电费与洗浴各自持有独立状态：等待、成功、未绑定、已绑定但失败互不牵连，
 * 一个来源出错不会把另一个来源也说成「暂无信息」。
 */
@Composable
fun LifeScreen(
    onOpenElectric: () -> Unit,
    onOpenShower: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val electric = ServiceLocator.electricRepository
    val shower = ServiceLocator.showerRepository
    val settings = ServiceLocator.settings
    val messenger = LocalPrismMessenger.current
    val lowThreshold by settings.lowElectricThreshold.collectAsState(initial = ElectricLowState.DefaultThreshold)

    var electricState by remember { mutableStateOf<SourceState<ElectricBalance>>(SourceState.Loading) }
    var loadedElectricIdentity by remember { mutableStateOf<String?>(null) }
    var showerState by remember { mutableStateOf<SourceState<ShowerArea>>(SourceState.Loading) }
    var refreshing by remember { mutableStateOf(false) }
    val initialLoading = electricState is SourceState.Loading || showerState is SourceState.Loading

    /** 电费：未绑定给绑定引导；已绑定失败时保留上一次成功的数据，只在没有数据时落到失败态。 */
    suspend fun loadElectric(force: Boolean): Result<*>? {
        val identity = withContext(Dispatchers.IO) { electric.verifiedIdentityKey() }
        if (identity != loadedElectricIdentity) {
            electricState = SourceState.Loading
            loadedElectricIdentity = identity
        }
        // 凭证读取要解密文件，放 IO 上做，不在组合/主线程路径里读盘。
        val bound = runCatching { withContext(Dispatchers.IO) { electric.isBound() } }
        // 凭证本身读不出来是失败，不能当成「未绑定」去推绑定引导。
        if (bound.isFailure) {
            electricState = SourceState.Failed("账号状态加载失败：${bound.exceptionOrNull()?.userFacingMessage() ?: "请稍后重试"}")
            return bound
        }
        if (bound.getOrNull() != true) {
            electricState = SourceState.Unbound
            return null
        }
        var previous = (electricState as? SourceState.Ready)?.data
        val cachedRoom = withContext(Dispatchers.IO) { electric.cachedRoom() }
        if (previous?.roomVerify != cachedRoom?.roomVerify) {
            previous = null
            electricState = SourceState.Loading
        }
        val result = runCatching {
            val room = electric.resolveRoom(force) ?: return@runCatching null
            if (previous?.roomVerify != room.roomVerify) {
                previous = null
                electricState = SourceState.Loading
            }
            electric.balance(room.roomVerify, force) ?: ElectricBalance(
                room.roomVerify, room.fullName, "", "", "", fetchedAt = 0L,
            )
        }
        electricState = result.fold(
            onSuccess = { balance ->
                if (balance != null) {
                    SourceState.Ready(balance)
                } else {
                    SourceState.Failed(ELECTRIC_NO_ROOM)
                }
            },
            onFailure = { error ->
                // 刷新失败继续显示已有数据，失败原因交给统一提示。
                previous?.let { SourceState.Ready(it) } ?: SourceState.Failed(error.userFacingMessage())
            },
        )
        // 卡片已经落到失败态时，刷新结论也要算失败，否则会一边说「读取失败」一边说「已刷新」。
        if (result.isSuccess && result.getOrNull() == null) {
            return Result.failure<Any?>(IllegalStateException(ELECTRIC_NO_ROOM))
        }
        return result
    }

    /** 洗浴：未连接账号或没有区域给引导；失败同样保留已有数据。 */
    suspend fun loadShower(force: Boolean): Result<*>? {
        val orgArea = runCatching { settings.lastShowerOrgArea.first() }.getOrDefault("")
        val areaId = runCatching { settings.lastShowerAreaId.first() }.getOrDefault("")
        val bound = runCatching { withContext(Dispatchers.IO) { shower.isBound() } }
        if (bound.isFailure) {
            showerState = SourceState.Failed("账号状态加载失败：${bound.exceptionOrNull()?.userFacingMessage() ?: "请稍后重试"}")
            return bound
        }
        if (bound.getOrNull() != true || orgArea.isBlank()) {
            showerState = SourceState.Unbound
            return null
        }
        val previous = (showerState as? SourceState.Ready)?.data
        val result = runCatching {
            val list = shower.areasWithState(orgArea, forceRefresh = force)
            list.firstOrNull { it.id == areaId } ?: list.firstOrNull()
        }
        showerState = result.fold(
            onSuccess = { area ->
                if (area != null) {
                    SourceState.Ready(area)
                } else {
                    SourceState.Failed(SHOWER_NO_AREA)
                }
            },
            onFailure = { error ->
                previous?.let { SourceState.Ready(it) } ?: SourceState.Failed(error.userFacingMessage())
            },
        )
        // 同电费：卡片已是失败态时，刷新结论不能报「已刷新」。
        if (result.isSuccess && result.getOrNull() == null) {
            return Result.failure<Any?>(IllegalStateException(SHOWER_NO_AREA))
        }
        return result
    }

    suspend fun load(force: Boolean): RefreshOutcome {
        val outcome = RefreshOutcome()
        // 电费与洗浴并发拉取，各自 runCatching 独立降级；结果统一回到调用线程再统计。
        val results = coroutineScope {
            listOf(
                async { loadElectric(force) },
                async { loadShower(force) },
            ).awaitAll()
        }
        results.filterNotNull().forEach(outcome::record)
        return outcome
    }

    LaunchedEffect(Unit) { load(false) }

    fun refresh() {
        if (refreshing || initialLoading) return
        refreshing = true
        launchUi {
            try {
                val outcome = load(true)
                // 真实结果反馈：没有任何数据源被真正刷新 / 全成功 / 部分失败 / 全失败。
                when {
                    // 电费未绑定、洗浴未连接：一次请求都没发出去，不能说「已刷新」。
                    outcome.attempted == 0 -> messenger.info("没有可刷新的数据源，先绑定账号")
                    outcome.failed == 0 -> {
                        messenger.success("已刷新")
                    }
                    outcome.succeeded > 0 -> {
                        messenger.warning("部分数据未更新")
                    }
                    else -> {
                        messenger.error("刷新失败：${outcome.firstError?.userFacingMessage() ?: "请稍后重试"}")
                    }
                }
            } finally {
                refreshing = false
            }
        }
    }

    PrismRefreshContainer(
        refreshing = refreshing,
        onRefresh = { refresh() },
        modifier = modifier.fillMaxSize(),
    ) {
        Column(
            Modifier
                .pageWidth()
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = PrismSpace.Page, end = PrismSpace.Page, top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
        ) {
            PrismPageHeader(
                // 与今天、我的同一套页头结构：大标题 + 一行稳定说明 + 右侧动作。
                subtitle = "剩余电量与洗浴状态",
                actions = {
                    PrismRefreshButton(
                        // 与下拉容器共用状态，下拉指示器与顶栏旋转同步显示同一份进度。
                        refreshing = refreshing,
                        enabled = !refreshing && !initialLoading,
                        contentDescription = "刷新生活",
                        onClick = { refresh() },
                    )
                },
            )

            ElectricServiceCard(
                state = electricState,
                lowThreshold = lowThreshold,
                onOpen = onOpenElectric,
                onRetry = { refresh() },
            )

            ShowerServiceCard(
                state = showerState,
                onOpen = onOpenShower,
                onRetry = { refresh() },
            )

            Spacer(Modifier.height(PrismSpace.Bottom))
        }
    }
}

/** 电费卡：等待占位 / 未绑定引导 / 失败重试 / 正常读数四态互斥。 */
@Composable
private fun ElectricServiceCard(
    state: SourceState<ElectricBalance>,
    lowThreshold: Int,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
) {
    val motion = rememberPrismMotion()
    AnimatedContent(
        targetState = state,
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
        label = "electric-service-state",
    ) { cardState ->
    when (cardState) {
        SourceState.Loading -> LifeServiceCard(
            title = "电费",
            location = "",
            value = "—",
            detail = "",
            icon = Icons.Rounded.Bolt,
            loading = true,
            onClick = null,
        )

        SourceState.Unbound -> LifeServiceCard(
            title = "电费",
            location = "未绑定房间",
            value = "—",
            detail = ELECTRIC_UNBOUND_SUBTITLE,
            icon = Icons.Rounded.Bolt,
            onClick = onOpen,
        )

        is SourceState.Failed -> LifeServiceCard(
            title = "电费",
            location = "剩余电量加载失败",
            value = "—",
            detail = cardState.message,
            icon = Icons.Rounded.Bolt,
            // 失败也可能来自账号状态加载，此时无法断言已绑定。
            status = "可重试，或检查网络与账号状态",
            statusIcon = Icons.Rounded.ErrorOutline,
            statusAction = { PrismTextButton(onClick = onRetry) { Text("重试") } },
            onClick = null,
        )

        is SourceState.Ready -> {
            val b = cardState.data
            val state = ElectricLowState.of(b, lowThreshold)
            val low = state == ElectricLowState.State.LOW
            // 正常态用中性卡面 + 主色强调；低余额时整卡保留告警色。
            val container = if (low) PrismStatus.warningContainer() else surfaceColorOf(SurfaceLevel.Card)
            val onContainer = if (low) PrismStatus.onWarningContainer() else MaterialTheme.colorScheme.onSurface
            val roomName = b.fullName.takeIf { it.isNotBlank() } ?: "当前房间"
            val days = estimateDays(b)
            val todayCost = ElectricStats.cost(ElectricStats.useValue(b.todayUse), ElectricStats.unitPrice(b))
            LifeServiceCard(
                title = "电费",
                location = roomName,
                value = formatElectricKwh(b.kwh),
                detail = buildString {
                    if (days != "—") append("预计可用 $days 天（近7个完整日） · ")
                    append("今日 ${formatElectricKwh(b.todayUse)}")
                    append("（未结算）")
                    if (todayCost != null) append(" · 按当前单价估算 ¥${ElectricStats.formatMoney(todayCost)}")
                    if (ElectricStats.unitPrice(b) != null) append(" · 单价 ${formatElectricUnitPrice(b.price)}")
                },
                icon = Icons.Rounded.Bolt,
                status = when (state) {
                    ElectricLowState.State.LOW -> "剩余电量低于 $lowThreshold 度"
                    ElectricLowState.State.NORMAL -> null
                    ElectricLowState.State.UNKNOWN -> if (ElectricNumbers.parse(b.kwh) == ElectricNumber.Invalid) "余额解析失败，状态未知" else "余额待同步，状态未知"
                },
                statusIcon = Icons.Rounded.WarningAmber,
                onClick = onOpen,
                container = container,
                onContainer = onContainer,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
}

/** 洗浴卡：等待占位 / 未连接引导 / 失败重试 / 正常读数四态互斥。 */
@Composable
private fun ShowerServiceCard(
    state: SourceState<ShowerArea>,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
) {
    val motion = rememberPrismMotion()
    AnimatedContent(
        targetState = state,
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
        label = "shower-service-state",
    ) { cardState ->
    when (cardState) {
        SourceState.Loading -> LifeServiceCard(
            title = "洗浴",
            location = "",
            value = "—",
            detail = "",
            icon = Icons.Rounded.WaterDrop,
            loading = true,
            onClick = null,
        )

        SourceState.Unbound -> LifeServiceCard(
            title = "洗浴",
            // 账号已连接但没有选区域也落到这一态：不能断言「未连接账号」。
            location = "未连接账号或未选区域",
            value = "—",
            detail = "登录洗浴账号并选择区域后查看空闲设备与排队",
            icon = Icons.Rounded.WaterDrop,
            onClick = onOpen,
        )

        is SourceState.Failed -> LifeServiceCard(
            title = "洗浴",
            location = "空闲设备读取失败",
            value = "—",
            detail = cardState.message,
            icon = Icons.Rounded.WaterDrop,
            status = "可重试，或检查网络与账号状态",
            statusIcon = Icons.Rounded.ErrorOutline,
            statusAction = { PrismTextButton(onClick = onRetry) { Text("重试") } },
            onClick = null,
        )

        is SourceState.Ready -> {
            val a = cardState.data
            val queueing = a.queueNum > 0
            LifeServiceCard(
                title = "洗浴",
                location = a.name,
                value = "${a.idleNum} 个空闲",
                detail = "共 ${a.totalNum} 个位置 · 排队 ${a.queueNum} 人",
                icon = Icons.Rounded.WaterDrop,
                status = if (queueing) "有人排队 · 查看排队状态" else null,
                statusIcon = Icons.Rounded.Schedule,
                onClick = onOpen,
                container = surfaceColorOf(SurfaceLevel.Card),
                onContainer = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
}

/** 单个数据源的首屏状态：等待 / 未绑定 / 已绑定但失败 / 有数据。 */
private sealed interface SourceState<out T> {
    data object Loading : SourceState<Nothing>
    data object Unbound : SourceState<Nothing>
    data class Failed(val message: String) : SourceState<Nothing>
    data class Ready<T>(val data: T) : SourceState<T>
}

/** 刷新结果统计：attempted（真正发起请求的分支数）、成功数、失败数、首个错误。 */
private class RefreshOutcome {
    /** 只有真正发起了请求的分支才计入；全部未绑定/无区域时保持 0，用于区分「请先绑定账号」。 */
    var attempted = 0
        private set
    var succeeded = 0
        private set
    var failed = 0
        private set
    var firstError: Throwable? = null
        private set

    fun record(result: Result<*>) {
        attempted++
        val error = result.exceptionOrNull()
        if (error == null) {
            succeeded++
        } else {
            failed++
            if (firstError == null) firstError = error
        }
    }
}

/** 与首页同一预测门槛：截至昨日的七个完整自然日，不兜底本周或今日值。 */
fun estimateDays(balance: ElectricBalance): String {
    return ElectricStats.prediction(balance)?.availableDays?.let { "%.0f".format(it) } ?: "—"
}
