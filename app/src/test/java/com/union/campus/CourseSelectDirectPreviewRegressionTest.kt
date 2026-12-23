package com.union.campus

import com.union.campus.ui.screens.study.SelectableCourse
import com.union.campus.ui.screens.study.filterSelectableCourses
import com.union.campus.ui.screens.study.previewBody
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Synthetic data only. Source contracts supplement filtering tests; they are not device UI tests. */
class CourseSelectDirectPreviewRegressionTest {
    private val courses = listOf(
        SelectableCourse("CS101", "程序设计", "3", "张老师", "周一 08:00"),
        SelectableCourse("ART202", "艺术鉴赏", "2", "李老师", "周三 14:00"),
    )

    @Test
    fun searchMatchesNameTeacherCodeAndTimeWithoutCaseOrSurroundingSpace() {
        listOf("程序", "张老师", " cs101 ", "周一").forEach { query ->
            assertEquals(listOf(courses.first()), filterSelectableCourses(courses, query))
        }
    }

    @Test
    fun noMatchThenClearRestoresOriginalRowsAndOrder() {
        assertTrue(filterSelectableCourses(courses, "没有此课程").isEmpty())
        assertSame(courses, filterSelectableCourses(courses, ""))
        assertSame(courses, filterSelectableCourses(courses, "  "))
    }

    @Test
    fun filteringDoesNotCopyOrReplaceTheCoursePassedToPreview() {
        val visible = filterSelectableCourses(courses, "艺术")
        assertSame(courses[1], visible.single())
        assertEquals(2, courses.size)
    }

    @Test
    fun sameNameSectionsKeepTheirOwnPreviewAfterFiltering() {
        val second = courses[1].copy(name = courses.first().name)
        val sections = listOf(courses.first(), second)
        assertEquals(sections, filterSelectableCourses(sections, "程序设计"))
        assertEquals(
            "教师：李老师\n学分：2\n上课时间：周三 14:00\n课程代码：ART202",
            filterSelectableCourses(sections, "art202").single().previewBody(),
        )
    }

    @Test
    fun previewOmitsBlankFieldsAndFallsBackOnlyWhenAllDetailsAreMissing() {
        val sparse = SelectableCourse("", "程序设计", " ", "张老师", "")
        assertEquals("教师：张老师", sparse.previewBody())
        assertEquals("暂无更多课程信息", sparse.copy(teacher = " ").previewBody())
    }

    @Test
    fun rowOpensInlineInfoDialogWithoutNavigation() {
        val source = screenSource()
        assertTrue(source.contains("onClick = { previewCourse = c }"))
        assertTrue(source.contains("PrismAlertDialog("))
        assertFalse(source.contains("onClick = { onConfirm(c) }"))
        assertFalse(source.contains("selectedCourseId"))
        assertFalse(source.contains("selectedHidden"))
        assertFalse(source.contains("RadioButton"))
        assertFalse(source.contains("Text(\"查看课程\")"))
    }

    @Test
    fun searchClearAndPreviewBackKeepExistingStateAndCallbackContracts() {
        val source = screenSource()
        assertTrue(source.contains("var searchQuery by rememberSaveable { mutableStateOf(\"\") }"))
        assertTrue(source.contains("PrismTextButton(onClick = { searchQuery = \"\" })"))
        assertTrue(source.contains("ScrollablePageColumn(padding = PaddingValues(0.dp))"))
        val preview = source.substringAfter("fun ConfirmSelectionScreen(")
        assertTrue(preview.contains("PrismTextButton(onClick = onBack"))
        assertTrue(preview.contains("Text(\"返回课程列表\")"))
        assertFalse(preview.contains("rawCall"))
        assertFalse(preview.contains("onConfirm"))
    }

    private fun screenSource(): String {
        val relative = "src/main/java/com/union/campus/ui/screens/study/CourseSelectScreen.kt"
        return listOf(File(relative), File("app/$relative"))
            .first { it.isFile }
            .readText()
    }
}
