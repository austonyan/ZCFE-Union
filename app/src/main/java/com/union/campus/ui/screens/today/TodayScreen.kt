package com.union.campus.ui.screens.today

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Bell
import com.composables.icons.lucide.Calendar
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.ClipboardList
import com.composables.icons.lucide.Droplet
import com.composables.icons.lucide.MessageSquareText
import com.composables.icons.lucide.School
import com.composables.icons.lucide.Zap
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.union.campus.core.userFacingMessage
import com.union.campus.data.repo.TodoSnapshot
import com.union.campus.data.repo.TodoSourceError
import com.union.campus.data.repo.isTodoExpired
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.BuildingGroup
import com.union.campus.domain.CourseCell
import com.union.campus.domain.CourseScheduleInfo
import com.union.campus.domain.DayDataStatus
import com.union.campus.domain.ElectricBalance
import com.union.campus.domain.ElectricLowState
import com.union.campus.domain.ElectricNumbers
import com.union.campus.domain.ElectricStats
import com.union.campus.domain.MorningSlot
import com.union.campus.domain.NowTomorrowResolver
import com.union.campus.domain.ResolverSnapshot
import com.union.campus.domain.SemesterCalc
import com.union.campus.domain.ShowerArea
import com.union.campus.domain.TimetableData
import com.union.campus.domain.TimetableSchedule
import com.union.campus.domain.TimetableScheduleConfig
import com.union.campus.domain.TodoItem
import com.union.campus.domain.XxtHomeworkRules
import com.union.campus.domain.XxtHomeworkSnapshot
import com.union.campus.navigation.Screen
import com.union.campus.ui.common.canExpandPreview
import com.union.campus.ui.common.expansionStateLabel
import com.union.campus.ui.common.formatUpdatedAt
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.common.pageWidth
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismAlpha
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismCopy
import com.union.campus.ui.prism.PrismIconButton
import com.union.campus.ui.prism.PrismIconSize
import com.union.campus.ui.prism.PrismLoadingBlock
import com.union.campus.ui.prism.PrismNoticeBanner
import com.union.campus.ui.prism.PrismNoticeTone
import com.union.campus.ui.prism.PrismPageHeader
import com.union.campus.ui.prism.PrismMesh
import com.union.campus.ui.prism.RefreshFeedbackMode
import com.union.campus.ui.prism.rememberPrismMeshPainter
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismRefreshContainer
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.LocalPrismBottomInset
import com.union.campus.ui.prism.PrismSpec
import com.union.campus.ui.prism.PrismStatus
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.SkeletonCard
import com.union.campus.ui.prism.SkeletonPage
import com.union.campus.ui.prism.SkeletonRow
import com.union.campus.ui.prism.SkeletonStatRow
import com.union.campus.ui.prism.SkeletonTextLines
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.caption1Style
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.metricSmallStyle
import com.union.campus.ui.prism.pageTitleStyle
import com.union.campus.ui.prism.prismCourseContainer
import com.union.campus.ui.prism.prismCourseOnContainer
import com.union.campus.ui.prism.prismEdge
import com.union.campus.ui.prism.prismPressChain
import com.union.campus.ui.prism.prismShape
import com.union.campus.ui.prism.prismTextMuted
import com.union.campus.ui.prism.rememberPrismHaptics
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.ui.prism.surfaceColorOf
import com.union.campus.ui.prism.withAlpha
import com.union.campus.ui.screens.study.CourseInfoDialog
import com.union.campus.ui.screens.study.displayLocation
import com.union.campus.widget.UnionWidgetRefreshWorker
import com.union.campus.widget.formatWidgetRemainingMinutes
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 今天页：今日课程概览、按上下午/晚上分组的课程、紧急待办摘要 + 学习通入口、生活速览。
 *
 * 首屏与刷新遵循三条规则：
 * 1. **缓存即展示**：每个来源（课表 / 电费 / 洗浴 / 学习通 / 待办）各自维护
 *    Unbound / Loading / Ready / Failed + 数据 + 最近成功时间；任一块就绪就先渲染，
 *    不再等三块并发全部结束才解除整页骨架。
 * 2. **失败保留内容**：来源失败只把自己的状态标成“更新失败 + 原因 + 最近成功时间”，
 *    已经展示过的内容不清空。
 * 3. **先刷新来源、再派生待办**：下拉刷新按顺序刷新明确纳入范围的来源，然后用同一批
 *    最新数据重新聚合待办，实际发起的请求计入 attempted/failed。
 */
