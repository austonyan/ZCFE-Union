package com.union.campus.ui.screens.life

import com.union.campus.ui.prism.PrismCopy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DisplayCopy080Test {
    @Test
    fun estimatesUseUnroundedInputsAndLabelRealZero() {
        assertEquals("估算 ¥12.34", formatEstimatedElectricCost(24.68, 0.5))
        assertEquals("估算 ¥0.00", formatEstimatedElectricCost(0.0, 0.5))
    }

    @Test
    fun unavailableUsageOrUnitPriceOmitsEstimate() {
        assertNull(formatEstimatedElectricCost(null, 0.5))
        assertNull(formatEstimatedElectricCost(Double.NaN, 0.5))
        for (price in listOf(null, 0.0, -1.0, Double.POSITIVE_INFINITY)) {
            assertNull(formatEstimatedElectricCost(2.0, price))
        }
    }

    @Test
    fun walletAmountsRemainActualCharges() {
        assertEquals("¥12.30", formatLifeMoney("12.3"))
        assertEquals("¥0.00", formatLifeMoney("0"))
        assertEquals("¥12.34", formatLifeMoney("¥12.34"))
        assertEquals("—", formatLifeMoney(null))
        assertEquals("—", formatLifeMoney("--"))
    }

    @Test
    fun actionsDistinguishRefreshFromRetryAndExpansionFromNavigation() {
        assertEquals("刷新", PrismCopy.Refresh)
        assertEquals("重试", PrismCopy.Retry)
        assertEquals("展开全部", PrismCopy.ExpandAll)
        assertEquals("收起", PrismCopy.Collapse)
    }
}
