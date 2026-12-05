package com.union.campus.work

import android.content.Context
import androidx.core.content.edit
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.BuildingGroup
import com.union.campus.domain.CourseCell
import com.union.campus.domain.MorningSlot
import com.union.campus.domain.SemesterCalc
import com.union.campus.domain.TimetableData
import com.union.campus.domain.TimetableSchedule
import com.union.campus.domain.TimetableScheduleConfig
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * 上课提醒的系统通知链路：读本地课表缓存，为“今天下一节要提醒的课”安排一个一次性任务
 * [ClassReminderFireWorker]，`initialDelay = 上课时间 - 提前分钟 - now`，到点发通知，点击直达课表页。
 *
 * 之所以不再靠 15 分钟周期直接判断窗口：WorkManager 周期任务不保证准时，Doze 会把它顺延，
 * 默认提前 10 分钟的提醒可能被拖到课前 3 分钟才发出。改为按课次精确排一次性任务后，触发时刻由
 * `initialDelay` 决定（仍受系统省电影响，但不再叠加“最多 15 分钟”的周期误差）。
 *
 * 本周期任务只作为兜底：跨天、系统清理、App 启动时补排下一节；同一课次用“日期 + 课次 + 上课时间”
 * 作为唯一工作名，保证只排一次；[ClassReminderFireWorker] 触发后立刻重排下一节。
 */
class ClassReminderWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        ClassReminderScheduler.ensureNext(applicationContext)
        return Result.success()
    }

    companion object {
        private const val PERIODIC_NAME = "union_class_reminder"
        private const val KICK_NAME = "union_class_reminder_kick"

        /**
         * 兜底周期 + 启动即补排。
         *
         * 真正准点靠一次性任务；周期任务只负责补排（跨天/被系统清掉/App 启动）。
         * 周期从 15 分钟降到 30 分钟：只做兜底，降低唤醒频率。
         */
        fun schedule(context: Context) {
            val wm = WorkManager.getInstance(context)
            val periodic = PeriodicWorkRequestBuilder<ClassReminderWorker>(30, TimeUnit.MINUTES).build()
            // 用 UPDATE 让新的周期对已存在的工作也生效（KEEP 会保留旧的 15 分钟）。
            wm.enqueueUniquePeriodicWork(PERIODIC_NAME, ExistingPeriodicWorkPolicy.UPDATE, periodic)

            // 启动时立即补排一次，避免要等一个周期才排上今天的课。
            val kick = OneTimeWorkRequestBuilder<ClassReminderWorker>().build()
            wm.enqueueUniqueWork(KICK_NAME, ExistingWorkPolicy.REPLACE, kick)
        }
    }
}

/**
 * 一次性触发某节课的提醒（按 [ClassReminderScheduler] 排好的时间点执行）。
 * 触发完立刻补排下一节，保证提醒链不断。
 */
class ClassReminderFireWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val settings = ServiceLocator.settings
        // 用户关掉提醒后，残留的一次性任务直接跳过。
        if (!settings.remindEnabled.first() || !settings.remindClass.first()) return Result.success()

        val key = inputData.getString(KEY_TARGET_KEY) ?: return Result.success()
        val startAt = inputData.getLong(KEY_START_AT, 0L)
        val now = System.currentTimeMillis()

        // 只提醒还没开始（或刚开始不久）的课；被系统拖到开课太久则静默跳过，避免下一节前收到上一条。
        val stillRelevant = startAt > 0L && now <= startAt + GRACE_MS
        val firstTime = ClassReminderDedup.markFired(applicationContext, key)
        if (stillRelevant && firstTime) {
            val minutes = ((startAt - now) / 60_000L).toInt()
            val title = if (minutes <= 0) "上课提醒" else "距上课 $minutes 分钟"
            val text = listOfNotNull(
                inputData.getString(KEY_NAME)?.takeIf { it.isNotBlank() },
                inputData.getString(KEY_LOCATION)?.takeIf { it.isNotBlank() },
                inputData.getString(KEY_START_TEXT)?.takeIf { it.isNotBlank() }?.let { "$it 开始" },
            ).joinToString(" · ")
            UnionNotifications.notify(
                context = applicationContext,
                id = key.hashCode(),
                title = title,
                text = text,
                deepLink = "timetable",
                urgent = minutes <= 5,
            )
        }

        // 触发后重排下一节：严格晚于本节上课时间，避免把同一节再排一遍。
        ClassReminderScheduler.ensureNext(
            context = applicationContext,
            now = System.currentTimeMillis(),
            afterStartAt = startAt,
        )
        return Result.success()
    }

    companion object {
        const val KEY_TARGET_KEY = "target_key"
        const val KEY_START_AT = "start_at"
        const val KEY_START_TEXT = "start_text"
        const val KEY_NAME = "name"
        const val KEY_LOCATION = "location"

        /** 拖到开课后最多再提示 3 分钟（与旧逻辑的容差一致），再晚就跳过。 */
        private const val GRACE_MS = 3 * 60_000L
    }
}

/**
 * 排课逻辑：读设置与本周课表，算出今天要提醒的下一节课，排一个唯一的一次性任务。
 * 与通知/WorkManager 解耦，方便单测。
 */
internal object ClassReminderScheduler {

    private const val FIRE_PREFIX = "union_class_reminder_fire_"

