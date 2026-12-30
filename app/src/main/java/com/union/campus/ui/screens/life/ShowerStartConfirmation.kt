package com.union.campus.ui.screens.life

import com.union.campus.data.repo.canStartReservedShower
import com.union.campus.domain.ShowerDevice
import com.union.campus.domain.ShowerReservation

/** 每次弹窗独立持有；在 UI 线程先消费操作，避免退出动画后的旧回调再次提交。 */
internal class ShowerStartConfirmation(
    private val target: ShowerDevice,
    private val close: () -> Unit,
) {
    private enum class State { Open, Confirmed, Closed }
    private var state = State.Open

    fun dismiss() {
        if (state != State.Open) return
        state = State.Closed
        close()
    }

    fun confirm(submit: () -> Unit) {
        if (state != State.Open) return
        state = State.Confirmed
        close()
        submit()
    }

    /** 首页取当前预约，详情取二次刷新结果。仓库仍在写锁内执行最终核验。 */
    suspend fun startIfValid(
        reservation: ShowerReservation?,
        now: Long = System.currentTimeMillis(),
        onInvalid: suspend () -> Unit,
        start: suspend (ShowerDevice) -> Unit,
    ) {
        if (state != State.Confirmed) return
        state = State.Closed
        if (canStartReservedShower(reservation, target.uuid, now)) start(target) else onInvalid()
    }
}

/** 两个启动入口使用同一计费告知，位置取核对后的预约信息。 */
internal fun showerStartConfirmationBody(device: String, building: String, area: String): String =
    "设备 $device · $building · $area\n启动设备将开始计费。"
