package com.union.campus.ui.prism

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * PR-4 契约：课程调色板是顶层不可变常量，按名称哈希稳定取模；
 * 空名称哈希为 0，固定落在第一组 teal，颜色与亮/暗顺序保持不变。
 */
class PrismCoursePalette080Test {

    @Test
    fun paletteIndexZeroStaysOnTealForLightAndDark() {
        assertEquals(
            Color(0xFFDDF1EC) to Color(0xFF13544A),
            prismCoursePaletteOf("", dark = false),
        )
        assertEquals(
            Color(0xFF14352F) to Color(0xFFBDEBE0),
            prismCoursePaletteOf("", dark = true),
        )
    }

    @Test
    fun repeatedLookupIsStableForSameNameAndMode() {
        val names = listOf("高等数学", "大学英语", "数据结构", "线性代数", "体育")
        names.forEach { name ->
            assertEquals(
                prismCoursePaletteOf(name, dark = false),
                prismCoursePaletteOf(name, dark = false),
            )
            assertEquals(
                prismCoursePaletteOf(name, dark = true),
                prismCoursePaletteOf(name, dark = true),
            )
        }
    }
}
