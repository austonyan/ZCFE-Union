package com.union.campus.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * 今天/明天课表数据的可用程度。
 *
 * - [Loaded]：对应周的课表数据已拿到，且这一天至少有一节课；
 * - [Empty]：对应周的课表数据已拿到，但这一天没有课（假期也按这个呈现，不另下结论）；
 * - [NotSynced]：对应周的课表数据缺失 / 拉取失败 / 学期周次对不上。绝不能写成「没有课」。
 */
enum class DayDataStatus { Loaded, Empty, NotSynced }

/**
 * 解析器的设置快照：全部读取侧字段，不写任何持久化。
 *
 * 学期口径（统一判据）：「此刻」只认 [currentSemesterDm]（教务现行学期，
 * 由 JwRepository.syncCurrentSemester 落盘的 dqxq=1 学期），为空时才按月份估算。
 * [timetableSemesterDm] 是课表页/课表设置里用户浏览的学期选择（可为历史/未来学期预览），
 * 它只影响课表页看哪一学期，**不参与**今天/明天的定位——此前组件优先它、首页优先现行学期，
 * 两处会分叉（浏览历史学期后组件就跟着看历史学期的「今天」），本次统一到现行学期。
 *
 * [firstWeekStartMs] 是自有课表第一周周一的毫秒锚点（JwRepository.timetable 依据教务
 * weekStart 反推写入；班级课表路径禁止写入该锚点）。周次推算直接复用
 * [SemesterCalc.currentWeek] 的既有算法（锚点优先、缺锚点按学期估算），不另发明。
 */
data class ResolverSnapshot(
    val currentSemesterDm: String,
    val timetableSemesterDm: String = "",
    val firstWeekStartMs: Long,
    val scheduleConfig: TimetableScheduleConfig,
) {
    /** 参与定位的现行学期：本地现行学期优先，缺失时按月份估算（与既有兜底同口径）。 */
    fun effectiveSemesterDm(now: Long): String =
        currentSemesterDm.trim().ifBlank { SemesterCalc.guessSemesterDm(now) }
}

/** 一节能算出起止时刻的课：定时比较只认这些课（含其在本日内的实际起止毫秒）。 */
data class TimedCourse(
    val cell: CourseCell,
    val info: CourseScheduleInfo,
    val startAt: Long,
    val endAt: Long,
) {
    fun isCurrentAt(now: Long): Boolean = startAt <= now && now < endAt
}

/** 某一天的定位结果：学期/周次/日期与当日的课（定时与未知作息分开）。 */
data class DayResolution(
    val semesterDm: String,
    val week: Int,
    val day: Int,
    val date: LocalDate,
    val status: DayDataStatus,
    /** 当日全部课程，按节次升序（节次只作同日内辅助排序）。 */
    val cells: List<CourseCell>,
    /** 能解析起止时刻的课，按实际开始时刻升序（同刻按节次）。 */
    val timed: List<TimedCourse>,
    /** 作息解析不出来的课（节次越界等），按节次升序；绝不按默认第一节冒充时刻。 */
    val unknown: List<CourseCell>,
)

/**
 * 「此刻 + 明天」的完整定位：今天页 Hero 与桌面课表组件共用同一份结果，
 * 保证两处对「当前/下一节/明天第一节」的判断不会分叉。
 */
data class NowTomorrowResolution(
    val today: DayResolution,
    val tomorrow: DayResolution,
    /** 正在上的课（startAt <= now < endAt 的定时课）；无则 null。 */
    val current: TimedCourse?,
    /** 今天下一节定时课（尚未开始的最早一节）；无则 null。 */
    val next: TimedCourse?,
    /** 今天仍可达的定时课（当前课 + 未来课），按开始时刻升序；已结束的课不在其中。 */
    val todayRemaining: List<TimedCourse>,
    /** 明天第一节定时课；明天无定时课时为 null。 */
    val tomorrowFirstTimed: TimedCourse?,
    /** 明天只有未知作息课时的首课（按节次）；有定时课时为 null。 */
    val tomorrowFirstUnknown: CourseCell?,
) {
    /** 明天首课的课程格：定时首课优先，否则未知作息的首课；都没有（空/未同步）为 null。 */
    val tomorrowFirstCell: CourseCell?
        get() = tomorrowFirstTimed?.cell ?: tomorrowFirstUnknown

    /** 今天是否存在未知作息的课：有时不能断言「今天已结束」（它可能是今天未开始的课）。 */
    val hasUnknownToday: Boolean get() = today.unknown.isNotEmpty()
}

