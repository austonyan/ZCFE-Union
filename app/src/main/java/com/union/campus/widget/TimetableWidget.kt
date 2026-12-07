package com.union.campus.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceComposable
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.union.campus.R

/**
 * 今天课表小组件（Glance，target 4x2）。
 *
 * 结构：顶部「今天 / 周五」+ 周次；下方每节课一张圆角内卡：
 * 开始时间（窄列）· 彩色 accent 条 · 课程名 + 「节次 | 地点 | 老师」；
 * 正在上的课整行带色调高亮，右侧提示「N 分钟结束」。
 *
 * 数据全部来自 [WidgetDataLoader] 的只读缓存；组合阶段不发起任何网络请求。
 * 整卡点击落到课表页（[DEEP_LINK_TIMETABLE]），与 App 内课表页共用同一套地点过滤。
 */
class TimetableWidget : GlanceAppWidget() {

    /** 两档尺寸：4x2 标准宽卡 / 收窄后的 3x2 左右；组合时按实际高度决定显示几条课。 */
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(180.dp, 110.dp),
            DpSize(284.dp, 148.dp),
        ),
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetDataLoader.load()
        provideContent {
            GlanceTheme(colors = UnionWidgetColors) {
                TimetableRoot(snapshot, LocalSize.current, LocalContext.current)
            }
        }
    }
}

@GlanceComposable
@Composable
private fun TimetableRoot(snapshot: WidgetSnapshot, size: DpSize, context: Context) {
    val courses = snapshot.courses
    // 每条课卡固定 34dp：148dp 的 4x2 放 3 条，拉到更高时放 4 条，更低时放 2 条。
    val maxRows = when {
        size.height >= 175.dp -> 4
        size.height >= 125.dp -> 3
        else -> 2
    }
    val overflow = (courses.items.size - maxRows).coerceAtLeast(0)

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_root_bg))
            .clickable(deepLinkAction(context, DEEP_LINK_TIMETABLE))
            .padding(8.dp),
    ) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            TimetableHeader(
                day = snapshot.day,
                weekText = snapshot.weekText,
                overflow = overflow,
            )
            Spacer(modifier = GlanceModifier.height(4.dp))
            when {
                !courses.hasCache -> TimetableEmpty(
                    title = "打开 App 同步",
                    subtitle = "同步课表后显示今天课程",
                    highlight = true,
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                )
                courses.items.isEmpty() -> TimetableEmpty(
                    title = "今天没有课",
                    subtitle = "享受空闲时光",
                    highlight = false,
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                )
                else -> Column(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                    val shown = courses.items.take(maxRows)
                    shown.forEachIndexed { index, course ->
                        CourseRow(course = course, accentIndex = index)
                        if (index != shown.lastIndex) {
                            Spacer(modifier = GlanceModifier.height(4.dp))
                        }
                    }
                }
            }
        }
    }
}

/** 顶部：左侧「今天 / 周五」，右侧周次（折叠了课时补一句「+N」）。 */
@GlanceComposable
@Composable
private fun TimetableHeader(day: Int, weekText: String, overflow: Int) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        Text(
            text = "今天 / ${weekDayShort(day)}",
            style = TextStyle(
                color = GlanceTheme.colors.onSurfaceVariant,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
        Spacer(modifier = GlanceModifier.defaultWeight())
        Text(
            text = if (overflow > 0) "$weekText · +$overflow" else weekText,
            style = textStyleSecondary(11.sp, FontWeight.Medium),
            maxLines = 1,
        )
    }
}

/**
 * 一节课：时间窄列 + 彩色 accent 条 + 名称/副行（+ 当前课剩余时间）。
 * 当前课用带色调的圆角背景整行高亮。
 */
@GlanceComposable
@Composable
private fun CourseRow(course: WidgetCourse, accentIndex: Int) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .height(34.dp)
            .background(
                ImageProvider(
                    if (course.isCurrent) R.drawable.widget_course_current_bg
                    else R.drawable.widget_card_bg,
                ),
            )
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        Text(
            text = course.startText,
            style = textStyleSecondary(10.sp, FontWeight.Medium),
            maxLines = 2,
            modifier = GlanceModifier.width(34.dp),
        )
        Box(
            modifier = GlanceModifier
                .width(3.dp)
                .height(24.dp)
                .background(ImageProvider(accentBarOf(accentIndex))),
        ) { }
        Spacer(modifier = GlanceModifier.width(6.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = course.name,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Text(
                text = courseSubtitle(course),
                style = textStyleSecondary(9.sp),
                maxLines = 1,
            )
        }
        if (course.isCurrent) {
            Spacer(modifier = GlanceModifier.width(4.dp))
            Text(
                text = if (course.remainingMinutes > 0) {
                    "${course.remainingMinutes} 分钟结束"
                } else {
                    "即将下课"
                },
                style = TextStyle(
                    color = GlanceTheme.colors.primary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
        }
    }
}

/** 空态：无缓存 / 今天无课共用一个居中排版，用色区分「去同步」与普通空态。 */
@GlanceComposable
@Composable
private fun TimetableEmpty(
    title: String,
    subtitle: String,
    highlight: Boolean,
    modifier: GlanceModifier,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
            Text(
                text = title,
                style = TextStyle(
                    color = if (highlight) GlanceTheme.colors.primary
                    else GlanceTheme.colors.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Spacer(modifier = GlanceModifier.height(2.dp))
            Text(
                text = subtitle,
                style = textStyleSecondary(10.sp),
                maxLines = 1,
            )
        }
    }
}

