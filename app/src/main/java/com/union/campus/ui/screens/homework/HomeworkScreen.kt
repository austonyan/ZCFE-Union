package com.union.campus.ui.screens.homework

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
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
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismChip
import com.union.campus.ui.prism.PrismCorner
import com.union.campus.ui.prism.PrismErrorState
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismLoadingBlock
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismMotion
import com.union.campus.ui.prism.PrismNoticeBanner
import com.union.campus.ui.prism.PrismNoticeTone
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismSkeletonList
import com.union.campus.ui.prism.PrismStatus
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.PrismTextRole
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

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
    var state by remember { mutableStateOf<UiState<XxtHomeworkSnapshot>>(UiState.Loading) }
    var syncing by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf("") }
    var showAll by rememberSaveable { mutableStateOf(false) }

    fun load(refresh: Boolean) {
        if (syncing) return
        if (!repo.isBound()) {
            bound = false
            state = UiState.Empty("未绑定学习通")
            return
        }
        bound = true
        syncing = true
        progress = if (refresh) "正在同步作业…" else ""
        scope.launch {
            try {
                val snapshot = repo.snapshot(refresh)
                val reason = snapshot.errors.firstOrNull()?.substringAfter("：", "")?.ifBlank { null }
                val allFailed = snapshot.items.isEmpty() &&
                    snapshot.errors.isNotEmpty() &&
                    snapshot.errors.size >= snapshot.courseCount.coerceAtLeast(1)
                state = when {
                    snapshot.items.isNotEmpty() -> UiState.Ready(snapshot, snapshot.syncedAt)
                    allFailed -> UiState.Failed(reason ?: "作业同步失败，请稍后重试")
                    else -> UiState.Empty("课程里还没有作业")
                }
                if (refresh) {
                    val failed = snapshot.errors.size
                    if (failed == 0) {
                        messenger.success("作业已同步")
                    } else {
                        messenger.info(
                            "同步完成 · ${failed} 条同步错误" +
                                (reason?.let { "（$it）" } ?: ""),
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: AppError.AuthExpired) {
                bound = repo.isBound()
                state = UiState.Failed(e.userMessage, isAuth = true)
            } catch (e: AppError) {
                state = UiState.Failed(e.userMessage)
            } catch (e: Exception) {
                state = UiState.Failed("同步失败，请稍后重试")
            } finally {
                syncing = false
                progress = ""
            }
        }
    }

    // 从登录页返回时重新读绑定状态（首次进入同样由 ON_RESUME 触发）。
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { load(refresh = false) }

    val snapshot = (state as? UiState.Ready)?.data
    val pending = snapshot?.pending.orEmpty()
    val nearest = pending.filter { it.deadlineAt > 0 }.minByOrNull { it.deadlineAt }

    UnionScreenScaffold(
        title = "学习通作业",
        onBack = onBack,
        subtitle = when {
            !bound -> "未绑定账号"
            pending.isNotEmpty() -> "未交 ${pending.size} 项" +
                (nearest?.let { " · 最近 ${XxtHomeworkRules.countdownText(it.deadlineAt)}" }.orEmpty())
            snapshot != null -> "暂无未交作业"
            else -> null
        },
        actions = {
            if (bound) {
                PrismRefreshButton(
                    refreshing = syncing,
                    contentDescription = "同步作业",
                    onClick = { load(refresh = true) },
                )
            }
        },
        modifier = modifier,
    ) { padding ->
        Crossfade(
            targetState = state,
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
                            hint = if (s.isAuth) "登录已失效，重新登录后可继续同步。" else "学习通或网络异常时也会这样。",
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
                    syncing = syncing,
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
                "登录后按截止时间列出未交作业，截止前提醒；只读，不改学习通数据。" +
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

/** 顶部概览：未交数量 + 最紧急的一条，压力最大时换成 error 语义色。 */
@Composable
private fun HomeworkHero(
    snapshot: XxtHomeworkSnapshot,
    syncing: Boolean,
    progress: String,
    modifier: Modifier = Modifier,
) {
    val pending = snapshot.pending
    val nearest = pending.filter { it.deadlineAt > 0 }.minByOrNull { it.deadlineAt }
    val remain = nearest?.let { XxtHomeworkRules.remainHours(it.deadlineAt) }
    val urgent = remain != null && remain <= 6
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (pending.isEmpty()) "暂无未交作业" else "未交 ${pending.size} 项",
                    style = MaterialTheme.typography.titleLarge,
                    color = content,
                )
                if (nearest != null) {
                    Text(
                        "${nearest.courseName} · ${nearest.title}",
                        style = subheadlineStyle(),
                        color = content,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                } else if (pending.isNotEmpty()) {
                    Text(
                        "截止时间未知",
                        style = subheadlineStyle(),
                        color = content,
                    )
                } else if (snapshot.errors.isNotEmpty()) {
                    Text(
                        "部分内容未同步，结果可能不完整",
                        style = subheadlineStyle(),
                        color = content,
                    )
                } else {
                    Text(
                        "当前没有未交作业 · ${formatUpdatedAt(snapshot.syncedAt)}",
                        style = subheadlineStyle(),
                        color = content,
                    )
                }
            }
            if (nearest != null) {
                Spacer(Modifier.width(12.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        XxtHomeworkRules.countdownText(nearest.deadlineAt),
                        style = headlineStyle(),
                        color = content,
                    )
                    Text(
                        "截止 ${XxtHomeworkRules.formatDeadline(nearest.deadlineAt)}",
                        style = footnoteStyle(),
                        color = content,
                    )
                }
            }
        }
        if (syncing && progress.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(progress, style = footnoteStyle(), color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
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
        Spacer(Modifier.height(4.dp))
        Text(
            when {
                snapshot.items.isEmpty() -> "同步作业查看结果；同步出错时，结果可能不完整。"
                !showAll -> "切到「全部」可以回看全部作业。"
                else -> "换个筛选条件试试。"
            },
            style = footnoteStyle(),
            color = PrismTextRole.Secondary.color(),
        )
    }
}

/** 分组：按截止压力分桶，桶名本身就是信息，不做装饰性编号。 */
internal data class HomeworkGroup(val title: String, val items: List<XxtHomework>)

internal fun homeworkGroups(items: List<XxtHomework>, now: Long = System.currentTimeMillis()): List<HomeworkGroup> {
    val buckets = linkedMapOf(
        "24 小时内" to mutableListOf<XxtHomework>(),
        "3 天内" to mutableListOf<XxtHomework>(),
        "更晚" to mutableListOf<XxtHomework>(),
        "截止未知" to mutableListOf<XxtHomework>(),
        "已过期" to mutableListOf<XxtHomework>(),
        "已交" to mutableListOf<XxtHomework>(),
    )
    items.forEach { item ->
        val remain = XxtHomeworkRules.remainHours(item.deadlineAt, now)
        val key = when {
            item.done -> "已交"
            item.deadlineAt <= 0L -> "截止未知"
            remain != null && remain <= 0 -> "已过期"
            remain != null && remain <= 24 -> "24 小时内"
            remain != null && remain <= 72 -> "3 天内"
            else -> "更晚"
        }
        buckets.getValue(key) += item
    }
    return buckets.mapNotNull { (title, list) ->
        if (list.isEmpty()) null else HomeworkGroup(
            title = "$title · ${list.size}",
            items = list.sortedBy { if (it.deadlineAt == 0L) Long.MAX_VALUE else it.deadlineAt },
        )
    }
}

@Composable
private fun HomeworkRow(item: XxtHomework, expanded: Boolean, onToggle: () -> Unit) {
    // 倒计时在徽标与顶部概览里已经各有一份，行尾只保留“什么时候截止”，
    // 副标题只留课程名，避免 “高等数学 · 截止 11-2…” 被 ellipsis 截断。
    val remain = XxtHomeworkRules.remainHours(item.deadlineAt)
    PrismRow(
        title = item.title,
        subtitle = when {
            item.done && item.status.isNotBlank() -> "${item.courseName} · ${item.status}"
            item.courseName.isBlank() -> "课程名称未知"
            else -> item.courseName
        },
        leading = { DeadlineBadge(item) },
        onClick = onToggle,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = when {
                        item.done -> "已交"
                        item.deadlineAt <= 0L -> "截止未知"
                        else -> XxtHomeworkRules.formatDeadline(item.deadlineAt)
                    },
                    style = footnoteStyle(),
                    color = when {
                        item.done || item.deadlineAt <= 0L -> PrismTextRole.Secondary.color()
                        (remain ?: 999.0) <= 6 -> PrismTextRole.Danger.color()
                        else -> PrismTextRole.Accent.color()
                    },
                    maxLines = 1,
                )
                Spacer(Modifier.width(4.dp))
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
        subtitleMaxLines = 1,
        modifier = Modifier.semantics { stateDescription = if (expanded) "已展开" else "已收起" },
    )
}

/** 行内展开详情：只陈列已有字段，空值不占行；链接沿用外部浏览器打开。 */
@Composable
private fun HomeworkExpandedDetail(item: XxtHomework) {
    val lines = buildList {
        if (item.courseName.isNotBlank()) add("课程：${item.courseName}")
        if (item.deadlineAt > 0L) {
            add(
                "截止时间：${XxtHomeworkRules.formatDeadline(item.deadlineAt)} · " +
                    XxtHomeworkRules.countdownText(item.deadlineAt),
            )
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

/** 倒计时徽标：形状固定 44dp，颜色只表达"还有多久"，与文字倒计时同一套语义。 */
@Composable
private fun DeadlineBadge(item: XxtHomework) {
    val remain = XxtHomeworkRules.remainHours(item.deadlineAt)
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
            .size(44.dp)
            .semantics { stateDescription = deadlineBadgeSpoken(item.deadlineAt, remain, item.done) },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = caption2Style().copy(fontWeight = FontWeight.Bold), maxLines = 1)
        }
    }
}

/**
 * 内容就绪态：概览卡 + 筛选 + 按截止压力分组。
 * 抽成独立组合函数，设备端测试可以直接渲染，不依赖仓库与网络。
 */
@Composable
internal fun HomeworkReadyContent(
    snapshot: XxtHomeworkSnapshot,
    showAll: Boolean,
    syncing: Boolean,
    progress: String,
    onShowAllChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val visible = if (showAll) snapshot.items else snapshot.pending
    // 通知：未读在两种筛选下都要看得到；已读只在「全部」回看，避免「未交」被旧通知占位。
    val unreadNotices = snapshot.unreadNotices
    val visibleNotices = if (showAll) snapshot.notices else unreadNotices
    val motion = rememberPrismMotion()
    // 行内详情一次只展开一条（作业与通知共用）；换筛选、转屏后仍记得展开的是谁。
    var expandedKey by rememberSaveable { mutableStateOf<String?>(null) }
    LazyColumn(
        modifier = modifier.fillMaxSize().pageWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "hero") {
            HomeworkHero(
                snapshot = snapshot,
                syncing = syncing,
                progress = progress,
                modifier = Modifier.animateItem(
                    fadeInSpec = motion.tween(PrismMotion.Quick),
                    placementSpec = motion.springSmooth(),
                    fadeOutSpec = motion.tween(PrismMotion.Fast),
                ),
            )
        }
        item(key = "filters") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .animateItem(
                        fadeInSpec = motion.tween(PrismMotion.Quick),
                        placementSpec = motion.springSmooth(),
                        fadeOutSpec = motion.tween(PrismMotion.Fast),
                    )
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
                    title = "有 ${snapshot.errors.size} 条同步错误",
                    message = snapshot.errors.take(2).joinToString("；") +
                        if (snapshot.errors.size > 2) "；等" else "",
                    tone = PrismNoticeTone.Warning,
                    modifier = Modifier.animateItem(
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
                    modifier = Modifier.animateItem(
                        fadeInSpec = motion.tween(PrismMotion.Quick),
                        placementSpec = motion.springSmooth(),
                        fadeOutSpec = motion.tween(PrismMotion.Fast),
                    ),
                )
            }
        } else {
            homeworkGroups(visible).forEach { group ->
                item(key = "group-${group.title}") {
                    PrismSection(
                        title = group.title,
                        modifier = Modifier.animateItem(
                            fadeInSpec = motion.tween(PrismMotion.Quick),
                            placementSpec = motion.springSmooth(),
                            fadeOutSpec = motion.tween(PrismMotion.Fast),
                        ),
                    ) {
                        PrismGroupedList(
                            modifier = Modifier
                                .prismEdge(prismShape(PrismShapeRole.GroupOuter))
                                .animateContentSize(motion.tween(PrismMotion.Quick)),
                        ) {
                            group.items.forEach { item ->
                                val expanded = expandedKey == item.key
                                Column(
                                    modifier = Modifier.animateContentSize(
                                        motion.tween(PrismMotion.Quick),
                                    ),
                                ) {
                                    HomeworkRow(
                                        item = item,
                                        expanded = expanded,
                                        onToggle = {
                                            expandedKey = if (expanded) null else item.key
                                        },
                                    )
                                    if (expanded) {
                                        HomeworkExpandedDetail(item)
                                    }
                                }
                            }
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
                        "学习通通知 · 暂无未读通知"
                    } else {
                        "学习通通知 · ${unreadNotices.size} 条未读"
                    },
                    modifier = Modifier.animateItem(
                        fadeInSpec = motion.tween(PrismMotion.Quick),
                        placementSpec = motion.springSmooth(),
                        fadeOutSpec = motion.tween(PrismMotion.Fast),
                    ),
                ) {
                    if (visibleNotices.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                "暂无未读通知",
                                style = subheadlineStyle(),
                                color = PrismTextRole.Secondary.color(),
                            )
                            Text(
                                "切到「全部」可以回看已读通知。",
                                style = footnoteStyle(),
                                color = PrismTextRole.Secondary.color(),
                            )
                        }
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
