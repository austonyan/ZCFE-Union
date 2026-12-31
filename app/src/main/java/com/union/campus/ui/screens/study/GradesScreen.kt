package com.union.campus.ui.screens.study

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.semantics
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ChevronDown
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.union.campus.core.AppError
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.Grade
import com.union.campus.domain.GradeBand
import com.union.campus.domain.GpaSummary
import com.union.campus.domain.GradesData
import com.union.campus.domain.Semester
import com.union.campus.domain.computeGpa
import com.union.campus.domain.formatCredits
import com.union.campus.domain.gradeBandOf
import com.union.campus.ui.common.GoLoginButton
import com.union.campus.ui.common.expansionStateLabel
import com.union.campus.ui.common.prismSharedBounds
import com.union.campus.ui.common.ScrollablePageColumn
import com.union.campus.ui.common.StateContent
import com.union.campus.ui.common.UiFailure
import com.union.campus.ui.common.UiFailureBanner
import com.union.campus.ui.common.UiState
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.dataOrNull
import com.union.campus.ui.common.formatUpdatedAt
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.prism.LocalPrismBottomInset
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismAlpha
import com.union.campus.ui.prism.PrismAnimatedText
import com.union.campus.ui.prism.PrismChip
import com.union.campus.ui.prism.MetaChip
import com.union.campus.ui.prism.PrismGpaRuler
import com.union.campus.ui.prism.PrismIconSize
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismMesh
import com.union.campus.ui.prism.PrismMeshSurface
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismRefreshContainer
import com.union.campus.ui.prism.PrismSegmented
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.PrismPillRadius
import com.union.campus.ui.prism.RefreshFeedbackMode
import com.union.campus.ui.prism.SectionFooter
import com.union.campus.ui.prism.SectionHeader
import com.union.campus.ui.prism.SkeletonCard
import com.union.campus.ui.prism.SkeletonChipRow
import com.union.campus.ui.prism.SkeletonPage
import com.union.campus.ui.prism.SkeletonRow
import com.union.campus.ui.prism.SkeletonStatRow
import com.union.campus.ui.prism.SkeletonTextLines
import com.union.campus.ui.prism.bodyStyle
import com.union.campus.ui.prism.caption2Style
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.formatGpa
import com.union.campus.ui.prism.metricSmallStyle
import com.union.campus.ui.prism.prismConnectedShape
import com.union.campus.ui.prism.prismPressChain
import com.union.campus.ui.prism.prismShape
import com.union.campus.ui.prism.rememberPrismHaptics
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.ui.prism.surfaceColorOf
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.withAlpha
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** 一次成绩加载的数据来源；刷新提示要据此区分“真的取到”还是“读了缓存”。 */
private enum class GradesLoadSource { Network, Cache, None }