@Composable
fun TodayScreen(
    onOpenTimetable: () -> Unit,
    onOpenEvaluation: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenElectric: () -> Unit,
    onOpenShower: () -> Unit,
    onOpenLife: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenHomework: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenProgress: () -> Unit = {},
) {
    val jw = ServiceLocator.jwRepository
    val electric = ServiceLocator.electricRepository
    val shower = ServiceLocator.showerRepository
    val xxt = ServiceLocator.xxtRepository
    val todoRepository = ServiceLocator.todoRepository
    val settings = ServiceLocator.settings
    val messenger = LocalPrismMessenger.current
    val motion = rememberPrismMotion()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var courseInfo by remember { mutableStateOf<CourseCell?>(null) }

    // ---- 每个来源独立的状态：未绑定 / 加载中 / 就绪 / 失败 + 数据 + 最近成功时间 + 原因 ----
    var timetable by remember { mutableStateOf(TodaySource<TimetableData>()) }
    // 明天所在周的数据与目标（学期，周次）：与今天同一周时直接复用今天那周，
    // 跨周/跨学期时单独拉取；拉取失败保留 null，由解析器标为未同步，不写成没课。
    var tomorrowDataState by remember { mutableStateOf<TimetableData?>(null) }
    var tomorrowTargetState by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var electricBalance by remember { mutableStateOf(TodaySource<ElectricBalance>()) }
    var electricIdentity by remember { mutableStateOf<String?>(null) }
    var showerArea by remember { mutableStateOf(TodaySource<ShowerArea>()) }
    var xxtSource by remember { mutableStateOf(TodaySource<XxtHomeworkSnapshot>()) }
    // 初值显式标 loading：未加载时不能显示成“暂无待办”。
    var todos by remember { mutableStateOf(TodoSnapshot(loading = true)) }

    var refreshing by remember { mutableStateOf(false) }
    var semesterDm by remember { mutableStateOf("") }
    // 分钟级时钟：页头、课程行、current/next 与待办文案都只依赖它（不随秒跳动）。
    var nowTick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    // 秒级时钟：只喂 Hero 的进度条，范围限制在 Hero 一张卡内。
    var heroTick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var resumedBefore by remember { mutableStateOf(false) }

    /**
     * 课表来源：命中的周缓存立即上屏，没有缓存才联网；[force] 为 true 时强制刷新。
     *
     * 返回 [LoadOutcome] 让刷新统计只把“真正发了请求”的分支算进去。
     */
    suspend fun loadTimetable(force: Boolean): LoadOutcome {
        if (timetable.data == null) timetable = timetable.copy(status = TodaySourceStatus.Loading)
        val result = runCatching {
            val sem = withContext(Dispatchers.IO) { jw.currentSemesterDm() }
            val weekStart = withContext(Dispatchers.IO) { settings.firstWeekStart.first() }
            val week = SemesterCalc.currentWeek(sem, weekStart)
            semesterDm = sem
            if (!withContext(Dispatchers.IO) { jw.isBound() }) {
                tomorrowDataState = null
                tomorrowTargetState = null
                timetable = timetable.copy(status = TodaySourceStatus.Unbound, error = "")
                return@runCatching LoadOutcome.NotAttempted
            }
            val data = jw.timetable(sem, week, forceRefresh = force)
            timetable = TodaySource(TodaySourceStatus.Ready, data, data.fetchedAt)
            // 顺带把明天那周备到手：同一周直接复用，跨周/跨学期才另拉；
            // 明天拉取失败只让明天标未同步，不能把已经拿到的今天课表拖成失败。
            val tConfig = TimetableScheduleConfig.fromStored(
                jLate = withContext(Dispatchers.IO) { settings.timetableJLate.first() },
                fallbackValue = withContext(Dispatchers.IO) { settings.timetableFallbackGroup.first() },
            )
            val tSnapshot = ResolverSnapshot(
                currentSemesterDm = sem,
                timetableSemesterDm = withContext(Dispatchers.IO) {
                    settings.timetableSemesterDm.first()
                },
                firstWeekStartMs = weekStart,
                scheduleConfig = tConfig,
            )
            val tTarget = NowTomorrowResolver.tomorrowTarget(
                tSnapshot, System.currentTimeMillis(), data,
            )
            tomorrowTargetState = tTarget
            tomorrowDataState = if (tTarget.first == sem && tTarget.second == week) {
                data
            } else if (tTarget.first != sem) {
                // 跨学期只读缓存不联网拉：jw.timetable 拉下学期第 1 周会经 saveWeekStart
                // 把全局周锚点改写成下学期周一，当天按旧学期算周次立刻错位（旧周横幅）。
                // 下学期没同步就按未同步呈现，不为明天首课污染锚点既有写入语义。
                jw.cachedTimetable(tTarget.first, tTarget.second)
            } else {
                try {
                    jw.timetable(tTarget.first, tTarget.second, forceRefresh = force)
                        .takeIf { it.semesterDm == tTarget.first && it.week == tTarget.second }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }
            LoadOutcome.Success
        }
        return result.getOrElse {
            // 协程取消不是“更新失败”：照常向上传播，否则进后台/换周重载时会把
            // 「已取消」写成一次真实的失败状态留在页面上。
            if (it is CancellationException) throw it
            timetable = timetable.copy(status = TodaySourceStatus.Failed, error = it.userFacingMessage())
            LoadOutcome.Failure
        }
    }

    /**
     * 电费来源：房间与余额同一来源；失败保留上一次余额并标“更新失败”。
     *
     * 开屏先用落盘余额顶上去（即使已过 TTL，也带“最近成功时间”展示），再按 TTL 决定要不要联网。
     */
    suspend fun loadElectric(force: Boolean): LoadOutcome {
        val identity = withContext(Dispatchers.IO) { electric.verifiedIdentityKey() }
        if (identity != electricIdentity) {
            electricBalance = TodaySource()
            electricIdentity = identity
        }
        val cachedRoom = withContext(Dispatchers.IO) { electric.cachedRoom() }
        if (electricBalance.data?.roomVerify != cachedRoom?.roomVerify) {
            electricBalance = TodaySource()
        }
        if (!force && electricBalance.data == null) {
            val cached = withContext(Dispatchers.IO) {
                cachedRoom?.let { room -> electric.cachedBalance(room.roomVerify) ?: ElectricBalance(
                    room.roomVerify, room.fullName, "", "", "", fetchedAt = 0L,
                ) }
            }
            if (cached != null) {
                electricBalance = TodaySource(TodaySourceStatus.Ready, cached, cached.fetchedAt)
            }
        }
        // 有缓存时也明确标成旧数据更新中，避免把旧数值伪装成已完成；没有缓存时进入纯加载态。
        electricBalance = electricBalance.copy(
            status = if (electricBalance.data == null) TodaySourceStatus.Loading
            else TodaySourceStatus.Stale,
        )
        val result = runCatching {
            if (!withContext(Dispatchers.IO) { electric.isBound() }) {
                electricBalance = electricBalance.copy(status = TodaySourceStatus.Unbound, error = "")
                return@runCatching LoadOutcome.NotAttempted
            }
            // 与电费页、用量明细共用主体绑定的当前选择，失效才回退第一间。
            val room = electric.resolveRoom(forceRefresh = force)
            if (room == null) {
                electricBalance = TodaySource(status = TodaySourceStatus.Unbound)
                return@runCatching LoadOutcome.NotAttempted
            }
            if (electricBalance.data?.roomVerify != room.roomVerify) {
                electricBalance = TodaySource(status = TodaySourceStatus.Loading)
            }
            val balance = electric.balance(room.roomVerify, forceRefresh = force)
                ?: ElectricBalance(room.roomVerify, room.fullName, "", "", "", fetchedAt = 0L)
            electricBalance = TodaySource(TodaySourceStatus.Ready, balance, balance.fetchedAt)
            LoadOutcome.Success
        }
        return result.getOrElse {
            if (it is CancellationException) throw it
            electricBalance = electricBalance.copy(
                status = TodaySourceStatus.Failed,
                error = it.userFacingMessage(),
            )
            LoadOutcome.Failure
        }
    }

    /** 洗浴来源：没选过区域算未选区域（账号状态未知），失败只标自己的状态。 */
    suspend fun loadShower(force: Boolean): LoadOutcome {
        showerArea = showerArea.copy(
            status = if (showerArea.data == null) TodaySourceStatus.Loading
            else TodaySourceStatus.Stale,
        )
        val result = runCatching {
            val orgArea = withContext(Dispatchers.IO) { settings.lastShowerOrgArea.first() }
            val areaId = withContext(Dispatchers.IO) { settings.lastShowerAreaId.first() }
            if (orgArea.isBlank()) {
                showerArea = showerArea.copy(status = TodaySourceStatus.Unbound, error = "")
                return@runCatching LoadOutcome.NotAttempted
            }
            if (areaId.isBlank()) {
                showerArea = TodaySource(status = TodaySourceStatus.Empty)
                return@runCatching LoadOutcome.NotAttempted
            }
            val list = shower.areasWithState(orgArea, forceRefresh = force)
            val area = list.firstOrNull { it.id == areaId }
            showerArea = if (area == null) {
                TodaySource(status = TodaySourceStatus.Empty)
            } else {
                TodaySource(TodaySourceStatus.Ready, area, System.currentTimeMillis())
            }
            LoadOutcome.Success
        }
        return result.getOrElse {
            if (it is CancellationException) throw it
            showerArea = showerArea.copy(status = TodaySourceStatus.Failed, error = it.userFacingMessage())
            LoadOutcome.Failure
        }
    }

    /**
     * 学习通入口状态：只读缓存（联网同步由待办聚合的 Homework 来源策略负责，
     * 避免这里再打一次请求），未绑定/未同步/失败都不隐藏入口。
     */
    suspend fun loadXxt() {
        xxtSource = xxtSource.copy(
            status = if (xxtSource.data == null) TodaySourceStatus.Loading
            else TodaySourceStatus.Stale,
        )
        val result = runCatching {
            if (!withContext(Dispatchers.IO) { xxt.isBound() }) {
                xxtSource = xxtSource.copy(status = TodaySourceStatus.Unbound, error = "")
                return@runCatching
            }
            val cached = withContext(Dispatchers.IO) { xxt.cached() }
            xxtSource = TodaySource(
                TodaySourceStatus.Ready,
                cached,
                cached?.syncedAt ?: 0L,
            )
        }
        result.exceptionOrNull()?.let {
            if (it is CancellationException) throw it
            xxtSource = xxtSource.copy(status = TodaySourceStatus.Failed, error = it.userFacingMessage())
        }
    }

    /** 待办：仓库返回项 + 加载状态 + 来源错误；失败时保留上一份快照。 */
    suspend fun loadTodos(refresh: Boolean) {
        // 有旧快照时也保留 loading 标记；渲染层会同时保留旧行并说明正在更新。
        todos = todos.copy(loading = true)
        val result = runCatching {
            withContext(Dispatchers.IO) {
                todoRepository.localTodos(refresh = refresh, now = System.currentTimeMillis())
            }
        }
        todos = result.getOrElse { error ->
            if (error is CancellationException) throw error
            todos.copy(
                loading = false,
                failed = maxOf(1, todos.failed),
                errors = listOf(TodoSourceError(null, error.userFacingMessage())),
            )
        }
    }

    suspend fun reloadCachesOnResume() {
        // 跨周或序号对不上时先重读本周缓存（缓存命中不联网）。
        val loadedWeek = timetable.data?.week ?: 0
        val weekNow = if (semesterDm.isBlank()) 0 else {
            SemesterCalc.currentWeek(
                semesterDm,
                runCatching { settings.firstWeekStart.first() }.getOrDefault(0L),
                nowTick,
            )
        }
        if (loadedWeek == 0 || (weekNow > 0 && loadedWeek != weekNow)) loadTimetable(force = false)
        loadTodos(refresh = false)
        loadElectric(force = false)
        loadXxt()
    }

    LaunchedEffect(Unit) {
        // 三块来源各自独立完成：谁先就绪谁先上屏，不互相等待。
        coroutineScope {
            launch { loadTimetable(force = false) }
            launch { loadElectric(force = false) }
            launch { loadShower(force = false) }
            launch { loadXxt() }
            launch { loadTodos(refresh = false) }
        }
        // 今天页数据落定后，顺手让桌面小组件重建一次（内部去重合并）。
        UnionWidgetRefreshWorker.requestRefresh(context)
    }

    fun refresh() {
        if (refreshing) return
        refreshing = true
        launchUi {
            var attempted = 0
            var succeeded = 0
            var failed = 0
            var firstError: String? = null
            fun record(outcome: LoadOutcome, error: String) {
                if (outcome == LoadOutcome.NotAttempted) return
                attempted++
                if (outcome == LoadOutcome.Success) {
                    succeeded++
                } else {
                    failed++
                    if (firstError.isNullOrBlank()) firstError = error.ifBlank { "请稍后重试" }
                }
            }
            try {
                // 1) 先刷新声明纳入范围的来源。未绑定 / 未配置的来源返回 NotAttempted，
                //    这样「一次都没发请求」和「全部失败」才能区分开。
                record(loadTimetable(force = true), timetable.error)
                record(loadElectric(force = true), electricBalance.error)
                record(loadShower(force = true), showerArea.error)
                // 2) 再用同一批最新数据派生待办：考试/学业进展/学习通按各自声明的策略刷新，
                //    电费直接读刚写入的缓存，避免「余额已变但低电量待办还是旧的」。
                val todoResult = runCatching {
                    withContext(Dispatchers.IO) {
                        todoRepository.localTodos(refresh = true, now = System.currentTimeMillis())
                    }
                }
                val snapshot = todoResult.getOrNull()
                if (snapshot != null) {
                    todos = snapshot
                    attempted += snapshot.attempted
                    failed += snapshot.failed
                    succeeded += (snapshot.attempted - snapshot.failed).coerceAtLeast(0)
                    if (snapshot.failed > 0 && firstError.isNullOrBlank()) {
                        firstError = snapshot.errors.firstOrNull()?.message
                    }
                } else {
                    failed++
                    if (firstError.isNullOrBlank()) {
                        firstError = todoResult.exceptionOrNull()?.userFacingMessage()
                    }
                }
                // 学习通入口状态只重读缓存（刚同步完就读，数量才不会落后于待办卡）；
                // 联网同步已经算在待办聚合（Homework 来源）里，不重复计入 attempted。
                loadXxt()
                // 通知订阅方（今天页以外的监听者）缓存已变化；自身不重复聚合。
                todoRepository.notifySourcesChanged()
                // 触觉统一交给 PrismSnackbarHost：这里只发消息，不自己再响一次。
                when {
                    attempted == 0 -> messenger.info("没有可刷新的数据源，先绑定账号")
                    failed == 0 -> messenger.success("已刷新")
                    succeeded > 0 -> messenger.warning("部分数据未更新")
                    else -> messenger.error("刷新失败：${firstError ?: "请稍后重试"}")
                }
            } finally {
                refreshing = false
                UnionWidgetRefreshWorker.requestRefresh(context)
            }
        }
    }

    val jLate by settings.timetableJLate.collectAsState(initial = true)
    val fallbackValue by settings.timetableFallbackGroup.collectAsState(initial = 1)
    val lowElectricThreshold by settings.lowElectricThreshold.collectAsState(initial = 20)
    val remindEnabled by settings.remindEnabled.collectAsState(initial = true)
    val remindClass by settings.remindClass.collectAsState(initial = true)
    val classLead by settings.remindClassLead.collectAsState(initial = 10)
    val remindExam by settings.remindExam.collectAsState(initial = true)
    val remindAcademicProgress by settings.remindAcademicProgress.collectAsState(initial = true)
    val remindEvaluation by settings.remindEvaluation.collectAsState(initial = true)
    val remindLowElectric by settings.remindLowElectric.collectAsState(initial = true)
    val remindXxtHomework by settings.remindXxtHomework.collectAsState(initial = true)
    val firstWeekStartMs by settings.firstWeekStart.collectAsState(initial = 0L)
    val scheduleConfig = remember(jLate, fallbackValue) {
        TimetableScheduleConfig(
            j1ToJ6Slot = if (jLate) MorningSlot.Late else MorningSlot.Early,
            fallbackGroup = if (fallbackValue == 2) BuildingGroup.S1ToS6AndJ7 else BuildingGroup.J1ToJ6,
        )
    }

    // ---- 课表覆盖校验：学期 + 周次都要对上，才允许按「今天」取课 ----
    val weekNow = if (semesterDm.isBlank()) 0 else {
        SemesterCalc.currentWeek(semesterDm, firstWeekStartMs, nowTick)
    }
    val data = timetable.data
    val weekCovered = data != null && data.semesterDm == semesterDm &&
        (data.week <= 0 || weekNow <= 0 || data.week == weekNow)
    val staleWeek = data != null && weekNow > 0 && !weekCovered
    val today = SemesterCalc.dayOfWeek(nowTick)
    val todayCells = if (weekCovered) {
        data?.days?.firstOrNull { it.day == today }?.cells.orEmpty()
    } else {
        emptyList()
    }
    // 作息解析按 cell + config 缓存一次，不在每次重组/每秒 tick 里重解析。
    val scheduleOf = remember(todayCells, scheduleConfig) {
        todayCells.associate { it.id to TimetableSchedule.courseSchedule(it, scheduleConfig) }
    }
    val hasUnknownClassTime = remember(todayCells, scheduleOf, nowTick) {
        todayCells.any { cell ->
            val info = scheduleOf[cell.id]
            val startMs = info?.start?.let { SemesterCalc.timeToMillisToday(it, nowTick) }
            val endMs = info?.end?.let { SemesterCalc.timeToMillisToday(it, nowTick) }
            startMs == null || endMs == null || endMs <= startMs
        }
    }
    // 与桌面组件共用的「此刻/明天」定位：现行教务学期 + 既有周锚点，课表页浏览学期不参与。
    // 解析器只吃已在内存的两周数据（同步查表），联网预取走 loadTimetable，不在重组里发请求。
    val timetableSemesterSetting by settings.timetableSemesterDm.collectAsState(initial = "")
    val resolverSnapshot = remember(semesterDm, timetableSemesterSetting, firstWeekStartMs, scheduleConfig) {
        ResolverSnapshot(
            currentSemesterDm = semesterDm,
            timetableSemesterDm = timetableSemesterSetting,
            firstWeekStartMs = firstWeekStartMs,
            scheduleConfig = scheduleConfig,
        )
    }
    val resolution = remember(resolverSnapshot, data, tomorrowDataState, nowTick) {
        if (semesterDm.isBlank()) {
            null
        } else {
            NowTomorrowResolver.resolve(resolverSnapshot, nowTick) { sem, week ->
                listOfNotNull(data, tomorrowDataState)
                    .firstOrNull { it.semesterDm == sem && it.week == week }
            }
        }
    }
    val (legacyCurrent, legacyNext) = remember(todayCells, scheduleOf, nowTick) {
        computeCurrentNext(todayCells, scheduleOf, nowTick)
    }
    val current = resolution?.current?.cell ?: legacyCurrent
    val next = resolution?.next?.cell ?: legacyNext
    // 今天没有任何定时剩余、也没有未知作息的课可能在今天剩余时，顶部切到明天三态；
    // 今天有未知作息课时它可能就是今天的课，仍保留「今天的课程时间未知」，不跳明天。
    // 跨周/跨学期那周尚未预取就位时先不切（避免把「预取中」闪成「明天课表未同步」）；
    // 与今天同一周时明天数据就在今天那份里，无需等预取标记。
    val tomorrowDerivedTarget = resolution?.tomorrow?.let { it.semesterDm to it.week }
    val tomorrowPrefetched = tomorrowDerivedTarget != null &&
        (tomorrowTargetState == tomorrowDerivedTarget ||
            (data != null && tomorrowDerivedTarget.first == data.semesterDm &&
                tomorrowDerivedTarget.second == data.week))
    val showTomorrow = weekCovered && resolution != null && tomorrowPrefetched &&
        current == null && next == null &&
        !resolution.hasUnknownToday &&
        resolution.today.status != DayDataStatus.NotSynced
    val tomorrowFirstCell = resolution.takeIf { showTomorrow }?.tomorrowFirstCell
    val courseGroups = remember(todayCells, scheduleOf) {
        groupTodayCells(todayCells, scheduleOf)
    }
    val currentInfo = current?.let { scheduleOf[it.id] }
    val nextInfo = next?.let { scheduleOf[it.id] }
    val hasOngoingClass = current != null
    // Hero 的秒级进度：只有正在上课且允许动效时才用秒级时钟，其余一律用分钟级。
    // 秒级时钟只在「正在上课」期间推进，刚开课或刚回到前台时它可能比 nowTick 旧一截，
    // 取较新的那个，避免首帧把倒计时/进度画成上一次上课的残留值。
    // 关键：这里只把读取包进 lambda，根组合作用域不读 heroTick，上课期间整页根重组归零；
    // Hero 内部在绘制/放置阶段调用它，仅失效进度层，不重组整张卡。
    val heroSecondNow: () -> Long = {
        if (hasOngoingClass && motion.enabled) maxOf(heroTick, nowTick) else nowTick
    }

    val classReminder = if (remindEnabled && remindClass) {
        nextInfo?.let { info ->
            val startMs = SemesterCalc.timeToMillisToday(info.start, nowTick)
            val minutes = startMs?.let { ((it - nowTick) / 60_000L).toInt() }
            if (next != null && minutes != null && minutes in 0..classLead) next else null
        }
    } else {
        null
    }

    // ---- 时钟：受生命周期约束（后台不再推进），分钟级 + Hero 内秒级 ----
    val boundaryMs = remember(current?.id, next?.id, scheduleOf, nowTick) {
        nextClassBoundaryMs(currentInfo, nextInfo, nowTick)
    }
    LaunchedEffect(lifecycleOwner, boundaryMs) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                val now = System.currentTimeMillis()
                nowTick = now
                val minuteDelay = 60_000L - now % 60_000L
                val boundaryDelay = boundaryMs?.let { (it - now + 1).coerceAtLeast(1_000L) }
                delay(minOf(minuteDelay, boundaryDelay ?: minuteDelay))
            }
        }
    }
    LaunchedEffect(lifecycleOwner, hasOngoingClass, motion.enabled) {
        if (!hasOngoingClass || !motion.enabled) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                heroTick = System.currentTimeMillis()
                delay(1_000L)
            }
        }
    }
    // 回到前台：重读缓存（不联网），分钟时钟上面已经重启。
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (resumedBefore) {
                nowTick = System.currentTimeMillis()
                reloadCachesOnResume()
            }
            resumedBefore = true
            awaitCancellation()
        }
    }
    // 提醒开关 / 阈值变化：只重读缓存重新聚合待办，不联网。
    LaunchedEffect(
        remindEnabled,
        remindExam,
        remindAcademicProgress,
        remindEvaluation,
        remindLowElectric,
        remindXxtHomework,
        lowElectricThreshold,
    ) {
        if (!resumedBefore) return@LaunchedEffect
        loadTodos(refresh = false)
    }
    // 来源缓存变化（Flow）：重算待办文案与过期过滤。
    LaunchedEffect(Unit) {
        todoRepository.changes.collect {
            if (!refreshing) loadTodos(refresh = false)
        }
    }
    // 跨周：缓存不是本周时重读该周缓存（命中立即上屏，未命中才联网）。
    LaunchedEffect(weekNow, semesterDm) {
        if (weekNow <= 0) return@LaunchedEffect
        val loadedWeek = timetable.data?.week ?: 0
        if (loadedWeek in 1 until weekNow || loadedWeek > weekNow) {
            loadTimetable(force = false)
        }
    }
    // 跨日后解析器推出的明天目标与已预取目标不一致时补拉一次（就绪后才补，避免开屏重复请求）；
    // loadTimetable 无论成败都记下目标，失败不会循环重试，先按未同步呈现。
    LaunchedEffect(
        resolution?.tomorrow?.semesterDm,
        resolution?.tomorrow?.week,
        tomorrowTargetState,
        timetable.status,
    ) {
        if (timetable.status != TodaySourceStatus.Ready) return@LaunchedEffect
        val derived = resolution?.tomorrow?.let { it.semesterDm to it.week }
            ?: return@LaunchedEffect
        if (tomorrowTargetState != derived) loadTimetable(force = false)
    }

    val todayDate = remember(nowTick) { LocalDate.now() }
    val visibleTodos = remember(todos.items, todayDate) {
        todos.items.filterNot { isTodoExpired(it, todayDate) }
    }
    // 页头日期文案只按「天」变化：用按天稳定的 todayDate 做键缓存，避免每分钟重组都重新格式化日期。
    val todaySubtitleText = remember(todayDate, today) { todaySubtitle(today, nowTick) }
    val timetableLoading = timetable.status == TodaySourceStatus.Loading && timetable.data == null
    // 稳定回调：避免根重组时课程行拿到新的点击 lambda，破坏行级跳过。
    val openCourse: (CourseCell) -> Unit = remember {
        { cell -> courseInfo = cell }
    }

    PrismRefreshContainer(
        refreshing = refreshing,
        onRefresh = { refresh() },
        modifier = modifier,
    ) {
        // 限宽只加在列表内容上；刷新容器仍保持整屏，不用限宽容器包住刷新容器。
        LazyColumn(
            modifier = Modifier
                .pageWidth()
                .fillMaxSize(),
            // 例外登记：Tab 页顶距 8dp 呼吸感留白（全应用裁决 (2)），非页面边距令牌。
            contentPadding = PaddingValues(
                start = PrismSpace.Page,
                end = PrismSpace.Page,
                top = 8.dp,
                bottom = PrismSpace.Bottom + LocalPrismBottomInset.current,
            ),
            verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
        ) {
            item(key = "header") {
                // 与生活、我的同一套滚动页头：大标题 + 一行说明 + 右侧 48dp 动作，
                // 刷新和提醒不再只藏在下拉手势里；页头随内容滚动，不另加折叠顶栏。
                PrismPageHeader(
                    subtitle = todaySubtitleText,
                    actions = {
                        PrismIconButton(
                            icon = Lucide.Bell,
                            contentDescription = "提醒中心",
                            onClick = onOpenReminders,
                        )
                        PrismRefreshButton(
                            feedbackMode = RefreshFeedbackMode.PullIndicator,
                            refreshing = refreshing,
                            contentDescription = "刷新今日",
                            onClick = { refresh() },
                        )
                    },
                    modifier = Modifier.animateItem(
                        fadeInSpec = motion.defaultEffects(),
                        placementSpec = motion.defaultSpatial(),
                        fadeOutSpec = motion.fastEffects(),
                    ),
                )
            }
            classReminder?.let { cell ->
                item(key = "classReminder") {
                    PrismNoticeBanner(
                        title = countdownText(nextInfo, nowTick).orEmpty(),
                        message = listOfNotNull(
                            cell.name,
                            displayLocation(cell.location).takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        tone = PrismNoticeTone.Info,
                        icon = Lucide.Bell,
                        modifier = Modifier.animateItem(
                            fadeInSpec = motion.defaultEffects(),
                            placementSpec = motion.defaultSpatial(),
                            fadeOutSpec = motion.fastEffects(),
                        ),
                        // 整卡可点已足够；去掉嵌套按钮，避免读屏出现两个指向同一动作的目标。
                        onClick = onOpenTimetable,
                    )
                }
            }
            // 来源状态就地给绑定 / 重试入口，而不是只在整页刷新里兜底。
            if (!timetableLoading && timetable.status == TodaySourceStatus.Unbound) {
                item(key = "timetableUnbound") {
                    PrismNoticeBanner(
                        title = "未绑定教务",
                        message = "登录教务后查看今日课程、上课提醒与考试倒计时",
                        tone = PrismNoticeTone.Info,
                        actionLabel = "打开课表",
                        onAction = onOpenTimetable,
                        modifier = Modifier.animateItem(
                            fadeInSpec = motion.defaultEffects(),
                            placementSpec = motion.defaultSpatial(),
                            fadeOutSpec = motion.fastEffects(),
                        ),
                    )
                }
            } else if (!timetableLoading && timetable.status == TodaySourceStatus.Failed) {
                item(key = "timetableFailed") {
                    PrismNoticeBanner(
                        title = "更新失败",
                        message = listOfNotNull(
                            timetable.error.ifBlank { "请稍后重试" },
                            formatUpdatedAt(timetable.updatedAt).takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        tone = PrismNoticeTone.Warning,
                        actionLabel = "重试",
                        onAction = { refresh() },
                        modifier = Modifier.animateItem(
                            fadeInSpec = motion.defaultEffects(),
                            placementSpec = motion.defaultSpatial(),
                            fadeOutSpec = motion.fastEffects(),
                        ),
                    )
                }
            }
            if (timetableLoading) {
                // 只有课表主区还没就绪时才显示骨架；电费/洗浴/待办各自补齐，不拖住课表。
                item(key = "timetableSkeleton") {
                    TodaySkeleton(
                        modifier = Modifier.animateItem(
                            fadeInSpec = motion.defaultEffects(),
                            placementSpec = motion.defaultSpatial(),
                            fadeOutSpec = motion.fastEffects(),
                        ),
                    )
                }
            } else if (timetable.status != TodaySourceStatus.Unbound && !staleWeek) {
                // 未绑定和旧周状态只由横幅说明并给动作，Hero 不再同屏重复空态。
                item(key = "hero") {
                    NextClassHero(
                        current = current,
                        next = next,
                        currentInfo = currentInfo,
                        nextInfo = nextInfo,
                        hasTimetable = weekCovered,
                        hasClassesToday = todayCells.isNotEmpty(),
                        hasUnknownClassTime = hasUnknownClassTime,
                        showTomorrow = showTomorrow,
                        tomorrowFirst = tomorrowFirstCell,
                        tomorrowInfo = resolution?.tomorrowFirstTimed?.info,
                        tomorrowStatus = resolution?.tomorrow?.status,
                        tomorrowLabel = resolution?.let {
                            "明天 · " + todayWeekLabel(it.tomorrow.day)
                        }.orEmpty(),
                        now = nowTick,
                        secondNow = heroSecondNow,
                        onClick = onOpenTimetable,
                        onOpenCourse = { courseInfo = it },
                        modifier = Modifier.animateItem(
                            fadeInSpec = motion.defaultEffects(),
                            placementSpec = motion.defaultSpatial(),
                            fadeOutSpec = motion.fastEffects(),
                        ),
                    )
                }
            }
            if (staleWeek) {
                item(key = "staleWeek") {
                    PrismNoticeBanner(
                        title = "课表不是本周的",
                        message = "当前显示第 ${data?.week} 周，本周为第 $weekNow 周。",
                        tone = PrismNoticeTone.Warning,
                        actionLabel = "重试",
                        onAction = { refresh() },
                        modifier = Modifier.animateItem(
                            fadeInSpec = motion.defaultEffects(),
                            placementSpec = motion.defaultSpatial(),
                            fadeOutSpec = motion.fastEffects(),
                        ),
                    )
                }
            }

            // 整页首屏（课表主区尚未就绪）时用贴合骨架统一占位；真实分区块等课表落定后再各自呈现，
            // 避免「骨架 + 真实 loading 块」同屏重复。
            if (!timetableLoading) {
            // 待办排在课程之前：先看待办，再看今天课程；无待办时也保留一块柔和空态。
            item(key = "todos") {
                TodayTodoSection(
                    todos = todos,
                    visibleTodos = visibleTodos,
                    xxt = xxtSource,
                    now = nowTick,
                    onOpenEvaluation = onOpenEvaluation,
                    onOpenExams = onOpenExams,
                    onOpenProgress = onOpenProgress,
                    onOpenElectric = onOpenElectric,
                    onOpenHomework = onOpenHomework,
                    onRetry = { refresh() },
                    modifier = Modifier.animateItem(
                        fadeInSpec = motion.defaultEffects(),
                        placementSpec = motion.defaultSpatial(),
                        fadeOutSpec = motion.fastEffects(),
                    ),
                )
            }

            if (courseGroups.isNotEmpty()) item(key = "todayCourses") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(
                            fadeInSpec = motion.defaultEffects(),
                            placementSpec = motion.defaultSpatial(),
                            fadeOutSpec = motion.fastEffects(),
                        ),
                    verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
                ) {
                    courseGroups.forEach { (label, cells) ->
                        TodayCourseGroup(
                            label = label,
                            cells = cells,
                            scheduleOf = scheduleOf,
                            current = current,
                            nowTick = nowTick,
                            onOpenCourse = openCourse,
                        )
                    }
                }
            }

            item(key = "life") {
                TodayLifeSection(
                    electricBalance = electricBalance,
                    lowElectricThreshold = lowElectricThreshold,
                    showerArea = showerArea,
                    onOpenElectric = onOpenElectric,
                    onOpenShower = onOpenShower,
                    onRetry = { refresh() },
                    modifier = Modifier.animateItem(
                        fadeInSpec = motion.defaultEffects(),
                        placementSpec = motion.defaultSpatial(),
                        fadeOutSpec = motion.fastEffects(),
                    ),
                )
            }
            }
        }
    }

    courseInfo?.let { cell ->
        CourseInfoDialog(cell = cell, config = scheduleConfig, onDismiss = { courseInfo = null })
    }
}

