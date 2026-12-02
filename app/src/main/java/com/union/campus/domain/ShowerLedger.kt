package com.union.campus.domain

/** 洗澡账本本月汇总：次数 / 总时长（分钟）/ 总花费（两位小数字符串）。 */
data class ShowerLedgerSummary(
    val count: Int = 0,
    val totalMinutes: Int = 0,
    val totalAmount: String = "0.00",
)