/** 成绩：学期绩点尺、学分账本、按类别分组的课程列表与成绩分布。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GradesScreen(
    onOpenGrade: (Grade) -> Unit,
    onBack: () -> Unit,
    onOpenCredentials: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val jw = ServiceLocator.jwRepository
    val entities = ServiceLocator.entities

    // 页面状态用 rememberSaveable：从课程详情返回时不会退回默认学期/默认口径。
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var scoreFilter by rememberSaveable { mutableStateOf(GradeScoreFilter.All) }
    var semesters by rememberSaveable(stateSaver = SemesterListSaver) {
        mutableStateOf<List<Semester>>(emptyList())
    }
    var semesterDm by rememberSaveable { mutableStateOf("") }
    var semesterLoadError by remember { mutableStateOf<String?>(null) }
    var effective by rememberSaveable { mutableStateOf(true) }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    var state by remember { mutableStateOf<UiState<GradesData>>(UiState.Loading) }
    // 补考标记：只读原始成绩缓存里不及格的课程代码，不额外发网络请求。
    var rawFailCodes by remember { mutableStateOf<Set<String>>(emptySet()) }
    // 已显示内容时，刷新只在顶栏图标转圈，不把整页换成骨架屏。
    val messenger = LocalPrismMessenger.current
    var refreshing by remember { mutableStateOf(false) }
    // A18：页面持有可取消 Job；切换学期/口径时取消旧请求，提交前再校验响应键。
    var loadJob by remember { mutableStateOf<Job?>(null) }

    // 补考标记：每次进入/切换学期都向上游要一次原始成绩，用户不必先手动点「原始成绩」。
    LaunchedEffect(semesterDm, effective) {
        if (!effective || semesterDm.isBlank()) {
            rawFailCodes = emptySet()
            return@LaunchedEffect
        }
        // 捕获本次键：切学期/切口径后旧协程不得把旧学期的不及格码回写覆盖当前学期。
        val keyDm = semesterDm
        val keyEffective = effective
        val fromUpstream = if (jw.isBound()) {
            // 不用 runCatching 包挂起调用：显式先重抛取消，仅把真实失败降级为 null。
            try {
                jw.grades(keyDm, effective = false, forceRefresh = true)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
        // 取消已在上面重抛；键不一致说明已切学期/口径，放弃旧结果。
        if (semesterDm != keyDm || effective != keyEffective) return@LaunchedEffect
        val raw = fromUpstream ?: entities.read("jw.grades.$keyDm.0", GradesData.serializer())?.data
        rawFailCodes = raw?.grades
            ?.filter { gradeBandOf(it.score, it.gpa) == GradeBand.Fail }
            ?.map { it.courseCode }
            ?.filter { it.isNotBlank() }
            ?.toSet()
            .orEmpty()
    }

    /**
     * C23：失败时优先保留上次成功快照。有快照时在 Ready 上叠加失败横幅（failedMessage），
     * 只有“无快照的首次加载”才进入整页 Failed；提交前用 [requestKey] 校验响应仍属于当前选择。
     */
    fun commitFailure(requestKey: String, message: String, isAuth: Boolean, cached: GradesData?, cachedAt: Long) {
        if ("$semesterDm/${effective}" != requestKey) return
        val snapshot = cached ?: state.dataOrNull()
        val snapshotAt = if (cached != null) cachedAt else (state as? UiState.Ready)?.updatedAt ?: 0L
        state = if (snapshot != null) {
            UiState.Ready(snapshot, snapshotAt, failedMessage = message, failedAuth = isAuth)
        } else {
            UiState.Failed(message, isAuth = isAuth)
        }
    }

    /** 按学期与口径键读取一次成绩；提交前由调用方用 requestKey 校验请求是否仍旧是当前选择。 */
    suspend fun loadInner(force: Boolean, requestKey: String): GradesLoadSource {
        val semDm = semesterDm
        val eff = effective
        val cacheKey = "jw.grades.$semDm.${if (eff) 1 else 0}"
        if (!jw.isBound()) {
            val cached = entities.read(cacheKey, GradesData.serializer())
            if ("$semesterDm/${effective}" == requestKey) {
                state = cached?.let { UiState.Ready(it.data, it.updatedAt) }
                    ?: UiState.Empty("我的 → 凭证中心")
            }
            return if (cached != null) GradesLoadSource.Cache else GradesLoadSource.None
        }
        return try {
            val data = jw.grades(semDm, eff, forceRefresh = force)
            if ("$semesterDm/${effective}" == requestKey) {
                state = UiState.Ready(data, data.fetchedAt)
            }
            GradesLoadSource.Network
        } catch (e: AppError.AuthExpired) {
            val cached = entities.read(cacheKey, GradesData.serializer())
            commitFailure(requestKey, e.userMessage, isAuth = true, cached = cached?.data, cachedAt = cached?.updatedAt ?: 0L)
            if (cached != null) GradesLoadSource.Cache else GradesLoadSource.None
        } catch (e: AppError) {
            commitFailure(requestKey, e.userMessage, isAuth = false, cached = null, cachedAt = 0L)
            GradesLoadSource.None
        }
    }

    fun load(force: Boolean = false) {
        val requestKey = "$semesterDm/${effective}"
        // 切换学期/口径或重试是新的查询：整页进入 Loading，避免旧学期数据挂在新标题下。
        state = UiState.Loading
        // A18：取消上一个还在飞的请求，避免慢响应覆盖当前选择。
        loadJob?.cancel()
        // 只加载当前所选学期。空学期不再静默换到别的学期，由空态显式提示并给用户主动入口。
        loadJob = launchUi { loadInner(force, requestKey) }
    }

    /**
     * 空学期里用户主动点「查看最近有成绩的学期」：从当前学期往后找最近一个有成绩的学期，
     * 命中后才把 semesterDm 切过去（由 LaunchedEffect 统一加载），找不到只提示、不改选择。
     */
    fun openLatestGradedSemester() {
        val from = semesters.indexOfFirst { it.dm == semesterDm }.coerceAtLeast(0)
        val candidates = semesters.drop(from + 1).filter { it.dm != semesterDm }
        if (candidates.isEmpty()) {
            messenger.info("其余学期暂无成绩")
            return
        }
        val mode = effective
        val startDm = semesterDm
        loadJob?.cancel()
        loadJob = launchUi {
            for (candidate in candidates) {
                // 每轮先检查取消；扫描期间用户已改选学期也停手，别把选择又改回去。
                currentCoroutineContext().ensureActive()
                if (semesterDm != startDm) return@launchUi
                val key = "jw.grades.${candidate.dm}.${if (mode) 1 else 0}"
                val cached = entities.read(key, GradesData.serializer())
                if (!cached?.data?.grades.isNullOrEmpty()) {
                    if (semesterDm == startDm) semesterDm = candidate.dm
                    return@launchUi
                }
                if (jw.isBound()) {
                    // 取消原样重抛，仅把真实失败降级为 null。
                    val fetched = try {
                        jw.grades(candidate.dm, mode)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    }
                    if (!fetched?.grades.isNullOrEmpty()) {
                        if (semesterDm == startDm) semesterDm = candidate.dm
                        return@launchUi
                    }
                }
            }
            // 只有起始选择未被改动、且协程仍存活时才提示，避免覆盖新选择或离页后的状态。
            if (semesterDm == startDm) messenger.info("其余学期暂无成绩")
        }
    }

    /** 顶栏刷新：保留已显示的成绩，只向上游要一次最新数据（C23）。 */
    fun refresh() {
        if (refreshing || state is UiState.Loading) return
        refreshing = true
        val requestKey = "$semesterDm/${effective}"
        val snapshot = state.dataOrNull()
        val snapshotAt = (state as? UiState.Ready)?.updatedAt ?: 0L
        state = if (snapshot == null) UiState.Loading else UiState.Ready(snapshot, snapshotAt)
        loadJob?.cancel()
        loadJob = launchUi {
            try {
                val source = loadInner(force = true, requestKey = requestKey)
                if ("$semesterDm/${effective}" != requestKey) return@launchUi
                when {
                    // 未登录但有缓存：不冒充“已刷新”。
                    source == GradesLoadSource.Cache && !jw.isBound() ->
                        messenger.info("登录教务后才能刷新成绩")
                    // 保留快照的失败已由横幅说明、整页失败已由错误态展示，不再发同义 Toast 双写。
                    else -> when (val current = state) {
                        is UiState.Failed -> Unit
                        is UiState.Ready ->
                            if (current.failedMessage == null) messenger.success("已刷新")
                        // 空态也保留刷新反馈：未登录说明原因，已登录统一结论。
                        is UiState.Empty -> messenger.info(
                            if (jw.isBound()) "已刷新" else "登录教务后才能刷新成绩",
                        )
                        else -> Unit
                    }
                }
            } finally {
                refreshing = false
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!jw.isBound()) {
            semesterDm = ""
            semesters = emptyList()
            state = UiState.Empty("我的 → 凭证中心")
            return@LaunchedEffect
        }
        if (semesterDm.isBlank()) semesterDm = jw.currentSemesterDm()
        if (semesters.isEmpty()) {
            val list = if (jw.isBound()) {
                // 取消先重抛，避免离页取消被当成空列表继续写状态。
                try {
                    jw.semesterList()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    emptyList()
                }
            } else {
                emptyList()
            }
            semesters = list
            if (list.isEmpty()) {
                semesterLoadError = "暂时没有可用学期，请稍后重试"
                state = UiState.Failed(semesterLoadError!!)
                return@LaunchedEffect
            }
        }
        if (semesters.none { it.dm == semesterDm }) {
            semesterDm = semesters.firstOrNull { it.isCurrent }?.dm ?: semesters.first().dm
        }
        // 已取消（离页/重建）时不要再启动全局加载（load 走 launchUi，不随页面取消）。
        currentCoroutineContext().ensureActive()
        load(force = false)
    }

    // 首次由上面的 effect 负责；之后每次切学期/切口径都向上游要一次最新数据。
    var firstSelection by remember { mutableStateOf(true) }
    LaunchedEffect(semesterDm, effective) {
        if (semesterDm.isBlank()) return@LaunchedEffect
        if (firstSelection) {
            firstSelection = false
            return@LaunchedEffect
        }
        load(force = true)
    }

    val data = state.dataOrNull()
    val allGrades = data?.grades.orEmpty()
    // 课程数一直不多；缓存过滤结果，避免无关重组（搜索输入/弹窗开关等）重复遍历并构造新列表。
    val visibleGrades = remember(allGrades, searchQuery, scoreFilter) {
        filterGrades(allGrades, searchQuery, scoreFilter)
    }
    val filtering = searchQuery.isNotBlank() || scoreFilter != GradeScoreFilter.All
    val semesterName = semesters.firstOrNull { it.dm == semesterDm }?.name
        ?: semesterDm.ifBlank { "本学期" }

    // 缓存回读时才带更新时间；直接取上游时没有可信时间戳，就不写“xx 更新”。
    val updatedAt = (state as? UiState.Ready)?.updatedAt ?: 0L

    UnionScreenScaffold(
        subtitle = if (updatedAt > 0) formatUpdatedAt(updatedAt) else null,
        onBack = onBack,
        modifier = modifier,
        actions = {
            PrismRefreshButton(
                refreshing = refreshing,
                contentDescription = "刷新成绩",
                enabled = state !is UiState.Loading,
                onClick = { refresh() },
            )
        },
    ) { padding ->
        PrismRefreshContainer(
            feedbackMode = RefreshFeedbackMode.Toolbar,
            refreshing = refreshing,
            onRefresh = { refresh() },
            modifier = Modifier.padding(padding),
        ) {
            val readyData = state.dataOrNull()
            val drift = (state as? UiState.Ready)?.failedMessage
            // 会话过期后 isBound() 仍为真，登录失效要看那次失败的类型，不能看当前绑定状态。
            val driftAuth = (state as? UiState.Ready)?.failedAuth == true
            if (readyData != null && readyData.grades.isNotEmpty()) {
                // 就绪长列表：整页只保留一个 LazyColumn，学期/筛选/摘要/分段/行/分布都作为 lazy item。
                // 外层不能再套 ScrollablePageColumn，否则同向嵌套滚动会给 LazyColumn 无限高度约束。
                val summary = remember(readyData.grades) { computeGpa(readyData.grades) }
                val groupedGrades = remember(visibleGrades) { groupGrades(visibleGrades) }
                val sectionStates = rememberGradeSectionStates(groupedGrades)
                // 在组合作用域读取各分段展开状态：折叠变化会重组列表宿主并更新 item 结构，
                // 折叠分段直接不发射成绩行 item，而不是依赖 Lazy 内容 lambda 里的状态订阅。
                val expandedSections = sectionStates.mapValues { (_, state) -> state.value }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics { collectionInfo = CollectionInfo(visibleGrades.size, 1) },
                    contentPadding = PaddingValues(
                        start = PrismSpace.Page,
                        end = PrismSpace.Page,
                        bottom = PrismSpace.Bottom + LocalPrismBottomInset.current,
                    ),
                ) {
                    item(key = "semester") {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(bottom = PrismSpace.Item),
                        ) {
                            SemesterRow(
                                semesterName = semesterName,
                                effective = effective,
                                pickerOpen = sheetOpen,
                                onPickSemester = { if (semesters.isNotEmpty()) sheetOpen = true },
                                // 只改口径状态：对外请求统一由 LaunchedEffect(semesterDm, effective) 触发一次，
                                // 避免回调里再 load() 造成的同一份成绩并发加载。
                                onToggleMode = { effective = !effective },
                            )
                        }
                    }
                    item(key = "filters") {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(bottom = PrismSpace.Item),
                        ) {
                            GradesFilterBar(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                scoreFilter = scoreFilter,
                                onScoreFilterChange = { scoreFilter = it },
                            )
                        }
                    }
                    // C23：刷新失败但保留了上次成绩时，在内容上方叠加失败横幅，不整页替换。
                    if (drift != null) {
                        item(key = "failure") {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = PrismSpace.Item),
                            ) {
                                UiFailureBanner(
                                    failure = UiFailure(message = drift, isAuth = driftAuth),
                                    onRetry = { refresh() },
                                    onLogin = { onOpenCredentials() },
                                )
                            }
                        }
                    }
                    gradesContentItems(
                        data = readyData,
                        summary = summary,
                        rawFailCodes = rawFailCodes,
                        visibleGrades = visibleGrades,
                        filtering = filtering,
                        onClearFilters = {
                            searchQuery = ""
                            scoreFilter = GradeScoreFilter.All
                        },
                        onOpenGrade = onOpenGrade,
                        groupedGrades = groupedGrades,
                        sectionStates = sectionStates,
                        expandedSections = expandedSections,
                    )
                }
            } else {
                ScrollablePageColumn(padding = PaddingValues(0.dp)) {
                    SemesterRow(
                        semesterName = semesterName,
                        effective = effective,
                        pickerOpen = sheetOpen,
                        onPickSemester = { if (semesters.isNotEmpty()) sheetOpen = true },
                        // 只改口径状态：对外请求统一由 LaunchedEffect(semesterDm, effective) 触发一次，
                        // 避免回调里再 load() 造成的同一份成绩并发加载。
                        onToggleMode = { effective = !effective },
                    )

                    // 列表非空才给搜索/筛选入口，避免成绩还没出就摆一排无用控件。
                    if (allGrades.isNotEmpty()) {
                        GradesFilterBar(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            scoreFilter = scoreFilter,
                            onScoreFilterChange = { scoreFilter = it },
                        )
                    }

                    StateContent(
                        state = state,
                        emptyIcon = Lucide.Star,
                        emptyTitle = "登录教务后查看成绩",
                        // 此页的 Empty 只会在“未绑定且无缓存”时出现，直接引导去登录。
                        emptyAction = { GoLoginButton(onClick = onOpenCredentials) },
                        authAction = { GoLoginButton(onClick = onOpenCredentials) },
                        onRetry = { load() },
                        loadingContent = { GradesSkeleton() },
                    ) { current ->
                        Column(verticalArrangement = Arrangement.spacedBy(PrismSpace.Item)) {
                            if (drift != null) {
                                UiFailureBanner(
                                    failure = UiFailure(message = drift, isAuth = driftAuth),
                                    onRetry = { refresh() },
                                    onLogin = { onOpenCredentials() },
                                )
                            }
                            // 当前学期确实没有成绩：停留在该学期，显式空态；不静默换成别的学期。
                            // 有成绩的 Ready 已在上面的 LazyColumn 分支渲染，这里只处理空成绩与
                            // Loading/Failed/Empty 状态。
                            if (current.grades.isEmpty()) {
                                val canRevealLatest = semesters.any { it.dm != semesterDm }
                                val revealAction: (@Composable () -> Unit)? = if (canRevealLatest) {
                                    {
                                        PrismTextButton(onClick = { openLatestGradedSemester() }) {
                                            Text("查看最近有成绩的学期")
                                        }
                                    }
                                } else {
                                    null
                                }
                                NullStatus(
                                    icon = Lucide.Star,
                                    title = "本学期暂无成绩",
                                    subtitle = semesterName,
                                    action = revealAction,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    SemesterPickerSheet(
        visible = sheetOpen,
        onDismiss = { sheetOpen = false },
        items = semesters,
        leading = Lucide.Star,
        title = { it.name },
        detail = { sem -> "当前学期".takeIf { sem.isCurrent }.orEmpty() },
        selected = { it.dm == semesterDm },
        key = { it.dm },
        onItemClick = { sem ->
            sheetOpen = false
            if (sem.dm != semesterDm) {
                // 只改学期状态，由 LaunchedEffect(semesterDm, effective) 统一加载一次。
                semesterDm = sem.dm
            }
        },
    )
}

/**
 * 成绩页加载骨架：贴合 [GradesContent] 真实排版。
 *
 * 结构自上而下对应——筛选 chip（全部/及格/不及格）→ 绩点尺主卡 → 学分账本三列 →
 * 成绩分段（分组头 + 课程行，取两组示范）→ 成绩分布条。
 * 横向边距由外层 [ScrollablePageColumn] 统一提供（PrismSpace.Page），故此处传 0，避免双层叠加。
 */
@Composable
private fun GradesSkeleton() {
    SkeletonPage(horizontalPadding = 0.dp, topPadding = 8.dp) {
        // 顶部搜索/筛选区：成绩档位三枚 chip（全部 / 及格 / 不及格）。
        SkeletonChipRow(count = 3)

        // 绩点尺主卡（PrismGpaRuler 是 PrismCard）：大读数 + 三段色带。
        SkeletonCard(height = 140.dp, corner = PrismShapeRole.Card)

        // 学分账本：学分 / 课程（门）/ 优秀（门）三列数字。
        SkeletonStatRow(count = 3, height = 52.dp)

        // 成绩分段：两个类别分组，每组一个分组头 + 两门课程行。
        repeat(2) {
            SkeletonTextLines(lines = 1)
            repeat(2) {
                SkeletonRow(leading = false, lines = 2, trailing = true)
            }
        }

        // 成绩分布：8dp 堆叠条 + 图例。
        SkeletonTextLines(lines = 1)
        SkeletonCard(height = 8.dp, corner = PrismPillRadius)
    }
}

/** 学期选择与成绩口径分开，始终展示两个互斥选项。 */
@Composable
private fun SemesterRow(
    semesterName: String,
    effective: Boolean,
    pickerOpen: Boolean,
    onPickSemester: () -> Unit,
    onToggleMode: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SemesterSelectorRow(
            termTitle = semesterName,
            pickerOpen = pickerOpen,
            onClick = onPickSemester,
        )
        PrismSegmented(
            options = listOf("有效成绩", "原始成绩"),
            selectedIndex = if (effective) 0 else 1,
            onSelect = { index -> if ((index == 0) != effective) onToggleMode() },
            groupLabel = "成绩口径",
        )
    }
}

/**
 * 搜索与成绩档位筛选。筛选只影响课程列表，绩点尺与学分账本仍描述整个学期。
 */
@Composable
private fun GradesFilterBar(
    query: String,
    onQueryChange: (String) -> Unit,
    scoreFilter: GradeScoreFilter,
    onScoreFilterChange: (GradeScoreFilter) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StudySearchField(
            query = query,
            onQueryChange = onQueryChange,
            label = "搜索课程、代码或教师",
            clearContentDescription = "清除成绩搜索",
        )
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GradeScoreFilter.entries.forEach { filter ->
                PrismChip(
                    label = filter.label,
                    selected = filter == scoreFilter,
                    onClick = { onScoreFilterChange(filter) },
                )
            }
        }
    }
}

/**
 * 成绩内容整页惰性列表：自带 [LazyColumn]、页面横边距与底部安全留白。
 * 调用方不要再外套同向滚动容器（verticalScroll / ScrollablePageColumn），否则会给出无限高度约束；
 * [GradesScreen] 就绪分支把页头 item 与这里共用 [gradesContentItems] 拼成一个 LazyColumn。
 */
@Composable
internal fun GradesContent(
    data: GradesData,
    summary: GpaSummary,
    rawFailCodes: Set<String>,
    visibleGrades: List<Grade>,
    filtering: Boolean,
    onClearFilters: () -> Unit,
    onOpenGrade: (Grade) -> Unit,
) {
    // 分组结果只随可见成绩变化重算，避免每次重组都重新分组排序。
    val groupedGrades = remember(visibleGrades) { groupGrades(visibleGrades) }
    // 每个分段标题独立持有展开状态；过滤掉再恢复同一标题时仍保留原状态。
    val sectionStates = rememberGradeSectionStates(groupedGrades)
    // 组合作用域读取展开状态，折叠变化会重组列表宿主并更新 item 结构。
    val expandedSections = sectionStates.mapValues { (_, state) -> state.value }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .semantics { collectionInfo = CollectionInfo(visibleGrades.size, 1) },
        contentPadding = PaddingValues(
            start = PrismSpace.Page,
            end = PrismSpace.Page,
            bottom = PrismSpace.Bottom + LocalPrismBottomInset.current,
        ),
    ) {
        gradesContentItems(
            data = data,
            summary = summary,
            rawFailCodes = rawFailCodes,
            visibleGrades = visibleGrades,
            filtering = filtering,
            onClearFilters = onClearFilters,
            onOpenGrade = onOpenGrade,
            groupedGrades = groupedGrades,
            sectionStates = sectionStates,
            expandedSections = expandedSections,
        )
    }
}

/**
 * 每个分段标题的展开状态：状态 Map 由 remember 持有，分组列表变化时按标题复用，
 * 因此过滤掉再恢复同一分段仍保留原折叠状态，也不会在组合期创建未记住的状态对象。
 */
@Composable
private fun rememberGradeSectionStates(
    groupedGrades: List<Pair<String, List<Grade>>>,
): Map<String, MutableState<Boolean>> {
    val states = remember { mutableMapOf<String, MutableState<Boolean>>() }
    return remember(groupedGrades) {
        groupedGrades.associate { (title, _) ->
            title to states.getOrPut(title) { mutableStateOf(true) }
        }
    }
}

/**
 * 成绩页的惰性 item 集合：页头摘要、分段头、成绩行、分布与脚注全部按稳定 key 独立成项。
 * 页面 LazyColumn 与独立渲染的 [GradesContent] 共用这一份定义，避免两套排版/key 漂移。
 */
private fun LazyListScope.gradesContentItems(
    data: GradesData,
    summary: GpaSummary,
    rawFailCodes: Set<String>,
    visibleGrades: List<Grade>,
    filtering: Boolean,
    onClearFilters: () -> Unit,
    onOpenGrade: (Grade) -> Unit,
    groupedGrades: List<Pair<String, List<Grade>>>,
    sectionStates: Map<String, MutableState<Boolean>>,
    expandedSections: Map<String, Boolean>,
) {
    item(key = "grades-gpa", contentType = "grades-header") {
        PrismGpaRuler(
            gpa = summary.gpa.toDoubleOrNull(),
            weightedAverage = summary.weightedAverage,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = PrismSpace.Item),
        )
    }
    item(key = "grades-ledger", contentType = "grades-header") {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(bottom = PrismSpace.Item),
        ) {
            LedgerMeshCard(summary)
        }
    }
    if (filtering) {
        item(key = "grades-match-count", contentType = "grades-header") {
            Text(
                text = "匹配 ${visibleGrades.size} 门 · 共 ${data.grades.size} 门",
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = PrismSpace.Item),
            )
        }
    }
    if (visibleGrades.isEmpty()) {
        // 与“未绑定/本学期无成绩”区分开：这里只是筛选没命中。
        item(key = "grades-empty-match", contentType = "grades-empty") {
            NullStatus(
                icon = Lucide.Search,
                title = "没有匹配的课程",
                subtitle = "换个关键词",
                action = {
                    PrismTextButton(onClick = onClearFilters) { Text("清除筛选") }
                },
            )
        }
        return
    }

    var flattenedIndex = 0
    groupedGrades.forEach { (title, grades) ->
        val sectionKey = "grades-section-$title"
        val expandedState = sectionStates.getValue(title)
        item(key = "$sectionKey-header", contentType = "grades-section-header") {
            val expanded = expandedSections[title] ?: true
            val motion = rememberPrismMotion()
            Column(
                Modifier
                    .fillMaxWidth()
                    .animateItem(
                        fadeInSpec = motion.defaultEffects(),
                        placementSpec = motion.defaultSpatial(),
                        fadeOutSpec = motion.defaultEffects(),
                    )
                    // 折叠后下一分段头与前一分段头之间保留原 Column 的 12dp 节距；
                    // 展开时紧凑衔接首行（SectionHeader 自带底部 8dp）。
                    .padding(bottom = if (expanded) 0.dp else PrismSpace.Item),
            ) {
                GradeSectionHeader(
                    title = title,
                    count = grades.size,
                    expandedState = expandedState,
                )
            }
        }
        // 只发射当前展开分段的成绩行；折叠分段不占 LazyColumn 项，也不会组合屏外行。
        if (expandedSections[title] == true) {
            val seenKeys = HashSet<String>(grades.size)
            grades.forEachIndexed { index, grade ->
                val baseKey = gradeSharedKey(grade)
                // 同一门课重复出现时用组内下标兜底，避免 LazyColumn 重复 key 崩溃。
                val stableRowKey = if (seenKeys.add(baseKey)) baseKey else "$baseKey#$index"
                item(
                    key = "$sectionKey-row-$stableRowKey",
                    contentType = "grades-row",
                ) {
                    GradeRowItem(
                        grade = grade,
                        makeup = grade.courseCode in rawFailCodes &&
                            gradeBandOf(grade.score, grade.gpa) != GradeBand.Fail,
                        rowIndex = flattenedIndex + index,
                        isFirst = index == 0,
                        isLast = index == grades.lastIndex,
                        onClick = { onOpenGrade(grade) },
                    )
                }
            }
        }
        flattenedIndex += grades.size
    }

    item(key = "grades-distribution", contentType = "grades-footer") {
        val motion = rememberPrismMotion()
        GradeDistribution(
            grades = data.grades,
            modifier = Modifier
                .fillMaxWidth()
                .animateItem(
                    fadeInSpec = motion.defaultEffects(),
                    placementSpec = motion.defaultSpatial(),
                    fadeOutSpec = motion.defaultEffects(),
                )
                .padding(bottom = PrismSpace.Item),
        )
    }
    item(key = "grades-footer", contentType = "grades-footer") {
        val motion = rememberPrismMotion()
        SectionFooter(
            buildString {
                append("汇总统计仅供参考，以教务为准")
                if (summary.excludedCount > 0) {
                    append("\n${summary.excludedCount} 门成绩无法折算，未计入汇总绩点")
                }
            },
            modifier = Modifier.animateItem(
                fadeInSpec = motion.defaultEffects(),
                placementSpec = motion.defaultSpatial(),
                fadeOutSpec = motion.defaultEffects(),
            ),
        )
    }
}

