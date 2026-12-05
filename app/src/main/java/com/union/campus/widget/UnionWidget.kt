package com.union.campus.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceComposable
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.ColorFilter
import androidx.glance.color.ColorProviders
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
import androidx.glance.unit.ColorProvider
import com.union.campus.MainActivity
import com.union.campus.R
import com.union.campus.core.TimeText
import com.union.campus.ui.theme.DarkColors
import com.union.campus.ui.theme.LightColors
import com.union.campus.work.UnionNotifications

/**
 * 郑财校园桌面小组件（Glance）。
 *
 * 三个可点击信息区块：今天课表（→课表页）· 电费余额（→电费页）· 今天待办（→作业/考试页）。
 * 数据来自 [WidgetDataLoader] 的只读缓存装配，provideGlance 里不发起任何网络请求；
 * 没缓存时对应区块显示「打开 App 同步」空态，全部无缓存时整卡空态。
 *
 * 布局两档响应式（[SizeMode.Responsive]）：2x2 紧凑三行 / 3x2 及以上三栏，随宽度自适应。
 * 配色是 GlanceTheme 语义色（teal M3 浅/深两套跟随系统）；卡面用带日夜色资源的圆角
 * drawable 铺底，圆角在 Android 12 以下也能生效（cornerRadius 修饰符只在 12+ 有效）。
 *
 * 点击跳转复用系统通知的 deep link 机制：Intent 直带 [UnionNotifications.EXTRA_DEEP_LINK]，
 * MainActivity（onCreate/onNewIntent）写进 AppState 后由 UnionApp 落到对应页面。
 * Intent 按组件构造，不硬编码包名，debug 构建的 applicationIdSuffix（.debug）天然兼容。
 */
class UnionWidget : GlanceAppWidget() {

    /**
     * 两档布局断点：2x2（约 136dp 见方）与 4x2（约 284x148dp）。
     * 系统按实际尺寸取最近档位；组合时按 LocalSize.current 的宽度分支。
     */
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(136.dp, 136.dp),
            DpSize(284.dp, 148.dp),
        ),
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        // 组合前把数据备好；provideGlance 运行在 Glance 的 Worker 里，允许做磁盘 IO。
        val snapshot = WidgetDataLoader.load()
        provideContent {
            GlanceTheme(colors = UnionWidgetColors) {
                WidgetRoot(snapshot, LocalSize.current, LocalContext.current)
            }
        }
    }
}

/**
 * 小组件配色：直接复用工程的 teal M3 语义色（浅/深两套，系统切换日夜时自动解析）。
 * 有意不跟壁纸动态取色——小组件要与启动图标保持同一品牌印象；App 内的动态取色
 * 只影响应用内主题，不影响桌面组件。
 */
private val UnionWidgetColors: ColorProviders =
    androidx.glance.material3.ColorProviders(
        light = LightColors,
        dark = DarkColors,
    )

// ---------------- 根布局 ----------------

@GlanceComposable
@Composable
private fun WidgetRoot(snapshot: WidgetSnapshot, size: DpSize, context: Context) {
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_root_bg))
            .padding(10.dp),
    ) {
        if (snapshot.allEmpty) {
            EmptyAll(deepLinkAction(context, DEEP_LINK_TODAY))
        } else if (size.width >= 240.dp) {
            WideLayout(snapshot, context)
        } else {
            CompactLayout(snapshot, context)
        }
    }
}

/** 4x2 及以上：头部（周次/星期 + 更新时间）+ 课表 / 电费 / 待办三栏。 */
@GlanceComposable
@Composable
private fun WideLayout(snapshot: WidgetSnapshot, context: Context) {
    Column(modifier = GlanceModifier.fillMaxSize()) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Text(
                text = "${snapshot.weekText} · ${snapshot.dayText}",
                style = textStyleSecondary(11.sp, FontWeight.Medium),
                maxLines = 1,
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = "${TimeText.time(snapshot.updatedAt)} 更新",
                style = textStyleSecondary(10.sp),
                maxLines = 1,
            )
        }
        Spacer(modifier = GlanceModifier.height(8.dp))
        Row(modifier = GlanceModifier.fillMaxSize()) {
            Block(
                modifier = GlanceModifier.fillMaxSize().defaultWeight(),
                action = deepLinkAction(context, DEEP_LINK_TIMETABLE),
                content = { CourseContent(snapshot.courses) },
                footer = { CourseFooter(snapshot.courses) },
            )
            Spacer(modifier = GlanceModifier.width(8.dp))
            Block(
                modifier = GlanceModifier.fillMaxSize().defaultWeight(),
                action = deepLinkAction(context, DEEP_LINK_ELECTRIC),
                content = { ElectricContent(snapshot.electric) },
                footer = { ElectricFooter(snapshot.electric) },
            )
            Spacer(modifier = GlanceModifier.width(8.dp))
            Block(
                modifier = GlanceModifier.fillMaxSize().defaultWeight(),
                action = deepLinkAction(context, DEEP_LINK_TODOS),
                content = { TodoContent(snapshot.todos) },
                footer = { TodoFooter(snapshot.todos) },
            )
        }
    }
}

