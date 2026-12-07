package com.union.campus.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.TextUnit
import androidx.glance.GlanceTheme
import androidx.glance.text.FontWeight
import androidx.glance.text.TextStyle
import com.union.campus.R
import java.util.Locale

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

/** 星期几短文案：1=周一 … 7=周日（课表小组件顶部「今天 / 周五」用）。 */
internal fun weekDayShort(day: Int): String =
    listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
        .getOrElse(day - 1) { "周一" }

/** 秒数 → mm:ss（洗浴计时，超过 99 分钟仍按分钟数原样展示）。 */
internal fun formatSeconds(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return String.format(Locale.ROOT, "%02d:%02d", safe / 60, safe % 60)
}

/**
 * 课程色条：绿 / 蓝 / 橙 / 紫循环。
 * 用固定 drawable 而非运行期 tint，保证 Android 12 以下也有圆角且不依赖壁纸取色。
 */
internal fun accentBarOf(index: Int): Int = when (index % 4) {
    0 -> R.drawable.widget_accent_green
    1 -> R.drawable.widget_accent_blue
    2 -> R.drawable.widget_accent_orange
    else -> R.drawable.widget_accent_purple
}

/** 课程副行：节次 | 地点 | 老师，空项自动省略（单行省略交给 Text）。 */
internal fun courseSubtitle(course: WidgetCourse): String =
    listOf(course.periodText, course.location, course.teacher)
        .filter { it.isNotBlank() }
        .joinToString(" | ")

/** 洗浴设备副行：设备名 · 区域名；都为空时给一句兜底文案。 */
internal fun showerDeviceArea(shower: WidgetShower): String =
    listOf(shower.deviceName, shower.areaName)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
        .ifBlank { "洗浴设备" }