/**
 * 纯函数解析器：输入设置快照 + 当前时刻 + 按周取课的同步查询，输出今天与明天的定位。
 *
 * - 取课接口 [fetchWeek] 返回对应（学期，周次）的整周数据；返回 null 表示缺失/失败，
 *   返回的数据学期或周次对不上也按缺失处理。数据在手但当天无课才是 [DayDataStatus.Empty]。
 * - 跨周：今天是周日时明天落到次周周一（同一学期）。
 * - 跨学期：次周超过本学期最大周数（以今天那周数据的 maxWeek 为准，缺数据时按既有 25 周上限）
 *   时，明天落到下学期第 1 周；学期代码按 term 槽位 0/1/2 轮转推 dm，复用
 *   [AcademicProgressCalc.termIndexFromDm] 的 year*3+term 序号（保持原 dm 位数格式：5 位或 9 位）。
 *   下学期数据不可用时状态为 [DayDataStatus.NotSynced]，不编造课程。
 * - 未知作息边界：[TimetableSchedule.courseSchedule] 解析不出起止时刻（或起止不合法）的课
 *   一律归入未知列表，不参与当前/下一节/明天首课的定时比较，也不按默认第一节时刻冒充；
 *   节次只在同日内作辅助排序。
 */
object NowTomorrowResolver {

    /** 学期无最大周数数据时的上限，与 SemesterCalc.currentWeek / TimetableData 默认一致。 */
    const val FALLBACK_MAX_WEEK = 25

    /** 今天的（学期，周次）：现行学期 + 既有锚点算法算出的当前周。 */
    fun todayTarget(snapshot: ResolverSnapshot, now: Long): Pair<String, Int> {
        val semesterDm = snapshot.effectiveSemesterDm(now)
        val week = SemesterCalc.currentWeek(semesterDm, snapshot.firstWeekStartMs, now)
        return semesterDm to week
    }

    /**
     * 明天的（学期，周次）：周一至周六与今天同一周；周日则次周，次周溢出学期时下学期第 1 周。
     *
     * @param todayWeekData 已拿到的今天那周数据（用于读 maxWeek）；为 null 时按 [FALLBACK_MAX_WEEK]。
     */
    fun tomorrowTarget(
        snapshot: ResolverSnapshot,
        now: Long,
        todayWeekData: TimetableData?,
    ): Pair<String, Int> {
        val (semesterDm, week) = todayTarget(snapshot, now)
        if (SemesterCalc.dayOfWeek(now) < 7) return semesterDm to week
        val maxWeek = todayWeekData?.maxWeek?.takeIf { it > 0 } ?: FALLBACK_MAX_WEEK
        val candidate = week + 1
        return if (candidate <= maxWeek) {
            semesterDm to candidate
        } else {
            nextSemesterDm(semesterDm) to 1
        }
    }

    fun resolve(
        snapshot: ResolverSnapshot,
        now: Long,
        fetchWeek: (semesterDm: String, week: Int) -> TimetableData?,
    ): NowTomorrowResolution {
        val (todaySemester, todayWeek) = todayTarget(snapshot, now)
        val todayData = fetchWeek(todaySemester, todayWeek).validated(todaySemester, todayWeek)
        val (tomorrowSemester, tomorrowWeek) =
            tomorrowTarget(snapshot, now, todayData)

        // 同一周（含周一至周六的明天）只取一次数据，两天共用同一份整周缓存。
        val tomorrowData = if (tomorrowSemester == todaySemester && tomorrowWeek == todayWeek) {
            todayData
        } else {
            fetchWeek(tomorrowSemester, tomorrowWeek).validated(tomorrowSemester, tomorrowWeek)
        }

        val zone = ZoneId.systemDefault()
        val todayDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val tomorrowDate = todayDate.plusDays(1)

        val today = dayResolution(
            semesterDm = todaySemester,
            week = todayWeek,
            day = SemesterCalc.dayOfWeek(now),
            date = todayDate,
            data = todayData,
            config = snapshot.scheduleConfig,
        )
        val tomorrow = dayResolution(
            semesterDm = tomorrowSemester,
            week = tomorrowWeek,
            day = tomorrowDate.dayOfWeek.value,
            date = tomorrowDate,
            data = tomorrowData,
            config = snapshot.scheduleConfig,
        )

        val remaining = today.timed.filter { it.endAt > now }
        val current = remaining.firstOrNull { it.startAt <= now && now < it.endAt }
        val next = today.timed.filter { it.startAt > now }.minByOrNull { it.startAt }

        return NowTomorrowResolution(
            today = today,
            tomorrow = tomorrow,
            current = current,
            next = next,
            todayRemaining = remaining,
            tomorrowFirstTimed = tomorrow.timed.firstOrNull(),
            tomorrowFirstUnknown = tomorrow.unknown.firstOrNull(),
        )
    }

