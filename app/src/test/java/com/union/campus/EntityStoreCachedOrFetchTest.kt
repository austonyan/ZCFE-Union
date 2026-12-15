package com.union.campus

import com.union.campus.data.store.cachedOrFetch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.builtins.serializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * [cachedOrFetch] 纯 TTL 语义。
 *
 * MemoryEntityCache 读取时条目的 updatedAt 恒为其构造时钟（本类固定 1000L），
 * 因此用例通过调 cachedOrFetch 传入的 now 时钟控制「距更新时长」，
 * 精确钉住严格小于 ttlMs 的边界：等于 ttlMs 必须回源。
 */
class EntityStoreCachedOrFetchTest {

    private val serializer = String.serializer()
    private val ttlMs = 100L

    @Test
    fun hitsCacheStrictlyWithinTtl() = runBlocking {
        val cache = MemoryEntityCache(now = { 1_000L })
        cache.write("k", serializer, "cached")
        val writesBefore = cache.writes
        var fetches = 0

        val result = cache.cachedOrFetch(
            "k", serializer, ttlMs, now = { 1_000L + ttlMs - 1 },
        ) {
            fetches++
            "fresh"
        }

        assertEquals("cached", result)
        assertEquals(0, fetches)
        assertEquals(writesBefore, cache.writes)
    }

    @Test
    fun fetchesAgainExactlyAtTtl() = runBlocking {
        val cache = MemoryEntityCache(now = { 1_000L })
        cache.write("k", serializer, "cached")
        var fetches = 0

        val result = cache.cachedOrFetch(
            "k", serializer, ttlMs, now = { 1_000L + ttlMs },
        ) {
            fetches++
            "fresh"
        }

        assertEquals("fresh", result)
        assertEquals(1, fetches)
        assertEquals("fresh", cache.read("k", serializer)?.data)
    }

    @Test
    fun forceRefreshFetchesEvenWithinTtl() = runBlocking {
        val cache = MemoryEntityCache(now = { 1_000L })
        cache.write("k", serializer, "cached")
        var fetches = 0

        val result = cache.cachedOrFetch(
            "k", serializer, ttlMs, forceRefresh = true, now = { 1_000L },
        ) {
            fetches++
            "fresh"
        }

        assertEquals("fresh", result)
        assertEquals(1, fetches)
        assertEquals("fresh", cache.read("k", serializer)?.data)
    }

    @Test
    fun fetchFailurePropagatesAndDoesNotWrite() = runBlocking {
        val cache = MemoryEntityCache(now = { 1_000L })
        cache.write("k", serializer, "cached")
        val writesBefore = cache.writes

        var caught: IllegalStateException? = null
        try {
            cache.cachedOrFetch(
                "k", serializer, ttlMs, now = { 1_000L + ttlMs },
            ) {
                throw IllegalStateException("boom")
            }
        } catch (e: IllegalStateException) {
            caught = e
        }

        assertNotNull(caught)
        assertEquals("boom", caught?.message)
        assertEquals(writesBefore, cache.writes)
        assertEquals("cached", cache.read("k", serializer)?.data)
    }

    @Test
    fun fetchesAndWritesOnMiss() = runBlocking {
        val cache = MemoryEntityCache(now = { 1_000L })
        var fetches = 0

        val result = cache.cachedOrFetch("k", serializer, ttlMs, now = { 1_000L }) {
            fetches++
            "fresh"
        }

        assertEquals("fresh", result)
        assertEquals(1, fetches)
        assertEquals("fresh", cache.read("k", serializer)?.data)
    }
}
