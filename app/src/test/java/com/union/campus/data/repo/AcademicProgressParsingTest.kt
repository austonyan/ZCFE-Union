package com.union.campus.data.repo

import com.union.campus.domain.AcademicProgressCalc
import com.union.campus.fixtureJson
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 当前修读统计与培养方案分开；真实分组匿名小样本和合成异常值分别注明来源。 */
class AcademicProgressParsingTest {
    @Test
    fun parsesDocumentedResultObjectAndPreservesCreditsAndFetchTime() {
        val data = parseAcademicProgressData(fixtureJson("/academic_progress/xqjs_documented_anonymous.json"), 42L)
        assertEquals("2024", data.gradeYearRaw)
        assertEquals("示例专业", data.majorRaw)
        assertEquals(42L, data.fetchedAt)
        val category = data.categories.single()
        assertEquals("必修", category.name)
        assertEquals("36", category.courseCountRaw)
        assertEquals(84.5, category.currentRequiredCredits, 0.0)
        assertEquals(84.5, category.obtainedCredits, 0.0)
        assertEquals(0.0, category.notObtainedCredits, 0.0)
        assertTrue(category.remainingCourses.isEmpty())
    }

    @Test
    fun probePreservesDynamicFourthCategoryAndEmptyCreditStrings() {
        val data = parseAcademicProgressData(fixtureJson("/academic_progress/xqjs_probe_anonymous.json"))
        assertEquals(listOf("必修", "限选", "任选", "环节"), data.categories.map { it.name })
        assertEquals(0.0, data.categories[2].currentRequiredCredits, 0.0)
        assertEquals(4.0, data.categories[2].obtainedCredits, 0.0)
        assertEquals(0.0, data.categories[2].notObtainedCredits, 0.0)
        assertEquals(93.5, AcademicProgressCalc.totalObtained(data), 0.0)
        assertEquals(89.5, AcademicProgressCalc.totalCurrentRequired(data), 0.0)
        assertEquals(0f, AcademicProgressCalc.obtainedFraction(data.categories[2]), 0f)
        assertTrue(data.categories.all { it.remainingCourses.isEmpty() })
    }

    @Test
    fun syntheticCurrentNotObtainedDetailsPreserveRawFieldsWithoutInventingGraduationRequirements() {
        val data = parseAcademicProgressData(fixtureJson("/academic_progress/xqjs_synthetic_incomplete.json"))
        assertEquals(listOf("专业必修", "环节", "拓展"), data.categories.map { it.name })
        val category = data.categories.first()
        assertEquals("36", category.courseCountRaw)
        assertEquals(80.5, category.obtainedCredits, 0.0)
        assertEquals(84.5, AcademicProgressCalc.currentRequiredCredits(category), 0.0)
        val courses = category.remainingCourses
        assertEquals(listOf("SYN-OLD", "SYN-NOW", "SYN-NEXT", "SYN-ELECTIVE"), courses.map { it.code })
        assertEquals("合成课程甲", courses.first().name)
        assertEquals("", courses.first().category) // 父类别回退属于计算层，不伪造上游字段。
        assertEquals("20251", courses.first().suggestedTermRaw)
        assertEquals("3.0", courses.first().raw["xf"])
        assertEquals("匿名合成", courses.first().raw["bz"])
        assertFalse(courses.first().raw.containsKey("optional"))
        assertEquals(4.0, courses[1].credits, 0.0)
        assertEquals("2026学年第一学期", courses[1].suggestedTermRaw)
        assertEquals("2026-2027-2", courses[2].suggestedTermRaw)
        assertEquals(0.0, courses.last().credits, 0.0)
        assertEquals(1, AcademicProgressCalc.overdueRequired(data, AcademicProgressCalc.termIndexFromDm("20260")!!).count)
        assertTrue(data.categories.drop(1).all { it.currentRequiredCredits == 0.0 && it.obtainedCredits == 0.0 && it.notObtainedCredits == 0.0 })
        assertTrue(data.categories.last().remainingCourses.isEmpty())
    }

    @Test
    fun creditStringsAcceptOrdinaryFiniteNonNegativeDecimalAndDirtyInputsBecomeZero() {
        listOf("", " ", "-1", "1,000", "NaN", "Infinity", "1e3", "3学分", "--", "9".repeat(400)).forEach { dirty ->
            val encoded = JsonPrimitive(dirty).toString()
            val data = parseAcademicProgressData(Json.parseToJsonElement(
                """{"result":{"xdqk":[{"lb":"必修","dqyxxf":$encoded,"dqyhxf":$encoded,"dqwhxf":$encoded,"hxxdkc":[{"kcmc":"合成课","xf":$encoded}]}]}}""",
            ))
            val category = data.categories.single()
            assertEquals(dirty, 0.0, category.currentRequiredCredits, 0.0)
            assertEquals(dirty, 0.0, category.obtainedCredits, 0.0)
            assertEquals(dirty, 0.0, category.notObtainedCredits, 0.0)
            assertEquals(dirty, 0.0, category.remainingCourses.single().credits, 0.0)
        }
        val numeric = parseAcademicProgressData(Json.parseToJsonElement(
            """{"result":{"xdqk":[{"lb":"必修","dqyxxf":4.5,"dqyhxf":" 3.5 ","dqwhxf":null}]}}""",
        )).categories.single()
        assertEquals(4.5, numeric.currentRequiredCredits, 0.0)
        assertEquals(3.5, numeric.obtainedCredits, 0.0)
        assertEquals(0.0, numeric.notObtainedCredits, 0.0)
    }

