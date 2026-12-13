package com.union.campus.ui.screens.study

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.union.campus.core.AppError
import com.union.campus.core.TimeText
import com.union.campus.core.userFacingMessage
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.SchoolCalendar
import com.union.campus.domain.Semester
import com.union.campus.ui.common.GoLoginButton
import com.union.campus.ui.common.UiFailure
import com.union.campus.ui.common.UiFailureBanner
import com.union.campus.ui.common.UiState
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.formatUpdatedAt
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismCorner
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismRefreshContainer
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismScreenState
import com.union.campus.ui.prism.PrismScreenStateContent
import com.union.campus.ui.prism.PrismSnapSheet
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.SectionFooter
import com.union.campus.ui.prism.bodyStyle
import com.union.campus.ui.prism.prismFocusRing
import com.union.campus.ui.prism.prismPressScale
import com.union.campus.ui.prism.prismRecordGroup
import com.union.campus.ui.prism.prismRecordItems
import com.union.campus.ui.prism.prismShape
import com.union.campus.ui.prism.rememberPrismMotion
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

    suspend fun reportFailure(dm: String, message: String, isAuth: Boolean) {
        if (selectedDm != dm) return
        val snapshot = screen.data?.takeIf { it.semesterDm == dm }
        if (snapshot != null) {
            screen = screen.withPhase(
                UiState.Ready(snapshot, snapshot.fetchedAt, failedMessage = message, failedAuth = isAuth),
            )
            return
        }
        val cached = withContext(Dispatchers.IO) { jw.cachedSchoolCalendar(dm) }
        if (selectedDm != dm) return
        screen = screen.withPhase(
            if (cached != null) {
                UiState.Ready(cached, cached.fetchedAt, failedMessage = message, failedAuth = isAuth)
            } else {
                UiState.Failed(message, isAuth = isAuth)
            },
        )
    }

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
                    if (forceRefresh) messenger.info("请登录教务")
                    return@launch
                }
                // 无本学期内容时先吃落盘快照，再按仓库缓存优先语义取数。
                if (screen.data?.semesterDm != dm) {
                    val cached = withContext(Dispatchers.IO) { jw.cachedSchoolCalendar(dm) }
                    if (cached != null && selectedDm == dm) {
                        screen = screen.withPhase(UiState.Ready(cached, cached.fetchedAt))
                            .withRefreshing(true)
                    }
                }
                val data = jw.schoolCalendar(dm, forceRefresh = forceRefresh)
                if (selectedDm != dm) return@launch
                screen = screen.withPhase(UiState.Ready(data, data.fetchedAt))
                if (forceRefresh) messenger.success("已刷新")
            } catch (e: CancellationException) {
                throw e
            } catch (e: AppError.AuthExpired) {
                reportFailure(dm, e.userMessage, isAuth = true)
            } catch (e: AppError) {
                reportFailure(dm, e.userMessage, isAuth = false)
            } catch (e: Exception) {
                reportFailure(dm, "校历加载失败：${e.userFacingMessage()}", isAuth = false)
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
            refreshing = screen.refreshing,
            onRefresh = { load(selectedDm, forceRefresh = true) },
            modifier = Modifier.padding(padding),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = PrismSpace.Page)
                    .padding(bottom = PrismSpace.Bottom),
                verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
            ) {
                if (showSelector) {
                    CalendarSemesterSelectorRow(
                        termTitle = selectedName,
                        pickerOpen = sheetOpen,
                        onClick = { if (semesters.isNotEmpty()) sheetOpen = true },
                    )
                }
                PrismScreenStateContent(
                    state = screen,
                    emptyIcon = Icons.Rounded.CalendarMonth,
                    emptyTitle = "请登录教务",
                    emptyAction = { GoLoginButton(onClick = onOpenCredentials) },
                    authAction = { GoLoginButton(onClick = onOpenCredentials) },
                    onRetry = {
                        if (selectedDm.isBlank()) {
                            scope.launch { resolveAndLoad(forceRefresh = true) }
                        } else {
                            load(selectedDm, forceRefresh = true)
                        }
                    },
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
                                icon = Icons.Rounded.CalendarMonth,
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
        PrismSnapSheet(visible = sheetOpen, onDismiss = { sheetOpen = false }, paneTitle = "选择学期") {
            LazyColumn(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .prismRecordGroup(count = semesters.size, selectable = true),
            ) {
                prismRecordItems(
                    items = semesters,
                    leading = Icons.Rounded.Event,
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
    }
}

/** 学期入口：显示当前学年学期，点开共享抽屉单选学期（与培养方案学期行同形）。 */
@Composable
private fun CalendarSemesterSelectorRow(termTitle: String, pickerOpen: Boolean, onClick: () -> Unit) {
    val motion = rememberPrismMotion()
    val arrowAngle by animateFloatAsState(
        targetValue = if (pickerOpen) 180f else 0f,
        animationSpec = motion.defaultSpatial(),
        label = "calendar-term-arrow",
    )
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "选择学期，当前为 $termTitle"
            }
            .clip(prismShape(PrismCorner.Sm))
            .prismPressScale(interaction)
            .prismFocusRing(interaction, RoundedCornerShape(6.dp))
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClickLabel = "选择学期",
                onClick = onClick,
            )
            .defaultMinSize(minHeight = 48.dp)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = termTitle,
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
            modifier = Modifier.size(20.dp).rotate(arrowAngle),
        )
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
