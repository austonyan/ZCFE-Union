package com.union.campus

import com.union.campus.ui.common.UiFailure
import com.union.campus.ui.common.UiState
import com.union.campus.ui.common.failWith
import com.union.campus.ui.prism.PrismScreenState
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * C23 状态契约：刷新失败必须保留已显示内容。
 *
 * 有快照（Ready）时失败只交出横幅、状态原样保留；完全没有快照才整页 Failed。
 * 学习通作业与成绩两页都走这条契约，所以在这里核对一次。
 */
class UiFailureRetentionTest {

    private val updatedAt = 1_800_000_000_000L

    @Test
    fun readyKeepsContentAndOnlyAddsBanner() {
        val ready = UiState.Ready(listOf("高等数学"), updatedAt)
        val result = ready.failWith(UiFailure("网络不可用"))

        assertSame(ready, result.state)
        assertEquals("网络不可用", result.failure?.message)
        assertEquals(false, result.failure?.isAuth)
        // 更新时间随快照一起保留，页面不会因此丢掉「xx 更新」。
        assertEquals(updatedAt, (result.state as UiState.Ready).updatedAt)
    }

    @Test
    fun readyKeepsAuthFailureAsLoginBanner() {
        val ready = UiState.Ready(listOf("高等数学"), updatedAt)
        val result = ready.failWith(UiFailure("登录已失效", isAuth = true))

        assertTrue(result.state is UiState.Ready)
        assertEquals(true, result.failure?.isAuth)
        assertTrue(result.failure?.bannerTitle?.contains("登录已失效") == true)
    }

    @Test
    fun firstLoadWithoutSnapshotFailsWholePage() {
        val result = UiState.Loading.failWith(UiFailure("网络不可用"))

        assertEquals(UiState.Failed("网络不可用"), result.state)
        // 已经整页失败，不再叠横幅。
        assertNull(result.failure)
    }

    @Test
    fun emptyStateWithoutSnapshotFailsWholePage() {
        val empty: UiState<String> = UiState.Empty("课程里还没有作业")
        val result = empty.failWith(UiFailure("登录已失效", isAuth = true))

        assertEquals(UiState.Failed("登录已失效", isAuth = true), result.state)
        assertNull(result.failure)
    }

    @Test
    fun refreshInProgressKeepsReadySnapshotInsteadOfClearingContent() {
        val ready = UiState.Ready(listOf("高等数学"), updatedAt)
        val refreshing = PrismScreenState<List<String>>(phase = ready).withRefreshing(true)

        assertTrue(refreshing.refreshing)
        assertSame("刷新只切 refreshing 标记，不清空已显示快照", ready, refreshing.phase)
        assertEquals(listOf("高等数学"), refreshing.data)
        assertEquals(updatedAt, refreshing.updatedAt)
    }

    @Test
    fun gradesAndHomeworkPagesRouteFailureThroughSnapshotRetention() {
        val grades = source("ui/screens/study/GradesScreen.kt")
        val homework = source("ui/screens/homework/HomeworkScreen.kt")

        val commitFailure = grades.substringAfter("fun commitFailure(")
            .substringBefore("/** 按学期与口径键读取一次成绩")
        assertTrue("成绩失败优先取缓存或当前快照", commitFailure.contains("val snapshot = cached ?: state.dataOrNull()"))
        assertTrue(
            "有快照时留在 Ready 并写入失败横幅字段/鉴权标记",
            commitFailure.contains("UiState.Ready(snapshot, snapshotAt, failedMessage = message, failedAuth = isAuth)"),
        )
        assertTrue(
            "无快照才允许整页 Failed",
            commitFailure.contains("} else {\n            UiState.Failed(message, isAuth = isAuth)"),
        )
        assertTrue("成绩页在 Ready 内容上方叠失败横幅", grades.contains("UiFailureBanner(") && grades.contains("failure = UiFailure(message = drift, isAuth = driftAuth)"))

        val applyFailure = homework.substringAfter("fun applyFailure(f: UiFailure) {")
            .substringBefore("fun load(")
        assertTrue("作业页失败走共享 failWith 契约", applyFailure.contains("val result = screen.phase.failWith(f)"))
        assertTrue("保留状态并单独维护横幅", applyFailure.contains("screen = screen.withPhase(result.state)") && applyFailure.contains("failure = result.failure"))
        assertTrue("作业页 Ready 内容叠失败横幅", homework.contains("failure = activeFailure") && homework.contains("UiFailureBanner("))
        assertFalse("刷新失败路径不得无条件把作业页整页置为 Failed", homework.contains("catch (e: Exception) {\n                screen = screen.withPhase(UiState.Failed("))
    }

    private fun source(path: String): String {
        val relative = "src/main/java/com/union/campus/$path"
        return listOf(File(relative), File("app/$relative")).first { it.isFile }.readText()
    }
}