/** 2x2：三行紧凑排布，每行整体可点。 */
@GlanceComposable
@Composable
private fun CompactLayout(snapshot: WidgetSnapshot, context: Context) {
    Column(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        CompactRow(
            action = deepLinkAction(context, DEEP_LINK_TIMETABLE),
            icon = R.drawable.widget_ic_schedule,
            iconTint = GlanceTheme.colors.primary,
            primary = compactCourseTitle(snapshot.courses),
            secondary = compactCourseSub(snapshot.courses),
        )
        Spacer(modifier = GlanceModifier.height(6.dp))
        CompactRow(
            action = deepLinkAction(context, DEEP_LINK_ELECTRIC),
            icon = R.drawable.widget_ic_bolt,
            iconTint = GlanceTheme.colors.tertiary,
            primary = compactElectricTitle(snapshot.electric),
            secondary = compactElectricSub(snapshot.electric),
        )
        Spacer(modifier = GlanceModifier.height(6.dp))
        CompactRow(
            action = deepLinkAction(
                context,
                compactTodoDeepLink(snapshot.todos),
            ),
            icon = R.drawable.widget_ic_todo,
            iconTint = GlanceTheme.colors.secondary,
            primary = compactTodoTitle(snapshot.todos),
            secondary = compactTodoSub(snapshot.todos),
        )
    }
}

@GlanceComposable
@Composable
private fun CompactRow(
    action: Action,
    icon: Int,
    iconTint: ColorProvider,
    primary: String,
    secondary: String,
) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(ImageProvider(R.drawable.widget_card_bg))
            .clickable(action)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        Image(
            provider = ImageProvider(icon),
            contentDescription = null,
            modifier = GlanceModifier.height(16.dp).width(16.dp),
            colorFilter = ColorFilter.tint(iconTint),
        )
        Spacer(modifier = GlanceModifier.width(8.dp))
        Column {
            Text(
                text = primary,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
            if (secondary.isNotEmpty()) {
                Text(
                    text = secondary,
                    style = textStyleSecondary(10.sp),
                    maxLines = 1,
                )
            }
        }
    }
}

// ---------------- 三栏区块 ----------------

/**
 * 一张可点信息卡：统一卡面（圆角 drawable，日夜色资源）与内距。
 * [content] 从卡顶排起，[footer] 垫底（中间用 defaultWeight 撑开），都可选。
 */
@GlanceComposable
@Composable
private fun Block(
    modifier: GlanceModifier,
    action: Action,
    content: @GlanceComposable @Composable () -> Unit,
    footer: @GlanceComposable @Composable (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .background(ImageProvider(R.drawable.widget_card_bg))
            .clickable(action)
            .padding(10.dp),
    ) {
        content()
        Spacer(modifier = GlanceModifier.defaultWeight())
        footer?.invoke()
    }
}

@GlanceComposable
@Composable
private fun BlockHeader(icon: Int, label: String, tint: ColorProvider) {
    Row(verticalAlignment = Alignment.Vertical.CenterVertically) {
        Image(
            provider = ImageProvider(icon),
            contentDescription = null,
            modifier = GlanceModifier.height(14.dp).width(14.dp),
            colorFilter = ColorFilter.tint(tint),
        )
        Spacer(modifier = GlanceModifier.width(4.dp))
        Text(
            text = label,
            style = textStyleSecondary(11.sp, FontWeight.Medium),
            maxLines = 1,
        )
    }
}

// 课表区块

