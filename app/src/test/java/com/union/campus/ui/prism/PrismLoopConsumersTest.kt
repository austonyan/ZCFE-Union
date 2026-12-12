package com.union.campus.ui.prism

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PrismLoopConsumersTest {
    @Test fun consumerCountsCoverSkeletonAndSmallLoadingStructuralBounds() {
        listOf(26, 36, 9, 5, 4).forEach { count ->
            val consumers = PrismLoopConsumers()
            repeat(count) { consumers.attach() }
            assertEquals(count, consumers.count)
            repeat(count - 1) { consumers.detach() }
            assertEquals(1, consumers.count) // outgoing last consumer still needs the shared driver
            consumers.detach()
            assertEquals(0, consumers.count)
        }
    }

    @Test fun consumerCanLeaveAndReenterWithoutRetainingAnIdleDriver() {
        val consumers = PrismLoopConsumers()
        assertEquals(0, consumers.count)
        repeat(3) {
            consumers.attach()
            assertEquals(1, consumers.count)
            consumers.detach()
            assertEquals(0, consumers.count)
        }
    }

    @Test fun invalidDisposalCannotMakeCountNegative() {
        val consumers = PrismLoopConsumers()
        assertTrue(runCatching { consumers.detach() }.exceptionOrNull() is IllegalStateException)
        assertEquals(0, consumers.count)
    }

    @Test fun equalMeasuredRowsKeepTheDrawCacheSnapshotIdentity() {
        val rows = PrismMeasuredRows()
        val first = intArrayOf(56, 80, 56)
        rows.update(first)
        assertSame(first, rows.heights.value)
        rows.update(first.copyOf())
        assertSame(first, rows.heights.value)
    }

    @Test fun sameTotalHeightButDifferentRowBoundsInvalidatesDrawPaths() {
        val rows = PrismMeasuredRows()
        val first = intArrayOf(56, 80)
        rows.update(first)
        val next = intArrayOf(80, 56)
        rows.update(next)
        assertNotSame(first, rows.heights.value)
        assertSame(next, rows.heights.value)
    }

    @Test fun removedRowsAndEmptyGroupInvalidateThenReuseEmptySnapshot() {
        val rows = PrismMeasuredRows()
        rows.update(intArrayOf(56, 80))
        val single = intArrayOf(56)
        rows.update(single)
        assertSame(single, rows.heights.value)
        val empty = intArrayOf()
        rows.update(empty)
        assertSame(empty, rows.heights.value)
        rows.update(intArrayOf())
        assertSame(empty, rows.heights.value)
    }

    @Test fun eightyFourRowsReuseTheirPathsOnUnchangedRedraws() {
        var builds = 0
        val cache = PrismGroupPathCache { _: Float, _: Int, _: Float, _: Float -> builds++; Any() }
        val heights = IntArray(84) { 56 + it }
        val first = cache.paths(heights, 320f, 24f, 6f)
        assertEquals(84, builds)
        repeat(3) {
            val next = cache.paths(heights.copyOf(), 320f, 24f, 6f)
            first.indices.forEach { assertSame(first[it], next[it]) }
        }
        assertEquals(84, builds) // zero additional Path factory calls
    }

    @Test fun expandingOneRowBuildsOnePathNotEveryFollowingRowsPath() {
        var builds = 0
        val cache = PrismGroupPathCache { _: Float, _: Int, _: Float, _: Float -> builds++; Any() }
        val heights = IntArray(84) { 56 + it }
        val first = cache.paths(heights, 320f, 24f, 6f)
        heights[1] = 200
        val expanded = cache.paths(heights, 320f, 24f, 6f)
        assertEquals(85, builds)
        first.indices.filter { it != 1 }.forEach { assertSame(first[it], expanded[it]) }
        assertNotSame(first[1], expanded[1])
    }

    @Test fun widthAndCornerChangesInvalidatePathsWithoutChangingRowValues() {
        var builds = 0
        val cache = PrismGroupPathCache { _: Float, _: Int, _: Float, _: Float -> builds++; Any() }
        cache.paths(intArrayOf(56), 320f, 24f, 6f)
        cache.paths(intArrayOf(56), 480f, 24f, 6f)
        cache.paths(intArrayOf(56), 480f, 28f, 6f)
        assertEquals(3, builds)
    }

    @Test fun unusedGeometryIsPrunedRatherThanRetainedAcrossAnimationFrames() {
        var builds = 0
        val cache = PrismGroupPathCache { _: Float, _: Int, _: Float, _: Float -> builds++; Any() }
        cache.paths(intArrayOf(56), 320f, 24f, 6f)
        cache.paths(intArrayOf(80), 320f, 24f, 6f)
        cache.paths(intArrayOf(56), 320f, 24f, 6f)
        assertEquals(3, builds) // old 56px geometry was not held after the 80px frame
    }
}