// ---------------- 加载骨架 ----------------

/**
 * 今天页加载骨架：贴合真实首屏排版——下一节课 Hero 卡 → 今日待办（小标题 + 三条带图标待办行）
 * → 今日课程（分组小标题 + 两条课程行）→ 生活速览（小标题 + 电费 / 洗浴两格）。
 *
 * 位于 LazyColumn item 内，横向边距由列表 contentPadding（PrismSpace.Page）统一提供，故此处传 0。
 */
@Composable
private fun TodaySkeleton(modifier: Modifier = Modifier) {
    SkeletonPage(modifier = modifier, horizontalPadding = 0.dp) {
        // 下一节课 Hero 卡：真实有课态最小高度 150dp。
        SkeletonCard(height = 150.dp, corner = PrismShapeRole.Hero)
        // 今日待办：小胶囊标题 + 三条待办行（左图标 + 两行文案 + 尾部箭头）。
        SkeletonTextLines(lines = 1)
        repeat(3) {
            SkeletonRow(leading = true, lines = 2, trailing = true)
        }
        // 今日课程：分组小标题 + 两条课程行（课名 + 细节两行，右侧时段）。
        SkeletonTextLines(lines = 1)
        repeat(2) {
            SkeletonRow(leading = false, lines = 2, trailing = true)
        }
        // 生活速览：小胶囊标题 + 电费 / 洗浴两格。
        SkeletonTextLines(lines = 1)
        SkeletonStatRow(count = 2, height = 88.dp)
    }
}

