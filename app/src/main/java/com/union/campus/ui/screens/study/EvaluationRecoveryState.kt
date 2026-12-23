package com.union.campus.ui.screens.study

import android.content.Context
import android.util.AtomicFile
import com.union.campus.core.AppJson
import com.union.campus.domain.EvaluationItem
import com.union.campus.data.repo.hasCoreEvaluationIds
import java.io.File
import java.security.MessageDigest
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.serializer

/** Stable identity excludes mutable status, display labels and upstream list positions. */
internal fun evaluationAccountKey(account: String): String =
    account.trim().takeIf { it.isNotEmpty() }?.let(::evaluationDigest).orEmpty()

private fun evaluationDigest(value: String): String = MessageDigest.getInstance("SHA-256")
    .digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

internal fun evaluationRecoveryKey(accountKey: String, item: EvaluationItem): String = evaluationDigest(
    listOf(accountKey, item.xnxq, item.evaluationRoundCode, item.courseCode, item.teacherCode, item.evaluationTypeCode)
        .joinToString("") { "${it.length}:$it" },
)

internal interface EvaluationPendingJournal {
    fun read(): Set<String>
    fun write(keys: Set<String>)
}

internal const val EVALUATION_JOURNAL_RECOVERY_MESSAGE =
    "本地评教提交记录无法读取，已暂停提交以避免重复。请先到官方教务核对；可重试读取，记录损坏时需在「隐私与安全」清除全部数据后重新登录。"

internal class EvaluationJournalUnavailable(cause: Exception) :
    IllegalStateException(EVALUATION_JOURNAL_RECOVERY_MESSAGE, cause)

/** Unlike a best-effort cache, a failed durable write must prevent submission. Contains no answers. */
internal class EvaluationFileJournal(context: Context) : EvaluationPendingJournal {
    // Safety journal, not a disposable cache: ordinary logout/cache clearing must not erase it.
    private val file = AtomicFile(File(context.noBackupFilesDir, "evaluation_pending.json"))
    private val serializer = SetSerializer(String.serializer())
    private val keyPattern = Regex("[0-9a-f]{64}")
    override fun read(): Set<String> {
        if (!file.baseFile.exists() && !File("${file.baseFile.path}.bak").exists()) return emptySet()
        return try {
            AppJson.instance.decodeFromString(serializer, file.openRead().bufferedReader().use { it.readText() })
                .also { keys -> check(keys.all { keyPattern.matches(it) }) }
        } catch (error: Exception) {
            throw EvaluationJournalUnavailable(error)
        }
    }

    override fun write(keys: Set<String>) {
        check(keys.all { keyPattern.matches(it) })
        check(file.baseFile.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
        val stream = file.startWrite()
        try {
            stream.write(AppJson.instance.encodeToString(serializer, keys).toByteArray(Charsets.UTF_8))
            file.finishWrite(stream)
        } catch (error: Exception) {
            file.failWrite(stream)
            throw error
        }
    }

    companion object {
        fun clear(context: Context) {
            EvaluationPendingGuard(EvaluationFileJournal(context)).clearAll()
        }
    }
}

/** One-shot write journal: failure/cancellation leaves the marker; recovery only reads server state. */
internal class EvaluationPendingGuard(private val journal: EvaluationPendingJournal) {
    // All screen instances share the same journal; serialize read-modify-write across recreation.
    companion object {
        private val lock = Any()
        private var generation = 0L
    }
    private val generationAtCreation = synchronized(lock) { generation }

    fun ensureCurrent() = synchronized(lock) {
        check(generationAtCreation == generation) { "本地数据已清除，请重新打开教学评价" }
    }

    fun pendingKeys(): Set<String> = synchronized(lock) { ensureCurrent(); journal.read() }

    fun clearAll() = synchronized(lock) {
        journal.write(emptySet())
        // Invalidate already-created guards: a queued pre-wipe task cannot recreate the journal.
        generation++
    }

    fun isPending(account: String, item: EvaluationItem): Boolean =
        evaluationRecoveryKey(account, item) in pendingKeys()

    fun begin(account: String, item: EvaluationItem) = synchronized(lock) {
        ensureCurrent()
        check(account.isNotBlank()) { "请重新登录教务后再提交评价" }
        check(hasCoreEvaluationIds(item)) { "课程评教信息不完整，请刷新列表" }
        val key = evaluationRecoveryKey(account, item)
        val keys = journal.read()
        check(key !in keys) { "上次提交结果待核实，请先刷新教学评价列表" }
        journal.write(keys + key)
    }

    fun reject(account: String, item: EvaluationItem) = synchronized(lock) {
        ensureCurrent()
        journal.write(journal.read() - evaluationRecoveryKey(account, item))
    }

    fun reconcile(account: String, courses: List<EvaluationItem>): Set<String> = synchronized(lock) {
        ensureCurrent()
        val keys = journal.read()
        val completed = courses.filter { it.courseStatusCode == "1" }.map { evaluationRecoveryKey(account, it) }.toSet()
        val remaining = keys - completed
        if (remaining != keys) journal.write(remaining)
        remaining
    }
}

