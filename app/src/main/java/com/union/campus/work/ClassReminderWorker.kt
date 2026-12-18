package com.union.campus.work

import android.content.Context
import androidx.core.content.edit
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkerParameters
import com.union.campus.domain.CourseCell
import com.union.campus.domain.SemesterCalc
import com.union.campus.domain.TimetableSchedule
import com.union.campus.domain.TimetableScheduleConfig
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * 上课提醒兜底周期入口：真正准点与常驻三态（课前倒计时 → 已上课 → 课中进度）
 * 由 [ClassLiveScheduler] 的 AlarmManager 精确边界闹钟 + 分钟对账链负责，
 * 本周期任务只周期性触发同一份对账，覆盖闹钟被系统清理等极端情况。
 * 对账幂等、提醒去重共用 [ClassReminderDedup]，重复触发不会双发。
 * [ClassReminderFireWorker] 仅为吸收旧版本已排的一次性任务而保留，触发时同样只做对账。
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
            // 用 UPDATE 让新的周期对已存在的工作也生效（KEEP 会保留旧的 15 分钟）。
            enqueuePeriodic<ClassReminderWorker>(
                context,
                PERIODIC_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                30,
                TimeUnit.MINUTES,
            )

            // 启动时立即补排一次，避免要等一个周期才排上今天的课。
            enqueueOnce<ClassReminderWorker>(context, KICK_NAME, ExistingWorkPolicy.REPLACE)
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
        // 旧版本已排的一次性任务残留触发：不再直接发通知（会与精确闹钟双发），
        // 只做一次幂等对账；开关状态由对账内部判断，关提醒时它会全取消。
        ClassLiveScheduler.reconcile(applicationContext)
        return Result.success()
    }

}

/**
 * 兼容入口：周期兜底与启动 Kick 都经这里进入 [ClassLiveScheduler] 统一对账，
 * 学期定位在对账内部按当前学期取（见 ClassLiveScheduler.loadTodayTargets）。
 */
internal object ClassReminderScheduler {

    suspend fun ensureNext(
        context: Context,
        @Suppress("UNUSED_PARAMETER") now: Long = System.currentTimeMillis(),
        @Suppress("UNUSED_PARAMETER") afterStartAt: Long = Long.MIN_VALUE,
    ) {
        ClassLiveScheduler.reconcile(context, now)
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