// ---------------- 来源状态 ----------------

/** 每个来源独立的状态。 */
private enum class TodaySourceStatus { Unbound, Loading, Ready, Empty, Stale, Failed }

/**
 * 一个来源的状态 + 数据 + 最近成功时间 + 失败原因。
 *
 * [data] 非空而 [status] 为 Failed 时表示“有旧缓存但这次更新失败”：内容照常展示，
 * 只在区块脚注提示失败原因与最近成功时间。
 */
private data class TodaySource<T>(
    val status: TodaySourceStatus = TodaySourceStatus.Loading,
    val data: T? = null,
    val updatedAt: Long = 0L,
    val error: String = "",
) {
    val hasData: Boolean get() = data != null

    /**
     * 需要就地提示的问题：未绑定 / 空态 / 旧数据更新中 / 更新失败；正常就绪返回空串。
     */
    fun problemNote(
        unboundText: String,
        emptyText: String = "暂无数据",
    ): String = when (status) {
        TodaySourceStatus.Unbound -> unboundText
        TodaySourceStatus.Empty -> emptyText
        TodaySourceStatus.Stale -> "正在更新 · ${formatUpdatedAt(updatedAt).takeIf { it.isNotBlank() } ?: "已有旧数据"}"
        TodaySourceStatus.Failed -> listOfNotNull(
            "更新失败",
            error.ifBlank { "请稍后重试" },
            formatUpdatedAt(updatedAt).takeIf { it.isNotBlank() },
        ).joinToString(" · ")
        TodaySourceStatus.Loading, TodaySourceStatus.Ready -> ""
    }
}

