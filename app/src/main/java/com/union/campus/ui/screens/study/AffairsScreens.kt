package com.union.campus.ui.screens.study

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ArrowLeftRight
import com.composables.icons.lucide.Calendar
import com.composables.icons.lucide.CircleCheck
import com.composables.icons.lucide.ClipboardList
import com.composables.icons.lucide.IdCard
import com.composables.icons.lucide.Landmark
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Megaphone
import com.composables.icons.lucide.School
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.Tag
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.union.campus.core.TimeText
import com.union.campus.core.htmlToPlainText
import com.union.campus.core.parseNoticeContent
import com.union.campus.data.store.EntityStore
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.JwNotice
import com.union.campus.domain.StudentRecord
import com.union.campus.ui.common.GoLoginButton
import com.union.campus.ui.common.prismSharedBounds
import com.union.campus.ui.common.ScrollablePageColumn
import com.union.campus.ui.common.UiFailure
import com.union.campus.ui.common.UiFailureBanner
import com.union.campus.ui.common.UiState
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.formatUpdatedAt
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.common.runPageLoad
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.RefreshFeedbackMode
import com.union.campus.ui.prism.prismTextHighContrast
import com.union.campus.ui.prism.PrismChip
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismRefreshContainer
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.LocalPrismBottomInset
import com.union.campus.ui.prism.PrismScreenState
import com.union.campus.ui.prism.PrismScreenStateContent
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.SkeletonCard
import com.union.campus.ui.prism.SkeletonChipRow
import com.union.campus.ui.prism.SkeletonPage
import com.union.campus.ui.prism.SkeletonRow
import com.union.campus.ui.prism.SkeletonTextLines
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.pageTitleStyle
import com.union.campus.ui.prism.subheadlineStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer

// 与 JwRepository 的缓存 key 保持一致：刷新失败时用落盘数据兜底。
private const val STUDENT_RECORD_CACHE_KEY = "jw.record"
private const val NOTICES_CACHE_KEY = "jw.notices.v2"

/**
 * 教务详情页的下拉刷新容器：顶栏刷新按钮与下拉指示器共用同一个 `refreshing`，
 * 仅固定顶栏显示进度；内容仍是可滚动的 Column，刷新失败时原样保留。
 */
@Composable
internal fun AffairRefreshColumn(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    PrismRefreshContainer(
        feedbackMode = RefreshFeedbackMode.Toolbar,
        refreshing = refreshing,
        onRefresh = onRefresh,
        modifier = modifier,
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = PrismSpace.Page,
                    end = PrismSpace.Page,
                    bottom = PrismSpace.Bottom + LocalPrismBottomInset.current,
                ),
            verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
            content = content,
        )
    }
}

// ---------------- 学籍档案 ----------------

