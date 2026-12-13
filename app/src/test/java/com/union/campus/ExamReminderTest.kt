package com.union.campus

import com.union.campus.data.store.EntityCache
import com.union.campus.data.store.EntityStore
import com.union.campus.domain.Exam
import com.union.campus.domain.ExamsData
import com.union.campus.work.ExamReminder
import com.union.campus.work.dueExamReminders
import com.union.campus.work.runExamReminders
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

class ExamReminderTest {
    private val term = "20260"
    private val day = LocalDate.of(2026, 12, 15)
    private val start = day.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val hour = TimeUnit.HOURS.toMillis(1)
    private val exam = Exam("ks-1", "软件工程", "2026-12-15 09:00-11:00", "J1-101", "05")
    private val cache = MemoryCache()

    private fun save(vararg exams: Exam) {
        cache.write("jw.exams.$term", ExamsData.serializer(), ExamsData(term, exams.toList(), 1L))
    }

    private fun poll(
        now: Long,
        enabled: Boolean = true,
        examEnabled: Boolean = true,
        semester: String = term,
        accepted: (ExamReminder) -> Boolean = { true },
    ): List<ExamReminder> {
        val attempts = mutableListOf<ExamReminder>()
        runExamReminders(cache, enabled, examEnabled, semester, now) {
            attempts += it
            accepted(it)
        }
        return attempts
    }

    @Test
    fun windowIncludesExactly24HoursAndStopsAtStartEvenIfTheExamIsStillOngoing() {
        val data = ExamsData(term, listOf(exam, exam.copy(id = "other", time = "时间待定")), 1L)
        fun due(now: Long) = dueExamReminders(data, now, emptySet())
        assertTrue(due(start - 24 * hour - 1).isEmpty())
        assertEquals("软件工程 · 2026.12.15 09:00-11:00 · J1-101", due(start - 24 * hour).single().body)
        assertEquals(start, due(start - 1).single().startMs)
        for (now in listOf(start, start + hour, start + 2 * hour, start + 3 * hour)) {
            assertTrue(due(now).isEmpty())
        }
    }

    @Test
    fun eachExamGetsOneReminderAcrossMidnightAndFailedDeliveriesCanRetryIndependently() {
        val second = exam.copy(id = "ks-2", courseName = "会计", time = "2026-12-15 14:00-16:00")
        save(second, exam, exam)
        val first = poll(start - 12 * hour) { it.startMs == start }
        assertEquals(listOf(start, start + 5 * hour), first.map { it.startMs })
        assertNotEquals(first[0].key, first[1].key)
        save(exam, second)
        assertEquals(listOf(first[1]), poll(start - 8 * hour))
        assertTrue(poll(start - 1).isEmpty())
    }

    @Test
    fun missingOrWrongTermCacheAndEitherSwitchOffSuppressDelivery() {
        val now = start - hour
        assertTrue(poll(now).isEmpty())
        cache.write("jw.exams.$term", ExamsData.serializer(), ExamsData("20261", listOf(exam), 1L))
        assertTrue(poll(now).isEmpty())
        save(exam)
        assertTrue(poll(now, enabled = false).isEmpty())
        assertTrue(poll(now, examEnabled = false).isEmpty())
        assertTrue(poll(now, enabled = false, examEnabled = false).isEmpty())
        assertEquals(1, poll(now, semester = "").size)
        assertTrue(poll(now).isEmpty())
    }

    @Test
    fun rescheduledExamUsesOnlyTheLatestWindowEvenAfterTheOriginalWasDelivered() {
        save(exam)
        val first = poll(start - 24 * hour).single()
        save(exam.copy(time = "2026-12-16 09:00-11:00"))
        assertTrue(poll(start - 1).isEmpty())
        val moved = poll(start).single()
        assertNotEquals(first.key, moved.key)
        assertTrue(moved.body.contains("2026.12.16"))
        assertTrue(poll(start + hour).isEmpty())
    }

    @Test
    fun removingOrPostponingBeforeTheWindowLeavesNoScheduledDelivery() {
        val other = exam.copy(id = "ks-2", courseName = "历史")
        save(exam, other)
        assertTrue(poll(start - 25 * hour).isEmpty())
        save(exam.copy(note = "已取消"), other.copy(time = "2026-12-17 09:00-11:00"))
        assertTrue(poll(start - hour).isEmpty())
        save()
        assertTrue(poll(start + 25 * hour).isEmpty())
    }

    @Test
    fun generatedIdsAndDisplayFieldsDoNotChangeIdentityButDistinctExamsStillFire() {
        val noId = exam.copy(id = "exam_0")
        val other = noId.copy(id = "exam_1", courseName = "会计")
        save(noId, other)
        val first = poll(start - 4 * hour)
        assertEquals(2, first.map { it.key }.distinct().size)
        save(
            other.copy(id = "exam_0"),
            noId.copy(id = "exam_1", time = "2026/12/15 9:00–11:00", location = "J2-201", seatNo = "19"),
        )
        assertTrue(poll(start - 3 * hour).isEmpty())
        save(exam, exam.copy(id = "ks-2"))
        assertEquals(2, poll(start - 2 * hour).size)
        save(exam.copy(location = "J3-301", seatNo = "09"))
        assertTrue(poll(start - hour).isEmpty())
    }

    @Test
    fun missingFieldsAndRepositoryPlaceholdersAreOmittedFromNotificationBody() {
        save(
            exam.copy(courseName = "未知课程", location = "以教务通知为准"),
            exam.copy(id = "ks-2", location = ""),
        )
        assertEquals(
            listOf("2026.12.15 09:00-11:00", "软件工程 · 2026.12.15 09:00-11:00"),
            poll(start - hour).map { it.body },
        )
    }

    private class MemoryCache : EntityCache {
        private val values = mutableMapOf<String, String>()
        override fun <T> read(key: String, serializer: KSerializer<T>): EntityStore.Entry<T>? =
            values[key]?.let { EntityStore.Entry(Json.decodeFromString(serializer, it), 1L) }

        override fun <T> write(key: String, serializer: KSerializer<T>, data: T) {
            values[key] = Json.encodeToString(serializer, data)
        }

        override fun remove(key: String) { values.remove(key) }
        override fun removeByPrefix(prefix: String) { values.keys.removeAll { it.startsWith(prefix) } }
    }
}
