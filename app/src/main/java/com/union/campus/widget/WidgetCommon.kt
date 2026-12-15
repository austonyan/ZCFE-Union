package com.union.campus.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceComposable
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProviders
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.union.campus.R
import com.union.campus.ui.theme.DarkColors
import com.union.campus.ui.theme.LightColors
import com.union.campus.work.DeepLinkIntents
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
 * teal 槽沿用既有绿色条、violet 槽沿用既有紫色条（均属冷色段，避免再增重复文件）。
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

/**
 * 构造一个「点开 MainActivity 落到对应页面」的点击动作。
 * Intent 构造转发 [DeepLinkIntents.widgetIntent]（与系统通知相同的 flags 与 extra，
 * 并带按 link 区分的 data URI）；data 差异见该工厂的说明。
 */
internal fun deepLinkAction(context: Context, link: String): Action =
    actionStartActivity(DeepLinkIntents.widgetIntent(context, link))

/** 组件页眉：标题（14sp Bold）+ 可选尾随说明（11sp Medium），均单行。 */
@GlanceComposable
@Composable
internal fun WidgetHeader(
    title: String,
    trailingText: String? = null,
    modifier: GlanceModifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        Text(
            text = title,
            style = TextStyle(
                color = GlanceTheme.colors.onSurfaceVariant,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
        Spacer(modifier = GlanceModifier.defaultWeight())
        if (trailingText != null) {
            Text(
                text = trailingText,
                style = textStyleSecondary(11.sp, FontWeight.Medium),
                maxLines = 1,
            )
        }
    }
}

/**
 * 组件列表行：可选开始时间窄列（34dp 宽、至多 2 行）+ 彩色 accent 条 + 标题列
 * （12sp Bold + 9sp 副行单行）+ 可选尾随说明（9sp primary）。
 *
 * 副行契约：[subtitle] 为 null 时不渲染副行 Text；非 null（包括空串）时照常渲染
 * 一行空 Text——空白省略与否由调用方决定，共享件不擅自省略。
 * [clickAction] 为 null 时行内不挂点击（整卡点击由调用方留在根容器上）。
 */
@GlanceComposable
@Composable
internal fun WidgetListRow(
    title: String,
    subtitle: String? = null,
    accentName: String,
    startText: String? = null,
    trailingText: String? = null,
    backgroundRes: Int = R.drawable.widget_card_bg,
    clickAction: Action? = null,
    modifier: GlanceModifier,
) {
    Row(
        modifier = modifier
            .height(34.dp)
            .background(ImageProvider(backgroundRes))
            .then(
                if (clickAction != null) GlanceModifier.clickable(clickAction)
                else GlanceModifier,
            )
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        if (startText != null) {
            Text(
                text = startText,
                style = textStyleSecondary(10.sp, FontWeight.Medium),
                maxLines = 2,
                modifier = GlanceModifier.width(34.dp),
            )
        }
        Box(
            modifier = GlanceModifier
                .width(3.dp)
                .height(24.dp)
                .background(ImageProvider(accentBarOf(accentName))),
        ) { }
        Spacer(modifier = GlanceModifier.width(6.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = title,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = textStyleSecondary(9.sp),
                    maxLines = 1,
                )
            }
        }
        if (trailingText != null) {
            Spacer(modifier = GlanceModifier.width(4.dp))
            Text(
                text = trailingText,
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
 * 小组件基类：统一「读快照 → 进主题 → 调 [WidgetContent]」的样板。
 * [LocalSize] / [LocalContext] 仍在 provideContent 内读取并以参数传入，
 * 与各组件原先的读取位置一致；子类只需实现 [WidgetContent]（含各自 sizeMode）。
 */
abstract class UnionGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetDataLoader.load()
        provideContent {
            GlanceTheme(colors = UnionWidgetColors) {
                WidgetContent(snapshot, LocalSize.current, LocalContext.current)
            }
        }
    }

    @GlanceComposable
    @Composable
    protected abstract fun WidgetContent(snapshot: WidgetSnapshot, size: DpSize, context: Context)
}
