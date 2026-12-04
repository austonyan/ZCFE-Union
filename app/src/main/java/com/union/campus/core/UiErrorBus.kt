package com.union.campus.core

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * 进程级界面错误事件总线。
 *
 * [com.union.campus.ui.common.launchUi] 兜底捕获到的异常在此汇总，
 * 由 [com.union.campus.app.UnionApp] 收集后用 LocalPrismMessenger 显示 error snackbar，
 * 避免"点了没反应"的静默失败。
 *
 * 用 SharedFlow 而非 StateFlow：同一条错误连续触发时要各弹一次，而不是被状态去重。
 * 无订阅者时 tryEmit 安全丢弃（界面尚未挂载的错误不阻塞调用方）。
 */
object UiErrorBus {
    private val _messages = MutableSharedFlow<String>(
        replay = 0,
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** 面向用户的错误文案流（只含 userFacingMessage，不含堆栈/类名）。 */
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    /** 发送一条面向用户的错误文案；非阻塞，无订阅者时安全丢弃。 */
    fun emit(message: String) {
        _messages.tryEmit(message)
    }
}