/** 学籍档案：学号、院系、专业、学籍状态与脱敏身份证。 */
@Composable
fun StudentRecordScreen(
    onBack: () -> Unit,
    onOpenCredentials: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val jw = ServiceLocator.jwRepository
    val entities = ServiceLocator.entities
    val messenger = LocalPrismMessenger.current
    // 进入页面先读落盘缓存：有缓存立刻出内容，后台再按 TTL 刷新；没有缓存才走骨架屏。
    // 凭证解密（isBound）与缓存读取都是磁盘 IO，一律放 Dispatchers.IO：组合期不碰磁盘，
    // 主线程只等一小段 Loading 接收结果，缓存命中仍是「先出内容、后台再刷新」。
    // 未绑定时不用过期缓存，交给下面的空态引导登录。
    // 连 entry 的 updatedAt 一起留下，页头「xx 更新」直接用，不改数据流。
    var bound by remember { mutableStateOf(false) }
    var screen by remember { mutableStateOf(PrismScreenState<StudentRecord>()) }

    /** 凭证解密是磁盘 IO：组合期与加载前都放到 IO，主线程只拿布尔结果。 */
    suspend fun boundOffMain(): Boolean = withContext(Dispatchers.IO) { jw.isBound() }

    /** 读学籍落盘缓存（含 updatedAt）：同样是磁盘 IO，不在主线程读。 */
    suspend fun readCacheOffMain(): EntityStore.Entry<StudentRecord>? =
        withContext(Dispatchers.IO) {
            entities.read(STUDENT_RECORD_CACHE_KEY, StudentRecord.serializer())
        }

    fun load(forceRefresh: Boolean = false) {
        if (forceRefresh) {
            if (screen.refreshing) return
            screen = screen.withRefreshing(true)
        } else if (screen.data == null) {
            // 确实没有可显示的内容才回骨架屏；已有缓存就直接后台刷新。
            screen = screen.withPhase(UiState.Loading)
            screen = screen.withRefreshing(false)
        }
        launchUi {
            try {
                bound = boundOffMain()
                if (!bound) {
                    screen = screen.withPhase(UiState.Empty("我的 → 凭证中心"))
                    if (forceRefresh) messenger.info("登录教务后才能查看学籍档案")
                } else {
                    // 失败回退：已有内容保留，只叠横幅；没有内容退到上次落盘的学籍（可能已过期），比空白页有用。
                    val snapshot = screen.data?.let { it to screen.updatedAt }
                    val result = runPageLoad(
                        genericPrefix = "学籍档案加载失败",
                        snapshot = snapshot,
                        loadCache = { readCacheOffMain()?.let { it.data to it.updatedAt } },
                    ) {
                        val record = jw.studentRecord(forceRefresh = forceRefresh)
                        // 上游只回数据；时间戳从刚写好的落盘 entry 取，读不到就不显示「更新」。
                        val updatedAt = readCacheOffMain()?.updatedAt ?: 0L
                        record to updatedAt
                    }
                    screen = screen.withPhase(result)
                    if (forceRefresh && result is UiState.Ready && result.failedMessage == null) {
                        messenger.success("已刷新")
                    }
                }
            } finally {
                screen = screen.withRefreshing(false)
            }
        }
    }
    LaunchedEffect(Unit) {
        // 首次缓存读取在 IO 上完成，命中后立刻进 Ready 并让顶栏转圈表示后台刷新中；
        // 未命中保持当前 Loading，交给下面的 load() 走网络（骨架屏不会提前成为最终态）。
        bound = boundOffMain()
        val cached = if (bound) readCacheOffMain() else null
        if (cached != null) {
            screen = screen.withPhase(UiState.Ready(cached.data, cached.updatedAt))
            screen = screen.withRefreshing(true)
        }
        load()
    }

    // 只有缓存回读/刷新落盘后才有可信时间戳；没有缓存时为空，页头不显示。
    val updatedAt = screen.updatedAt

    UnionScreenScaffold(
        subtitle = if (updatedAt > 0) formatUpdatedAt(updatedAt) else null,
        onBack = onBack,
        modifier = modifier,
        actions = {
            PrismRefreshButton(
                refreshing = screen.refreshing,
                contentDescription = "刷新学籍档案",
                enabled = screen.phase !is UiState.Loading,
                onClick = { load(forceRefresh = true) },
            )
        },
    ) {
        AffairRefreshColumn(
            refreshing = screen.refreshing,
            onRefresh = { load(forceRefresh = true) },
        ) {
            PrismScreenStateContent(
                state = screen,
                emptyIcon = Lucide.IdCard,
                emptyTitle = if (bound) "暂无学籍档案" else "登录教务后查看学籍档案",
                emptyAction = if (bound) null else ({ GoLoginButton(onClick = onOpenCredentials) }),
                // 鉴权失效：与空态分开，直接从错误态跳到凭证中心，不让人只剩重试。
                authAction = { GoLoginButton(onClick = onOpenCredentials) },
                onRetry = { load() },
                loadingContent = { StudentRecordSkeleton() },
            ) { r ->
                Column(verticalArrangement = Arrangement.spacedBy(PrismSpace.Item)) {
                    val ready = screen.phase as? UiState.Ready
                    ready?.failedMessage?.let { message ->
                        UiFailureBanner(
                            failure = UiFailure(message, isAuth = ready.failedAuth),
                            onRetry = { load(forceRefresh = true) },
                            onLogin = onOpenCredentials,
                        )
                    }
                    StudentIdentityContent(r)
                }
            }
        }
    }
}

