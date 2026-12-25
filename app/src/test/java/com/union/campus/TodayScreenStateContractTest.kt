package com.union.campus

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 今天页来源状态契约：状态和用户文案必须保持可区分，避免回归成可点击的假空态。
 */
class TodayScreenStateContractTest {

    private val source by lazy {
        val relative = "src/main/java/com/union/campus/ui/screens/today/TodayScreen.kt"
        listOf(File(relative), File("app/$relative")).first { it.isFile }.readText()
    }

    @Test
    fun sourceStatesIncludeLoadingUnboundEmptyStaleAndFailed() {
        assertTrue(source.contains("enum class TodaySourceStatus { Unbound, Loading, Ready, Empty, Stale, Failed }"))
    }

    @Test
    fun unselectedShowerAreaIsEmptyInsteadOfUnbound() {
        assertTrue(source.contains("if (areaId.isBlank())"))
        assertTrue(source.contains("TodaySource(status = TodaySourceStatus.Empty)"))
        assertTrue(source.contains("emptyText = \"未选择洗浴区域\""))
        assertFalse(source.contains("unboundText = \"未连接账号或未选区域\""))
    }

    @Test
    fun loadingLifeCellsHaveNoClickTargetAndOldDataIsMarkedUpdating() {
        assertTrue(source.contains("val electricLoading = electricBalance.status == TodaySourceStatus.Loading"))
        assertTrue(source.contains("val showerLoading = showerArea.status == TodaySourceStatus.Loading"))
        assertTrue(source.contains("status = if (electricBalance.data == null) TodaySourceStatus.Loading"))
        assertTrue(source.contains("else TodaySourceStatus.Stale"))
    }

    @Test
    fun failureAndFirstLoadCopyUsesSingleHonestVocabulary() {
        assertTrue(source.contains("\"更新失败\""))
        assertTrue(source.contains("PrismLoadingBlock(label = \"正在加载待办…\")"))
        assertTrue(source.contains("\"通知尚未同步 · 点此查看\""))
        assertFalse(source.contains("failedObject"))
    }
}
