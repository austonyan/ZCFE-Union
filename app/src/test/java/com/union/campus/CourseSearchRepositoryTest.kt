package com.union.campus

import com.union.campus.core.AppError
import com.union.campus.data.remote.jw.CourseSearchRequests
import com.union.campus.data.remote.jw.JwClient
import com.union.campus.data.remote.jw.escapeCourseSearchKeyword
import com.union.campus.data.repo.CourseSearchQueries
import com.union.campus.data.repo.escapeForLegacyH5
import com.union.campus.data.repo.parseAdministrativeClassEntries
import com.union.campus.data.repo.parseCourseSearchEntries
import com.union.campus.domain.AdministrativeClassEntry
import com.union.campus.domain.CourseSearchEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** 匿名构造数据 + 与 ClassTimetableRepositoryTest 相同的 fake request 模式，不接账号或网络。 */
class CourseSearchRepositoryTest {
    @Test
    fun mapsConfirmedTeachingClassFieldsAndTreatsHbrsAsCombinedStudentCount() {
        val entries = parseCourseSearchEntries(fixture("course_search_teaching_classes.json"))

        assertEquals(10, entries.size)
        assertEquals(
            CourseSearchEntry(
                courseName = "示例课程甲",
                teacher = "示例教师甲",
                teachingClassCode = "TEACHING_A",
                teachingClassName = "示例教学甲班",
                combinedStudentCount = "80",
                location = "示例楼101",
                sections = "周一第1-2节",
                courseCode = "COURSE_A",
                courseId = "COURSE_ID_A",
                combinedClassNames = "示例行政甲班;示例行政乙班",
            ),
            entries.first(),
        )
        assertEquals("0", entries[2].combinedStudentCount)
        val fields = Json.parseToJsonElement(
            Json.encodeToString(CourseSearchEntry.serializer(), entries.first()),
        ).jsonObject.keys
        assertFalse(fields.any { it.contains("remain", ignoreCase = true) || it.contains("capacity", ignoreCase = true) })
        assertEquals(entries, roundTrip(entries))
    }

    @Test
    fun keepsTeachingClassRowsEvenWhenCourseOrTeacherMatchesAndDoesNotInventDeduplicationRules() {
        val raw = json("""
            {"resultSet":[
              {"skbj":"TEACHING_A","kcmc":"示例课程甲","ls":"示例教师甲","jc":"周一第1-2节"},
              {"skbj":"TEACHING_B","kcmc":"示例课程甲","ls":"示例教师甲","jc":"周二第3-4节"},
              {"skbj":"TEACHING_A","kcmc":"示例课程甲","ls":"示例教师甲","jc":"周三第5-6节"}
            ]}
        """)

        val entries = parseCourseSearchEntries(raw)
        assertEquals(listOf("TEACHING_A", "TEACHING_B", "TEACHING_A"), entries.map { it.teachingClassCode })
        assertEquals(3, entries.map { it.sections }.distinct().size)
    }

    @Test
    fun skipsMissingTeachingClassCodesAndNeverConvertsNestedObjectsIntoDisplayStrings() {
        val raw = json("""
            {"resultSet":[
              {"skbj":" TEACHING_A ","kcmc":null,"ls":{"yhdm":"UNUSED_NESTED_ID"},"skbjmc":[],"hbrs":0},
              {"skbj":"TEACHING_B","kcmc":" 示例课程乙 ","teacher":"不接受猜测别名"},
              {"skbj":" "},{"skbj":null},{"bjdm":"ADMIN_A"},{"skbj":{"code":"UNUSED_ID"}},null,42
            ]}
        """)

        val entries = parseCourseSearchEntries(raw)
        assertEquals(listOf("TEACHING_A", "TEACHING_B"), entries.map { it.teachingClassCode })
        assertEquals("", entries.first().courseName)
        assertEquals("", entries.first().teacher)
        assertEquals("", entries.first().teachingClassName)
        assertEquals("0", entries.first().combinedStudentCount)
        assertEquals("示例课程乙", entries.last().courseName)
        assertEquals("", entries.last().teacher)
    }

