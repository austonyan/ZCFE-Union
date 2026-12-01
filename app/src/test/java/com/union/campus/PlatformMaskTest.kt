package com.union.campus

import com.union.campus.core.maskAccount
import com.union.campus.core.maskedAccountOrNull
import org.junit.Assert.assertEquals
import org.junit.Test

/** 平台账号掩码：四个平台位数不同（学号 12 位、手机号 11 位），掩码后宽度必须一致。 */
class PlatformMaskTest {

    @Test
    fun fourPlatformAccountsMaskToSameWidth() {
        val accounts = listOf(
            "022300240448", // 教务学号
            "022300240448", // 学习通账号
            "13838384388", // 洗浴手机号
            "022300240448", // 电费学号
        )
        val masked = accounts.map { maskAccount(it) }
        assertEquals(setOf(11), masked.map { it.length }.toSet())
        assertEquals(1, masked.map { it.length }.distinct().size)
    }

    @Test
    fun keepsHeadThreeAndTailFour() {
        assertEquals("022****0448", maskAccount("022300240448"))
        assertEquals("138****4388", maskAccount("13838384388"))
    }

    @Test
    fun blankAndShortAccountsPassThrough() {
        assertEquals("", maskAccount("   "))
        assertEquals("12345", maskAccount("12345"))
    }

    @Test
    fun unboundAccountYieldsNullForUi() {
        assertEquals(null, maskedAccountOrNull("  "))
        assertEquals("022****0448", maskedAccountOrNull("022300240448"))
    }
}