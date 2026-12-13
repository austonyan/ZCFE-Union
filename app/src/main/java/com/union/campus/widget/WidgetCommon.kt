package com.union.campus.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.TextUnit
import androidx.glance.GlanceTheme
import androidx.glance.action.Action
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.color.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.TextStyle
import com.union.campus.MainActivity
import com.union.campus.R
import com.union.campus.ui.theme.DarkColors
import com.union.campus.ui.theme.LightColors
import com.union.campus.work.UnionNotifications
import java.util.Locale
import kotlin.math.abs

/**
 * 两个小组件共用的排版/文案/色条工具。
 *
 * 有意只放纯展示逻辑：不读仓库、不发起网络，保证 Glance 组合阶段足够轻。
 */

/** 次级文字样式：onSurfaceVariant（组合期取当前 GlanceTheme 语义色）。 */
@Composable
internal fun textStyleSecondary(size: TextUnit, weight: FontWeight? = null) =
    TextStyle(
        color = GlanceTheme.colors.onSurfaceVariant,
        fontSize = size,
        fontWeight = weight,
    )

/** 星期几短文案：1=周一 … 7=周日（课表小组件顶部「今天 · 周五」用）。 */
internal fun weekDayShort(day: Int): String =
    listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
        .getOrElse(day - 1) { "周一" }

/** 今日用量统一为「今日 X 度」；缺值明确显示未知，不伪装成更新时间。 */
internal fun formatWidgetTodayUse(todayUse: String): String =
    todayUse.trim().takeIf { it.isNotEmpty() }?.let { "今日 $it 度" } ?: "今日用量未知"

/** 当前课程剩余时间，与今日页采用相同的倒计时话术。 */
internal fun formatWidgetRemainingMinutes(minutes: Int): String =
    if (minutes > 0) "距下课 $minutes 分钟" else "距下课不足 1 分钟"

/** 秒数 → mm:ss（洗浴计时，超过 99 分钟仍按分钟数原样展示）。 */
internal fun formatSeconds(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return String.format(Locale.ROOT, "%02d:%02d", safe / 60, safe % 60)
}

/**
 * 课程色条：按课名 hash 稳定取冷色（teal / cyan / blue / indigo / violet / slate 循环），
 * 顺序对齐 App 内 PrismCourseColors 的六色冷色段（只读参照，不改该文件）。
 * teal 槽沿用既有绿色条、violet 槽沿用既有紫色条（均属冷色段，避免再增重复文件）；
 * 暖橙条本轮保留但不再引用，待后续死代码阶段裁定。
 * 用固定 drawable 而非运行期 tint，保证 Android 12 以下也有圆角且不依赖壁纸取色。
 */
internal fun accentBarOf(name: String): Int = when (abs(name.hashCode()) % 6) {
    0 -> R.drawable.widget_accent_green
    1 -> R.drawable.widget_accent_cyan
    2 -> R.drawable.widget_accent_blue
    3 -> R.drawable.widget_accent_indigo
    4 -> R.drawable.widget_accent_purple
    else -> R.drawable.widget_accent_slate
}

/** 课程副行：节次 · 地点 · 老师，空项自动省略（单行省略交给 Text）。 */
internal fun courseSubtitle(course: WidgetCourse): String =
    listOf(course.periodText, course.location, course.teacher)
        .filter { it.isNotBlank() }
        .joinToString(" · ")

/** 洗浴设备副行：设备名 · 区域名；都为空时给一句兜底文案。 */
internal fun showerDeviceArea(shower: WidgetShower): String =
    listOf(shower.deviceName, shower.areaName)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
        .ifBlank { "洗浴设备" }

// ---------------- 小组件共用：配色与点击跳转 ----------------

/**
 * 小组件配色：直接复用工程的 teal M3 语义色（浅/深两套，系统切换日夜时自动解析）。
 * 有意不跟壁纸动态取色——小组件要与启动图标保持同一品牌印象；App 内的动态取色
 * 只影响应用内主题，不影响桌面组件。
 */
internal val UnionWidgetColors: ColorProviders =
    androidx.glance.material3.ColorProviders(
        light = LightColors,
        dark = DarkColors,
    )

/** 与今天页待办/系统通知一致的深链目标（UnionApp.deepLink 消费端按此路由）。 */
internal const val DEEP_LINK_TIMETABLE = "timetable"
internal const val DEEP_LINK_ELECTRIC = "electric"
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
