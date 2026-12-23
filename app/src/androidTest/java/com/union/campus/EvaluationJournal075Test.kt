package com.union.campus

import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.union.campus.ui.screens.study.EvaluationFileJournal
import com.union.campus.ui.screens.study.EvaluationJournalUnavailable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

/** Local synthetic files only; no credentials, repositories, networking or real evaluation writes. */
@RunWith(AndroidJUnit4::class)
class EvaluationJournal075Test {
    @Test fun journalUsesNoBackupLocationAndCorruptionRequiresExplicitRecovery() {
        val base = ApplicationProvider.getApplicationContext<android.content.Context>()
        val isolated = File(base.cacheDir, "evaluation-journal-test-${UUID.randomUUID()}").apply { mkdirs() }
        val noBackup = File(isolated, "no_backup").apply { mkdirs() }
        val context = object : ContextWrapper(base) {
            override fun getNoBackupFilesDir(): File = noBackup
        }
        try {
            val journal = EvaluationFileJournal(context)
            val scopedKey = "a".repeat(64)
            journal.write(setOf(scopedKey))
            val stored = File(noBackup, "evaluation_pending.json")
            assertTrue(stored.isFile)
            assertEquals(setOf(scopedKey), EvaluationFileJournal(context).read())
            stored.writeText("[\"not-a-valid-scope-key\"]")
            assertTrue(runCatching { EvaluationFileJournal(context).read() }.exceptionOrNull() is EvaluationJournalUnavailable)
            stored.writeText("{invalid-json")
            assertTrue(runCatching { EvaluationFileJournal(context).read() }.exceptionOrNull() is EvaluationJournalUnavailable)
            // Explicit full wipe is allowed to recover a corrupt journal; ordinary reads never erase it.
            EvaluationFileJournal.clear(context)
            assertTrue(EvaluationFileJournal(context).read().isEmpty())
        } finally {
            isolated.deleteRecursively()
        }
    }
}
