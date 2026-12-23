package com.union.campus.ui.screens.life

/** 两个启动入口使用同一计费告知，位置取核对后的预约信息。 */
internal fun showerStartConfirmationBody(device: String, building: String, area: String): String =
    "设备 $device · $building · $area\n启动设备将开始计费。"
