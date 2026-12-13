package com.union.campus

import com.union.campus.core.AppError
import com.union.campus.data.remote.jw.JwClient
import com.union.campus.data.remote.jw.SchoolCalendarRequests
import com.union.campus.data.repo.SchoolCalendarQueries
import com.union.campus.data.repo.parseSchoolCalendar
import com.union.campus.data.repo.schoolCalendarCacheKey
import com.union.campus.data.store.EntityCache
import com.union.campus.data.store.EntityStore
import com.union.campus.domain.SchoolCalendar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** 匿名 fixture 按探针键名构造（日期为合成值）+ fake request/cache，不接账号或网络。 */
class SchoolCalendarRepositoryTest {
    @Test
    fun mapsConfirmedTopLevelFieldsFromProbeShape() {
        val calendar = parseSchoolCalendar(fixture("school_calendar.json"), "20260", fetchedAt = 42L)

        assertEquals(
            SchoolCalendar(
                semesterDm = "20260",
                classStartDate = "2026-09-01",
                classEndDate = "2027-01-16",
                holidayStartDate = "2027-01-17",
                holidayEndDate = "2027-01-25",
                totalWeeks = 20,
                note = "示例备注：寒假时间以学校通知为准",
                fetchedAt = 42L,
            ),
            calendar,
        )
        assertFalse(calendar.isEmpty)
        val serializer = SchoolCalendar.serializer()
        assertEquals(calendar, Json.decodeFromString(serializer, Json.encodeToString(serializer, calendar)))
    }

    @Test
    fun normalizesNullBlankMissingAndNestedValuesToEmptyFields() {
        val raw = json(
            """
            {"skksrq":null,"skjsrq":" ","jqksrq":"null","jqjsrq":{"nested":"UNUSED"},"zcks":null,"bz":["UNUSED"]}
            """,
        )
        val calendar = parseSchoolCalendar(raw, "20261", fetchedAt = 7L)

        assertEquals(SchoolCalendar(semesterDm = "20261", fetchedAt = 7L), calendar)
        assertTrue(calendar.isEmpty)
        listOf("{}", "null", "[]").forEach {
            assertTrue(parseSchoolCalendar(json(it), "20261").isEmpty)
        }
        // 顶层键优先于包裹层；无顶层键时才回落到 result 对象。
        val wrapped = json("""{"result":{"skksrq":"2026-09-01","zcks":"18"}}""")
        assertEquals("2026-09-01", parseSchoolCalendar(wrapped, "20260").classStartDate)
        assertEquals(18, parseSchoolCalendar(wrapped, "20260").totalWeeks)
        val topLevelWins = json("""{"skksrq":"2026-09-01","result":{"skksrq":"UNUSED_DATE","zcks":99}}""")
        val parsed = parseSchoolCalendar(topLevelWins, "20260")
        assertEquals("2026-09-01", parsed.classStartDate)
        assertEquals(0, parsed.totalWeeks)
    }

    @Test
    fun toleratesZcksAsNumberOrNumericStringAndNormalizesInvalidValuesToZero() {
        val valid = listOf(
            "20" to 20,
            "\"20\"" to 20,
            "\" 20 \"" to 20,
            "20.0" to 20,
            "\"20.0\"" to 20,
            "0" to 0,
        )
        valid.forEach { (raw, expected) ->
            assertEquals(
                "zcks=$raw",
                expected,
                parseSchoolCalendar(json("""{"zcks":$raw}"""), "20260").totalWeeks,
            )
        }
        val invalid = listOf("null", "\"\"", "\"abc\"", "\"20.5\"", "-3", "true", "\"20周\"")
        invalid.forEach { raw ->
            assertEquals(
                "zcks=$raw",
                0,
                parseSchoolCalendar(json("""{"zcks":$raw}"""), "20260").totalWeeks,
            )
        }
    }

    @Test
    fun requestsGetxlWithSemesterSplitFromDmAndCachesPerSemester() = runBlocking {
        val f = Fixture()

        val first = f.queries.schoolCalendar("20261")
        assertEquals("20261", first.semesterDm)
        assertEquals("getxl", f.calls.single().action)
        assertEquals(
            mapOf("xnxq" to "20261", "xn" to "2026", "xq" to "1"),
            f.calls.single().params,
        )
        assertEquals(setOf(schoolCalendarCacheKey("20261")), f.cache.values.keys)

        assertEquals(first, f.queries.schoolCalendar("20261"))
        assertEquals(1, f.calls.size)

        val refreshed = f.queries.schoolCalendar("20261", forceRefresh = true)
        assertEquals(2, f.calls.size)

        f.queries.schoolCalendar("20260")
        assertEquals(3, f.calls.size)
        assertEquals(mapOf("xnxq" to "20260", "xn" to "2026", "xq" to "0"), f.calls.last().params)
        assertEquals(
            setOf(schoolCalendarCacheKey("20261"), schoolCalendarCacheKey("20260")),
            f.cache.values.keys,
        )
        assertEquals(refreshed, f.queries.cached("20261"))
        assertNull(f.queries.cached("20262"))
        assertNull(f.queries.cached(""))
    }