/** 单个成绩分段头：读取自己的展开状态，点击只触发本分段与对应行集合更新。 */
@Composable
private fun GradeSectionHeader(
    title: String,
    count: Int,
    expandedState: MutableState<Boolean>,
) {
    val expanded = expandedState.value
    val haptics = rememberPrismHaptics()
    val interaction = remember(title) { MutableInteractionSource() }
    SectionHeader(
        title,
        action = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    "${count} 门",
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                GroupArrow(expanded = expanded)
            }
        },
        modifier = Modifier
            .prismPressChain(
                interaction,
                prismShape(PrismShapeRole.GroupInner),
                clipShape = null,
            )
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClickLabel = if (expanded) "收起分段" else "展开分段",
                onClick = {
                    haptics.tap()
                    expandedState.value = !expandedState.value
                },
            )
            .semantics { stateDescription = expansionStateLabel(expanded) },
    )
}

/**
 * 惰性成绩行：逐项复刻 PrismGroupedList 的首/中/末连接圆角、2dp 行间隙与容器底色，
 * 同时把按压缩放、ink、共享元素与合并读屏语义留在行本体上。
 */
@Composable
private fun LazyItemScope.GradeRowItem(
    grade: Grade,
    makeup: Boolean,
    rowIndex: Int,
    isFirst: Boolean,
    isLast: Boolean,
    onClick: () -> Unit,
) {
    val motion = rememberPrismMotion()
    val shape = prismConnectedShape(first = isFirst, last = isLast)
    val container = surfaceColorOf(SurfaceLevel.Card)
    Box(
        Modifier
            .fillMaxWidth()
            .animateItem(
                fadeInSpec = motion.defaultEffects(),
                placementSpec = motion.defaultSpatial(),
                fadeOutSpec = motion.defaultEffects(),
            )
            // 与 PrismRecordRow 的惰性分组口径一致：行间 2dp 用上下各 1dp 留缝，
            // 分段末行底部追加 12dp 节距，与下一个分段头/分布区保持原 Column 间距。
            .padding(
                top = if (isFirst) 0.dp else 1.dp,
                bottom = if (isLast) PrismSpace.Item else 1.dp,
            ),
    ) {
        GradeRow(
            grade = grade,
            makeup = makeup,
            rowIndex = rowIndex,
            onClick = onClick,
            modifier = Modifier
                .clip(shape)
                .background(container, shape),
        )
    }
}