/** 单个来源一次加载的结果：只有 Success/Failure 才计入刷新的 attempted。 */
private enum class LoadOutcome { NotAttempted, Success, Failure }

// ---------------- Hero 卡：上课态 / 无课态 ----------------

/** 有课态的最小高度（内容容器高度下限；大字号下可以长高，不裁内容）。 */
private val inClassHeight = 150.dp

/** 无课态的最小高度。 */
private val idleHeight = 104.dp

/** 字号大到 1.3 倍以上时，把“状态 / 倒计时”拆成上下两行，避免互相挤压。 */
private const val HERO_STACK_FONT_SCALE = 1.3f

/** 只保存 Hero 的状态内容，不含秒级进度；状态转场不能被每秒 tick 重新触发。 */
private data class HeroContent(
    val course: CourseCell?,
    val info: CourseScheduleInfo?,
    val isCurrent: Boolean,
    val isTomorrow: Boolean,
    val dayLabel: String,
    val idleTitle: String,
    val idleSubtitle: String?,
)

@Composable
private fun NextClassHero(
    current: CourseCell?,
    next: CourseCell?,
    currentInfo: CourseScheduleInfo?,
    nextInfo: CourseScheduleInfo?,
    hasTimetable: Boolean,
    hasClassesToday: Boolean,
    hasUnknownClassTime: Boolean,
    now: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    secondNow: () -> Long = { now },
    showTomorrow: Boolean = false,
    tomorrowFirst: CourseCell? = null,
    tomorrowInfo: CourseScheduleInfo? = null,
    tomorrowStatus: DayDataStatus? = null,
    tomorrowLabel: String = "",
    onOpenCourse: (CourseCell) -> Unit = {},
) {
    val motion = rememberPrismMotion()
    val tomorrowCourse = if (showTomorrow && current == null && next == null) tomorrowFirst else null
    val content = HeroContent(
        course = current ?: next ?: tomorrowCourse,
        info = when {
            current != null -> currentInfo
            next != null -> nextInfo
            else -> tomorrowInfo
        },
        isCurrent = current != null,
        isTomorrow = current == null && next == null && tomorrowCourse != null,
        dayLabel = tomorrowLabel,
        // 没有可识别的当前/下一节课不等于全部已结束：仍有未知作息时单独说明，
        // 其余今天确无剩余时按明天三态：有首课走课程行、已加载无课、未同步。
        idleTitle = when {
            showTomorrow && tomorrowStatus == DayDataStatus.Empty -> "明天没有课"
            showTomorrow && tomorrowStatus == DayDataStatus.NotSynced -> "明天课表未同步"
            hasClassesToday && hasUnknownClassTime -> "今天的课程时间未知"
            hasClassesToday -> "今天的课已结束"
            !hasTimetable -> "课表未同步"
            else -> "今天没有课"
        },
        idleSubtitle = when {
            showTomorrow && tomorrowStatus == DayDataStatus.NotSynced -> "查看课表"
            !hasTimetable -> "查看本周课表"
            else -> null
        },
    )
    // 当前/下一节/明天首课共用纯信息浮卡；无具体课程时保留打开课表的入口。
    val courseForClick = content.course
    val cardOnClick: () -> Unit = if (courseForClick != null) {
        { onOpenCourse(courseForClick) }
    } else {
        onClick
    }
    val containerColor = if (current != null) prismCourseContainer(current.name) else surfaceColorOf(SurfaceLevel.Card)
    val railShape = prismShape(PrismShapeRole.GroupInner)
    val stacked = LocalDensity.current.fontScale >= HERO_STACK_FONT_SCALE
    // Hero 低透明 Mesh 氛围：底色仍是不透明 containerColor，Mesh 在 Surface 内部叠在其上做气韵，
    // 阴影只落在卡片外圈；前景文字（onContainer）对比度不变，也不会出现整块灰底。
    val heroMeshPainter = rememberPrismMeshPainter(alpha = PrismMesh.SurfaceAlpha)

    PrismCard(
        modifier = modifier.fillMaxWidth(),
        onClick = cardOnClick,
        containerColor = containerColor,
        meshPainter = heroMeshPainter,
        corner = PrismShapeRole.Hero,
        contentPadding = PaddingValues(PrismSpace.CardHero),
    ) {
        AnimatedContent(
            targetState = content,
            contentKey = { hero ->
                hero.course?.let { Triple(it.id, hero.isCurrent, hero.isTomorrow) } ?: hero.idleTitle
            },
            transitionSpec = { PrismSpec.fadeContentTransform(motion) },
            label = "today-hero-state",
            modifier = Modifier.fillMaxWidth(),
        ) { hero ->
            val course = hero.course
            val onContainer = if (hero.isCurrent && course != null) {
                prismCourseOnContainer(course.name)
            } else {
                MaterialTheme.colorScheme.onSurface
            }
            // heightIn(min) 而不是固定高度：大字号可以长高，常规字号保持 150/104dp。
            // 进度轨底对齐，不依赖 LazyColumn 中无剩余高度可分配的 weight。
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = if (course != null) inClassHeight else idleHeight),
            ) {
                if (course != null) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopStart)
                            .padding(bottom = 16.dp),
                    ) {
                        HeroHeadline(
                            status = when {
                                hero.isCurrent -> "正在上课"
                                hero.isTomorrow -> hero.dayLabel.ifBlank { "明天" }
                                else -> "下一节"
                            },
                            // 明天首课只给开始时刻、不给相对倒计时（相对量会随停留时长过期）；
                            // 起止区间在下方副行。未知作息的明天首课没有时刻，如实显示未知。
                            countdown = when {
                                hero.isCurrent -> currentRemainingText(hero.info, now)
                                hero.isTomorrow -> hero.info?.start
                                else -> countdownText(hero.info, now)
                            } ?: "时间未知",
                            stacked = stacked,
                            color = onContainer,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = course.name,
                            style = pageTitleStyle(),
                            color = onContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val subtitle = listOfNotNull(
                            hero.info?.takeIf { !hero.isCurrent }?.let { "${it.start}–${it.end}" },
                            displayLocation(course.location).takeIf { it.isNotBlank() },
                            course.teacher.takeIf { it.isNotBlank() },
                        ).joinToString(" · ")
                        if (subtitle.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = subtitle,
                                style = subheadlineStyle(),
                                color = prismTextMuted(onContainer),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    HeroProgress(
                        progress = {
                            if (hero.isTomorrow) 0f
                            else classProgress(hero.info, hero.isCurrent, secondNow())
                        },
                        onContainer = onContainer,
                        railShape = railShape,
                    )
                } else {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .align(Alignment.CenterStart),
                    ) {
                        Text(
                            text = hero.idleTitle,
                            style = pageTitleStyle(),
                            color = onContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        hero.idleSubtitle?.let { subtitle ->
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = subtitle,
                                style = subheadlineStyle(),
                                color = prismTextMuted(onContainer),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Hero 进度轨：底对齐铺满卡片宽度，tone 与容器前景一致。
 *  进度以 lambda 传入、在 drawBehind 绘制阶段读取：秒级推进只重绘进度层，
 *  不再靠 `fillMaxWidth` 触发布局重排，也不会因 `now` 变化重组整张 Hero 卡。 */
@Composable
private fun BoxScope.HeroProgress(progress: () -> Float, onContainer: Color, railShape: Shape) {
    Box(
        Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .height(6.dp)
            .clip(railShape)
            .background(onContainer.withAlpha(PrismAlpha.Track)),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val fraction = progress().coerceIn(0f, 1f)
                    if (fraction <= 0f) return@drawBehind
                    val w = size.width * fraction
                    val h = size.height
                    // 用胶囊圆角绘制进度段，右端保持与轨道一致的小圆角。
                    drawRoundRect(
                        color = onContainer,
                        size = Size(w, h),
                        cornerRadius = CornerRadius(minOf(w, h) / 2f),
                    )
                },
        )
    }
}

/** Hero 顶行：常规字号左右排布，大字号上下拆开；倒计时始终等宽数字。 */
@Composable
private fun HeroHeadline(
    status: String,
    countdown: String,
    stacked: Boolean,
    color: Color,
) {
    if (stacked) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                text = status,
                style = caption1Style(),
                color = color,
                maxLines = 1,
            )
            HeroCountdown(countdown, color)
        }
    } else {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = status,
                style = caption1Style(),
                color = color,
                maxLines = 1,
            )
            Spacer(Modifier.weight(1f))
            HeroCountdown(countdown, color)
        }
    }
}

