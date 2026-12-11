package com.union.campus.domain

/**
 * 低余额判定：生活页、今天页、电费页与提醒 Worker 共用同一规则。
 * 阈值来自 SettingsStore.lowElectricThreshold（默认 20 度）。
 */
object ElectricLowState {
    const val DefaultThreshold = 20
    enum class State { LOW, NORMAL, UNKNOWN }

    fun threshold(value: Int): Int = value.takeIf { it in 1..60 } ?: DefaultThreshold

    fun of(balance: ElectricBalance?, threshold: Int = DefaultThreshold): State =
        ElectricNumbers.value(balance?.kwh)?.let {
            if (it < threshold(threshold)) State.LOW else State.NORMAL
        } ?: State.UNKNOWN

    fun isLow(balance: ElectricBalance?, threshold: Int): Boolean = of(balance, threshold) == State.LOW
}
