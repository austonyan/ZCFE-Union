package com.union.campus

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.union.campus.ui.prism.PrismShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * PR-3 契约：PrismShape 实例内缓存只保存不可变几何，命中时仍返回全新的 Path；
 * 调用方重置/修改返回的 Path 不会污染下一次 createOutline。
 */
@RunWith(AndroidJUnit4::class)
class PrismDrawCache080Test {

    private val density = Density(1f)

    @Test
    fun createOutline_returnsFreshPathAndSurvivesCallerMutation() {
        val shape = PrismShape(20f)
        val size = Size(120f, 80f)

        val first = shape.createOutline(size, LayoutDirection.Ltr, density)
        assertTrue(first is Outline.Generic)
        val firstPath = (first as Outline.Generic).path
        val expected = firstPath.getBounds()

        // 模拟调用方修改/释放返回的 Path：缓存几何不能是这条共享实例。
        firstPath.reset()

        val second = shape.createOutline(size, LayoutDirection.Ltr, density)
        assertTrue(second is Outline.Generic)
        val secondPath = (second as Outline.Generic).path
        assertNotSame(firstPath, secondPath)
        assertEquals(expected, secondPath.getBounds())
        assertTrue(expected.width > 0f && expected.height > 0f)
    }

    @Test
    fun createOutline_cacheKeyTracksSize() {
        val shape = PrismShape(20f)
        val small = shape.createOutline(Size(80f, 40f), LayoutDirection.Ltr, density)
        val large = shape.createOutline(Size(160f, 100f), LayoutDirection.Ltr, density)
        assertTrue(small is Outline.Generic && large is Outline.Generic)
        val smallBounds = (small as Outline.Generic).path.getBounds()
        val largeBounds = (large as Outline.Generic).path.getBounds()
        assertTrue(largeBounds.width > smallBounds.width)
        assertTrue(largeBounds.height > smallBounds.height)
    }

    @Test
    fun degenerateSizesAndZeroRadiusStayRectangles() {
        val shape = PrismShape(20f)
        assertTrue(shape.createOutline(Size(0f, 10f), LayoutDirection.Ltr, density) is Outline.Rectangle)
        assertTrue(shape.createOutline(Size(10f, 0f), LayoutDirection.Rtl, density) is Outline.Rectangle)
        val square = PrismShape(0f)
        assertEquals(
            Outline.Rectangle(Rect(0f, 0f, 30f, 30f)),
            square.createOutline(Size(30f, 30f), LayoutDirection.Ltr, density),
        )
    }
}