@GlanceComposable
@Composable
private fun CourseContent(courses: WidgetCourses) {
    BlockHeader(R.drawable.widget_ic_schedule, "今天课程", GlanceTheme.colors.primary)
    Spacer(modifier = GlanceModifier.height(6.dp))
    when {
        !courses.hasCache -> Text(
            text = "还没有数据",
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
        courses.current == null && courses.next == null -> Text(
            text = "今天没有课",
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
        else -> {
            val course = courses.current ?: courses.next!!
            Text(
                text = if (courses.current != null) "正在上" else "下一节",
                style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 10.sp),
                maxLines = 1,
            )
            Text(
                text = course.name,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 2,
            )
            Text(
                text = course.location.ifBlank { "教室待定" },
                style = textStyleSecondary(10.sp),
                maxLines = 1,
            )
            Text(
                text = "${course.startText}–${course.endText}",
                style = textStyleSecondary(10.sp),
                maxLines = 1,
            )
        }
    }
}

@GlanceComposable
@Composable
private fun CourseFooter(courses: WidgetCourses) {
    val hasCourse = courses.current != null || courses.next != null
    if (!courses.hasCache) {
        Text(
            text = "打开 App 同步",
            style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 10.sp),
            maxLines = 1,
        )
    } else if (hasCourse && courses.remainingCount > 0) {
        Text(
            text = "今天还有 ${courses.remainingCount} 节",
            style = textStyleSecondary(10.sp),
            maxLines = 1,
        )
    } else if (hasCourse) {
        Text(
            text = "今天没有更多课了",
            style = textStyleSecondary(10.sp),
            maxLines = 1,
        )
    }
}

// 电费区块

