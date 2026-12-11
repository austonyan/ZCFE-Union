package com.union.campus.domain

import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** 所有电费自然日都以校区时区为准，与手机时区及夏令时无关。 */
object ElectricDates {
    val Zone: ZoneId = ZoneId.of("Asia/Shanghai")
    const val MaxDays = 84

    fun today(clock: Clock = Clock.system(Zone)): LocalDate = LocalDate.now(clock.withZone(Zone))

    fun recent(days: Int, clock: Clock = Clock.system(Zone)): ElectricDateRange =
        endingOn(today(clock), days)

    fun completedWeek(clock: Clock = Clock.system(Zone)): ElectricDateRange =
        endingOn(today(clock).minusDays(1), 7)

    fun endingOn(end: LocalDate, days: Int): ElectricDateRange {
        require(days in 1..MaxDays) { "电费查询区间须为 1–84 个自然日" }
        return ElectricDateRange(end.minusDays(days.toLong() - 1), end)
    }

    /** 响应容忍未补零日期；短日期只在有明确年份锚点（本周图）时解析。 */
    fun date(text: String, anchor: LocalDate? = null): LocalDate? {
        val parts = text.trim().replace('.', '-').replace('/', '-').split('-')
        return runCatching {
            when {
                parts.size == 3 && parts[0].length == 4 -> LocalDate.of(parts[0].toInt(), parts[1].toInt(), parts[2].toInt())
                parts.size == 2 && anchor != null -> (-1..1).mapNotNull { offset ->
                    runCatching { LocalDate.of(anchor.year + offset, parts[0].toInt(), parts[1].toInt()) }.getOrNull()
                }.minByOrNull { kotlin.math.abs(ChronoUnit.DAYS.between(it, anchor)) }
                else -> null
            }
        }.getOrNull()
    }

    fun month(text: String): YearMonth? {
        val parts = text.trim().replace('.', '-').split('-')
        if (parts.size != 2 || parts[0].length != 4) return null
        return runCatching { YearMonth.of(parts[0].toInt(), parts[1].toInt()) }.getOrNull()
    }
}

/** 首尾包含的产品区间，最多 84 天；从不通过毫秒减法推算自然日。 */
data class ElectricDateRange(val start: LocalDate, val end: LocalDate) {
    private val inclusiveDays = ChronoUnit.DAYS.between(start, end) + 1
    val dayCount: Int get() = inclusiveDays.toInt()
    init {
        require(inclusiveDays in 1..ElectricDates.MaxDays.toLong()) { "电费查询区间须为 1–84 个自然日，且开始日期不晚于结束日期" }
    }
    val dates: List<LocalDate> get() = List(dayCount) { start.plusDays(it.toLong()) }
    operator fun contains(date: LocalDate): Boolean = date >= start && date <= end
}

/**
 * 日期协议适配唯一入口。产品按 [start,end] 双端包含；上游是否双端包含未经真实验证。
 * 本次只以 fake 断言 ISO 格式和参数映射，不作真实上游探查，也不擅自加/减端点。
 */
object ElectricDateProtocol {
    fun usage(range: ElectricDateRange): Map<String, String> =
        mapOf("startdate" to range.start.toString(), "enddate" to range.end.toString())

    fun dailyBalance(range: ElectricDateRange): Map<String, String> =
        mapOf("starttime" to range.start.toString(), "endtime" to range.end.toString())
}