    @Test
    fun doesNotReadMetadataArraysAsSearchResultsOrAdministrativeClasses() {
        listOf(
            fixture("course_search_empty_page.json"),
            json("{}"),
            json("null"),
            json("""{"metadata":[{"skbj":"UNUSED_TEACHING","bjdm":"UNUSED_ADMIN","bjmc":"无关班级"}]}"""),
            json("""{"resultSet":{},"other":[{"skbj":"UNUSED_TEACHING","bjdm":"UNUSED_ADMIN","bjmc":"无关班级"}]}"""),
        ).forEach { raw ->
            assertTrue(parseCourseSearchEntries(raw).isEmpty())
            assertTrue(parseAdministrativeClassEntries(raw).isEmpty())
        }
    }

    @Test
    fun requestsCxnrNotCsWithLegacyEscapeAndFixedTenRowPages() = runBlocking {
        val f = Fixture()

        f.queries.searchTeachingClasses("20260", "  示例课程甲  ", page = 2)

        val call = f.calls.single()
        assertEquals("getckkb", call.action)
        assertEquals(
            mapOf(
                "xnxq" to "20260", "xn" to "2026", "xq" to "0", "page" to "2", "pageSize" to "10",
                "cxnr" to "%u793A%u4F8B%u8BFE%u7A0B%u7532",
            ),
            call.params,
        )
        assertFalse(call.params.containsKey("cs"))
        assertFalse(call.params.containsKey("xq_m"))
    }

    @Test
    fun courseAndTeacherNamesUseTheSameSingleKeywordParameter() = runBlocking {
        val f = Fixture()

        f.queries.searchTeachingClasses("20261", "示例课程甲")
        f.queries.searchTeachingClasses("20261", "示例教师甲")

        assertEquals(listOf("1", "1"), f.calls.map { it.params["page"] })
        assertEquals(listOf("1", "1"), f.calls.map { it.params["xq"] })
        assertEquals(listOf("2026", "2026"), f.calls.map { it.params["xn"] })
        assertTrue(f.calls.all { it.params.keys == setOf("xnxq", "xn", "xq", "page", "pageSize", "cxnr") })
        assertEquals("%u793A%u4F8B%u6559%u5E08%u7532", f.calls.last().params["cxnr"])
    }

    @Test
    fun legacyEscapeMatchesExistingConventionIncludingReservedLatinAndSurrogateCharacters() {
        val value = "A&B=甲 乙%+/@_.*-é😀"
        val expected = "A%26B%3D%u7532%20%u4E59%25+/@_.*-%E9%uD83D%uDE00"

        assertEquals(expected, escapeCourseSearchKeyword(value))
        assertEquals(escapeForLegacyH5(value), escapeCourseSearchKeyword(value))
        assertFalse(escapeCourseSearchKeyword(value).contains("&"))
        assertFalse(escapeCourseSearchKeyword(value).contains("="))
    }

    @Test
    fun blankKeywordsShortCircuitBothRepositoryAndClientRequestPaths() = runBlocking {
        val f = Fixture()
        f.failure = AppError.Network("must not request")

        listOf("", " ", "\t\n", "\u3000").forEach { keyword ->
            assertTrue(f.queries.searchTeachingClasses("", keyword, page = 0).isEmpty())
            assertTrue(parseCourseSearchEntries(f.requests.searchTeachingClasses("", keyword, page = 0)).isEmpty())
            assertTrue(parseCourseSearchEntries(JwClient().searchTeachingClasses("", keyword, page = 0)).isEmpty())
        }
        assertTrue(f.calls.isEmpty())
    }

    @Test
    fun rejectsNonPositivePagesBeforeSendingRequests() = runBlocking {
        val f = Fixture()
        listOf(0, -1).forEach { page ->
            listOf<suspend () -> Any>(
                { f.queries.searchTeachingClasses("20260", "示例课程甲", page) },
                { f.requests.searchTeachingClasses("20260", "示例课程甲", page) },
            ).forEach { query ->
                try {
                    query()
                    fail("Expected invalid page to be rejected")
                } catch (_: AppError.Validation) {
                    assertTrue(f.calls.isEmpty())
                }
            }
        }
    }

