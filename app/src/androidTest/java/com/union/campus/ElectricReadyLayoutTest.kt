package com.union.campus

import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.union.campus.data.store.CredentialStore
import com.union.campus.data.remote.electric.ElectricVerifiedIdentity
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.ElectricBalance
import com.union.campus.domain.ElectricDayUse
import com.union.campus.domain.ElectricMonthUse
import com.union.campus.domain.ElectricRoom
import com.union.campus.ui.screens.life.ElectricScreen
import com.union.campus.ui.theme.UnionTheme
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.builtins.ListSerializer
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.compose.ui.unit.dp

/**
 * 电费 ready 态回归：各区块必须竖向顺排。
 *
 * 背景：页面状态切换用的 AnimatedContent，其内容层是层叠容器而不是 Column，
 * 一旦把「多张卡片」直接放进 when 分支，所有卡片会叠在同一位置。
 * 这里用构造缓存喂出一整页数据，逐对比较上下相邻区块的边界，防止再退化。
 */
@RunWith(AndroidJUnit4::class)
class ElectricReadyLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val account = "layout-fixture"
    private val generation = "layout-fixture-generation"
    private val contextKey = "$account.$generation.7268.JBSWaterElecService"
    private val roomVerify = "rv-temp-1"

    @Test
    fun electricReadySectionsStackWithoutOverlap() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        ServiceLocator.init(ctx)
        val original: CredentialStore.Credentials = ServiceLocator.credentials.load()
        ServiceLocator.credentials.save(original.copy(
            jwStudentNo = account,
            electricAccount = account,
            electricSelectedRoom = roomVerify,
            electricIdentity = ElectricVerifiedIdentity(
                account, ElectricVerifiedIdentity.SOURCE, 1L, ElectricVerifiedIdentity.RULE_VERSION, generation,
            ),
            electricPendingBindings = emptyList(),
        ))
        ServiceLocator.entities.write(
            "electric.rooms.$contextKey",
            ListSerializer(ElectricRoom.serializer()),
            listOf(ElectricRoom(roomVerify, "惠济校区_11#宿舍_3层_11330房间")),
        )
        val days = listOf("11-26", "11-27", "11-28", "11-29", "11-30", "12-01", "12-02")
            .mapIndexed { i, d -> ElectricDayUse(d, "${3 + i * 2}") }
        val months = listOf("2026-07", "2026-08", "2026-09", "2026-10", "2026-11", "2026-12")
            .mapIndexed { i, m -> ElectricMonthUse(m, "${120 + i * 40}") }
        ServiceLocator.entities.write(
            "electric.balance.$contextKey.$roomVerify",
            ElectricBalance.serializer(),
            ElectricBalance(
                roomVerify = roomVerify,
                fullName = "惠济校区_11#宿舍_3层_11330房间",
                kwh = "138.1",
                price = "0.6",
                todayUse = "4.2",
                weekUseList = days,
                monthUseList = months,
                lineStatus = "第一路 一般送电",
                deviceName = "一号表",
                fetchedAt = System.currentTimeMillis(),
            ),
        )
        runBlocking { ServiceLocator.settings.setLastElectricRoom(roomVerify) }
        // 冷启动先解析可信主体；测试只喂该身份代数的离线缓存。
        ServiceLocator.electricRepository.restore()

        try {
            composeRule.setContent {
                UnionTheme { ElectricScreen(onBack = {}, onOpenUsage = {}) }
            }
            composeRule.waitUntil(8_000) {
                composeRule.onAllNodesWithText("线路状态").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.waitForIdle()

            val order = listOf(
                "剩余电量", "费用估算", "用量趋势", "近 6 个月",
                "查看每日用量与费用估算", "线路状态",
            )
            val measured = order.map { title ->
                title to composeRule.onNodeWithText(title).getUnclippedBoundsInRoot()
            }
            val report = measured.joinToString("\n") { (t, b) -> "$t top=${b.top} bottom=${b.bottom}" }

            measured.drop(1).forEachIndexed { i, (title, b) ->
                val above = measured[i]
                assertTrue(
                    "$title 应排在 ${above.first} 下方，实际与它重叠：\n$report",
                    b.top >= above.second.bottom - 1.dp,
                )
            }
        } finally {
            ServiceLocator.credentials.save(original)
            ServiceLocator.entities.remove("electric.rooms.$contextKey")
            ServiceLocator.entities.remove("electric.balance.$contextKey.$roomVerify")
        }
    }
}
