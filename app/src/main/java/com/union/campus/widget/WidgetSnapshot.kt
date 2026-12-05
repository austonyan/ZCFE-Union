package com.union.campus.widget

import com.union.campus.core.TimeText
import com.union.campus.domain.CourseCell
import com.union.campus.domain.ElectricBalance
import com.union.campus.domain.TimetableSchedule
import com.union.campus.domain.TimetableScheduleConfig
import com.union.campus.domain.SemesterCalc
import com.union.campus.domain.TodoItem

/**
 * 桌面小组件的渲染模型（纯数据）：由 [WidgetSnapshotBuilder] 从各仓库缓存一次性算出，
 * Glance 组合时只负责排版，不再做任何业务判断。
 *
 * 三个信息区块各自独立：课表缓存缺失、电费没绑定互不影响，各块按自己的情况出内容或空态。
 */
data class WidgetSnapshot(
    /** 今天是星期几（1=周一 … 7=周日）。 */
    val day: Int,
    /** 周次文案，如「第 8 周」。 */
    val weekText: String,
    /** 星期文案，如「星期三」。 */
    val dayText: String,
    /** 课表区块（含缓存是否存在）。 */
    val courses: WidgetCourses,
    /** 电费区块；null 表示没有缓存（未绑定或从未同步）。 */
    val electric: WidgetElectric?,
    /** 待办区块（含缓存是否存在）。 */
    val todos: WidgetTodos,
    /** 三个缓存里最新的落盘时间；用于「HH:mm 更新」角标。 */
    val updatedAt: Long,
) {
    /** 三块全部无缓存：整卡出「打开 App 同步」空态。 */
    val allEmpty: Boolean
        get() = !courses.hasCache && electric == null && !todos.hasCache
}

/** 今天课表区块：只留「正在上 / 下一节 / 还剩几节」，明细在 App 课表页。 */
data class WidgetCourses(
    /** 是否读到了本周课表缓存（false → 显示「打开 App 同步」）。 */
    val hasCache: Boolean,
    /** 正在上的一节（start <= now < end）；没有则 null。 */
    val current: WidgetCourse?,
    /** 下一节（start > now）；没有则 null。 */
    val next: WidgetCourse?,
    /** 今天还没上的课节数（含下一节，不含正在上的）。 */
    val remainingCount: Int,
    /** 今天总节数。 */
    val totalCount: Int,
)

/** 一节课的展示信息；时间取自楼栋对应作息（J1–J6 / S1–S6、J7 两套）。 */
data class WidgetCourse(
    val name: String,
    val location: String,
    val startText: String,
    val endText: String,
    val startAt: Long,
    val endAt: Long,
)

/** 电费区块。 */
data class WidgetElectric(
    val roomName: String,
    /** 余额原文（度）；解析不出来保持原样显示。 */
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
) {
    /** 角标「HH:mm 更新」。 */
    val updatedText: String get() = TimeText.time(fetchedAt)
}

/** 待办区块：来自 TodoRepository 的缓存聚合，最多展示 3 条。 */
data class WidgetTodos(
    val items: List<TodoItem>,
    /** 任一来源缓存存在即认为「有缓存」；false → 显示「打开 App 同步」。 */
    val hasCache: Boolean,
)

/**
 * 纯函数：从缓存数据构建小组件快照。所有输入都是普通值，方便单测；
 * 文件读取与设置读取不在这里，见 [WidgetDataLoader]。
 */
object WidgetSnapshotBuilder {

    /** 待办最多展示的条数：2x2 / 4x2 排得下，再多去 App 里看。 */
    const val MAX_TODOS = 3

    fun build(
        todayCells: List<CourseCell>,
        hasTimetableCache: Boolean,
        config: TimetableScheduleConfig,
        now: Long,
        balance: ElectricBalance?,
        lowThreshold: Int,
        todos: List<TodoItem>,
        hasTodoCache: Boolean,
        weekText: String,
        day: Int,
        updatedAt: Long,
    ): WidgetSnapshot {
        // 按上课时间升序，算不出发作息的课（无节次信息）直接跳过
        val courses = todayCells.mapNotNull { cell -> courseOf(cell, config, now) }
            .sortedBy { it.startAt }
        val current = courses.firstOrNull { it.startAt <= now && now < it.endAt }
        val next = courses.firstOrNull { it.startAt > now }
        val remaining = courses.count { it.startAt > now }

        val electric = balance?.let { buildElectric(it, lowThreshold) }

        return WidgetSnapshot(
            day = day,
            weekText = weekText,
            dayText = dayLabel(day),
            courses = WidgetCourses(
                hasCache = hasTimetableCache,
                current = current,
                next = next,
                remainingCount = remaining,
                totalCount = courses.size,
            ),
            electric = electric,
            todos = WidgetTodos(
                items = todos.take(MAX_TODOS),
                hasCache = hasTodoCache,
            ),
            updatedAt = updatedAt,
        )
    }

    /** 把一节今天的课换算成展示信息；节次/作息解析不出来返回 null。 */
    private fun courseOf(cell: CourseCell, config: TimetableScheduleConfig, now: Long): WidgetCourse? {
        val info = TimetableSchedule.courseSchedule(cell, config) ?: return null
        val startAt = SemesterCalc.timeToMillisToday(info.start, now) ?: return null
        val endAt = SemesterCalc.timeToMillisToday(info.end, now) ?: return null
        return WidgetCourse(
            name = cell.name,
            location = cell.location,
            startText = info.start,
            endText = info.end,
            startAt = startAt,
            endAt = endAt,
        )
    }

    private fun buildElectric(balance: ElectricBalance, lowThreshold: Int): WidgetElectric {
        val kwh = balance.kwh.toDoubleOrNull()
        return WidgetElectric(
            roomName = balance.fullName,
            kwhText = balance.kwh.ifBlank { "—" },
            kwhValue = kwh,
            threshold = lowThreshold,
            isLow = kwh != null && kwh < lowThreshold,
            todayUse = balance.todayUse,
            fetchedAt = balance.fetchedAt,
        )
    }

    private fun dayLabel(day: Int): String =
        listOf("星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日")
            .getOrElse(day - 1) { "星期一" }
}
