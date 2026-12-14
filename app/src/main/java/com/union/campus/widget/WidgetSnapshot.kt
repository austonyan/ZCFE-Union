package com.union.campus.widget

import com.union.campus.domain.CourseCell
import com.union.campus.domain.DayDataStatus
import com.union.campus.domain.ElectricBalance
import com.union.campus.domain.ElectricLowState
import com.union.campus.domain.ElectricNumbers
import com.union.campus.domain.ElectricStats
import com.union.campus.domain.NowTomorrowResolution
import com.union.campus.domain.NowTomorrowResolver
import com.union.campus.domain.TimedCourse
import com.union.campus.domain.TodoItem
import com.union.campus.domain.TimetableScheduleConfig
import com.union.campus.ui.screens.study.displayLocation
import java.time.Instant
import java.time.ZoneId

/**
 * 桌面小组件的渲染模型（纯数据）：由 [WidgetSnapshotBuilder] 从各仓库缓存一次性算出，
 * Glance 组合时只负责排版，不再做任何业务判断。
 *
 * 各信息区块彼此独立：课表缓存缺失、电费没绑定互不影响，各块按自己的情况出内容或空态。
 */
data class WidgetSnapshot(
    /** 今天是星期几（1=周一 … 7=周日）。 */
    val day: Int,
    /** 周次文案，如「第 8 周」。 */
    val weekText: String,
    /** 课表区块（含缓存是否存在）。 */
    val courses: WidgetCourses,
    /** 电费区块；null 表示没有缓存（未绑定或从未同步）。 */
    val electric: WidgetElectric?,
    /** 洗浴本地状态；null 表示当前既没有洗浴会话也没有预约（空闲态）。 */
    val shower: WidgetShower? = null,
    /** 待办区块：纯缓存口径（`TodoRepository.cachedTodos`），顺序即今天页待办顺序；空表示确实没有待办。 */
    val todos: List<WidgetTodo> = emptyList(),
) {
    /** 按组件高度截取后实际展示的待办行；溢出的条数由页眉的总数文案提示，不静默丢弃。 */
    fun visibleTodos(maxRows: Int): List<WidgetTodo> = todos.take(maxRows.coerceAtLeast(0))

    /** 被高度截掉的待办条数（0 表示全部可见）。 */
    fun todoOverflow(maxRows: Int): Int = (todos.size - visibleTodos(maxRows).size).coerceAtLeast(0)
}

/**
 * 课表区块：行序为「当前课 → 今天剩余 → 明天首课」，已结束的课不在其中，
 * 组件按高度截取时当前课恒在首行（旧口径按当天全部课程截取，第四节上课时当前课会被截掉）。
 */
data class WidgetCourses(
    /** 今天那周的课表是否已同步（已加载或已加载为空都为 true；false → 提示打开应用同步课表）。 */
    val hasCache: Boolean,
    /** 截取前的完整行序：当前课（正在上课语义保留）→ 今天剩余定时课 →（有行时）明天首课。 */
    val items: List<WidgetCourse> = emptyList(),
    /** 明天的数据状态；null 表示旧入口未解析明天（仅兼容旧调用）。 */
    val tomorrowStatus: DayDataStatus? = null,
    /** 明天已加载无课 / 未同步时的占位行文案；明天有首课（已进 [items]）时为 null。不写相对倒计时。 */
    val tomorrowMessage: String? = null,
    /** 明天行前缀，如「明天 · 周二」；非明天行为空串。 */
    val tomorrowLabel: String = "",
) {
    /** 今天的行没占满高度、且明天没有首课行时，末行留给 [tomorrowMessage]。 */
    fun reservesTomorrowRow(maxRows: Int): Boolean =
        tomorrowMessage != null && items.isNotEmpty() && items.size < maxRows

    /** 按组件高度截取后实际展示的课程行（留了明天占位行时相应少展示一条课）。 */
    fun visibleItems(maxRows: Int): List<WidgetCourse> {
        val cap = if (reservesTomorrowRow(maxRows)) maxRows - 1 else maxRows
        return items.take(cap.coerceAtLeast(0))
    }
}

/** 一节课的展示信息；时间取自楼栋对应作息（J1–J6 / S1–S6、J7 两套）。 */
data class WidgetCourse(
    val name: String,
    val location: String,
    val startText: String,
    /** 节次文案，如「第 1–2 节」；解析不出来为空串。 */
    val periodText: String = "",
    /** 任课老师；没有则空串。 */
    val teacher: String = "",
    /** 当前时间是否落在这节课内（startAt <= now < endAt）。 */
    val isCurrent: Boolean = false,
    /** 当前课剩余分钟；非当前课为 0。 */
    val remainingMinutes: Int = 0,
    /** 结束时刻文案（HH:mm）；未知作息为空串。 */
    val endText: String = "",
    /** 是否是明天的课（行序末尾的明天首课）；今天的课为 false。 */
    val isTomorrow: Boolean = false,
    /** 明天行前缀，如「明天 · 周二」；今天行空串。与今天页 Hero 标签同口径。 */
    val dayLabel: String = "",
)

