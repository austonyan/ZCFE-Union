package com.union.campus.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.union.campus.core.TimeText
import com.union.campus.data.store.EntityCache
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.ExamsData
import com.union.campus.domain.SemesterCalc
import com.union.campus.domain.classifyExams
import kotlinx.coroutines.flow.first
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.util.concurrent.TimeUnit

/** 每半小时只查当前学期的本地考试安排。WorkManager 在省电模式下可能推迟执行。 */
class ExamReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val settings = ServiceLocator.settings
        runExamReminders(
            cache = ServiceLocator.entities,
            enabled = settings.remindEnabled.first(),
            examEnabled = settings.remindExam.first(),
            semesterDm = settings.currentSemesterDm.first(),
            now = System.currentTimeMillis(),
        ) { reminder ->
            UnionNotifications.notify(
                context = applicationContext,
                id = "exam:${reminder.key}".hashCode(),
                title = "考试提醒",
                text = reminder.body,
                deepLink = "exams",
            )
        }
        return Result.success()
    }

    companion object {
        fun schedule(context: Context) {
            val wm = WorkManager.getInstance(context)
            wm.enqueueUniquePeriodicWork(
                "union_exam_reminder",
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<ExamReminderWorker>(30, TimeUnit.MINUTES).build(),
            )
            // 周期任务首次执行要等满一个周期；App 启动时立即补投一轮（期刊去重，多跑无害），
            // 避免安装/更新后首次打开已在 24 小时窗口内却等不到下一轮。与上课提醒的 kick 同模式。
            val kick = OneTimeWorkRequestBuilder<ExamReminderWorker>().build()
            wm.enqueueUniqueWork("union_exam_reminder_kick", ExistingWorkPolicy.REPLACE, kick)
        }
    }
}

private const val JOURNAL = "jw.exam.reminder.journal"
private val journalSerializer = MapSerializer(String.serializer(), Long.serializer())
private val indexId = Regex("exam_\\d+")
private val windowMs = TimeUnit.HOURS.toMillis(24)

internal data class ExamReminder(val key: String, val startMs: Long, val body: String)

/** 只从本轮缓存选取 [开考前 24 小时, 开考) 内的场次，改期或移除后没有旧任务需要撤销。 */
internal fun dueExamReminders(data: ExamsData, now: Long, sent: Set<String>): List<ExamReminder> =
    classifyExams(data.exams, now).preparing.mapNotNull { (exam, range) ->
        if (range.startMs - now !in 1..windowMs) return@mapNotNull null

        // 缺教务 ID 时仓库填入 exam_序号，重排就会变。优先用真实 ID，否则以课程名区分。
        // 起止时刻都是场次版本的一部分，日期格式、座位和地点变化不会重新触发。
        val id = exam.id.trim().takeUnless { it.isEmpty() || indexId.matches(it) }
        val identity = if (id != null) "id:$id" else "course:${exam.courseName.trim()}"
        val key = "${data.semesterDm}|$identity|${range.startMs}|${range.endMs}"
        if (key in sent) return@mapNotNull null
        val body = listOfNotNull(
            exam.courseName.trim().takeUnless { it.isEmpty() || it == "未知课程" },
            TimeText.normalize(exam.time),
            exam.location.trim().takeUnless { it.isEmpty() || it == "以教务通知为准" },
        ).joinToString(" · ")
        ExamReminder(key, range.startMs, body)
    }.distinctBy { it.key }

/** 沿用提醒日志的实体缓存，随 jw.* 解绑清理。跨午夜保留到开考，系统未放行的下轮再试。 */
internal fun runExamReminders(
    cache: EntityCache,
    enabled: Boolean,
    examEnabled: Boolean,
    semesterDm: String,
    now: Long,
    notify: (ExamReminder) -> Boolean,
) {
    if (!enabled || !examEnabled) return
    val term = semesterDm.ifBlank { SemesterCalc.guessSemesterDm(now) }
    val data = cache.read("jw.exams.$term", ExamsData.serializer())?.data ?: return
    if (data.semesterDm != term) return
    val journal = cache.read(JOURNAL, journalSerializer)?.data.orEmpty()
    val delivered = dueExamReminders(data, now, journal.keys).filter(notify)
    if (delivered.isNotEmpty()) {
        val updated = journal.filterValues { it > now } + delivered.associate { it.key to it.startMs }
        cache.write(JOURNAL, journalSerializer, updated)
    }
}
