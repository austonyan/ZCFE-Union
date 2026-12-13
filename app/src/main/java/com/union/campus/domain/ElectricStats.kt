package com.union.campus.domain

import com.union.campus.core.TimeText
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.abs

data class ElectricDailyRecord(val date: LocalDate, val number: ElectricNumber, val conflict: Boolean = false) {
    val value: Double? get() = number.valueOrNull.takeUnless { conflict }
}

enum class ElectricTotalCheck { MISSING, INVALID, MATCHES, DIFFERS, DETAILS_UNAVAILABLE }

/** 不补假零；同日同值只记一天，冲突日保留异常而不参与合计、日均或图表。 */
data class ElectricUsageSummary(
    val records: List<ElectricDailyRecord>,
    val range: ElectricDateRange?,
    val duplicateCount: Int,
    val invalidDateCount: Int,
    val outsideRangeCount: Int,
    val reportedTotal: ElectricNumber,
    val today: LocalDate,
) {
    val validRecords: List<ElectricDailyRecord> get() = records.filter { it.value != null }
    val validDayCount: Int get() = validRecords.size
    val conflictCount: Int get() = records.count { it.conflict }
    val invalidValueCount: Int get() = records.count { !it.conflict && it.number == ElectricNumber.Invalid }
    val missingDayCount: Int get() = range?.let { it.dayCount - records.size }
        ?.plus(records.count { !it.conflict && it.number == ElectricNumber.Missing })
        ?: records.count { !it.conflict && it.number == ElectricNumber.Missing }
    /** 展示规则固定：以有效且不冲突的逐日明细求和；绝不用 sumuse 覆盖明细。 */
    val total: Double? get() = validRecords.takeIf { it.isNotEmpty() }?.sumOf { it.value!! }?.takeIf { it.isFinite() }
    val average: Double? get() = total?.div(validDayCount)
    val totalCheck: ElectricTotalCheck get() = when (reportedTotal) {
        ElectricNumber.Missing -> ElectricTotalCheck.MISSING
        ElectricNumber.Invalid -> ElectricTotalCheck.INVALID
        is ElectricNumber.Value -> total?.let {
            if (abs(it - reportedTotal.value) <= 0.000001) ElectricTotalCheck.MATCHES else ElectricTotalCheck.DIFFERS
        } ?: ElectricTotalCheck.DETAILS_UNAVAILABLE
    }
    val includesUnsettledToday: Boolean get() = range?.let { today in it } ?: records.any { it.date == today }

    fun coverageText(): String = buildList {
        add("${validDayCount}天有有效记录" + (range?.let { " / ${it.dayCount}个自然日" } ?: ""))
        if (missingDayCount > 0) add("${missingDayCount}天暂无记录（不补零）")
        if (invalidValueCount > 0) add("${invalidValueCount}天解析失败")
        if (conflictCount > 0) add("${conflictCount}天数值冲突异常，未计入")
        if (invalidDateCount > 0) add("${invalidDateCount}条日期无效，未计入")
        if (outsideRangeCount > 0) add("${outsideRangeCount}条区间外记录，未计入")
        if (duplicateCount > 0) add("${duplicateCount}条重复已去重")
        when (totalCheck) {
            ElectricTotalCheck.DIFFERS -> add("与上游合计不一致，展示有效明细求和，覆盖可能不完整")
            ElectricTotalCheck.INVALID -> add("上游合计解析失败，展示有效明细求和")
            ElectricTotalCheck.DETAILS_UNAVAILABLE -> add("仅有上游合计，无有效明细，暂不汇总")
            else -> Unit
        }
        if (includesUnsettledToday) add("今日未结算，非完整日")
    }.joinToString(" · ")
}

data class ElectricMonthlyRecord(val month: YearMonth, val value: Double)
data class ElectricMonthSummary(val records: List<ElectricMonthlyRecord>, val invalidCount: Int, val conflictCount: Int)

data class ElectricPrediction(
    val range: ElectricDateRange,
    val dailyAverage: Double,
    val availableDays: Double,
    val projectedMonthlyCost: Double?,
)

enum class LowElectricMode(val key: String) { KWH("kwh"), DAYS("days") }

data class LowElectricSettings(
    val mode: LowElectricMode = LowElectricMode.KWH,
    val kwhThreshold: Int = ElectricLowState.DefaultThreshold,
    val daysThreshold: Int = DefaultDays,
) {
    companion object {
        const val DefaultDays = 3
        val DaysRange = 1..14
        fun normalizeDays(value: Int?) = value?.takeIf { it in DaysRange } ?: DefaultDays
    }
}

/** 实际触发依据。天数模式缺少可靠预测时也可能返回 [Kwh]。 */
sealed interface LowElectricReminder {
    val title: String

    data class Kwh(val threshold: Int) : LowElectricReminder {
        override val title = "剩余电量低于 $threshold 度"
    }

    data class Days(val prediction: ElectricPrediction) : LowElectricReminder {
        override val title = "电量预计可用 ${"%.0f".format(Locale.CHINA, prediction.availableDays)} 天"
        val cutoff = "数据截至 ${TimeText.date(prediction.range.end)}"
    }
}

/** 统一有限数值、有效记录口径、费用与预测门槛。 */
object ElectricStats {
    fun parseUnitPrice(text: String?): Double? = ElectricNumbers.value(text)?.takeIf { it > 0.0 }
    fun unitPrice(balance: ElectricBalance?): Double? = parseUnitPrice(balance?.price)
    fun useValue(text: String?): Double? = ElectricNumbers.value(text)

