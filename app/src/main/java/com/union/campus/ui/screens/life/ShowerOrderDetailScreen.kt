package com.union.campus.ui.screens.life

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ReceiptText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.ShowerOrderDetail
import com.union.campus.ui.common.StateContent
import com.union.campus.ui.common.UiState
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.runListUi
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.LocalPrismBottomInset
import com.union.campus.ui.prism.SkeletonPage
import com.union.campus.ui.prism.SkeletonRow

/** 先判断字段是否存在，再走钱包金额格式化，避免缺失值被格式化为占位符。 */
internal fun ShowerOrderDetail.displayRows(): List<Pair<String, String>> = buildList {
    fun field(label: String, value: String, money: Boolean = false) {
        if (value.isNotBlank()) add(label to if (money) formatLifeMoney(value) else value)
    }
    field("订单号", orderSn)
    field("订单明细编号", orderItemId)
    field("订单状态", orderState)
    field("订单金额", orderAmount, money = true)
    field("现金金额", cashAmount, money = true)
    field("优惠券金额", couponAmount, money = true)
    field("退款金额", refundAmount, money = true)
    field("退款状态", refundState)
    field("设备名称", deviceName)
    field("设备类型", deviceType)
    field("开始时间", startTime)
    field("结束时间", endTime)
    field("使用时长", durationText)
}

@Composable
fun ShowerOrderDetailScreen(
    orderItemId: String,
    orderSn: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shower = ServiceLocator.showerRepository
    var retry by remember { mutableIntStateOf(0) }
    var state by remember(orderItemId, orderSn) {
        mutableStateOf<UiState<List<Pair<String, String>>>>(UiState.Loading)
    }
    LaunchedEffect(orderItemId, orderSn, retry) {
        state = UiState.Loading
        state = runListUi { shower.orderDetail(orderItemId, orderSn)?.displayRows().orEmpty() }
    }

    UnionScreenScaffold(onBack = onBack, modifier = modifier) { padding ->
        StateContent(
            state = state,
            modifier = Modifier.padding(padding).padding(horizontal = PrismSpace.Page),
            emptyIcon = Lucide.ReceiptText,
            emptyTitle = "暂无订单详情",
            onRetry = { retry++ },
            loadingContent = { ShowerOrderDetailSkeleton() },
        ) { rows ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = PrismSpace.Bottom + LocalPrismBottomInset.current)) {
                PrismGroupedList {
                    rows.forEach { (label, value) ->
                        PrismRow(title = label, subtitle = value, subtitleMaxLines = Int.MAX_VALUE)
                    }
                }
            }
        }
    }
}

/**
 * 订单详情加载骨架：贴合 PrismGroupedList 的字段行排版（标签 + 值两行）。
 * 横向边距由 [StateContent] 的页面 padding 提供，故这里传 0，避免双层叠加。
 */
@Composable
private fun ShowerOrderDetailSkeleton() {
    SkeletonPage(horizontalPadding = 0.dp, topPadding = 8.dp) {
        repeat(6) {
            SkeletonRow(leading = false, lines = 2)
        }
    }
}
