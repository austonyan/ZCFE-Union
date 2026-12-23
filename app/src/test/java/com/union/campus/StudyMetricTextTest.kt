package com.union.campus

import com.union.campus.domain.formatCredits
import com.union.campus.ui.prism.formatGpa
import org.junit.Assert.assertEquals
import org.junit.Test

class StudyMetricTextTest {
    @Test
    fun extremeValuesStayCompactAndKeepNormalPrecision() {
        assertEquals("1.8e+308", formatCredits(Double.MAX_VALUE))
        assertEquals("-1.80e+308", formatGpa((-Double.MAX_VALUE).toString()))
        assertEquals("0", formatCredits(-Double.MIN_VALUE))
        assertEquals("0.00", formatGpa("-0.000001"))
        assertEquals("-12.3", formatCredits(-12.34567))
        assertEquals("3.14", formatGpa("3.141592653589793"))
        assertEquals("—", formatGpa("NaN"))
        assertEquals("—", formatCredits(Double.POSITIVE_INFINITY))
    }
}