    @Test
    fun returnsEachRequestedPageAndUsesAnEmptyNextPageAsTheOnlyEndSignal() = runBlocking {
        val f = Fixture()
        f.responseFor = { call ->
            when (call.params["page"]) {
                "1" -> fixture("course_search_teaching_classes.json")
                "2" -> json("""{"resultSet":[{"skbj":"TEACHING_NEXT","kcmc":"示例课程甲","page":"2"}]}""")
                else -> fixture("course_search_empty_page.json")
            }
        }

        val first = f.queries.searchTeachingClasses("20260", "示例课程甲", 1)
        val second = f.queries.searchTeachingClasses("20260", "示例课程甲", 2)
        val third = f.queries.searchTeachingClasses("20260", "示例课程甲", 3)

        assertEquals(10, first.size)
        assertEquals(listOf("TEACHING_NEXT"), second.map { it.teachingClassCode })
        assertTrue(third.isEmpty())
        assertEquals(11, (first + second).size)
        assertEquals(listOf("1", "2", "3"), f.calls.map { it.params["page"] })
        assertTrue(f.calls.all { it.params["pageSize"] == "10" })
        assertEquals(3, f.calls.size) // No speculative next-page request or auto-fetch of all pages.
    }

    @Test
    fun expandsUsingSearchSkbjAndSemesterTermUnderXqMThenReturnsEveryAdministrativeClass() = runBlocking {
        val f = Fixture()
        val searchEntry = f.queries.searchTeachingClasses("20261", "示例课程甲").first()
        f.response = fixture("course_search_administrative_classes.json")

        val classes = f.queries.classesByTeachingClass("20261", searchEntry.teachingClassCode)

        assertEquals("gethbbj", f.calls.last().action)
        assertEquals(
            mapOf("xnxq" to "20261", "xn" to "2026", "xq_m" to "1", "skbjdm" to "TEACHING_A"),
            f.calls.last().params,
        )
        assertFalse(f.calls.last().params.containsKey("xq"))
        assertFalse(f.calls.last().params.containsKey("bjdm"))
        assertEquals(
            listOf(AdministrativeClassEntry("ADMIN_A", "[DISPLAY_A]示例行政甲班"), AdministrativeClassEntry("ADMIN_B", "示例行政乙班")),
            classes,
        )
        assertFalse(classes.first().code == "DISPLAY_A")
        val serializer = ListSerializer(AdministrativeClassEntry.serializer())
        assertEquals(classes, Json.decodeFromString(serializer, Json.encodeToString(serializer, classes)))
    }

    @Test
    fun administrativeClassParserDeduplicatesCodesAndSkipsIncompleteRows() {
        val raw = json("""
            {"resultSet":[
              {"bjdm":" ADMIN_A ","bjmc":" 示例甲班 "},
              {"bjdm":"ADMIN_A","bjmc":"重复班级"},
              {"bjdm":"ADMIN_B","bjmc":"示例乙班"},
              {"bjdm":" "},{"bjmc":"无代码班级"},{"bjdm":"ADMIN_C","bjmc":null},
              {"bjdm":"ADMIN_D","bjmc":{"yhdm":"UNUSED_NESTED_ID"}},null,42
            ]}
        """)

        assertEquals(
            listOf(AdministrativeClassEntry("ADMIN_A", "示例甲班"), AdministrativeClassEntry("ADMIN_B", "示例乙班")),
            parseAdministrativeClassEntries(raw),
        )
    }

    @Test
    fun stripsPersonalAndUnrelatedFieldsFromBothModelsRatherThanKeepingRawResponses() {
        val searchRaw = json("""
            {"resultSet":[{"skbj":"TEACHING_A","kcmc":"示例课程甲","ls":"示例教师甲",
              "jsdm":"UNUSED_TEACHER_ID","yhdm":"UNUSED_PERSON_ID","fdyxm":"UNUSED_PERSON_NAME","page":"8"}]}
        """)
        val classRaw = json("""
            {"resultSet":[{"bjdm":"ADMIN_A","bjmc":"示例行政甲班","yhdm":"UNUSED_PERSON_ID",
              "fdygh":"UNUSED_PERSON_CODE","fdyxm":"UNUSED_PERSON_NAME","fdydh":"UNUSED_CONTACT"}]}
        """)
        val search = Json.encodeToString(ListSerializer(CourseSearchEntry.serializer()), parseCourseSearchEntries(searchRaw))
        val classes = Json.encodeToString(ListSerializer(AdministrativeClassEntry.serializer()), parseAdministrativeClassEntries(classRaw))

        listOf(search, classes).forEach { encoded ->
            assertFalse(encoded.contains("UNUSED_"))
            assertFalse(encoded.contains("yhdm"))
            assertFalse(encoded.contains("fdy"))
            assertFalse(encoded.contains("jsdm"))
            assertFalse(encoded.contains("raw"))
            assertFalse(encoded.contains("page"))
        }
        assertEquals(setOf("code", "name"), Json.parseToJsonElement(classes).jsonArray.single().jsonObject.keys)
    }

