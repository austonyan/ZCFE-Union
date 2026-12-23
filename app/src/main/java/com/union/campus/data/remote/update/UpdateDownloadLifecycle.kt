package com.union.campus.data.remote.update

import okhttp3.Call

/** 页面与每轮下载分别拥有取消状态，取消先于 IO 创建 Call 时也不会漏掉迟到登记。 */
internal class UpdateDownloadLifecycle {
    private var closed = false
    private var current: Attempt? = null

    @Synchronized
    fun begin(): Attempt {
        // 即使调用方误在旧轮结束前重试，也不能遗留不再被页面持有的 Call。
        current?.cancel()
        return Attempt().also {
            if (closed) it.cancel()
            current = it
        }
    }

    @Synchronized
    fun finish(attempt: Attempt) {
        attempt.cancel()
        if (current === attempt) current = null
    }

    @Synchronized
    fun close() {
        closed = true
        current?.cancel()
        current = null
    }

    internal class Attempt {
        private var cancelled = false
        private var call: Call? = null

        @Synchronized
        fun attach(value: Call) {
            if (cancelled) value.cancel() else call = value
        }

        @Synchronized
        fun cancel() {
            cancelled = true
            call?.cancel()
            call = null
        }
    }
}
