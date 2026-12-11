package com.union.campus

import com.union.campus.domain.ElectricDateProtocol
import com.union.campus.domain.ElectricDateRange
import com.union.campus.domain.ElectricDates
import org.junit.Assert.*
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone

class ElectricDatesTest {
    @Test fun recentWindowsHaveExactlySevenThirtyAndEightyFourInclusiveDays() {
        listOf("2026-01-03", "2024-03-01", "2026-12-11").forEach { date ->
            val today = LocalDate.parse(date)
            val clock = Clock.fixed(today.atTime(0, 5).atZone(ElectricDates.Zone).toInstant(), ZoneId.of("UTC"))
            listOf(7, 30, 84).forEach { days ->
                val range = ElectricDates.recent(days, clock)
                assertEquals(today, range.end)
                assertEquals(today.minusDays(days.toLong() - 1), range.start)
                assertEquals(days, range.dayCount)
                assertEquals(days, range.dates.distinct().size)
                assertTrue(range.start in range)
                assertTrue(range.end in range)
            }
        }
    }

    @Test fun leapDayAndYearBoundaryAreCalendarDatesNotMillisecondDurations() {
        assertTrue(LocalDate.parse("2024-02-29") in ElectricDates.endingOn(LocalDate.parse("2024-03-01"), 7))
        assertEquals(LocalDate.parse("2025-12-28"), ElectricDates.endingOn(LocalDate.parse("2026-01-03"), 7).start)
    }

    @Test fun phoneAndClockTimeZoneNeverChangeCampusTodayIncludingDstSwitch() {
        val old = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))
            val clock = Clock.fixed(Instant.parse("2026-03-08T16:30:00Z"), ZoneId.of("America/Los_Angeles"))
            assertEquals(LocalDate.parse("2026-03-09"), ElectricDates.today(clock))
            assertEquals(LocalDate.parse("2026-03-03"), ElectricDates.recent(7, clock).start)
            assertEquals(LocalDate.parse("2026-03-08"), ElectricDates.completedWeek(clock).end)
        } finally { TimeZone.setDefault(old) }
    }

    @Test fun rejectOutOfProductBoundsAndReversedDates() {
        val end = LocalDate.parse("2026-01-01")
        listOf(0, -1, 85, Int.MAX_VALUE).forEach {
            assertTrue(runCatching { ElectricDates.endingOn(end, it) }.exceptionOrNull() is IllegalArgumentException)
        }
        assertTrue(runCatching { ElectricDateRange(end, end.minusDays(1)) }.isFailure)
        assertTrue(runCatching { ElectricDateRange(end, end.plusDays(84)) }.isFailure)
    }

    @Test fun protocolFormatsBothInclusiveProductEndpointsWithoutExtraDays() {
        val range = ElectricDates.endingOn(LocalDate.parse("2026-01-03"), 7)
        assertEquals(mapOf("startdate" to "2025-12-28", "enddate" to "2026-01-03"), ElectricDateProtocol.usage(range))
        assertEquals(mapOf("starttime" to "2025-12-28", "endtime" to "2026-01-03"), ElectricDateProtocol.dailyBalance(range))
    }

    @Test fun datesAndYearMonthsNormalizeUnpaddedValuesButRejectImpossibleOnes() {
        assertEquals(LocalDate.parse("2026-02-03"), ElectricDates.date("2026-2-3"))
        assertEquals(LocalDate.parse("2025-12-31"), ElectricDates.date("12-31", LocalDate.parse("2026-01-02")))
        assertNull(ElectricDates.date("2026-02-29"))
        assertNull(ElectricDates.date("12-31"))
        assertNull(ElectricDates.month("2026-13"))
    }
}
