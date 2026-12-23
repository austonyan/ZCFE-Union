package com.union.campus

import com.union.campus.domain.EvaluationItem
import com.union.campus.ui.screens.study.EvaluationPendingGuard
import com.union.campus.ui.screens.study.EvaluationPendingJournal
import com.union.campus.ui.screens.study.evaluationAccountKey
import com.union.campus.ui.screens.study.evaluationRecoveryKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** No network or real submission: inject a lost response after the durable begin marker. */
class EvaluationRecovery075Test {
    private class Journal : EvaluationPendingJournal {
        var saved = emptySet<String>()
        var failWrites = false
        override fun read() = saved
        override fun write(keys: Set<String>) {
            check(!failWrites) { "injected storage failure" }
            saved = keys
        }
    }

    private fun course() = EvaluationItem(
        xnxq = "20260", evaluationRoundCode = "R1", courseCode = "C1", teacherCode = "T1",
        evaluationTypeCode = "L1", evaluationStatusCode = "0", courseStatusCode = "0",
        courseName = "课程", teacher = "教师", credits = "2", evaluationType = "理论",
        semesterName = "学期", roundName = "轮次", startsAt = "", endsAt = "",
    )

    @Test fun lostResponseAndRecreatedGuardCannotSubmitAgain() {
        val journal = Journal()
        val first = EvaluationPendingGuard(journal)
        val account = evaluationAccountKey("synthetic-A")
        first.begin(account, course())
        // The process disappears before receiving the response. Recreate from journal only.
        val restored = EvaluationPendingGuard(journal)
        assertTrue(restored.isPending(account, course()))
        assertTrue(runCatching { restored.begin(account, course()) }.isFailure)
    }

    @Test fun pendingOrMissingCourseNeverConfirmsAnAmbiguousWrite() {
        val guard = EvaluationPendingGuard(Journal())
        val account = evaluationAccountKey("synthetic-A")
        guard.begin(account, course())
        guard.reconcile(account, emptyList())
        guard.reconcile(account, listOf(course()))
        assertTrue(guard.isPending(account, course()))
    }

    @Test fun completedStatusClearsMarkerEvenIfListIndicesAndLabelsChanged() {
        val guard = EvaluationPendingGuard(Journal())
        val account = evaluationAccountKey("synthetic-A")
        guard.begin(account, course())
        guard.reconcile(account, listOf(course().copy(courseStatusCode = "1", courseIndex = 9, roundIndex = 3, courseName = "新名称")))
        assertFalse(guard.isPending(account, course()))
    }

    @Test fun accountAndRoundAreIndependentAndNoAccountIsStoredInPlaintext() {
        val journal = Journal()
        val guard = EvaluationPendingGuard(journal)
        val a = evaluationAccountKey("synthetic-A")
        val b = evaluationAccountKey("synthetic-B")
        guard.begin(a, course())
        assertFalse(guard.isPending(b, course()))
        assertFalse(guard.isPending(a, course().copy(evaluationRoundCode = "R2")))
        assertFalse(journal.saved.single().contains("synthetic-A"))
        assertNotEquals(a, b)
        assertEquals("", evaluationAccountKey(""))
    }

    @Test fun onlyExplicitRejectionAllowsRetryWithoutCompletion() {
        val guard = EvaluationPendingGuard(Journal())
        val account = evaluationAccountKey("synthetic-A")
        guard.begin(account, course())
        guard.reject(account, course())
        assertFalse(guard.isPending(account, course()))
        guard.begin(account, course())
        assertTrue(guard.isPending(account, course()))
    }

    @Test fun storageFailureOrMissingAccountStopsBeforeBusinessWrite() {
        val journal = Journal().apply { failWrites = true }
        val guard = EvaluationPendingGuard(journal)
        var submissions = 0
        runCatching { guard.begin(evaluationAccountKey("synthetic-A"), course()); submissions++ }
        runCatching { guard.begin("", course()); submissions++ }
        assertEquals(0, submissions)
    }

    @Test fun draftKeySurvivesStatusChangesButNotAccountOrRoundChanges() {
        val a = evaluationAccountKey("synthetic-A")
        val b = evaluationAccountKey("synthetic-B")
        assertEquals(evaluationRecoveryKey(a, course()), evaluationRecoveryKey(a, course().copy(courseStatusCode = "1")))
        assertNotEquals(evaluationRecoveryKey(a, course()), evaluationRecoveryKey(b, course()))
        assertNotEquals(evaluationRecoveryKey(a, course()), evaluationRecoveryKey(a, course().copy(evaluationRoundCode = "R2")))
    }

    @Test fun logoutAndAccountRebindingKeepMarkerButAnotherAccountIsNotBlocked() {
        val journal = Journal()
        val account = evaluationAccountKey("synthetic-A")
        EvaluationPendingGuard(journal).begin(account, course())
        // Ordinary logout / logout-all do not clear this non-cache journal. Recreate as after login.
        assertTrue(EvaluationPendingGuard(journal).isPending(account, course()))
        assertFalse(EvaluationPendingGuard(journal).isPending(evaluationAccountKey("synthetic-B"), course()))
    }

    @Test fun wipeClearsPersistedKeysAndInvalidatesAlreadyQueuedWriters() {
        val journal = Journal()
        val old = EvaluationPendingGuard(journal)
        val account = evaluationAccountKey("synthetic-A")
        old.begin(account, course())
        EvaluationPendingGuard(journal).clearAll()
        assertTrue(journal.saved.isEmpty())
        assertTrue(EvaluationPendingGuard(journal).pendingKeys().isEmpty())
        assertTrue(runCatching { old.begin(account, course()) }.isFailure)
        assertTrue(runCatching { old.reconcile(account, listOf(course())) }.isFailure)
        assertTrue(journal.saved.isEmpty())
    }

    @Test fun wipeSerializesAfterInFlightJournalWriteAndCannotBeUndoneByOldGuard() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val journal = object : EvaluationPendingJournal {
            var saved = emptySet<String>()
            override fun read() = saved
            override fun write(keys: Set<String>) {
                if (keys.isNotEmpty()) {
                    entered.countDown()
                    check(release.await(5, TimeUnit.SECONDS))
                }
                saved = keys
            }
        }
        val old = EvaluationPendingGuard(journal)
        val clearer = EvaluationPendingGuard(journal)
        val executor = Executors.newFixedThreadPool(2)
        try {
            val writing = executor.submit { old.begin(evaluationAccountKey("synthetic-A"), course()) }
            assertTrue(entered.await(5, TimeUnit.SECONDS))
            val clearing = executor.submit { clearer.clearAll() }
            release.countDown()
            writing.get(5, TimeUnit.SECONDS)
            clearing.get(5, TimeUnit.SECONDS)
            assertTrue(EvaluationPendingGuard(journal).pendingKeys().isEmpty())
            assertTrue(runCatching { old.begin(evaluationAccountKey("synthetic-A"), course()) }.isFailure)
        } finally {
            release.countDown()
            executor.shutdownNow()
        }
    }

    @Test fun unreadableJournalCannotBeTreatedAsAnEmptyJournal() {
        val broken = object : EvaluationPendingJournal {
            override fun read(): Set<String> = error("injected corrupt journal")
            override fun write(keys: Set<String>) = Unit
        }
        val guard = EvaluationPendingGuard(broken)
        assertTrue(runCatching { guard.pendingKeys() }.isFailure)
        assertTrue(runCatching { guard.begin(evaluationAccountKey("synthetic-A"), course()) }.isFailure)
    }
}