/** 折叠箭头：动画状态读取下沉到自身 graphicsLayer，折叠/展开的 spring 期间只更新这一枚图标，
 *  不再每帧重组整块成绩内容（GPA 尺 / 账本 / 所有分组与 GradeRow）。 */
@Composable
private fun GroupArrow(expanded: Boolean) {
    val motion = rememberPrismMotion()
    val angle = animateFloatAsState(
        targetValue = if (expanded) 0f else -90f,
        animationSpec = motion.defaultSpatial(),
        label = "grades-group-arrow",
    )
    Icon(
        Lucide.ChevronDown,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .size(PrismIconSize.Chevron)
            .graphicsLayer { rotationZ = angle.value },
    )
}

/** 学分账本：三列等宽数字 + caption2 标签，不加容器。 */
@Composable
private fun LedgerRow(summary: GpaSummary, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(PrismSpace.Item),
    ) {
        LedgerCell(formatCredits(summary.credits), "学分", Modifier.weight(1f))
        LedgerCell(summary.courseCount.toString(), "课程（门）", Modifier.weight(1f))
        LedgerCell(summary.excellentCount.toString(), "优秀（门）", Modifier.weight(1f))
    }
}

/**
 * 学分账本指标卡：唯一一处低透明 Mesh 氛围。
 * 绩点尺（PrismGpaRuler）作为页面主高光保持实色不动；这里让三列指标落在一层柔和渐变面板上，
 * 既延续视觉层级，又避免整页铺满渐变。
 */