    @Test
    fun rejectsBlankTeachingClassCodesBeforeSendingRequests() = runBlocking {
        val f = Fixture()
        listOf<suspend () -> Any>(
            { f.queries.classesByTeachingClass("20260", " ") },
            { f.requests.classesByTeachingClass("20260", " ") },
            { JwClient().classesByTeachingClass("20260", " ") },
        ).forEach { query ->
            try {
                query()
                fail("Expected blank teaching class code to be rejected")
            } catch (_: AppError.Validation) {
                assertTrue(f.calls.isEmpty())
            }
        }
    }

    @Test
    fun repeatedSearchAndExpansionAlwaysRequestAndNeverStoreKeywordOrResponseState() = runBlocking {
        val f = Fixture()

        f.queries.searchTeachingClasses("20260", "示例课程甲")
        f.response = fixture("course_search_empty_page.json")
        assertTrue(f.queries.searchTeachingClasses("20260", "示例课程甲").isEmpty())
        f.response = fixture("course_search_administrative_classes.json")
        assertEquals(2, f.queries.classesByTeachingClass("20260", "TEACHING_A").size)
        f.response = fixture("course_search_empty_page.json")
        assertTrue(f.queries.classesByTeachingClass("20260", "TEACHING_A").isEmpty())
        assertEquals(listOf("getckkb", "getckkb", "gethbbj", "gethbbj"), f.calls.map { it.action })

        listOf(CourseSearchQueries::class.java, CourseSearchRequests::class.java).forEach { type ->
            assertTrue(type.declaredFields.filterNot { java.lang.reflect.Modifier.isStatic(it.modifiers) }
                .all { it.type.name.startsWith("kotlin.jvm.functions.Function") })
            val bytecode = requireNotNull(type.getResourceAsStream("${type.simpleName}.class"))
                .use { String(it.readBytes(), Charsets.ISO_8859_1) }
            listOf("EntityCache", "EntityStore", "SettingsStore", "saveWeekStart", "setFirstWeekStart").forEach { forbidden ->
                assertFalse(bytecode.contains(forbidden))
            }
        }
    }

    @Test
    fun propagatesNetworkUpstreamAuthConfigAndCancellationErrorsUnchanged() = runBlocking {
        listOf(
            AppError.Network("anonymous fixture unavailable"),
            AppError.Upstream("anonymous fixture failure"),
            AppError.AuthExpired(AppError.Module.JW),
            AppError.ConfigMissing("anonymous configuration missing"),
            CancellationException("anonymous fixture cancelled"),
        ).forEach { failure ->
            val f = Fixture()
            f.failure = failure
            listOf<suspend () -> Any>(
                { f.queries.searchTeachingClasses("20260", "示例课程甲") },
                { f.queries.classesByTeachingClass("20260", "TEACHING_A") },
            ).forEach { query ->
                try {
                    query()
                    fail("Expected original failure")
                } catch (actual: Exception) {
                    assertSame(failure, actual)
                }
            }
            assertEquals(2, f.calls.size)
        }
    }

    private data class Call(val action: String, val params: Map<String, String>)

    private class Fixture {
        val calls = mutableListOf<Call>()
        var response: JsonElement = fixture("course_search_teaching_classes.json")
        var responseFor: ((Call) -> JsonElement)? = null
        var failure: Exception? = null
        val requests = CourseSearchRequests { action, params ->
            val call = Call(action, params)
            calls += call
            failure?.let { throw it }
            responseFor?.invoke(call) ?: response
        }
        val queries = CourseSearchQueries(
            search = requests::searchTeachingClasses,
            expand = requests::classesByTeachingClass,
        )
    }

    private companion object {
        fun json(raw: String): JsonElement = Json.parseToJsonElement(raw.trimIndent())
        fun fixture(name: String): JsonElement = requireNotNull(
            CourseSearchRepositoryTest::class.java.getResourceAsStream("/fixtures/$name"),
        ).bufferedReader().use { json(it.readText()) }

        fun roundTrip(entries: List<CourseSearchEntry>): List<CourseSearchEntry> {
            val serializer = ListSerializer(CourseSearchEntry.serializer())
            return Json.decodeFromString(serializer, Json.encodeToString(serializer, entries))
        }
    }
}
