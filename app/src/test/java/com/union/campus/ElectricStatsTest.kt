package com.union.campus

import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.union.campus.data.store.CacheTtl
import com.union.campus.data.store.SettingsStore
import com.union.campus.domain.*
import com.union.campus.widget.WidgetSnapshotBuilder
import org.junit.Assert.*
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 全为纯计算/fake；不使用账号、设备或真实学校网络。 */
class ElectricStatsTest {
    private val clock = Clock.fixed(Instant.parse("2026-01-04T00:00:00Z"), ZoneId.of("America/New_York"))
    private val today = LocalDate.parse("2026-01-04")
    private fun day(date: String, use: String) = ElectricUsageDay(date, use)
    private fun balance(kwh: String = "100", price: String = "0.56", days: List<ElectricUsageDay> = emptyList()) = ElectricBalance(
        roomVerify = "room", fullName = "fixture room", kwh = kwh, price = price, todayUse = "1000", fetchedAt = 0L,
        recentCompleteDays = days,
    )
    private fun completeWeek(use: String = "4") = ElectricDates.completedWeek(clock).dates.map { day(it.toString(), use) }
    private val byDays = LowElectricSettings(mode = LowElectricMode.DAYS)
    private fun reminder(
        kwh: String,
        days: List<ElectricUsageDay> = completeWeek(),
        settings: LowElectricSettings = byDays,
        fetchedAt: Long = clock.millis(),
        currentRoom: String = "room",
    ) = ElectricStats.lowElectricReminder(
        currentRoom, balance(kwh = kwh, days = days).copy(fetchedAt = fetchedAt),
        settings, clock.millis(), CacheTtl.ELECTRIC_BALANCE,
    )

    @Test fun numericParserAcceptsWhitespaceAndLegalThousandsButNeverNaNInfinityUnitsOrBadGrouping() {
        mapOf(" 1,234.50 " to 1234.5, "\t0\n" to 0.0, "-2.5" to -2.5, ".56" to 0.56, "+20" to 20.0).forEach { (text, expected) ->
            assertEquals(expected, ElectricNumbers.value(text)!!, 0.000001)
            assertEquals(expected, ElectricStats.useValue(text)!!, 0.000001)
        }
        listOf("NaN", "Infinity", "-Infinity", "∞", "12 度", "¥1", "1,23", "12,34,567", "1 000", "abc", "1e309", "9".repeat(400)).forEach { text ->
            assertEquals(text, ElectricNumber.Invalid, ElectricNumbers.parse(text))
            assertNull(ElectricStats.useValue(text))
            assertNull(ElectricStats.parseUnitPrice(text))
            assertNull(ElectricStats.remainingValue(balance(kwh = text)))
            assertEquals(ElectricLowState.State.UNKNOWN, ElectricLowState.of(balance(kwh = text)))
        }
        assertEquals(ElectricNumber.Missing, ElectricNumbers.parse(null))
        assertEquals(ElectricNumber.Missing, ElectricNumbers.parse(" \n "))
        assertEquals(ElectricNumber.Value(0.0), ElectricNumbers.parse("0"))
    }

    @Test fun priceMustBePositiveAndAllCostEntrypointsPreserveUnknownVersusTrueZero() {
        assertEquals(0.56, ElectricStats.parseUnitPrice(" 0.56 ")!!, 0.0001)
        assertEquals(1234.5, ElectricStats.parseUnitPrice("1,234.50")!!, 0.0001)
        listOf(null, "", "0", "-1", "NaN", "Infinity", "1元").forEach { assertNull(ElectricStats.parseUnitPrice(it)) }
        assertNull(ElectricStats.remainingValue(balance(kwh = "")))
        assertNull(ElectricStats.remainingValue(balance(kwh = "broken")))
        assertEquals(0.0, ElectricStats.remainingValue(balance(kwh = "0"))!!, 0.0)
        assertEquals(56.0, ElectricStats.remainingValue(balance())!!, 0.0001)
        listOf(null, 0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY).forEach { assertNull(ElectricStats.cost(2.0, it)) }
        assertNull(ElectricStats.cost(null, 0.56))
        assertNull(ElectricStats.cost(Double.NaN, 0.56))
        assertEquals(0.0, ElectricStats.cost(0.0, 0.56)!!, 0.0)
    }