    /**
     * 把一天的课程分成定时/未知：作息解析结果、起止时刻与该日期绑定的在本日内的起止。
     * 复用 [SemesterCalc.timeToMillisToday]（以目标日期那天为基准算 HH:mm）。
     */
    fun partitionDay(
        cells: List<CourseCell>,
        config: TimetableScheduleConfig,
        date: LocalDate,
    ): Pair<List<TimedCourse>, List<CourseCell>> {
        val zone = ZoneId.systemDefault()
        val dateStartMs = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val timed = mutableListOf<TimedCourse>()
        val unknown = mutableListOf<CourseCell>()
        for (cell in cells) {
            val info = TimetableSchedule.courseSchedule(cell, config)
            val startAt = info?.start?.let { SemesterCalc.timeToMillisToday(it, dateStartMs) }
            val endAt = info?.end?.let { SemesterCalc.timeToMillisToday(it, dateStartMs) }
            if (info == null || startAt == null || endAt == null || endAt <= startAt) {
                unknown += cell
            } else {
                timed += TimedCourse(cell, info, startAt, endAt)
            }
        }
        timed.sortWith(
            compareBy<TimedCourse> { it.startAt }
                .thenBy { it.cell.startSection }
                .thenBy { it.cell.endSection },
        )
        unknown.sortWith(
            compareBy<CourseCell> { it.startSection }
                .thenBy { it.cellSafeEnd() },
        )
        return timed to unknown
    }

    /** 下学期代码：term 槽位 0→1→2→次学年 0 轮转，保持原 dm 位数（5 位简写 / 9 位学年拼接）。 */
    fun nextSemesterDm(semesterDm: String): String {
        val text = semesterDm.trim()
        val index = AcademicProgressCalc.termIndexFromDm(text)
        if (index != null) {
            return dmFromTermIndex(index + 1, likeDm = text)
        }
        // 非法 dm 兜底：按既有 parseSemester 的 (year, term) 推进，格式统一 5 位。
        val (year, term) = SemesterCalc.parseSemester(text)
        val nextYear = if (term >= 2) year + 1 else year
        val nextTerm = if (term >= 2) 0 else term + 1
        return "%04d%d".format(nextYear, nextTerm)
    }

    private fun dmFromTermIndex(index: Int, likeDm: String): String {
        val year = index / 3
        val term = index % 3
        return if (likeDm.length == 9) {
            "%04d%04d%d".format(year, year + 1, term)
        } else {
            "%04d%d".format(year, term)
        }
    }

    private fun TimetableData?.validated(semesterDm: String, week: Int): TimetableData? =
        this?.takeIf { it.semesterDm == semesterDm && it.week == week }

    private fun dayResolution(
        semesterDm: String,
        week: Int,
        day: Int,
        date: LocalDate,
        data: TimetableData?,
        config: TimetableScheduleConfig,
    ): DayResolution {
        if (data == null) {
            return DayResolution(
                semesterDm = semesterDm,
                week = week,
                day = day,
                date = date,
                status = DayDataStatus.NotSynced,
                cells = emptyList(),
                timed = emptyList(),
                unknown = emptyList(),
            )
        }
        val cells = data.days.firstOrNull { it.day == day }?.cells.orEmpty()
        val (timed, unknown) = partitionDay(cells, config, date)
        val sortedCells = cells.sortedWith(
            compareBy<CourseCell> { it.startSection }.thenBy { it.cellSafeEnd() },
        )
        return DayResolution(
            semesterDm = semesterDm,
            week = week,
            day = day,
            date = date,
            status = if (sortedCells.isEmpty()) DayDataStatus.Empty else DayDataStatus.Loaded,
            cells = sortedCells,
            timed = timed,
            unknown = unknown,
        )
    }

    private fun CourseCell.cellSafeEnd(): Int = endSection.takeIf { it > 0 } ?: startSection
}
