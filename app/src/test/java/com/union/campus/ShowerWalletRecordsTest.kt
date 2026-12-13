package com.union.campus

import com.union.campus.core.AppError
import com.union.campus.data.repo.dedupeKey
import com.union.campus.data.repo.parseShowerBalanceLogPage
import com.union.campus.data.repo.parseShowerOrderDetail
import com.union.campus.data.repo.parseShowerOrdersPage
import com.union.campus.domain.ShowerBalanceLog
import com.union.campus.domain.ShowerOrder
import com.union.campus.ui.common.UiState
import com.union.campus.ui.common.dataOrNull
import com.union.campus.ui.screens.life.ShowerRecordPager
import com.union.campus.ui.screens.life.displayRows
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 合成的 data.data。apidoc.md 第 133、139 行只有请求，响应借用 native-api.md §9.3、9.4 的钱包与消费字段。 */
class ShowerWalletRecordsTest {
    private fun fixture(name: String) = Json.parseToJsonElement(
        requireNotNull(javaClass.getResource("/fixtures/shower_${name}_synthetic.json")).readText(),
    )

    @Test
    fun balanceLogKeepsOriginalAmountsTypesAndOnlyTheNamedList() {
        val page = parseShowerBalanceLogPage(fixture("balance_log"))
        assertEquals(false, page.isLast)
        assertEquals(
            listOf(
                ShowerBalanceLog("log-a", "Z-42", "-1.20", "30.05", "2026.11.09 21:05"),
                ShowerBalanceLog("log-b", "17", "0", "29.00元", "2026.10.22 23:30"),
            ),
            page.items,
        )
    }

    @Test
    fun retryKeepsRecordsAndPageThenStopsOnFinalPage() = runBlocking {
        val pager = ShowerRecordPager(ShowerBalanceLog::logId)
        val requests = mutableListOf<Int>()
        pager.loadNext { page ->
            requests += page
            parseShowerBalanceLogPage(fixture("balance_log"))
        }
        val loaded = pager.state
        pager.loadNext { page ->
            requests += page
            throw AppError.Network()
        }
        assertEquals(loaded, pager.state)
        assertFalse(pager.moreError.isNullOrBlank())
        assertFalse(pager.loading)
        assertFalse(pager.isLast)
        pager.loadNext { page ->
            requests += page
            parseShowerBalanceLogPage(Json.parseToJsonElement(
                """{"data":{"list":[{"log_id":"log-b","amount":0},{"log_id":"log-c","amount":"2"}]},"ifLast":"1"}""",
            ))
        }
        assertNull(pager.moreError)
        assertTrue(pager.isLast)
        pager.loadNext { page ->
            requests += page
            parseShowerBalanceLogPage(null)
        }
        assertEquals(listOf(0, 1, 1), requests)
        assertEquals(listOf("log-a", "log-b", "log-c"), pager.state.dataOrNull()?.map { it.logId })
    }

    @Test
    fun missingFlagProbesUntilEmptyOrRepeatedPageWithoutMergingEqualAnonymousRows() = runBlocking {
        val page = parseShowerBalanceLogPage(Json.parseToJsonElement("""[{"amount":2},{"amount":2}]"""))
        assertNull(page.isLast)
        for (end in listOf(page, parseShowerBalanceLogPage(Json.parseToJsonElement("""{"list":[],"ifLast":0}""")))) {
            val pager = ShowerRecordPager(ShowerBalanceLog::logId)
            pager.loadNext { page }
            assertFalse(pager.isLast)
            pager.loadNext { end }
            assertTrue(pager.isLast)
            assertEquals(2, pager.state.dataOrNull()?.size)
        }
    }

    @Test
    fun firstPageFailureCanRetryAndUnrelatedArraysDoNotCreateRecords() = runBlocking {
        val pager = ShowerRecordPager(ShowerBalanceLog::logId)
        pager.loadNext { throw AppError.AuthExpired(AppError.Module.SHOWER) }
        assertTrue((pager.state as UiState.Failed).isAuth)
        pager.loadNext { page ->
            assertEquals(0, page)
            parseShowerBalanceLogPage(Json.parseToJsonElement("""{"unknown":[{"amount":99}]}"""))
        }
        assertTrue(pager.state is UiState.Empty)
        assertTrue(pager.isLast)
    }

    @Test
    fun distinctOrderItemsCanOpenTheRightDetailEvenForIdZero() = runBlocking {
        val page = parseShowerOrdersPage(Json.parseToJsonElement(
            """{"consumptionList":[
                {"order_sn":"sample","order_item_id":0},
                {"order_sn":"sample","order_item_id":"001"},
                {"id":2,"order_item_id":7}
            ]}""",
        ))
        val pager = ShowerRecordPager(ShowerOrder::dedupeKey)
        pager.loadNext { page }
        assertEquals(
            listOf("sample" to "0", "sample" to "001", "" to "7"),
            pager.state.dataOrNull()?.map { it.orderSn to it.orderItemId },
        )
    }

    @Test
    fun detailUsesWalletFormattingAndPreservesUnknownStatusCodes() {
        val detail = requireNotNull(parseShowerOrderDetail(fixture("order_detail")))
        assertEquals("1.20", detail.cashAmount)
        assertEquals(
            mapOf(
                "订单号" to "example-order", "订单明细编号" to "0", "订单状态" to "S-91",
                "订单金额" to "¥2.00", "现金金额" to "¥1.20", "优惠券金额" to "¥0.80",
                "退款金额" to "¥0.00", "退款状态" to "0", "设备名称" to "示例设备", "设备类型" to "faucet",
                "开始时间" to "2026.11.09 21:05", "结束时间" to "2026.11.09 21:07", "使用时长" to "2分0秒",
            ),
            detail.displayRows().toMap(),
        )
    }

    @Test
    fun missingBlankAndStructuredFieldsNeverBecomePlaceholders() {
        val detail = requireNotNull(parseShowerOrderDetail(Json.parseToJsonElement(
            """{"data":{"orderDetail":{
              "order_state":"  ", "order_sn":null, "order_item_id":"null", "device_name":{},
              "cash_amount":"2.00元", "order_amount":"", "refund_state":[], "start_time":0, "other":123
            }}}""",
        )))
        assertEquals(listOf("现金金额" to "2.00元"), detail.displayRows())
        assertTrue(parseShowerOrderDetail(Json.parseToJsonElement("{}"))?.displayRows().isNullOrEmpty())
        assertNull(parseShowerOrderDetail(null))
    }
}
