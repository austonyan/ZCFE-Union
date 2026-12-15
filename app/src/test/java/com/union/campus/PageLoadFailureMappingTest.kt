package com.union.campus

import com.union.campus.core.AppError
import com.union.campus.ui.common.UiFailure
import com.union.campus.ui.common.UiState
import com.union.campus.ui.common.runPageLoad
import com.union.campus.ui.common.toPageFailure
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * 页面加载契约（B3a 纯函数）：失败文案三段映射 + 取数失败回退三级分发。
 *
 * 鉴权失效与普通 AppError 用既定说法且不加前缀；其它异常才加页面前缀。
 * 回退顺序固定为「已有快照 → 磁盘缓存 → 整页失败」；取消不进映射、原样上抛。
 */
class PageLoadFailureMappingTest {

    @Test
    fun authExpiredMapsToLoginFailureWithoutPrefix() {
        val failure = AppError.AuthExpired(AppError.Module.JW).toPageFailure("学籍档案加载失败")

        assertEquals(UiFailure("教务登录已失效，请重新登录", isAuth = true), failure)
    }

    @Test
    fun appErrorMapsToUserMessageWithoutPrefix() {
        assertEquals(
            UiFailure("网络连接失败，请检查网络并重试"),
            AppError.Network().toPageFailure("学业进展加载失败"),
        )
        assertEquals(
            UiFailure("请选择班级"),
            AppError.Validation("请选择班级").toPageFailure("学业进展加载失败"),
        )
    }

    @Test
    fun ioExceptionMapsToGenericPrefixWithoutLeakingDetail() {
        assertEquals(
            UiFailure("校历加载失败：网络连接失败，请检查网络并重试"),
            IOException("connect timeout secret").toPageFailure("校历加载失败"),
        )
    }

    @Test
    fun unknownExceptionMapsToGenericPrefixWithUnknownCopy() {
        assertEquals(
            UiFailure("学业进展加载失败：操作失败，请稍后重试"),
            IllegalStateException("boom").toPageFailure("学业进展加载失败"),
        )
    }

    @Test
    fun successReturnsReadyWithPairTimestamp() = runBlocking {
        val result = runPageLoad<String>("加载失败") { "data" to 123L }

        assertEquals(UiState.Ready("data", 123L), result)
    }

    @Test
    fun failureWithSnapshotKeepsContentAndAddsBannerWithoutReadingCache() = runBlocking {
        var cacheConsulted = false
        val result = runPageLoad(
            genericPrefix = "学籍档案加载失败",
            snapshot = "old" to 42L,
            loadCache = {
                cacheConsulted = true
                "cache" to 7L
            },
        ) { throw AppError.Network() }

        assertEquals(
            UiState.Ready("old", 42L, failedMessage = "网络连接失败，请检查网络并重试"),
            result,
        )
        assertFalse(cacheConsulted)
    }

    @Test
    fun authFailureWithSnapshotMarksLoginBanner() = runBlocking {
        val result = runPageLoad(
            genericPrefix = "学籍档案加载失败",
            snapshot = "old" to 42L,
        ) { throw AppError.AuthExpired(AppError.Module.XXT) }

        assertEquals(
            UiState.Ready("old", 42L, failedMessage = "学习通登录已失效，请重新登录", failedAuth = true),
            result,
        )
    }

    @Test
    fun failureFallsBackToLoadCacheWhenNoSnapshot() = runBlocking {
        val result = runPageLoad(
            genericPrefix = "校历加载失败",
            loadCache = { "cache" to 7L },
        ) { throw IllegalStateException("boom") }

        assertEquals(
            UiState.Ready("cache", 7L, failedMessage = "校历加载失败：操作失败，请稍后重试"),
            result,
        )
    }

    @Test
    fun failureWithoutAnyFallbackFailsWholePage() = runBlocking {
        val result = runPageLoad<String>("教务通知加载失败") { throw IOException("secret") }

        assertEquals(UiState.Failed("教务通知加载失败：网络连接失败，请检查网络并重试"), result)
    }

    @Test
    fun failureWithLoadCacheMissFailsWholePage() = runBlocking {
        val result = runPageLoad<String>(
            genericPrefix = "学籍档案加载失败",
            loadCache = { null },
        ) { throw AppError.Network() }

        assertEquals(UiState.Failed("网络连接失败，请检查网络并重试"), result)
    }

    @Test
    fun successDoesNotConsultLoadCache() = runBlocking {
        var cacheConsulted = false
        val result = runPageLoad(
            genericPrefix = "加载失败",
            loadCache = {
                cacheConsulted = true
                "cache" to 7L
            },
        ) { "data" to 1L }

        assertEquals(UiState.Ready("data", 1L), result)
        assertFalse(cacheConsulted)
    }

    @Test
    fun cancellationIsRethrownNotMapped() = runBlocking {
        val deferred = async {
            runPageLoad<String>("加载失败") { throw CancellationException("cancelled") }
        }

        try {
            val result = deferred.await()
            fail("取消应上抛而不是落成状态：$result")
        } catch (_: CancellationException) {
            // 期望路径：普通失败映射不会吞掉取消。
        }
        assertTrue(deferred.isCancelled)
    }

    @Test
    fun toastOnSnapshotFiresOnceOnSnapshotFallback() = runBlocking {
        var seen: UiFailure? = null
        val result = runPageLoad(
            genericPrefix = "选课加载失败",
            snapshot = "old" to 42L,
            toastOnSnapshot = { seen = it },
        ) { throw AppError.Network() }

        assertEquals(UiFailure("网络连接失败，请检查网络并重试"), seen)
        // 横幅信息仍随新 Ready 返回，页面在两种通道间二选一。
        assertEquals(
            UiState.Ready("old", 42L, failedMessage = "网络连接失败，请检查网络并重试"),
            result,
        )
    }

    @Test
    fun toastOnSnapshotStaysSilentOnSuccessAndWholePageFailure() = runBlocking {
        var calls = 0
        val toast: (UiFailure) -> Unit = { calls++ }

        runPageLoad("加载失败", toastOnSnapshot = toast) { "data" to 1L }
        runPageLoad<String>("加载失败", toastOnSnapshot = toast) { throw AppError.Network() }

        assertEquals(0, calls)
    }
}
