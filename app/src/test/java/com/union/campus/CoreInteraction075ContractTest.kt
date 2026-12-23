package com.union.campus

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Structural regression guards; real touch, lifecycle and layout acceptance still needs a device. */
class CoreInteraction075ContractTest {
    @Test fun nearestExamKeepsDetailActionWhileListStaysDeduplicated() {
        val src = source("study/DetailScreens.kt")
        assertTrue(src.contains("onClick = { onOpenExam(first) }"))
        assertTrue(src.contains("currentExams.preparingRows.filter { it != heroExam }"))
        assertTrue(src.contains("onClick = onClick,"))
        assertFalse(src.contains("请补填考试时间后重试"))
        assertTrue(src.contains("考试时间待确认，暂不能创建日历"))
    }

    @Test fun classWeekIsOnlyInitializedOnceRatherThanOnEveryModeSwitch() {
        val src = source("study/TimetableScreen.kt")
        assertTrue(src.contains("if (nextClassMode && !classWeekInitialized)"))
        assertTrue(src.contains("classWeekInitialized = true"))
        assertTrue(src.contains("classWeekInitialized = false"))
    }

    @Test fun emptySemesterOffersLocalRetryAndAcademicEntryDoesNotPromiseThisWeek() {
        assertTrue(source("study/TimetableSettingsScreen.kt").contains("重新加载学期"))
        val src = source("study/AcademicsScreen.kt")
        assertTrue(src.contains("打开课表 · 继续上次浏览"))
        assertTrue(src.contains("暂无教务通知"))
        assertTrue(src.contains("UiFailureBanner("))
        assertTrue(src.contains("noticesError is AppError.AuthExpired"))
        assertTrue(src.contains("GoLoginButton(onClick = onOpenCredentials)"))
    }

    @Test fun credentialCancellationUsesSameGuardAsBack() {
        listOf("LoginAcademicScreen.kt", "LoginShowerScreen.kt").forEach {
            assertTrue(source("onboarding/$it").contains("if (!showProgress && onSkip != null) guardedBack"))
        }
        assertTrue(source("onboarding/BindElectricScreen.kt").contains("onSkip = if (showProgress) onNext else guardedBack"))
    }

    @Test fun evaluationPersistsBeforeWriteAndDoesNotClearUncertaintyOnAnyListSuccess() {
        val src = source("study/EvaluationScreen.kt")
        assertTrue(src.indexOf("pendingGuard.begin(submittingAccount, course)") < src.indexOf("                            submit("))
        assertTrue(src.contains("pendingGuard.reconcile(identity, loadedCourses)"))
        assertTrue(src.contains("answerKey(accountKey, item, question)"))
        assertFalse(src.contains("drafts[answerKey(item, question)]"))
        assertTrue(src.contains("核实提交结果"))
        val discard = src.substringAfter("fun discardVisibleAccountState() {").substringBefore("fun refreshCourses()")
        listOf("courses = emptyList()", "currentCourse = null", "form = null", "selectedRecoveryKey = \"\"", "submitResult = null").forEach {
            assertTrue(discard.contains(it))
        }
        assertTrue(src.contains("activeAccount != null && activeAccount != submittingAccount"))
    }

    @Test fun safetyJournalIsNotACacheAndOnlyExplicitWipeClearsIt() {
        val recovery = source("study/EvaluationRecoveryState.kt")
        assertTrue(recovery.contains("context.noBackupFilesDir"))
        assertFalse(recovery.contains("cache_data/"))
        assertTrue(source("me/PrivacyScreen.kt").contains("EvaluationFileJournal.clear("))
        assertFalse(source("me/CredentialScreens.kt").contains("EvaluationFileJournal.clear("))
        assertTrue(source("study/EvaluationScreen.kt").contains("EVALUATION_JOURNAL_RECOVERY_MESSAGE"))
    }

    private fun source(path: String): String {
        val relative = "src/main/java/com/union/campus/ui/screens/$path"
        return listOf(File(relative), File("app/$relative")).first { it.isFile }.readText()
    }
}
