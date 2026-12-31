package com.union.campus

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Source wiring contracts supplement formatter tests; they do not replace device layout/focus checks. */
class CourseInfoEntryRegressionTest {
    @Test
    fun timetableGridAndTodayHeroAndRowsOpenLocalDialogsWithoutDroppingThePage() {
        val timetable = source("ui/screens/study/TimetableScreen.kt")
        val today = source("ui/screens/today/TodayScreen.kt")
        listOf(timetable, today).forEach {
            assertTrue(it.contains("var courseInfo by remember { mutableStateOf<CourseCell?>(null) }"))
            assertTrue(it.contains("CourseInfoDialog(cell = cell, config = scheduleConfig, onDismiss = { courseInfo = null })"))
        }
        assertEquals(1, "onOpenCourse = { courseInfo = it }".toRegex(RegexOption.LITERAL).findAll(timetable).count())
        assertEquals(1, "onOpenCourse = { courseInfo = it }".toRegex(RegexOption.LITERAL).findAll(today).count())
        assertTrue(
            today.contains(
                "val openCourse: (CourseCell) -> Unit = remember {\n" +
                    "        { cell -> courseInfo = cell }\n" +
                    "    }",
            ),
        )
        assertTrue(today.contains("onOpenCourse = openCourse"))
        assertTrue(today.contains("val courseForClick = content.course"))
        assertTrue(today.contains("{ onOpenCourse(courseForClick) }"))
        assertTrue(timetable.contains("haptics.tap()\n                                        onOpenCourse(cell)"))
    }

    @Test
    fun dialogHasNoCourseActionsOrNotesAndUsesPrismTypeAliases() {
        val dialog = source("ui/screens/study/CourseInfoDialog.kt")
        listOf("Button(", "IconButton(", "cell.note", "fontSize", "navigate(").forEach {
            assertFalse("Unexpected course dialog content: $it", dialog.contains(it))
        }
        listOf("courseInfoTitleStyle()", "courseInfoTimeStyle()", "courseInfoLabelStyle()",
            "上课周次", "traversalIndex", "rememberPrismMotion()", "setWindowAnimations(0)").forEach {
            assertTrue("Missing course dialog contract: $it", dialog.contains(it))
        }
    }

    private fun source(path: String): String {
        val relative = "src/main/java/com/union/campus/$path"
        return listOf(File(relative), File("app/$relative")).first { it.isFile }.readText()
    }
}
