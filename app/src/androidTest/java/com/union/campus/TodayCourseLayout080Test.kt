package com.union.campus

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.union.campus.domain.BuildingGroup
import com.union.campus.domain.CourseCell
import com.union.campus.domain.CourseScheduleInfo
import com.union.campus.domain.MorningSlot
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.screens.today.TodayCourseGroup
import com.union.campus.ui.theme.UnionTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import java.util.Calendar

/** 今日课程行：尺寸判断上提到分组后，紧凑/多行两套排布仍与卡片内容宽度和字号边界一致。 */
@RunWith(Parameterized::class)
class TodayCourseLayout080Test(private val widthDp: Int, private val scale: Float) {
    @get:Rule
    val compose = createComposeRule()

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}dp-{1}x")
        fun cases() = listOf(320, 356, 400).flatMap { width ->
            listOf(1f, 1.5f).map { scale -> arrayOf<Any>(width, scale) }
        }
    }

    @Test
    fun courseRowKeepsCompactAndStackedBreakpoints() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 31, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val cell = CourseCell(
            id = "course-1",
            name = "高等数学（理工类）",
            teacher = "张老师",
            location = "J1-101",
            day = 1,
            sections = "3-4节",
            startSection = 3,
            endSection = 4,
            weeks = "1-16",
        )
        val info = CourseScheduleInfo(
            group = BuildingGroup.J1ToJ6,
            slot = MorningSlot.Late,
            start = "13:00",
            end = "14:40",
            detectedFromLocation = false,
        )
        compose.setContent {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = minOf(constraints.maxWidth.toFloat() / widthDp, constraints.maxHeight / 540f)
                CompositionLocalProvider(LocalDensity provides Density(density, scale)) {
                    UnionTheme(darkTheme = false, dynamicColor = false) {
                        Box(Modifier.size(widthDp.dp, 540.dp)) {
                            TodayCourseGroup(
                                label = "下午",
                                cells = listOf(cell),
                                scheduleOf = mapOf(cell.id to info),
                                current = null,
                                nowTick = now,
                                onOpenCourse = {},
                            )
                        }
                    }
                }
            }
        }
        val name = compose.onNodeWithText(cell.name, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val time = compose.onNodeWithText("13:00–14:40", useUnmergedTree = true).getUnclippedBoundsInRoot()
        val contentWidth = widthDp.dp - PrismSpace.RowHorizontal * 2
        val expectedCompact = contentWidth >= 300.dp && scale < 1.15f
        val sameRow = time.top < name.bottom - 1.dp
        assertEquals(
            "${widthDp}dp ${scale}x expectedCompact=$expectedCompact name=$name time=$time",
            expectedCompact,
            sameRow,
        )
        compose.onNodeWithText("未开始", useUnmergedTree = true).fetchSemanticsNode()
    }
}