/**
 * 洗浴本地状态（只读内存/已落盘会话，不含钱包余额——钱包是网络接口，小组件不联网）。
 *
 * @param inSession 正在洗浴（activeSession 非空）。
 * @param reserved 已预约（reservation 非空）。
 * @param elapsedSec 洗浴已进行秒数（now - startedAt）。
 * @param remainingSec 预约剩余秒数（expiresAt - now）。
 */
data class WidgetShower(
    val inSession: Boolean = false,
    val deviceName: String = "",
    val areaName: String = "",
    val elapsedSec: Int = 0,
    val reserved: Boolean = false,
    val remainingSec: Int = 0,
)

/**
 * 一条待办的展示信息（来自 [TodoItem] 纯缓存口径）。
 *
 * 不带相对倒计时文案：组件 30 分钟才刷新，「还有 X 分钟」会过期；
 * 截止日历日走 [dueText] 原文（仓库已格式化为 yyyy-MM-dd）。
 */
data class WidgetTodo(
    val title: String,
    val subtitle: String = "",
    val dueText: String = "",
    /** 点击落点（与今天页待办深链同表）；仓库未给时在构建期回落「today」。 */
    val deepLink: String = "today",
)

/** 电费区块。 */
data class WidgetElectric(
    val roomName: String,
    /** 仅有效数值才显示度数，缺失/解析失败显示未知。 */
    val kwhText: String,
    /** 余额数值；kwhText 解析不出数字时为 null（此时不参与低电量判断）。 */
    val kwhValue: Double?,
    val threshold: Int,
    /** 余额低于阈值（警告色提示）。 */
    val isLow: Boolean,
    /** 今日用量（原文，可能为空串）。 */
    val todayUse: String,
    /** 这条缓存落盘的时间。 */
    val fetchedAt: Long,
    val state: ElectricLowState.State = if (kwhValue == null) ElectricLowState.State.UNKNOWN else if (isLow) ElectricLowState.State.LOW else ElectricLowState.State.NORMAL,
) {
}

/**
 * 纯函数：从缓存数据构建小组件快照。所有输入都是普通值，方便单测；
 * 文件读取与设置读取不在这里，见 [WidgetDataLoader]。
 */
object WidgetSnapshotBuilder {

    /**
     * 主入口：与今天页共用同一份 [NowTomorrowResolution]。
     * 行序 = 当前课（正在上课语义保留）→ 今天剩余 → 明天首课；已结束的今天课程不进入列表，
     * 组件按高度截取前面几行时当前课恒可见。明天无课/未同步不编课程行，走 [WidgetCourses.tomorrowMessage]。
     * 已知边界：今天无剩余时若明天只有未知作息课，按节次首课补一行（无开始时刻），不冒充默认时刻；
     * 今天那周未同步但明天那周已同步时，明天首课仍展示。
     */
    fun build(
        resolution: NowTomorrowResolution,
        now: Long,
        balance: ElectricBalance?,
        lowThreshold: Int,
        weekText: String,
        day: Int,
        shower: WidgetShower? = null,
        todos: List<TodoItem> = emptyList(),
    ): WidgetSnapshot {
        // 星期短名就地映射（与 WidgetCommon.weekDayShort 同一张表）：不引用 WidgetCommon，
        // 避免纯逻辑构建器在单测里初始化其 Android 配色静态字段。
        val tomorrowLabel = "明天 · " + listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
            .getOrElse(resolution.tomorrow.day - 1) { "周一" }
        val items = mutableListOf<WidgetCourse>()
        resolution.todayRemaining.forEach { timed ->
            items += timedCourseOf(
                timed = timed,
                now = now,
                isCurrent = timed == resolution.current,
            )
        }
        val tomorrowFirstTimed = resolution.tomorrowFirstTimed
        if (tomorrowFirstTimed != null) {
            items += timedCourseOf(
                timed = tomorrowFirstTimed,
                now = now,
                isCurrent = false,
                isTomorrow = true,
                dayLabel = tomorrowLabel,
            )
        } else {
            resolution.tomorrowFirstUnknown?.let { cell ->
                items += WidgetCourse(
                    name = cell.name,
                    location = displayLocation(cell.location).ifBlank { "地点未知" },
                    startText = "",
                    periodText = periodTextOf(cell),
                    teacher = cell.teacher,
                    endText = "",
                    isTomorrow = true,
                    dayLabel = tomorrowLabel,
                )
            }
        }

        val tomorrowMessage = when (resolution.tomorrow.status) {
            DayDataStatus.Empty -> "明天没有课"
            DayDataStatus.NotSynced -> "明天课表未同步"
            DayDataStatus.Loaded -> null
        }

        return WidgetSnapshot(
            day = day,
            weekText = weekText,
            courses = WidgetCourses(
                hasCache = resolution.today.status != DayDataStatus.NotSynced,
                items = items,
                tomorrowStatus = resolution.tomorrow.status,
                tomorrowMessage = tomorrowMessage,
                tomorrowLabel = tomorrowLabel,
            ),
            electric = balance?.let { buildElectric(it, lowThreshold) },
            shower = shower,
            todos = todos.mapNotNull(::widgetTodoOf),
        )
    }

