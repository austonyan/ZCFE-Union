package com.union.campus

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** Locks the 0.8.0 study entry contracts that are easy to regress in Compose branches. */
class StudyEntryStateContractTest {
    @Test
    fun academicsDoesNotRenderSyntheticFirstFrameWhenUnboundOrFailed() {
        val source = source("ui/screens/study/AcademicsScreen.kt")
        assertTrue(source.contains("var bound by remember { mutableStateOf<Boolean?>(null) }") )
        assertTrue(source.contains("if (bound != true)"))
        assertTrue(source.contains("GoLoginButton(onClick = onOpenCredentials)"))
        assertTrue(source.contains("var courseCount by remember { mutableStateOf<Int?>(null) }"))
        assertTrue(source.contains("homeError = e.userFacingMessage()"))
        assertTrue(!source.contains("semesterLabel.ifBlank { \"当前学期\" }"))
    }

    @Test
    fun gradesDoesNotInventSemesterForUnboundOrEmptySemesterResponse() {
        val source = source("ui/screens/study/GradesScreen.kt")
        assertTrue(source.contains("if (!jw.isBound())"))
        assertTrue(source.contains("semesters = emptyList()"))
        assertTrue(source.contains("state = UiState.Empty(\"我的 → 凭证中心\")"))
        assertTrue(source.contains("if (list.isEmpty())"))
        assertTrue(!source.contains("listOf(Semester(semesterDm, semesterDm, true))"))
    }

    @Test
    fun examsUseLoginActionForAuthEmptyState() {
        val source = source("ui/screens/study/DetailScreens.kt")
        assertTrue(source.contains("emptyTitle = if (isAuth) \"登录教务后查看考试安排\""))
        assertTrue(source.contains("emptyAction = if (isAuth && loginAction != null)"))
        assertTrue(source.contains("authAction = loginAction"))
    }

    @Test
    fun evaluationAndAffairsExposeLoginForUnboundStates() {
        val evaluation = source("ui/screens/study/EvaluationScreen.kt")
        assertTrue(evaluation.contains("listNeedsLogin = true"))
        assertTrue(evaluation.contains("authAction = if (listNeedsLogin)"))
        assertTrue(evaluation.contains("GoLoginButton(onClick = onOpenCredentials)"))

        val affairs = source("ui/screens/study/AffairsScreens.kt")
        assertTrue(affairs.contains("emptyAction = if (bound) null else ({ GoLoginButton(onClick = onOpenCredentials) })"))
        assertTrue(affairs.contains("authAction = { GoLoginButton(onClick = onOpenCredentials) }"))
    }

    private fun source(path: String): String {
        val relative = "src/main/java/com/union/campus/$path"
        return listOf(File(relative), File("app/$relative")).first { it.isFile }.readText()
    }
}
