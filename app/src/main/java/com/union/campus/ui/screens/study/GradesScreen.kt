package com.union.campus.ui.screens.study

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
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
import com.union.campus.domain.gradeBandOf
import com.union.campus.ui.common.GoLoginButton
import com.union.campus.ui.common.StateContent
import com.union.campus.ui.common.UiFailure
import com.union.campus.ui.common.UiFailureBanner
import com.union.campus.ui.common.UiState
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.dataOrNull
import com.union.campus.ui.common.failWith
import com.union.campus.ui.common.formatUpdatedAt
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismAlpha
import com.union.campus.ui.prism.PrismAnimatedText
import com.union.campus.ui.prism.PrismChip
import com.union.campus.ui.prism.PrismCorner
import com.union.campus.ui.prism.PrismGpaRuler
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismIconButton
import com.union.campus.ui.prism.PrismMotion
import com.union.campus.ui.prism.PrismRecordEntry
import com.union.campus.ui.prism.PrismRecordTable
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismSegmented
import com.union.campus.ui.prism.PrismShape
import com.union.campus.ui.prism.PrismSnapSheet
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.PrismTextField
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.SectionHeader
import com.union.campus.ui.prism.bodyStyle
import com.union.campus.ui.prism.caption2Style
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.metricSmallStyle
import com.union.campus.ui.prism.prismPressScale
import com.union.campus.ui.prism.prismShape
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.ui.prism.withAlpha
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    var effective by rememberSaveable { mutableStateOf(true) }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    // 用户手动选过学期后，不再自动跳到"最近一个有成绩的学期"。
    var userPicked by rememberSaveable { mutableStateOf(false) }
    var state by remember { mutableStateOf<UiState<GradesData>>(UiState.Loading) }
    // 已显示成绩的查询键（学期 + 口径）：只有同一次查询失败才允许保留旧内容，
    // 换学期/换口径失败时旧成绩不会冒充新学期（C23）。
    var shownKey by remember { mutableStateOf("") }
    // 内容仍在时的刷新失败提示：叠在 Ready 上，不把已经读到的成绩整页清掉。
    var failure by remember { mutableStateOf<UiFailure?>(null) }
    // 补考标记：只读原始成绩缓存里不及格的课程代码，不额外发网络请求。
    var rawFailCodes by remember { mutableStateOf<Set<String>>(emptySet()) }
    // 已显示内容时，刷新只在顶栏图标转圈，不把整页换成骨架屏。
    val messenger = LocalPrismMessenger.current
    var refreshing by remember { mutableStateOf(false) }

    // 补考标记：每次进入/切换学期都向上游要一次原始成绩，用户不必先手动点「原始成绩」。
    LaunchedEffect(semesterDm, effective) {
        if (!effective || semesterDm.isBlank()) {
            rawFailCodes = emptySet()
            return@LaunchedEffect
        }
        val fromUpstream = if (jw.isBound()) {
            runCatching { jw.grades(semesterDm, effective = false, forceRefresh = true) }.getOrNull()
        } else {
            null
        }
        val raw = fromUpstream ?: entities.read("jw.grades.$semesterDm.0", GradesData.serializer())?.data
        rawFailCodes = raw?.grades
            ?.filter { gradeBandOf(it.score, it.gpa) == GradeBand.Fail }
            ?.map { it.courseCode }
            ?.filter { it.isNotBlank() }
            ?.toSet()
            .orEmpty()
    }

    fun gradesKey(dm: String = semesterDm, eff: Boolean = effective) =
        "jw.grades.$dm.${if (eff) 1 else 0}"

    /** 成功拿到一份成绩：记住它属于哪次查询，失败提示随之清空。 */
    fun applyReady(data: GradesData, updatedAt: Long, key: String, warn: UiFailure? = null) {
        state = UiState.Ready(data, updatedAt)
        shownKey = key
        failure = warn
    }

    /**
     * 失败落到状态上（C23 契约，与学籍/电费同一套）：
     * 同一次查询已显示过成绩就保留 Ready 只叠横幅；没有内容时退到上次落盘的缓存；
     * 连缓存都没有才整页 Failed。
     */
    suspend fun applyFailure(f: UiFailure) {
        val current = state
        if (current is UiState.Ready && shownKey == gradesKey()) {
            val result = current.failWith(f)
            state = result.state
            failure = result.failure
            return
        }
        val key = gradesKey()
        val cached = entities.read(key, GradesData.serializer())
        if (cached != null) {
            // 断网/会话过期但缓存还在：先把上次的成绩显示出来，横幅说明这是旧数据。
            applyReady(cached.data, cached.updatedAt, key, warn = f)
            return
        }
        // 走到这里说明屏幕上没有当前查询的可展示成绩（或那份属于别的学期/口径）：
        // 整页失败，绝不把上一次查询的成绩留在新学期的标题下。
        state = UiState.Failed(f.message, isAuth = f.isAuth)
        failure = null
    }

    suspend fun loadInner(force: Boolean): GradesLoadSource {
        val key = gradesKey()
        if (!jw.isBound()) {
            val cached = entities.read(key, GradesData.serializer())
            if (cached != null) {
                applyReady(cached.data, cached.updatedAt, key)
            } else {
                state = UiState.Empty("到「我的 → 凭证中心」登录教务")
                shownKey = ""
                failure = null
            }
            return if (cached != null) GradesLoadSource.Cache else GradesLoadSource.None
        }
        return try {
            applyReady(jw.grades(semesterDm, effective, forceRefresh = force), 0L, key)
            GradesLoadSource.Network
        } catch (e: AppError.AuthExpired) {
            // 会话过期：有内容就留着（横幅带「重新登录」），没内容才整页失败。
            applyFailure(UiFailure(e.userMessage, isAuth = true))
            GradesLoadSource.None
        } catch (e: AppError) {
            applyFailure(UiFailure(e.userMessage))
            GradesLoadSource.None
        }
    }

    fun load(force: Boolean = false) {
        state = UiState.Loading
        failure = null
        launchUi {
            loadInner(force)
            // 当前学期还没有成绩时，自动退到最近一个有成绩的学期（只在用户没手动选过时）。
            if (!userPicked && state.dataOrNull()?.grades.isNullOrEmpty() && semesters.size > 1) {
                val from = semesters.indexOfFirst { it.dm == semesterDm }.coerceAtLeast(0)
                var networkTries = 0
                for (candidate in semesters.drop(from + 1)) {
                    val key = gradesKey(candidate.dm, effective)
                    val cached = entities.read(key, GradesData.serializer())
                    if (!cached?.data?.grades.isNullOrEmpty()) {
                        semesterDm = candidate.dm
                        applyReady(cached.data, cached.updatedAt, key)
                        // 走到回退学期时如果是用户触发的，同样走一次上游。
                        if (force && jw.isBound()) {
                            runCatching { jw.grades(candidate.dm, effective, forceRefresh = true) }
                                .getOrNull()?.let { applyReady(it, 0L, key) }
                        }
                        return@launchUi
                    }
                    if (jw.isBound() && networkTries < 2) {
                        networkTries++
                        val fetched = runCatching { jw.grades(candidate.dm, effective) }.getOrNull()
                        if (!fetched?.grades.isNullOrEmpty()) {
                            semesterDm = candidate.dm
                            applyReady(fetched, 0L, key)
                            return@launchUi
                        }
                    }
                }
            }
        }
    }

    /** 顶栏刷新：保留已显示的成绩，只向上游要一次最新数据。 */
    fun refresh() {
        if (refreshing || state is UiState.Loading) return
        refreshing = true
        launchUi {
            try {
                val source = loadInner(force = true)
                val failed = failure
                when {
                    // 保留旧内容时的失败提示：内容还在，但别冒充“已刷新”。
                    failed != null && failed.isAuth ->
                        messenger.warning("登录已失效，显示上次成绩。重新登录后更新。")
                    failed != null -> messenger.error(failed.message)
                    // 未登录但有缓存：不冒充“已刷新”。
                    source == GradesLoadSource.Cache -> messenger.info("登录教务后才能同步成绩")
                    else -> when (val current = state) {
                        is UiState.Failed -> messenger.error(current.message)
                        is UiState.Ready -> messenger.success("成绩已刷新")
                        // 空态也要有反馈：未登录说清楚原因，已登录说明这门课还没出分。
                        is UiState.Empty -> messenger.info(
                            if (jw.isBound()) "已刷新，暂无成绩" else "登录教务后才能同步成绩",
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
        if (semesterDm.isBlank()) semesterDm = jw.currentSemesterDm()
        if (semesters.isEmpty()) {
            val list = if (jw.isBound()) {
                runCatching { jw.semesterList() }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            semesters = if (list.isNotEmpty()) {
                list
            } else {
                listOf(Semester(semesterDm, semesterDm, true))
            }
        }
        if (semesters.none { it.dm == semesterDm }) {
            semesterDm = semesters.firstOrNull { it.isCurrent }?.dm ?: semesters.first().dm
        }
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
    // 课程数一直不多，每次重组现算比 remember 一份派生列表更不容易和刷新结果错位。
    val visibleGrades = filterGrades(allGrades, searchQuery, scoreFilter)
    val filtering = searchQuery.isNotBlank() || scoreFilter != GradeScoreFilter.All
    val summary = data?.grades?.let { computeGpa(it) }
    val semesterName = semesters.firstOrNull { it.dm == semesterDm }?.name
        ?: semesterDm.ifBlank { "本学期" }

    // 缓存回读时带 entry 的 updatedAt；直接取上游时用数据自带的 fetchedAt。
    // 两者都没有就不写“xx 更新”，不拿当前时间冒充同步时间。
    val updatedAt = (state as? UiState.Ready)?.updatedAt?.takeIf { it > 0 }
        ?: data?.fetchedAt
        ?: 0L

    UnionScreenScaffold(
        title = "成绩",
        subtitle = if (updatedAt > 0) "数据 ${formatUpdatedAt(updatedAt)}" else null,
        onBack = onBack,
        modifier = modifier,
        actions = {
            PrismRefreshButton(
                refreshing = refreshing,
                contentDescription = "刷新成绩",
                enabled = state !is UiState.Loading,
                onClick = { refresh() },
            )
            PrismIconButton(
                icon = Icons.Outlined.Share,
                contentDescription = "复制成绩",
                enabled = !data?.grades.isNullOrEmpty(),
                onClick = { /* 分享：生成脱敏成绩卡片文本 */ launchUi { shareGrades(summary, data) } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = PrismSpace.Bottom),
            verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
        ) {
            SemesterRow(
                semesterName = semesterName,
                effective = effective,
                onPickSemester = { if (semesters.isNotEmpty()) sheetOpen = true },
                // 只改口径状态：对外请求统一由 LaunchedEffect(semesterDm, effective) 触发一次，
                // 避免回调里再 load() 造成的同一份成绩并发加载。
                onToggleMode = { effective = !effective },
            )

            // 刷新失败但成绩还在：横幅叠在学期行下方，已读到的成绩一条都不丢（C23）。
            val activeFailure = failure
            if (activeFailure != null && state is UiState.Ready) {
                UiFailureBanner(
                    failure = activeFailure,
                    onRetry = { refresh() },
                    onLogin = onOpenCredentials,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth(),
                )
            }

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
                emptyIcon = Icons.Rounded.Grade,
                emptyTitle = "登录教务后查看成绩",
                // 此页的 Empty 只会在“未绑定且无缓存”时出现，直接引导去登录。
                emptyAction = { GoLoginButton(onClick = onOpenCredentials) },
                authAction = { GoLoginButton(onClick = onOpenCredentials) },
                onRetry = { load() },
            ) { current ->
                Column(verticalArrangement = Arrangement.spacedBy(PrismSpace.Item)) {
                    if (current.grades.isEmpty()) {
                        NullStatus(
                            icon = Icons.Rounded.Grade,
                            title = "暂无成绩",
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    } else {
                        GradesContent(
                            data = current,
                            summary = computeGpa(current.grades),
                            rawFailCodes = rawFailCodes,
                            visibleGrades = visibleGrades,
                            filtering = filtering,
                            onClearFilters = {
                                searchQuery = ""
                                scoreFilter = GradeScoreFilter.All
                            },
                            onOpenGrade = onOpenGrade,
                        )
                    }
                }
            }
        }
    }

    PrismSnapSheet(visible = sheetOpen, onDismiss = { sheetOpen = false }, paneTitle = "选择学期") {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PrismRecordTable(
                entries = semesters.map { sem ->
                    PrismRecordEntry(
                        title = sem.name,
                        detail = "当前学期".takeIf { sem.isCurrent }.orEmpty(),
                        selected = sem.dm == semesterDm,
                        key = sem.dm,
                    )
                },
                leading = Icons.Rounded.Grade,
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                onEntryClick = { entry ->
                    val dm = entry.key.orEmpty()
                    sheetOpen = false
                    if (dm != semesterDm) {
                        userPicked = true
                        // 同上：只改学期状态，由 LaunchedEffect(semesterDm, effective) 统一加载一次。
                        semesterDm = dm
                    }
                },
            )
        }
    }
}

/** 学期选择与成绩口径分开，始终展示两个互斥选项。 */
@Composable
private fun SemesterRow(
    semesterName: String,
    effective: Boolean,
    onPickSemester: () -> Unit,
    onToggleMode: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val interaction = remember { MutableInteractionSource() }
        Row(
            Modifier
                .fillMaxWidth()
                .clip(prismShape(PrismCorner.Sm))
                .prismPressScale(interaction)
                .clickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClickLabel = "选择学期",
                    onClick = onPickSemester,
                )
                .defaultMinSize(minHeight = 48.dp)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = semesterName,
                style = bodyStyle(),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                Icons.Rounded.ArrowDropDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        PrismSegmented(
            options = listOf("有效成绩", "原始成绩"),
            selectedIndex = if (effective) 0 else 1,
            onSelect = { index -> if ((index == 0) != effective) onToggleMode() },
        )
    }
}

/**
 * 搜索与及格/挂科筛选。筛选只影响课程列表，绩点尺与学分账本仍描述整个学期。
 */
@Composable
private fun GradesFilterBar(
    query: String,
    onQueryChange: (String) -> Unit,
    scoreFilter: GradeScoreFilter,
    onScoreFilterChange: (GradeScoreFilter) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val focusManager = LocalFocusManager.current
        PrismTextField(
            value = query,
            onValueChange = onQueryChange,
            label = "搜索课程、代码或教师",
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

@Composable
private fun GradesContent(
    data: GradesData,
    summary: GpaSummary,
    rawFailCodes: Set<String>,
    visibleGrades: List<Grade>,
    filtering: Boolean,
    onClearFilters: () -> Unit,
    onOpenGrade: (Grade) -> Unit,
) {
    PrismGpaRuler(
        gpa = summary.gpa.toDoubleOrNull(),
        weightedAverage = summary.weightedAverage,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
    LedgerRow(summary)
    if (filtering) {
        Text(
            text = "匹配 ${visibleGrades.size} 门 · 共 ${data.grades.size} 门",
            style = footnoteStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
    val motion = rememberPrismMotion()
    // 成绩分段默认全部展开；点标题可收起，高度变化走 animateContentSize。
    var collapsedGroups by remember { mutableStateOf<Set<String>>(emptySet()) }
    if (visibleGrades.isEmpty()) {
        // 与“未绑定/本学期无成绩”区分开：这里只是筛选没命中。
        NullStatus(
            icon = Icons.Rounded.Search,
            title = "没有匹配的课程",
            modifier = Modifier.padding(horizontal = 16.dp),
            action = {
                PrismTextButton(onClick = onClearFilters) { Text("清除筛选") }
            },
        )
        return
    }
    groupGrades(visibleGrades).forEach { (title, grades) ->
        val expanded = title !in collapsedGroups
        Column(
            Modifier
                .fillMaxWidth()
                .animateContentSize(motion.tween(PrismMotion.Quick))
                .padding(horizontal = 16.dp),
        ) {
            SectionHeader(
                title,
                action = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            "${grades.size} 门",
                            style = footnoteStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Icon(
                            Icons.Rounded.ArrowDropDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(18.dp)
                                .rotate(if (expanded) 0f else -90f),
                        )
                    }
                },
                modifier = Modifier.clickable(
                    role = Role.Button,
                    onClickLabel = if (expanded) "收起分段" else "展开分段",
                    onClick = {
                        collapsedGroups = if (expanded) collapsedGroups + title else collapsedGroups - title
                    },
                ),
            )
            if (expanded) {
                PrismGroupedList {
                    grades.forEach { grade ->
                        GradeRow(
                            grade = grade,
                            makeup = grade.courseCode in rawFailCodes &&
                                gradeBandOf(grade.score, grade.gpa) != GradeBand.Fail,
                            onClick = { onOpenGrade(grade) },
                        )
                    }
                }
            }
        }
    }
    GradeDistribution(data.grades)
    Text(
        text = buildString {
            append("汇总统计仅供参考，以教务为准")
            if (summary.excludedCount > 0) {
                append("\n${summary.excludedCount} 门成绩无法折算，未计入汇总绩点")
            }
        },
        style = footnoteStyle(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

/** 学分账本：三列等宽数字 + caption2 标签，不加容器。 */
@Composable
private fun LedgerRow(summary: GpaSummary) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LedgerCell(formatCredits(summary.credits), "学分", Modifier.weight(1f))
        LedgerCell(summary.courseCount.toString(), "门", Modifier.weight(1f))
        LedgerCell(summary.excellentCount.toString(), "门优秀", Modifier.weight(1f))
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
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

/** 课程行：3dp 等级色标 + 课名/元信息（可带补考标签）+ 右对齐分数。 */
@Composable
private fun GradeRow(grade: Grade, makeup: Boolean, onClick: () -> Unit) {
    val band = gradeBandOf(grade.score, grade.gpa)
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .prismPressScale(interaction)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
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

/** 补考通过小标签：11dp 主色文字、主色 12% 底、4dp 圆角、左右 5dp 内边距。 */
@Composable
private fun MakeupBadge() {
    Box(
        Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.primary.withAlpha(MakeupBadgeAlpha))
            .clearAndSetSemantics { contentDescription = "补考" }
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(
            "补考",
            style = caption2Style(),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
        )
    }
}

private const val MakeupBadgeAlpha = 0.12f

/** 成绩分布：按学分加权的堆叠条 + 图例。 */
@Composable
private fun GradeDistribution(grades: List<Grade>) {
    val entries = DistributionBands
        .map { band ->
            band to grades
                .filter { gradeBandOf(it.score, it.gpa) == band }
                .sumOf { it.credits.trim().toDoubleOrNull() ?: 0.0 }
        }
        .filter { it.second > 0.0 }
    if (entries.isEmpty()) return

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        SectionHeader("成绩分布")
        Row(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(PrismShape(Float.MAX_VALUE)),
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
                "${band.label} ${String.format(Locale.ROOT, "%.1f", credits)}"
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
    GradeBand.Pass -> MaterialTheme.colorScheme.onSurfaceVariant.withAlpha(PrismAlpha.Secondary)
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

/** 筛选口径：全部 / 及格（不含缺考等无法判定的）/ 挂科。 */
private enum class GradeScoreFilter(val label: String) {
    All("全部"),
    Passed("及格"),
    Failed("挂科"),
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

private val CategoryOrder = listOf("必修", "选修", "通识", "其他")

/** 按课程类别分组：必修 → 选修 → 通识 → 其他；类别全空时退回单组「全部课程」。 */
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
    // 教务只有「公共课/任选课」算选修，其余（必修/限选/公共/专业课）统一算必修。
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
    grade.gpa.trim().takeIf { it.isNotBlank() }?.let { add("$it 绩点") }
    if (band == GradeBand.Unknown) {
        grade.score.trim().takeIf { it.isNotBlank() }?.let { add(it) }
    } else {
        add(band.label)
    }
}.joinToString(" · ")

private fun formatCredits(value: Double): String =
    String.format(Locale.ROOT, "%.1f", value).removeSuffix(".0")

private suspend fun shareGrades(summary: GpaSummary?, data: GradesData?) {
    if (data == null) return
    val text = buildString {
        appendLine("学期成绩（学号已隐藏）")
        appendLine("汇总绩点 ${summary?.gpa ?: "—"} · 加权平均 ${summary?.weightedAverage ?: "—"}")
        data.grades.forEach { appendLine("${it.courseName}：${it.score} · ${it.credits} 学分") }
        appendLine("— 来自 郑财校园")
    }
    shareText(text)
}

suspend fun shareText(text: String) {
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
        // 通过剪贴板分享（跨应用分享 intent 需 Activity 上下文，MVP 用剪贴板 + 系统分享入口）
        val clipboard = com.union.campus.UnionApplicationHolder.clipboard
        clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("union", text))
    }
}
