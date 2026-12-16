package com.union.campus

import com.union.campus.domain.AdministrativeClassEntry
import com.union.campus.domain.CourseSearchEntry
import com.union.campus.domain.ClassTimetableEntry
import com.union.campus.data.store.RecentClassTimetable
import com.union.campus.ui.common.UiFailure
import com.union.campus.ui.screens.study.ClassPickerSearchScope
import com.union.campus.ui.screens.study.ClassPickerSearchState
import com.union.campus.ui.screens.study.CoursePickerPageState
import com.union.campus.ui.screens.study.coursePickerDetail
import com.union.campus.ui.screens.study.coursePickerSelection
import com.union.campus.ui.screens.study.classPickerVisibleRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** 抽屉的纯内存状态；网络取消和 Compose 交互仍需设备走查。 */
class CoursePickerStateTest {
    private fun entry(name: String = "示例课程", code: String = "TEACHING_A") = CourseSearchEntry(
        courseName = name,
        teacher = "示例教师",
        teachingClassCode = code,
        teachingClassName = "示例教学班",
    )

    private fun searching() = ClassPickerSearchState()
        .changeScope(ClassPickerSearchScope.Courses)
        .changeQuery("示例课程")

    @Test
    fun scopeChangeClearsKeywordAndCoursePagesAndInvalidatesOldRequests() {
        val state = searching().let { it.completeCoursePage(it.revision, 1, listOf(entry())) }
        val changed = state.changeScope(ClassPickerSearchScope.Classes)

        assertEquals(ClassPickerSearchScope.Classes, changed.scope)
        assertEquals("", changed.query)
        assertEquals(CoursePickerPageState(), changed.courses)
        assertTrue(changed.revision > state.revision)
        val coursesAgain = changed.changeScope(ClassPickerSearchScope.Courses)
        assertEquals("", coursesAgain.query)
        assertEquals(CoursePickerPageState(), coursesAgain.courses)
    }

    @Test
    fun reopeningStartsWithClassScopeAndEmptyQuery() {
        val old = searching()
        val reopened = old.reset()

        assertEquals(ClassPickerSearchScope.Classes, reopened.scope)
        assertEquals("", reopened.query)
        assertEquals(CoursePickerPageState(), reopened.courses)
        assertTrue(reopened.revision > old.revision)
    }

    @Test
    fun changingKeywordDropsOldResultsAndStaleSuccessAndFailureAreIgnored() {
        val old = searching().let { it.completeCoursePage(it.revision, 1, listOf(entry())) }
        val new = old.changeQuery("另一位教师")

        assertTrue(new.courses.entries.isEmpty())
        assertFalse(new.courses.hasSnapshot)
        assertSame(new, new.completeCoursePage(old.revision, 2, listOf(entry("过期结果"))))
        assertSame(new, new.failCoursePage(old.revision, 2, UiFailure("过期失败")))
    }

    @Test
    fun sameScopeAndKeywordDoNotRestartRequests() {
        val state = searching()
        assertSame(state, state.changeScope(ClassPickerSearchScope.Courses))
        assertSame(state, state.changeQuery(state.query))
    }

    @Test
    fun emptySearchShowsRecentAndRemovesSameCodeFromGradeListWithoutMergingNames() {
        val recent = RecentClassTimetable("ADMIN_A", "同名班级", "2026")
        val duplicate = ClassTimetableEntry("ADMIN_A", "服务器名称", "2026")
        val another = ClassTimetableEntry("ADMIN_B", "同名班级", "2025")
        val rows = classPickerVisibleRows(listOf(recent, recent.copy(name = "旧记录")), listOf(duplicate, another, another), "  ")

        assertEquals(listOf(recent), rows.recent)
        assertEquals(listOf(another), rows.classes)
        assertSame(recent, rows.recent.single())
        assertSame(another, rows.classes.single())
    }

    @Test
    fun keywordHidesAllRecentAndMatchesCurrentGradeByNameOrCodeImmediately() {
        val recent = RecentClassTimetable("ADMIN_A", "最近班级", "2026")
        val byName = ClassTimetableEntry("ADMIN_A", "计算机一班", "2026")
        val byCode = ClassTimetableEntry("COMPUTER_B", "二班", "2026")
        val classes = listOf(byName, byCode)

        val nameRows = classPickerVisibleRows(listOf(recent), classes, " 计算机 ")
        assertTrue(nameRows.recent.isEmpty())
        assertEquals(listOf(byName), nameRows.classes)
        assertSame(byName, nameRows.classes.single())
        assertEquals(listOf(byCode), classPickerVisibleRows(listOf(recent), classes, "computer").classes)
        val noMatch = classPickerVisibleRows(listOf(recent), classes, "不存在")
        assertTrue(noMatch.recent.isEmpty())
        assertTrue(noMatch.classes.isEmpty())
        assertEquals(listOf(recent), classPickerVisibleRows(listOf(recent), classes, "").recent)
    }