    @Test fun totalsAndAveragesUseOnlyValidDatesAndValuesAndNeverFillMissingDaysWithZero() {
        val range = ElectricDates.endingOn(today, 7)
        val stats = ElectricStats.summarize(listOf(
            day("2026-1-3", "6"), day("2025-12-30", ""), day("2026-01-01", "2"),
            day("2025-12-31", "NaN"), day("2026-01-02", "0"), day("bad", "999"),
            day("2026-01-06", "1000"),
        ), range, today = today)
        assertEquals(listOf("2026-01-01", "2026-01-02", "2026-01-03"), stats.validRecords.map { it.date.toString() })
        assertEquals(8.0, stats.total!!, 0.0001)
        assertEquals(8.0 / 3, stats.average!!, 0.0001)
        assertEquals(3, stats.validDayCount)
        assertEquals(3, stats.missingDayCount)
        assertEquals(1, stats.invalidValueCount)
        assertEquals(1, stats.invalidDateCount)
        assertEquals(1, stats.outsideRangeCount)
        assertTrue(stats.coverageText().contains("3天有有效记录"))
        assertTrue(stats.coverageText().contains("今日未结算"))
        assertNull(ElectricStats.totalUse(emptyList()))
        assertNull(ElectricStats.dailyAverage(listOf(day("2026-01-01", "broken"))))
        assertEquals(0.0, ElectricStats.totalUse(listOf(day("2026-01-01", "0")))!!, 0.0)
    }

    @Test fun duplicatesDeduplicateEquivalentValuesAndConflictDatesAreExcludedNotAdded() {
        val stats = ElectricStats.summarize(listOf(
            day("2026-1-1", "2"), day("2026-01-01", "2.0"),
            day("2026-01-03", "3"), day("2026-01-03", "5"),
            day("2026-01-02", "0"), day("2026-01-04", "1"), day("2026-01-04", "NaN"),
        ), today = today)
        assertEquals(1, stats.duplicateCount)
        assertEquals(2, stats.conflictCount)
        assertEquals(2, stats.validDayCount)
        assertEquals(2.0, stats.total!!, 0.0)
        assertEquals(1.0, stats.average!!, 0.0)
        assertTrue(stats.coverageText().contains("冲突异常"))
    }

    @Test fun sumuseMismatchIsExplicitAndValidDetailsRemainTheDisplayAuthority() {
        val days = listOf(day("2026-01-01", "2"), day("2026-01-02", "4"))
        val stats = ElectricStats.summarize(days, reportedTotal = "100")
        assertEquals(ElectricTotalCheck.DIFFERS, stats.totalCheck)
        assertEquals(6.0, stats.total!!, 0.0)
        assertTrue(stats.coverageText().contains("与上游合计不一致"))
        assertEquals(ElectricTotalCheck.MATCHES, ElectricStats.summarize(days, reportedTotal = "6.0").totalCheck)
        assertEquals(ElectricTotalCheck.INVALID, ElectricStats.summarize(days, reportedTotal = "NaN").totalCheck)
        val noDetails = ElectricStats.summarize(emptyList(), reportedTotal = "6")
        assertEquals(ElectricTotalCheck.DETAILS_UNAVAILABLE, noDetails.totalCheck)
        assertNull(noDetails.total)
    }

    @Test fun yearMonthSortingUsesCalendarMonthsIncludingUnpaddedAndDropsInvalidOrConflictingRecords() {
        val stats = ElectricStats.months(listOf(
            ElectricMonthUse("2026-10", "10"), ElectricMonthUse("2026-2", "2"), ElectricMonthUse("2025-12", "12"),
            ElectricMonthUse("2026-02", "2.0"), ElectricMonthUse("2026-13", "99"), ElectricMonthUse("2026-03", "NaN"),
            ElectricMonthUse("2026-04", "1"), ElectricMonthUse("2026-4", "2"),
        ))
        assertEquals(listOf("2025-12", "2026-02", "2026-10"), stats.records.map { it.month.toString() })
        assertEquals(2, stats.invalidCount)
        assertEquals(1, stats.conflictCount)
    }