/** 文案只按分钟变化时淡变；不对秒级数值或进度加补间，减少动效时连尺寸转场一起 snap。 */
@Composable
private fun HeroCountdown(countdown: String, color: Color) {
    val motion = rememberPrismMotion()
    AnimatedContent(
        targetState = countdown,
        transitionSpec = { PrismSpec.fadeContentTransform(motion) },
        label = "today-hero-countdown",
    ) { text ->
        Text(
            text = text,
            style = footnoteStyle().copy(fontFeatureSettings = "tnum"),
            color = color,
            maxLines = 1,
        )
    }
}

// ---------------- 今日课程：按上午 / 下午 / 晚上分组 ----------------

@Composable
internal fun TodayCourseGroup(
    label: String,
    cells: List<CourseCell>,
    scheduleOf: Map<String, CourseScheduleInfo?>,
    current: CourseCell?,
    nowTick: Long,
    onOpenCourse: (CourseCell) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        // 左对齐小胶囊做组标题，只占左侧、不拉满（与生活/待办共用同一组件）。
        TodaySectionLabel(label)
        Spacer(Modifier.height(PrismSpace.SectionHeaderBottom))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // 与原行内 BoxWithConstraints 等价：卡片内容宽度减去行左右内边距，再判断 compact。
            val rowContentWidth = maxWidth - PrismSpace.RowHorizontal * 2
            val compact = rowContentWidth >= COMPACT_ROW_WIDTH &&
                LocalDensity.current.fontScale < COMPACT_ROW_FONT_SCALE
            PrismCard(
                // 分组本身是集合节点：读屏进入时先报「共 N 门课」，每行再报行位置。
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { collectionInfo = CollectionInfo(rowCount = cells.size, columnCount = 1) },
                containerColor = surfaceColorOf(SurfaceLevel.Card),
                contentPadding = PaddingValues(0.dp),
            ) {
                cells.forEachIndexed { index, cell ->
                    val info = scheduleOf[cell.id]
                    val isCurrent = current?.id == cell.id
                    val statusText = todayCourseStatus(info, nowTick, isCurrent)
                    val onClick = remember(cell, onOpenCourse) { { onOpenCourse(cell) } }
                    TodayCourseRow(
                        cell = cell,
                        info = info,
                        isCurrent = isCurrent,
                        compact = compact,
                        statusText = statusText,
                        index = index,
                        onClick = onClick,
                    )
                    if (index < cells.lastIndex) {
                        RowDivider(horizontal = PrismSpace.RowHorizontal)
                    }
                }
            }
        }
    }
}

/** 单行课程状态：在组内随分钟时钟计算，状态未变时行内可跳过重组。 */
private fun todayCourseStatus(
    info: CourseScheduleInfo?,
    nowTick: Long,
    isCurrent: Boolean,
): String {
    val startMs = info?.start?.let { SemesterCalc.timeToMillisToday(it, nowTick) }
    val endMs = info?.end?.let { SemesterCalc.timeToMillisToday(it, nowTick) }
    return when {
        isCurrent -> "正在上课"
        endMs != null && endMs < nowTick -> "已结束"
        startMs != null && startMs > nowTick -> "未开始"
        else -> ""
    }
}

/** 窄于 [COMPACT_ROW_WIDTH] 或字号大于 [COMPACT_ROW_FONT_SCALE] 时改成多行排布。 */
private val COMPACT_ROW_WIDTH = 300.dp
private const val COMPACT_ROW_FONT_SCALE = 1.15f

/**
 * 课程行：课程名优先拿宽度。
 *
 * - 常规宽度/常规字号：课程名独占剩余宽度，第二行「节次·地点·教师 + 状态」，时段右对齐；
 * - 窄屏或大字号：课程名独立一行（最多两行），第二行时间 + 状态，第三行地点至少两行。
 */
