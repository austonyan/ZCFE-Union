package com.union.campus

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 审计 L08 回归契约：取消空闲教室查询后，不再把返回/失败结果写入任何日期键位。
 *
 * 查询循环位于 Compose LaunchedEffect；这里锁定「启动时捕获 queryDate 快照 +
 * CancellationException 先于通用 catch 重新抛出且不落 failures」的修复。
 */
class FreeClassroomCancelContractTest {

    @Test
    fun queryCapturesDateSnapshotAndUsesItForPendingResultsAndFailures() {
        val source = source("ui/screens/life/FreeClassroomsScreen.kt")
        val effect = source.substringAfter("LaunchedEffect(dateIso, buildingId, buildings, roomReloadTick) {")
            .substringBefore("// 手动刷新的转圈在楼栋列表与教室结果都结束后收起")

        assertTrue("查询启动时捕获日期快照", effect.contains("val queryDate = dateIso"))
        assertTrue(
            "pending 判定必须使用启动日期快照",
            effect.contains("(it.dm to queryDate) !in results && (it.dm to queryDate) !in failures"),
        )
        assertTrue("成功结果写回启动日期键位", effect.contains("results[building.dm to queryDate] = jw.freeClassrooms(queryDate, building.dm)"))
        assertTrue("成功时清理启动日期键位的失败记录", effect.contains("failures.remove(building.dm to queryDate)"))
        assertTrue(
            "AppError/Exception 失败也写回启动日期键位",
            effect.contains("failures[building.dm to queryDate] = e.userMessage") &&
                effect.contains("failures[building.dm to queryDate] = \"教室查询失败：\${e.userFacingMessage()}\""),
        )
        assertFalse("查询循环不得再读取可变的 dateIso 回填结果", effect.contains("results[building.dm to dateIso]"))
        assertFalse("查询循环不得再把失败写到可变 dateIso", effect.contains("failures[building.dm to dateIso]"))
    }

    @Test
    fun cancellationIsRethrownBeforeGenericCatchesAndNeverWritesFailure() {
        val source = source("ui/screens/life/FreeClassroomsScreen.kt")
        val effect = source.substringAfter("LaunchedEffect(dateIso, buildingId, buildings, roomReloadTick) {")
            .substringBefore("// 手动刷新的转圈在楼栋列表与教室结果都结束后收起")

        val tryIndex = effect.indexOf("try {")
        val cancelCatch = effect.indexOf("catch (e: CancellationException)")
        val appErrorCatch = effect.indexOf("catch (e: AppError)")
        val genericCatch = effect.indexOf("catch (e: Exception)")
        assertTrue(
            "CancellationException 必须排在通用 catch 之前",
            tryIndex >= 0 && cancelCatch > tryIndex && cancelCatch < appErrorCatch && appErrorCatch < genericCatch,
        )
        val cancelBlock = effect.substring(cancelCatch, appErrorCatch)
        assertTrue("取消分支重新抛出，不吞成普通失败", cancelBlock.contains("throw e"))
        assertFalse("取消分支不得写 failures", cancelBlock.contains("failures["))
    }

    @Test
    fun emptyBuildingsDoNotLeaveLoadingStuckAndRetryOnlyTouchesCurrentDate() {
        val source = source("ui/screens/life/FreeClassroomsScreen.kt")
        val effect = source.substringAfter("LaunchedEffect(dateIso, buildingId, buildings, roomReloadTick) {")
            .substringBefore("// 手动刷新的转圈在楼栋列表与教室结果都结束后收起")
        val retry = source.substringAfter("val retryFailed: () -> Unit = {")
            .substringBefore("/** 手动刷新")

        assertTrue(
            "楼栋列表为空（如刷新失败）时必须收起 loading，避免卡死",
            effect.contains("if (buildings.isEmpty()) {\n            // 楼栋列表在查询途中被清空（如刷新失败）时，别让 loading 卡在 true。\n            loading = false\n            return@LaunchedEffect"),
        )
        assertTrue(
            "重试失败只清理当前日期的失败缓存",
            retry.contains("failures.keys.toList().filter { it.second == dateIso }.forEach { failures.remove(it) }"),
        )
        assertTrue("重试通过递增 roomReloadTick 重新触发查询", retry.contains("roomReloadTick++"))
    }

    private fun source(path: String): String {
        val relative = "src/main/java/com/union/campus/$path"
        return listOf(File(relative), File("app/$relative")).first { it.isFile }.readText()
    }
}
