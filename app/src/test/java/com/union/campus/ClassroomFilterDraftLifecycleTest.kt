package com.union.campus

import com.union.campus.ui.screens.life.ClassroomFilterDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassroomFilterDraftLifecycleTest {
    @Test
    fun cancelAndImmediateReopen_resetFromCommitted_withoutWaitingForAnimation() {
        val committed = setOf(2, 3)
        val draft = ClassroomFilterDraft(emptySet<Int>())
        draft.open(committed)
        draft.value = (5..8).toSet()
        draft.close()
        assertFalse(draft.visible)
        // 关闭不清内容，退场动画仍能渲染最后一帧。
        assertEquals((5..8).toSet(), draft.value)
        assertEquals(setOf(2, 3), committed)
        // 不经过退场、卸载或重组，打开事件本身就恢复已提交值。
        draft.open(committed)
        assertTrue(draft.visible)
        assertEquals(committed, draft.value)
    }

    @Test
    fun clearOnlyChangesDraft_andApplyThenReopenUsesNewCommittedValue() {
        var committed = setOf(1, 2)
        val draft = ClassroomFilterDraft(emptySet<Int>())
        draft.open(committed)
        draft.value = emptySet()
        assertEquals(setOf(1, 2), committed)
        draft.close()
        draft.open(committed)
        assertEquals(setOf(1, 2), draft.value)
        draft.value = emptySet()
        committed = draft.value
        draft.close()
        draft.open(committed)
        assertTrue(draft.value.isEmpty())
        draft.value = setOf(10, 3, 7)
        committed = draft.value
        draft.close()
        draft.open(committed)
        assertEquals(setOf(3, 7, 10), draft.value)
    }
}
