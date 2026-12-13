package com.union.campus.ui.screens.study

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tag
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.union.campus.core.AppError
import com.union.campus.core.TimeText
import com.union.campus.core.htmlToPlainText
import com.union.campus.core.parseNoticeContent
import com.union.campus.core.userFacingMessage
import com.union.campus.data.store.EntityStore
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.JwNotice
import com.union.campus.domain.StudentRecord
import com.union.campus.ui.common.GoLoginButton
import com.union.campus.ui.common.UiState
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.formatUpdatedAt
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismChip
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismIconButton
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismRefreshContainer
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismScreenState
import com.union.campus.ui.prism.PrismScreenStateContent
import com.union.campus.ui.prism.PrismTextField
import com.union.campus.ui.prism.PrismTextButton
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
 * 两处进度同步；内容仍是可滚动的 Column，刷新失败时原样保留。
 */
@Composable
private fun AffairRefreshColumn(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    PrismRefreshContainer(
        refreshing = refreshing,
        onRefresh = onRefresh,
        modifier = modifier,
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

// ---------------- 教务事务 ----------------

/** 教务事务：学籍、异动、免修、选课、教材、教室预约、问卷、通知的集中入口。 */
@Composable
fun AcademicAffairsScreen(
    onBack: () -> Unit,
    onOpen: (String) -> Unit, // "record" / "progress" / "calendar" / "select" / "freeClassrooms" / "evaluation" / "notices"
    modifier: Modifier = Modifier,
) {
    UnionScreenScaffold(
        onBack = onBack,
        modifier = modifier,
    ) { padding ->
        val entries = listOf(
            "学籍档案" to ("姓名、院系、专业与学籍状态" to Icons.Rounded.Badge),
            "学业进展" to ("学分进度与未修课程" to Icons.AutoMirrored.Rounded.TrendingUp),
            "校历" to ("学期起止与总周数" to Icons.Rounded.CalendarMonth),
            "选课" to ("可选课程预览" to Icons.Rounded.Event),
            "空闲教室" to ("按日期查询" to Icons.Rounded.MeetingRoom),
            "教学评价" to ("待评课程" to Icons.Rounded.RateReview),
            "教务通知" to ("新闻、公告、调课与停课" to Icons.Rounded.Campaign),
        )
        val links = listOf("record", "progress", "calendar", "select", "freeClassrooms", "evaluation", "notices")
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PrismGroupedList {
                entries.forEachIndexed { i, (title, pair) ->
                    val (subtitle, icon) = pair
                    PrismRow(
                        title = title, subtitle = subtitle,
                        leading = { IconBadge(icon) },
                        onClick = { onOpen(links[i]) },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
        }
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
    // 已显示内容时，刷新不把整页换成骨架屏；顶栏按钮与下拉指示器同步表示进行中。

    /** 凭证解密是磁盘 IO：组合期与加载前都放到 IO，主线程只拿布尔结果。 */
    suspend fun boundOffMain(): Boolean = withContext(Dispatchers.IO) { jw.isBound() }

    /** 读学籍落盘缓存（含 updatedAt）：同样是磁盘 IO，不在主线程读。 */
    suspend fun readCacheOffMain(): EntityStore.Entry<StudentRecord>? =
        withContext(Dispatchers.IO) {
            entities.read(STUDENT_RECORD_CACHE_KEY, StudentRecord.serializer())
        }

    // 失败时：已有内容就保留内容只提示；否则退到上次落盘的学籍（可能已过期），比空白页有用。
    suspend fun reportFailure(message: String, isAuth: Boolean = false) {
        if (screen.data != null) {
            messenger.error(message)
            return
        }
        val cached = readCacheOffMain()
        if (cached != null) {
            screen = screen.withPhase(UiState.Ready(cached.data, cached.updatedAt))
            messenger.warning("$message · 已显示上次的学籍档案")
        } else {
            screen = screen.withPhase(UiState.Failed(message, isAuth = isAuth))
        }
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
                    // 上游只回数据；时间戳从刚写好的落盘 entry 取，读不到就不显示「更新」。
                    val record = jw.studentRecord(forceRefresh = forceRefresh)
                    val updatedAt = readCacheOffMain()?.updatedAt ?: 0L
                    screen = screen.withPhase(UiState.Ready(record, updatedAt))
                    if (forceRefresh) messenger.success("已刷新")
                }
            } catch (e: AppError.AuthExpired) {
                reportFailure(e.userMessage, isAuth = true)
            } catch (e: AppError) {
                reportFailure(e.userMessage)
            } catch (e: Exception) {
                reportFailure("学籍档案加载失败：${e.userFacingMessage()}")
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
                emptyIcon = Icons.Rounded.Badge,
                emptyTitle = if (bound) "暂无学籍档案" else "登录教务后查看学籍档案",
                emptyAction = if (bound) null else ({ GoLoginButton(onClick = onOpenCredentials) }),
                // 鉴权失效：与空态分开，直接从错误态跳到凭证中心，不让人只剩重试。
                authAction = { GoLoginButton(onClick = onOpenCredentials) },
                onRetry = { load() },
            ) { r ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PrismCard {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(r.name.ifBlank { "—" }, style = pageTitleStyle())
                            Text(
                                listOfNotNull(
                                    r.grade.takeIf { it.isNotBlank() }?.let { "$it 级" },
                                    r.major.takeIf { it.isNotBlank() },
                                    r.className.takeIf { it.isNotBlank() },
                                ).joinToString(" · "),
                                style = subheadlineStyle(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    PrismGroupedList {
                        PrismRow(title = "学号", subtitle = r.studentNo.ifBlank { "—" }, leading = { IconBadge(Icons.Rounded.Tag) })
                        PrismRow(title = "院系", subtitle = r.college.ifBlank { "—" }, leading = { IconBadge(Icons.Rounded.AccountBalance) })
                        PrismRow(title = "专业", subtitle = r.major.ifBlank { "—" }, leading = { IconBadge(Icons.Rounded.School) })
                        PrismRow(title = "学籍状态", subtitle = r.status, leading = { IconBadge(Icons.Rounded.CheckCircle) })
                        PrismRow(title = "身份证", subtitle = r.idCardMasked.ifBlank { "未提供" }, leading = { IconBadge(Icons.Rounded.Lock) })
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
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
    // 已显示内容时，刷新不把整页换成骨架屏；顶栏按钮与下拉指示器同步表示进行中。

    /** 凭证解密是磁盘 IO：组合期与加载前都放到 IO，主线程只拿布尔结果。 */
    suspend fun boundOffMain(): Boolean = withContext(Dispatchers.IO) { jw.isBound() }

    /** 读通知落盘缓存（含 updatedAt）：同样是磁盘 IO，不在主线程读。 */
    suspend fun readCacheOffMain(): EntityStore.Entry<List<JwNotice>>? =
        withContext(Dispatchers.IO) {
            entities.read(NOTICES_CACHE_KEY, ListSerializer(JwNotice.serializer()))
        }

    // 已有内容时刷新失败只提示；否则给出带重试的错误态。
    fun reportFailure(message: String, isAuth: Boolean = false) {
        if (screen.data != null) {
            messenger.error(message)
        } else {
            screen = screen.withPhase(UiState.Failed(message, isAuth = isAuth))
        }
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
                val fetched = jw.notices(forceRefresh = forceRefresh)
                if (fetched.isEmpty()) {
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
                            if (forceRefresh) {
                                messenger.error("没取到新通知，已显示上次的内容")
                            } else if (servedFromCache) {
                                messenger.warning("暂时没取到新通知，已显示上次的内容")
                            }
                        }
                        cached != null && cached.data.isNotEmpty() -> {
                            screen = screen.withPhase(UiState.Ready(cached.data, cached.updatedAt))
                            messenger.warning("暂时没取到新通知，已显示上次的内容")
                        }
                        else -> {
                            screen = screen.withPhase(UiState.Empty())
                            if (forceRefresh) messenger.error("没取到通知，请稍后重试")
                        }
                    }
                } else {
                    // 时间和数据一起取：repo 刚把这一份写进缓存，读回来就是本次拉取时间。
                    val updatedAt = readCacheOffMain()?.updatedAt ?: 0L
                    screen = screen.withPhase(UiState.Ready(fetched, updatedAt))
                    servedFromCache = false
                    if (forceRefresh) messenger.success("已刷新")
                }
            } catch (e: AppError.AuthExpired) {
                reportFailure(e.userMessage, isAuth = true)
            } catch (e: AppError) {
                reportFailure(e.userMessage)
            } catch (e: Exception) {
                reportFailure("教务通知加载失败：${e.userFacingMessage()}")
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
                emptyIcon = Icons.Rounded.Campaign,
                emptyTitle = if (bound) "暂无教务通知" else "登录教务后查看通知",
                emptyAction = unboundLoginAction,
                // 鉴权失效：会话过期与未绑定不同，错误态也要能一步登录。
                authAction = { GoLoginButton(onClick = onOpenCredentials) },
                onRetry = { load() },
            ) { notices ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // 过滤基于本次拿到的 notices；筛选组合无命中时给明确的空态，
                    // 不再复用“暂无教务通知”（那是确实没通知时的文案）。
                    if (visibleNotices.isEmpty()) {
                        NullStatus(
                            icon = Icons.Rounded.Search,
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
                        PrismGroupedList {
                            visibleNotices.forEach { n ->
                                PrismRow(
                                    title = htmlToPlainText(n.title).ifBlank { "未命名通知" },
                                    subtitle = listOfNotNull(
                                        TimeText.normalize(n.date).takeIf { it.isNotBlank() },
                                        htmlToPlainText(n.source).takeIf { it.isNotBlank() },
                                    ).joinToString(" · "),
                                    leading = {
                                        IconBadge(
                                            when (n.kind) {
                                                "change" -> Icons.Rounded.SwapHoriz
                                                "news" -> Icons.Rounded.Campaign
                                                else -> Icons.AutoMirrored.Rounded.Assignment
                                            },
                                        )
                                    },
                                    onClick = { onOpenNotice(n) },
                                )
                            }
                        }
                        if (filtering) {
                            Text(
                                text = "匹配 ${visibleNotices.size} 条 · 共 ${notices.size} 条",
                                style = footnoteStyle(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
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
        val focusManager = LocalFocusManager.current
        PrismTextField(
            value = query,
            onValueChange = onQueryChange,
            label = "搜索通知",
            leadingIcon = Icons.Rounded.Search,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            trailingIcon = if (query.isEmpty()) {
                null
            } else {
                {
                    PrismIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "清除搜索",
                        onClick = { onQueryChange("") },
                    )
                }
            },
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
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, style = pageTitleStyle())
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
                contentPadding = PaddingValues(20.dp),
            ) {
                if (blocks.isEmpty()) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Campaign,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp),
                        )
                        Text(
                            "暂未获取到通知正文",
                            style = subheadlineStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    SelectionContainer { NoticeBody(blocks) }
                }
            }
            if (title.contains("考试")) {
                PrismButton(onClick = onOpenExams, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Event, null)
                    Spacer(Modifier.width(8.dp))
                    Text("查看考试安排")
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
