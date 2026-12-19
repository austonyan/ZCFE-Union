package com.union.campus.ui.prism

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * PrismMesh 顶点色派生纯逻辑：循环取色、数量下限与 alpha 压暗。
 * 不建 Composition、不读主题，只验证 [prismMeshColorList] 的映射规则。
 */
class PrismMeshColorsTest {

    private val seeds = listOf(
        Color(0xFFFF0000),
        Color(0xFF00FF00),
        Color(0xFF0000FF),
    )

    @Test
    fun seedsCycleInOrderWhenCountExceedsSeedList() {
        val colors = prismMeshColorList(seeds, count = 5, alpha = 1f)
        assertEquals(5, colors.size)
        // 0,1,2,0,1 —— 按种子顺序循环取模。
        assertEquals(listOf(0, 1, 2, 0, 1), colors.map { seeds.indexOf(it) })
    }

    @Test
    fun alphaIsAppliedToEveryDerivedColor() {
        val colors = prismMeshColorList(seeds, count = 4, alpha = 0.22f)
        // Color 通道按 8 位打包，alpha 取 0.22f 落回约 0.2196，用 1/255 容差比较。
        colors.forEach { assertEquals(0.22f, it.alpha, 1f / 255f) }
    }

    @Test
    fun nonPositiveCountStillProducesAtLeastOneColor() {
        assertEquals(1, prismMeshColorList(seeds, count = 0, alpha = 0.5f).size)
        assertEquals(1, prismMeshColorList(seeds, count = -3, alpha = 0.5f).size)
    }

    @Test
    fun emptySeedsYieldEmptyListWithoutThrowing() {
        assertTrue(prismMeshColorList(emptyList(), count = 4, alpha = 0.3f).isEmpty())
    }
}
