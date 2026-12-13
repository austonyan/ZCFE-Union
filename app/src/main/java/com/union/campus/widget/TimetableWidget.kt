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
 * 结构：顶部「今天 · 周五」+ 周次；下方每节课一张圆角内卡：
 * 开始时间（窄列）· 彩色 accent 条 · 课程名 + 「节次 · 地点 · 老师」；
 * 正在上的课整行带色调高亮，右侧提示「距下课 N 分钟」。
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
    // 行序已在快照里排成当前→剩余→明天首课，这里截取前面几行，当前课恒在首行不被截掉；
    // 行数不够且明天无课/未同步时，末行留给明天占位文案。
    val maxRows = when {
        size.height >= 175.dp -> 4
        size.height >= 125.dp -> 3
        else -> 2
    }
    val shown = courses.visibleItems(maxRows)
    val overflow = (courses.items.size - shown.size).coerceAtLeast(0)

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
                courses.items.isNotEmpty() -> Column(
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                ) {
                    shown.forEachIndexed { index, course ->
                        CourseRow(course = course, accentIndex = index)
                        if (index != shown.lastIndex || courses.reservesTomorrowRow(maxRows)) {
                            Spacer(modifier = GlanceModifier.height(4.dp))
                        }
                    }
                    if (courses.reservesTomorrowRow(maxRows)) {
                        TomorrowMessageRow(text = courses.tomorrowMessage.orEmpty())
                    }
                }
                !courses.hasCache -> TimetableEmpty(
                    title = "打开应用同步课表",
                    highlight = true,
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                )
                courses.tomorrowMessage != null -> TimetableEmpty(
                    title = courses.tomorrowMessage,
                    highlight = false,
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                )
                else -> TimetableEmpty(
                    title = "今天没有课",
                    highlight = false,
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                )
            }
        }
    }
}

/** 顶部：左侧「今天 · 周五」，右侧周次（折叠了课时补一句「+N」）。 */
@GlanceComposable
@Composable
private fun TimetableHeader(day: Int, weekText: String, overflow: Int) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        Text(
            text = "今天 · ${weekDayShort(day)}",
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
                // 明天行在副行首段带「明天 · 周X」前缀（写日期前缀而非相对倒计时，文案不过期）；
                // 课程名保持优先宽度，截断先吃副行尾段。
                text = if (course.isTomorrow) {
                    listOf(course.dayLabel, courseSubtitle(course))
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                } else {
                    courseSubtitle(course)
                },
                style = textStyleSecondary(9.sp),
                maxLines = 1,
            )
        }
        if (course.isCurrent) {
            Spacer(modifier = GlanceModifier.width(4.dp))
            Text(
                text = formatWidgetRemainingMinutes(course.remainingMinutes),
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

/**
 * 明天占位行（明天没有课 / 明天课表未同步）：与课程行同高同底，文案与今天页一致，
 * 只在今天的行没占满高度时出现。不写「X 分钟后」类相对量（30 分钟刷新周期后会过期）。
 */
@GlanceComposable
@Composable
private fun TomorrowMessageRow(text: String) {
    Box(
        modifier = GlanceModifier
            .fillMaxWidth()
            .height(34.dp)
            .background(ImageProvider(R.drawable.widget_card_bg))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = textStyleSecondary(10.sp, FontWeight.Medium),
            maxLines = 1,
        )
    }
}

/** 空态：无缓存 / 今天无课共用一个居中排版，用色区分「去同步」与普通空态。 */
@GlanceComposable
@Composable
private fun TimetableEmpty(
    title: String,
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
        }
    }
}

