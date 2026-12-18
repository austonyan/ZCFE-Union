package com.union.campus

import com.union.campus.domain.CourseCell
import com.union.campus.domain.TimetableScheduleConfig
import com.union.campus.ui.screens.study.courseInfoScheduleText
import com.union.campus.ui.screens.study.courseInfoSectionsText
import com.union.campus.ui.screens.study.courseInfoTimeText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Synthetic course fields only; the dialog must never manufacture a time from the raw section text. */
class CourseInfoTextTest {
    private val cell = CourseCell(
        "course", "高等数学", "张老师", "J3-205", 3, "原始节次", 1, 2, "第1–16周",
    )

    @Test
    fun sectionsPreferStructuredRangeOrSingleSection() {
        assertEquals("第 1–2 节", courseInfoSectionsText(cell))
        assertEquals("第 3 节", courseInfoSectionsText(cell.copy(startSection = 3, endSection = 3)))
        assertEquals("第 9–10 节", courseInfoSectionsText(cell.copy(startSection = 9, endSection = 10)))
        assertEquals("周三　第 1–2 节", courseInfoScheduleText(cell))
    }

    @Test
    fun invalidSectionsRetainOriginalTextOrDash() {
        listOf(0 to 2, 2 to 1, 1 to 11, 11 to 12).forEach { (start, end) ->
            val invalid = cell.copy(startSection = start, endSection = end, sections = "教务原文（待定）")
            assertEquals("教务原文（待定）", courseInfoSectionsText(invalid))
            assertEquals("—", courseInfoSectionsText(invalid.copy(sections = "  ")))
            assertNull(courseInfoTimeText(invalid, TimetableScheduleConfig()))
        }
    }

    @Test
    fun weekdayUsesCellDayWithoutAssumingToday() {
        listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日").forEachIndexed { index, day ->
            assertEquals("$day　第 1–2 节", courseInfoScheduleText(cell.copy(day = index + 1)))
        }
        assertEquals("第 1–2 节", courseInfoScheduleText(cell.copy(day = 0)))
    }

    @Test
    fun timeUsesScheduleAndEnDashRatherThanSectionsOrAnyDefaultClock() {
        assertEquals("08:20–10:00", courseInfoTimeText(cell, TimetableScheduleConfig()))
        val morning = cell.copy(startSection = 3, endSection = 4, sections = "1-2节")
        val lateJ = TimetableScheduleConfig.fromStored(jLate = true, fallbackValue = 1)
        val earlyJ = TimetableScheduleConfig.fromStored(jLate = false, fallbackValue = 1)
        assertEquals("10:40–12:20", courseInfoTimeText(morning, lateJ))
        assertEquals("10:20–12:00", courseInfoTimeText(morning, earlyJ))
        assertEquals("10:20–12:00", courseInfoTimeText(morning.copy(location = "S1-301"), lateJ))
        assertEquals("10:40–12:20", courseInfoTimeText(morning.copy(location = "J7-101"), earlyJ))
    }

    @Test
    fun unknownBuildingUsesStoredFallbackButUnknownSectionsHideTime() {
        val unknownBuilding = cell.copy(location = "田径场", startSection = 3, endSection = 4)
        assertEquals("10:20–12:00", courseInfoTimeText(
            unknownBuilding, TimetableScheduleConfig.fromStored(jLate = true, fallbackValue = 2),
        ))
        assertEquals("10:40–12:20", courseInfoTimeText(
            unknownBuilding, TimetableScheduleConfig.fromStored(jLate = true, fallbackValue = 1),
        ))
        assertNull(courseInfoTimeText(cell.copy(startSection = 0, endSection = 0, sections = "1-2节"),
            TimetableScheduleConfig()))
    }
}
