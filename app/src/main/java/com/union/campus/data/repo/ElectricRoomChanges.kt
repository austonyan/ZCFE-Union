package com.union.campus.data.repo

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** 写操作可在离页后完成；当前页面以单调版本重读，而非只更新已经销毁的 UI。 */
internal class ElectricRoomChangeSignal {
    private val mutableRevision = MutableStateFlow(0L)
    val revision = mutableRevision.asStateFlow()

    fun changed() {
        mutableRevision.update { it + 1L }
    }
}

internal val electricRoomChanges = ElectricRoomChangeSignal()
