package com.union.campus.domain

import java.time.LocalDate
import java.time.ZoneId

/** 考试时间段为左闭右开区间，结束的那一刻起不再占用最近考试。 */
internal data class ExamTimeRange(val startMs: Long, val endMs: Long) {
    fun hasEnded(now: Long): Boolean = endMs <= now
}

private val examDateRegex = Regex("""(\d{4})\D{1,3}(\d{1,2})\D{1,3}(\d{1,2})""")
private val examClockRegex = Regex("""(?<!\d)(\d{1,2}):(\d{2})(?!\d)""")

// 缓存没有独立的取消状态，只认明确的取消标记，不能把「迟到取消考试资格」等说明当作撤场。
private val cancellationMarker = Regex("""(?:^|[\s(（【])(?:考试)?已?取消(?:考试)?(?:$|[\s)）】。，])""")
internal val Exam.isCancelled: Boolean
    get() = cancellationMarker.containsMatchIn(note) || cancellationMarker.containsMatchIn(time)

/**
 * 考试页、冲突核对、日历、待办和提醒共用教务时段解析。缺日期或缺起止时刻时不猜时间。
 * 跨日可显式给出结束日期，也可写作「23:00–01:00」。
 */
internal fun parseExamTimeRange(raw: String, zone: ZoneId = ZoneId.systemDefault()): ExamTimeRange? {
    if (raw.isBlank() || raw.contains("待定")) return null
    fun toDate(match: MatchResult): LocalDate? = runCatching {
        LocalDate.of(
            match.groupValues[1].toInt(),
            match.groupValues[2].toInt(),
            match.groupValues[3].toInt(),
        )
    }.getOrNull()

    val dates = examDateRegex.findAll(raw).toList()
    val date = dates.firstOrNull()?.let(::toDate) ?: return null
    val clocks = examClockRegex.findAll(raw).map { it.destructured }.toList()
    if (clocks.size != 2) return null
    fun toMinute(parts: MatchResult.Destructured): Int? {
        val hour = parts.component1().toIntOrNull() ?: return null
        val minute = parts.component2().toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }
    val startMinute = toMinute(clocks[0]) ?: return null
    val endMinute = toMinute(clocks[1]) ?: return null
    val endDate = when {
        dates.size == 2 -> toDate(dates[1]) ?: return null
        dates.size > 2 -> return null
        endMinute < startMinute || raw.contains("次日") -> date.plusDays(1)
        else -> date
    }
    fun millis(day: LocalDate, minute: Int) = day.atTime(minute / 60, minute % 60)
        .atZone(zone).toInstant().toEpochMilli()
    val startMs = millis(date, startMinute)
    val endMs = millis(endDate, endMinute)
    return if (endMs > startMs) ExamTimeRange(startMs, endMs) else null
}

internal data class ScheduledExam(val exam: Exam, val range: ExamTimeRange)

internal data class ExamGroups(
    val preparing: List<ScheduledExam>,
    val ended: List<ScheduledExam>,
    val unknown: List<Exam>,
) {
    /** 进行中的场次也按开始时间排在前面。时间不明的场次仅供查看。 */
    val nearest: ScheduledExam? get() = preparing.firstOrNull()
    val preparingRows: List<Exam> get() = preparing.map { it.exam } + unknown
    val isEmpty: Boolean get() = preparing.isEmpty() && ended.isEmpty() && unknown.isEmpty()
}

internal fun classifyExams(exams: List<Exam>, now: Long, zone: ZoneId = ZoneId.systemDefault()): ExamGroups {
    val preparing = mutableListOf<ScheduledExam>()
    val ended = mutableListOf<ScheduledExam>()
    val unknown = mutableListOf<Exam>()
    for (exam in exams) {
        if (exam.isCancelled) continue
        val range = parseExamTimeRange(exam.time, zone)
        when {
            range == null -> unknown += exam
            range.hasEnded(now) -> ended += ScheduledExam(exam, range)
            else -> preparing += ScheduledExam(exam, range)
        }
    }
    preparing.sortBy { it.range.startMs }
    ended.sortByDescending { it.range.startMs }
    return ExamGroups(preparing, ended, unknown)
}
