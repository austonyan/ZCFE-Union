package com.union.campus.widget

import com.union.campus.domain.ElectricStats
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetValueFormatting080Test {
    @Test
    fun missingAndInvalidReadingsNeverGetAUnit() {
        for (raw in listOf(null, "", " \t", "—", "--", "异常", "NaN", "Infinity", "1,23", "2 度")) {
            assertEquals("输入：$raw", "今日用量未知", ElectricStats.formatTodayUse(raw))
        }
    }

    @Test
    fun validReadingsUseElectricityPrecisionAndKeepRealZero() {
        assertEquals("今日用量 0.0 度", ElectricStats.formatTodayUse("0"))
        assertEquals("今日用量 0.0 度", ElectricStats.formatTodayUse("-0.0"))
        assertEquals("今日用量 2.3 度", ElectricStats.formatTodayUse(" 2.34 "))
        assertEquals("今日用量 1234.6 度", ElectricStats.formatTodayUse("1,234.56"))
    }
}
