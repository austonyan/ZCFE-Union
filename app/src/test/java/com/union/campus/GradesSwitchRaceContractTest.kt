package com.union.campus

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 审计 A18 回归契约：快速切换成绩学期/口径时，旧响应不得覆盖新选择。
 *
 * 竞态修复位于 GradesScreen 的请求键与可取消 Job；这里锁定「取消旧任务 + 提交前
 * 校验 semesterDm/effective 键」两条路径（成功、失败、刷新与自动找学期）。
 */
class GradesSwitchRaceContractTest {

    @Test
    fun loadCapturesRequestKeyCancelsPreviousJobAndChecksKeyBeforeCommit() {
        val source = source("ui/screens/study/GradesScreen.kt")
        val load = source.substringAfter("fun load(force: Boolean = false) {")
            .substringBefore("/**\n     * 空学期里用户主动点")
        val loadInner = source.substringAfter("suspend fun loadInner(force: Boolean, requestKey: String): GradesLoadSource {")
            .substringBefore("fun load(force: Boolean = false) {")

        assertTrue("页面持有可取消 Job", source.contains("var loadJob by remember { mutableStateOf<Job?>(null) }"))
        assertTrue("发起加载时捕获当前学期/口径请求键", load.contains("val requestKey = \"\$semesterDm/\${effective}\""))
        assertTrue("切换学期/口径或重试前取消旧请求", load.contains("loadJob?.cancel()"))
        assertTrue("新请求绑定请求键", load.contains("loadJob = launchUi { loadInner(force, requestKey) }"))
        assertTrue("请求前快照当前学期与口径", loadInner.contains("val semDm = semesterDm") && loadInner.contains("val eff = effective"))
        assertTrue(
            "成功响应只有仍匹配当前选择才写入 state",
            loadInner.contains("if (\"\$semesterDm/\${effective}\" == requestKey) {\n                state = UiState.Ready(data, data.fetchedAt)"),
        )
        assertTrue(
            "未绑定缓存回读同样校验请求键",
            loadInner.contains("if (\"\$semesterDm/\${effective}\" == requestKey) {\n                state = cached?.let { UiState.Ready(it.data, it.updatedAt) }"),
        )
    }

    @Test
    fun failureAndRefreshPathsIgnoreStaleResponsesAndKeepSnapshot() {
        val source = source("ui/screens/study/GradesScreen.kt")
        val commitFailure = source.substringAfter("fun commitFailure(requestKey: String, message: String, isAuth: Boolean, cached: GradesData?, cachedAt: Long) {")
            .substringBefore("/** 按学期与口径键读取一次成绩")
        val refresh = source.substringAfter("fun refresh() {")
            .substringBefore("LaunchedEffect(Unit)")

        assertTrue("失败提交前校验请求键，旧请求失败直接丢弃", commitFailure.trimStart().startsWith("if (\"\$semesterDm/\${effective}\" != requestKey) return"))
        assertTrue(
            "有缓存或已有快照时保留快照并叠加失败提示",
            commitFailure.contains("val snapshot = cached ?: state.dataOrNull()") &&
                commitFailure.contains("UiState.Ready(snapshot, snapshotAt, failedMessage = message, failedAuth = isAuth)"),
        )
        assertTrue("刷新保留当前快照而不是整页 Loading", refresh.contains("val snapshot = state.dataOrNull()") && refresh.contains("UiState.Ready(snapshot, snapshotAt)"))
        assertTrue("刷新也取消旧任务并校验请求键", refresh.contains("loadJob?.cancel()") && refresh.contains("loadInner(force = true, requestKey = requestKey)") && refresh.contains("if (\"\$semesterDm/\${effective}\" != requestKey) return@launchUi"))
    }

    @Test
    fun autoRevealLatestSemesterStopsWhenUserChangedSelection() {
        val source = source("ui/screens/study/GradesScreen.kt")
        val reveal = source.substringAfter("fun openLatestGradedSemester() {")
            .substringBefore("/** 顶栏刷新")

        assertTrue("扫描最近有成绩学期前取消旧任务", reveal.contains("loadJob?.cancel()"))
        assertTrue("记录扫描起始学期", reveal.contains("val startDm = semesterDm"))
        assertTrue(
            "扫描期间用户改选学期后立即停手，不把选择改回去",
            reveal.contains("if (semesterDm != startDm) return@launchUi") &&
                reveal.contains("if (semesterDm == startDm) semesterDm = candidate.dm"),
        )
        assertTrue("选择变更统一由 LaunchedEffect 触发加载", source.contains("LaunchedEffect(semesterDm, effective)") && source.contains("load(force = true)"))
    }

    private fun source(path: String): String {
        val relative = "src/main/java/com/union/campus/$path"
        return listOf(File(relative), File("app/$relative")).first { it.isFile }.readText()
    }
}
