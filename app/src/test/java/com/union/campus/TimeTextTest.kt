package com.union.campus

import com.union.campus.core.TimeText
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 统一时间文案：2026.09.30 14:30 / 09.30 / 14:30，以及服务器日期的归一化。 */
class TimeTextTest {

    @Test
    fun canonicalForms() {
        val dt = LocalDateTime.of(2026, 9, 30, 14, 30)
        assertEquals("2026.09.30 14:30", TimeText.dateTime(dt))
        assertEquals("2026.09.30", TimeText.date(LocalDate.of(2026, 9, 30)))
        assertEquals("09.30", TimeText.monthDay(LocalDate.of(2026, 9, 30)))
        assertEquals("14:30", TimeText.time(LocalTime.of(14, 30)))
        assertEquals("14:05", TimeText.time(LocalTime.of(14, 5)))
    }

    @Test
    fun padsSingleDigitMonthAndDay() {
        assertEquals("2026.01.05", TimeText.date(LocalDate.of(2026, 1, 5)))
        assertEquals("01.05", TimeText.monthDay(LocalDate.of(2026, 1, 5)))
    }

    @Test
    fun normalizesServerSeparators() {
        assertEquals("2026.09.30 14:30", TimeText.normalize("2026-09-30 14:30"))
        assertEquals("2026.09.03", TimeText.normalize("2026/9/3"))
        assertEquals("2026.09.30 14:30", TimeText.normalize("2026年9月30日 14:30"))
        assertEquals("2026.09.30 14:30-16:30", TimeText.normalize("2026-09-30 14:30-16:30"))
        // 缺年份的文本不动，避免把「09-30」误当成别的数字。
        assertEquals("09-30 23:59", TimeText.normalize("09-30 23:59"))
        assertEquals("以教务通知为准", TimeText.normalize("以教务通知为准"))
    }

    @Test
    fun extractsMonthDayFromServerDate() {
        assertEquals("11.09", TimeText.monthDayFromServerDate("2026-11-09 21:05"))
        assertEquals("09.30", TimeText.monthDayFromServerDate("2026-09-30"))
        assertNull(TimeText.monthDayFromServerDate("11-09"))
    }

    @Test
    fun formatsYearMonth() {
        assertEquals("2026.09", TimeText.yearMonth("2026-09"))
        assertEquals("2026.09", TimeText.yearMonth("2026年9月"))
        assertEquals("未知", TimeText.yearMonth("未知"))
    }
}