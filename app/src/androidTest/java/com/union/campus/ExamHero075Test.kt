package com.union.campus

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.union.campus.domain.Exam
import com.union.campus.ui.screens.study.ExamsScreen
import com.union.campus.ui.theme.UnionTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExamHero075Test {
    @get:Rule val composeRule = createComposeRule()

    @Test fun singleFutureExamHeroCanOpenItsDetail() {
        val exam = Exam("synthetic", "唯一未来考试", "2099-12-22 09:00-11:00", "测试考场", "1")
        var opened: Exam? = null
        composeRule.setContent {
            UnionTheme {
                ExamsScreen(
                    exams = listOf(exam), loading = false, error = null, isAuth = false,
                    onRetry = {}, onOpenExam = { opened = it }, onBack = {},
                )
            }
        }
        composeRule.onNodeWithText("唯一未来考试").assertHasClickAction().performClick()
        composeRule.runOnIdle { assertEquals(exam, opened) }
    }
}