@Composable
internal fun StudentIdentityContent(r: StudentRecord) {
    PrismCard {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(r.name.ifBlank { "—" }, style = pageTitleStyle())
            val details = listOfNotNull(
                r.grade.takeIf { it.isNotBlank() }?.let { "$it 级" },
                r.major.takeIf { it.isNotBlank() },
                r.className.takeIf { it.isNotBlank() },
            ).joinToString(" · ")
            if (details.isNotEmpty()) {
                Text(details, style = subheadlineStyle(), color = prismTextHighContrast())
            }
        }
    }
    PrismGroupedList {
        // 学籍详情需完整展示字段值，允许大字号在滚动列内继续换行。
        PrismRow(
            title = "学号", subtitle = r.studentNo.ifBlank { "—" },
            subtitleMaxLines = Int.MAX_VALUE, leading = { IconBadge(Lucide.Tag) },
        )
        PrismRow(
            title = "院系", subtitle = r.college.ifBlank { "—" },
            subtitleMaxLines = Int.MAX_VALUE, leading = { IconBadge(Lucide.Landmark) },
        )
        PrismRow(
            title = "专业", subtitle = r.major.ifBlank { "—" },
            subtitleMaxLines = Int.MAX_VALUE, leading = { IconBadge(Lucide.School) },
        )
        PrismRow(
            title = "学籍状态", subtitle = r.status,
            subtitleMaxLines = Int.MAX_VALUE, leading = { IconBadge(Lucide.CircleCheck) },
        )
        PrismRow(
            title = "身份证", subtitle = r.idCardMasked.ifBlank { "未提供" },
            subtitleMaxLines = Int.MAX_VALUE, leading = { IconBadge(Lucide.Lock) },
        )
    }
}

/**
 * 学籍档案骨架：贴合 [StudentRecordScreen] 的 Ready 排版。
 *
 * 顶部署名卡（姓名 + 年级/专业/班级一行）→ 五条学籍字段行
 * （学号 / 院系 / 专业 / 学籍状态 / 身份证，均为图标 + 标签 + 值）。
 * 横向边距由 [AffairRefreshColumn] 的滚动列提供，故传 0。
 */
@Composable
private fun StudentRecordSkeleton() {
    SkeletonPage(horizontalPadding = 0.dp, topPadding = 8.dp) {
        SkeletonCard(height = 88.dp)
        repeat(5) {
            SkeletonRow(leading = true, lines = 2)
        }
    }
}

// ---------------- 教务通知 ----------------

