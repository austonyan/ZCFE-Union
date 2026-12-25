package com.union.campus.ui.screens.study

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Calendar
import com.composables.icons.lucide.CalendarDays
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.union.campus.core.TimeText
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.SchoolCalendar
import com.union.campus.domain.Semester
import com.union.campus.ui.common.GoLoginButton
import com.union.campus.ui.common.UiFailure
import com.union.campus.ui.common.UiFailureBanner
import com.union.campus.ui.common.UiState
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.formatUpdatedAt
import com.union.campus.ui.common.runPageLoad
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismRefreshContainer
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismScreenState
import com.union.campus.ui.prism.PrismScreenStateContent
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.LocalPrismBottomInset
import com.union.campus.ui.prism.RefreshFeedbackMode
import com.union.campus.ui.prism.SectionFooter
import com.union.campus.ui.prism.SkeletonPage
import com.union.campus.ui.prism.SkeletonRow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 校历只读页：按学期展示上课/假期日期、总周数与备注；空值行不展示。 */
@Composable
fun SchoolCalendarScreen(
    onBack: () -> Unit,
    onOpenCredentials: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val jw = ServiceLocator.jwRepository
    val messenger = LocalPrismMessenger.current
    val scope = rememberCoroutineScope()
    var bound by remember { mutableStateOf(false) }
    var screen by remember { mutableStateOf(PrismScreenState<SchoolCalendar>()) }
    var semesters by remember { mutableStateOf<List<Semester>>(emptyList()) }
    var selectedDm by rememberSaveable { mutableStateOf("") }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    var loadJob by remember { mutableStateOf<Job?>(null) }

    fun load(dm: String, forceRefresh: Boolean) {
        if (dm.isBlank()) return
        // 切学期是新查询：取消在飞请求，不让旧学期响应盖住新选择。
        loadJob?.cancel()
        screen = if (screen.data?.semesterDm == dm) {
            screen.withRefreshing(true)
        } else {
            screen.withPhase(UiState.Loading).withRefreshing(forceRefresh)
        }
        loadJob = scope.launch {
            try {
                bound = withContext(Dispatchers.IO) { jw.isBound() }
                if (!bound) {
                    screen = screen.withPhase(UiState.Empty("我的 → 凭证中心"))
                    if (forceRefresh) messenger.info("登录教务后查看校历")
                    return@launch
                }
                // 快照先按本请求学期过滤（别拿别的学期内容冒充回退）；时间取数据自带的 fetchedAt。
                val snapshot = screen.data?.takeIf { it.semesterDm == dm }?.let { it to it.fetchedAt }
                val result = runPageLoad(
                    genericPrefix = "校历加载失败",
                    snapshot = snapshot,
                    loadCache = {
                        // 二级仍保留学期校验：读盘前后各查一次所选学期（原 reportFailure 的两次短路）。
                        if (selectedDm != dm) {
                            null
                        } else {
                            // 取数前已预置的本学期内容优先于磁盘二级，与原快照分支一致。
                            val seeded = screen.data?.takeIf { it.semesterDm == dm }
                            if (seeded != null) {
                                seeded to seeded.fetchedAt
                            } else {
                                val cached = withContext(Dispatchers.IO) { jw.cachedSchoolCalendar(dm) }
                                if (selectedDm != dm) null else cached?.let { it to it.fetchedAt }
                            }
                        }
                    },
                ) {
                    // 无本学期内容时先吃落盘快照，再按仓库缓存优先语义取数。
                    if (screen.data?.semesterDm != dm) {
                        val cached = withContext(Dispatchers.IO) { jw.cachedSchoolCalendar(dm) }
                        if (cached != null && selectedDm == dm) {
                            screen = screen.withPhase(UiState.Ready(cached, cached.fetchedAt))
                                .withRefreshing(true)
                        }
                    }
                    val data = jw.schoolCalendar(dm, forceRefresh = forceRefresh)
                    data to data.fetchedAt
                }
                // 学期已切换就整段丢弃（成功/失败都不赋值），与原先赋值前短路一致。
                if (selectedDm != dm) return@launch
                screen = screen.withPhase(result)
                if (forceRefresh && result is UiState.Ready && result.failedMessage == null) {
                    messenger.success("已刷新")
                }
            } finally {
                if (selectedDm == dm) screen = screen.withRefreshing(false)
            }
        }
    }

    suspend fun resolveAndLoad(forceRefresh: Boolean) {
        bound = withContext(Dispatchers.IO) { jw.isBound() }
        if (!bound) {
            screen = screen.withPhase(UiState.Empty("我的 → 凭证中心"))
            return
        }
        if (semesters.isEmpty()) {
            val list = try {
                withContext(Dispatchers.IO) { jw.semesterList() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptyList()
            }
            semesters = list
        }
        val fallbackDm = try {
            jw.currentSemesterDm()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ""
        }
        val dm = selectedDm.ifBlank {
            semesters.firstOrNull { it.isCurrent }?.dm
                ?: fallbackDm.ifBlank { semesters.firstOrNull()?.dm.orEmpty() }
        }
        if (dm.isBlank()) {
            screen = screen.withPhase(UiState.Failed("无法确定当前学期", isAuth = false))
            return
        }
        if (semesters.none { it.dm == dm }) {
            semesters = listOf(Semester(dm, dm, isCurrent = true))
        }
        selectedDm = dm
        load(dm, forceRefresh = forceRefresh)
    }

    LaunchedEffect(Unit) { resolveAndLoad(forceRefresh = false) }

    val data = screen.data
    val selectedName = semesters.firstOrNull { it.dm == selectedDm }?.name ?: selectedDm
    val subtitle = data?.fetchedAt?.takeIf { it > 0L }?.let(::formatUpdatedAt)
    val showSelector = bound && selectedDm.isNotBlank()

    UnionScreenScaffold(
        onBack = onBack,
        subtitle = subtitle,
        modifier = modifier,
        actions = {
            PrismRefreshButton(
                refreshing = screen.refreshing,
                contentDescription = "刷新校历",
                enabled = screen.phase !is UiState.Loading && selectedDm.isNotBlank(),
                onClick = { load(selectedDm, forceRefresh = true) },
            )
        },
    ) { padding ->
        PrismRefreshContainer(
            feedbackMode = RefreshFeedbackMode.Toolbar,
            refreshing = screen.refreshing,
            onRefresh = { load(selectedDm, forceRefresh = true) },
            modifier = Modifier.padding(padding),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = PrismSpace.Page)
                    .padding(bottom = PrismSpace.Bottom + LocalPrismBottomInset.current),
                verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
            ) {
                if (showSelector) {
                    SemesterSelectorRow(
                        termTitle = selectedName,
                        pickerOpen = sheetOpen,
                        onClick = { if (semesters.isNotEmpty()) sheetOpen = true },
                    )
                }
                PrismScreenStateContent(
                    state = screen,
                    emptyIcon = Lucide.CalendarDays,
                    emptyTitle = "登录教务后查看校历",
                    emptyAction = { GoLoginButton(onClick = onOpenCredentials) },
                    authAction = { GoLoginButton(onClick = onOpenCredentials) },
                    onRetry = {
                        if (selectedDm.isBlank()) {
                            scope.launch { resolveAndLoad(forceRefresh = true) }
                        } else {
                            load(selectedDm, forceRefresh = true)
                        }
                    },
                    // 学期选择行在 StateContent 外层常驻：只在它尚未出现时补进骨架，
                    // 避免加载态出现两条学期选择。
                    loadingContent = { SchoolCalendarSkeleton(includeSelector = !showSelector) },
                ) { current ->
                    Column(verticalArrangement = Arrangement.spacedBy(PrismSpace.Item)) {
                        val ready = screen.phase as? UiState.Ready
                        ready?.failedMessage?.let { message ->
                            UiFailureBanner(
                                failure = UiFailure(message, isAuth = ready.failedAuth),
                                onRetry = { load(selectedDm, forceRefresh = true) },
                                onLogin = onOpenCredentials,
                            )
                        }
                        if (current.isEmpty) {
                            NullStatus(
                                icon = Lucide.CalendarDays,
                                title = "暂无校历",
                                subtitle = "请稍后刷新",
                            )
                        } else {
                            SchoolCalendarRows(current)
                        }
                        SectionFooter("校历以教务为准")
                    }
                }
            }
        }
    }

    if (semesters.isNotEmpty()) {
        SemesterPickerSheet(
            visible = sheetOpen,
            onDismiss = { sheetOpen = false },
            items = semesters,
            leading = Lucide.Calendar,
            title = { it.name },
            detail = { if (it.isCurrent) "当前学期" else "" },
            selected = { it.dm == selectedDm },
            key = { it.dm },
            onItemClick = { semester ->
                sheetOpen = false
                if (semester.dm != selectedDm) {
                    selectedDm = semester.dm
                    load(semester.dm, forceRefresh = false)
                }
            },
        )
    }
}

