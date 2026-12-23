package com.union.campus

import com.union.campus.data.remote.update.UpdateDownloadLifecycle
import com.union.campus.data.repo.ElectricRoomChangeSignal
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 不联网、不创建 Android 页面；覆盖销毁/注册交错和解绑完成/重新订阅的次序。 */
class UpdateAndRoomLifecycle075Test {
    private fun call() = OkHttpClient().newCall(Request.Builder().url("https://example.invalid/fixture.apk").build())

    @Test fun pageDisposalCancelsRegisteredCall() {
        val lifecycle = UpdateDownloadLifecycle()
        val call = call()
        lifecycle.begin().attach(call)
        assertFalse(call.isCanceled())
        lifecycle.close()
        assertTrue(call.isCanceled())
        lifecycle.close() // 幂等。
    }

    @Test fun lateIoCallRegistrationAfterDisposalIsCancelledImmediately() {
        val lifecycle = UpdateDownloadLifecycle()
        val attempt = lifecycle.begin()
        lifecycle.close()
        val call = call()
        attempt.attach(call)
        assertTrue(call.isCanceled())
    }

    @Test fun disposalCancelsCurrentRetryNotAnEarlierCall() {
        val lifecycle = UpdateDownloadLifecycle()
        val earlier = call()
        val retry = call()
        lifecycle.begin().attach(earlier)
        earlier.cancel()
        lifecycle.begin().attach(retry)
        lifecycle.close()
        assertTrue(retry.isCanceled())
    }

    @Test fun pageReenteredBeforeUnbindCompletesObservesCompletion() = runBlocking {
        val signal = ElectricRoomChangeSignal()
        val finishWrite = CompletableDeferred<Unit>()
        val writer = launch {
            finishWrite.await()
            signal.changed()
        }
        // 新页面先进入并观察旧缓存，此后旧页面的写操作才完成。
        val reenteredPage = async(start = CoroutineStart.UNDISPATCHED) { signal.revision.drop(1).first() }
        finishWrite.complete(Unit)
        writer.join()
        assertEquals(1L, reenteredPage.await())
    }

    @Test fun completionBeforeReentryIsNotLostToNewSubscriber() = runBlocking {
        val signal = ElectricRoomChangeSignal()
        signal.changed()
        assertEquals(1L, signal.revision.first())
    }
}
