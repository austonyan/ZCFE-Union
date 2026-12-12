package com.union.campus.data.store

import org.junit.Assert.assertEquals
import org.junit.Test

class ClassTimetableHistoryTest {

    @Test
    fun existingCodeMovesToFrontWithLatestDetails() {
        val first = entry("a")
        val previous = entry("b")
        val last = entry("c")
        val updated = previous.copy(name = "更新后的班级名称")

        val actual = ClassTimetableHistory.merge(listOf(first, previous, last), updated)

        assertEquals(listOf(updated, first, last), actual)
    }

    @Test
    fun defaultCapKeepsOnlyTenMostRecentClasses() {
        val existing = (1..12).map { entry(it.toString()) }
        val latest = entry("latest")

        val actual = ClassTimetableHistory.merge(existing, latest)

        assertEquals(listOf(latest) + existing.take(9), actual)
        assertEquals(10, actual.size)
    }

    @Test
    fun customCapTruncatesAfterDeduplication() {
        val first = entry("a")
        val second = entry("b")
        val third = entry("c")
        val latest = entry("latest")

        val actual = ClassTimetableHistory.merge(listOf(first, first, second, third), latest, cap = 3)

        assertEquals(listOf(latest, first, second), actual)
    }

    @Test
    fun emptyHistoryAddsFirstClass() {
        val latest = entry("first")

        assertEquals(listOf(latest), ClassTimetableHistory.merge(emptyList(), latest))
    }

    @Test
    fun sameCodeAndNameAcrossGradesIsOneClass() {
        val previous = entry("same", gradeYear = "2025")
        val latest = previous.copy(gradeYear = "2026")

        assertEquals(listOf(latest), ClassTimetableHistory.merge(listOf(previous), latest))
    }

    @Test
    fun differentCodesKeepTheirRelativeOrderEvenWhenNamesMatch() {
        val existing = listOf(
            entry("c", name = "同名班级"),
            entry("a", name = "同名班级"),
            entry("b", name = "同名班级"),
        )
        val latest = entry("latest", name = "同名班级")

        assertEquals(listOf(latest) + existing, ClassTimetableHistory.merge(existing, latest))
    }

    @Test
    fun duplicateExistingCodesKeepFirstOccurrenceWithoutMutatingInput() {
        val first = entry("a")
        val second = entry("b")
        val existing = mutableListOf(first, second, first.copy(gradeYear = "2024"))
        val original = existing.toList()
        val latest = entry("latest")

        val actual = ClassTimetableHistory.merge(existing, latest)

        assertEquals(listOf(latest, first, second), actual)
        assertEquals(original, existing)
    }

    @Test
    fun nonPositiveCapReturnsEmptyHistory() {
        val latest = entry("latest")

        assertEquals(emptyList<RecentClassTimetable>(), ClassTimetableHistory.merge(listOf(entry("a")), latest, cap = 0))
        assertEquals(emptyList<RecentClassTimetable>(), ClassTimetableHistory.merge(listOf(entry("a")), latest, cap = -1))
    }

    private fun entry(
        code: String,
        name: String = "班级$code",
        gradeYear: String = "2026",
    ) = RecentClassTimetable(code = code, name = name, gradeYear = gradeYear)
}
