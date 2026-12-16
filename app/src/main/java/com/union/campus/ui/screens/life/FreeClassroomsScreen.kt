package com.union.campus.ui.screens.life

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.union.campus.core.AppError
import com.union.campus.core.TimeText
import com.union.campus.core.userFacingMessage
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.FreeClassroom
import com.union.campus.domain.SectionTime
import com.union.campus.domain.SemesterCalc
import com.union.campus.domain.TeachingBuilding
import com.union.campus.domain.TimetableData
import com.union.campus.ui.common.GoLoginButton
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismAnimatedText
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismErrorState
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismRefreshContainer
import com.union.campus.ui.prism.PrismSnapSheet
import com.union.campus.ui.prism.PrismSpec
import com.union.campus.ui.prism.SnapSheetDefaults
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.caption2Style
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.headlineStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 结果层的过渡键：日期/节次/楼栋任一变化都触发整体淡入淡出。 */
private data class ClassroomQuery(
    val dateIso: String,
    val sections: List<Int>,
    val buildingId: String,
)

/** 空闲教室：日期/节次/楼栋筛选、按节次方块与跨楼栋查询。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FreeClassroomsScreen(
    onBack: () -> Unit,
    onOpenCredentials: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val jw = ServiceLocator.jwRepository
    val entities = ServiceLocator.entities
    val settings = ServiceLocator.settings
    val messenger = LocalPrismMessenger.current
    val motion = rememberPrismMotion()

    // 「今天」不能只在首次组合时算一次：页面整夜停留或应用隔夜再回来时，
    // 日期都会过期。nowTick 在 RESUMED 时刷新，并自动推进到下一个本地零点。
    val lifecycleOwner = LocalLifecycleOwner.current
    var nowTick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val now = System.currentTimeMillis()
                nowTick = now
                val zone = ZoneId.systemDefault()
                val nextMidnight = Instant.ofEpochMilli(now).atZone(zone)
                    .toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                delay((nextMidnight - now).coerceAtLeast(1_000L))
            }
        }
    }
    val today = remember(nowTick) {
        Instant.ofEpochMilli(nowTick).atZone(ZoneId.systemDefault()).toLocalDate()
    }
    val todayIso = remember(today) { today.toString() }

    // 三个筛选条件都可单独使用；空值即“不限”。用 rememberSaveable 保证从详情返回后不重置。
    var dateIso by rememberSaveable { mutableStateOf(todayIso) }

    // 跨过午夜时，如果筛选还停在旧的「今天」，就跟着新日期走；用户手动选过的日期保持不动。
    var lastTodayIso by remember { mutableStateOf(todayIso) }
    LaunchedEffect(todayIso) {
        if (lastTodayIso != todayIso) {
            if (dateIso == lastTodayIso) dateIso = todayIso
            lastTodayIso = todayIso
        }
    }
    var sectionFilters by rememberSaveable(stateSaver = SectionFilterSaver) {
        mutableStateOf(emptyList<Int>())
    }
    var buildingId by rememberSaveable { mutableStateOf("") }

    var buildings by remember { mutableStateOf<List<TeachingBuilding>>(emptyList()) }
    var buildingsLoading by remember { mutableStateOf(true) }
    var buildingsError by remember { mutableStateOf<String?>(null) }
    var buildingReloadTick by remember { mutableIntStateOf(0) }

    // 查询结果按 (楼栋, 日期) 缓存在页面内，切回来不重复请求；状态 Map 可被 Compose 观察。
    val results = remember { mutableStateMapOf<Pair<String, String>, List<FreeClassroom>>() }
    val failures = remember { mutableStateMapOf<Pair<String, String>, String>() }
    var loading by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var roomReloadTick by remember { mutableIntStateOf(0) }

    var mySections by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var sectionTimes by remember { mutableStateOf<List<SectionTime>>(emptyList()) }
    var showAllFreeDetails by rememberSaveable { mutableStateOf(false) }

    val sectionDraft = remember { ClassroomFilterDraft(emptySet<Int>()) }
    var buildingSheetOpen by remember { mutableStateOf(false) }
    var datePickerOpen by remember { mutableStateOf(false) }

    val selectedDate = remember(dateIso) {
        runCatching { LocalDate.parse(dateIso) }.getOrDefault(today)
    }
    val dayOffset = (selectedDate.toEpochDay() - today.toEpochDay()).toInt()

    // 进程重建/跨午夜后保存的日期可能已经超出「今天起 30 天」的范围。
    LaunchedEffect(today) {
        if (dayOffset < 0 || dayOffset > DateRangeDays) dateIso = todayIso
    }

    LaunchedEffect(buildingReloadTick) {
        buildingsLoading = true
        buildingsError = null
        buildings = if (jw.isBound()) {
            try {
                jw.teachingBuildings()
            } catch (e: AppError) {
                buildingsError = e.userMessage
                emptyList()
            } catch (e: Exception) {
                buildingsError = "教学楼加载失败：${e.userFacingMessage()}"
                emptyList()
            }
        } else {
            emptyList()
        }
        if (jw.isBound() && buildings.isEmpty() && buildingsError == null) {
            buildingsError = "暂无教学楼列表，请稍后重试。"
        }
        buildingsLoading = false
    }

    // 楼栋列表刷新后，旧的选择可能已不存在，回落到“全部楼栋”。
    LaunchedEffect(buildings) {
        if (buildings.isNotEmpty() &&
            buildingId.isNotBlank() &&
            buildings.none { it.dm == buildingId }
        ) {
            buildingId = ""
        }
    }

    LaunchedEffect(Unit) {
        if (jw.isBound()) {
            sectionTimes = runCatching { jw.sectionTimes() }.getOrDefault(emptyList())
        }
    }

    // 我的冲突：只读本地当周课表缓存；拿不到就不算冲突。
    LaunchedEffect(dateIso) {
        showAllFreeDetails = false
        mySections = emptySet()
        if (!jw.isBound()) return@LaunchedEffect
        val semesterDm = settings.currentSemesterDm.first().ifBlank { SemesterCalc.guessSemesterDm() }
        val firstWeekStart = settings.firstWeekStart.first()
        val date = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: return@LaunchedEffect
        val dateMs = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val week = SemesterCalc.currentWeek(semesterDm, firstWeekStart, dateMs)
        val timetable = entities.read("jw.timetable.$semesterDm.w$week", TimetableData.serializer())?.data
            ?: return@LaunchedEffect
        val day = date.dayOfWeek.value
        mySections = timetable.days.firstOrNull { it.day == day }?.cells
            ?.flatMap { cell -> cell.startSection..cell.endSection }
            ?.toSet()
            .orEmpty()
    }

    // 全部楼栋时按 6 并发分批查询，单栋失败不阻塞整体。
    LaunchedEffect(dateIso, buildingId, buildings, roomReloadTick) {
        // 查询用启动时的日期快照：切日期/楼栋会取消旧请求，结果与失败都必须落回旧日期键位，
        // 否则取消后的写入会让新日期的 pending 跳过未完成楼栋。
        val queryDate = dateIso
        if (buildings.isEmpty()) {
            // 楼栋列表在查询途中被清空（如刷新失败）时，别让 loading 卡在 true。
            loading = false
            return@LaunchedEffect
        }
        val targets = if (buildingId.isBlank()) buildings else buildings.filter { it.dm == buildingId }
        val pending = targets.filter { (it.dm to queryDate) !in results && (it.dm to queryDate) !in failures }
        if (pending.isEmpty()) {
            loading = false
            return@LaunchedEffect
        }
        loading = true
        val semaphore = Semaphore(QueryConcurrency)
        coroutineScope {
            pending.forEach { building ->
                launch {
                    semaphore.withPermit {
                        try {
                            results[building.dm to queryDate] = jw.freeClassrooms(queryDate, building.dm)
                            failures.remove(building.dm to queryDate)
                        } catch (e: CancellationException) {
                            // 取消不落失败记录：正常取消不能被当成这栋楼查询失败。
                            throw e
                        } catch (e: AppError) {
                            failures[building.dm to queryDate] = e.userMessage
                        } catch (e: Exception) {
                            failures[building.dm to queryDate] = "教室查询失败：${e.userFacingMessage()}"
                        }
                    }
                }
            }
        }
        loading = false
    }

    // 手动刷新的转圈在楼栋列表与教室结果都结束后收起。
    LaunchedEffect(buildingsLoading, loading) {
        if (refreshing && !buildingsLoading && !loading) refreshing = false
    }

    val retryFailed: () -> Unit = {
        failures.keys.toList().filter { it.second == dateIso }.forEach { failures.remove(it) }
        roomReloadTick++
    }

    /** 手动刷新：清掉当前日期的结果与失败记录，连楼栋列表一起重新查询。 */
    val refreshAll: () -> Unit = {
        if (!refreshing && !buildingsLoading && !loading) {
            refreshing = true
            results.keys.toList().filter { it.second == dateIso }.forEach { results.remove(it) }
            failures.keys.toList().filter { it.second == dateIso }.forEach { failures.remove(it) }
            buildingReloadTick++
            roomReloadTick++
        }
    }

    val selectableDates = remember(today) {
        val start = today.toUtcMillis()
        val end = today.plusDays(DateRangeDays.toLong()).toUtcMillis()
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                utcTimeMillis in start..end

            override fun isSelectableYear(year: Int): Boolean =
                year in today.year..today.plusDays(DateRangeDays.toLong()).year
        }
    }

    // 草稿归调用方所有，打开事件重置，不依赖 Sheet 退场后卸载。
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = selectedDate.toUtcMillis(),
        selectableDates = selectableDates,
    )

    UnionScreenScaffold(
        onBack = onBack,
        modifier = modifier,
        actions = {
            // 未绑定教务时隐藏刷新动作（对齐洗浴页 isBound 门控）：没有数据源可刷新。
            if (jw.isBound()) {
                PrismRefreshButton(
                    refreshing = refreshing,
                    contentDescription = "刷新空闲教室",
                    enabled = !buildingsLoading && !loading,
                    onClick = refreshAll,
                )
            }
        },
    ) { padding ->
        PrismRefreshContainer(
            refreshing = refreshing,
            onRefresh = refreshAll,
            modifier = Modifier.padding(padding),
        ) {
        // P1：页面横边距只在根容器承担一次，各内容块不再重复补 16.dp。
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = PrismSpace.Page),
        ) {
            // 日期单独一行；节次与楼栋成组，给长名称和清除按钮留出空间。
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DateFilterControl(
                    weekday = "周" + WeekdayLabels[selectedDate.dayOfWeek.value - 1],
                    dateText = TimeText.monthDay(selectedDate),
                    isToday = dayOffset == 0,
                    modifier = Modifier.fillMaxWidth(),
                    canGoBack = dayOffset > 0,
                    canGoForward = dayOffset < DateRangeDays,
                    onBack = { dateIso = selectedDate.minusDays(1).toString() },
                    onForward = { dateIso = selectedDate.plusDays(1).toString() },
                    onClick = {
                        datePickerState.resetClassroomDateDraft(selectedDate)
                        datePickerOpen = true
                    },
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterPill(
                        label = sectionFilters.takeIf { it.isNotEmpty() }
                            ?.let { sectionLabel(it) }
                            ?: "节次",
                        selected = sectionFilters.isNotEmpty(),
                        onClick = { sectionDraft.open(sectionFilters.toSet()) },
                        modifier = Modifier.weight(1f),
                        fillWidth = true,
                        onClear = if (sectionFilters.isNotEmpty()) {
                            { sectionFilters = emptyList() }
                        } else {
                            null
                        },
                    )
                    FilterPill(
                        label = buildings.firstOrNull { it.dm == buildingId }?.name ?: "全部教学楼",
                        selected = buildingId.isNotBlank(),
                        onClick = { buildingSheetOpen = true },
                        onClear = if (buildingId.isNotBlank()) {
                            { buildingId = "" }
                        } else {
                            null
                        },
                        modifier = Modifier.weight(1f),
                        fillWidth = true,
                    )
                }
            }

            // 清除筛选供空态按钮复用；在内容层之外捕获，避免被下方同名快照遮蔽。
            val clearClassroomFilters: () -> Unit = {
                sectionFilters = emptyList()
                buildingId = ""
            }
            AnimatedContent(
                targetState = ClassroomQuery(dateIso, sectionFilters, buildingId),
                transitionSpec = {
                    PrismSpec.fadeThrough(motion).using(
                        if (motion.enabled) SizeTransform { _, _ -> motion.defaultSpatial() } else null,
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                label = "classroom-date-content",
            ) { query ->
                // 用目标快照的筛选值渲染这一层：过渡时新旧两层各按各自条件显示，避免结果瞬切。
                val shownDate = query.dateIso
                val sectionFilters = query.sections
                val buildingId = query.buildingId
                val shownDateObj = remember(shownDate) {
                    runCatching { LocalDate.parse(shownDate) }.getOrDefault(today)
                }
                val shownDayLabel = "周" + WeekdayLabels[shownDateObj.dayOfWeek.value - 1]
                val shownGroups = buildings
                    .mapNotNull { building ->
                        results[building.dm to shownDate]?.let { building to it }
                    }
                    .filter { buildingId.isBlank() || it.first.dm == buildingId }
                val shownRooms = shownGroups.flatMap { it.second }
                val shownFailures = failures.filterKeys { (dm, date) ->
                    date == shownDate && (buildingId.isBlank() || dm == buildingId)
                }
                val targetBuildings = if (buildingId.isBlank()) {
                    buildings
                } else {
                    buildings.filter { it.dm == buildingId }
                }
                val awaiting = targetBuildings.any { building ->
                    (building.dm to shownDate) !in results && (building.dm to shownDate) !in failures
                }
                val finishedCount = targetBuildings.count { building ->
                    (building.dm to shownDate) in results || (building.dm to shownDate) in failures
                }
                val successCount = targetBuildings.count { building ->
                    (building.dm to shownDate) in results
                }
                // 只要还有教室结果，失败条就贴在列表/筛选空态/全部空闲卡片上方；
                // 完全没有任何教室结果时由整屏错误态接管（含“部分楼栋失败”），两者不能同时出现。
                val showFailureBanner = shownFailures.isNotEmpty() && shownRooms.isNotEmpty()
                val matchingGroups = shownGroups.map { (building, rooms) ->
                    building to rooms.filter { room ->
                        sectionFilters.isEmpty() || sectionFilters.all { section ->
                            room.sections.getOrNull(section - 1) == true
                        }
                    }
                }.filter { it.second.isNotEmpty() }
                val matchingRooms = matchingGroups.flatMap { it.second }
                val filterLabel = sectionLabel(sectionFilters)
                val singleFailure = if (buildingId.isNotBlank()) {
                    shownFailures[buildingId to shownDate]
                } else {
                    null
                }
                val showAllFree = sectionFilters.isEmpty() &&
                    !showAllFreeDetails &&
                    !awaiting &&
                    matchingRooms.isNotEmpty() &&
                    matchingRooms.all { room -> allClassroomSectionsFree(room.sections) }

                Column(
                    Modifier
                        .fillMaxSize()
                        .animateContentSize(motion.defaultSpatial()),
                ) {
                    // 汇总说明成功查询范围：部分失败时仍能看出哪些楼栋已经查过。
                    if (targetBuildings.isNotEmpty() && (awaiting || shownFailures.isNotEmpty())) {
                        Text(
                            "已查 $finishedCount/${targetBuildings.size} 栋 · 成功 $successCount 栋" +
                                if (awaiting) QueryLoadingSuffix else "",
                            style = caption2Style(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 2.dp),
                        )
                    }
                    // 失败数量与失败楼栋重试入口放在结果区公共位置：列表、筛选无结果、全部空闲卡片都能看到。
                    if (showFailureBanner) {
                        FailureRow(
                            count = shownFailures.size,
                            onRetry = retryFailed,
                            failedBuildings = shownFailures.keys.mapNotNull { key ->
                                buildings.firstOrNull { it.dm == key.first }?.name
                            },
                        )
                    }
                    if (matchingRooms.isNotEmpty()) {
                        PrismAnimatedText(
                            text = "${matchingRooms.size} 间教室 · ${matchingGroups.size} 栋" + if (awaiting) QueryLoadingSuffix else "",
                            style = headlineStyle(),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                    if (sectionFilters.isEmpty() && matchingRooms.isNotEmpty()) {
                        val hasFree = matchingRooms.any { room -> room.sections.any { it == true } }
                        val hasOccupied = matchingRooms.any { room -> room.sections.any { it == false } }
                        val hasMine = mySections.isNotEmpty() && matchingRooms.any { room ->
                            mySections.any { section -> room.sections.getOrNull(section - 1) == true }
                        }
                        val hasUnknown = matchingRooms.any { room -> hasUnknownClassroomSections(room.sections) }
                        if (hasFree || hasOccupied || hasMine || hasUnknown) {
                            ClassroomLegend(
                                showFree = hasFree,
                                showOccupied = hasOccupied,
                                showMine = hasMine,
                                showUnknown = hasUnknown,
                            )
                        }
                    }

                    when {
                        !jw.isBound() -> NullStatus(
                            icon = Icons.Rounded.MeetingRoom,
                            title = "登录教务后查询空闲教室",
                            subtitle = "到「我的 → 凭证中心」登录教务",
                            action = { GoLoginButton(onClick = onOpenCredentials) },
                        )

                        buildingsError != null -> PrismErrorState(
                            message = buildingsError ?: "",
                            onRetry = { buildingReloadTick++ },
                        )

                        buildingsLoading || (awaiting && shownRooms.isEmpty()) -> ClassroomSkeleton()

                        singleFailure != null && shownRooms.isEmpty() -> PrismErrorState(
                            message = singleFailure,
                            onRetry = retryFailed,
                        )

                        shownRooms.isEmpty() && shownFailures.isNotEmpty() -> PrismErrorState(
                            message = shownFailures.values.firstOrNull() ?: "",
                            hint = if (shownFailures.size == targetBuildings.size) {
                                "所有教学楼查询失败，请稍后重试。"
                            } else {
                                "部分教学楼查询失败，请稍后重试。"
                            },
                            onRetry = retryFailed,
                        )

                        matchingRooms.isEmpty() -> if (shownRooms.isNotEmpty()) {
                            FilteredEmptyState(onClear = clearClassroomFilters)
                            Text(
                                "清除筛选仅清除节次和教学楼，日期不变。",
                                style = caption2Style(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            NoClassroomsState(allBuildings = buildingId.isBlank())
                        }

                        showAllFree -> AllFreeCard(
                            roomCount = matchingRooms.size,
                            allBuildings = buildingId.isBlank(),
                            dateText = TimeText.monthDay(shownDateObj),
                            onShowDetails = { showAllFreeDetails = true },
                        )

                        else -> {
                            // 有节次筛选时列表不画方块，表头也就没有对齐对象了。
                            if (sectionFilters.isEmpty()) SectionNumbersHeader()
                            ClassroomList(
                                groups = matchingGroups,
                                singleBuilding = buildingId.isNotBlank(),
                                filtered = sectionFilters.isNotEmpty(),
                                filterLabel = filterLabel,
                                mySections = mySections,
                                onCellClick = { room, section ->
                                    val time = sectionTimes.firstOrNull { it.section == section }
                                    val parts = buildList {
                                        add("${shownDayLabel}第 $section 节")
                                        if (time != null && time.start.isNotBlank() && time.end.isNotBlank()) {
                                            add("${time.start}–${time.end}")
                                        }
                                        seatText(room).takeIf { it.isNotBlank() }?.let { add(it) }
                                    }
                                    messenger.info(parts.joinToString(" · "))
                                },
                            )
                        }
                    }
                }
            }
        }
        }
    }

    SectionFilterSheet(
        visible = sectionDraft.visible,
        draft = sectionDraft.value,
        onDraftChange = { sectionDraft.value = it },
        onApply = { sectionFilters = it },
        onDismiss = sectionDraft::close,
    )

    BuildingFilterSheet(
        visible = buildingSheetOpen,
        buildings = buildings,
        selectedId = buildingId,
        onSelect = { buildingId = it },
        onDismiss = { buildingSheetOpen = false },
    )

    ClassroomDateFilterSheet(
        visible = datePickerOpen,
        pickerState = datePickerState,
        onApply = { dateIso = it.toString() },
        onDismiss = { datePickerOpen = false },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
internal fun DatePickerState.resetClassroomDateDraft(selectedDate: LocalDate) {
    selectedDateMillis = selectedDate.toUtcMillis()
    displayedMonthMillis = selectedDate.toUtcMillis()
}

/** 日期与节次一致：应用前只改草稿；关闭不清空退场中的内容。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ClassroomDateFilterSheet(
    visible: Boolean,
    pickerState: DatePickerState,
    onApply: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    PrismSnapSheet(
        visible = visible,
        onDismiss = onDismiss,
        startAt = SnapSheetDefaults.Full,
        paneTitle = "选择日期",
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = PrismSpace.Page, vertical = 8.dp),
        ) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                // 登记例外（Q5/R7）：M3 DatePicker 原生豁免，仅 containerColor 透明化与外层 Sheet 融合。
                DatePicker(
                    state = pickerState,
                    showModeToggle = false,
                    modifier = Modifier.fillMaxWidth(),
                    colors = DatePickerDefaults.colors(containerColor = Color.Transparent),
                )
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                PrismTextButton(onClick = onDismiss) { Text("取消") }
                PrismButton(
                    enabled = pickerState.selectedDateMillis != null,
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            onApply(utcMillisToLocalDate(millis))
                        }
                        onDismiss()
                    },
                ) {
                    Text("应用筛选")
                }
            }
        }
    }
}

private const val DateRangeDays = 30
private const val QueryConcurrency = 6
private const val QueryLoadingSuffix = "（查询中…）"

/** 节次筛选跨页面返回保存。 */
private val SectionFilterSaver = listSaver<List<Int>, Int>(
    save = { it },
    restore = { it },
)

private fun sectionLabel(sections: List<Int>): String =
    if (sections.isEmpty()) "" else "第 ${sections.sorted().joinToString("、")} 节"
