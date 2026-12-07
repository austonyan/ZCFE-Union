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
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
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
import androidx.glance.unit.ColorProvider
import com.union.campus.R

/**
 * 电费 + 洗浴生活速览小组件（Glance，target 3x2）。
 *
 * 两栏并排、各一张圆角卡：
 * - 左「电费」：余额 + 房间 + 低电 chip / 今日用量，点进电费页；
 * - 右「洗浴」：洗浴中计时 / 已预约倒计时 / 空闲三态，点进 App 今天页。
 *
 * 数据全部来自只读缓存与洗浴仓库内存态；钱包余额是网络接口，这里刻意不显示、不请求。
 */
class LifeWidget : GlanceAppWidget() {

    /** 3x2 标准宽卡与收窄尺寸两档；两栏按 weight 均分，窄屏也不破版。 */
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(110.dp, 110.dp),
            DpSize(220.dp, 148.dp),
        ),
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetDataLoader.load()
        provideContent {
            GlanceTheme(colors = UnionWidgetColors) {
                LifeRoot(snapshot, LocalContext.current)
            }
        }
    }
}

@GlanceComposable
@Composable
private fun LifeRoot(snapshot: WidgetSnapshot, context: Context) {
    Row(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_root_bg))
            .padding(8.dp),
    ) {
        ElectricCard(
            electric = snapshot.electric,
            modifier = GlanceModifier
                .fillMaxSize()
                .defaultWeight()
                .clickable(deepLinkAction(context, DEEP_LINK_ELECTRIC)),
        )
        Spacer(modifier = GlanceModifier.width(8.dp))
        ShowerCard(
            shower = snapshot.shower,
            modifier = GlanceModifier
                .fillMaxSize()
                .defaultWeight()
                .clickable(deepLinkAction(context, DEEP_LINK_TODAY)),
        )
    }
}

// ---------------- 电费栏 ----------------

@GlanceComposable
@Composable
private fun ElectricCard(electric: WidgetElectric?, modifier: GlanceModifier) {
    Column(
        modifier = modifier
            .background(ImageProvider(R.drawable.widget_card_bg))
            .padding(10.dp),
    ) {
        LifeCardHeader(
            icon = R.drawable.widget_ic_bolt,
            label = "电费",
            tint = GlanceTheme.colors.tertiary,
        )
        Spacer(modifier = GlanceModifier.height(5.dp))
        if (electric == null) {
            Text(
                text = "打开 App 同步",
                style = TextStyle(
                    color = GlanceTheme.colors.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = "同步电费后显示余额",
                style = textStyleSecondary(9.sp),
                maxLines = 2,
            )
        } else {
            Text(
                text = "${electric.kwhText} 度",
                style = TextStyle(
                    color = if (electric.isLow) GlanceTheme.colors.error
                    else GlanceTheme.colors.onSurface,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Text(
                text = electric.roomName.ifBlank { "电费房间" },
                style = textStyleSecondary(9.sp),
                maxLines = 1,
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            if (electric.isLow) {
                LowChip("低于 ${electric.threshold} 度")
                Spacer(modifier = GlanceModifier.height(3.dp))
            }
            when {
                electric.todayUse.isNotBlank() -> Text(
                    text = "今日已用 ${electric.todayUse} 度",
                    style = textStyleSecondary(9.sp),
                    maxLines = 1,
                )
                !electric.isLow -> Text(
                    text = "${electric.updatedText} 更新",
                    style = textStyleSecondary(9.sp),
                    maxLines = 1,
                )
            }
        }
    }
}

// ---------------- 洗浴栏 ----------------

@GlanceComposable
@Composable
private fun ShowerCard(shower: WidgetShower?, modifier: GlanceModifier) {
    Column(
        modifier = modifier
            .background(ImageProvider(R.drawable.widget_card_bg))
            .padding(10.dp),
    ) {
        when {
            shower?.inSession == true -> {
                LifeCardHeader(
                    icon = R.drawable.widget_ic_water,
                    label = "洗浴中",
                    tint = GlanceTheme.colors.primary,
                )
                Spacer(modifier = GlanceModifier.height(4.dp))
                Text(
                    text = formatSeconds(shower.elapsedSec),
                    style = TextStyle(
                        color = GlanceTheme.colors.primary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
                Text(
                    text = showerDeviceArea(shower),
                    style = textStyleSecondary(9.sp),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
                Text(
                    text = "进行中 · 点看详情",
                    style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 9.sp),
                    maxLines = 1,
                )
            }
            shower?.reserved == true -> {
                LifeCardHeader(
                    icon = R.drawable.widget_ic_water,
                    label = "已预约",
                    tint = GlanceTheme.colors.tertiary,
                )
                Spacer(modifier = GlanceModifier.height(4.dp))
                Text(
                    text = "剩 ${formatSeconds(shower.remainingSec)}",
                    style = TextStyle(
                        color = GlanceTheme.colors.tertiary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
                Text(
                    text = showerDeviceArea(shower),
                    style = textStyleSecondary(9.sp),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
                Text(
                    text = "请准时前往",
                    style = textStyleSecondary(9.sp),
                    maxLines = 1,
                )
            }
            else -> {
                LifeCardHeader(
                    icon = R.drawable.widget_ic_water,
                    label = "洗浴",
                    tint = GlanceTheme.colors.primary,
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                Text(
                    text = "未在洗浴",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
                Spacer(modifier = GlanceModifier.defaultWeight())
                Text(
                    text = "去洗浴页",
                    style = TextStyle(color = GlanceTheme.colors.primary, fontSize = 10.sp),
                    maxLines = 1,
                )
            }
        }
    }
}

// ---------------- 共用小件 ----------------

/** 卡头：图标 + 标题，两栏统一字号与 tint。 */
@GlanceComposable
@Composable
private fun LifeCardHeader(icon: Int, label: String, tint: ColorProvider) {
    Row(verticalAlignment = Alignment.Vertical.CenterVertically) {
        Image(
            provider = ImageProvider(icon),
            contentDescription = null,
            modifier = GlanceModifier.height(14.dp).width(14.dp),
            colorFilter = androidx.glance.ColorFilter.tint(tint),
        )
        Spacer(modifier = GlanceModifier.width(4.dp))
        Text(
            text = label,
            style = textStyleSecondary(11.sp, FontWeight.Medium),
            maxLines = 1,
        )
    }
}

/** 低电提示胶囊：errorContainer 圆角底 + onErrorContainer 文字。 */
@GlanceComposable
@Composable
private fun LowChip(text: String) {
    Box(
        modifier = GlanceModifier
            .background(ImageProvider(R.drawable.widget_low_chip_bg))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = TextStyle(
                color = GlanceTheme.colors.onErrorContainer,
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
            ),
            maxLines = 1,
        )
    }
}