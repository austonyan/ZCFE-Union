package com.union.campus.ui.screens.homework

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Bell
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.union.campus.navigation.HomeworkTarget
import com.union.campus.ui.common.GoLoginButton
import com.union.campus.ui.common.UiFailure
import com.union.campus.ui.common.UiFailureBanner
import com.union.campus.ui.common.UiState
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.canExpandPreview
import com.union.campus.ui.common.expansionStateLabel
import com.union.campus.ui.common.failWith
import com.union.campus.ui.common.formatUpdatedAt
import com.union.campus.ui.common.ExpandChevron
import com.union.campus.ui.common.openExternalLinkOrError
import com.union.campus.ui.common.pageWidth
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismChip
import com.union.campus.ui.prism.PrismCopy
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismMesh
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismRefreshContainer
import com.union.campus.ui.prism.PrismScreenState
import com.union.campus.ui.prism.PrismScreenStateContent
import com.union.campus.ui.prism.PrismMotionConfig
import com.union.campus.ui.prism.PrismNoticeBanner
import com.union.campus.ui.prism.PrismNoticeTone
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.LocalPrismBottomInset
import com.union.campus.ui.prism.PrismStatus
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.PrismTextRole
import com.union.campus.ui.prism.RefreshFeedbackMode
import com.union.campus.ui.prism.SkeletonCard
import com.union.campus.ui.prism.SkeletonChipRow
import com.union.campus.ui.prism.SkeletonPage
import com.union.campus.ui.prism.SkeletonRow
import com.union.campus.ui.prism.SkeletonTextLines
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.caption1Style
import com.union.campus.ui.prism.color
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.pageTitleStyle
import com.union.campus.ui.prism.prismShape
import com.union.campus.ui.prism.prismTextMuted
import com.union.campus.ui.prism.prismMeshText
import com.union.campus.ui.prism.rememberPrismMeshPainter
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.surfaceColorOf
import com.union.campus.ui.prism.subheadlineStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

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
    deepLink: String? = null,
    onDeepLinkConsumed: (String) -> Unit = {},
) {
    val repo = ServiceLocator.xxtRepository
    val messenger = LocalPrismMessenger.current
    val scope = rememberCoroutineScope()

    var bound by remember { mutableStateOf(repo.isBound()) }
    var screen by remember { mutableStateOf(PrismScreenState<XxtHomeworkSnapshot>()) }
    // 已有内容时的刷新失败提示：叠在 Ready 上，不把已读到的作业/通知整页清掉。
    var failure by remember { mutableStateOf<UiFailure?>(null) }
    var progress by remember { mutableStateOf("") }
    var showAll by rememberSaveable { mutableStateOf(false) }
    // 列表位置、展开项与通知“查看全部”都提到状态切换之外：同步成功后内容树复用，不回顶部。
    val contentState = rememberHomeworkContentState()
    var pendingLink by remember { mutableStateOf<String?>(null) }
    var firstResume by remember { mutableStateOf(true) }

    /** 失败落到状态上：有快照就保留 Ready 只叠横幅，没快照才整页 Failed。 */
    fun applyFailure(f: UiFailure) {
        val result = screen.phase.failWith(f)
        screen = screen.withPhase(result.state)
        failure = result.failure
    }

    fun load(refresh: Boolean) {
        if (screen.refreshing) return
        if (!repo.isBound()) {
            bound = false
            failure = null
            return
        }
        bound = true
        screen = screen.withRefreshing(true)
        progress = ""
        scope.launch {
            try {
                val snapshot = repo.snapshot(refresh, onProgress = { progress = it })
                val reason = snapshot.errors.firstOrNull()?.substringAfter("：", "")?.ifBlank { null }
                // 只要同步拿到结果就保留完整快照：没有作业也带着通知、课程数和同步时间进 Ready，
                // 空态由作业区与通知区各自判断；只有「完全无可展示结果且请求失败」才整页 Failed。
                val displayable = snapshot.items.isNotEmpty() || snapshot.notices.isNotEmpty()
                val allCoursesFailed = snapshot.errors.isNotEmpty() &&
                    snapshot.errors.size >= snapshot.courseCount.coerceAtLeast(1)
                screen = screen.withPhase(
                    if (!displayable && allCoursesFailed) {
                        UiState.Failed(reason ?: HomeworkSyncFailure)
                    } else {
                        UiState.Ready(snapshot, snapshot.syncedAt)
                    },
                )
                failure = null
                if (refresh) {
                    val failed = snapshot.errors.size
                    if (failed == 0) {
                        messenger.success("作业已同步")
                    } else {
                        messenger.warning(
                            "同步结束 · ${failed} 条同步错误" +
                                (reason?.let { "（$it）" } ?: ""),
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: AppError.AuthExpired) {
                bound = repo.isBound()
                applyFailure(UiFailure(e.userMessage, isAuth = true))
            } catch (e: AppError) {
                applyFailure(UiFailure(e.userMessage))
            } catch (e: Exception) {
                applyFailure(UiFailure(HomeworkSyncFailure))
            } finally {
                screen = screen.withRefreshing(false)
                progress = ""
            }
        }
    }

    // 系统通知由已落盘的快照生成。无论冷启动还是已在本页，先读最新缓存，
    // 即使另一来源过期或断网也能打开正文，找不到记录时回到相应列表。
    LaunchedEffect(deepLink) {
        if (deepLink != null) {
            bound = repo.isBound()
            if (!bound) {
                pendingLink = deepLink
                return@LaunchedEffect
            }
            val cached = withContext(Dispatchers.IO) { repo.cached() }
            if (cached != null) {
                screen = screen.withPhase(UiState.Ready(cached, cached.syncedAt))
                failure = null
            } else {
                load(refresh = false)
            }
        }
        pendingLink = deepLink
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        // 导航转场结束前可能已经定位并清空了深链，此时不再用另一来源的 TTL 发起整轮请求。
        if (!bound || (deepLink == null && (!firstResume || screen.data == null))) load(refresh = false)
        firstResume = false
    }

    UnionScreenScaffold(
        onBack = onBack,
        subtitle = if (bound) null else "未绑定学习通",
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
        if (!bound) {
            BindHomeworkCard(
                onLogin = onLogin,
                modifier = Modifier.padding(padding),
            )
        } else {
            // 按阶段类型设稳定 key 沿用 StateContent 内部 AnimatedContent：Ready → Ready 复用同一棵内容树，
            // 列表位置与展开项（见 contentState）都留在状态切换之外。
            PrismScreenStateContent(
                state = screen,
                modifier = Modifier.padding(padding),
                onRetry = { load(refresh = true) },
                authAction = { GoLoginButton(onClick = onLogin, text = "登录学习通") },
                loadingContent = {
                    Column(Modifier.fillMaxSize()) {
                        if (screen.refreshing && progress.isNotBlank()) {
                            HomeworkSyncProgress(
                                progress = progress,
                                modifier = Modifier.padding(horizontal = PrismSpace.Page, vertical = 8.dp),
                            )
                        }
                        HomeworkSkeleton()
                    }
                },
            ) { snapshot ->
                PrismRefreshContainer(
                    feedbackMode = if (bound) RefreshFeedbackMode.Toolbar else RefreshFeedbackMode.PullIndicator,
                    refreshing = screen.refreshing,
                    onRefresh = { load(refresh = true) },
                ) {
                    HomeworkReadyContent(
                        snapshot = snapshot,
                        showAll = showAll,
                        syncing = screen.refreshing,
                        progress = progress,
                        onShowAllChange = { showAll = it },
                        modifier = Modifier,
                        contentState = contentState,
                        deepLink = pendingLink?.takeIf { it == deepLink },
                        onDeepLinkConsumed = onDeepLinkConsumed,
                        failure = failure,
                        onRetry = { load(refresh = true) },
                        onLogin = onLogin,
                    )
                }
            }
        }
    }
}

/** 所有页面阶段共享的同步状态行：直接展示仓库阶段文案，不用静态提示代替真实进度。 */
@Composable
private fun HomeworkSyncProgress(
    progress: String,
    modifier: Modifier = Modifier,
    color: Color = PrismTextRole.Secondary.color(),
) {
    Text(
        text = progress,
        style = footnoteStyle(),
        color = color,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/**
 * 学习通加载骨架：贴合就绪态排版——顶部概览卡 → 作业筛选 chip（未交 / 全部）→
 * 作业分组头 + 三条作业行（左徽标 + 两行 + 右侧截止/状态）→ 通知分组头 + 未读/全部 chip +
 * 两条通知行（左图标 + 两行 + 尾部动作）。
 *
 * 横向边距与就绪态列表一致，由 [SkeletonPage] 默认补 PrismSpace.Page。
 */
@Composable
private fun HomeworkSkeleton(modifier: Modifier = Modifier) {
    SkeletonPage(modifier = modifier) {
        // 顶部概览卡（未交数量 + 最紧急一条）。
        SkeletonCard(height = 108.dp, corner = PrismShapeRole.Hero)
        // 作业筛选 chip：未交 / 全部。
        SkeletonChipRow(count = 2, chipWidth = 88.dp)
        // 作业分组：分组头 + 三条作业行。
        SkeletonTextLines(lines = 1)
        repeat(3) {
            SkeletonRow(leading = true, lines = 2, trailing = true)
        }
        // 通知区：分组头 + 未读/全部 chip + 两条通知行。
        SkeletonTextLines(lines = 1)
        SkeletonChipRow(count = 2, chipWidth = 88.dp)
        repeat(2) {
            SkeletonRow(leading = true, lines = 2, trailing = true)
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
            .verticalScroll(rememberScrollState())
            .padding(
                start = PrismSpace.Page,
                end = PrismSpace.Page,
                bottom = PrismSpace.Bottom + LocalPrismBottomInset.current,
            ),
        verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
    ) {
        HomeworkIntroCard(
            title = "绑定后查看未交作业",
            body = "按截止时间列出未交作业，截止前提醒；${HomeworkCopy.ReadOnly}${HomeworkCopy.Reminder}",
        ) {
            GoLoginButton(
                onClick = onLogin,
                text = "登录学习通",
                modifier = Modifier.fillMaxWidth(),
            )
        }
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
    val content = prismMeshText()
    PrismCard(
        modifier = modifier.fillMaxWidth(),
        corner = PrismShapeRole.Hero,
        containerColor = if (urgent) MaterialTheme.colorScheme.errorContainer
        else MaterialTheme.colorScheme.primaryContainer,
        contentPadding = PaddingValues(PrismSpace.CardHero),
        // 与 AcademicsScreen 学期主卡同一材质语言：Hero 卡叠一层低透明 Mesh 气韵，只补 mesh 不改底色。
        meshPainter = rememberPrismMeshPainter(alpha = PrismMesh.TextContainerAlpha),
    ) {
        val heroTitle = when {
            snapshot.homeworkNotSynced -> "作业尚未同步"
            pending.isEmpty() -> "暂无未交作业"
            else -> "未交 ${pending.size} 项"
        }
        val heroSubtitle: String? = when {
            nearest != null -> "${nearest.courseName} · ${nearest.title}"
            pending.isNotEmpty() -> "截止未知"
            snapshot.errors.isNotEmpty() -> "部分内容未同步，结果可能不完整。"
            else -> null
        }
        val largeFont = LocalDensity.current.fontScale >= 1.5f
        if (largeFont && nearest != null) {
            // 2.0× 大字号：右侧「截止 日期 时间」不参与 weight，会把标题列挤到只剩一两个字。
            // 改成纵向排列——标题/副标题各一行，倒计时与截止时间另起一行，标题拿到整行宽度。
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    heroTitle,
                    style = pageTitleStyle(),
                    color = content,
                )
                if (heroSubtitle != null) {
                    Text(
                        heroSubtitle,
                        style = subheadlineStyle(),
                        color = content,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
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
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        heroTitle,
                        style = pageTitleStyle(),
                        color = content,
                    )
                    if (heroSubtitle != null) {
                        Text(
                            heroSubtitle,
                            style = subheadlineStyle(),
                            color = content,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (nearest != null) {
                    Spacer(Modifier.width(PrismSpace.Item))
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
        }
        if (syncing && progress.isNotBlank()) {
            Spacer(Modifier.height(PrismSpace.Item))
            HomeworkSyncProgress(progress = progress, color = content)
        }
    }
}

private val XxtHomeworkSnapshot.homeworkNotSynced get() = homeworkSyncedAt == 0L && items.isEmpty()

@Composable
private fun HomeworkEmpty(
    snapshot: XxtHomeworkSnapshot,
    modifier: Modifier = Modifier,
) {
    PrismCard(modifier = modifier) {
        Text(
            // 作业区自己判断空态：同步成功但没有作业，和「未交已清空」不是同一件事。
            // 概览卡已展示当前状态，这里用中性引导标题，避免同屏复读「暂无未交作业」。
            when {
                snapshot.homeworkNotSynced -> "同步后在这里查看作业"
                snapshot.items.isEmpty() -> "课程里还没有作业"
                else -> "没有可显示的作业"
            },
            style = headlineStyle(),
            color = PrismTextRole.Primary.color(),
        )
        if (snapshot.items.isEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(
                if (snapshot.homeworkSyncedAt == 0L) {
                    "点右上角同步作业。"
                } else if (snapshot.errors.isEmpty()) {
                    "已同步课程，课程内暂无作业。"
                } else {
                    // errors 里同时可能有通知同步错误，不能一律说成「课程未同步」。
                    "部分内容未同步，结果可能不完整。"
                },
                style = footnoteStyle(),
                color = PrismTextRole.Secondary.color(),
            )
        }
    }
}

/** 分组：按截止压力分桶，桶名本身就是信息，不做装饰性编号。 */
internal data class HomeworkGroup(val key: String, val title: String, val items: List<XxtHomework>)

internal fun homeworkGroups(items: List<XxtHomework>, now: Long = System.currentTimeMillis()): List<HomeworkGroup> {
    val buckets = linkedMapOf(
        "24 小时内" to mutableListOf<XxtHomework>(),
        "3 天内" to mutableListOf<XxtHomework>(),
        "更晚" to mutableListOf<XxtHomework>(),
        "截止未知" to mutableListOf<XxtHomework>(),
        "已截止" to mutableListOf<XxtHomework>(),
        "已交" to mutableListOf<XxtHomework>(),
    )
    items.forEach { item ->
        val remain = XxtHomeworkRules.remainHours(item.deadlineAt, now)
        val key = when {
            item.done -> "已交"
            item.deadlineAt <= 0L -> "截止未知"
            remain != null && remain <= 0 -> "已截止"
            remain != null && remain <= 24 -> "24 小时内"
            remain != null && remain <= 72 -> "3 天内"
            else -> "更晚"
        }
        buckets.getValue(key) += item
    }
    return buckets.mapNotNull { (title, list) ->
        if (list.isEmpty()) null else HomeworkGroup(
            key = title,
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
    val deadlineText = when {
        item.done -> null
        item.deadlineAt <= 0L -> "截止未知"
        else -> "截止 ${XxtHomeworkRules.formatDeadline(item.deadlineAt)}"
    }
    val largeFont = LocalDensity.current.fontScale >= 1.5f
    // 2.0× 下「截止 日期 时间」+ 箭头 + 左侧 44dp 徽标会一起把标题挤到只剩一两个字：
    // 把截止信息移到副标题第二行（副标题允许两行），行尾只留箭头，标题拿到完整宽度。
    val subtitle = if (largeFont && deadlineText != null) {
        "${item.courseName.ifBlank { "课程名称未知" }} · $deadlineText"
    } else {
        item.courseName.ifBlank { "课程名称未知" }
    }
    PrismRow(
        title = item.title,
        subtitle = subtitle,
        modifier = Modifier.semantics { stateDescription = expansionStateLabel(expanded) },
        leading = { DeadlineBadge(item) },
        onClick = onToggle,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // 已交的“已交”由左侧徽标表达，行尾不再重复。
                if (!largeFont && deadlineText != null) {
                    Text(
                        text = deadlineText,
                        style = footnoteStyle(),
                        color = if (item.deadlineAt <= 0L) PrismTextRole.Secondary.color()
                        else if ((remain ?: 999.0) <= 6) PrismTextRole.Danger.color()
                        else PrismTextRole.Accent.color(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(4.dp))
                }
                ExpandChevron(expanded = expanded, exposeStateSemantics = false)
            }
        },
        subtitleMaxLines = if (largeFont) 2 else 1,
    )
}

/** 行内展开详情：只陈列已有字段，空值不占行；链接沿用外部浏览器打开。 */
@Composable
private fun HomeworkExpandedDetail(item: XxtHomework) {
    val messenger = LocalPrismMessenger.current
    val lines = buildList {
        if (item.courseName.isNotBlank()) add("课程：${item.courseName}")
        if (item.deadlineAt > 0L) {
            add("截止 ${XxtHomeworkRules.formatDeadline(item.deadlineAt)}")
        }
        if (item.status.isNotBlank()) add("状态：${item.status}")
        if (item.questionCount > 0) add("共 ${item.questionCount} 题")
        if (item.fullScore.isNotBlank()) add("总分：${item.fullScore} 分")
        if (item.startRaw.isNotBlank()) add("开始时间：${formatHomeworkStart(item.startRaw)}")
    }
    if (lines.isEmpty() && item.url.isBlank()) return
    HomeworkDetailBody(lines) {
        if (item.url.isNotBlank()) {
            PrismTextButton(
                onClick = {
                    openExternalLinkOrError(item.url, messenger, "无法打开作业页面")
                },
            ) {
                Text("在浏览器打开作业")
            }
        }
    }
}

/**
 * 分组内展开详情共用容器（作业/通知一致，P16）：行内边距对齐行内容，
 * 底部 [PrismSpace.Item]；条目间距 4dp（标题到副文同档）。
 */
@Composable
private fun HomeworkDetailBody(
    lines: List<String>,
    extra: @Composable () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = PrismSpace.RowHorizontal,
                end = PrismSpace.RowHorizontal,
                bottom = PrismSpace.Item,
            ),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        lines.forEach { line ->
            Text(
                text = line,
                style = footnoteStyle(),
                color = PrismTextRole.Secondary.color(),
            )
        }
        extra()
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
        minutesLeft != null && minutesLeft < 1 -> "不到 1 分钟"
        remainHours < 1 -> "$minutesLeft 分钟"
        remainHours < 24 -> "${remainHours.toInt()} 小时"
        else -> "${(remainHours / 24).toInt()} 天"
    }
}

/** 倒计时读屏直接复用可见标签，逐字一致；已交与未知状态保留原有说明。 */
internal fun deadlineBadgeSpoken(deadlineAt: Long, remainHours: Double?, done: Boolean): String {
    val label = deadlineBadgeLabel(deadlineAt, remainHours, done)
    return when {
        label == "未知" -> "截止时间未知"
        label == "已交" -> "已交"
        else -> label
    }
}

/** 倒计时徽标：最小宽 44dp（随文增宽、高至少 44dp），完整单位折行显示，颜色沿用倒计时语义。 */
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
    // 未知截止已由行尾或大字号副标题说明，避免重复读出左侧「未知」。
    // 徽标形态登记（P22/D7）：倒计时方角徽标用 PressedControl 半径，与账号胶囊、MetaChip 并存三档。
    Surface(
        shape = prismShape(PrismShapeRole.PressedControl),
        color = container,
        contentColor = content,
        modifier = Modifier
            .widthIn(min = 44.dp)
            .heightIn(min = 44.dp)
            .then(if (label == "未知") Modifier.clearAndSetSemantics {} else Modifier),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                style = caption1Style(),
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * 内容树的跨刷新状态：列表滚动位置、当前展开项、通知是否已展开全部。
 *
 * 三者都放在状态切换（StateContent 内部的 AnimatedContent）之外持有，同步成功时内容树被复用，
 * 不会把用户带回顶部，也不会收起正在阅读的作业/通知。
 */
@Stable
internal class HomeworkContentState(
    val listState: LazyListState,
    val expandedKey: MutableState<String?>,
    val noticesExpanded: MutableState<Boolean>,
    // 通知区独立的「未读 / 全部」筛选：与作业的「未交 / 全部」chip 解耦，互不牵连。
    val noticeShowAll: MutableState<Boolean>,
)

@Composable
internal fun rememberHomeworkContentState(): HomeworkContentState {
    val listState = rememberLazyListState()
    // 换筛选、转屏、刷新后仍记得展开的是哪一条。
    val expandedKey = rememberSaveable { mutableStateOf<String?>(null) }
    val noticesExpanded = rememberSaveable { mutableStateOf(false) }
    val noticeShowAll = rememberSaveable { mutableStateOf(false) }
    return remember(listState, expandedKey, noticesExpanded, noticeShowAll) {
        HomeworkContentState(listState, expandedKey, noticesExpanded, noticeShowAll)
    }
}

/** 通知预览条数：默认只铺这么多，剩下的靠「展开全部」一次展开，不做隐性截断。 */
private const val NoticePreviewLimit = 5
private const val HomeworkSyncFailure = "作业同步失败，请稍后重试"

/** 作业入口与登录页共用的说明文案，避免只读承诺和提醒路径漂移。 */
internal object HomeworkCopy {
    const val Reminder = "在「我的 → 提醒中心」开启总开关，分别选择作业或通知提醒，并允许系统通知。"
    const val ReadOnly = "只读同步，凭证仅存本机，不修改学习通数据。"
}

/**
 * 通知列表的可见条数：默认视图只预览 [NoticePreviewLimit] 条，
 * 「全部」筛选或用户点过「展开全部」后不再截断——7 条未读也全部可达。
 * 抽成纯函数，单测直接核对条数与剩余数量。
 */
internal fun previewNotices(
    notices: List<XxtNotice>,
    showAll: Boolean,
    expanded: Boolean,
): List<XxtNotice> = if (showAll || expanded) notices else notices.take(NoticePreviewLimit)

internal data class HomeworkLanding(
    val expandedKey: String? = null,
    val showAll: Boolean = false,
    val expandNotices: Boolean = false,
    val noticeSection: Boolean = false,
)

/** 已读/已交须切到「全部」。通知移出同步窗口时仍滚到通知区，作业消失则回页首。 */
internal fun homeworkLanding(snapshot: XxtHomeworkSnapshot, target: HomeworkTarget?): HomeworkLanding =
    when (target) {
        is HomeworkTarget.Notice -> {
            val notice = snapshot.notices.firstOrNull { it.noticeId == target.id }
            HomeworkLanding(
                expandedKey = notice?.let { "notice:${it.noticeId}" },
                showAll = notice?.read == true,
                expandNotices = snapshot.unreadNotices.indexOfFirst { it.noticeId == target.id } >= NoticePreviewLimit,
                noticeSection = true,
            )
        }
        is HomeworkTarget.Assignment -> {
            val item = snapshot.items.firstOrNull { it.key == target.key }
            HomeworkLanding(expandedKey = item?.key, showAll = item?.done == true)
        }
        null -> HomeworkLanding()
    }

/** 每个分组是一个 LazyColumn item，先让目标组进入组合，再按实测行顶对齐吸顶筛选栏下沿。 */
private class HomeworkAnchor {
    private val list = CompletableDeferred<LayoutCoordinates>()
    private val row = CompletableDeferred<LayoutCoordinates>()
    val listModifier = Modifier.onGloballyPositioned { list.complete(it) }
    val rowModifier = Modifier.onGloballyPositioned { row.complete(it) }

    suspend fun reveal(state: LazyListState, sectionIndex: Int) {
        state.scrollToItem(sectionIndex)
        val container = list.await()
        val target = row.await()
        // 等本帧布局完成再滚动，避免在 onGloballyPositioned 回调里触发同步重测。
        withFrameNanos { }
        if (!container.isAttached || !target.isAttached) return
        val y = container.localPositionOf(target, Offset.Zero).y
        val filtersHeight = state.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "filters" }?.size ?: 0
        state.scrollBy(y - filtersHeight)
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
    contentState: HomeworkContentState = rememberHomeworkContentState(),
    failure: UiFailure? = null,
    onRetry: (() -> Unit)? = null,
    onLogin: (() -> Unit)? = null,
    deepLink: String? = null,
    onDeepLinkConsumed: (String) -> Unit = {},
) {
    val landing = remember(deepLink, snapshot) {
        deepLink?.let { homeworkLanding(snapshot, HomeworkTarget.parse(it)) }
    }
    val anchor = remember(deepLink, snapshot) { if (landing != null) HomeworkAnchor() else null }
    // 作业筛选（未交/全部）：只由作业 chip 与「作业」深链决定，通知深链不再牵动作业列表。
    val homeworkShowAllFromLanding = landing?.takeIf { !it.noticeSection }?.showAll
    val all = homeworkShowAllFromLanding ?: showAll
    // 同步进度（progress）高频刷新的重组不应重算整表：仅当快照或筛选变化时重新分组/排序。
    val visible = remember(snapshot, all) { if (all) snapshot.items else snapshot.pending }
    val groups = remember(visible) { homeworkGroups(visible) }
    // 通知筛选（未读/全部）独立于作业 chip：作业 chip 只动作业列表，通知只看自己的切换。
    // 通知深链命中一条已读通知时把 contentState.noticeShowAll 临时切到「全部」，保证目标可见。
    val unreadNotices = remember(snapshot) { snapshot.unreadNotices }
    val noticeShowAllFromLanding = landing?.takeIf { it.noticeSection }?.showAll
    val noticeAll = noticeShowAllFromLanding ?: contentState.noticeShowAll.value
    val visibleNotices = if (noticeAll) snapshot.notices else unreadNotices
    // 「全部通知」下不再套预览上限；「未读」默认保留 5 条预览 + 展开入口。
    val noticesExpanded = landing?.expandNotices ?: contentState.noticesExpanded.value
    val renderedNotices = remember(visibleNotices, noticeAll, noticesExpanded) {
        previewNotices(visibleNotices, noticeAll, noticesExpanded)
    }
    val hiddenNoticeCount = visibleNotices.size - renderedNotices.size
    val canExpandNotices = canExpandPreview(visibleNotices.size, NoticePreviewLimit, noticeAll)
    val motion = rememberPrismMotion()
    // 同页换目标时直接测量最终高度，避免过渡中的预览高度限制滚动范围。
    val resize = if (anchor == null) Modifier.animateContentSize(motion.defaultSpatial()) else Modifier
    val expandedKey = if (landing != null) landing.expandedKey else contentState.expandedKey.value
    val activeFailure = failure
    LaunchedEffect(deepLink, anchor, activeFailure) {
        if (deepLink == null || landing == null || anchor == null) return@LaunchedEffect
        // 作业深链才动作业筛选；通知深链只动通知筛选与展开，避免再次把两块筛选绑在一起。
        if (landing.noticeSection) {
            contentState.noticeShowAll.value = landing.showAll
        } else {
            onShowAllChange(landing.showAll)
        }
        contentState.expandedKey.value = landing.expandedKey
        contentState.noticesExpanded.value = landing.expandNotices
        // 概览、筛选栏、可选的失败横幅和同步错误各占一个 item。空作业区仍占一项。
        val firstGroup = 2 + (if (activeFailure != null) 1 else 0) + (if (snapshot.errors.isNotEmpty()) 1 else 0)
        val groupIndex = groups.indexOfFirst { group -> group.items.any { it.key == landing.expandedKey } }
        try {
            when {
                landing.noticeSection -> anchor.reveal(contentState.listState, firstGroup + groups.size.coerceAtLeast(1))
                groupIndex >= 0 -> anchor.reveal(contentState.listState, firstGroup + groupIndex)
                else -> contentState.listState.scrollToItem(0)
            }
        } finally {
            // 用户手势可中断滚动，之后仍应能自行切筛选、收起详情。
            onDeepLinkConsumed(deepLink)
        }
    }
    LazyColumn(
        state = contentState.listState,
        modifier = modifier.fillMaxSize().pageWidth().then(anchor?.listModifier ?: Modifier),
        contentPadding = PaddingValues(
            start = PrismSpace.Page,
            end = PrismSpace.Page,
            bottom = PrismSpace.Bottom + LocalPrismBottomInset.current,
        ),
        verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
    ) {
        item(key = "hero") {
            HomeworkHero(
                snapshot = snapshot,
                syncing = syncing,
                progress = progress,
                modifier = homeworkAnimateItem(Modifier, motion),
            )
        }
        stickyHeader(key = "filters") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(surfaceColorOf(SurfaceLevel.Page))
                    .padding(vertical = 4.dp)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PrismChip(
                    label = if (snapshot.homeworkNotSynced) "未交" else "未交 ${snapshot.pendingCount}",
                    selected = !all,
                    onClick = { onShowAllChange(false) },
                )
                PrismChip(
                    label = if (snapshot.homeworkNotSynced) "全部" else "全部 ${snapshot.items.size}",
                    selected = all,
                    onClick = { onShowAllChange(true) },
                )
            }
        }
        // 刷新失败但内容还在：横幅叠在筛选下方，已读到的作业和通知一条都不丢。
        if (activeFailure != null) {
            item(key = "failure") {
                UiFailureBanner(
                    failure = activeFailure,
                    onRetry = onRetry,
                    onLogin = onLogin,
                    modifier = homeworkAnimateItem(Modifier, motion),
                )
            }
        }
        if (snapshot.errors.isNotEmpty()) {
            item(key = "errors") {
                PrismNoticeBanner(
                    title = "${snapshot.errors.size} 条同步错误",
                    message = buildString {
                        append(snapshot.errors.take(2).joinToString("；"))
                        if (snapshot.errors.size > 2) {
                            append("；还有 ${snapshot.errors.size - 2} 条错误")
                        }
                    },
                    tone = PrismNoticeTone.Warning,
                    modifier = homeworkAnimateItem(Modifier, motion),
                )
            }
        }
        if (visible.isEmpty()) {
            item(key = "empty") {
                HomeworkEmpty(
                    snapshot = snapshot,
                    modifier = homeworkAnimateItem(Modifier, motion),
                )
            }
        } else {
            groups.forEach { group ->
                item(key = "group-${group.key}") {
                    PrismSection(
                        title = group.title,
                        modifier = if (anchor == null) homeworkAnimateItem(Modifier, motion) else Modifier,
                    ) {
                        PrismGroupedList(
                            modifier = Modifier.then(resize),
                        ) {
                            group.items.forEach { item ->
                                val expanded = expandedKey == item.key
                                Column(
                                    modifier = if (expanded && anchor != null) anchor.rowModifier else resize,
                                ) {
                                    HomeworkRow(
                                        item = item,
                                        expanded = expanded,
                                        onToggle = {
                                            contentState.expandedKey.value =
                                                if (expanded) null else item.key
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
        // 通知区可见性只由通知自己的筛选决定，不再随作业「全部」chip 消失：
        // 「未读」下始终保留（没有未读也给「暂无未读通知」），「全部通知」下才在确实没有通知时隐藏。
        if (!noticeAll || snapshot.notices.isNotEmpty()) {
            item(key = "notices") {
                PrismSection(
                    title = if (unreadNotices.isEmpty()) {
                        "学习通通知"
                    } else {
                        "学习通通知 · ${unreadNotices.size} 条未读"
                    },
                    modifier = when {
                        anchor == null -> homeworkAnimateItem(Modifier, motion)
                        landing?.noticeSection == true && expandedKey == null -> anchor.rowModifier
                        else -> Modifier
                    },
                ) {
                    // 通知自己的「未读 / 全部」切换：与作业 chip 解耦，切换只影响通知列表。
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PrismChip(
                            label = "未读通知",
                            selected = !noticeAll,
                            onClick = { contentState.noticeShowAll.value = false },
                        )
                        PrismChip(
                            label = "全部通知",
                            selected = noticeAll,
                            onClick = { contentState.noticeShowAll.value = true },
                        )
                    }
                    // 未读口径说明：服务端 read 字段只读，App 内展开阅读不会回写清零。
                    Text(
                        "未读以学习通为准，阅读不会清零。",
                        style = footnoteStyle(),
                        color = PrismTextRole.Secondary.color(),
                        modifier = Modifier.padding(horizontal = PrismSpace.RowHorizontal),
                    )
                    if (visibleNotices.isEmpty()) {
                        Text(
                            if (snapshot.noticesSyncedAt == 0L) "通知尚未同步" else "暂无未读通知",
                            style = subheadlineStyle(),
                            color = PrismTextRole.Secondary.color(),
                            modifier = Modifier.padding(horizontal = PrismSpace.RowHorizontal, vertical = 4.dp),
                        )
                    } else {
                        PrismGroupedList(
                            modifier = Modifier.then(resize),
                        ) {
                            renderedNotices.forEach { notice ->
                                val noticeKey = "notice:${notice.noticeId}"
                                val expanded = expandedKey == noticeKey
                                Column(
                                    modifier = if (expanded && anchor != null) anchor.rowModifier else resize,
                                ) {
                                    NoticeRow(
                                        notice = notice,
                                        expanded = expanded,
                                        onToggle = {
                                            contentState.expandedKey.value =
                                                if (expanded) null else noticeKey
                                        },
                                    )
                                    if (expanded) {
                                        NoticeExpandedDetail(notice)
                                    }
                                }
                            }
                        }
                        // 预览之外还有通知时给出带剩余数量的入口，标题统计和列表可见数量才对得上。
                        if (canExpandNotices) {
                            PrismTextButton(
                                onClick = {
                                    contentState.noticesExpanded.value = !contentState.noticesExpanded.value
                                },
                                modifier = Modifier
                                    .padding(horizontal = 8.dp)
                                    .semantics {
                                        stateDescription = expansionStateLabel(noticesExpanded)
                                    },
                            ) {
                                Text(
                                    if (noticesExpanded) PrismCopy.Collapse
                                    else "${PrismCopy.ExpandAll}（还有 $hiddenNoticeCount 条）",
                                )
                            }
                        }
                    }
                }
            }
        }
        item(key = "updated") {
            Text(
                buildList {
                    if (snapshot.homeworkSyncedAt == snapshot.noticesSyncedAt) {
                        if (snapshot.syncedAt > 0L) add(formatUpdatedAt(snapshot.syncedAt))
                    } else {
                        if (snapshot.homeworkSyncedAt > 0L) add("作业 ${formatUpdatedAt(snapshot.homeworkSyncedAt)}")
                        if (snapshot.noticesSyncedAt > 0L) add("通知 ${formatUpdatedAt(snapshot.noticesSyncedAt)}")
                    }
                    if (snapshot.homeworkSyncedAt > 0L) add("${snapshot.courseCount} 门课程")
                }.joinToString(" · "),
                style = footnoteStyle(),
                color = PrismTextRole.Secondary.color(),
                modifier = homeworkAnimateItem(Modifier, motion),
            )
        }
    }
}

@Suppress("ModifierFactoryExtensionFunction") // LazyItemScope 作用域内的 animateItem 规格封装，不是 Modifier 工厂。
private fun LazyItemScope.homeworkAnimateItem(
    modifier: Modifier,
    motion: PrismMotionConfig,
): Modifier = modifier.animateItem(
    fadeInSpec = motion.defaultEffects(),
    placementSpec = motion.defaultSpatial(),
    fadeOutSpec = motion.fastEffects(),
)

/** 通知行：未读标出来，正文压成一行副标题；点击展开全文，再点收起。 */
@Composable
private fun NoticeRow(notice: XxtNotice, expanded: Boolean, onToggle: () -> Unit) {
    PrismRow(
        title = notice.title,
        modifier = Modifier.semantics {
            stateDescription = expansionStateLabel(expanded)
        },
        subtitle = listOfNotNull(
            notice.sender.takeIf { it.isNotBlank() },
            formatNoticeTime(notice.publishTime).takeIf { it.isNotBlank() },
            // 展开后正文全文由详情区承担，副标题不再重复截断预览。
            notice.content.take(48).takeIf { it.isNotBlank() && !expanded },
        ).joinToString(" · "),
        leading = { IconBadge(Lucide.Bell) },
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
                ExpandChevron(expanded = expanded, exposeStateSemantics = false)
            }
        },
        subtitleMaxLines = if (expanded) 1 else 2,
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
    HomeworkDetailBody(lines) {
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

private fun formatHomeworkStart(raw: String): String {
    val parsed = XxtHomeworkRules.nearestDeadline(raw, LocalDate.now())
    return if (parsed > 0L) XxtHomeworkRules.formatDeadline(parsed) else raw
}