/**
 * 校历骨架：贴合 [SchoolCalendarScreen] 的 Ready 排版。
 *
 * 学期选择行（外层未显示时补位）→ 校历字段列表（上课起止 / 假期起止 / 总周数 / 备注），
 * 每行都是「标签 + 值」两行、无左侧图标。横向边距由外层滚动列提供。
 */
@Composable
private fun SchoolCalendarSkeleton(includeSelector: Boolean) {
    SkeletonPage(horizontalPadding = 0.dp, topPadding = 8.dp) {
        if (includeSelector) {
            // SemesterSelectorRow：学期名 + 下拉箭头。
            SkeletonRow(leading = false, lines = 1, trailing = true)
        }
        // 上课/假期起止、总周数、备注等标签-值行。
        repeat(5) {
            SkeletonRow(leading = false, lines = 2)
        }
    }
}

/** 标签-值行：空值行不展示；日期沿用全应用 TimeText 归一（yyyy.MM.dd）。 */
@Composable
private fun SchoolCalendarRows(calendar: SchoolCalendar) {
    val rows = buildList {
        calendar.classStartDate.takeIf { it.isNotBlank() }?.let { add("上课开始" to TimeText.normalize(it)) }
        calendar.classEndDate.takeIf { it.isNotBlank() }?.let { add("上课结束" to TimeText.normalize(it)) }
        calendar.holidayStartDate.takeIf { it.isNotBlank() }?.let { add("假期开始" to TimeText.normalize(it)) }
        calendar.holidayEndDate.takeIf { it.isNotBlank() }?.let { add("假期结束" to TimeText.normalize(it)) }
        if (calendar.totalWeeks > 0) add("总周数" to "${calendar.totalWeeks} 周")
        calendar.note.takeIf { it.isNotBlank() }?.let { add("备注" to it) }
    }
    PrismGroupedList {
        rows.forEach { (label, value) ->
            PrismRow(
                title = label,
                subtitle = value,
                subtitleMaxLines = if (label == "备注") Int.MAX_VALUE else 2,
            )
        }
    }
}