    @Test
    fun clearingForGradeChangeKeepsScopeButInvalidatesResultsAndOldResponses() {
        val old = searching().let { it.completeCoursePage(it.revision, 1, listOf(entry())) }
        val cleared = old.changeQuery("")

        assertEquals(ClassPickerSearchScope.Courses, cleared.scope)
        assertEquals("", cleared.query)
        assertEquals(CoursePickerPageState(), cleared.courses)
        assertTrue(cleared.revision > old.revision)
        assertSame(cleared, cleared.completeCoursePage(old.revision, 2, listOf(entry())))
        assertSame(cleared, cleared.failCoursePage(old.revision, 2, UiFailure("旧失败")))
    }

    @Test
    fun resetAndScopeChangeRejectPreviouslyPendingCourseResults() {
        val pending = searching()
        listOf(pending.reset(), pending.changeScope(ClassPickerSearchScope.Classes)).forEach { changed ->
            assertSame(changed, changed.completeCoursePage(pending.revision, 1, listOf(entry())))
            assertSame(changed, changed.failCoursePage(pending.revision, 1, UiFailure("旧失败")))
        }
    }

    @Test
    fun shortPagesContinueAndDuplicateTeachingRowsKeepOriginalOrder() {
        val first = entry("第一行")
        val duplicate = entry("同码的第二行")
        val later = entry("第三行", "TEACHING_B")
        val state = CoursePickerPageState().complete(1, listOf(first, duplicate)).complete(2, listOf(first, later))

        assertEquals(listOf(first, duplicate, first, later), state.entries)
        assertEquals(3, state.nextPage)
        assertFalse(state.exhausted)
    }

    @Test
    fun onlyAnEmptyPageEndsPaginationWithoutDroppingRows() {
        val ready = CoursePickerPageState().complete(1, listOf(entry()))
        val ended = ready.start(2).complete(2, emptyList())

        assertTrue(ended.exhausted)
        assertEquals(ready.entries, ended.entries)
        assertTrue(ended.hasSnapshot)
        assertNull(ended.loadingPage)
    }

    @Test
    fun firstPageRefreshReplacesRatherThanAppendsAndCanReopenPagination() {
        val old = CoursePickerPageState().complete(1, listOf(entry("旧行"))).complete(2, emptyList())
        val fresh = entry("刷新结果")
        val refreshed = old.start(1).complete(1, listOf(fresh))

        assertEquals(listOf(fresh), refreshed.entries)
        assertEquals(2, refreshed.nextPage)
        assertFalse(refreshed.exhausted)
    }

    @Test
    fun failedPageKeepsSnapshotAndRetryTargetsThatExactPage() {
        val ready = CoursePickerPageState().complete(1, listOf(entry()))
        val failure = UiFailure("网络不可用")
        val failed = ready.start(2).fail(2, failure)

        assertEquals(ready.entries, failed.entries)
        assertEquals(ready.nextPage, failed.nextPage)
        assertTrue(failed.hasSnapshot)
        assertEquals(2, failed.failedPage)
        assertSame(failure, failed.failure)
        val retrying = failed.start(failed.failedPage!!)
        assertEquals(2, retrying.loadingPage)
        assertNull(retrying.failure)
        assertEquals(ready.entries, retrying.entries)
    }

    @Test
    fun refreshFailureKeepsSnapshotWhileFirstFailureHasNoSnapshot() {
        val failure = UiFailure("登录已失效", isAuth = true)
        val firstFailure = CoursePickerPageState().start(1).fail(1, failure)
        val ready = CoursePickerPageState().complete(1, listOf(entry()))
        val refreshFailure = ready.start(1).fail(1, failure)

        assertFalse(firstFailure.hasSnapshot)
        assertTrue(firstFailure.failure!!.isAuth)
        assertTrue(refreshFailure.hasSnapshot)
        assertEquals(ready.entries, refreshFailure.entries)
        assertEquals(1, refreshFailure.failedPage)
    }

    @Test
    fun combinedCountAndAvailableDetailsAreDisplayedWithoutGuessingUnits() {
        val detail = coursePickerDetail(entry().copy(
            combinedStudentCount = "约 80（合班）",
            sections = "周二 3-4节",
            location = "示例楼",
            combinedClassNames = "示例行政班甲、乙",
        ))

        assertTrue(detail.contains("教师 示例教师"))
        assertTrue(detail.contains("教学班 示例教学班"))
        assertTrue(detail.contains("时间 周二 3-4节"))
        assertTrue(detail.contains("地点 示例楼"))
        assertTrue(detail.contains("合班人数 约 80（合班）"))
        assertTrue(detail.contains("合班 示例行政班甲、乙"))
        assertFalse(detail.contains("余量"))
        assertFalse(detail.contains("剩余"))
        assertEquals("", coursePickerDetail(entry().copy(teacher = "", teachingClassName = "")))
    }

    @Test
    fun selectionUsesOnlyAdministrativeCodeWithUnknownGradeLeftEmpty() {
        val selection = coursePickerSelection(AdministrativeClassEntry("ADMIN_A", "2026示例行政班"))

        assertEquals("ADMIN_A", selection.code)
        assertEquals("2026示例行政班", selection.name)
        assertEquals("", selection.gradeYear)
    }
}