    @Test fun lowNormalAndUnknownAreSharedWithWidgetsAndStrictlyBelowThreshold() {
        mapOf("19.9" to ElectricLowState.State.LOW, "20" to ElectricLowState.State.NORMAL,
            " 1,000 " to ElectricLowState.State.NORMAL, "0" to ElectricLowState.State.LOW,
            "" to ElectricLowState.State.UNKNOWN, "NaN" to ElectricLowState.State.UNKNOWN, "20度" to ElectricLowState.State.UNKNOWN).forEach { (kwh, expected) ->
            val b = balance(kwh = kwh)
            assertEquals(expected, ElectricLowState.of(b, 20))
            assertEquals(expected == ElectricLowState.State.LOW, ElectricLowState.isLow(b, 20))
            val widget = WidgetSnapshotBuilder.build(emptyList(), false, TimetableScheduleConfig(), 0, b, 20, "", 1).electric!!
            assertEquals(expected, widget.state)
            assertEquals(expected == ElectricLowState.State.LOW, widget.isLow)
        }
        assertEquals(ElectricLowState.State.UNKNOWN, ElectricLowState.of(null))
        assertEquals(20, ElectricLowState.threshold(0))
        assertEquals(20, ElectricLowState.threshold(61))
        assertEquals(1, ElectricLowState.threshold(1))
        assertEquals(60, ElectricLowState.threshold(60))
    }

    @Test fun predictionRequiresSevenCompleteCalendarDaysKnownBalanceAndPositiveAverage() {
        val days = completeWeek()
        val result = ElectricStats.prediction(balance(days = days.reversed()), clock)!!
        assertEquals(25.0, result.availableDays, 0.0001)
        assertEquals(4.0, result.dailyAverage, 0.0001)
        assertEquals(67.2, result.projectedMonthlyCost!!, 0.0001)
        assertEquals(LocalDate.parse("2026-01-03"), result.range.end)
        assertNull(ElectricStats.prediction(balance(days = days.drop(1)), clock))
        assertNull(ElectricStats.prediction(balance(days = days.drop(1) + day(today.toString(), "4")), clock))
        assertNull(ElectricStats.prediction(balance(days = days.drop(1) + day(days.first().date, "NaN")), clock))
        assertNull(ElectricStats.prediction(balance(days = days + day(days.first().date, "100")), clock))
        assertNotNull(ElectricStats.prediction(balance(days = days + days.first()), clock))
        assertNull(ElectricStats.prediction(balance(days = completeWeek("0")), clock))
        assertNull(ElectricStats.prediction(balance(kwh = "", days = days), clock))
        assertNull(ElectricStats.prediction(balance().copy(weekUseList = days.map { ElectricDayUse(it.date, it.use) }), clock))
        assertEquals(0.0, ElectricStats.prediction(balance(kwh = "0", days = days), clock)!!.availableDays, 0.0)
        assertNull(ElectricStats.projectedMonthlyCost(balance(price = "NaN", days = days), clock))
    }

    @Test fun formattingUsesTwoDecimalsForMoney() {
        assertEquals("5.60", ElectricStats.formatMoney(5.6))
        assertEquals("5.6", ElectricStats.formatKwh(5.6))
    }