    /**
     * 兼容旧入口（仅旧单测在用）：只知今天的课，按同一过滤口径只留未结束的定时课，
     * 未知作息的课跳过；不解析明天（明天字段留空，组件回落旧「今天没有课」空态）。
     */
    fun build(
        todayCells: List<CourseCell>,
        hasTimetableCache: Boolean,
        config: TimetableScheduleConfig,
        now: Long,
        balance: ElectricBalance?,
        lowThreshold: Int,
        weekText: String,
        day: Int,
        shower: WidgetShower? = null,
        todos: List<TodoItem> = emptyList(),
    ): WidgetSnapshot {
        val todayDate = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
        val (timedAll, _) = NowTomorrowResolver.partitionDay(todayCells, config, todayDate)
        val courses = timedAll.filter { it.endAt > now }.map { timed ->
            timedCourseOf(
                timed = timed,
                now = now,
                isCurrent = timed.startAt <= now && now < timed.endAt,
            )
        }

        return WidgetSnapshot(
            day = day,
            weekText = weekText,
            courses = WidgetCourses(
                hasCache = hasTimetableCache,
                items = courses,
            ),
            electric = balance?.let { buildElectric(it, lowThreshold) },
            shower = shower,
            todos = todos.mapNotNull(::widgetTodoOf),
        )
    }

    /**
     * [TodoItem] → 组件行：只留展示字段并去首尾空白；标题为空的行不展示（仓库不会产生，
     * 纯防御），深链为空时回落今天页而非落到未知路由。
     */
    private fun widgetTodoOf(item: TodoItem): WidgetTodo? {
        val title = item.title.trim()
        if (title.isEmpty()) return null
        return WidgetTodo(
            title = title,
            subtitle = item.subtitle.trim(),
            dueText = item.dueText.trim(),
            deepLink = item.deepLink.trim().ifBlank { DEEP_LINK_TODAY },
        )
    }

    private fun timedCourseOf(
        timed: TimedCourse,
        now: Long,
        isCurrent: Boolean,
        isTomorrow: Boolean = false,
        dayLabel: String = "",
    ): WidgetCourse {
        val cell = timed.cell
        return WidgetCourse(
            name = cell.name,
            // 与课表页共用同一套地点过滤（只留方括号里的教室号），两处文案才不会打架。
            location = displayLocation(cell.location).ifBlank { "地点未知" },
            startText = timed.info.start,
            periodText = periodTextOf(cell),
            teacher = cell.teacher,
            isCurrent = isCurrent,
            remainingMinutes = if (isCurrent) {
                ((timed.endAt - now) / 60_000L).toInt().coerceAtLeast(0)
            } else {
                0
            },
            endText = timed.info.end,
            isTomorrow = isTomorrow,
            dayLabel = dayLabel,
        )
    }

    /** 节次文案；节次信息无效时返回空串，由展示层自动省略。 */
    private fun periodTextOf(cell: CourseCell): String {
        val start = cell.startSection
        val end = cell.endSection
        if (start <= 0 || end <= 0) return ""
        return if (start == end) "第 $start 节" else "第 $start–$end 节"
    }

    private fun buildElectric(balance: ElectricBalance, lowThreshold: Int): WidgetElectric {
        val kwh = ElectricNumbers.value(balance.kwh)
        return WidgetElectric(
            roomName = balance.fullName,
            kwhText = kwh?.let(ElectricStats::formatKwh) ?: "—",
            kwhValue = kwh,
            threshold = ElectricLowState.threshold(lowThreshold),
            isLow = ElectricLowState.isLow(balance, lowThreshold),
            todayUse = ElectricNumbers.value(balance.todayUse)?.let(ElectricStats::formatKwh).orEmpty(),
            fetchedAt = balance.fetchedAt,
        )
    }
}
