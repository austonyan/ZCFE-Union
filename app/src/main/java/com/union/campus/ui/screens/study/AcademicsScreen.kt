package com.union.campus.ui.screens.study

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ArrowRight
import com.composables.icons.lucide.Calendar
import com.composables.icons.lucide.CalendarDays
import com.composables.icons.lucide.ClipboardList
import com.composables.icons.lucide.DoorOpen
import com.composables.icons.lucide.IdCard
import com.composables.icons.lucide.Megaphone
import com.composables.icons.lucide.MessageSquareText
import com.composables.icons.lucide.School
import com.composables.icons.lucide.Star
import com.composables.icons.lucide.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.union.campus.core.TimeText
import com.union.campus.core.AppError
import com.union.campus.core.userFacingMessage
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.JwNotice
import com.union.campus.domain.SemesterCalc
import com.union.campus.domain.TimetableData
import com.union.campus.domain.TimetableSchedule
import com.union.campus.ui.common.GoLoginButton
import com.union.campus.ui.common.UiFailure
import com.union.campus.ui.common.UiFailureBanner
import com.union.campus.ui.common.pageWidth
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismIconSize
import com.union.campus.ui.prism.PrismMesh
import com.union.campus.ui.prism.RefreshFeedbackMode
import com.union.campus.ui.prism.prismMeshText
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.LocalPrismBottomInset
import com.union.campus.ui.prism.SkeletonCard
import com.union.campus.ui.prism.SkeletonGrid
import com.union.campus.ui.prism.SkeletonPage
import com.union.campus.ui.prism.SkeletonRow
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismRefreshContainer
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismPageHeader
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.prismShape
import com.union.campus.ui.prism.rememberPrismMeshPainter
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.subheadlineStyle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 教务首页：常用功能、学习通与教务事务，最后是最近通知。 */
@Composable
fun AcademicsScreen(
    onOpen: (String) -> Unit,
    onOpenNotice: (JwNotice) -> Unit,
    onOpenFreeClassrooms: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenCredentials: () -> Unit = {},
) {
    val jw = ServiceLocator.jwRepository
    val settings = ServiceLocator.settings
    val entities = ServiceLocator.entities
    val messenger = LocalPrismMessenger.current
    val motion = rememberPrismMotion()
    val scope = rememberCoroutineScope()

    var semesterLabel by remember { mutableStateOf("") }
    // 周次未算出前为 null：副标题不渲染该段，不先闪「第 1 周」。
    var week by remember { mutableStateOf<Int?>(null) }
    var courseCount by remember { mutableStateOf<Int?>(null) }
    // 首次加载完成标记：此前学期名留空，不用「当前学期」冒充已算出的结果。
    var loaded by remember { mutableStateOf(false) }
    var notices by remember { mutableStateOf<List<JwNotice>>(emptyList()) }
    // 最近一次通知拉取的失败原因：在通知区持久呈现，而不是首载时静默隐藏。
    var noticesError by remember { mutableStateOf<Throwable?>(null) }
    var noticesLoading by remember { mutableStateOf(true) }
    var noticesBound by remember { mutableStateOf(false) }
    var bound by remember { mutableStateOf<Boolean?>(null) }
    var homeError by remember { mutableStateOf<String?>(null) }
    var noticesAccount by remember { mutableStateOf("") }
    var resumedBefore by remember { mutableStateOf(false) }
    // 学习通行只读本地缓存：未绑定或还没同步过时给登录提示，不触发网络。
    var homeworkHint by remember { mutableStateOf(HOMEWORK_UNBOUND_SUMMARY) }
    var refreshing by remember { mutableStateOf(false) }

    suspend fun loadNotices(forceRefresh: Boolean): Boolean {
        noticesLoading = true
        return try {
            val account = withContext(Dispatchers.IO) { evaluationAccountKey(ServiceLocator.credentials.load().jwStudentNo) }
            if (account != noticesAccount) {
                notices = emptyList()
                noticesError = null
                noticesAccount = account
            }
            noticesBound = withContext(Dispatchers.IO) { jw.isBound() }
            if (!noticesBound) {
                notices = emptyList()
                noticesError = null
                true
            } else {
                val result = jw.notices(forceRefresh = forceRefresh)
                if (withContext(Dispatchers.IO) { evaluationAccountKey(ServiceLocator.credentials.load().jwStudentNo) } == account) {
                    notices = result.take(3)
                    noticesError = null
                }
                true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            noticesError = e
            false
        } finally {
            noticesLoading = false
        }
    }

    /** 读本页所需的学期、周次、课次与最近通知；返回网络部分是否全部成功。 */
    suspend fun load(forceRefresh: Boolean): Boolean {
        bound = withContext(Dispatchers.IO) { jw.isBound() }
        if (bound != true) {
            semesterLabel = ""
            week = null
            courseCount = null
            notices = emptyList()
            noticesError = null
            noticesLoading = false
            loaded = true
            homeworkHint = HOMEWORK_UNBOUND_SUMMARY
            return true
        }
        var ok = true
        try {
            val dm = jw.currentSemesterDm()
            val semesterList = jw.semesterList(forceRefresh = forceRefresh)
            semesterLabel = semesterList.firstOrNull { it.dm == dm }?.name.orEmpty()
            val currentWeek = SemesterCalc.currentWeek(dm, settings.firstWeekStart.first())
            week = currentWeek
            courseCount = entities.read("jw.timetable.$dm.w$currentWeek", TimetableData.serializer())
                ?.data?.days?.sumOf { day ->
                    day.cells.count {
                        it.startSection <= TimetableSchedule.MAX_SECTION && it.endSection >= 1
                    }
                }
            homeError = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            semesterLabel = ""
            week = null
            courseCount = null
            homeError = e.userFacingMessage()
            ok = false
        }
        // The page can render its navigation while the independent notice section is loading.
        loaded = true
        if (!loadNotices(forceRefresh)) ok = false
        homeworkHint = runCatching { homeworkSubtitle() }.getOrDefault(HOMEWORK_UNBOUND_SUMMARY)
        return ok
    }

    LaunchedEffect(Unit) { load(forceRefresh = false) }

    /** 顶栏与下拉共用：重新拉学期与最近通知，失败如实提示。 */
    fun refresh() {
        if (refreshing || noticesLoading) return
        if (!jw.isBound()) {
            messenger.info("登录教务后才能刷新教务首页")
            return
        }
        refreshing = true
        scope.launch {
            try {
                if (load(forceRefresh = true)) {
                    messenger.success("已刷新")
                }
                // Notice failures already have a persistent section banner; do not double-toast.
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                messenger.error("刷新失败：${e.userFacingMessage()}")
            } finally {
                refreshing = false
            }
        }
    }

    // 从学习通作业页同步完返回时，这个 tab 页面不会重建；副标题要跟着本地缓存重读一次。
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        homeworkHint = runCatching { homeworkSubtitle() }.getOrDefault(HOMEWORK_UNBOUND_SUMMARY)
        if (resumedBefore && !noticesLoading && !refreshing) {
            scope.launch {
                val currentBound = withContext(Dispatchers.IO) { jw.isBound() }
                if (currentBound != bound) {
                    load(forceRefresh = false)
                } else {
                    val force = noticesError is AppError.AuthExpired || !noticesBound
                    loadNotices(forceRefresh = force)
                }
            }
        }
        resumedBefore = true
    }

    PrismRefreshContainer(
        refreshing = refreshing,
        onRefresh = { refresh() },
        modifier = modifier,
    ) {
        Column(
            Modifier
                .pageWidth()
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                // Tab 页顶 top8 为登记例外（与课表页同处注释一致）。
                // 底部在常规留白外追加全面屏 Dock/导航栏占用。
                .padding(
                    start = PrismSpace.Page,
                    end = PrismSpace.Page,
                    top = 8.dp,
                    bottom = PrismSpace.Bottom + LocalPrismBottomInset.current,
                ),
            verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
        ) {
            PrismPageHeader(
                subtitle = listOfNotNull(
                    week?.let { "第 $it 周" },
                    courseCount?.takeIf { it > 0 }?.let { "本周 $it 次课" },
                ).joinToString(" · "),
                actions = {
                    PrismRefreshButton(
                        feedbackMode = RefreshFeedbackMode.PullIndicator,
                        refreshing = refreshing,
                        contentDescription = "刷新教务",
                        enabled = loaded && !noticesLoading,
                        onClick = { refresh() },
                    )
                },
            )

        if (!loaded) {
            AcademicsSkeleton()
        } else if (bound != true) {
            NullStatus(
                icon = Lucide.School,
                title = "登录教务后查看教务首页",
                subtitle = "登录后才能加载学期、课表和教务通知",
                action = { GoLoginButton(onClick = onOpenCredentials) },
            )
            PrismSection(title = "学习通") {
                PrismGroupedList {
                    PrismRow(
                        title = "学习通作业",
                        subtitle = homeworkHint,
                        leading = { IconBadge(Lucide.ClipboardList) },
                        onClick = { onOpen("homework") },
                    )
                }
            }
        } else {
        if (homeError != null) {
            UiFailureBanner(
                failure = UiFailure("教务首页加载失败：${homeError}", isAuth = false),
                onRetry = { refresh() },
                onLogin = onOpenCredentials,
            )
        } else PrismCard(
            modifier = Modifier.fillMaxWidth(),
            onClick = { onOpen("timetable") },
            // 学期主卡走 tonal Hero：primaryContainer 底 + 低透明 Mesh 气韵，
            // 与欢迎页 / 我的 / 生活主卡同一材质语言。
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            corner = PrismShapeRole.Hero,
            contentPadding = PaddingValues(PrismSpace.CardHero),
            meshPainter = rememberPrismMeshPainter(alpha = PrismMesh.TextContainerAlpha),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PrismSpace.Item),
            ) {
                Text(
                    semesterLabel,
                    style = headlineStyle(),
                    color = prismMeshText(),
                    modifier = Modifier.weight(1f),
                )
                // 48dp Hero 图标盒为登记例外（尺寸大于标准 IconBadge 40dp），图标补 24dp。
                Surface(
                    shape = prismShape(PrismShapeRole.Field),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        Icon(Lucide.School, contentDescription = null, modifier = Modifier.size(PrismIconSize.Badge))
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "打开课表 · 继续上次浏览",
                    style = subheadlineStyle(),
                    color = prismMeshText(),
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    Lucide.ArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(PrismIconSize.Chevron),
                )
            }
        }

        // 教务首页数据失败时仍保留其它功能入口；只有学期主卡属于失败区域。
        PrismSection(title = "常用功能") {
            Column(verticalArrangement = Arrangement.spacedBy(PrismSpace.Item)) {
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(PrismSpace.Item)) {
                    AcademicAction(
                        title = "成绩",
                        subtitle = "学分与绩点",
                        icon = Lucide.Star,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpen("grades") },
                    )
                    AcademicAction(
                        title = "考试安排",
                        subtitle = "时间与考场",
                        icon = Lucide.Calendar,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpen("exams") },
                    )
                }
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(PrismSpace.Item)) {
                    AcademicAction(
                        title = "选课预览",
                        subtitle = "可选课程",
                        icon = Lucide.ClipboardList,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpen("select") },
                    )
                    AcademicAction(
                        title = "教学评价",
                        subtitle = "待评课程",
                        icon = Lucide.MessageSquareText,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpen("evaluation") },
                    )
                }
            }
        }

        PrismSection(title = "教务事务") {
            PrismGroupedList {
                PrismRow(
                    title = "学籍档案",
                    subtitle = "姓名、院系、专业与学籍状态",
                    leading = { IconBadge(Lucide.IdCard) },
                    onClick = { onOpen("record") },
                )
                PrismRow(
                    title = "学业进展",
                    subtitle = "学分进度与未修课程",
                    leading = { IconBadge(Lucide.TrendingUp) },
                    onClick = { onOpen("progress") },
                )
                PrismRow(
                    title = "校历",
                    subtitle = "学期起止与总周数",
                    leading = { IconBadge(Lucide.CalendarDays) },
                    onClick = { onOpen("calendar") },
                )
                PrismRow(
                    title = "教务通知",
                    subtitle = "新闻、公告、调课与停课",
                    leading = { IconBadge(Lucide.Megaphone) },
                    onClick = { onOpen("notices") },
                )
                PrismRow(
                    title = "空闲教室",
                    subtitle = "查当天各楼栋空教室",
                    leading = { IconBadge(Lucide.DoorOpen) },
                    onClick = onOpenFreeClassrooms,
                )
            }
        }

        Column(Modifier.animateContentSize(motion.defaultSpatial())) {
            PrismSection(
                title = "最近通知",
                action = {
                    PrismTextButton(onClick = { onOpen("notices") }) { Text("全部通知") }
                },
            ) {
                if (noticesLoading && notices.isEmpty()) {
                    repeat(2) { SkeletonRow(leading = true, lines = 2) }
                } else if (!noticesBound) {
                    Text("登录教务后查看最近通知", style = subheadlineStyle())
                    GoLoginButton(onClick = onOpenCredentials)
                } else if (noticesError != null) {
                    UiFailureBanner(
                        failure = UiFailure(
                            noticesError?.userFacingMessage() ?: "通知加载失败",
                            isAuth = noticesError is AppError.AuthExpired,
                        ),
                        onRetry = { if (!noticesLoading) scope.launch { loadNotices(forceRefresh = true) } },
                        onLogin = onOpenCredentials,
                    )
                } else if (notices.isEmpty()) {
                    Text("暂无教务通知", style = subheadlineStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    PrismTextButton(
                        onClick = { if (!noticesLoading) scope.launch { loadNotices(forceRefresh = true) } },
                        enabled = !noticesLoading,
                    ) { Text("刷新通知") }
                }
                if (notices.isNotEmpty()) {
                    PrismGroupedList {
                        notices.forEach { notice ->
                            PrismRow(
                                title = notice.title,
                                subtitle = "${TimeText.normalize(notice.date)} · ${notice.source}",
                                leading = { IconBadge(noticeKindIcon(notice.kind)) },
                                onClick = { onOpenNotice(notice) },
                            )
                        }
                    }
                }
            }
        }
        }
        if (loaded) {
            PrismSection(title = "学习通") {
                PrismGroupedList {
                    PrismRow(
                        title = "学习通作业",
                        subtitle = homeworkHint,
                        leading = { IconBadge(Lucide.ClipboardList) },
                        onClick = { onOpen("homework") },
                    )
                }
            }
        }
        }
    }
}

