package com.union.campus

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 审计 A11 回归契约：未缓存周加载失败必须进入可重试的失败态，重试成功后恢复。
 *
 * 周页状态与重试都在 TimetableScreen 的局部状态里；这里锁定周页模型、失败落点、
 * 取消不落失败、失败页重试入口，防止再退回「吞异常后永久加载中」。
 */
class TimetableWeekRetryContractTest {

    @Test
    fun weekPageModelKeepsLoadingReadyAndFailedInsteadOfSwallowingErrors() {
        val source = source("ui/screens/study/TimetableScreen.kt")
        val weekPage = source.substringAfter("private sealed interface WeekPage {")
            .substringBefore("private data class TimetableWeekContent")

        assertTrue(weekPage.contains("data object Loading"))
        assertTrue(weekPage.contains("data class Ready(val data: TimetableData, val failure: UiFailure? = null)"))
        assertTrue(weekPage.contains("data class Failed(val message: String, val isAuth: Boolean = false)"))
        assertTrue("失败态保留可读原因与鉴权标记", source.contains("private fun weekFailureOf(error: Throwable?): WeekPage.Failed"))
        assertTrue(
            "鉴权失效单独标记以便给出去登录入口",
            source.contains("return WeekPage.Failed(message, isAuth = error is AppError.AuthExpired)"),
        )
        assertFalse(
            "不得再用 runCatching{...}.getOrNull() 吞掉周请求异常",
            source.contains("runCatching { jw.timetable("),
        )
    }

    @Test
    fun fetchFailureBecomesRetryableFailureAndCancellationDoesNotMarkFailure() {
        val source = source("ui/screens/study/TimetableScreen.kt")
        val fetchMyWeek = source.substringAfter("suspend fun fetchMyWeek(")
            .substringBefore("/** 班级页只走仓库契约")
        val fetchClassWeek = source.substringAfter("suspend fun fetchClassWeek(")
            .substringBefore("suspend fun fetchWeek(")
        val retry = source.substringAfter("fun retryWeek(w: Int)")
            .substringBefore("/**\n     * 加载学期课表")
        val loadSemester = source.substringAfter("suspend fun loadSemester(")
            .substringBefore("LaunchedEffect(Unit)")

        assertTrue("未登录不是网络失败：直接落到登录失败态", fetchMyWeek.contains("weekPages[w] = WeekPage.Failed(UNBOUND_MESSAGE, isAuth = true)"))
        assertTrue("空白周请求前进入 Loading", fetchMyWeek.contains("if (!hadPage) weekPages[w] = WeekPage.Loading"))
        assertTrue(
            "已有 Ready 页失败时保留旧数据只叠 failure",
            fetchMyWeek.contains("val previous = weekPages[w] as? WeekPage.Ready") &&
                fetchMyWeek.contains("previous?.copy(failure = UiFailure(e.userFacingMessage(), e is AppError.AuthExpired))"),
        )
        assertTrue("无旧页失败时落到 weekFailureOf", fetchMyWeek.contains("?: weekFailureOf(e)"))
        assertTrue("取消不落失败，只撤掉空白 Loading 并原样抛出", fetchMyWeek.contains("if (semesterDm == requestSemester && !hadPage && weekPages[w] is WeekPage.Loading) weekPages.remove(w)") && fetchMyWeek.contains("throw e"))
        assertTrue("finally 必须释放该周 loading 标记", fetchMyWeek.contains("if (semesterDm == requestSemester) weekLoading.remove(w)"))
        assertTrue("班级周同样保留旧 Ready 快照", fetchClassWeek.contains("classWeekPages[query] = previous?.copy(") && fetchClassWeek.contains("?: weekFailureOf(e)"))

        assertTrue("重试我的周必须绕过缓存强制刷新", retry.contains("fetchMyWeek(w, forceRefresh = true, requestSemester = requestSemester)"))
        assertTrue("重试班级周同样强制刷新", retry.contains("fetchClassWeek(ClassTimetableWeek(requestSemester, requestClass, w), forceRefresh = true)"))
        assertTrue(
            "学期加载失败先吃本地缓存，仍无 Ready 才落失败态",
            loadSemester.contains("preloadCachedWeek(myWeekState.intValue)") &&
                loadSemester.contains("if (weekPages[myWeekState.intValue] !is WeekPage.Ready) {\n                weekPages[myWeekState.intValue] = weekFailureOf(result.exceptionOrNull())"),
        )
    }

    @Test
    fun failurePageExposesRetryAndAuthLoginEntry() {
        val source = source("ui/screens/study/TimetableScreen.kt")
        val failurePage = source.substringAfter("private fun TimetablePageFailure(")
            .substringBefore("/** 失败态的正文")
        val failureContent = source.substringAfter("private fun TimetableFailureContent(")
            .substringBefore("/** 班级 / 课程选择列表的加载骨架")

        assertTrue("失败周页带重试回调", failurePage.contains("onRetry = onRetry") && failurePage.contains("onOpenCredentials = onOpenCredentials"))
        assertTrue("鉴权失效时提供去登录按钮", failureContent.contains("if (isAuth) ({ GoLoginButton(onClick = onOpenCredentials) }) else null"))
        assertTrue("错误态保留重试按钮", failureContent.contains("retryText = \"重试\"") && failureContent.contains("onRetry = onRetry"))
        assertTrue("失败页在周页渲染时绑定 retryWeek", source.contains("onRetry = { retryWeek(pageWeek) }"))
    }

    private fun source(path: String): String {
        val relative = "src/main/java/com/union/campus/$path"
        return listOf(File(relative), File("app/$relative")).first { it.isFile }.readText()
    }
}
