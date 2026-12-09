package com.union.campus.ui.screens.homework

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.union.campus.core.AppError
import com.union.campus.core.TimeText
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.XxtHomework
import com.union.campus.domain.XxtNotice
import com.union.campus.domain.XxtHomeworkRules
import com.union.campus.domain.XxtHomeworkSnapshot
import com.union.campus.ui.common.GoLoginButton
import com.union.campus.ui.common.UiState
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.formatUpdatedAt
import com.union.campus.ui.common.openExternalLink
import com.union.campus.ui.common.pageWidth
import com.union.campus.ui.prism.GroupDivider
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismChip
import com.union.campus.ui.prism.PrismCorner
import com.union.campus.ui.prism.PrismErrorState
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismLoadingBlock
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismScreenState
import com.union.campus.ui.prism.PrismMotion
import com.union.campus.ui.prism.PrismNoticeBanner
import com.union.campus.ui.prism.PrismNoticeTone
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismSkeletonList
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.PrismStatus
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.PrismTextRole
import com.union.campus.ui.prism.SectionHeader
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.bodyStyle
import com.union.campus.ui.prism.caption1Style
import com.union.campus.ui.prism.caption2Style
import com.union.campus.ui.prism.color
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.prismEdge
import com.union.campus.ui.prism.prismShape
import com.union.campus.ui.prism.prismTextMuted
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.ui.prism.surfaceColorOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/**
 * 学习通作业提醒：未交清单按截止压力排序，倒计时分级配色沿用语义状态色。
 *
 * 页面只消费仓库缓存/同步结果；登录在独立页面完成，未绑定时这里只做引导。
 */
