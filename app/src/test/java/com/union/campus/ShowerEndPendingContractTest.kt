package com.union.campus

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 审计 L01 回归契约：结束结果不明时进入「待确认」，未确认不得清会话或退出。
 *
 * 结束/核对流程由 Compose 页面与仓库方法共同承担；这里锁定「二次确认 → 失败只进入
 * 待确认 → 只读核对/账单匹配后才 clearActiveSession」以及仓库端失败不清会话的行为。
 */
class ShowerEndPendingContractTest {

    @Test
    fun endRequestNeedsConfirmAndFailureEntersPendingWithoutClearingSession() {
        val source = source("ui/screens/life/ShowerSessionScreens.kt")
        val confirmBlock = source.substringAfter("if (endConfirm) {")
            .substringBefore("LifeResultDialog(")

        assertTrue("结束前必须弹出二次确认对话框", confirmBlock.contains("PrismAlertDialog("))
        assertTrue("确认文案明确是结束洗浴", confirmBlock.contains("confirmText = \"结束洗浴\""))
        assertTrue("确认提交有 busy 防重", confirmBlock.contains("if (!ending) {"))
        assertTrue("确认后调用仓库结束", confirmBlock.contains("shower.endShower()"))
        assertTrue("取消确认不产生副作用", confirmBlock.contains("onDismiss = { endConfirm = false }"))

        val appErrorCatch = confirmBlock.substringAfter("catch (e: AppError)")
        assertTrue("结束失败进入待确认态", appErrorCatch.contains("endResultPending = true"))
        assertFalse("结束失败不得直接清会话", appErrorCatch.contains("clearActiveSession"))
        assertFalse("结束失败不得直接退出页面", appErrorCatch.contains("onBack()"))

        val backHandler = source.substringAfter("BackHandler(enabled = result == null)")
            .substringBefore("if (endConfirm)")
        assertTrue("待确认期间返回键只保持锁定，不弹结束确认", backHandler.contains("if (!endResultPending) endConfirm = true"))
    }

    @Test
    fun pendingPageIsReadOnlyAndOnlyClearsAfterVerifiedEndOrMatchingBill() {
        val source = source("ui/screens/life/ShowerSessionScreens.kt")
        val verifyBlock = source.substringAfter("fun verifyEndResult()")
            .substringBefore("/** 账单已显示本次结束后")
        val confirmBlock = source.substringAfter("fun confirmEndedLocally()")
            .substringBefore("// 洗浴进行中拦截系统返回")
        val pendingBlock = source.substringAfter("if (endResultPending) {")
            .substringBefore("ShowerLockedScaffold(\n        icon = Lucide.Droplet")

        assertTrue("进入待确认后只读核对账单摘要", source.contains("summary = shower.latestOrderSummary()"))
        assertTrue("核对结束结果走仓库 verifyEnded", verifyBlock.contains("when (shower.verifyEnded())"))
        assertTrue("只有已结束分支清理会话", verifyBlock.contains("true -> {\n                        shower.clearActiveSession()"))
        assertTrue("已结束分支才返回上一页", verifyBlock.substringAfter("true -> {").substringBefore("false ->").contains("onBack()"))
        assertFalse("仍在运行/结果不明分支不得清会话", verifyBlock.substringAfter("false ->").contains("clearActiveSession"))
        assertTrue("确认本地结束前受 verifying 保护", confirmBlock.contains("if (verifying) return"))
        assertTrue("确认本地结束才清理会话并返回", confirmBlock.contains("shower.clearActiveSession()") && confirmBlock.contains("onBack()"))

        assertTrue(
            "账单需匹配本次订单号或开始时间才允许确认退出",
            pendingBlock.contains("s.orderSn.isNotBlank() && s.orderSn == session.orderSn") &&
                pendingBlock.contains("s.time.isNotBlank() && s.time == formatShowerEpoch(session.startedAt.toString())"),
        )
        assertTrue(
            "确认退出按钮必须由账单匹配结果门控",
            pendingBlock.contains("enabled = !verifying && summaryMatches"),
        )
        assertTrue("待确认页仍提供重新核对入口", pendingBlock.contains("onClick = { verifyEndResult() }"))
    }

    @Test
    fun repositoryEndFailureKeepsSessionAndClearIsSeparateAfterVerification() {
        val source = source("data/repo/ShowerRepository.kt")
        val endBlock = source.substringAfter("suspend fun endShower() = writeMutex.withLock {")
            .substringBefore("/**\n     * 结束结果核对")
        val verifyBlock = source.substringAfter("suspend fun verifyEnded(): Boolean? {")
            .substringBefore("/** 结束结果待确认")
        val clearBlock = source.substringAfter("suspend fun clearActiveSession() = writeMutex.withLock {")
            .substringBefore("/** 账单摘要")

        assertTrue("结束写操作受写互斥保护", source.contains("suspend fun endShower() = writeMutex.withLock {"))
        assertTrue("结束调用设备关闭", endBlock.contains("client.turnOff(session.deviceUuid)"))
        assertTrue(
            "只有已结束的校验错误按幂等成功处理，其它错误继续抛出并保留会话",
            endBlock.contains("if (!showerAlreadyStoppedMessage(e.userMessage)) throw e"),
        )
        val clearIndex = endBlock.indexOf("_activeSession.value = null")
        val removeIndex = endBlock.indexOf("store.remove(sessionFileKey)")
        val turnOffIndex = endBlock.indexOf("client.turnOff(session.deviceUuid)")
        assertTrue("只有成功关闭后才清内存会话与落盘", turnOffIndex in 0 until clearIndex && clearIndex < removeIndex)
        assertFalse("结束失败路径不得清内存会话", endBlock.substringBefore("try {").contains("_activeSession.value = null"))

        assertTrue("核对结果从服务端未完成订单读取", verifyBlock.contains("val data = client.outstandingOrder() ?: return null"))
        assertTrue("缺少 true/false 时返回无法核对", verifyBlock.contains("if (!raw.contains(\"true\") && !raw.contains(\"false\")) return null"))
        assertTrue("未完成订单为 true 时表示仍在运行", verifyBlock.contains("return !raw.contains(\"true\")"))

        assertTrue("独立确认清理只清本地会话并落盘", clearBlock.contains("_activeSession.value = null") && clearBlock.contains("store.remove(sessionFileKey)"))
    }

    private fun source(path: String): String {
        val relative = "src/main/java/com/union/campus/$path"
        return listOf(File(relative), File("app/$relative")).first { it.isFile }.readText()
    }
}
