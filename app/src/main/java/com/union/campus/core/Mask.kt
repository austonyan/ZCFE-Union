package com.union.campus.core

/**
 * 平台账号统一掩码：保留前 [head] 位与后 [tail] 位，中段固定 4 个星号。
 *
 * 四个平台的账号位数不同（学号 12 位、手机号 11 位），但掩码后长度一致，
 * 「我的 → 平台账号」与「凭证中心」的账号行因此能对齐成同一宽度。
 */
fun maskAccount(account: String, head: Int = 3, tail: Int = 4): String {
    val value = account.trim()
    return when {
        value.isEmpty() -> ""
        value.length <= head + tail -> value
        else -> value.take(head) + MASK + value.takeLast(tail)
    }
}

/** 未绑定（空账号）时返回 null，界面据此整行省略，而不是显示「未绑定」这类重复文案。 */
fun maskedAccountOrNull(account: String): String? =
    maskAccount(account).takeIf { it.isNotBlank() }

private const val MASK = "****"