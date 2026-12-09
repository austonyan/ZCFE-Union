package com.union.campus

import com.union.campus.ui.common.UiFailure
import com.union.campus.ui.common.UiState
import com.union.campus.ui.common.failWith
import org.junit.Assert.assertEquals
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
}