@Composable
fun HomeworkScreen(
    onBack: () -> Unit,
    onLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val repo = ServiceLocator.xxtRepository
    val messenger = LocalPrismMessenger.current
    val scope = rememberCoroutineScope()
    val motion = rememberPrismMotion()

    var bound by remember { mutableStateOf(repo.isBound()) }
    var screen by remember { mutableStateOf(PrismScreenState<XxtHomeworkSnapshot>()) }
    var progress by remember { mutableStateOf("") }
    var showAll by rememberSaveable { mutableStateOf(false) }

    fun load(refresh: Boolean) {
        if (screen.refreshing) return
        if (!repo.isBound()) {
            bound = false
            screen = screen.withPhase(UiState.Empty("未绑定学习通"))
            return
        }
        bound = true
        screen = screen.withRefreshing(true)
        progress = if (refresh) "正在同步作业…" else ""
        scope.launch {
            try {
                val snapshot = repo.snapshot(refresh)
                val reason = snapshot.errors.firstOrNull()?.substringAfter("：", "")?.ifBlank { null }
                val allFailed = snapshot.items.isEmpty() &&
                    snapshot.errors.isNotEmpty() &&
                    snapshot.errors.size >= snapshot.courseCount.coerceAtLeast(1)
                screen = when {
                    snapshot.items.isNotEmpty() -> screen.withPhase(UiState.Ready(snapshot, snapshot.syncedAt))
                    allFailed -> screen.withPhase(UiState.Failed(reason ?: "作业同步失败"))
                    else -> screen.withPhase(UiState.Empty("课程里还没有作业"))
                }
                if (refresh) {
                    val failed = snapshot.errors.size
                    if (failed == 0) {
                        messenger.success("作业已同步")
                    } else {
                        messenger.info(
                            "同步结束 · ${failed} 条同步错误" +
                                (reason?.let { "（$it）" } ?: ""),
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: AppError.AuthExpired) {
                bound = repo.isBound()
                screen = screen.withPhase(UiState.Failed(e.userMessage, isAuth = true))
            } catch (e: AppError) {
                screen = screen.withPhase(UiState.Failed(e.userMessage))
            } catch (e: Exception) {
                screen = screen.withPhase(UiState.Failed("作业同步失败"))
            } finally {
                screen = screen.withRefreshing(false)
                progress = ""
            }
        }
    }

    // 从登录页返回时重新读绑定状态（首次进入同样由 ON_RESUME 触发）。
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { load(refresh = false) }

    UnionScreenScaffold(
        title = "学习通作业",
        onBack = onBack,
        subtitle = if (bound) null else "未绑定账号",
        actions = {
            if (bound) {
                PrismRefreshButton(
                    refreshing = screen.refreshing,
                    contentDescription = "同步作业",
                    onClick = { load(refresh = true) },
                )
            }
        },
        modifier = modifier,
    ) { padding ->
        Crossfade(
            targetState = screen.phase,
            modifier = Modifier.fillMaxSize(),
            animationSpec = motion.tween(PrismMotion.Quick),
            label = "homework-state",
        ) { s ->
            when {
                !bound -> BindHomeworkCard(
                    onLogin = onLogin,
                    modifier = Modifier.padding(padding),
                )
                s is UiState.Loading -> PrismSkeletonList(
                    rows = 5,
                    modifier = Modifier.padding(padding).padding(horizontal = 16.dp),
                )
                s is UiState.Failed -> {
                    Column(
                        Modifier.fillMaxSize().padding(padding),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        PrismErrorState(
                            message = s.message,
                            onRetry = { load(refresh = true) },
                        )
                        if (s.isAuth) {
                            GoLoginButton(onClick = onLogin, text = "重新登录学习通")
                        }
                    }
                }
                else -> HomeworkReadyContent(
                    snapshot = (s as? UiState.Ready)?.data ?: XxtHomeworkSnapshot(),
                    showAll = showAll,
                    syncing = screen.refreshing,
                    progress = progress,
                    onShowAllChange = { showAll = it },
                    modifier = Modifier.padding(padding),
                )
            }
        }
    }
}

/** 未绑定：一张卡说明用途并给出绑定动作。 */
@Composable
private fun BindHomeworkCard(onLogin: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .pageWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PrismCard(
            modifier = Modifier.fillMaxWidth(),
            corner = PrismCorner.Xxl,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentPadding = PaddingValues(20.dp),
        ) {
            Text(
                "绑定后查看未交作业",
                style = MaterialTheme.typography.titleLarge,
                color = prismTextMuted(MaterialTheme.colorScheme.onPrimaryContainer),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "按截止时间列出未交作业，截止前提醒；只读，不改学习通数据。" +
                    "提醒需在「我的 → 提醒中心」开启总开关和作业提醒，并允许系统通知。",
                style = subheadlineStyle(),
                color = prismTextMuted(MaterialTheme.colorScheme.onPrimaryContainer),
            )
            Spacer(Modifier.height(16.dp))
            GoLoginButton(
                onClick = onLogin,
                text = "绑定学习通账号",
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** 一分钟的毫秒数：倒计时按分钟展示，时钟对齐到整分钟。 */
private const val MINUTE_MILLIS = 60_000L

/** 尾栏与标题并排时，标题至少还要留出的可读宽度（约 6 个汉字）。 */
private val HomeworkTitleMinWidth = 96.dp

/** Hero 文案与倒计时并排时，文案至少还要留出的可读宽度。 */
private val HomeworkHeroMinTitleWidth = 132.dp

/** Hero 文案与倒计时之间的间距：并排宽度判断必须把它算进去，否则标题比下限还窄。 */
private val HomeworkHeroTrailingGap = 12.dp

/** 徽标最小边长与水平内边距：宽度由文案决定，2.0 字号下不再裁切。 */
private val DeadlineBadgeMinSize = 44.dp
private val DeadlineBadgeHorizontalPadding = 8.dp

/** 行内除标题与日期之外的固定占用：左右内边距 16×2、徽标两侧间距 16×2、日期与箭头间距 4、箭头 16。 */
private val HomeworkRowFixedWidth = 16.dp * 2 + 16.dp * 2 + 4.dp + 16.dp

/**
 * 前台分钟级时钟：页面停留期间倒计时、紧急配色和截止分组都读同一个 `now`，
 * 因此跨过 6 小时线与截止时刻时它们会一起刷新。
 *
 * 只在 RESUMED 时走（退到后台即停，不占资源），每次对齐到下一个整分钟；
 * 回到前台先取一次真实时间，隔夜回来也不会继续用旧时间。
 */
@Composable
internal fun rememberHomeworkNow(): Long {
    val lifecycleOwner = LocalLifecycleOwner.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val current = System.currentTimeMillis()
                now = current
                delay(MINUTE_MILLIS - current % MINUTE_MILLIS)
            }
        }
    }
    return now
}

/**
 * 按当前字号与密度量出文字宽度（dp）。
 * 判断尾栏能否与标题并排时按真实占用算，而不是用固定 dp 阈值猜大字号下的宽度。
 */
@Composable
private fun measuredTextWidth(text: String, style: TextStyle, maxLines: Int = 1): Dp {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(text, style, density, maxLines) {
        with(density) {
            measurer.measure(
                text = text,
                style = style,
                maxLines = maxLines,
                softWrap = false,
            ).size.width.toDp()
        }
    }
}

/**
 * 顶部概览：未交数量 + 最紧急的一条，压力最大时换成 error 语义色。
 *
 * Hero 只认 `deadlineAt > now` 的未交作业：已过期的作业不再长期占住首屏，
 * 也不再用负的剩余时间去点亮紧急底色；过期项单独报数量，没有未来项时才
 * 退回到最近过期的那一条。倒计时是普通 Text，每分钟只换文字，不重播入场动画。
 */
@Composable
private fun HomeworkHero(
    snapshot: XxtHomeworkSnapshot,
    now: Long,
    syncing: Boolean,
    progress: String,
    modifier: Modifier = Modifier,
) {
    val pending = snapshot.pending
    val upcoming = pending.filter { it.deadlineAt > now }.minByOrNull { it.deadlineAt }
    val overdue = pending.filter { it.deadlineAt in 1L..now }
    val recentOverdue = overdue.maxByOrNull { it.deadlineAt }
    val hero = upcoming ?: recentOverdue
    val remain = upcoming?.let { XxtHomeworkRules.remainHours(it.deadlineAt, now) }
    // 只有还在未来的截止才算紧急；remain 为负说明已经过期，不再走 error 底色。
    val urgent = remain != null && remain > 0 && remain <= 6
    val content = prismTextMuted(
        if (urgent) MaterialTheme.colorScheme.onErrorContainer
        else MaterialTheme.colorScheme.onPrimaryContainer,
    )
    PrismCard(
        modifier = modifier.fillMaxWidth(),
        corner = PrismCorner.Xxl,
        containerColor = if (urgent) MaterialTheme.colorScheme.errorContainer
        else MaterialTheme.colorScheme.primaryContainer,
        contentPadding = PaddingValues(20.dp),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // 大字号下倒计时与日期会吃掉标题宽度：放不下时改成上下布局。
            // 间距也算进尾栏占用，否则标题只剩「下限 − 12dp」的可读宽度。
            val trailingWidth = if (hero != null) {
                heroTrailingWidth(hero.deadlineAt, now) + HomeworkHeroTrailingGap
            } else {
                0.dp
            }
            val sideBySide = hero != null && maxWidth - trailingWidth >= HomeworkHeroMinTitleWidth
            val summary: @Composable () -> Unit = {
                HomeworkHeroSummary(
                    pending = pending,
                    upcoming = upcoming,
                    recentOverdue = recentOverdue,
                    overdueCount = overdue.size,
                    hasErrors = snapshot.errors.isNotEmpty(),
                    content = content,
                )
            }
            if (sideBySide) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { summary() }
                    Spacer(Modifier.width(HomeworkHeroTrailingGap))
                    Column(horizontalAlignment = Alignment.End) {
                        HomeworkHeroDeadline(hero!!.deadlineAt, now, content)
                    }
                }
            } else {
                Column {
                    summary()
                    if (hero != null) {
                        Spacer(Modifier.height(8.dp))
                        HomeworkHeroDeadline(hero.deadlineAt, now, content)
                    }
                }
            }
        }
        if (syncing && progress.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(progress, style = footnoteStyle(), color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** 倒计时栏在并排布局下的实际宽度（取倒计时与截止日期两者较宽的一个）。 */
@Composable
private fun heroTrailingWidth(deadlineAt: Long, now: Long): Dp = maxOf(
    measuredTextWidth(XxtHomeworkRules.countdownText(deadlineAt, now), headlineStyle()),
    measuredTextWidth("截止 ${XxtHomeworkRules.formatDeadline(deadlineAt)}", footnoteStyle()),
)

/** Hero 左侧文案：数量、最紧急的一条、过期数量。空值不占行。 */
@Composable
private fun HomeworkHeroSummary(
    pending: List<XxtHomework>,
    upcoming: XxtHomework?,
    recentOverdue: XxtHomework?,
    overdueCount: Int,
    hasErrors: Boolean,
    content: Color,
) {
    Text(
        if (pending.isEmpty()) "暂无未交作业" else "未交 ${pending.size} 项",
        style = MaterialTheme.typography.titleLarge,
        color = content,
    )
    when {
        upcoming != null -> Text(
            "${upcoming.courseName} · ${upcoming.title}",
            style = subheadlineStyle(),
            color = content,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        recentOverdue != null -> Text(
            "最近过期 · ${recentOverdue.courseName} · ${recentOverdue.title}",
            style = subheadlineStyle(),
            color = content,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        pending.isNotEmpty() -> Text(
            "截止未知",
            style = subheadlineStyle(),
            color = content,
        )
        hasErrors -> Text(
            "部分内容未同步，结果可能不完整",
            style = subheadlineStyle(),
            color = content,
        )
    }
    if (overdueCount > 0) {
        Text(
            if (upcoming != null) "另有 $overdueCount 项已过期" else "已过期 $overdueCount 项",
            style = footnoteStyle(),
            color = content,
        )
    }
}

/** Hero 右侧（或下侧）的倒计时与截止时刻；普通 Text，不带动画。 */
@Composable
private fun HomeworkHeroDeadline(deadlineAt: Long, now: Long, content: Color) {
    Text(
        XxtHomeworkRules.countdownText(deadlineAt, now),
        style = headlineStyle(),
        color = content,
    )
    Text(
        "截止 ${XxtHomeworkRules.formatDeadline(deadlineAt)}",
        style = footnoteStyle(),
        color = content,
    )
}

@Composable
private fun HomeworkEmpty(
    snapshot: XxtHomeworkSnapshot,
    showAll: Boolean,
    modifier: Modifier = Modifier,
) {
    PrismCard(modifier = modifier) {
        Text(
            when {
                snapshot.items.isEmpty() -> "暂未同步到作业"
                !showAll -> "暂无未交作业"
                else -> "这里还没有作业"
            },
            style = headlineStyle(),
            color = PrismTextRole.Primary.color(),
        )
        if (snapshot.items.isEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                "同步作业查看结果。",
                style = footnoteStyle(),
                color = PrismTextRole.Secondary.color(),
            )
        }
    }
}

/**
 * 分组：按截止压力分桶，桶名本身就是信息，不做装饰性编号。
 *
 * [id] 是稳定 key，条数变化不会改变整组身份；条数只进展示标题。
 */
internal data class HomeworkGroup(
    val id: String,
    val title: String,
    val items: List<XxtHomework>,
)

/** 分桶定义：id 稳定，列表顺序就是展示顺序。 */
private val HomeworkBuckets = listOf(
    "due-24h" to "24 小时内",
    "due-3d" to "3 天内",
    "later" to "更晚",
    "unknown" to "截止未知",
    "overdue" to "已过期",
    "done" to "已交",
)

internal fun homeworkGroups(items: List<XxtHomework>, now: Long = System.currentTimeMillis()): List<HomeworkGroup> {
    val buckets = HomeworkBuckets.associateTo(
        LinkedHashMap<String, MutableList<XxtHomework>>(),
    ) { (id, _) -> id to mutableListOf() }
    items.forEach { item ->
        buckets.getValue(homeworkBucketId(item, now)) += item
    }
    return HomeworkBuckets.mapNotNull { (id, label) ->
        val list = buckets.getValue(id)
        if (list.isEmpty()) null else HomeworkGroup(
            id = id,
            title = "$label · ${list.size}",
            items = list.sortedBy { if (it.deadlineAt == 0L) Long.MAX_VALUE else it.deadlineAt },
        )
    }
}

/** 单条作业属于哪一桶：已交优先，截止未知不进时间桶。 */
private fun homeworkBucketId(item: XxtHomework, now: Long): String {
    val remain = XxtHomeworkRules.remainHours(item.deadlineAt, now)
    return when {
        item.done -> "done"
        item.deadlineAt <= 0L -> "unknown"
        remain != null && remain <= 0 -> "overdue"
        remain != null && remain <= 24 -> "due-24h"
        remain != null && remain <= 72 -> "due-3d"
        else -> "later"
    }
}

/**
 * 行尾紧凑日期：今天只给时刻，其余给月日；跨年必须带年份，
 * 否则明年 1 月的截止会显示成今年的同一天（TimeText 规则：日期需要带年份）。
 * 完整年月日与时刻留在展开详情里，窄屏和大字号下标题不会被一长串日期挤成零宽。
 */
internal fun compactDeadline(deadlineAt: Long, now: Long): String {
    if (deadlineAt <= 0L) return "截止未知"
    val zone = ZoneId.systemDefault()
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val date = Instant.ofEpochMilli(deadlineAt).atZone(zone).toLocalDate()
    return when {
        date == today -> TimeText.time(deadlineAt)
        date.year != today.year -> TimeText.date(deadlineAt)
        else -> TimeText.monthDay(deadlineAt)
    }
}

@Composable
private fun HomeworkRow(item: XxtHomework, expanded: Boolean, now: Long, onToggle: () -> Unit) {
    // 倒计时在徽标与顶部概览里已经各有一份，行尾只保留“什么时候截止”，
    // 副标题只留课程名，避免 “高等数学 · 截止 11-2…” 被 ellipsis 截断。
    val remain = XxtHomeworkRules.remainHours(item.deadlineAt, now)
    val trailingText = when {
        item.done -> null
        item.deadlineAt <= 0L -> "截止未知"
        else -> compactDeadline(item.deadlineAt, now)
    }
    val baseSubtitle = when {
        item.done && item.status.isNotBlank() -> listOfNotNull(
            item.courseName.takeIf { it.isNotBlank() },
            item.status,
        ).joinToString(" · ")
        item.courseName.isBlank() -> "课程名称未知"
        else -> item.courseName
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // 行尾完整年份 + 固定徽标并排会把标题压到接近零宽：先量出真实占用，
        // 剩余宽度不够最低可读标题时改成“时间在标题下方”的上下布局。
        val badgeWidth = maxOf(
            DeadlineBadgeMinSize,
            measuredTextWidth(
                deadlineBadgeLabel(item.deadlineAt, remain, item.done),
                caption2Style().copy(fontWeight = FontWeight.Bold),
            ) + DeadlineBadgeHorizontalPadding * 2,
        )
        val dateWidth = trailingText?.let { measuredTextWidth(it, footnoteStyle()) } ?: 0.dp
        val stacked = trailingText != null && item.deadlineAt > 0L &&
            maxWidth - HomeworkRowFixedWidth - badgeWidth - dateWidth < HomeworkTitleMinWidth
        PrismRow(
            title = item.title,
            // 上下布局把时间移到标题下方，用完整日期；并排布局才用紧凑日期。
            subtitle = if (stacked && item.deadlineAt > 0L) {
                "$baseSubtitle · ${XxtHomeworkRules.formatDeadline(item.deadlineAt)}"
            } else {
                baseSubtitle
            },
            leading = { DeadlineBadge(item, now) },
            onClick = onToggle,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // 已交的“已交”由左侧徽标表达，行尾不再重复。
                    if (trailingText != null && !stacked) {
                        Text(
                            text = trailingText,
                            style = footnoteStyle(),
                            color = when {
                                item.deadlineAt <= 0L -> PrismTextRole.Secondary.color()
                                (remain ?: 999.0) <= 6 -> PrismTextRole.Danger.color()
                                else -> PrismTextRole.Accent.color()
                            },
                            maxLines = 1,
                            softWrap = false,
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = PrismTextRole.Secondary.color(),
                        modifier = Modifier
                            .size(16.dp)
                            .rotate(if (expanded) 180f else 0f),
                    )
                }
            },
            subtitleMaxLines = if (stacked) 2 else 1,
            modifier = Modifier.semantics { stateDescription = if (expanded) "已展开" else "已收起" },
        )
    }
}

/** 行内展开详情：只陈列已有字段，空值不占行；链接沿用外部浏览器打开。 */
@Composable
private fun HomeworkExpandedDetail(item: XxtHomework) {
    val lines = buildList {
        if (item.courseName.isNotBlank()) add("课程：${item.courseName}")
        if (item.deadlineAt > 0L) {
            add("截止时间：${XxtHomeworkRules.formatDeadline(item.deadlineAt)}")
        }
        if (item.status.isNotBlank()) add("状态：${item.status}")
        if (item.questionCount > 0) add("共 ${item.questionCount} 题")
        if (item.fullScore.isNotBlank()) add("总分：${item.fullScore}")
        if (item.startRaw.isNotBlank()) add("开始时间：${item.startRaw}")
    }
    if (lines.isEmpty() && item.url.isBlank()) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        lines.forEach { line ->
            Text(
                text = line,
                style = footnoteStyle(),
                color = PrismTextRole.Secondary.color(),
            )
        }
        if (item.url.isNotBlank()) {
            PrismTextButton(onClick = { openExternalLink(item.url) }) {
                Text("在浏览器打开作业")
            }
        }
    }
}

/**
 * 倒计时徽标的分支文案。`remain` 的单位是小时，所以小于 1 小时必须换算成真实分钟，
 * 否则 30 分钟会被说成“不足 1 分钟”。抽出纯函数便于用真实时间边界核对。
 */
internal fun deadlineBadgeLabel(deadlineAt: Long, remainHours: Double?, done: Boolean): String {
    val minutesLeft = remainHours?.let { (it * 60).toInt() }
    return when {
        done -> "已交"
        deadlineAt <= 0L -> "未知"
        remainHours == null -> "未知"
        remainHours <= 0 -> "已截止"
        minutesLeft != null && minutesLeft < 1 -> "不足1分"
        remainHours < 1 -> "${minutesLeft}分钟"
        remainHours < 24 -> "${remainHours.toInt()}小时"
        else -> "${(remainHours / 24).toInt()}天"
    }
}

/** 徽标的读屏文案：数值单位必须和可见文字一致，并补“剩余”说明语境。 */
internal fun deadlineBadgeSpoken(deadlineAt: Long, remainHours: Double?, done: Boolean): String {
    val label = deadlineBadgeLabel(deadlineAt, remainHours, done)
    return when {
        label == "未知" -> "截止时间未知"
        label == "已交" -> "已提交"
        label == "已截止" -> "已过截止时间"
        label == "不足1分" -> "剩余不足 1 分钟"
        label.endsWith("分钟") -> "剩余 ${(remainHours ?: 0.0).times(60).toInt()} 分钟"
        label.endsWith("小时") -> "剩余 ${(remainHours ?: 0.0).toInt()} 小时"
        label.endsWith("天") -> "剩余 ${((remainHours ?: 0.0) / 24).toInt()} 天"
        else -> label
    }
}

/**
 * 倒计时徽标：最小 44dp 方块，宽度由文案决定，颜色只表达"还有多久"。
 * 固定 `size(44.dp)` 在 2.0 字号下会把“59分钟”“不足1分”裁掉，这里改成
 * `sizeIn(minWidth, minHeight)`，数值与单位始终完整。
 */
@Composable
private fun DeadlineBadge(item: XxtHomework, now: Long) {
    val remain = XxtHomeworkRules.remainHours(item.deadlineAt, now)
    val container = when {
        item.done -> MaterialTheme.colorScheme.surfaceContainerHighest
        item.deadlineAt <= 0L -> MaterialTheme.colorScheme.surfaceContainerHighest
        remain != null && remain <= 6 -> MaterialTheme.colorScheme.errorContainer
        remain != null && remain <= 24 -> PrismStatus.warningContainer()
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val content = when {
        item.done -> PrismTextRole.Secondary.color()
        item.deadlineAt <= 0L -> PrismTextRole.Secondary.color()
        remain != null && remain <= 6 -> prismTextMuted(MaterialTheme.colorScheme.onErrorContainer)
        remain != null && remain <= 24 -> PrismStatus.onWarningContainer()
        else -> prismTextMuted(MaterialTheme.colorScheme.onSecondaryContainer)
    }
    val label = deadlineBadgeLabel(item.deadlineAt, remain, item.done)
    Surface(
        shape = prismShape(12f),
        color = container,
        contentColor = content,
        modifier = Modifier
            .sizeIn(minWidth = DeadlineBadgeMinSize, minHeight = DeadlineBadgeMinSize)
            .semantics { stateDescription = deadlineBadgeSpoken(item.deadlineAt, remain, item.done) },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(
                horizontal = DeadlineBadgeHorizontalPadding,
                vertical = 6.dp,
            ),
        ) {
            Text(
                label,
                style = caption2Style().copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * 内容就绪态：概览卡 + 筛选 + 按截止压力分组。
 * 抽成独立组合函数，设备端测试可以直接渲染，不依赖仓库与网络。
 *
 * [now] 由 [rememberHomeworkNow] 提供（也可由测试直接注入），Hero、分组和行读同一个值。
 */
@Composable
internal fun HomeworkReadyContent(
    snapshot: XxtHomeworkSnapshot,
    showAll: Boolean,
    syncing: Boolean,
    progress: String,
    onShowAllChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    now: Long = rememberHomeworkNow(),
) {
    val visible = if (showAll) snapshot.items else snapshot.pending
    // 通知：未读在两种筛选下都要看得到；已读只在「全部」回看，避免「未交」被旧通知占位。
    val unreadNotices = snapshot.unreadNotices
    val visibleNotices = if (showAll) snapshot.notices else unreadNotices
    val motion = rememberPrismMotion()
    // 行内详情一次只展开一条（作业与通知共用）；换筛选、转屏后仍记得展开的是谁。
    var expandedKey by rememberSaveable { mutableStateOf<String?>(null) }
    // 间距改由每个条目自己给：分组内的作业行要首尾相连，不能再被列表级 spacedBy 拉开。
    val gap = Modifier.padding(bottom = PrismSpace.Item)
    LazyColumn(
        modifier = modifier.fillMaxSize().pageWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
    ) {
        item(key = "hero") {
            HomeworkHero(
                snapshot = snapshot,
                now = now,
                syncing = syncing,
                progress = progress,
                modifier = gap.animateItem(
                    fadeInSpec = motion.tween(PrismMotion.Quick),
                    placementSpec = motion.springSmooth(),
                    fadeOutSpec = motion.tween(PrismMotion.Fast),
                ),
            )
        }
        stickyHeader(key = "filters") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(top = 4.dp, bottom = PrismSpace.Item)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PrismChip(
                    label = "未交 ${snapshot.pendingCount}",
                    selected = !showAll,
                    onClick = { onShowAllChange(false) },
                )
                PrismChip(
                    label = "全部 ${snapshot.items.size}",
                    selected = showAll,
                    onClick = { onShowAllChange(true) },
                )
            }
        }
        if (snapshot.errors.isNotEmpty()) {
            item(key = "errors") {
                PrismNoticeBanner(
                    title = "${snapshot.errors.size} 条同步错误",
                    message = snapshot.errors.take(2).joinToString("；") +
                        if (snapshot.errors.size > 2) "；等" else "",
                    tone = PrismNoticeTone.Warning,
                    modifier = gap.animateItem(
                        fadeInSpec = motion.tween(PrismMotion.Quick),
                        placementSpec = motion.springSmooth(),
                        fadeOutSpec = motion.tween(PrismMotion.Fast),
                    ),
                )
            }
        }
        if (visible.isEmpty()) {
            item(key = "empty") {
                HomeworkEmpty(
                    snapshot = snapshot,
                    showAll = showAll,
                    modifier = gap.animateItem(
                        fadeInSpec = motion.tween(PrismMotion.Quick),
                        placementSpec = motion.springSmooth(),
                        fadeOutSpec = motion.tween(PrismMotion.Fast),
                    ),
                )
            }
        } else {
            // 分组头 + 逐条作业各自成为一个惰性条目：组内不再一次性组合全部作业，
            // 组 key 用稳定的 bucket id（条数只进标题），行 key 用作业主键。
            val groups = homeworkGroups(visible, now)
            groups.forEach { group ->
                item(key = "group-${group.id}", contentType = "homework-header") {
                    SectionHeader(
                        title = group.title,
                        modifier = Modifier
                            .padding(bottom = PrismSpace.Item)
                            .animateItem(
                                fadeInSpec = motion.tween(PrismMotion.Quick),
                                placementSpec = motion.springSmooth(),
                                fadeOutSpec = motion.tween(PrismMotion.Fast),
                            ),
                    )
                }
                itemsIndexed(
                    items = group.items,
                    key = { _, item -> item.key },
                    contentType = { _, _ -> "homework-row" },
                ) { index, item ->
                    val expanded = expandedKey == item.key
                    // 组内首尾相连：首行外圆角、中间直角，行间用 hairline 分隔，
                    // 与 ClassroomList 的惰性分组保持同一套几何。
                    val outer = PrismShapeRole.GroupOuter.dp
                    val top = if (index == 0) outer else 0.dp
                    val bottom = if (index == group.items.lastIndex) outer else 0.dp
                    Column(
                        modifier = Modifier
                            .animateItem(
                                fadeInSpec = motion.tween(PrismMotion.Quick),
                                placementSpec = motion.springSmooth(),
                                fadeOutSpec = motion.tween(PrismMotion.Fast),
                            )
                            .fillMaxWidth()
                            .padding(bottom = if (index == group.items.lastIndex) PrismSpace.Item else 0.dp)
                            .clip(
                                RoundedCornerShape(
                                    topStart = top,
                                    topEnd = top,
                                    bottomStart = bottom,
                                    bottomEnd = bottom,
                                ),
                            )
                            .background(surfaceColorOf(SurfaceLevel.Card))
                            .animateContentSize(motion.tween(PrismMotion.Quick)),
                    ) {
                        HomeworkRow(
                            item = item,
                            expanded = expanded,
                            now = now,
                            onToggle = {
                                expandedKey = if (expanded) null else item.key
                            },
                        )
                        if (expanded) {
                            HomeworkExpandedDetail(item)
                        }
                        if (index < group.items.lastIndex) {
                            GroupDivider()
                        }
                    }
                }
            }
        }
        // 「未交」下始终保留通知区：没有未读也要给出“暂无未读通知”；
        // 「全部」下只在确有通知时出现，已读随全部列出，避免空页多一块死区。
        if (!showAll || snapshot.notices.isNotEmpty()) {
            item(key = "notices") {
                PrismSection(
                    title = if (unreadNotices.isEmpty()) {
                        "学习通通知"
                    } else {
                        "学习通通知 · ${unreadNotices.size} 条未读"
                    },
                    modifier = gap.animateItem(
                        fadeInSpec = motion.tween(PrismMotion.Quick),
                        placementSpec = motion.springSmooth(),
                        fadeOutSpec = motion.tween(PrismMotion.Fast),
                    ),
                ) {
                    if (visibleNotices.isEmpty()) {
                        Text(
                            "暂无未读通知",
                            style = subheadlineStyle(),
                            color = PrismTextRole.Secondary.color(),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    } else {
                        PrismGroupedList(
                            modifier = Modifier
                                .prismEdge(prismShape(PrismShapeRole.GroupOuter))
                                .animateContentSize(motion.tween(PrismMotion.Quick)),
                        ) {
                            visibleNotices.take(5).forEach { notice ->
                                val noticeKey = "notice:${notice.noticeId}"
                                val expanded = expandedKey == noticeKey
                                Column(
                                    modifier = Modifier.animateContentSize(
                                        motion.tween(PrismMotion.Quick),
                                    ),
                                ) {
                                    NoticeRow(
                                        notice = notice,
                                        expanded = expanded,
                                        onToggle = {
                                            expandedKey = if (expanded) null else noticeKey
                                        },
                                    )
                                    if (expanded) {
                                        NoticeExpandedDetail(notice)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item(key = "updated") {
            Text(
                listOfNotNull(
                    formatUpdatedAt(snapshot.syncedAt).takeIf { it.isNotBlank() },
                    "${snapshot.courseCount} 门课程",
                ).joinToString(" · "),
                style = footnoteStyle(),
                color = PrismTextRole.Secondary.color(),
                modifier = Modifier.animateItem(
                    fadeInSpec = motion.tween(PrismMotion.Quick),
                    placementSpec = motion.springSmooth(),
                    fadeOutSpec = motion.tween(PrismMotion.Fast),
                ),
            )
        }
    }
}

/** 通知行：未读标出来，正文压成一行副标题；点击展开全文，再点收起。 */
@Composable
private fun NoticeRow(notice: XxtNotice, expanded: Boolean, onToggle: () -> Unit) {
    PrismRow(
        title = notice.title,
        subtitle = listOfNotNull(
            notice.sender.takeIf { it.isNotBlank() },
            formatNoticeTime(notice.publishTime).takeIf { it.isNotBlank() },
            // 展开后正文全文由详情区承担，副标题不再重复截断预览。
            notice.content.take(48).takeIf { it.isNotBlank() && !expanded },
        ).joinToString(" · "),
        leading = { IconBadge(Icons.Rounded.Notifications) },
        onClick = onToggle,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!notice.read) {
                    Text(
                        "未读",
                        style = footnoteStyle(),
                        color = PrismTextRole.Accent.color(),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = PrismTextRole.Secondary.color(),
                    modifier = Modifier
                        .size(16.dp)
                        .rotate(if (expanded) 180f else 0f),
                )
            }
        },
        subtitleMaxLines = if (expanded) 1 else 2,
        modifier = Modifier.semantics { stateDescription = if (expanded) "已展开" else "已收起" },
    )
}

/** 通知展开详情：全文 + 发送者/时间，空值不占行；正文只陈列学习通给出的原文。 */
@Composable
private fun NoticeExpandedDetail(notice: XxtNotice) {
    val lines = buildList {
        if (notice.sender.isNotBlank()) add("发送者：${notice.sender}")
        formatNoticeTime(notice.publishTime).takeIf { it.isNotBlank() }?.let { add("时间：$it") }
        if (notice.read) add("状态：已读")
    }
    if (lines.isEmpty() && notice.content.isBlank()) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        lines.forEach { line ->
            Text(
                text = line,
                style = footnoteStyle(),
                color = PrismTextRole.Secondary.color(),
            )
        }
        if (notice.content.isNotBlank()) {
            Text(
                notice.content,
                style = subheadlineStyle(),
                color = PrismTextRole.Primary.color(),
            )
        }
    }
}

/** completeTime 是毫秒时间戳；解析不了就原样留空，不猜时间。 */
private fun formatNoticeTime(raw: String): String {
    val millis = raw.toLongOrNull() ?: return ""
    return TimeText.dateTime(millis)
}
