package com.union.campus

import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import com.union.campus.core.AppError
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.union.campus.domain.EvaluationCategory
import com.union.campus.domain.EvaluationFormat
import com.union.campus.domain.EvaluationForm
import com.union.campus.domain.EvaluationItem
import com.union.campus.domain.EvaluationQuestion
import com.union.campus.ui.screens.study.EvaluationFileJournal
import com.union.campus.ui.screens.study.EvaluationPendingGuard
import com.union.campus.ui.screens.study.EvaluationScreen
import com.union.campus.ui.screens.study.evaluationAccountKey
import com.union.campus.ui.theme.UnionTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class EvaluationRecoveryUi075Test {
    @get:Rule val composeRule = createComposeRule()

    @Test fun ambiguousWriteRestoresOnlyReadVerificationNeverResubmits() {
        val account = "synthetic-recovery-${UUID.randomUUID()}"
        val item = EvaluationItem(
            xnxq = "20260", evaluationRoundCode = "UI075", courseCode = "C1", teacherCode = "T1",
            evaluationTypeCode = "L1", evaluationStatusCode = "0", courseStatusCode = "0",
            courseName = "待核实测试课程", teacher = "教师", credits = "2", evaluationType = "理论",
            semesterName = "学期", roundName = "轮次", startsAt = "", endsAt = "",
        )
        val form = EvaluationForm("0", listOf(EvaluationFormat("F", "问卷", listOf(
            EvaluationCategory("Y", "题目", listOf(EvaluationQuestion("Q", "Q", "建议", "4"))),
        ))))
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val guard = EvaluationPendingGuard(EvaluationFileJournal(context))
        val key = evaluationAccountKey(account)
        val writes = AtomicInteger()
        // Inject the durable boundary left by a server request whose response was lost.
        guard.begin(key, item)
        try {
            val restoration = StateRestorationTester(composeRule)
            restoration.setContent {
                UnionTheme {
                    EvaluationScreen(
                        onBack = {}, onOpenCredentials = {}, isBound = { true },
                        accountIdentity = { account }, loadCourses = { listOf(item) }, loadForm = { form },
                        submit = { _, _, _ -> writes.incrementAndGet(); Unit },
                    )
                }
            }
            composeRule.waitUntil(5_000) {
                composeRule.onAllNodesWithText("待核实测试课程").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("待核实测试课程").performClick()
            composeRule.waitUntil(5_000) {
                composeRule.onAllNodesWithText("核实提交结果").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("提交评价").assertDoesNotExist()
            restoration.emulateSavedInstanceStateRestore()
            composeRule.waitUntil(5_000) {
                composeRule.onAllNodesWithText("核实提交结果").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("提交评价").assertDoesNotExist()
            composeRule.runOnIdle { assertEquals(0, writes.get()) }
        } finally {
            // Remove only this synthetic scope, never real user records.
            guard.reject(key, item)
        }
    }

    @Test fun accountChangedDuringFailedSubmissionClearsOldUiButRetainsScopedJournal() {
        val accountA = "synthetic-A-${UUID.randomUUID()}"
        val accountB = "synthetic-B-${UUID.randomUUID()}"
        val active = AtomicReference(accountA)
        val item = EvaluationItem(
            xnxq = "20260", evaluationRoundCode = "UI075-switch", courseCode = "C1", teacherCode = "T1",
            evaluationTypeCode = "L1", evaluationStatusCode = "0", courseStatusCode = "0",
            courseName = "旧账号测试课程", teacher = "教师", credits = "2", evaluationType = "理论",
            semesterName = "学期", roundName = "轮次", startsAt = "", endsAt = "",
        )
        val question = EvaluationQuestion("Q", "Q", "建议", "4", initialAnswers = listOf("合成答案"))
        val form = EvaluationForm("0", listOf(EvaluationFormat("F", "问卷", listOf(
            EvaluationCategory("Y", "题目", listOf(question)),
        ))))
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val guard = EvaluationPendingGuard(EvaluationFileJournal(context))
        val writes = AtomicInteger()
        try {
            composeRule.setContent {
                UnionTheme {
                    EvaluationScreen(
                        onBack = {}, onOpenCredentials = {}, isBound = { true },
                        accountIdentity = { active.get() }, loadCourses = { listOf(item) }, loadForm = { form },
                        submit = { _, _, _ ->
                            writes.incrementAndGet()
                            active.set(accountB)
                            throw AppError.Network("synthetic lost response after account switch")
                        },
                    )
                }
            }
            composeRule.waitUntil(5_000) {
                composeRule.onAllNodesWithText("旧账号测试课程").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("旧账号测试课程").performClick()
            composeRule.waitUntil(5_000) {
                composeRule.onAllNodesWithText("提交评价").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("提交评价").performClick()
            composeRule.onNode(hasText("提交评价") and hasAnyAncestor(isDialog())).performClick()
            composeRule.waitUntil(5_000) {
                composeRule.onAllNodesWithText("账号已变化，请刷新教学评价列表").fetchSemanticsNodes().isNotEmpty() &&
                    composeRule.onAllNodesWithText("旧账号测试课程").fetchSemanticsNodes().isEmpty()
            }
            composeRule.onNodeWithText("提交评价").assertDoesNotExist()
            composeRule.runOnIdle { assertEquals(1, writes.get()) }
            org.junit.Assert.assertTrue(guard.isPending(evaluationAccountKey(accountA), item))
            org.junit.Assert.assertFalse(guard.isPending(evaluationAccountKey(accountB), item))
        } finally {
            guard.reject(evaluationAccountKey(accountA), item)
        }
    }
}
