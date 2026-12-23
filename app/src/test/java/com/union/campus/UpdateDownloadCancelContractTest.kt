package com.union.campus

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 审计 M01 回归契约：取消更新下载后，旧任务不得继续写缓存/竞争临时文件。
 *
 * 下载与取消都跑在 Compose 协程里且依赖 Android Context，纯 JVM 单测无法直接驱动；
 * 这里锁住两处修复的结构性前提：安装器隔离临时文件并暴露 Call，面板取消时真正
 * cancel Call + cancelAndJoin 后才回到可重试态。
 */
class UpdateDownloadCancelContractTest {

    @Test
    fun installerIsolatesTempFileExposesCallAndCleansUpOnFailure() {
        val source = source("data/remote/update/AppUpdateInstaller.kt")
        val download = source.substringAfter("suspend fun downloadApk(")
            .substringBefore("/** 使用 FileProvider")

        assertTrue("下载入口必须暴露底层 Call 给调用方取消", download.contains("onCall: (Call) -> Unit = {}"))
        assertTrue("每个任务必须使用唯一临时文件", download.contains("UUID.randomUUID()"))
        assertFalse(
            "不得再复用固定 .apk.part 临时文件，否则取消后立即重试会互相覆盖",
            download.contains("\"union-\${release.version}.apk.part\""),
        )
        val newCall = download.indexOf("val call = client.newCall(request)")
        val onCall = download.indexOf("onCall(call)")
        assertTrue("应先创建 Call 再交给调用方", newCall >= 0 && onCall > newCall)

        val catchBlock = download.substringAfter("catch (e: Exception)")
        assertTrue("失败或取消必须清理本任务的临时文件", catchBlock.contains("temporary.delete()"))
        assertTrue("清理后原样抛出，取消驱动的 IOException 由上层识别", catchBlock.contains("throw e"))
        assertTrue("只有完整下载后才改名落盘", download.contains("temporary.renameTo(target)"))
    }

    @Test
    fun aboutScreenCancelCancelsCallAndJoinsBeforeReturningToIdle() {
        val source = source("ui/screens/me/AboutScreen.kt")
        val cancel = source.substringAfter("fun cancelDownload()")
            .substringBefore("// 面板调用位置")

        assertTrue("重复取消直接返回", cancel.contains("if (downloadState is UpdateDownloadState.Cancelling) return"))
        assertTrue("取消先进入 Cancelling 态", cancel.contains("downloadState = UpdateDownloadState.Cancelling"))
        val cancelCall = cancel.indexOf("downloadCall?.cancel()")
        val cancelJob = cancel.indexOf("job.cancel()")
        val join = cancel.indexOf("job.cancelAndJoin()")
        val idle = cancel.indexOf("downloadState = UpdateDownloadState.Idle", join)
        assertTrue("必须取消底层阻塞 Call，让 execute/读流立即退出", cancelCall >= 0)
        assertTrue("必须先取消 Call 再取消协程", cancelCall < cancelJob)
        assertTrue("必须等旧任务真正结束（cancelAndJoin）后才回到 Idle", cancelJob < join && join < idle)
        assertTrue(
            "取消收尾只清理自己这一次任务的句柄",
            cancel.contains("if (downloadJob === job) downloadJob = null"),
        )
    }

    @Test
    fun aboutScreenBlocksRetryAndDismissAndIgnoresStaleCancelledFailure() {
        val source = source("ui/screens/me/AboutScreen.kt")
        val download = source.substringAfter("fun downloadAndInstall(")
            .substringBefore("/** 取消下载")
        val sheet = source.substringAfter("shownRelease?.let { release ->")

        assertTrue(
            "下载中或取消中都不允许发起新任务",
            download.contains("if (downloadState is UpdateDownloadState.Downloading ||") &&
                download.contains("downloadState is UpdateDownloadState.Cancelling"),
        )
        val onCall = Regex("""onCall\s*=\s*\{\s*(\w+)\s*->([^{}]*)}""")
            .find(download)
        assertTrue("下载必须登记底层 Call 回调", onCall != null)
        val callName = Regex.escape(requireNotNull(onCall).groupValues[1])
        val callBody = onCall.groupValues[2]
        assertTrue("必须保存回调中的同一底层 Call", Regex("""downloadCall\s*=\s*$callName\b""").containsMatchIn(callBody))
        assertTrue("同一底层 Call 必须登记到本轮生命周期取消管理", Regex("""attempt\.attach\(\s*$callName\s*\)""").containsMatchIn(callBody))
        assertTrue(
            "迟到的进度回调在 Cancelling 后不得把状态拉回 Downloading",
            download.contains("if (downloadState !is UpdateDownloadState.Cancelling) {\n                                downloadState = UpdateDownloadState.Downloading(downloaded, total)"),
        )
        val afterCatch = download.substringAfter("catch (e: CancellationException)")
        assertTrue("取消驱动的异常不得误报为下载失败", afterCatch.contains("if (downloadState !is UpdateDownloadState.Cancelling)"))
        val finallyBlock = download.substringAfter("} finally {")
        assertTrue(
            "旧任务收尾只能清理自己，不能清掉新任务的 Job/Call 句柄",
            finallyBlock.contains("if (downloadJob === currentCoroutineContext()[Job]) {") &&
                finallyBlock.contains("downloadJob = null") &&
                finallyBlock.contains("downloadCall = null"),
        )
        assertTrue(
            "下载/取消中不允许关闭面板",
            sheet.contains("if (downloadState !is UpdateDownloadState.Downloading &&") &&
                sheet.contains("downloadState !is UpdateDownloadState.Cancelling"),
        )
    }

    private fun source(path: String): String {
        val relative = "src/main/java/com/union/campus/$path"
        return listOf(File(relative), File("app/$relative")).first { it.isFile }.readText()
    }
}
