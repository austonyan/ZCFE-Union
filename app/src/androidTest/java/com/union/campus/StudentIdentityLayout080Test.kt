package com.union.campus

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.union.campus.domain.StudentRecord
import com.union.campus.ui.screens.study.AffairRefreshColumn
import com.union.campus.ui.screens.study.StudentIdentityContent
import com.union.campus.ui.theme.UnionTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class StudentIdentityLayout080Test(private val widthDp: Int, private val scale: Float) {
    @get:Rule val compose = createComposeRule()

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}dp-{1}x")
        fun cases() = listOf(320, 356, 400).flatMap { width ->
            listOf(2f, 1f, 1.5f).map { arrayOf<Any>(width, it) }
        }
    }

    private val student = StudentRecord(
        name = "阿依古丽·艾尔肯江·测试同学",
        studentNo = "202612345678901234567890123456",
        college = "信息工程学院",
        major = "数据科学与大数据技术（智能决策与金融信息工程方向）",
        className = "跨学科创新人才联合培养实验班第十二班",
        grade = "2026",
        status = "在籍",
        idCardMasked = "410000********0000",
    )

    private fun render(record: StudentRecord) {
        compose.setContent {
            // 以可用窗口为准，避免较宽的测试视口被宿主裁掉。固定高度以实际触发滚动。
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = minOf(constraints.maxWidth.toFloat() / widthDp, constraints.maxHeight / 540f)
                CompositionLocalProvider(LocalDensity provides Density(density, scale)) {
                    UnionTheme(darkTheme = false, dynamicColor = false) {
                        AffairRefreshColumn(
                            refreshing = false,
                            onRefresh = {},
                            modifier = Modifier.size(widthDp.dp, 540.dp),
                        ) {
                            StudentIdentityContent(record)
                        }
                    }
                }
            }
        }
    }

    private fun node(text: String) = compose.onNodeWithText(text, useUnmergedTree = true)

    private fun assertComplete(
        text: String,
        target: SemanticsNodeInteraction = node(text),
        wraps: Boolean = false,
    ) {
        val layouts = mutableListOf<TextLayoutResult>()
        target.performScrollTo().assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(text, 1, layouts.size)
        val layout = layouts.single()
        val bounds = target.fetchSemanticsNode().boundsInRoot
        val details = "${widthDp}dp $scale× [$text] lines=${layout.lineCount} size=${layout.size} bounds=$bounds"
        assertEquals(details, text, layout.layoutInput.text.text)
        assertTrue(details, layout.lineCount > 0 && layout.size.width > 0 && layout.size.height > 0)
        assertTrue(details, bounds.width + 1f >= layout.size.width && bounds.height + 1f >= layout.size.height)
        // 用逐行实际边界和可见行尾同时检查 Clip 与 Ellipsis，容忍 1px 取整差异。
        for (line in 0 until layout.lineCount) {
            assertFalse("$details ellipsis line=$line", layout.isLineEllipsized(line))
            assertTrue("$details horizontal line=$line",
                layout.getLineLeft(line) >= -1f && layout.getLineRight(line) <= layout.size.width + 1f)
            assertTrue("$details vertical line=$line",
                layout.getLineTop(line) >= -1f && layout.getLineBottom(line) <= layout.size.height + 1f)
        }
        assertEquals(details, text.length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
        if (wraps) assertTrue("$details expected wrapping", layout.lineCount > 1)
    }

    @Test fun longNameAndDetailsRemainReadableAfterScrollingBack() {
        render(student)
        assertComplete(student.name, wraps = true)
        val details = "2026 级 · ${student.major} · ${student.className}"
        assertComplete(details, wraps = true)
        assertComplete("身份证")
        assertComplete(student.name, wraps = true)
    }

    @Test fun longStudentNumberIsComplete() {
        render(student)
        assertComplete(student.studentNo, wraps = scale == 2f && widthDp == 320)
    }

    @Test fun longMajorInGroupedListIsComplete() {
        render(student)
        assertComplete(student.major, wraps = true)
    }

    @Test fun longCollegeInGroupedListIsComplete() {
        val college = "人工智能与大数据工程学院（数字经济与智慧金融联合培养中心）"
        render(student.copy(college = college))
        assertComplete(college, wraps = true)
    }

    @Test fun missingFieldsShowFallbacksWithoutOrphanSeparators() {
        render(student.copy(name = " ", grade = "", major = " ", className = "", studentNo = "", college = "", idCardMasked = ""))
        compose.onAllNodesWithText("·", substring = true, useUnmergedTree = true).assertCountEquals(0)
        val placeholders = compose.onAllNodesWithText("—", useUnmergedTree = true).assertCountEquals(4)
        for (i in 0 until 4) assertComplete("—", placeholders[i])
        assertComplete("未提供")
    }

    @Test fun classWithoutGradeOrMajorWrapsWithoutSeparators() {
        render(student.copy(grade = " ", major = ""))
        assertComplete(student.className, wraps = widthDp == 320 && scale == 2f)
    }
}
