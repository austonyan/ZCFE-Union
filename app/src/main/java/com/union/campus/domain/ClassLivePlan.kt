package com.union.campus.domain

import java.util.Calendar

/**
 * 上课常驻通知（课前倒计时 → 已上课 → 课中进度）的纯计算。
 * 只依赖课次与时间，不碰 Android 组件，方便单测；调度与通知在 work 层消费这里的结果。
 */
data class ClassLiveTarget(
    /** 与旧上课提醒同一格式的课次键：学期|周|日期|课次 id|开始时间，保证去重记录可复用。 */
    val key: String,
    val name: String,
    val location: String,
    val sectionsText: String,
    val startText: String,
    val endText: String,
    val startAt: Long,
    val endAt: Long,
    /** 倒计时窗口起点：startAt - 提前分钟。 */
    val triggerAt: Long,
)

object ClassLivePlan {

    /** 「已上课」实况的可见时长：到点后若精确闹钟丢失，对账链也会按这个时刻切换。 */
    const val STARTED_VISIBLE_MS = 15_000L

    private const val MINUTE_MS = 60_000L
    private const val DAY_MS = 24 * 60 * MINUTE_MS
    private const val IDLE_REFRESH_MS = 30 * MINUTE_MS
    private const val EARLY_REFRESH_MS = 5 * MINUTE_MS

    /** 今天所有有效课次，按上课时间升序；同一课次只保留一条。 */
    fun targets(
        cells: List<CourseCell>,
        config: TimetableScheduleConfig,
        now: Long,
        leadMinutes: Int,
        semesterDm: String,
        week: Int,
    ): List<ClassLiveTarget> {
        val date = SemesterCalc.todayText(now)
        return cells.mapNotNull { cell ->
            val schedule = TimetableSchedule.courseSchedule(cell, config) ?: return@mapNotNull null
            val startAt = SemesterCalc.timeToMillisToday(schedule.start, now) ?: return@mapNotNull null
            var endAt = SemesterCalc.timeToMillisToday(schedule.end, now) ?: return@mapNotNull null
            if (endAt <= startAt) endAt += DAY_MS
            ClassLiveTarget(
                key = listOf(semesterDm, week, date, cell.id, schedule.start).joinToString("|"),
                name = cell.name,
                location = cell.location,
                sectionsText = cell.sections,
                startText = schedule.start,
                endText = schedule.end,
                startAt = startAt,
                endAt = endAt,
                triggerAt = startAt - leadMinutes * MINUTE_MS,
            )
        }.distinctBy { it.key }
            .sortedBy { it.startAt }
    }

    /** 正在上课的课次（开始 ≤ now < 结束），没有则为 null。 */
    fun currentAt(targets: List<ClassLiveTarget>, now: Long): ClassLiveTarget? =
        targets.firstOrNull { it.startAt <= now && now < it.endAt }

    /** 下一节还没开始的课次。 */
    fun nextUpcoming(targets: List<ClassLiveTarget>, now: Long): ClassLiveTarget? =
        targets.firstOrNull { it.startAt > now }

    /** 距下课还剩多少分钟：向上取整，保证下课前不显示 0。 */
    fun remainMinutes(target: ClassLiveTarget, now: Long): Int =
        (((target.endAt - now) + MINUTE_MS - 1) / MINUTE_MS).toInt().coerceAtLeast(0)

    /** 距上课还有多少分钟：向上取整，与提醒时刻的「提前 X 分钟」对齐。 */
    fun minutesToStart(target: ClassLiveTarget, now: Long): Int =
        (((target.startAt - now) + MINUTE_MS - 1) / MINUTE_MS).toInt().coerceAtLeast(0)

    /** 课中进度 0..100：按已过时长比例，钳制在区间内。 */
    fun progress(target: ClassLiveTarget, now: Long): Int {
        val duration = target.endAt - target.startAt
        if (duration <= 0L) return 100
        return (((now - target.startAt) * 100L) / duration).toInt().coerceIn(0, 100)
    }

    /** 距离下一个整分钟边界的毫秒数（1..60000），供课中/倒计时对齐刷新。 */
    fun msUntilNextMinuteBoundary(now: Long): Long = MINUTE_MS - (now % MINUTE_MS)

    /**
     * 对账链下一次触发时刻：
     * - 课中：对齐下一分钟边界（剩余分钟与进度按分钟量化，子分钟刷新没有新值），但不越过下课点太远；
     * - 课前窗口/正在上课：对齐下一分钟，且不超过上课瞬间 +1 秒，保证倒计时归零后及时切换；
     * - 无活跃课程：下节课提醒窗口前 5 分钟，最迟 30 分钟后，明天由午夜封顶兜底。
     * 结果始终在 (now, 次日零点] 内且至少晚于 now 1 秒，避免过去时刻连环立即触发。
     */
    fun nextRefreshAt(
        now: Long,
        targets: List<ClassLiveTarget>,
        inClassEndAt: Long?,
        countdownActive: Boolean,
    ): Long {
        val nextMinute = now + msUntilNextMinuteBoundary(now)
        val result = when {
            inClassEndAt != null && inClassEndAt > now ->
                minOf(nextMinute, inClassEndAt + 1_000L)

            else -> {
                val upcoming = nextUpcoming(targets, now)
                val inPreClassWindow = upcoming != null && now >= upcoming.triggerAt
                if (countdownActive || currentAt(targets, now) != null || inPreClassWindow) {
                    val imminentStart = upcoming?.startAt
                    if (imminentStart != null && imminentStart > now) {
                        minOf(nextMinute, imminentStart + 1_000L)
                    } else {
                        nextMinute
                    }
                } else if (upcoming != null) {
                    val earlyRefresh = upcoming.triggerAt - EARLY_REFRESH_MS
                    minOf(earlyRefresh, now + IDLE_REFRESH_MS)
                } else {
                    now + IDLE_REFRESH_MS
                }
            }
        }
        return minOf(result, nextMidnightMillis(now)).coerceAtLeast(now + 1_000L)
    }

    private fun nextMidnightMillis(now: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = now
        cal.add(Calendar.DATE, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