    fun summarize(
        days: List<ElectricUsageDay>,
        range: ElectricDateRange? = null,
        reportedTotal: String? = null,
        today: LocalDate = ElectricDates.today(),
        shortDateAnchor: LocalDate? = null,
    ): ElectricUsageSummary {
        var invalidDates = 0
        var outside = 0
        var duplicates = 0
        val grouped = linkedMapOf<LocalDate, MutableList<ElectricNumber>>()
        days.forEach { day ->
            val date = ElectricDates.date(day.date, shortDateAnchor)
            when {
                date == null -> invalidDates++
                range != null && date !in range -> outside++
                else -> grouped.getOrPut(date) { mutableListOf() }.add(ElectricNumbers.parse(day.use))
            }
        }
        val records = grouped.map { (date, values) ->
            val distinct = values.distinct()
            duplicates += values.size - distinct.size
            ElectricDailyRecord(date, distinct.first(), conflict = distinct.size > 1)
        }.sortedBy { it.date }
        return ElectricUsageSummary(records, range, duplicates, invalidDates, outside, ElectricNumbers.parse(reportedTotal), today)
    }

    fun summarize(usage: ElectricUsage): ElectricUsageSummary {
        val start = ElectricDates.date(usage.startDate)
        val end = ElectricDates.date(usage.endDate)
        val range = if (start != null && end != null) ElectricDateRange(start, end) else null
        return summarize(usage.days, range, usage.total)
    }

    fun months(days: List<ElectricMonthUse>): ElectricMonthSummary {
        var invalid = 0
        var conflicts = 0
        val groups = days.mapNotNull { day ->
            val date = ElectricDates.month(day.yearMonth)
            if (date == null) { invalid++; null } else date to ElectricNumbers.parse(day.use)
        }.groupBy({ it.first }, { it.second })
        val records = groups.mapNotNull { (month, values) ->
            val unique = values.distinct()
            if (unique.size > 1) { conflicts++; null }
            else unique.single().valueOrNull?.let { ElectricMonthlyRecord(month, it) }
                ?: run { invalid++; null }
        }.sortedBy { it.month }
        return ElectricMonthSummary(records, invalid, conflicts)
    }

    fun totalUse(days: List<ElectricUsageDay>): Double? = summarize(days).total
    fun dailyAverage(days: List<ElectricUsageDay>): Double? = summarize(days).average

    /** 用量/余额未知或单价非有限正数时不估算，真实 0 仍返回 0。 */
    fun cost(kwh: Double?, price: Double?): Double? = if (kwh != null && kwh.isFinite() && price != null && price.isFinite() && price > 0) {
        (kwh * price).takeIf { it.isFinite() }
    } else null

    fun totalCost(days: List<ElectricUsageDay>, price: Double?): Double? = cost(totalUse(days), price)
    fun averageCost(days: List<ElectricUsageDay>, price: Double?): Double? = cost(dailyAverage(days), price)

    /** 只允许最近七个完整自然日全部有效、正日均且余额已知，绝不兜底本周/今日值。 */
    fun prediction(balance: ElectricBalance?, clock: Clock = Clock.system(ElectricDates.Zone)): ElectricPrediction? {
        balance ?: return null
        val kwh = ElectricNumbers.value(balance.kwh) ?: return null
        val range = ElectricDates.completedWeek(clock)
        val stats = summarize(balance.recentCompleteDays, range, today = ElectricDates.today(clock))
        if (stats.validDayCount != 7) return null
        val average = stats.average?.takeIf { it > 0.0 } ?: return null
        val days = (kwh / average).takeIf { it.isFinite() } ?: return null
        return ElectricPrediction(range, average, days, cost(average, unitPrice(balance))?.times(30)?.takeIf { it.isFinite() })
    }

    /** 仅预测不可用才按度数兜底。有效预测即使未触发，也不能再用度数比较一次。 */
    fun lowElectricReminder(
        currentRoomVerify: String,
        balance: ElectricBalance?,
        settings: LowElectricSettings,
        now: Long,
        balanceTtlMillis: Long,
    ): LowElectricReminder? {
        if (currentRoomVerify.isBlank() || balance == null || balance.roomVerify != currentRoomVerify) return null
        if (settings.mode == LowElectricMode.DAYS) {
            // 过期余额不是本次检查结果，不能用它预测，也不能拿它做度数兜底。
            if (balance.fetchedAt <= 0L || now - balance.fetchedAt !in 0L until balanceTtlMillis) return null
            val clock = Clock.fixed(Instant.ofEpochMilli(now), ElectricDates.Zone)
            val forecast = prediction(balance, clock)
            if (forecast != null) {
                return if (forecast.availableDays < settings.daysThreshold) LowElectricReminder.Days(forecast) else null
            }
        }
        return if (ElectricLowState.isLow(balance, settings.kwhThreshold)) {
            LowElectricReminder.Kwh(settings.kwhThreshold)
        } else null
    }

    fun projectedMonthlyCost(balance: ElectricBalance?, clock: Clock = Clock.system(ElectricDates.Zone)): Double? =
        prediction(balance, clock)?.projectedMonthlyCost

    fun remainingValue(balance: ElectricBalance?): Double? = cost(ElectricNumbers.value(balance?.kwh), unitPrice(balance))
    fun formatMoney(value: Double): String = String.format(Locale.CHINA, "%.2f", value)
    fun formatKwh(value: Double): String = String.format(Locale.CHINA, "%.1f", value)
}