@GlanceComposable
@Composable
private fun ElectricContent(electric: WidgetElectric?) {
    BlockHeader(R.drawable.widget_ic_bolt, "电费余额", GlanceTheme.colors.tertiary)
    Spacer(modifier = GlanceModifier.height(6.dp))
    when {
        electric == null -> Text(
            text = "还没有数据",
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
        else -> {
            Text(
                text = "${electric.kwhText} 度",
                style = TextStyle(
                    color = if (electric.isLow) GlanceTheme.colors.error
                    else GlanceTheme.colors.onSurface,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Text(
                text = electric.roomName.ifBlank { "电费房间" },
                style = textStyleSecondary(10.sp),
                maxLines = 1,
            )
        }
    }
}

@GlanceComposable
@Composable
private fun ElectricFooter(electric: WidgetElectric?) {
    when {
        electric == null -> Text(
            text = "打开 App 同步",
            style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 10.sp),
            maxLines = 1,
        )
        electric.isLow -> Box(
            modifier = GlanceModifier.background(ImageProvider(R.drawable.widget_low_chip_bg)),
        ) {
            Text(
                text = "低于 ${electric.threshold} 度 · ${electric.updatedText} 更新",
                style = TextStyle(color = GlanceTheme.colors.onErrorContainer, fontSize = 10.sp),
                maxLines = 1,
                modifier = GlanceModifier.padding(horizontal = 6.dp, vertical = 3.dp),
            )
        }
        electric.todayUse.isNotBlank() -> Text(
            text = "今日已用 ${electric.todayUse} 度",
            style = textStyleSecondary(10.sp),
            maxLines = 1,
        )
        else -> Text(
            text = "${electric.updatedText} 更新",
            style = textStyleSecondary(10.sp),
            maxLines = 1,
        )
    }
}

// 待办区块

@GlanceComposable
@Composable
private fun TodoContent(todos: WidgetTodos) {
    BlockHeader(R.drawable.widget_ic_todo, "今天待办", GlanceTheme.colors.secondary)
    Spacer(modifier = GlanceModifier.height(6.dp))
    when {
        !todos.hasCache -> Text(
            text = "还没有数据",
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
        todos.items.isEmpty() -> Text(
            text = "今天没有待办",
            style = TextStyle(
                color = GlanceTheme.colors.onSurface,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
        else -> {
            Text(
                text = "${todos.items.size} 条待办",
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Spacer(modifier = GlanceModifier.height(2.dp))
            todos.items.take(2).forEach { todo ->
                Text(
                    text = todo.title,
                    style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 11.sp),
                    maxLines = 1,
                )
                Text(
                    text = todo.subtitle,
                    style = textStyleSecondary(10.sp),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.height(2.dp))
            }
        }
    }
}

@GlanceComposable
@Composable
private fun TodoFooter(todos: WidgetTodos) {
    val more = when {
        !todos.hasCache -> "打开 App 同步"
        todos.items.size > 2 -> "还有 ${todos.items.size - 2} 条…"
        else -> ""
    }
    if (more.isNotEmpty()) {
        Text(
            text = more,
            style = if (!todos.hasCache) TextStyle(color = GlanceTheme.colors.primary, fontSize = 10.sp)
            else textStyleSecondary(10.sp),
            maxLines = 1,
        )
    }
}

// ---------------- 紧凑布局文案 ----------------

private const val EMPTY_TEXT = "打开 App 同步"

private fun compactCourseTitle(courses: WidgetCourses): String = when {
    !courses.hasCache -> EMPTY_TEXT
    courses.current != null -> courses.current.name
    courses.next != null -> courses.next.name
    else -> "今天没有课"
}

private fun compactCourseSub(courses: WidgetCourses): String {
    val course = courses.current ?: courses.next
    return when {
        !courses.hasCache || course == null -> ""
        else -> "${course.startText} · ${course.location.ifBlank { "教室待定" }}"
    }
}

private fun compactElectricTitle(electric: WidgetElectric?): String = when {
    electric == null -> EMPTY_TEXT
    else -> "${electric.kwhText} 度"
}

private fun compactElectricSub(electric: WidgetElectric?): String = when {
    electric == null -> ""
    electric.isLow -> "低于 ${electric.threshold} 度，建议充值"
    else -> electric.roomName.ifBlank { "" }
}

private fun compactTodoTitle(todos: WidgetTodos): String = when {
    !todos.hasCache -> EMPTY_TEXT
    todos.items.isEmpty() -> "今天没有待办"
    todos.items.size == 1 -> todos.items.first().title
    else -> "${todos.items.size} 条待办"
}

private fun compactTodoSub(todos: WidgetTodos): String =
    if (todos.hasCache && todos.items.size > 1) todos.items.first().title else ""

/** 紧凑布局第三行点进第一条待办的来源页；没有待办进作业页。 */
private fun compactTodoDeepLink(todos: WidgetTodos): String =
    todos.items.firstOrNull()?.deepLink ?: DEEP_LINK_TODOS

/** 三块全空：整卡一个空态，点进 App。 */
@GlanceComposable
@Composable
private fun EmptyAll(action: Action) {
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .clickable(action),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
            Text(
                text = "打开 郑财校园",
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Spacer(modifier = GlanceModifier.height(2.dp))
            Text(
                text = "同步课表与生活数据",
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = 11.sp,
                ),
                maxLines = 1,
            )
        }
    }
}

// ---------------- 点击跳转 ----------------

/** 与今天页待办/系统通知一致的深链目标（UnionApp.deepLink 消费端按此路由）。 */
internal const val DEEP_LINK_TIMETABLE = "timetable"
internal const val DEEP_LINK_ELECTRIC = "electric"
internal const val DEEP_LINK_TODOS = "homework"
internal const val DEEP_LINK_TODAY = "today"

/**
 * 构造一个「点开 MainActivity 落到对应页面」的点击动作。
 * 与 [UnionNotifications.notify] 相同的 flags 与 extra；data URI 按 link 区分，
 * 避免多个 PendingIntent 因 filterEquals 相同被互相覆盖。
 */
internal fun deepLinkAction(context: Context, link: String): Action {
    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_SINGLE_TOP
        putExtra(UnionNotifications.EXTRA_DEEP_LINK, link)
        // data URI 按 link 区分，避免多个 PendingIntent 因 filterEquals 相同被互相覆盖
        data = Uri.Builder()
            .scheme("union")
            .authority("widget")
            .appendPath(link)
            .build()
    }
    return actionStartActivity(intent)
}

// ---------------- 文本样式与通用 ----------------

/** 次级文字样式：onSurfaceVariant（组合期取当前 GlanceTheme 语义色）。 */
@Composable
private fun textStyleSecondary(size: androidx.compose.ui.unit.TextUnit, weight: FontWeight? = null) =
    TextStyle(
        color = GlanceTheme.colors.onSurfaceVariant,
        fontSize = size,
        fontWeight = weight,
    )