    @Test
    fun onlyXdqkArrayIsUsedAndNonObjectElementsDoNotCrashParsing() {
        val data = parseAcademicProgressData(Json.parseToJsonElement(
            """{"result":{"other":[{"lb":"不是进展"}],"xdqk":[null,"broken",{"lb":"环节","hxxdkc":[{"kcmc":{},"xf":5},{"kch":"SYN-CODE","xf":2}]}]}}""",
        ))
        assertEquals("环节", data.categories.single().name)
        val course = data.categories.single().remainingCourses.single()
        assertEquals("SYN-CODE", course.code)
        assertEquals("", course.name)
        assertTrue(parseAcademicProgressData(Json.parseToJsonElement("{\"result\":{\"other\":[]}} ")).categories.isEmpty())
        assertTrue(parseAcademicProgressData(Json.parseToJsonElement("{\"result\":null}")).categories.isEmpty())
    }

    @Test
    fun missingUserIdEmptyResponseIsAnEmptyPlanNotEvidenceThatTheSchoolHasNoPlan() {
        assertTrue(parseTrainingPlanCourses(fixtureJson("/academic_progress/pyfa_missing_user_id_empty.json")).isEmpty())
        listOf("null", "[]", "{}", "{\"resultSet\":[]}", "{\"resultSet\":null}").forEach {
            assertTrue(it, parseTrainingPlanCourses(Json.parseToJsonElement(it)).isEmpty())
        }
    }

    @Test
    fun officialGroupedPlanInheritsParentTermAndReadsPracticeNamesAndCategories() {
        val courses = parseTrainingPlanCourses(fixtureJson("/academic_progress/pyfa_grouped_anonymous.json"))
        assertEquals(4, courses.size)
        assertTrue(courses.all { it.code.isEmpty() })
        assertEquals("示例理论必修甲", courses[0].name)
        assertEquals(3.5, courses[0].credits, 0.0)
        assertEquals("公共课/必修课", courses[0].category)
        assertEquals("2024-2025学年第一学期", courses[0].suggestedTermRaw)
        assertEquals("公共课/限选课", courses[1].category)
        assertEquals(courses[0].suggestedTermRaw, courses[1].suggestedTermRaw)
        assertEquals("2024-2025学年第三学期", courses[2].suggestedTermRaw)
        assertEquals(AcademicProgressCalc.termIndexFromDm("20242"), AcademicProgressCalc.suggestedTermIndex(courses[2].suggestedTermRaw))
        assertEquals("示例实践环节", courses[3].name)
        assertEquals("集中实践", courses[3].category)
        assertEquals(2.0, courses[3].credits, 0.0)
        assertEquals("2024-2025学年第一学期", courses[3].suggestedTermRaw)
        // 理论课（llkc）与实践环节（sjhj）须可区分：页面只给理论课打已修标记。
        assertTrue(courses.take(3).none { it.isPractice })
        assertTrue(courses[3].isPractice)
    }

    @Test
    fun groupedPlanUsesParentRelativeTermIgnoresUnconfirmedCodesAndSkipsMalformedRows() {
        val courses = parseTrainingPlanCourses(fixtureJson("/academic_progress/pyfa_synthetic_edge_cases.json"))
        assertEquals(6, courses.size)
        assertTrue(courses.all { it.code.isEmpty() })
        assertEquals("合成相对必修", courses[0].name)
        assertEquals("第4学期", courses[0].suggestedTermRaw) // 不取子行的冲突 xnxq。
        assertEquals(AcademicProgressCalc.termIndexFromDm("20250"), AcademicProgressCalc.suggestedTermIndex(courses[0].suggestedTermRaw, "2024"))
        assertEquals(3.0, courses[0].credits, 0.0)
        assertEquals(0.0, courses[1].credits, 0.0)
        assertEquals("", courses[2].category)
        assertEquals(0.0, courses[2].credits, 0.0)
        assertEquals("合成未知学期", courses[3].name)
        assertEquals("", courses[3].suggestedTermRaw) // 父组缺失时不能猜子行或入学年。
        assertEquals("合成必修实践", courses[4].name)
        assertTrue(courses[4].isPractice)
        assertTrue(courses.take(4).none { it.isPractice })
        assertEquals("实践必修", courses[4].category)
        assertEquals(2.5, courses[4].credits, 0.0)
        assertEquals("第3学期", courses[4].suggestedTermRaw)
        assertEquals(0.0, courses[5].credits, 0.0)
        assertFalse(courses.any { it.name == "不应解析" || it.name == "缺环节名称不取理论别名" })
    }

    @Test
    fun oldGuessedFlatShapeAndUnrelatedArraysAreNotSilentlyAcceptedAsOfficialPlan() {
        listOf(
            """{"result":[{"kcmc":"旧猜测扁平行","xf":"3"}]}""",
            """{"resultSet":{"llkc":[{"kcmc":"不在kc子数组","xf":"3"}],"sjhj":[]}}""",
            """{"metadata":[{"xq":"20240","kc":[{"kcmc":"不应读取"}]}]}""",
        ).forEach { assertTrue(parseTrainingPlanCourses(Json.parseToJsonElement(it)).isEmpty()) }
    }
}
