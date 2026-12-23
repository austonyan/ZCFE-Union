package com.union.campus

import com.union.campus.data.remote.update.UpdateDownloadLifecycle
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 只创建未执行的 Call，不下载、不联网；源码契约单独标识，不冒充 Compose 运行测试。 */
class UpdateDownloadAttempt075Test {
    private val client = OkHttpClient()

    private fun call() = client.newCall(Request.Builder().url("https://example.invalid/fixture.apk").build())

    @Test fun cancelBeforeAttachWhilePageIsActiveCancelsLateCall() {
        val lifecycle = UpdateDownloadLifecycle()
        val attempt = lifecycle.begin()
        attempt.cancel() // 故意不 close 页面，也不依赖协程取消。
        val late = call()
        attempt.attach(late)
        assertTrue(late.isCanceled())
    }

    @Test fun attachBeforeCancelWhilePageIsActiveCancelsRegisteredCall() {
        val lifecycle = UpdateDownloadLifecycle()
        val attempt = lifecycle.begin()
        val registered = call()
        attempt.attach(registered)
        assertFalse(registered.isCanceled())
        attempt.cancel()
        attempt.cancel()
        assertTrue(registered.isCanceled())
    }

    @Test fun cancelledAttemptCannotCancelRetryOrAcceptItsOwnLateCall() {
        val lifecycle = UpdateDownloadLifecycle()
        val old = lifecycle.begin()
        old.cancel()
        lifecycle.finish(old)
        val retry = lifecycle.begin()
        val retryCall = call()
        retry.attach(retryCall)
        val lateOld = call()
        old.attach(lateOld)
        old.cancel()
        assertTrue(lateOld.isCanceled())
        assertFalse(retryCall.isCanceled())
        retry.cancel()
        assertTrue(retryCall.isCanceled())
    }

    @Test fun oldFinallyCannotReleaseRetryFromPageOwnership() {
        val lifecycle = UpdateDownloadLifecycle()
        val old = lifecycle.begin()
        old.cancel()
        val retry = lifecycle.begin()
        val retryCall = call()
        retry.attach(retryCall)
        lifecycle.finish(old) // 强制旧 finally 迟于新轮登记。
        assertFalse(retryCall.isCanceled())
        lifecycle.close()
        assertTrue(retryCall.isCanceled())
    }

    @Test fun closeBeforeBeginAndBeforeAttachRejectsBothLateRegistrations() {
        val lifecycle = UpdateDownloadLifecycle()
        val beforeClose = lifecycle.begin()
        lifecycle.close()
        val lateExisting = call()
        beforeClose.attach(lateExisting)
        val lateNew = call()
        lifecycle.begin().attach(lateNew)
        assertTrue(lateExisting.isCanceled())
        assertTrue(lateNew.isCanceled())
    }

    @Test fun cancelledIoCanRegisterAfterRetryWithoutTouchingRetryCall() {
        val lifecycle = UpdateDownloadLifecycle()
        val old = lifecycle.begin()
        val register = CountDownLatch(1)
        val worker = Executors.newSingleThreadExecutor()
        val late = call()
        try {
            val io = worker.submit {
                check(register.await(5, TimeUnit.SECONDS))
                old.attach(late)
            }
            old.cancel()
            lifecycle.finish(old)
            val retry = lifecycle.begin()
            val retryCall = call()
            retry.attach(retryCall)
            register.countDown()
            io.get(5, TimeUnit.SECONDS)
            assertTrue(late.isCanceled())
            assertFalse(retryCall.isCanceled())
            lifecycle.close()
            assertTrue(retryCall.isCanceled())
        } finally {
            register.countDown()
            worker.shutdownNow()
            lifecycle.close()
        }
    }

