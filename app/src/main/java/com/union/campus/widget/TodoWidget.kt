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
 * 今日待办小组件（Glance，target 4x2）。
 *
 * 数据走 [WidgetDataLoader] 只读缓存里的纯缓存待办口径
 * （`TodoRepository.cachedTodos`：考试倒计时 / 学业落后 / 低电费 / 学习通作业，
 * 与今天页同一套提醒开关和过期过滤），组合阶段不发起任何网络请求。
 * 每行点击直达待办来源页（深链取自待办本身）；没有待办时如实显示「暂无待办」。
 */
class TodoWidget : GlanceAppWidget() {

    /** 两档尺寸与今天课表一致：4x2 标准宽卡 / 收窄后的 3x2 左右；组合时按实际高度决定显示几条待办。 */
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
                TodoRoot(snapshot, LocalSize.current, LocalContext.current)
            }
        }
    }
}

@GlanceComposable
@Composable
private fun TodoRoot(snapshot: WidgetSnapshot, size: DpSize, context: Context) {
    // 每条待办行固定 34dp（与课程行同高）：148dp 的 4x2 放 3 条，110dp 的 3x2 放 2 条。
    val maxRows = if (size.height >= 135.dp) 3 else 2
    val shown = snapshot.visibleTodos(maxRows)
    val overflow = snapshot.todoOverflow(maxRows)

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_root_bg))
            .padding(8.dp),
    ) {
        Column(modifier = GlanceModifier.fillMaxSize()) {
            TodoHeader(total = snapshot.todos.size, overflow = overflow)
            Spacer(modifier = GlanceModifier.height(4.dp))
            if (shown.isEmpty()) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .clickable(deepLinkAction(context, DEEP_LINK_TODAY)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "暂无待办",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                }
            } else {
                Column(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                    shown.forEachIndexed { index, todo ->
                        TodoRow(todo = todo, context = context)
                        if (index != shown.lastIndex) {
                            Spacer(modifier = GlanceModifier.height(4.dp))
                        }
                    }
                }
            }
        }
    }
}

/** 顶部：左侧「待办」，右侧在放不下时提示总数（不静默截掉）。 */
@GlanceComposable
@Composable
private fun TodoHeader(total: Int, overflow: Int) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        Text(
            text = "待办",
            style = TextStyle(
                color = GlanceTheme.colors.onSurfaceVariant,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
        )
        Spacer(modifier = GlanceModifier.defaultWeight())
        if (overflow > 0) {
            Text(
                text = "共 $total 条",
                style = textStyleSecondary(11.sp, FontWeight.Medium),
                maxLines = 1,
            )
        }
    }
}

/** 一条待办：彩色 accent 条 · 标题 + 副行（来源说明 · 截止日），点击直达来源页。 */
@GlanceComposable
@Composable
private fun TodoRow(todo: WidgetTodo, context: Context) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .height(34.dp)
            .background(ImageProvider(R.drawable.widget_card_bg))
            .clickable(deepLinkAction(context, todo.deepLink))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) {
        Box(
            modifier = GlanceModifier
                .width(3.dp)
                .height(24.dp)
                .background(ImageProvider(accentBarOf(todo.title))),
        ) { }
        Spacer(modifier = GlanceModifier.width(6.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = todo.title,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            val subtitle = listOf(todo.subtitle, todo.dueText)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = textStyleSecondary(9.sp),
                    maxLines = 1,
                )
            }
        }
    }
}