    @Test fun daysCompareUnroundedForecastAndNeverDoubleCheckKwhForAValidWeek() {
        // 日均 4 度。原值不足 3 天，显示进位到 3 天仍须提醒。
        val almost = reminder("11.96", settings = byDays.copy(kwhThreshold = 1)) as LowElectricReminder.Days
        assertEquals(2.99, almost.prediction.availableDays, 0.000001)
        assertEquals("电量预计可用 3 天", almost.title)
        assertEquals("数据截至 2026.01.03", almost.cutoff)
        assertTrue(reminder("0") is LowElectricReminder.Days)
        assertTrue(reminder("8") is LowElectricReminder.Days)
        assertNull(reminder("12")) // 恰好 3 天，虽然低于 20 度也不提醒
        assertNull(reminder("12.04"))
        assertNull(reminder("16"))
        assertTrue(reminder("16", settings = byDays.copy(daysThreshold = 5)) is LowElectricReminder.Days)
    }

    @Test fun missingInvalidConflictingOrZeroUsageFallsBackOnlyToSavedKwhThreshold() {
        val week = completeWeek()
        val settings = byDays.copy(kwhThreshold = 8)
        listOf(
            emptyList(), week.drop(1), completeWeek("0"), completeWeek("-1"),
            week.drop(1) + day(today.toString(), "100"),
            week.drop(1) + day(week.first().date, "NaN"),
            week + day(week.first().date, "5"),
        ).forEach { days ->
            assertEquals(LowElectricReminder.Kwh(8), reminder("7.9", days, settings))
            assertNull(reminder("8", days, settings))
            assertNull(reminder("9", days, settings))
        }
        listOf("", "NaN", "未知", "0度").forEach { kwh ->
            assertNull(reminder(kwh))
            assertNull(reminder(kwh, emptyList()))
        }
    }

    @Test fun daysRejectAnotherRoomAndExpiredBalancesEvenForFallback() {
        val expires = clock.millis() - CacheTtl.ELECTRIC_BALANCE
        assertTrue(reminder("8", fetchedAt = expires + 1) is LowElectricReminder.Days)
        for (days in listOf(completeWeek(), emptyList())) {
            assertNull(reminder("8", days, currentRoom = "other"))
            assertNull(reminder("8", days, currentRoom = ""))
            for (time in listOf(0L, expires, expires - 1, clock.millis() + 1)) {
                assertNull(reminder("8", days, fetchedAt = time))
            }
        }
    }

    @Test fun originalKwhModeIgnoresForecastAndKeepsLegacyCachedThresholdBehavior() {
        val settings = LowElectricSettings(kwhThreshold = 10)
        assertEquals(LowElectricReminder.Kwh(10), reminder("9.9", settings = settings, fetchedAt = 0L))
        assertNull(reminder("10", settings = settings))
        assertNull(reminder("11", settings = settings))
        assertNull(reminder("", settings = settings))
    }

    @Test fun legacyPreferencesNeedNoRewriteAndSwitchingModesPreservesBothValues() {
        val prefs = mutablePreferencesOf()
        val kwh = intPreferencesKey("low_electric_threshold")
        val mode = stringPreferencesKey("low_electric_mode")
        val days = intPreferencesKey("low_electric_days_threshold")
        fun read() = SettingsStore.readLowElectricSettings(prefs)
        assertEquals(LowElectricSettings(LowElectricMode.KWH, 20, 3), read())
        prefs[kwh] = 37
        assertEquals(LowElectricSettings(LowElectricMode.KWH, 37, 3), read())
        assertEquals(setOf(kwh), prefs.asMap().keys)
        prefs[mode] = "days"
        assertEquals(LowElectricSettings(LowElectricMode.DAYS, 37, 3), read())
        prefs[days] = 14
        prefs[mode] = "kwh"
        assertEquals(LowElectricSettings(LowElectricMode.KWH, 37, 14), read())
        prefs[kwh] = 12
        prefs[mode] = "days"
        assertEquals(LowElectricSettings(LowElectricMode.DAYS, 12, 14), read())
        prefs[mode] = "unknown"
        assertEquals(LowElectricMode.KWH, read().mode)
        for ((raw, expected) in mapOf(0 to 3, 1 to 1, 14 to 14, 15 to 3)) {
            prefs[days] = raw
            assertEquals(expected, read().daysThreshold)
            assertEquals(12, read().kwhThreshold)
        }
    }
}
