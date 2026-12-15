package com.union.campus

import com.union.campus.ui.screens.life.resolveShowerCascadeTarget
import com.union.campus.ui.screens.life.showerCascadeFallbackId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 洗浴四级位置级联的统一解析链与空列表回落判定。 */
class ShowerCascadeResolveTest {
    private data class Node(val id: String, val name: String = "")

    private val items = listOf(
        Node("first", "第一"),
        Node("current", "当前"),
        Node("saved", "保存"),
        Node("candidate", "候选"),
        Node("named", "名称"),
    )

    @Test fun resolveHitsCurrentSavedCandidateSavedNameThenFirstInOrder() = runBlocking {
        val current = resolveShowerCascadeTarget(
            items = items,
            currentId = "current",
            savedId = "saved",
            savedName = "名称",
            candidateId = { "candidate" },
            idOf = { it.id },
            nameOf = { it.name },
        )
        assertEquals("current", current?.id)

        val saved = resolveShowerCascadeTarget(
            items = items,
            currentId = "missing-current",
            savedId = "saved",
            savedName = "名称",
            candidateId = { "candidate" },
            idOf = { it.id },
            nameOf = { it.name },
        )
        assertEquals("saved", saved?.id)

        val candidate = resolveShowerCascadeTarget(
            items = items,
            currentId = "missing-current",
            savedId = "missing-saved",
            savedName = "名称",
            candidateId = { "candidate" },
            idOf = { it.id },
            nameOf = { it.name },
        )
        assertEquals("candidate", candidate?.id)

        val named = resolveShowerCascadeTarget(
            items = items,
            currentId = "missing-current",
            savedId = "missing-saved",
            savedName = "名称",
            candidateId = { "missing-candidate" },
            idOf = { it.id },
            nameOf = { it.name },
        )
        assertEquals("named", named?.id)

        val first = resolveShowerCascadeTarget(
            items = items,
            currentId = "missing-current",
            savedId = "missing-saved",
            savedName = "missing-name",
            candidateId = { "missing-candidate" },
            idOf = { it.id },
            nameOf = { it.name },
        )
        assertEquals("first", first?.id)
    }

    @Test fun candidateIdIsEvaluatedLazilyOnlyAfterCurrentAndSavedMiss() = runBlocking {
        var calls = 0
        suspend fun resolve(currentId: String, savedId: String): Node? = resolveShowerCascadeTarget(
            items = items,
            currentId = currentId,
            savedId = savedId,
            candidateId = {
                calls++
                "candidate"
            },
            idOf = { it.id },
        )

        assertEquals("current", resolve("current", "saved")?.id)
        assertEquals(0, calls)
        assertEquals("saved", resolve("missing", "saved")?.id)
        assertEquals(0, calls)
        assertEquals("candidate", resolve("missing", "missing")?.id)
        assertEquals(1, calls)
    }

    @Test fun blankSavedNameIsNotGuardedWhenNameLookupIsProvided() = runBlocking {
        val blankNamed = listOf(Node("first", "有名称"), Node("blank", ""))
        val target = resolveShowerCascadeTarget(
            items = blankNamed,
            currentId = "missing",
            savedId = "missing",
            savedName = "",
            idOf = { it.id },
            nameOf = { it.name },
        )
        assertEquals("blank", target?.id)
    }

    @Test fun emptyListResolvesToNull() = runBlocking {
        val target = resolveShowerCascadeTarget(
            items = emptyList<Node>(),
            currentId = "current",
            savedId = "saved",
            savedName = "名称",
            candidateId = { "candidate" },
            idOf = { it.id },
            nameOf = { it.name },
        )
        assertNull(target)
    }

    @Test fun fallbackIdKeepsCurrentFallsBackWhenBlankRejectsZeroAndAllBlank() {
        assertEquals("current", showerCascadeFallbackId("current", "saved"))
        assertEquals("saved", showerCascadeFallbackId("", "saved"))
        assertEquals("saved", showerCascadeFallbackId("   ", "saved"))
        assertNull(showerCascadeFallbackId("0", "saved"))
        assertNull(showerCascadeFallbackId("", "0"))
        assertNull(showerCascadeFallbackId("", ""))
        assertNull(showerCascadeFallbackId("   ", "  "))
    }
}
