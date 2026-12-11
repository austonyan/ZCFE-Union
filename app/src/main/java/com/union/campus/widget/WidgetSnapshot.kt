package com.union.campus.widget

import com.union.campus.domain.CourseCell
import com.union.campus.domain.ElectricBalance
import com.union.campus.domain.ElectricLowState
import com.union.campus.domain.ElectricNumbers
import com.union.campus.domain.ElectricStats
import com.union.campus.domain.TimetableSchedule
import com.union.campus.domain.TimetableScheduleConfig
import com.union.campus.domain.SemesterCalc
import com.union.campus.ui.screens.study.displayLocation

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
)

/** 今天课表区块：只留是否读到缓存与逐条课程，明细在 App 课表页。 */
data class WidgetCourses(
    /** 是否读到了本周课表缓存（false → 提示打开应用同步课表）。 */
    val hasCache: Boolean,
    /** 今天全部课程（按上课时间升序），课表小组件逐条展示。 */
    val items: List<WidgetCourse> = emptyList(),
)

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
    ): WidgetSnapshot {
        // 按上课时间升序，算不出发作息的课（无节次信息）直接跳过
        val courses = todayCells
            .sortedBy { courseStartAt(it, config, now) ?: Long.MAX_VALUE }
            .mapNotNull { cell -> courseOf(cell, config, now) }

        val electric = balance?.let { buildElectric(it, lowThreshold) }

        return WidgetSnapshot(
            day = day,
            weekText = weekText,
            courses = WidgetCourses(
                hasCache = hasTimetableCache,
                items = courses,
            ),
            electric = electric,
            shower = shower,
        )
    }

    /** 课程的起始时刻（毫秒）；作息解析不出来返回 null。 */
    private fun courseStartAt(cell: CourseCell, config: TimetableScheduleConfig, now: Long): Long? {
        val info = TimetableSchedule.courseSchedule(cell, config) ?: return null
        return SemesterCalc.timeToMillisToday(info.start, now)
    }

    /** 把一节今天的课换算成展示信息；节次/作息解析不出来返回 null。 */
    private fun courseOf(cell: CourseCell, config: TimetableScheduleConfig, now: Long): WidgetCourse? {
        val info = TimetableSchedule.courseSchedule(cell, config) ?: return null
        val startAt = SemesterCalc.timeToMillisToday(info.start, now) ?: return null
        val endAt = SemesterCalc.timeToMillisToday(info.end, now) ?: return null
        val isCurrent = startAt <= now && now < endAt
        return WidgetCourse(
            name = cell.name,
            // 与课表页共用同一套地点过滤（只留方括号里的教室号），两处文案才不会打架。
            location = displayLocation(cell.location).ifBlank { "地点未知" },
            startText = info.start,
            periodText = periodTextOf(cell),
            teacher = cell.teacher,
            isCurrent = isCurrent,
            remainingMinutes = if (isCurrent) ((endAt - now) / 60_000L).toInt() else 0,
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