/** 教务通知：新闻、公告、调课与评教截止提醒。 */
@Composable
fun NoticesScreen(
    onBack: () -> Unit,
    onOpenNotice: (JwNotice) -> Unit,
    onOpenCredentials: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val jw = ServiceLocator.jwRepository
    val entities = ServiceLocator.entities
    val messenger = LocalPrismMessenger.current
    // 进入页面先读落盘缓存：有缓存立刻出内容，后台再按 TTL 刷新；没有缓存才走骨架屏。
    // 凭证解密（isBound）与缓存读取都是磁盘 IO，一律放 Dispatchers.IO：组合期不碰磁盘，
    // 主线程只等一小段 Loading 接收结果。未绑定时不用过期缓存，交给下面的空态引导登录。
    // 连 entry 的 updatedAt 一起留下，页头“xx 更新”直接用，不改数据流。
    var bound by remember { mutableStateOf(false) }
    var screen by remember { mutableStateOf(PrismScreenState<List<JwNotice>>()) }
    // 当前内容还没被一次成功拉取覆盖（来自缓存）：刷新落空时要如实提示，不假成功。
    var servedFromCache by remember { mutableStateOf(false) }
    // 搜索词与类型筛选用 rememberSaveable：从通知详情返回时不会丢掉刚才的定位条件。
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var kindFilter by rememberSaveable { mutableStateOf("") }

    /** 凭证解密是磁盘 IO：组合期与加载前都放到 IO，主线程只拿布尔结果。 */
    suspend fun boundOffMain(): Boolean = withContext(Dispatchers.IO) { jw.isBound() }

    /** 读通知落盘缓存（含 updatedAt）：同样是磁盘 IO，不在主线程读。 */
    suspend fun readCacheOffMain(): EntityStore.Entry<List<JwNotice>>? =
        withContext(Dispatchers.IO) {
            entities.read(NOTICES_CACHE_KEY, ListSerializer(JwNotice.serializer()))
        }

    fun load(forceRefresh: Boolean = false) {
        if (forceRefresh) {
            if (screen.refreshing) return
            screen = screen.withRefreshing(true)
        } else if (screen.data == null) {
            // 确实没有可显示的内容才回骨架屏；已有缓存就直接后台刷新。
            screen = screen.withPhase(UiState.Loading)
            screen = screen.withRefreshing(false)
        }
        launchUi {
            try {
                bound = boundOffMain()
                if (!bound) {
                    screen = screen.withPhase(UiState.Empty("我的 → 凭证中心"))
                    if (forceRefresh) messenger.info("登录教务后才能查看通知")
                    return@launchUi
                }
                // 已有内容时刷新失败只保留内容叠横幅，否则整页失败（无磁盘二级）。
                val snapshot = screen.data?.let { it to screen.updatedAt }
                val result = runPageLoad(
                    genericPrefix = "教务通知加载失败",
                    snapshot = snapshot,
                ) {
                    val fetched = jw.notices(forceRefresh = forceRefresh)
                    // 时间和数据一起取：repo 刚把这一份写进缓存，读回来就是本次拉取时间。
                    // 空结果不在此读缓存时间：空分支仍按原时机读落盘通知，避免多一次磁盘读。
                    val updatedAt = if (fetched.isEmpty()) 0L else readCacheOffMain()?.updatedAt ?: 0L
                    fetched to updatedAt
                }
                if (
                    result is UiState.Ready<List<JwNotice>> &&
                        result.failedMessage == null && result.data.isNotEmpty()
                ) {
                    screen = screen.withPhase(result)
                    servedFromCache = false
                    if (forceRefresh) messenger.success("已刷新")
                } else if (result is UiState.Ready && result.failedMessage == null) {
                    // 两个通知来源都失败时会得到空列表（缓存不会被空结果覆盖），
                    // 这里回退到上次落盘的通知，并保留已显示内容。
                    val previous = screen.data
                    val cached = if (previous == null) {
                        readCacheOffMain()
                    } else {
                        null
                    }
                    when {
                        previous != null -> {
                            // 已显示内容原样保留，只给一条提示：用户主动刷新就如实报失败，
                            // 后台刷新落空且内容本来自缓存才用轻一点的口吻，避免看着像刷新成功。
                            if (forceRefresh || servedFromCache) {
                                screen = screen.withPhase(
                                    UiState.Ready(
                                        previous,
                                        screen.updatedAt,
                                        failedMessage = "暂时没取到新通知，已显示上次的内容",
                                        failedAuth = false,
                                    ),
                                )
                            }
                        }
                        cached != null && cached.data.isNotEmpty() -> {
                            screen = screen.withPhase(
                                UiState.Ready(
                                    cached.data,
                                    cached.updatedAt,
                                    failedMessage = "暂时没取到新通知，已显示上次的内容",
                                ),
                            )
                        }
                        else -> {
                            screen = screen.withPhase(UiState.Empty())
                            if (forceRefresh) messenger.error("没取到通知，请稍后重试")
                        }
                    }
                } else {
                    screen = screen.withPhase(result)
                }
            } finally {
                screen = screen.withRefreshing(false)
            }
        }
    }
    LaunchedEffect(Unit) {
        // 首次缓存读取在 IO 上完成：命中就直接进 Ready（后台刷新继续转圈），
        // 未命中保持 Loading 交给 load() 走网络。绑定状态也从这次结果先落一次，
        // 未绑定时「去登录」空态不会因为还没读到磁盘而误显示。
        bound = boundOffMain()
        val cached = if (bound) readCacheOffMain()?.takeIf { it.data.isNotEmpty() } else null
        if (cached != null) {
            screen = screen.withPhase(UiState.Ready(cached.data, cached.updatedAt))
            servedFromCache = true
            screen = screen.withRefreshing(true)
        }
        load()
    }

    val allNotices = screen.data.orEmpty()
    val kinds = noticeKindsOf(allNotices)
    // 刷新后如果选中的类型已经不存在，就当作未筛选，避免只剩一个看不见的筛选条件。
    val effectiveKind = kindFilter.takeIf { it.isBlank() || it in kinds }.orEmpty()
    val visibleNotices = filterNotices(allNotices, searchQuery, effectiveKind)
    val filtering = searchQuery.isNotBlank() || effectiveKind.isNotBlank()
    // 只有缓存回读/刷新落盘后才有可信时间戳；无缓存时为空，页头不显示。
    val updatedAt = screen.updatedAt
    val unboundLoginAction: (@Composable () -> Unit)? =
        if (bound) null else ({ GoLoginButton(onClick = onOpenCredentials) })

    UnionScreenScaffold(
        subtitle = if (updatedAt > 0) formatUpdatedAt(updatedAt) else null,
        onBack = onBack,
        modifier = modifier,
        actions = {
            PrismRefreshButton(
                refreshing = screen.refreshing,
                contentDescription = "刷新教务通知",
                enabled = screen.phase !is UiState.Loading,
                onClick = { load(forceRefresh = true) },
            )
        },
    ) {
        AffairRefreshColumn(
            refreshing = screen.refreshing,
            onRefresh = { load(forceRefresh = true) },
        ) {
            // 列表非空才给搜索/类型筛选，未绑定时不摆一排无用控件。
            if (allNotices.isNotEmpty()) {
                NoticesFilterBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    kinds = kinds,
                    kindFilter = effectiveKind,
                    onKindChange = { kindFilter = it },
                )
            }
            PrismScreenStateContent(
                state = screen,
                emptyIcon = Lucide.Megaphone,
                emptyTitle = if (bound) "暂无教务通知" else "登录教务后查看通知",
                emptyAction = unboundLoginAction,
                // 鉴权失效：会话过期与未绑定不同，错误态也要能一步登录。
                authAction = { GoLoginButton(onClick = onOpenCredentials) },
                onRetry = { load() },
                loadingContent = { NoticesSkeleton() },
            ) { notices ->
                Column(verticalArrangement = Arrangement.spacedBy(PrismSpace.Item)) {
                    val ready = screen.phase as? UiState.Ready
                    ready?.failedMessage?.let { message ->
                        UiFailureBanner(
                            failure = UiFailure(message, isAuth = ready.failedAuth),
                            onRetry = { load(forceRefresh = true) },
                            onLogin = onOpenCredentials,
                        )
                    }
                    // 过滤基于本次拿到的 notices；筛选组合无命中时给明确的空态，
                    // 不再复用“暂无教务通知”（那是确实没通知时的文案）。
                    if (visibleNotices.isEmpty()) {
                        NullStatus(
                            icon = Lucide.Search,
                            title = "没有匹配的通知",
                            subtitle = "换个关键词",
                            action = {
                                PrismTextButton(
                                    onClick = {
                                        searchQuery = ""
                                        kindFilter = ""
                                    },
                                ) { Text("清除筛选") }
                            },
                        )
                    } else {
                        if (filtering) {
                            Text(
                                text = "匹配 ${visibleNotices.size} 条 · 共 ${notices.size} 条",
                                style = footnoteStyle(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        PrismGroupedList {
                            visibleNotices.forEach { n ->
                                PrismRow(
                                    title = htmlToPlainText(n.title).ifBlank { "未命名通知" },
                                    subtitle = listOfNotNull(
                                        TimeText.normalize(n.date).takeIf { it.isNotBlank() },
                                        htmlToPlainText(n.source).takeIf { it.isNotBlank() },
                                    ).joinToString(" · "),
                                    leading = { IconBadge(noticeKindIcon(n.kind)) },
                                    // 与通知详情头部同 key：列表行是共享元素入口一端。
                                    modifier = Modifier.prismSharedBounds(noticeSharedKey(n)),
                                    onClick = { onOpenNotice(n) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 教务通知骨架：贴合 [NoticesScreen] 的 Ready 排版。
 *
 * 关键词搜索框 + 类型筛选 chip 行（有通知时出现）→ 四条通知行
 * （左侧类型图标 + 标题 / 日期·来源两行）。横向边距由滚动列提供。
 */
@Composable
private fun NoticesSkeleton() {
    SkeletonPage(horizontalPadding = 0.dp, topPadding = 8.dp) {
        SkeletonCard(height = 52.dp, corner = PrismShapeRole.Field)
        SkeletonChipRow(count = 3)
        repeat(4) {
            SkeletonRow(leading = true, lines = 2)
        }
    }
}

/** 通知类型筛选条：关键词搜索 + 只列出本页真实存在的类型。 */
@Composable
private fun NoticesFilterBar(
    query: String,
    onQueryChange: (String) -> Unit,
    kinds: List<String>,
    kindFilter: String,
    onKindChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StudySearchField(
            query = query,
            onQueryChange = onQueryChange,
            label = "搜索通知",
            clearContentDescription = "清除通知搜索",
        )
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PrismChip(
                label = "全部",
                selected = kindFilter.isBlank(),
                onClick = { onKindChange("") },
            )
            kinds.forEach { kind ->
                PrismChip(
                    label = noticeKindLabel(kind),
                    selected = kindFilter == kind,
                    onClick = { onKindChange(kind) },
                )
            }
        }
    }
}

/** kind 取值：news（新闻）、change（调课/停课）、general（公告）；其他原样展示。 */
private fun noticeKindLabel(kind: String): String = when (kind) {
    "news" -> "新闻"
    "change" -> "调课"
    "general" -> "公告"
    "" -> "其他"
    else -> kind
}

/** 通知类型图标：与 [noticeKindLabel] 同口径，教务首页最近通知复用同一映射。 */
internal fun noticeKindIcon(kind: String): ImageVector = when (kind) {
    "change" -> Lucide.ArrowLeftRight
    "news" -> Lucide.Megaphone
    else -> Lucide.ClipboardList
}

/** 本页真实存在的类型，按新闻 → 调课 → 公告 → 其他排序，避免出现空的筛选胶囊。 */
private fun noticeKindsOf(notices: List<JwNotice>): List<String> {
    val order = listOf("news", "change", "general")
    return notices
        .map { it.kind }
        .distinct()
        .sortedWith(
            compareBy<String> { kind ->
                val index = order.indexOf(kind)
                if (index >= 0) index else order.size
            }.thenBy { it },
        )
}

/** 关键词（标题/来源/正文）与类型筛选叠加，两者都为空时原样返回。 */
private fun filterNotices(
    notices: List<JwNotice>,
    query: String,
    kindFilter: String,
): List<JwNotice> {
    val keyword = query.trim()
    if (keyword.isEmpty() && kindFilter.isBlank()) return notices
    return notices.filter { n ->
        (kindFilter.isBlank() || n.kind == kindFilter) &&
            (
                keyword.isEmpty() ||
                    htmlToPlainText(n.title).contains(keyword, ignoreCase = true) ||
                    htmlToPlainText(n.source).contains(keyword, ignoreCase = true) ||
                    htmlToPlainText(n.body).contains(keyword, ignoreCase = true)
                )
    }
}

/** 通知行与通知详情的共享元素 key：优先用稳定 id，缺失时退回标题+日期。 */
private fun noticeSharedKey(notice: JwNotice): String =
    "notice:" + notice.id.ifBlank { "${notice.title}|${notice.date}" }

/** 通知详情：元信息、结构化正文与相关考试入口。 */
@Composable
fun NoticeDetailScreen(
    notice: JwNotice,
    onBack: () -> Unit,
    onOpenExams: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 标题和正文都可能带 HTML：先清洗再展示，旧缓存里的原始标记也不会漏出来。
    val title = remember(notice.title) { htmlToPlainText(notice.title).ifBlank { "通知" } }
    val source = remember(notice.source) { htmlToPlainText(notice.source) }
    val blocks = remember(notice.body) { parseNoticeContent(notice.body) }
    UnionScreenScaffold(
        onBack = onBack,
        modifier = modifier,
    ) { padding ->
        ScrollablePageColumn(padding = padding) {
            Column(
                // 与通知列表行同 key：进入/退出时头部边界从列表行生长到详情头部。
                modifier = Modifier.prismSharedBounds(noticeSharedKey(notice)).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(title, style = pageTitleStyle(), modifier = Modifier.semantics { heading() })
                Text(
                    text = listOfNotNull(
                        noticeKindLabel(notice.kind),
                        TimeText.normalize(notice.date).takeIf { it.isNotBlank() },
                        source.takeIf { it.isNotBlank() }?.let { "来源：$it" },
                    ).joinToString(" · "),
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            PrismCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(PrismSpace.CardHero),
            ) {
                if (blocks.isEmpty()) {
                    NullStatus(
                        icon = Lucide.Megaphone,
                        title = "暂未获取到通知正文",
                    )
                } else {
                    SelectionContainer { NoticeBody(blocks) }
                }
            }
            if (title.contains("考试")) {
                PrismButton(onClick = onOpenExams, modifier = Modifier.fillMaxWidth()) {
                    Icon(Lucide.Calendar, null)
                    Text("查看考试安排")
                }
            }
        }
    }
}

/**
 * 通知详情骨架：贴合 [NoticeDetailScreen] 的 Ready 排版。
 *
 * 标题一行 → 类型/日期/来源元信息一行 → 卡片内正文多行。
 *
 * 本页由路由直接传入已就绪的 [JwNotice]，页面自身没有 Loading 分支；
 * 骨架先按页内结构备好，待页面/路由接入加载态时直接换上即可。
 */
@Composable
private fun NoticeDetailSkeleton() {
    SkeletonPage(horizontalPadding = 0.dp, topPadding = 8.dp) {
        SkeletonTextLines(lines = 1)
        SkeletonTextLines(lines = 1)
        SkeletonTextLines(lines = 6)
    }
}