@Composable
private fun TodayCourseRow(
    cell: CourseCell,
    info: CourseScheduleInfo?,
    isCurrent: Boolean,
    compact: Boolean,
    statusText: String,
    index: Int,
    onClick: () -> Unit,
) {
    val statusColor = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    val detail = remember(cell) {
        listOfNotNull(
            todaySectionsText(cell.sections),
            displayLocation(cell.location).takeIf { it.isNotBlank() },
            cell.teacher.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
    }
    val timeText = remember(info) { info?.let { "${it.start}–${it.end}" }.orEmpty() }
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberPrismHaptics()

    Column(
        Modifier
            .fillMaxWidth()
            .semantics { collectionItemInfo = CollectionItemInfo(index, 1, 0, 1) }
            // 整行是一个读屏节点：课程名、时间、地点/老师与状态一起播报，
            // 否则可点击行会被拆成多段分别聚焦（与 PrismRow 同一约定）。
            .semantics(mergeDescendants = true) {}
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
    ) {
        // 两种排布都要纵向堆叠：统一放一层 Column。
        Column(Modifier.fillMaxWidth()) {
            if (compact) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = cell.name,
                        style = headlineStyle(),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (timeText.isNotEmpty()) {
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = timeText,
                            style = footnoteStyle().copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                    }
                }
                if (detail.isNotEmpty() || statusText.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = detail,
                            style = footnoteStyle(),
                            color = prismTextMuted(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (statusText.isNotEmpty()) {
                            Text(
                                text = statusText,
                                style = caption1Style(),
                                color = statusColor,
                                maxLines = 1,
                            )
                        }
                    }
                }
            } else {
                // 课程名独立一行，最多两行；时间与状态下一行；地点/教师至少两行可用。
                Text(
                    text = cell.name,
                    style = headlineStyle(),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (timeText.isNotEmpty() || statusText.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (timeText.isNotEmpty()) {
                            Text(
                                text = timeText,
                                style = footnoteStyle().copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        if (statusText.isNotEmpty()) {
                            Text(
                                text = statusText,
                                style = caption1Style(),
                                color = statusColor,
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (detail.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = detail,
                        style = footnoteStyle(),
                        color = prismTextMuted(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

// ---------------- 生活速览 / 今日待办（与课程分组共用胶囊标题与卡片语言） ----------------

/**
 * 左侧小胶囊 section 标题：左对齐、只占内容宽，不拉满整行。
 * 课程分组 / 生活速览 / 今日待办共用，保证今天页只有一种「小标题」语言。
 */
@Composable
private fun TodaySectionLabel(text: String, modifier: Modifier = Modifier) {
    // 登记例外：Today 仪表盘胶囊分区标题（lead 裁决 T-07），与全 App 的 SectionHeader 并存，
    // 仅今天页内三处（课程分组/生活速览/今日待办）共用本实现；描边走 prismEdge 发丝线同卡体系。
    val pill = prismShape(Float.MAX_VALUE)
    Box(
        modifier
            .clip(pill)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .prismEdge(pill)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = caption1Style(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            // 小胶囊标题就是这一段的标题：读屏按标题跳「上午课程 / 生活速览 / 今日待办」。
            modifier = Modifier.semantics { heading() },
        )
    }
}

@Composable
private fun RowDivider(horizontal: Dp = 0.dp) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontal)
            .height(1.dp)
            .background(MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.DividerSoft)),
    )
}

/** 生活速览：一张卡里左右两格（电费 / 洗浴），中间一条 1dp 竖分隔线。 */
@Composable
private fun TodayLifeSection(
    electricBalance: TodaySource<ElectricBalance>,
    lowElectricThreshold: Int,
    showerArea: TodaySource<ShowerArea>,
    onOpenElectric: () -> Unit,
    onOpenShower: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 未绑定 / 已换账号时不展示上一个账号（或上一个区域）的数值：大数值、低电量强调色
    // 与下方「未绑定」脚注必须一致，否则卡片会一边说未绑定一边显示旧余额。
    val balance = electricBalance.data.takeIf { electricBalance.status != TodaySourceStatus.Unbound }
    val area = showerArea.data.takeIf { showerArea.status != TodaySourceStatus.Unbound }
    val low = ElectricLowState.isLow(balance, lowElectricThreshold)
    // 卡片保持中性底，所以低电量强调色用「中性底上可读」的 warning() 前景色，
    // 而不是只适合配 warningContainer 底色的 onWarningContainer()。
    val warn = PrismStatus.warning()
    val electricLoading = electricBalance.status == TodaySourceStatus.Loading
    val showerLoading = showerArea.status == TodaySourceStatus.Loading
    val electricNote = electricBalance.problemNote(
        unboundText = "未绑定房间",
        emptyText = "暂无电费数据",
    )
    val showerNote = showerArea.problemNote(
        unboundText = "未连接洗浴账号",
        emptyText = "未选择洗浴区域",
    )
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(PrismSpace.SectionHeaderBottom)) {
        TodaySectionLabel("生活速览")
        PrismCard(
            // 一格两列的固定集合：读屏知道这是「1 行 2 列」的第几个格子。
            modifier = Modifier
                .fillMaxWidth()
                .semantics { collectionInfo = CollectionInfo(rowCount = 1, columnCount = 2) },
            containerColor = surfaceColorOf(SurfaceLevel.Card),
            contentPadding = PaddingValues(0.dp),
        ) {
            // IntrinsicSize.Min + fillMaxHeight：竖分隔线跟着较高的一格走，两格等高、可点区域也吃满整格。
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                TodayLifeCell(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics { collectionItemInfo = CollectionItemInfo(0, 1, 0, 1) },
                    icon = Lucide.Zap,
                    label = "电费",
                    accent = if (low) warn else MaterialTheme.colorScheme.onSurfaceVariant,
                    value = ElectricNumbers.value(balance?.kwh)?.let { "${ElectricStats.formatKwh(it)} 度" } ?: "—",
                    valueColor = if (low) warn else MaterialTheme.colorScheme.onSurface,
                    subtitle = when {
                        balance != null -> {
                            buildString {
                                if (low) append("剩余电量低于 $lowElectricThreshold 度 · 及时充值 · ")
                                if (ElectricLowState.of(balance, lowElectricThreshold) == ElectricLowState.State.UNKNOWN) append("剩余电量待同步 · ")
                                append(ElectricStats.formatTodayUse(balance.todayUse))
                            }
                        }
                        electricLoading -> "正在读取剩余电量"
                        else -> "查看剩余电量与用量"
                    },
                    onClick = if (electricLoading) null else onOpenElectric,
                )
                Box(
                    Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.DividerSoft)),
                )
                TodayLifeCell(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics { collectionItemInfo = CollectionItemInfo(0, 1, 1, 1) },
                    icon = Lucide.Droplet,
                    label = "洗浴",
                    accent = MaterialTheme.colorScheme.onSurfaceVariant,
                    value = area?.let { "${it.idleNum} 个空闲" } ?: "—",
                    subtitle = when {
                        area != null -> {
                            if (area.queueNum > 0) "排队 ${area.queueNum} 人" else "暂无人排队"
                        }
                        showerLoading -> "正在读取空闲设备"
                        else -> "查看空闲设备与排队"
                    },
                    onClick = if (showerLoading) null else onOpenShower,
                )
            }
        }
        // 任一来源失败/未绑定时就地给动作：未绑定去对应服务页「去绑定」，
        // 只有加载失败才「重试」；未绑定状态下绝不出现「重试」，避免误以为整页刷新就能恢复。
        val electricUnbound = electricBalance.status == TodaySourceStatus.Unbound
        val showerUnbound = showerArea.status == TodaySourceStatus.Unbound
        val electricEmpty = electricBalance.status == TodaySourceStatus.Empty
        val showerEmpty = showerArea.status == TodaySourceStatus.Empty
        val electricFailed = electricBalance.status == TodaySourceStatus.Failed
        val showerFailed = showerArea.status == TodaySourceStatus.Failed
        if (electricNote.isNotEmpty() || showerNote.isNotEmpty()) {
            // 说明独占一行、动作另起一行：2.0× 双未绑定两个「去绑定」并把说明挤没的回归。
            Column(Modifier.fillMaxWidth()) {
                Text(
                    text = listOfNotNull(
                        electricNote.takeIf { it.isNotEmpty() },
                        showerNote.takeIf { it.isNotEmpty() },
                    ).joinToString(" · "),
                    style = footnoteStyle(),
                    color = prismTextMuted(),
                    modifier = Modifier.fillMaxWidth(),
                )
                val bothUnbound = electricUnbound && showerUnbound
                val hasAction = electricUnbound || showerUnbound || electricEmpty || showerEmpty ||
                    electricFailed || showerFailed
                if (hasAction) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // 两个来源都未绑定时，按钮加平台前缀，避免并排两个「去绑定」指代不清。
                        if (electricUnbound) {
                            PrismTextButton(onClick = onOpenElectric) {
                                Text(if (bothUnbound) "电费去绑定" else "去绑定")
                            }
                        }
                        if (showerUnbound) {
                            PrismTextButton(onClick = onOpenShower) {
                                Text(if (bothUnbound) "洗浴去绑定" else "去绑定")
                            }
                        }
                        if (electricEmpty) {
                            PrismTextButton(onClick = onOpenElectric) { Text("查看电费") }
                        }
                        if (showerEmpty) {
                            PrismTextButton(onClick = onOpenShower) { Text("选择区域") }
                        }
                        if (electricFailed || showerFailed) {
                            PrismTextButton(onClick = onRetry) { Text("重试") }
                        }
                    }
                }
            }
        }
    }
}

/** 生活速览单格：顶行图标 + 标签、大数值、脚注说明；整格可点（加载中禁点）、带按压缩放。 */
@Composable
private fun TodayLifeCell(
    icon: ImageVector,
    label: String,
    value: String,
    subtitle: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberPrismHaptics()
    // 加载中禁点：没有点击目标时不挂按压与点击。
    val pressModifier = if (onClick != null) {
        Modifier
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
    } else {
        Modifier
    }
    Column(
        modifier
            // 整格合并为一个读屏节点（图标 → 标签 → 数值 → 说明），可点击时不拆成多段聚焦。
            .semantics(mergeDescendants = true) {}
            .then(pressModifier)
            .defaultMinSize(minHeight = 56.dp)
            .padding(horizontal = PrismSpace.RowHorizontal, vertical = 10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(PrismIconSize.Card),
            )
            Text(
                text = label,
                style = footnoteStyle(),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = value,
            style = metricSmallStyle(),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = footnoteStyle(),
            color = prismTextMuted(),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 待办预览条数：首屏只露最紧急的几条，其余点“展开全部”就地展开。 */
private const val TODO_PREVIEW_LIMIT = 3

/**
 * 今日待办：常驻一张卡。
 *
 * - 有项：优先展示最紧急的几条（学习通作业合并进下面的常驻入口，避免两个入口指向同一页）；
 * - 失败：保留旧结果并标注“部分来源未更新”，只有确定空且无错误才显示“暂无待办”；
 * - 学习通入口常驻：未绑定 / 未同步 / 失败都不隐藏，数量取缓存。
 */
@Composable
private fun TodayTodoSection(
    todos: TodoSnapshot,
    visibleTodos: List<TodoItem>,
    xxt: TodaySource<XxtHomeworkSnapshot>,
    now: Long,
    onOpenEvaluation: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenElectric: () -> Unit,
    onOpenHomework: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = rememberPrismMotion()
    var expanded by remember { mutableStateOf(false) }
    val homeworkTodo = remember(visibleTodos) {
        visibleTodos.firstOrNull { it.deepLink == Screen.Homework.route }
    }
    // 学习通作业待办合并进常驻入口：同一条信息不在卡里出现两次、点两次都跳同一个页面。
    val rows = remember(visibleTodos) {
        visibleTodos.filterNot { it.deepLink == Screen.Homework.route }
    }
    val shown = remember(rows, expanded) { if (expanded) rows else rows.take(TODO_PREVIEW_LIMIT) }
    val hiddenCount = rows.size - shown.size
    val canExpand = canExpandPreview(rows.size, TODO_PREVIEW_LIMIT)
    val errorText = remember(todos.errors) {
        todos.errors.joinToString("；") { it.message }.takeIf { it.isNotBlank() }
    }
    val todoFailureText = errorText?.let { reason ->
        listOfNotNull(
            "更新失败",
            reason,
            formatUpdatedAt(todos.updatedAt).takeIf { it.isNotBlank() },
        ).joinToString(" · ")
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(PrismSpace.SectionHeaderBottom)) {
        TodaySectionLabel("今日待办")
        PrismCard(
            // 空态不是集合：只有真有待办时才报「共 N 条」和行位置。
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(motion.defaultSpatial())
                .then(
                    if (shown.isEmpty()) {
                        Modifier
                    } else {
                        Modifier.semantics { collectionInfo = CollectionInfo(rowCount = shown.size, columnCount = 1) }
                    },
                ),
            containerColor = surfaceColorOf(SurfaceLevel.Card),
            contentPadding = PaddingValues(0.dp),
        ) {
            when {
                shown.isNotEmpty() -> {
                    shown.forEachIndexed { index, todo ->
                        TodayTodoRow(
                            todo = todo,
                            now = now,
                            onClick = when {
                                todo.type == "progress" -> onOpenProgress
                                todo.deepLink == Screen.Evaluation.route -> onOpenEvaluation
                                todo.deepLink == Screen.Exams.route -> onOpenExams
                                todo.deepLink == Screen.Electric.route -> onOpenElectric
                                else -> null
                            },
                            modifier = Modifier.semantics {
                                collectionItemInfo = CollectionItemInfo(index, 1, 0, 1)
                            },
                        )
                        RowDivider(horizontal = PrismSpace.RowHorizontal)
                    }
                    if (canExpand) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = PrismSpace.RowHorizontal),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Spacer(Modifier.weight(1f))
                            PrismTextButton(
                                onClick = { expanded = !expanded },
                                modifier = Modifier.semantics { stateDescription = expansionStateLabel(expanded) },
                            ) {
                                Text(if (expanded) PrismCopy.Collapse else "${PrismCopy.ExpandAll}（还有 $hiddenCount 项）")
                            }
                        }
                        RowDivider(horizontal = PrismSpace.RowHorizontal)
                    }
                }
                todos.loading -> {
                    PrismLoadingBlock(label = "正在加载待办…")
                    RowDivider(horizontal = PrismSpace.RowHorizontal)
                }
                todoFailureText != null -> {
                    // 加载失败 ≠ 没有待办：说明原因并就地重试。
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = PrismSpace.RowHorizontal, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = todoFailureText,
                            style = footnoteStyle(),
                            color = PrismStatus.warning(),
                            modifier = Modifier.weight(1f),
                        )
                        PrismTextButton(onClick = onRetry) { Text("重试") }
                    }
                    RowDivider(horizontal = PrismSpace.RowHorizontal)
                }
                else -> {
                    // 只有确实没有待办才是真空态：待办只剩学习通作业时它已经并进下面的
                    // 常驻入口，此时 rows 为空但绝对不能写“暂无待办”。
                    if (visibleTodos.isEmpty()) {
                        Text(
                            text = "暂无待办",
                            style = subheadlineStyle(),
                            color = prismTextMuted(),
                            modifier = Modifier.padding(PrismSpace.Card),
                        )
                        RowDivider(horizontal = PrismSpace.RowHorizontal)
                    }
                }
            }
            // 部分成功：内容照常展示，但标明不完整，避免误以为已经是最新结果。
            if (shown.isNotEmpty() && todoFailureText != null) {
                Text(
                    text = todoFailureText,
                    style = footnoteStyle(),
                    color = PrismStatus.warning(),
                    modifier = Modifier.padding(horizontal = PrismSpace.RowHorizontal, vertical = 8.dp),
                )
                RowDivider(horizontal = PrismSpace.RowHorizontal)
            }
            if (shown.isNotEmpty() && todos.loading) {
                Text(
                    text = "正在更新待办…",
                    style = footnoteStyle(),
                    color = prismTextMuted(),
                    modifier = Modifier.padding(horizontal = PrismSpace.RowHorizontal, vertical = 8.dp),
                )
                RowDivider(horizontal = PrismSpace.RowHorizontal)
            }
            TodayStudyTongRow(
                xxt = xxt,
                homeworkTodo = homeworkTodo,
                now = now,
                onClick = onOpenHomework,
            )
        }
    }
}

