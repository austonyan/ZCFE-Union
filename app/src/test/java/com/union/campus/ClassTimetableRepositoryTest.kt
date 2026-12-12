package com.union.campus

import com.union.campus.core.AppError
import com.union.campus.data.repo.ClassTimetableQueries
import com.union.campus.data.repo.classTimetableCacheKey
import com.union.campus.data.repo.parseClassTimetableEntries
import com.union.campus.data.repo.parseTimetableData
import com.union.campus.data.store.EntityCache
import com.union.campus.data.store.EntityStore
import com.union.campus.domain.ClassTimetableEntry
import com.union.campus.domain.TimetableData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** 只使用脱敏字段形状与 fake cache/request，不依赖账号、Android 或学校网络。 */
class ClassTimetableRepositoryTest {
    @Test
    fun parsesOfficialClassFieldsWithoutDerivingInternalCodeFromDisplayName() {
        val entries = parseClassTimetableEntries(fixture("class_timetable_classes.json"), "2025")

        assertEquals(
            listOf(
                ClassTimetableEntry("CLASS_A", "[DISPLAY_A]示例甲班", "2025"),
                ClassTimetableEntry("CLASS_B", "示例乙班", "2025"),
            ),
            entries,
        )
        assertFalse(entries.first().code == "DISPLAY_A")
        val serializer = ListSerializer(ClassTimetableEntry.serializer())
        assertEquals(entries, Json.decodeFromString(serializer, Json.encodeToString(serializer, entries)))
    }

    @Test
    fun toleratesAliasesNullFieldsAndDuplicateCodesButSkipsIncompleteRows() {
        val raw = json("""
            {"resultSet":[
              {"bjdm":" ","dm":"CLASS_A","bjmc":null,"mc":"示例甲班","fdyxm":"UNUSED_VALUE"},
              {"code":"CLASS_B","name":" 示例乙班 "},
              {"bjdm":"CLASS_A","bjmc":"重复班级"},
              {"bjmc":"无代码班级"},{"bjdm":"NO_NAME"},null,42
            ]}
        """)

        assertEquals(
            listOf(ClassTimetableEntry("CLASS_A", "示例甲班", "2025"), ClassTimetableEntry("CLASS_B", "示例乙班", "2025")),
            parseClassTimetableEntries(raw, "2025"),
        )
        listOf("""{"resultSet":[]}""", "{}", "[]", "null").forEach {
            assertTrue(parseClassTimetableEntries(json(it), "2025").isEmpty())
        }
    }

    @Test
    fun reusesTimetableParserForClassWeekAndEmptyWeek() {
        val data = parseTimetableData(fixture("class_timetable_week.json"), "20260", 10, "示例学期")

        assertEquals(10, data.week)
        assertEquals(20, data.maxWeek)
        assertEquals("2026-11-02", data.weekStart)
        assertEquals("示例学期", data.semesterName)
        assertEquals(7, data.days.size)
        val monday = data.days.first().cells
        assertEquals(listOf("示例课程乙", "示例课程甲"), monday.map { it.name })
        assertEquals(listOf(1, 5), monday.map { it.startSection })
        assertEquals(listOf(2, 6), monday.map { it.endSection })
        assertEquals("示例楼102", monday.first().location)

        val empty = parseTimetableData(json("""{"zc":"10","maxzc":"20","qssj":"2026-11-02","week1":[],"week2":[],"week3":[],"week4":[],"week5":[],"week6":[],"week7":[]}"""), "20260", 10)
        assertEquals(10, empty.week)
        assertTrue(empty.days.all { it.cells.isEmpty() })
        assertTrue(parseTimetableData(json("{}"), "20260", 10).days.all { it.cells.isEmpty() })
    }