    @Test
    fun cacheKeyIsolatesSemestersAndIgnoresCachedDataWithMismatchedDm() = runBlocking {
        val f = Fixture()
        val personalKey = "jw.timetable.20260.w10"
        f.cache.write(personalKey, SchoolCalendar.serializer(), SchoolCalendar(semesterDm = "20260"))
        val personalSnapshot = f.cache.values.getValue(personalKey)

        // 缓存里躺着别的学期的校历时不能当成本学期快照直接返回。
        f.cache.write(
            schoolCalendarCacheKey("20260"),
            SchoolCalendar.serializer(),
            SchoolCalendar(semesterDm = "20261", totalWeeks = 99),
        )
        val data = f.queries.schoolCalendar("20260")

        assertEquals("20260", data.semesterDm)
        assertEquals(20, data.totalWeeks)
        assertEquals(1, f.calls.size)
        assertEquals(personalSnapshot, f.cache.values[personalKey])
        assertFalse(f.cache.readKeys.contains(personalKey))
        assertFalse(schoolCalendarCacheKey("20260") == schoolCalendarCacheKey("20261"))
    }

    @Test
    fun blankSemesterIsRejectedBeforeSendingRequests() = runBlocking {
        val f = Fixture()
        listOf("", " ").forEach { dm ->
            listOf<suspend () -> Any>(
                { f.queries.schoolCalendar(dm) },
                { f.requests.schoolCalendar(dm) },
                { JwClient().schoolCalendar(dm) },
            ).forEach { query ->
                try {
                    query()
                    fail("Expected blank semester to be rejected")
                } catch (_: AppError.Validation) {
                    assertTrue(f.calls.isEmpty())
                }
            }
        }
        assertTrue(f.cache.values.isEmpty())
    }

    @Test
    fun propagatesFailuresUnchangedWithoutOverwritingCachedCalendar() = runBlocking {
        listOf(
            AppError.Network("fixture unavailable"),
            AppError.Upstream("fixture failure"),
            AppError.AuthExpired(AppError.Module.JW),
            CancellationException("fixture cancelled"),
        ).forEach { failure ->
            val f = Fixture()
            f.queries.schoolCalendar("20261")
            val before = f.cache.values.toMap()
            f.failure = failure
            try {
                f.queries.schoolCalendar("20261", forceRefresh = true)
                fail("Expected original failure")
            } catch (actual: Exception) {
                assertSame(failure, actual)
            }
            assertEquals(before, f.cache.values)
        }
    }

    private data class Call(val action: String, val params: Map<String, String>)

    private class Fixture {
        val calls = mutableListOf<Call>()
        val cache = MemoryCache()
        var response: JsonElement = fixture("school_calendar.json")
        var failure: Exception? = null
        val requests = SchoolCalendarRequests { action, params ->
            calls += Call(action, params)
            failure?.let { throw it }
            response
        }
        val queries = SchoolCalendarQueries(
            store = cache,
            request = { semesterDm -> requests.schoolCalendar(semesterDm) },
        )
    }

    private class MemoryCache : EntityCache {
        val values = linkedMapOf<String, String>()
        val readKeys = mutableListOf<String>()

        override fun <T> read(key: String, serializer: KSerializer<T>): EntityStore.Entry<T>? {
            readKeys += key
            return values[key]?.let { EntityStore.Entry(Json.decodeFromString(serializer, it), 1L) }
        }

        override fun <T> write(key: String, serializer: KSerializer<T>, data: T) {
            values[key] = Json.encodeToString(serializer, data)
        }

        override fun remove(key: String) { values.remove(key) }
        override fun removeByPrefix(prefix: String) { values.keys.removeAll { it.startsWith(prefix) } }
    }

    private companion object {
        fun json(raw: String): JsonElement = Json.parseToJsonElement(raw.trimIndent())
        fun fixture(name: String): JsonElement = requireNotNull(
            SchoolCalendarRepositoryTest::class.java.getResourceAsStream("/fixtures/$name"),
        ).bufferedReader().use { json(it.readText()) }
    }
}