@Composable
private fun LedgerMeshCard(summary: GpaSummary) {
    PrismMeshSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = prismShape(PrismShapeRole.Card),
        alpha = PrismMesh.SurfaceAlpha,
        containerColor = surfaceColorOf(SurfaceLevel.Card),
    ) {
        LedgerRow(summary, Modifier.padding(PaddingValues(PrismSpace.Card)))
    }
}

@Composable
private fun LedgerCell(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PrismAnimatedText(
            text = value,
            style = metricSmallStyle(),
            color = MaterialTheme.colorScheme.onSurface,
            contentAlignment = Alignment.Center,
        )
        Text(
            text = label,
            style = caption2Style(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            // 三列窄标签允许换行到两行，再超才省略，避免 2.0× 硬裁。
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/** 课程行：3dp 等级色标 + 课名/元信息（可带补考标签）+ 右对齐分数。 */
@Composable
private fun GradeRow(
    grade: Grade,
    makeup: Boolean,
    rowIndex: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val band = gradeBandOf(grade.score, grade.gpa)
    val haptics = rememberPrismHaptics()
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier
            .fillMaxWidth()
            // 与成绩详情 DetailHeroCard 同 key：列表行是共享元素的入口一端。
            .prismSharedBounds(gradeSharedKey(grade))
            // 整行合并成一个读屏节点，并保留列表项位置信息（CollectionInfo 在列表容器上）。
            .semantics(mergeDescendants = true) {
                collectionItemInfo = CollectionItemInfo(rowIndex, 1, 0, 1)
            }
            .prismPressChain(
                interaction,
                prismShape(PrismShapeRole.GroupInner),
                clipShape = null,
            )
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = { haptics.tap(); onClick() },
            )
            .defaultMinSize(minHeight = 56.dp)
            .padding(horizontal = PrismSpace.RowHorizontal, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            Modifier
                .width(3.dp)
                .height(36.dp)
                .clip(prismShape(2f))
                .background(bandColor(band)),
        )
        Column(Modifier.weight(1f)) {
            Text(
                grade.courseName,
                style = bodyStyle(),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    gradeSubtitle(grade, band),
                    style = subheadlineStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (makeup) MakeupBadge()
            }
        }
        Text(
            text = grade.score.ifBlank { "—" },
            style = metricSmallStyle(),
            color = if (band == GradeBand.Fail) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            textAlign = TextAlign.End,
            maxLines = 1,
        )
    }
}

/** 补考通过小标签：caption2 主色文字、主色 Track 档底。 */
@Composable
private fun MakeupBadge() {
    MetaChip(
        text = "补考",
        color = MaterialTheme.colorScheme.primary.withAlpha(PrismAlpha.Track),
        contentColor = MaterialTheme.colorScheme.primary,
        modifier = Modifier.clearAndSetSemantics { contentDescription = "补考" },
    )
}

/** 成绩分布：按学分加权的堆叠条 + 图例。 */
@Composable
private fun GradeDistribution(grades: List<Grade>, modifier: Modifier = Modifier) {
    val entries = remember(grades) {
        DistributionBands
            .map { band ->
                band to grades
                    .filter { gradeBandOf(it.score, it.gpa) == band }
                    .sumOf { it.credits.trim().toDoubleOrNull() ?: 0.0 }
            }
            .filter { it.second > 0.0 }
    }
    if (entries.isEmpty()) return

    Column(modifier.fillMaxWidth()) {
        SectionHeader("成绩分布")
        Row(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(prismShape(Float.MAX_VALUE)),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            entries.forEach { (band, credits) ->
                Box(
                    Modifier
                        .weight(credits.toFloat())
                        .fillMaxHeight()
                        .background(bandColor(band)),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = entries.joinToString(" · ") { (band, credits) ->
                "${band.label} ${formatCredits(credits)} 学分"
            },
            style = caption2Style(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 等级色：只占语义位，跟着主题预设走。 */
@Composable
private fun bandColor(band: GradeBand): Color = when (band) {
    GradeBand.Excellent -> MaterialTheme.colorScheme.primary
    GradeBand.Good -> MaterialTheme.colorScheme.tertiary
    GradeBand.Medium -> MaterialTheme.colorScheme.onSurfaceVariant
    GradeBand.Pass -> MaterialTheme.colorScheme.outline
    GradeBand.Fail -> MaterialTheme.colorScheme.error
    GradeBand.Unknown -> MaterialTheme.colorScheme.outline
}

private val DistributionBands = listOf(
    GradeBand.Excellent,
    GradeBand.Good,
    GradeBand.Medium,
    GradeBand.Pass,
    GradeBand.Fail,
)

/** 筛选口径：全部 / 及格（不含缺考等无法判定的）/ 不及格。 */
private enum class GradeScoreFilter(val label: String) {
    All("全部"),
    Passed("及格"),
    Failed("不及格"),
}

/**
 * 课程名 / 课程代码 / 类别 / 任课教师 做包含匹配（忽略大小写）。
 * 空查询 + 全部口径时原样返回，不额外复制列表。
 */
private fun filterGrades(
    grades: List<Grade>,
    query: String,
    scoreFilter: GradeScoreFilter,
): List<Grade> {
    val keyword = query.trim()
    if (keyword.isEmpty() && scoreFilter == GradeScoreFilter.All) return grades
    return grades.filter { grade ->
        val band = gradeBandOf(grade.score, grade.gpa)
        val bandMatches = when (scoreFilter) {
            GradeScoreFilter.All -> true
            GradeScoreFilter.Passed -> band != GradeBand.Fail && band != GradeBand.Unknown
            GradeScoreFilter.Failed -> band == GradeBand.Fail
        }
        bandMatches && (
            keyword.isEmpty() ||
                grade.courseName.contains(keyword, ignoreCase = true) ||
                grade.courseCode.contains(keyword, ignoreCase = true) ||
                grade.category.contains(keyword, ignoreCase = true) ||
                teacherOf(grade).contains(keyword, ignoreCase = true)
            )
    }
}

/**
 * 任课教师：不同学期的教务字段名不一致，先按常见键名取，取不到再看含“教师/任课”的键。
 * 成绩行不展示教师，仅用于搜索命中。
 */
private fun teacherOf(grade: Grade): String {
    val preferred = listOf("rkjs", "jsmc", "skls", "teacher", "jsxm", "jsdm", "任课教师", "教师")
    preferred.firstNotNullOfOrNull { key ->
        grade.raw[key]?.trim()?.takeIf { it.isNotBlank() }
    }?.let { return it }
    return grade.raw.entries.firstOrNull { (key, _) ->
        key.contains("教师") || key.contains("老师") || key.contains("任课")
    }?.value?.trim().orEmpty()
}

/** 学期列表跨页面返回保存：flat 成 dm/name/isCurrent 三元组。 */
private val SemesterListSaver = listSaver<List<Semester>, String>(
    save = { list -> list.flatMap { listOf(it.dm, it.name, it.isCurrent.toString()) } },
    restore = { flat ->
        flat.chunked(3)
            .filter { it.size == 3 }
            .map { Semester(dm = it[0], name = it[1], isCurrent = it[2].toBoolean()) }
    },
)

private val CategoryOrder = listOf("必修", "选修", "通识")

/** 按课程类别分组：必修 → 选修 → 通识；类别全空时退回单组「全部课程」。 */
private fun groupGrades(grades: List<Grade>): List<Pair<String, List<Grade>>> {
    if (grades.all { it.category.isBlank() }) {
        return listOf("全部课程" to sortGrades(grades))
    }
    return grades
        .groupBy { categoryGroupOf(it.category) }
        .mapValues { (_, list) -> sortGrades(list) }
        .toList()
        .sortedBy { (name, _) ->
            val index = CategoryOrder.indexOf(name)
            if (index >= 0) index else CategoryOrder.lastIndex
        }
}

private fun categoryGroupOf(category: String): String =
    // 仓内无真实类别样本，仅识别「通识」子串，不推断别名；其余历史口径不变。
    if (category.contains("通识")) "通识" else
    // 历史口径：任选→选修，其余（必修/限选/公共/专业课）→必修。
    if (category.contains("任选")) "选修" else "必修"

/** 组内排序：分数降序，同分按学分降序，无法识别的成绩落底。 */
private fun sortGrades(grades: List<Grade>): List<Grade> =
    grades.sortedWith(
        compareByDescending<Grade> { sortScoreOf(it) }
            .thenByDescending { it.credits.trim().toDoubleOrNull() ?: 0.0 },
    )

private fun sortScoreOf(grade: Grade): Double =
    grade.score.trim().toDoubleOrNull() ?: when (gradeBandOf(grade.score, grade.gpa)) {
        GradeBand.Excellent -> 95.0
        GradeBand.Good -> 85.0
        GradeBand.Medium -> 75.0
        GradeBand.Pass -> 65.0
        GradeBand.Fail -> 50.0
        GradeBand.Unknown -> -1.0
    }

/** 元信息：学分 · 绩点 · 等级；空值整段省略。 */
private fun gradeSubtitle(grade: Grade, band: GradeBand): String = buildList {
    grade.credits.trim().takeIf { it.isNotBlank() }?.let { add("$it 学分") }
    grade.gpa.trim().takeIf { it.isNotBlank() }?.let { add("${formatGpa(it.toString())} 绩点") }
    if (band == GradeBand.Unknown) {
        grade.score.trim().takeIf { it.isNotBlank() }?.let { add(it) }
    } else {
        add(band.label)
    }
}.joinToString(" · ")
