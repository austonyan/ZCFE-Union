package com.union.campus

import com.union.campus.data.repo.ShowerRecordsPage
import com.union.campus.data.repo.collectRecentOrders
import com.union.campus.data.repo.recentOrderPageBudget
import com.union.campus.domain.ShowerOrder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 消费明细分页：服务端每页固定约 10 条，页数预算应按 limit 动态放宽，
 * 不再被固定 5 页（约 50 条）冒充全量；同时保留 ifLast 提前结束与钱包 limit=10 的旧行为。
 */
class ShowerRecentOrdersTest {

    private fun order(i: Int): ShowerOrder = ShowerOrder(
        orderSn = "o$i",
        deviceName = "dev",
        durationText = "",
        amount = "0",
        time = "%010d".format(i),
        orderItemId = "$i",
    )

    @Test
    fun pageBudgetGrowsWithLimitAndKeepsHardCap() {
        assertEquals(12, recentOrderPageBudget(limit = 100, maxPages = 0)) // ceil(100/10)=10 + 2 缓冲
        assertEquals(3, recentOrderPageBudget(limit = 10, maxPages = 0)) // ceil(10/10)=1 + 2 缓冲
        assertEquals(50, recentOrderPageBudget(limit = 10000, maxPages = 0)) // 硬上限 50
        assertEquals(7, recentOrderPageBudget(limit = 100, maxPages = 7)) // 显式 maxPages 优先
    }

    @Test
    fun collectsMoreThanFiftyWhenServerReturnsTenPerPage() = runBlocking {
        val requests = mutableListOf<Int>()
        val result = collectRecentOrders(limit = 100, maxPages = 0) { page ->
            requests += page
            ShowerRecordsPage((0 until 10).map { order(page * 10 + it) }, isLast = false)
        }
        // 旧实现 maxPages=5 → 最多 50 条；现在应能取满 100 条。
        assertEquals(100, result.size)
        assertEquals((0 until 10).toList(), requests)
    }

    @Test
    fun stopsEarlyWhenIfLastReached() = runBlocking {
        val requests = mutableListOf<Int>()
        val result = collectRecentOrders(limit = 100, maxPages = 0) { page ->
            requests += page
            if (page == 0) {
                ShowerRecordsPage((0 until 10).map { order(it) }, isLast = false)
            } else {
                ShowerRecordsPage((100 until 103).map { order(it) }, isLast = true)
            }
        }
        assertEquals(listOf(0, 1), requests)
        assertEquals(13, result.size)
    }

    @Test
    fun walletLimitTenFetchesOnlyFirstPage() = runBlocking {
        val requests = mutableListOf<Int>()
        val result = collectRecentOrders(limit = 10, maxPages = 0) { page ->
            requests += page
            ShowerRecordsPage((0 until 10).map { order(page * 10 + it) }, isLast = false)
        }
        // 钱包 limit=10 行为不变：第一页满 10 条即停，不再翻页。
        assertEquals(listOf(0), requests)
        assertEquals(10, result.size)
        assertTrue(result.isNotEmpty())
    }
}