/** 常驻学习通入口：单一入口，显示缓存里的未读通知数与状态，复用 [onOpenHomework]。 */
@Composable
private fun TodayStudyTongRow(
    xxt: TodaySource<XxtHomeworkSnapshot>,
    homeworkTodo: TodoItem?,
    now: Long,
    onClick: () -> Unit,
) {
    val snapshot = xxt.data
    val unread = snapshot?.unreadNotices?.size ?: 0
    val pending = snapshot?.pendingCount ?: 0
    val subtitle = when {
        xxt.status == TodaySourceStatus.Unbound -> "未绑定学习通 · 登录后查看通知"
        xxt.status == TodaySourceStatus.Loading && !xxt.hasData -> "正在读取学习通通知…"
        xxt.status == TodaySourceStatus.Stale -> "正在更新通知 · ${formatUpdatedAt(xxt.updatedAt).ifBlank { "已有旧数据" }}"
        xxt.status == TodaySourceStatus.Failed -> listOfNotNull(
            "更新失败",
            xxt.error.ifBlank { "请稍后重试" },
            formatUpdatedAt(xxt.updatedAt).takeIf { it.isNotBlank() },
        ).joinToString(" · ")
        snapshot == null -> "通知尚未同步 · 点此查看"
        else -> buildString {
            append("未读通知 $unread")
            if (pending > 0) append(" · 作业 $pending 项待交")
            if (xxt.updatedAt > 0) append(" · ${formatUpdatedAt(xxt.updatedAt)}")
        }
    }
    PrismRow(
        title = homeworkTodo?.title ?: "学习通",
        subtitle = homeworkTodo?.let { "$subtitle · ${todoSubtitle(it, now)}" } ?: subtitle,
        leading = { IconBadge(Lucide.ClipboardList) },
        trailing = {
            Icon(
                Lucide.ChevronRight,
                contentDescription = null,
                tint = prismTextMuted(),
                modifier = Modifier.size(PrismIconSize.Chevron),
            )
        },
        onClick = onClick,
    )
}

/** 待办单行：图标徽章 + 标题/副标题 + 尾部箭头；没有可跳转目标时不可点、不显示箭头。
 *  行节奏与组件统一走 [PrismRow]（含焦点环、触觉与最小行高）。 */
@Composable
private fun TodayTodoRow(
    todo: TodoItem,
    now: Long,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val icon = when (todo.type) {
        "evaluation" -> Lucide.MessageSquareText
        "exam" -> Lucide.Calendar
        "progress" -> Lucide.School
        "lowElectric" -> Lucide.Zap
        "homework" -> Lucide.ClipboardList
        else -> Lucide.Calendar
    }
    PrismRow(
        title = todo.title,
        subtitle = todoSubtitle(todo, now).takeIf { it.isNotBlank() },
        leading = { IconBadge(icon) },
        trailing = if (onClick != null) {
            {
                Icon(
                    Lucide.ChevronRight,
                    contentDescription = null,
                    tint = prismTextMuted(),
                    modifier = Modifier.size(PrismIconSize.Chevron),
                )
            }
        } else {
            null
        },
        modifier = modifier,
        onClick = onClick,
    )
}

/**
 * 待办副标题：仓库只保留原始 [TodoItem.deadlineAt]，倒计时在渲染时按当前分钟重算，
 * 所以页面停留跨过截止时刻、缓存变化或日期变化时都会跟着更新。
 */
private fun todoSubtitle(todo: TodoItem, now: Long): String {
    val parts = mutableListOf<String>()
    if (todo.subtitle.isNotBlank()) parts += todo.subtitle
    if (todo.deadlineAt > 0) parts += XxtHomeworkRules.countdownText(todo.deadlineAt, now)
    return parts.joinToString(" · ")
}

// ---------------- 文案 / 分组辅助 ----------------

/** 兼容教务原串有/无「节」后缀；未知说明原样保留，不套上「第…节」假定为节次。 */
private val todaySectionRangeRegex = Regex("\\s*[-–至]\\s*")
private val todaySectionSeparatorRegex = Regex("\\s*[·,，、]\\s*")

private fun todaySectionsText(raw: String): String? {
    val text = raw.trim().takeIf { it.isNotBlank() } ?: return null
    val sections = text.removePrefix("第").removeSuffix("节").trim()
    if (sections.none(Char::isDigit)) return text
    val normalized = sections
        .replace(todaySectionRangeRegex, "–")
        .replace(todaySectionSeparatorRegex, "、")
    return "第 $normalized 节"
}

private fun todayWeekLabel(day: Int): String {
    val chars = listOf("一", "二", "三", "四", "五", "六", "日")
    return "周" + chars[(day - 1).coerceIn(0, 6)]
}

/** 页头副标题：星期在前、日期在后，两者都用统一时间格式。 */
private fun todaySubtitle(day: Int, now: Long): String =
    todayWeekLabel(day) + " · " + com.union.campus.core.TimeText.date(now)

/** 把今日课程按上课时间段分到上午（<12）/ 下午（12..<18）/ 晚上（>=18）。 */
private fun groupTodayCells(
    cells: List<CourseCell>,
    scheduleOf: Map<String, CourseScheduleInfo?>,
): List<Pair<String, List<CourseCell>>> {
    if (cells.isEmpty()) return emptyList()
    val buckets = List(3) { mutableListOf<CourseCell>() }
    cells.forEach { cell ->
        val startHour = scheduleOf[cell.id]?.start
            ?.substringBefore(":")?.toIntOrNull()
        val index = when {
            startHour != null -> when {
                startHour < 12 -> 0
                startHour < 18 -> 1
                else -> 2
            }
            // 取不到作息时间时用节次兜底：<=4 上午，<=8 下午，否则晚上。
            cell.startSection <= 4 -> 0
            cell.startSection <= 8 -> 1
            else -> 2
        }
        buckets[index].add(cell)
    }
    return listOf("上午课程", "下午课程", "晚上课程")
        .mapIndexed { i, label -> label to buckets[i] }
        .filter { it.second.isNotEmpty() }
}

// ---------------- 计算逻辑 ----------------

/**
 * 计算正在上的课与下一节课。
 *
 * 作息解析结果由调用方按 cell/config 缓存（[scheduleOf]），这里只做时间比较，
 * 不在每次 tick 里重新解析楼号与节次时间。
 */
private fun computeCurrentNext(
    cells: List<CourseCell>,
    scheduleOf: Map<String, CourseScheduleInfo?>,
    now: Long,
): Pair<CourseCell?, CourseCell?> {
    if (cells.isEmpty()) return null to null
    fun startOf(cell: CourseCell): Long? {
        val start = scheduleOf[cell.id]?.start ?: return null
        return SemesterCalc.timeToMillisToday(start, now)
    }
    fun endOf(cell: CourseCell): Long? {
        val end = scheduleOf[cell.id]?.end ?: return null
        return SemesterCalc.timeToMillisToday(end, now)
    }
    val current = cells.firstOrNull { c ->
        val s = startOf(c)
        val e = endOf(c)
        s != null && e != null && now >= s && now <= e
    }
    val next = cells.filter { c ->
        val s = startOf(c) ?: return@filter false
        s > now
    }.minByOrNull { it.startSection }
    return current to next
}

/** 下一个“状态会变”的时刻（这节课下课 / 下节课上课），让分钟时钟在边界上也能及时更新。 */
private fun nextClassBoundaryMs(
    currentInfo: CourseScheduleInfo?,
    nextInfo: CourseScheduleInfo?,
    now: Long,
): Long? = listOfNotNull(
    currentInfo?.end?.let { SemesterCalc.timeToMillisToday(it, now) },
    nextInfo?.start?.let { SemesterCalc.timeToMillisToday(it, now) },
).filter { it > now }.minOrNull()

/** 距下一节课开始的文案：分钟向下取整，超过一小时也照常显示分钟数。 */
private fun countdownText(info: CourseScheduleInfo?, now: Long): String? {
    val startMs = info?.start?.let { SemesterCalc.timeToMillisToday(it, now) } ?: return null
    val minutes = ((startMs - now) / 60_000L).toInt().coerceAtLeast(0)
    return if (minutes > 0) "距上课 $minutes 分钟" else "即将上课"
}

private fun currentRemainingText(info: CourseScheduleInfo?, now: Long): String? {
    val endMs = info?.end?.let { SemesterCalc.timeToMillisToday(it, now) } ?: return null
    val totalSec = ((endMs - now) / 1000).coerceAtLeast(0)
    val minutes = totalSec / 60
    return formatWidgetRemainingMinutes(minutes.toInt())
}

private fun classProgress(
    info: CourseScheduleInfo?,
    isCurrent: Boolean,
    now: Long,
): Float {
    val startMs = info?.start?.let { SemesterCalc.timeToMillisToday(it, now) } ?: return 0f
    val endMs = info?.end?.let { SemesterCalc.timeToMillisToday(it, now) } ?: return 0f
    if (endMs <= startMs) return 0f
    return if (isCurrent) {
        ((now - startMs).toFloat() / (endMs - startMs)).coerceIn(0f, 1f)
    } else {
        // 下一节课：把“最近一小时”作为倒计时轨道，超过一小时显示 0。
        val diff = (startMs - now).coerceAtLeast(0L)
        (1f - diff / 3_600_000f).coerceIn(0f, 1f)
    }
}
