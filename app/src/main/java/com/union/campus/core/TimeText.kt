package com.union.campus.core

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 全应用统一的时间文案。
 *
 * 基准写法是 `2026.09.30 14:30`，只允许这几种截短：
 * - 只有时间：`14:30`
 * - 只有日期：`09.30`
 * - 日期需要带年份：`2026.09.30`
 * - 只要月份：`2026.09`
 *
 * 不要再在界面里自己拼「M月d日」「MM-dd」「MM/dd」或换别的分隔符；
 * 服务器返回的日期文本先用 [normalize] 过一遍，再上屏。
 */
object TimeText {

    private val DATE_TIME = DateTimeFormatter.ofPattern("yyyy.MM.dd HH:mm", Locale.CHINA)
    private val DATE = DateTimeFormatter.ofPattern("yyyy.MM.dd", Locale.CHINA)
    private val MONTH_DAY = DateTimeFormatter.ofPattern("MM.dd", Locale.CHINA)
    private val TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA)

    /** 服务器月份文本：2026-09 / 2026年9月 / 2026.09。 */
    private val YEAR_MONTH_SOURCE = Regex("""(\d{4})\s*[-/.年]\s*(\d{1,2})""")

    /** 服务器日期文本里的年-月-日：兼容 2026-09-30、2026/9/30、2026年9月30日。 */
    private val SERVER_DATE = Regex("""(\d{4})\s*[-/.年]\s*(\d{1,2})\s*[-/.月]\s*(\d{1,2})日?""")

    fun dateTime(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        DATE_TIME.format(Instant.ofEpochMilli(millis).atZone(zone))

    fun dateTime(value: LocalDateTime): String = DATE_TIME.format(value)

    fun date(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        DATE.format(Instant.ofEpochMilli(millis).atZone(zone))

    fun date(value: LocalDate): String = DATE.format(value)

    fun monthDay(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        MONTH_DAY.format(Instant.ofEpochMilli(millis).atZone(zone))

    fun monthDay(value: LocalDate): String = MONTH_DAY.format(value)

    fun time(millis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        TIME.format(Instant.ofEpochMilli(millis).atZone(zone))

    fun time(value: LocalTime): String = TIME.format(value)

    /**
     * 时间段/区间统一写法：两端之间用无空格 en dash「–」，例如 `08:00–09:40`。
     *
     * 可见文案一律走这里，替代各页手拼的 `" — "`、`" - "`、`"至"` 等写法。
     * 入参只 trim 后拼接，不补秒、不改写日期分隔符；服务器原串先过 [normalize]。
     *
     * 空值：两端都为空返回空串；只有一端有值时只返回那一端，不留下悬空连接符。
     * 读屏 spoken 文案保留「至」，是唯一例外，不走本助手。
     */
    fun range(start: String?, end: String?): String {
        val first = start?.trim().orEmpty()
        val second = end?.trim().orEmpty()
        return when {
            first.isEmpty() -> second
            second.isEmpty() -> first
            else -> "$first–$second"
        }
    }

    /** `2026-09` / `2026年9月` → `2026.09`；解析不了就原样返回。 */
    fun yearMonth(raw: String): String {
        val text = raw.trim()
        val match = YEAR_MONTH_SOURCE.find(text) ?: return text
        val month = match.groupValues[2].toIntOrNull()?.takeIf { it in 1..12 } ?: return text
        return "${match.groupValues[1]}.${month.toString().padStart(2, '0')}"
    }

    /**
     * 归一化服务器时间文本：只改日期分隔符，时间、区间和前后缀原样保留。
     * 例：`2026-09-30 14:30` → `2026.09.30 14:30`；`09-30` 这类缺年份的文本不动。
     */
    fun normalize(raw: String): String = SERVER_DATE.replace(raw.trim()) { match ->
        "%s.%s.%s".format(
            match.groupValues[1],
            match.groupValues[2].padStart(2, '0'),
            match.groupValues[3].padStart(2, '0'),
        )
    }

    /** 服务器日期只取月日：`2026-09-30` → `09.30`；缺年份等拿不准时返回 null。 */
    fun monthDayFromServerDate(raw: String): String? {
        val match = SERVER_DATE.find(raw) ?: return null
        return "%s.%s".format(
            match.groupValues[2].padStart(2, '0'),
            match.groupValues[3].padStart(2, '0'),
        )
    }

    /** 服务器月份文本里的月-日（可缺年份）：09-30 / 9/30 / 9月30日。 */
    private val MONTH_DAY_SOURCE = Regex("""(?<!\d)(\d{1,2})\s*[-/.月]\s*(\d{1,2})日?(?!\d)""")

    /**
     * 尽量把服务器日期文本清洗成 `MM.dd`：有年份走 [monthDayFromServerDate]；
     * 缺年份的 `MM-dd` / `M/d` / `9月30日` 也统一成 `MM.dd`；都拿不准再原样返回。
     * 图表横轴这类只显示月日的地方统一用它，避免一部分日期还带着原始分隔符。
     */
    fun monthDayFlexible(raw: String): String {
        val text = normalize(raw)
        monthDayFromServerDate(text)?.let { return it }
        val md = MONTH_DAY_SOURCE.find(text) ?: return text
        val month = md.groupValues[1].toIntOrNull()?.takeIf { it in 1..12 } ?: return text
        val day = md.groupValues[2].toIntOrNull()?.takeIf { it in 1..31 } ?: return text
        return "%02d.%02d".format(month, day)
    }
}