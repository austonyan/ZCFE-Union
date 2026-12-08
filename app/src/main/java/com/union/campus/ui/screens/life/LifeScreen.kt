package com.union.campus.ui.screens.life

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
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import com.union.campus.domain.ShowerArea
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.common.pageWidth
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismPageHeader
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.PrismStatus
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.rememberPrismHaptics
import com.union.campus.ui.prism.surfaceColorOf
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first

/** 生活：只放缴费类校园服务（洗浴、电费）的状态总览，含低余额告警。 */
@Composable
fun LifeScreen(
    onOpenElectric: () -> Unit,
    onOpenShower: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val electric = ServiceLocator.electricRepository
    val shower = ServiceLocator.showerRepository
    val settings = ServiceLocator.settings
    val haptics = rememberPrismHaptics()
    val messenger = LocalPrismMessenger.current
    val lowThreshold by settings.lowElectricThreshold.collectAsState(initial = ElectricLowState.DefaultThreshold)

    var balance by remember { mutableStateOf<ElectricBalance?>(null) }
    var area by remember { mutableStateOf<ShowerArea?>(null) }
    var refreshing by remember { mutableStateOf(false) }

    suspend fun load(force: Boolean): RefreshOutcome {
        val outcome = RefreshOutcome()
        // 电费与洗浴并发拉取，各自 runCatching 独立降级；结果统一回到调用线程再统计。
        val results = coroutineScope {
            listOf(
                async {
                    if (!electric.isBound()) return@async null
                    runCatching {
                        electric.rooms(force).firstOrNull()?.let {
                            balance = electric.balance(it.roomVerify, force)
                        }
                    }
                },
                async {
                    val orgArea = runCatching { settings.lastShowerOrgArea.first() }.getOrDefault("")
                    val areaId = runCatching { settings.lastShowerAreaId.first() }.getOrDefault("")
                    if (orgArea.isBlank()) return@async null
                    runCatching {
                        val list = shower.areasWithState(orgArea, forceRefresh = force)
                        area = list.firstOrNull { it.id == areaId } ?: list.firstOrNull()
                    }
                },
            ).awaitAll()
        }
        results.filterNotNull().forEach(outcome::record)
        return outcome
    }

    LaunchedEffect(Unit) { load(false) }

    fun refresh() {
        if (refreshing) return
        refreshing = true
        launchUi {
            try {
                val outcome = load(true)
                // 真实结果反馈：没有任何数据源被真正刷新 / 全成功 / 部分失败 / 全失败。
                when {
                    // 电费未绑定、洗浴没有区域：一次请求都没发出去，不能说「已刷新」。
                    outcome.attempted == 0 -> messenger.info("请先绑定账号")
                    outcome.failed == 0 -> {
                        haptics.success()
                        messenger.success("已刷新")
                    }
                    outcome.succeeded > 0 -> {
                        haptics.warning()
                        messenger.warning("部分数据未更新")
                    }
                    else -> {
                        haptics.error()
                        messenger.error("刷新失败：${outcome.firstError?.userFacingMessage() ?: "请稍后重试"}")
                    }
                }
            } finally {
                refreshing = false
            }
        }
    }

    PullToRefreshBox(
        isRefreshing = refreshing,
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
                title = "生活",
                actions = {
                    PrismRefreshButton(
                        refreshing = refreshing,
                        contentDescription = if (refreshing) "正在刷新" else "刷新",
                        onClick = { refresh() },
                    )
                },
            )

            val b = balance
            val a = area
            val low = ElectricLowState.isLow(b, lowThreshold)
            // 正常态用中性卡面 + 主色强调；低余额时整卡保留告警色。
            val electricContainer = if (low) PrismStatus.warningContainer() else surfaceColorOf(SurfaceLevel.Card)
            val electricOn = if (low) PrismStatus.onWarningContainer() else MaterialTheme.colorScheme.onSurface
            val roomName = b?.fullName?.takeIf { it.isNotBlank() } ?: "暂无电费信息"
            val days = b?.let { estimateDays(it) } ?: "—"
            val todayCost = b?.let {
                ElectricStats.cost(ElectricStats.useValue(it.todayUse), ElectricStats.unitPrice(it))
            }

            LifeServiceCard(
                title = "电费",
                location = roomName,
                value = b?.let { "${it.kwh} 度" } ?: "—",
                detail = if (b != null) {
                    buildString {
                        append("预计可用 $days 天")
                        append(" · 今日 ${b.todayUse.ifBlank { "—" }} 度")
                        if (todayCost != null) append(" · 约 ¥${ElectricStats.formatMoney(todayCost)}")
                        if (b.price.isNotBlank()) append(" · 单价 ${b.price} 元/度")
                    }
                } else {
                    "查看绑定状态"
                },
                icon = Icons.Rounded.Bolt,
                status = if (low) "剩余电量偏低 · 及时充值" else null,
                statusIcon = Icons.Rounded.WarningAmber,
                onClick = onOpenElectric,
                container = electricContainer,
                onContainer = electricOn,
                modifier = Modifier.fillMaxWidth(),
            )

            val queueing = a != null && a.queueNum > 0
            LifeServiceCard(
                title = "洗浴",
                location = a?.name ?: "暂无洗浴信息",
                value = a?.let { "${it.idleNum} 个空闲" } ?: "—",
                detail = if (a != null) {
                    "共 ${a.totalNum} 个位置 · 排队 ${a.queueNum} 人"
                } else {
                    "查看账号与区域"
                },
                icon = Icons.Rounded.WaterDrop,
                status = if (queueing) "有人排队 · 查看排队状态" else null,
                statusIcon = Icons.Rounded.Schedule,
                onClick = onOpenShower,
                container = surfaceColorOf(SurfaceLevel.Card),
                onContainer = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(PrismSpace.Bottom))
        }
    }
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

/** 预计可用天数：余额 ÷ 近 7 日日均（估算）。 */
fun estimateDays(balance: ElectricBalance): String {
    val kwh = balance.kwh.toDoubleOrNull() ?: return "—"
    val uses = balance.weekUseList.takeLast(7).mapNotNull { it.use.toDoubleOrNull() }
    if (uses.isEmpty()) {
        val today = balance.todayUse.toDoubleOrNull() ?: return "—"
        return if (today > 0) "%.0f".format(kwh / today) else "—"
    }
    val avg = uses.average()
    return if (avg > 0) "%.0f".format(kwh / avg) else "—"
}
