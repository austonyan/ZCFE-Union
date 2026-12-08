package com.union.campus

import com.union.campus.ui.theme.PrismFontScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 字号缩放策略：正文放开到 2.0（WCAG 1.4.4 文本 200%），
 * 课表网格/图表按 1.6 单独收口，且三个档位顺序不能倒挂。
 */
class FontScalePolicyTest {

    @Test
    fun bodyAllowsTwoHundredPercentText() {
        assertEquals(2.0f, PrismFontScale.Body, 0f)
    }

    @Test
    fun gridKeepsItsOwnLowerCap() {
        assertEquals(1.6f, PrismFontScale.Grid, 0f)
        assertTrue(PrismFontScale.Min < PrismFontScale.Grid)
        assertTrue(PrismFontScale.Grid < PrismFontScale.Body)
    }
}