    @Test fun concurrentAttachAndCancelAlwaysCancelCallWithoutClosingPage() {
        val workers = Executors.newFixedThreadPool(2)
        try {
            repeat(100) {
                val lifecycle = UpdateDownloadLifecycle()
                val attempt = lifecycle.begin()
                val value = call()
                val start = CountDownLatch(1)
                val attach = workers.submit {
                    check(start.await(5, TimeUnit.SECONDS))
                    attempt.attach(value)
                }
                val cancel = workers.submit {
                    check(start.await(5, TimeUnit.SECONDS))
                    attempt.cancel()
                }
                start.countDown()
                attach.get(5, TimeUnit.SECONDS)
                cancel.get(5, TimeUnit.SECONDS)
                assertTrue(value.isCanceled())
            }
        } finally {
            workers.shutdownNow()
        }
    }

    @Test fun concurrentAttachAndCloseAlwaysCancelCall() {
        val workers = Executors.newFixedThreadPool(2)
        try {
            repeat(100) {
                val lifecycle = UpdateDownloadLifecycle()
                val attempt = lifecycle.begin()
                val value = call()
                val start = CountDownLatch(1)
                val attach = workers.submit {
                    check(start.await(5, TimeUnit.SECONDS))
                    attempt.attach(value)
                }
                val close = workers.submit {
                    check(start.await(5, TimeUnit.SECONDS))
                    lifecycle.close()
                }
                start.countDown()
                attach.get(5, TimeUnit.SECONDS)
                close.get(5, TimeUnit.SECONDS)
                assertTrue(value.isCanceled())
            }
        } finally {
            workers.shutdownNow()
        }
    }

    @Test fun aboutScreenSourceContractWiresOneCapturedAttemptAcrossDownloadCancelAndFinally() {
        val relative = "src/main/java/com/union/campus/ui/screens/me/AboutScreen.kt"
        val source = listOf(File(relative), File("app/$relative")).first { it.isFile }.readText()
        val download = source.substringAfter("fun downloadAndInstall(").substringBefore("/** 取消下载")
        val begin = download.indexOf("val attempt = downloadLifecycle.begin()")
        val store = download.indexOf("downloadAttempt = attempt")
        val launch = download.indexOf("downloadJob = scope.launch")
        assertTrue("归属必须在 launch 前创建并保存，不能等 onCall 才创建", begin >= 0 && store > begin && launch > store)
        val callback = Regex("""onCall\s*=\s*\{\s*(\w+)\s*->([^{}]*)}""").find(download)
        val match = requireNotNull(callback)
        val name = Regex.escape(match.groupValues[1])
        val body = match.groupValues[2]
        assertTrue("必须捕获本轮归属，不可使用可被重试替换的全局归属", Regex("""attempt\.attach\(\s*$name\s*\)""").containsMatchIn(body))
        assertTrue("仍须保存回调中同一个 Call", Regex("""downloadCall\s*=\s*$name\b""").containsMatchIn(body))
        val cancel = source.substringAfter("fun cancelDownload()").substringBefore("// 面板调用位置")
        val mark = cancel.indexOf("downloadAttempt?.cancel()")
        val cancelCall = cancel.indexOf("downloadCall?.cancel()")
        val cancelJob = cancel.indexOf("job.cancel()")
        assertTrue("即使 downloadCall 尚为空，也必须先标记本轮取消", mark >= 0 && cancelCall > mark && cancelJob > cancelCall)
        val cleanup = download.substringAfter("} finally {")
        assertTrue("finally 只能结束捕获的本轮归属", cleanup.contains("downloadLifecycle.finish(attempt)"))
        assertTrue("旧 finally 不得清掉重试的归属句柄", cleanup.contains("if (downloadAttempt === attempt) downloadAttempt = null"))
        val disposal = source.substringAfter("DisposableEffect(downloadLifecycle)").substringBefore("val updateDelivery")
        assertTrue("离页必须同时关闭 Call 归属和取消 Job", disposal.contains("downloadLifecycle.close()") && disposal.contains("downloadJob?.cancel()"))
    }
}