private const val HOMEWORK_UNBOUND_SUMMARY = "登录学习通后同步作业与通知"

/**
 * 教务首页加载骨架：贴合 [AcademicsScreen] 真实排版。
 *
 * 结构自上而下对应——学期 Hero 主卡（学期名 + 图标 + 课表入口）→
 * 常用功能 2×2 快捷格（成绩 / 考试 / 选课预览 / 教学评价）→ 学习通 / 教务事务 / 最近通知的分组行。
 * 横向边距由外层 Column 的 [PrismSpace.Page] 统一提供，故此处传 0，避免双层叠加。
 */
@Composable
private fun AcademicsSkeleton() {
    SkeletonPage(horizontalPadding = 0.dp, topPadding = 8.dp) {
        // 学期主卡：PrismCard + Hero 圆角。
        SkeletonCard(height = 120.dp, corner = PrismShapeRole.Hero)
        // 常用功能：四个入口排成 2×2。
        SkeletonGrid(columns = 2, rows = 2, cellHeight = 104.dp)
        // 学习通 / 教务事务 / 最近通知：图标 + 标题 + 副标题行。
        repeat(5) {
            SkeletonRow(leading = true, lines = 2)
        }
    }
}

/**
 * 学习通入口的副标题：只读本地缓存快照，不发任何请求。
 * 未绑定 / 无快照 → 登录提示；有快照 → 未交项数 + 最近截止的作业。
 */
