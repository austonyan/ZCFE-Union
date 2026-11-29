package com.union.campus

import androidx.compose.ui.unit.dp
import com.union.campus.ui.prism.switchThumbOffsetDp
import org.junit.Assert.assertEquals
import org.junit.Test

/** 开关滑块位置：关闭贴左、开启贴右，按下放大时仍保留 4dp 内边距。 */
class PrismSwitchMetricsTest {

    @Test
    fun uncheckedThumbStaysAtStart() {
        assertEquals(4.dp, switchThumbOffsetDp(checked = false, thumbSize = 24.dp))
        // 按下放大到 28dp 时，关闭态仍从左侧 4dp 开始，只向右长。
        assertEquals(4.dp, switchThumbOffsetDp(checked = false, thumbSize = 28.dp))
    }

    @Test
    fun checkedThumbHugsEndWithFourDpPadding() {
        assertEquals(24.dp, switchThumbOffsetDp(checked = true, thumbSize = 24.dp))
        assertEquals(20.dp, switchThumbOffsetDp(checked = true, thumbSize = 28.dp))
    }
}