    @Test
    fun requestsFullClassListWithConfirmedParametersAndCachesOnlyPublicFields() = runBlocking {
        val f = Fixture()
        f.response = json("""{"resultSet":[{"bjdm":"CLASS_A","bjmc":"示例班级","fdyxm":"UNUSED_VALUE","fdygh":"UNUSED_CODE","fdydh":"UNUSED_CONTACT"}]}""")

        val first = f.queries.classList("20260", "2025")
        assertEquals("getAllbj", f.calls.single().action)
        assertEquals(mapOf("xnxq" to "20260", "xn" to "2026", "xq" to "0", "nj" to "2025", "jstj" to ""), f.calls.single().params)
        assertEquals(setOf("jw.classes.20260.2025"), f.cache.values.keys)
        val cached = f.cache.values.values.single()
        assertFalse(cached.contains("fdy"))
        assertFalse(cached.contains("UNUSED_"))
        assertEquals(first, f.queries.classList("20260", "2025"))
        assertEquals(1, f.calls.size)

        f.queries.classList("20260", "2025", forceRefresh = true)
        f.queries.classList("20260", "2024")
        f.queries.classList("20261", "2025")
        assertEquals(4, f.calls.size)
        assertEquals(setOf("jw.classes.20260.2025", "jw.classes.20260.2024", "jw.classes.20261.2025"), f.cache.values.keys)
    }

    @Test
    fun cachesEmptyClassListAndRejectsInvalidGradeBeforeSendingARequest() = runBlocking {
        val f = Fixture()
        f.response = json("""{"resultSet":[]}""")
        assertTrue(f.queries.classList("20260", "2022").isEmpty())
        assertTrue(f.queries.classList("20260", "2022").isEmpty())
        assertEquals(1, f.calls.size)
        listOf("", "2025级", "25", "20X5").forEach { grade ->
            try {
                f.queries.classList("20260", grade)
                fail("Expected invalid grade to be rejected")
            } catch (_: AppError.Validation) {
                // Validation must happen before an accidental unfiltered all-grade query.
            }
        }
        assertEquals(1, f.calls.size)
    }

    @Test
    fun classCacheNeverReadsOrOverwritesMyTimetableAndIsolatesClassWeekAndSemester() = runBlocking {
        val f = Fixture()
        val personalKey = "jw.timetable.20260.w10"
        val personal = parseTimetableData(json("""{"zc":"10","qssj":"2026-09-07"}"""), "20260", 10)
        f.cache.write(personalKey, TimetableData.serializer(), personal)
        val personalSnapshot = f.cache.values.getValue(personalKey)

        val data = f.queries.timetableByClass("20260", 10, "CLASS_A")
        assertEquals("mycourseschedule", f.calls.single().action)
        assertEquals(mapOf("xnxq" to "20260", "week" to "10", "bjdm" to "CLASS_A"), f.calls.single().params)
        assertEquals("2026-11-02", data.weekStart)
        assertEquals("示例学期", data.semesterName)
        assertEquals(personalSnapshot, f.cache.values[personalKey])
        assertFalse(f.cache.readKeys.contains(personalKey))
        assertTrue(f.cache.values.containsKey("jw.timetable.20260.w10.bj.CLASS_A"))

        assertEquals(data, f.queries.timetableByClass("20260", 10, "CLASS_A"))
        assertEquals(1, f.calls.size)
        f.queries.timetableByClass("20260", 10, "CLASS_B")
        f.response = json("""{"zc":"11","qssj":"2026-11-09"}""")
        f.queries.timetableByClass("20260", 11, "CLASS_A")
        f.response = json("""{"zc":"10","qssj":"2027-03-01"}""")
        f.queries.timetableByClass("20261", 10, "CLASS_A")
        assertEquals(4, f.calls.size)
        assertEquals(5, f.cache.values.size)
        assertEquals(personalSnapshot, f.cache.values[personalKey])
        assertEquals(4, listOf(
            classTimetableCacheKey("20260", 10, "CLASS_A"),
            classTimetableCacheKey("20260", 10, "CLASS_B"),
            classTimetableCacheKey("20260", 11, "CLASS_A"),
            classTimetableCacheKey("20261", 10, "CLASS_A"),
        ).toSet().size)
    }