private fun homeworkSubtitle(): String {
    val xxt = ServiceLocator.xxtRepository
    if (!xxt.isBound()) return HOMEWORK_UNBOUND_SUMMARY
    val snapshot = xxt.cached() ?: return HOMEWORK_UNBOUND_SUMMARY
    val pending = snapshot.pending
    if (snapshot.items.isEmpty()) return "还没有同步到作业"
    if (pending.isEmpty()) {
        return if (snapshot.errors.isNotEmpty()) "同步不完整" else "暂无未交作业"
    }
    val nearest = pending.filter { it.deadlineAt > 0 }.minByOrNull { it.deadlineAt }
    return if (nearest == null) {
        "未交 ${pending.size} 项作业"
    } else {
        "未交 ${pending.size} 项作业 · 最早截止 ${deadlineText(nearest.deadlineAt)}"
    }
}

/** 截止时间统一走 [TimeText.dateTime]：`2026.09.30 14:30`。 */
private fun deadlineText(deadlineAt: Long): String = TimeText.dateTime(deadlineAt)

/** 四个入口共用 PrismCard 按压/焦点反馈与图标底、次级色调。 */
@Composable
private fun AcademicAction(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PrismCard(
        modifier = modifier.fillMaxHeight(),
        onClick = onClick,
        corner = PrismShapeRole.Card,
        contentPadding = PaddingValues(PrismSpace.Card),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            IconBadge(icon)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = headlineStyle(), maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = footnoteStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
