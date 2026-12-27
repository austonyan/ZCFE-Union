package com.union.campus

import android.os.SystemClock
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.union.campus.domain.EvaluationCategory
import com.union.campus.domain.EvaluationForm
import com.union.campus.domain.EvaluationFormat
import com.union.campus.domain.EvaluationItem
import com.union.campus.domain.EvaluationOption
import com.union.campus.domain.EvaluationQuestion
import com.union.campus.navigation.LocalScreenTitle
import com.union.campus.ui.prism.LocalPrismBottomInset
import com.union.campus.ui.screens.study.EvaluationScreen
import com.union.campus.ui.theme.UnionTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EvaluationLayout080Test {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val course = EvaluationItem(
        xnxq = "20260", evaluationRoundCode = "R", courseCode = "C", teacherCode = "T",
        evaluationTypeCode = "P", evaluationStatusCode = "S", courseStatusCode = "0",
        courseName = "评教布局样例", teacher = "测试教师", credits = "3", evaluationType = "讲授",
        semesterName = "第一学期", roundName = "期末教学评价", startsAt = "", endsAt = "",
    )
    private val questions = List(10) { index ->
        EvaluationQuestion(
            key = "F|Y|Q$index", code = "Q$index", typeCode = "1",
            title = "请结合本学期的教学内容、课堂互动及作业反馈评价教学目标的达成情况",
            options = listOf(EvaluationOption("A", "符合预期"), EvaluationOption("B", "有待改进")),
            initialAnswers = listOf("A"),
        )
    } + EvaluationQuestion(
        key = "F|Y|comment", code = "comment", typeCode = "4",
        title = "请详细说明课程中最有帮助的环节，并提出下一学期的具体改进建议",
    )
    private val form = EvaluationForm("0", listOf(EvaluationFormat(
        "F", "课程评价", listOf(EvaluationCategory("Y", "课堂教学与实践环节", questions)),
    )))
    private val field get() = rule.onNode(hasSetTextAction())
    private val submit get() = rule.onNodeWithText("提交评价")
    private val notice = "提交后通常无法修改，提交前核对全部答案。"
    private val answer = "增加案例"

    @Test fun compact320Normal() = compactForm(320, 1f)
    @Test fun compact320Large() = compactForm(320, 2f)
    @Test fun compact356Medium() = compactForm(356, 1.5f)
    @Test fun compact400Large() = compactForm(400, 2f)
    @Test fun dockedIme320Normal() = keyboardForm(1f)
    @Test fun dockedIme320Large() = keyboardForm(2f)

    private fun openForm(width: Int, scale: Float, compact: Boolean) {
        rule.activityRule.scenario.onActivity {
            it.enableEdgeToEdge()
            it.window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        rule.setContent {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = Density(constraints.maxWidth.toFloat() / width, scale)
                val bottom = with(density) { WindowInsets.navigationBars.getBottom(this).toDp() }
                CompositionLocalProvider(
                    LocalDensity provides density,
                    LocalScreenTitle provides "教学评价",
                    LocalPrismBottomInset provides bottom,
                ) {
                    UnionTheme(dynamicColor = false) {
                        EvaluationScreen(
                            modifier = if (compact) Modifier.height(480.dp) else Modifier.fillMaxSize(),
                            onBack = {}, onOpenCredentials = {}, isBound = { true },
                            accountIdentity = { "synthetic-evaluation-layout-080" },
                            loadCourses = { listOf(course) }, loadForm = { form }, submit = { _, _, _ -> },
                        )
                    }
                }
            }
        }
        rule.waitUntil(5_000) { rule.onAllNodesWithText(course.courseName).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText(course.courseName).performScrollTo().performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("提交评价").fetchSemanticsNodes().isNotEmpty() }
        field.assertIsNotDisplayed()
        submit.assertIsNotEnabled().assertIsDisplayed()
        val before = submit.fetchSemanticsNode().boundsInWindow
        field.performScrollTo().assertIsDisplayed()
        assertEquals("滚动问卷时提交条移动", before, submit.fetchSemanticsNode().boundsInWindow)
    }

    private fun compactForm(width: Int, scale: Float) {
        openForm(width, scale, compact = true)
        checkLayout("请完成所有问答题")
        // 小高度用例单独检查布局；触摸聚焦和真实输入由全窗 IME 用例覆盖。
        field.performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString(answer)) }
        submit.assertIsEnabled()
        rule.onNodeWithText(course.courseName).performScrollTo().assertIsDisplayed()
        field.assertIsNotDisplayed()
        field.performScrollTo().assertTextContains(answer)
        checkLayout(notice)
        submit.performTouchInput { click() }
        rule.onNodeWithText("提交前确认").assertIsDisplayed()
    }

    private fun keyboardForm(scale: Float) {
        openForm(320, scale, compact = false)
        val closed = awaitWindow(imeShown = false)
        val initialTop = submit.fetchSemanticsNode().boundsInWindow.top
        try {
            field.performTouchInput { click() }.assertIsFocused()
            awaitWindow(imeShown = true)
            field.performTextInput(answer)
            submit.assertIsEnabled()
            field.performScrollTo().assertIsFocused().assertTextContains(answer)
            val opened = awaitWindow(imeShown = true)
            assertTrue("键盘未缩小可见窗口: $closed -> $opened", opened < closed)
            val input = field.fullBounds()
            val button = submit.fullBounds()
            val details = "scale=$scale IME top=$opened, closed=$closed, input=$input, submit=$button"
            Log.i("EvaluationLayout080", details)
            assertTrue(details, input.bottom <= button.top && input.bottom <= opened + 1 && button.bottom <= opened + 1)
        } finally {
            hideIme()
        }
        checkRestored(closed, initialTop)
    }

    private fun checkRestored(closed: Int, initialTop: Float) {
        val restored = awaitWindow(imeShown = false)
        assertEquals("收起键盘后可见窗口未恢复", closed, restored)
        field.performScrollTo().assertTextContains(answer)
        submit.assertIsEnabled()
        val button = submit.fullBounds()
        assertEquals("收起键盘后按钮未归位", initialTop, button.top, 2f)
        assertTrue("restored=$restored, submit=$button", button.bottom <= restored + 1)
        checkLayout(notice)
    }

    private fun checkLayout(message: String) {
        val input = field.fullBounds()
        val hint = rule.onNodeWithText(message).fullBounds()
        val button = submit.fullBounds()
        assertTrue("input=$input, hint=$hint, submit=$button", input.bottom <= hint.top && hint.bottom <= button.top)
        val failures = listOf(message, "提交评价").mapNotNull(::textFailure)
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    private fun textFailure(text: String): String? {
        val target = rule.onNodeWithText(text, useUnmergedTree = true)
        val layouts = mutableListOf<TextLayoutResult>()
        target.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.singleOrNull() ?: return "expected=[$text] layouts=${layouts.size}"
        val node = target.fetchSemanticsNode()
        val box = node.boundsInWindow
        val lines = 0 until layout.lineCount
        val details = buildString {
            append("expected=[$text] length=${text.length} actual=[${layout.layoutInput.text.text}] ")
            append("size=${layout.size} node=${node.size} bounds=$box constraints=${layout.layoutInput.constraints} ")
            append("paragraph=${layout.multiParagraph.width}x${layout.multiParagraph.height} ")
            append("didOverflowWidth=${layout.didOverflowWidth} didOverflowHeight=${layout.didOverflowHeight} ")
            append("hasVisualOverflow=${layout.hasVisualOverflow} lines=${layout.lineCount}")
            for (line in lines) {
                append(" [$line start=${layout.getLineStart(line)} end=${layout.getLineEnd(line)} ")
                append("visibleEnd=${layout.getLineEnd(line, visibleEnd = true)} ellipsis=${layout.isLineEllipsized(line)} ")
                append("left=${layout.getLineLeft(line)} right=${layout.getLineRight(line)} ")
                append("top=${layout.getLineTop(line)} bottom=${layout.getLineBottom(line)}]")
            }
        }
        Log.i("EvaluationLayout080", details)
        // Compose 的纯文本语义可能用父约束宽度重建段落，导致 didOverflowWidth 误报。
        // 对照实际分配和可见区域检查每行，包括没有省略号的 Clip；只容许 1px 取整差。
        val fits = layout.layoutInput.text.text == text && layout.lineCount > 0 &&
            layout.getLineEnd(lines.last) == text.length && layout.getLineEnd(lines.last, visibleEnd = true) == text.length &&
            layout.size.width > 0 && layout.size.height > 0 &&
            box.width + 1f >= node.size.width && box.height + 1f >= node.size.height &&
            box.width + 1f >= layout.size.width && box.height + 1f >= layout.size.height &&
            lines.all { line ->
                !layout.isLineEllipsized(line) && layout.getLineLeft(line) >= -1f &&
                    layout.getLineRight(line) <= layout.size.width + 1f && layout.getLineTop(line) >= -1f &&
                    layout.getLineBottom(line) <= layout.size.height + 1f
            }
        return if (fits) null else "文字不完整或被裁切: $details"
    }

    private fun SemanticsNodeInteraction.fullBounds(): Rect {
        val node = assertIsDisplayed().fetchSemanticsNode()
        val box = node.boundsInWindow
        assertTrue("控件被裁切: $box / ${node.size}", box.height + 1 >= node.size.height && box.width + 1 >= node.size.width)
        return box
    }

    private fun hideIme() {
        rule.activityRule.scenario.onActivity {
            WindowCompat.getInsetsController(it.window, it.window.decorView).hide(WindowInsetsCompat.Type.ime())
        }
    }

    // 必须使用停靠式软件键盘；只获得焦点、浮动键盘或硬键盘抑制 IME 时均不能通过。
    private fun awaitWindow(imeShown: Boolean): Int {
        val activity = rule.activity
        var bottom = -1
        var since = 0L
        rule.waitUntil(8_000) {
            val current = rule.runOnIdle {
                val decor = activity.window.decorView
                val insets = checkNotNull(ViewCompat.getRootWindowInsets(decor))
                val ime = WindowInsetsCompat.Type.ime()
                val keyboard = insets.getInsets(ime).bottom
                val nav = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
                if (insets.isVisible(ime) != imeShown || (imeShown && keyboard <= nav)) -1
                else decor.height - maxOf(keyboard, nav)
            }
            val now = SystemClock.uptimeMillis()
            if (bottom != current) since = now
            bottom = current
            bottom > 0 && now - since >= 350
        }
        return bottom
    }
}