    /**
     * 确保“下一节要提醒的课”已排上一次性任务。
     *
     * @param now 当前时间（毫秒）。
     * @param afterStartAt 只要严格晚于该时刻的课次（触发某节后重排下一节时传入该节上课时间）。
     */
    suspend fun ensureNext(
        context: Context,
        now: Long = System.currentTimeMillis(),
        afterStartAt: Long = Long.MIN_VALUE,
    ) {
        val settings = ServiceLocator.settings
        if (!settings.remindEnabled.first() || !settings.remindClass.first()) return

        val lead = settings.remindClassLead.first().coerceIn(1, 60)
        val semesterDm = settings.timetableSemesterDm.first()
            .ifBlank { settings.currentSemesterDm.first() }
            .ifBlank { SemesterCalc.guessSemesterDm() }
        val week = SemesterCalc.currentWeek(semesterDm, settings.firstWeekStart.first(), now)
        val data = ServiceLocator.entities
            .read("jw.timetable.$semesterDm.w$week", TimetableData.serializer())
            ?.data
            ?: return

        val config = TimetableScheduleConfig(
            j1ToJ6Slot = if (settings.timetableJLate.first()) MorningSlot.Late else MorningSlot.Early,
            fallbackGroup = if (settings.timetableFallbackGroup.first() == 2) {
                BuildingGroup.S1ToS6AndJ7
            } else {
                BuildingGroup.J1ToJ6
            },
        )
        val cells = data.days.firstOrNull { it.day == SemesterCalc.dayOfWeek(now) }?.cells.orEmpty()
        val fired = ClassReminderDedup.firedKeys(context)
        val targets = ClassReminderPlan.targets(cells, config, now, lead, semesterDm, week)
        val next = ClassReminderPlan.next(targets, now, afterStartAt, fired) ?: return

        enqueue(context, next, now)
    }

    private fun enqueue(context: Context, target: ClassReminderPlan.Target, now: Long) {
        val delay = ClassReminderPlan.delayMillis(target, now)
        val builder = OneTimeWorkRequestBuilder<ClassReminderFireWorker>()
            .setInputData(
                workDataOf(
                    ClassReminderFireWorker.KEY_TARGET_KEY to target.key,
                    ClassReminderFireWorker.KEY_START_AT to target.startAt,
                    ClassReminderFireWorker.KEY_START_TEXT to target.startText,
                    ClassReminderFireWorker.KEY_NAME to target.name,
                    ClassReminderFireWorker.KEY_LOCATION to target.location,
                ),
            )
        if (delay > 0L) {
            builder.setInitialDelay(delay, TimeUnit.MILLISECONDS)
        } else {
            // 已进入该提醒窗口（如 App 启动时补排）：用 expedited 尽量立刻发出，
            // 超出配额时降级为普通任务。exact alarm 需要特殊权限，这里不用。
            builder.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
        }
        // 唯一工作名 = 日期 + 课次：同一课次只会存在一个待执行任务。
        WorkManager.getInstance(context).enqueueUniqueWork(
            FIRE_PREFIX + target.key,
            ExistingWorkPolicy.KEEP,
            builder.build(),
        )
    }
}

/** 纯计算：把今天的课程换算成可调度的提醒目标。 */
internal object ClassReminderPlan {

    /** 一次提醒目标（某天某一节课）。 */
    data class Target(
        val key: String,
        val startAt: Long,
        val triggerAt: Long,
        val startText: String,
        val name: String,
        val location: String,
    )

    /** 今天所有有效课次，按上课时间升序；同一课次只保留一条。 */
    fun targets(
        cells: List<CourseCell>,
        config: TimetableScheduleConfig,
        now: Long,
        leadMinutes: Int,
        semesterDm: String,
        week: Int,
    ): List<Target> {
        val date = SemesterCalc.todayText(now)
        return cells.mapNotNull { cell ->
            val start = TimetableSchedule.courseSchedule(cell, config)?.start ?: return@mapNotNull null
            val startAt = SemesterCalc.timeToMillisToday(start, now) ?: return@mapNotNull null
            Target(
                key = listOf(semesterDm, week, date, cell.id, start).joinToString("|"),
                startAt = startAt,
                triggerAt = startAt - leadMinutes * 60_000L,
                startText = start,
                name = cell.name,
                location = cell.location,
            )
        }.distinctBy { it.key }
            .sortedBy { it.startAt }
    }

    /** 下一节要提醒的课：还没开始、没被提醒过、且严格晚于 [afterStartAt]。 */
    fun next(
        targets: List<Target>,
        now: Long,
        afterStartAt: Long = Long.MIN_VALUE,
        fired: Set<String> = emptySet(),
    ): Target? = targets.firstOrNull {
        it.startAt > now && it.startAt > afterStartAt && it.key !in fired
    }

    /** 距触发还有多久（毫秒）；已进入窗口则为 0，立即触发。 */
    fun delayMillis(target: Target, now: Long): Long =
        (target.triggerAt - now).coerceAtLeast(0L)
}

/**
 * 上课提醒的去重 / 已提醒课次记录：键里带日期，跨天自动清空。
 * 既保证“同一课次只提醒一次”，也让调度能跳过已提醒的课次。
 */
internal object ClassReminderDedup {
    private const val PREFS = "union_class_reminder_state"
    private const val KEY_DAY = "day"

    /** 今天已提醒过的课次 key 集合。 */
    fun firedKeys(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_DAY, "") != LocalDate.now().toString()) return emptySet()
        return prefs.all.keys.filter { it != KEY_DAY && prefs.getBoolean(it, false) }.toSet()
    }

    /** 标记某课次已提醒；首次标记返回 true，重复标记返回 false。 */
    fun markFired(context: Context, key: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val today = LocalDate.now().toString()
        if (prefs.getString(KEY_DAY, "") != today) {
            // 跨天一次性清空旧标记并落当天的日期（ktx edit 扩展自动 apply）。
            prefs.edit { clear(); putString(KEY_DAY, today) }
        }
        if (prefs.getBoolean(key, false)) return false
        prefs.edit { putBoolean(key, true) }
        return true
    }
}