    @Test
    fun forceRefreshBypassesCacheAndImplicitWeekIsStoredUnderServerWeekOnly() = runBlocking {
        val f = Fixture()
        f.queries.timetableByClass("20260", 10, "CLASS_A")
        f.response = json("""{"zc":"10","qssj":"2026-11-03"}""")
        assertEquals("2026-11-03", f.queries.timetableByClass("20260", 10, "CLASS_A", forceRefresh = true).weekStart)
        f.response = json("""{"zc":"12","qssj":"2026-11-16"}""")
        assertEquals(12, f.queries.timetableByClass("20260", 0, "CLASS_A").week)
        assertFalse(f.calls.last().params.containsKey("week"))
        assertEquals("CLASS_A", f.calls.last().params["bjdm"])
        assertTrue(f.cache.values.containsKey("jw.timetable.20260.w12.bj.CLASS_A"))
        assertFalse(f.cache.values.containsKey("jw.timetable.20260.w0.bj.CLASS_A"))
        f.queries.timetableByClass("20260", 0, "CLASS_A")
        assertEquals(4, f.calls.size)
    }

    @Test
    fun blankClassCodeIsRejectedInsteadOfRequestingPersonalTimetable() = runBlocking {
        val f = Fixture()
        try {
            f.queries.timetableByClass("20260", 10, " ")
            fail("Expected blank class code to be rejected")
        } catch (_: AppError.Validation) {
            assertTrue(f.calls.isEmpty())
            assertTrue(f.cache.values.isEmpty())
        }
    }

    @Test
    fun propagatesNetworkUpstreamAuthAndCancellationWithoutOverwritingCaches() = runBlocking {
        listOf(
            AppError.Network("fixture unavailable"),
            AppError.Upstream("fixture failure"),
            AppError.AuthExpired(AppError.Module.JW),
            CancellationException("fixture cancelled"),
        ).forEach { failure ->
            val f = Fixture()
            f.response = fixture("class_timetable_classes.json")
            f.queries.classList("20260", "2025")
            f.response = fixture("class_timetable_week.json")
            f.queries.timetableByClass("20260", 10, "CLASS_A")
            val before = f.cache.values.toMap()
            f.failure = failure
            listOf<suspend () -> Any>(
                { f.queries.classList("20260", "2025", forceRefresh = true) },
                { f.queries.timetableByClass("20260", 10, "CLASS_A", forceRefresh = true) },
            ).forEach { query ->
                try {
                    query()
                    fail("Expected original failure")
                } catch (actual: Exception) {
                    assertSame(failure, actual)
                }
            }
            assertEquals(before, f.cache.values)
        }
    }

    @Test
    fun classTimetableReadPathHasNoAnchorOrSettingsWriteDependency() {
        // Check the production reader's bytecode as well as exercising it above. Its constructor
        // deliberately has no SettingsStore or anchor callback; a class qssj cannot change settings.
        val type = ClassTimetableQueries::class.java
        assertTrue(type.declaredConstructors.all { ctor ->
            ctor.parameterTypes.none { it.simpleName == "SettingsStore" }
        })
        val bytecode = requireNotNull(type.getResourceAsStream("ClassTimetableQueries.class"))
            .use { String(it.readBytes(), Charsets.ISO_8859_1) }
        assertFalse(bytecode.contains("SettingsStore"))
        assertFalse(bytecode.contains("saveWeekStart"))
        assertFalse(bytecode.contains("setFirstWeekStart"))
        assertFalse(bytecode.contains("first_week_start"))
    }

    @Test
    fun semesterLookupAuthFailurePropagatesWithoutCachingAPartialClassWeek() = runBlocking {
        val cache = MemoryCache()
        val failure = AppError.AuthExpired(AppError.Module.JW)
        val queries = ClassTimetableQueries(
            store = cache,
            request = { _, _ -> fixture("class_timetable_week.json") },
            semesterName = { throw failure },
        )

        try {
            queries.timetableByClass("20260", 10, "CLASS_A")
            fail("Expected semester lookup auth failure")
        } catch (actual: AppError.AuthExpired) {
            assertSame(failure, actual)
            assertTrue(cache.values.isEmpty())
        }
    }

    private data class Call(val action: String, val params: Map<String, String>)

    private class Fixture {
        val calls = mutableListOf<Call>()
        val cache = MemoryCache()
        var response: JsonElement = fixture("class_timetable_week.json")
        var failure: Exception? = null
        val queries = ClassTimetableQueries(
            store = cache,
            request = { action, params ->
                calls += Call(action, params)
                failure?.let { throw it }
                response
            },
            semesterName = { "示例学期" },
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
            ClassTimetableRepositoryTest::class.java.getResourceAsStream("/fixtures/$name"),
        ).bufferedReader().use { json(it.readText()) }
    }
}
