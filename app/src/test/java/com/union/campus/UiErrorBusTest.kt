package com.union.campus

import com.union.campus.core.UiErrorBus
import com.union.campus.core.userFacingMessage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 全局错误出口的契约：launchUi 兜底后 emit 的用户文案，UnionApp 侧的收集者必须能收到。
 * 这里直接验证总线本身（不依赖 Android / Main 调度器），确认不会丢事件。
 */
class UiErrorBusTest {

    @Test
    fun emittedMessageIsDeliveredToCollector() = runBlocking {
        val received = CompletableDeferred<String>()
        // UNDISPATCHED：先让收集者真正订阅，再看 emit 是否送达，避免订阅竞态。
        val collector = launch(start = CoroutineStart.UNDISPATCHED) {
            received.complete(UiErrorBus.messages.first())
        }

        val copy = RuntimeException("boom").userFacingMessage()
        UiErrorBus.emit(copy)

        assertEquals(copy, withTimeout(1_000) { received.await() })
        collector.cancel()
    }
}
