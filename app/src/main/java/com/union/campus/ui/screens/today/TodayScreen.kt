package com.union.campus.ui.screens.today

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.union.campus.core.userFacingMessage
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.BuildingGroup
import com.union.campus.domain.CourseCell
import com.union.campus.domain.ElectricBalance
import com.union.campus.domain.ElectricLowState
import com.union.campus.domain.MorningSlot
import com.union.campus.domain.SemesterCalc
import com.union.campus.domain.ShowerArea
import com.union.campus.domain.TimetableData
import com.union.campus.domain.TimetableSchedule
import com.union.campus.domain.TimetableScheduleConfig
import com.union.campus.domain.TodoItem
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.common.pageWidth
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismAlpha
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismCorner
import com.union.campus.ui.prism.PrismIconButton
import com.union.campus.ui.prism.PrismMotion
import com.union.campus.ui.prism.PrismNoticeBanner
import com.union.campus.ui.prism.PrismNoticeTone
import com.union.campus.ui.prism.PrismPageHeader
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismSkeletonList
import com.union.campus.ui.prism.PrismStatus
import com.union.campus.ui.prism.bodyStyle
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.metricSmallStyle
import com.union.campus.ui.prism.prismCourseContainer
import com.union.campus.ui.prism.prismCourseOnContainer
import com.union.campus.ui.prism.prismPressScale
import com.union.campus.ui.prism.prismShape
import com.union.campus.ui.prism.prismTextMuted
import com.union.campus.ui.prism.rememberPrismHaptics
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.ui.prism.surfaceColorOf
import com.union.campus.ui.prism.withAlpha
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.screens.study.displayLocation
import com.union.campus.widget.UnionWidgetRefreshWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 今天页：今日课程概览、按上下午/晚上分组的课程、生活速览、待办。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    onOpenTimetable: () -> Unit,
    onOpenCourse: (CourseCell) -> Unit,
    onOpenEvaluation: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenElectric: () -> Unit,
    onOpenShower: () -> Unit,
    onOpenLife: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenHomework: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val entities = ServiceLocator.entities
    val jw = ServiceLocator.jwRepository
    val electric = ServiceLocator.electricRepository
    val shower = ServiceLocator.showerRepository
    val settings = ServiceLocator.settings
    val haptics = rememberPrismHaptics()
    val messenger = LocalPrismMessenger.current
    val motion = rememberPrismMotion()
    val context = LocalContext.current

    var timetable by remember { mutableStateOf<TimetableData?>(null) }
    var todos by remember { mutableStateOf<List<TodoItem>>(emptyList()) }
    var electricBalance by remember { mutableStateOf<ElectricBalance?>(null) }
    var showerArea by remember { mutableStateOf<ShowerArea?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var initialLoading by remember { mutableStateOf(true) }
    var nowTick by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        try {
            // currentSemesterDm 里也可能解密凭证/读设置，先在 IO 上取。
            val semesterDm = withContext(Dispatchers.IO) { jw.currentSemesterDm() }
            val cachedWeek = SemesterCalc.currentWeek(semesterDm, settings.firstWeekStart.first())
            // 首屏缓存是磁盘 IO：放 IO 线程读，主线程只接收结果。
            // 缓存命中仍然一帧出内容；命中不了才继续保持 initialLoading 骨架，
            // 不把网络骨架提前当最终态。凭证解密（isBound）同样在 IO 上做。
            withContext(Dispatchers.IO) {
                entities.read("jw.timetable.$semesterDm.w$cachedWeek", TimetableData.serializer())
            }?.let {
                timetable = it.data
            }
            val (jwReady, electricReady) = withContext(Dispatchers.IO) {
                jw.isBound() to electric.isBound()
            }
            // 课表 / 电费 / 洗浴三块并发拉取：首屏耗时取决于最慢的单个请求，而不是三者相加。
            // 每块各自 runCatching 独立降级，任一接口失败不影响其它区块。
            val results = coroutineScope {
                listOf(
                    async {
                        runCatching {
                            if (jwReady) timetable = jw.timetable(semesterDm, 0)
                        }
                    },
                    async {
                        runCatching {
                            if (!electricReady) return@runCatching
                            val rooms = electric.rooms()
                            rooms.firstOrNull()?.let { electricBalance = electric.balance(it.roomVerify) }
                        }
                    },
                    async {
                        runCatching {
                            val orgArea = settings.lastShowerOrgArea.first()
                            val areaId = settings.lastShowerAreaId.first()
                            if (orgArea.isNotBlank()) {
                                val list = shower.areasWithState(orgArea)
                                showerArea = list.firstOrNull { it.id == areaId } ?: list.firstOrNull()
                            }
                        }
                    },
                ).awaitAll()
            }
            // 首屏各块已独立降级：任一失败只提醒一次「部分数据未加载」，不把整页打成错误态。
            if (results.any { it.isFailure }) {
                messenger.warning("部分数据未加载，下拉重试")
            }
        } finally {
            initialLoading = false
            // 今天页拉完缓存（课表/电费/待办来源都可能变了），顺手让桌面小组件重建一次。
            // requestRefresh 内部去重合并；无已放置实例时是无害 no-op。
            UnionWidgetRefreshWorker.requestRefresh(context)
        }
    }

    fun refresh() {
        if (refreshing) return
        refreshing = true
        launchUi {
            var attempted = 0
            var succeeded = 0
            var failed = 0
            var firstError: Throwable? = null
            // attempted 只统计真正发起了请求的分支：未绑定的教务/电费、没有洗浴区域时都不算，
            // 这样「一个数据源都没刷新」才能和「全部失败」区分开。
            fun record(result: Result<*>) {
                attempted++
                val error = result.exceptionOrNull()
                if (error == null) {
                    succeeded++
                } else {
                    failed++
                    if (firstError == null) firstError = error
                }
            }
            try {
                val semesterDm = withContext(Dispatchers.IO) { jw.currentSemesterDm() }
                // 凭证解密是磁盘 IO：主线程只拿结果，不在刷新路径上碰磁盘。
                val (jwReady, electricReady) = withContext(Dispatchers.IO) {
                    jw.isBound() to electric.isBound()
                }
                if (jwReady) {
                    record(runCatching { timetable = jw.timetable(semesterDm, 0, forceRefresh = true) })
                }
                // 本地待办读取始终容错，不参与网络刷新成败统计。
                // 它要查多个落盘缓存，同样放 IO，不在主线程读文件。
                todos = runCatching {
                    withContext(Dispatchers.IO) { ServiceLocator.todoRepository.localTodos() }
                }.getOrDefault(emptyList())
                if (electricReady) record(runCatching {
                    electric.rooms(forceRefresh = true).firstOrNull()?.let {
                        electricBalance = electric.balance(it.roomVerify, forceRefresh = true)
                    }
                })
                val orgArea = runCatching { settings.lastShowerOrgArea.first() }.getOrDefault("")
                val areaId = runCatching { settings.lastShowerAreaId.first() }.getOrDefault("")
                if (orgArea.isNotBlank()) record(runCatching {
                    val list = shower.areasWithState(orgArea, forceRefresh = true)
                    showerArea = list.firstOrNull { it.id == areaId } ?: list.firstOrNull()
                })
                // 真实结果反馈：没有任何数据源被真正刷新 / 全成功 / 部分失败 / 全失败。
                when {
                    // 教务未绑定、电费未绑定、洗浴区域为空：一次请求都没发出去，不能说「已刷新」。
                    attempted == 0 -> messenger.info("请先绑定账号")
                    failed == 0 -> {
                        haptics.success()
                        messenger.success("已刷新")
                    }
                    succeeded > 0 -> {
                        haptics.warning()
                        messenger.warning("部分数据未更新")
                    }
                    else -> {
                        haptics.error()
                        messenger.error("刷新失败：${firstError?.userFacingMessage() ?: "请稍后重试"}")
                    }
                }
            } finally {
                refreshing = false
                initialLoading = false
                // 手动刷新落了缓存，小组件跟着重建（与首次加载同一套去重排期）。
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
    val remindEvaluation by settings.remindEvaluation.collectAsState(initial = true)
    val remindLowElectric by settings.remindLowElectric.collectAsState(initial = true)
    val scheduleConfig = remember(jLate, fallbackValue) {
        TimetableScheduleConfig(
            j1ToJ6Slot = if (jLate) MorningSlot.Late else MorningSlot.Early,
            fallbackGroup = if (fallbackValue == 2) BuildingGroup.S1ToS6AndJ7 else BuildingGroup.J1ToJ6,
        )
    }
    val today = SemesterCalc.dayOfWeek(nowTick)
    val todayCells = timetable?.days?.firstOrNull { it.day == today }?.cells.orEmpty()
    val (current, next) = remember(todayCells, scheduleConfig, nowTick) {
        computeCurrentNext(todayCells, scheduleConfig, nowTick)
    }
    val courseGroups = remember(todayCells, scheduleConfig) {
        groupTodayCells(todayCells, scheduleConfig)
    }
    // 平时 30s 刷新即可（与课表页一致），只有正在上课时才 1s 刷新，
    // 保证剩余分钟与进度条平滑准确，又不会在空闲时每秒全屏重组。
    val hasOngoingClass = current != null
    LaunchedEffect(hasOngoingClass) {
        while (true) {
            nowTick = System.currentTimeMillis()
            delay(if (hasOngoingClass) 1_000L else 30_000L)
        }
    }
    val classReminder = if (remindEnabled && remindClass) {
        next?.let { cell ->
            val start = TimetableSchedule.courseSchedule(cell, scheduleConfig)?.start
            val startMs = start?.let { SemesterCalc.timeToMillisToday(it, nowTick) }
            val minutes = startMs?.let { ((it - nowTick) / 60_000L).toInt() }
            if (minutes != null && minutes in 0..classLead) cell to minutes else null
        }
    } else {
        null
    }

    LaunchedEffect(remindEnabled, remindExam, remindEvaluation, remindLowElectric, lowElectricThreshold) {
        todos = runCatching {
            withContext(Dispatchers.IO) { ServiceLocator.todoRepository.localTodos() }
        }.getOrDefault(emptyList())
    }

    if (initialLoading) {
        Column(
            Modifier
                .pageWidth()
                .fillMaxSize()
                .padding(top = 8.dp),
        ) {
            PrismSkeletonList(
                modifier = Modifier.fillMaxWidth(),
                rows = 5,
            )
        }
        return
    }

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { refresh() },
        modifier = modifier.fillMaxSize(),
    ) {
        // 限宽只加在列表内容上；PullToRefreshBox 仍保持整屏，不用限宽容器包住刷新容器。
        LazyColumn(
            modifier = Modifier
                .pageWidth()
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                // 与生活、我的同一套滚动页头：大标题 + 一行说明 + 右侧 48dp 动作，
                // 刷新和提醒不再只藏在下拉手势里；页头随内容滚动，不另加折叠顶栏。
                PrismPageHeader(
                    title = "今天",
                    subtitle = todaySubtitle(today, nowTick),
                    actions = {
                        PrismRefreshButton(
                            refreshing = refreshing,
                            // 只给动作标签；「正在刷新」由按钮自己在忙碌时播报，避免读两遍。
                            contentDescription = "刷新",
                            onClick = { refresh() },
                        )
                        PrismIconButton(
                            icon = Icons.Rounded.Notifications,
                            contentDescription = "提醒设置",
                            onClick = onOpenReminders,
                        )
                    },
                    modifier = Modifier.animateItem(
                        fadeInSpec = motion.tween(PrismMotion.Quick),
                        placementSpec = motion.springSmooth(),
                        fadeOutSpec = motion.tween(PrismMotion.Fast),
                    ),
                )
            }
            classReminder?.let { (cell, minutes) ->
                item(key = "classReminder") {
                    PrismNoticeBanner(
                        title = if (minutes <= 0) "即将上课" else "距上课 $minutes 分钟",
                        message = listOfNotNull(
                            cell.name,
                            displayLocation(cell.location).takeIf { it.isNotBlank() },
                        ).joinToString(" · "),
                        tone = PrismNoticeTone.Info,
                        icon = Icons.Rounded.Notifications,
                        modifier = Modifier.animateItem(
                            fadeInSpec = motion.tween(PrismMotion.Quick),
                            placementSpec = motion.springSmooth(),
                            fadeOutSpec = motion.tween(PrismMotion.Fast),
                        ),
                        // 整卡可点已足够；去掉嵌套按钮，避免读屏出现两个指向同一动作的目标。
                        onClick = onOpenTimetable,
                    )
                }
            }
            item(key = "hero") {
                NextClassHero(
                    current = current,
                    next = next,
                    hasTimetable = timetable != null,
                    hasClassesToday = todayCells.isNotEmpty(),
                    config = scheduleConfig,
                    nowTick = nowTick,
                    onClick = onOpenTimetable,
                    modifier = Modifier.animateItem(
                        fadeInSpec = motion.tween(PrismMotion.Quick),
                        placementSpec = motion.springSmooth(),
                        fadeOutSpec = motion.tween(PrismMotion.Fast),
                    ),
                )
            }
            if (courseGroups.isNotEmpty()) item(key = "todayCourses") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(
                            fadeInSpec = motion.tween(PrismMotion.Quick),
                            placementSpec = motion.springSmooth(),
                            fadeOutSpec = motion.tween(PrismMotion.Fast),
                        ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    courseGroups.forEach { (label, cells) ->
                        TodayCourseGroup(
                            label = label,
                            cells = cells,
                            config = scheduleConfig,
                            current = current,
                            nowTick = nowTick,
                            onOpenCourse = onOpenCourse,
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
                    modifier = Modifier.animateItem(
                        fadeInSpec = motion.tween(PrismMotion.Quick),
                        placementSpec = motion.springSmooth(),
                        fadeOutSpec = motion.tween(PrismMotion.Fast),
                    ),
                )
            }

            // 待办常驻：没有待办时也保留一块柔和空态，「今天该做什么」不随时有时无。
            item(key = "todos") {
                TodayTodoSection(
                    todos = todos,
                    onOpenEvaluation = onOpenEvaluation,
                    onOpenExams = onOpenExams,
                    onOpenElectric = onOpenElectric,
                    onOpenHomework = onOpenHomework,
                    modifier = Modifier.animateItem(
                        fadeInSpec = motion.tween(PrismMotion.Quick),
                        placementSpec = motion.springSmooth(),
                        fadeOutSpec = motion.tween(PrismMotion.Fast),
                    ),
                )
            }
        }
    }
}

// ---------------- Hero 卡：上课态 / 无课态，两套固定高度 ----------------

/** 有课态固定高度（正在上课或还有下一节，内容容器高度，不随内容增减跳变）。 */
private val inClassHeight = 150.dp

/** 无课态固定高度。 */
private val idleHeight = 104.dp

@Composable
private fun NextClassHero(
    current: CourseCell?,
    next: CourseCell?,
    hasTimetable: Boolean,
    hasClassesToday: Boolean,
    config: TimetableScheduleConfig,
    nowTick: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasCourse = current != null || next != null
    val containerColor = if (current != null) prismCourseContainer(current.name) else surfaceColorOf(SurfaceLevel.Card)
    val onContainer = if (current != null) prismCourseOnContainer(current.name) else MaterialTheme.colorScheme.onSurface
    val railShape = prismShape(PrismCorner.Sm)

    PrismCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        containerColor = containerColor,
        corner = PrismCorner.Xxl,
        contentPadding = PaddingValues(20.dp),
    ) {
        // 两套固定高度：内容容器高度只由「正在上课 / 还有下一节」决定（inClassHeight / idleHeight），
        // 与内容多少无关；秒级刷新时高度恒定，不随秒数/文案增减跳变。
        Column(
            Modifier
                .fillMaxWidth()
                .height(if (hasCourse) inClassHeight else idleHeight),
            verticalArrangement = if (hasCourse) Arrangement.Top else Arrangement.Center,
        ) {
            if (current != null) {
                // 顶行：左「正在上课」｜右「距下课 X 分钟」
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "正在上课",
                        style = footnoteStyle(),
                        fontWeight = FontWeight.Bold,
                        color = onContainer,
                        maxLines = 1,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = currentRemainingText(current, config, nowTick) ?: "时间未知",
                        style = footnoteStyle().copy(fontFeatureSettings = "tnum"),
                        color = onContainer,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = current.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = onContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = listOfNotNull(
                    displayLocation(current.location).takeIf { it.isNotBlank() },
                    current.teacher.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (subtitle.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        style = subheadlineStyle(),
                        color = prismTextMuted(onContainer),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // weight 占满剩余空间，把进度条压到固定高度底部（内容再多也不改卡高）。
                Spacer(Modifier.weight(1f))
                val progress = classProgress(current, true, config, nowTick).coerceIn(0f, 1f)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(railShape)
                        .background(onContainer.withAlpha(PrismAlpha.Track)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .clip(railShape)
                            .background(onContainer),
                    )
                }
            } else if (next != null) {
                // 当前没有未结束的课，但今天还有下一节：Hero 直接展示下一节与倒计时。
                val nextInfo = TimetableSchedule.courseSchedule(next, config)
                // 顶行：左「下一节课程」｜右「距上课 X 分钟」
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "下一节",
                        style = footnoteStyle(),
                        fontWeight = FontWeight.Bold,
                        color = onContainer,
                        maxLines = 1,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = countdownText(next, config, nowTick) ?: "时间未知",
                        style = footnoteStyle().copy(fontFeatureSettings = "tnum"),
                        color = onContainer,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = next.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = onContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = listOfNotNull(
                    nextInfo?.let { "${it.start} - ${it.end}" },
                    displayLocation(next.location).takeIf { it.isNotBlank() },
                    next.teacher.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (subtitle.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        style = subheadlineStyle(),
                        color = prismTextMuted(onContainer),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                // 与上课态一致：weight 把倒计时进度条压到固定高度底部。
                Spacer(Modifier.weight(1f))
                val progress = classProgress(next, false, config, nowTick).coerceIn(0f, 1f)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(railShape)
                        .background(onContainer.withAlpha(PrismAlpha.Track)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .clip(railShape)
                            .background(onContainer),
                    )
                }
            } else {
                // 只有确实没有下一节课时才落到空态。
                val title = when {
                    hasClassesToday -> "今日课程已结束"
                    !hasTimetable -> "课表未同步"
                    else -> "今天没有课"
                }
                val subtitle = if (!hasTimetable) "查看本周课表" else null
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = onContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Spacer(Modifier.height(6.dp))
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

// ---------------- 今日课程：按上午 / 下午 / 晚上分组 ----------------

@Composable
private fun TodayCourseGroup(
    label: String,
    cells: List<CourseCell>,
    config: TimetableScheduleConfig,
    current: CourseCell?,
    nowTick: Long,
    onOpenCourse: (CourseCell) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        // 左对齐小胶囊做组标题，只占左侧、不拉满（与生活/待办共用同一组件）。
        TodaySectionLabel(label)
        Spacer(Modifier.height(8.dp))
        PrismCard(
            // 分组本身是集合节点：读屏进入时先报「共 N 门课」，每行再报行位置。
            modifier = Modifier
                .fillMaxWidth()
                .semantics { collectionInfo = CollectionInfo(rowCount = cells.size, columnCount = 1) },
            containerColor = surfaceColorOf(SurfaceLevel.Card),
            contentPadding = PaddingValues(0.dp),
        ) {
            cells.forEachIndexed { index, cell ->
                TodayCourseRow(
                    cell = cell,
                    config = config,
                    isCurrent = current?.id == cell.id,
                    nowTick = nowTick,
                    onClick = { onOpenCourse(cell) },
                    modifier = Modifier.semantics {
                        collectionItemInfo = CollectionItemInfo(index, 1, 0, 1)
                    },
                )
                if (index < cells.lastIndex) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayCourseRow(
    cell: CourseCell,
    config: TimetableScheduleConfig,
    isCurrent: Boolean,
    nowTick: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val info = TimetableSchedule.courseSchedule(cell, config)
    val startMs = info?.start?.let { SemesterCalc.timeToMillisToday(it, nowTick) }
    val endMs = info?.end?.let { SemesterCalc.timeToMillisToday(it, nowTick) }
    val statusText = when {
        isCurrent -> "正在上课"
        endMs != null && endMs < nowTick -> "已结束"
        startMs != null && startMs > nowTick -> "未开始"
        else -> ""
    }
    val statusColor = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    val detail = listOfNotNull(
        cell.sections.takeIf { it.isNotBlank() }?.let { "第$it" },
        displayLocation(cell.location).takeIf { it.isNotBlank() },
        cell.teacher.takeIf { it.isNotBlank() },
    ).joinToString(" · ")
    val timeText = info?.let { "${it.start} - ${it.end}" }.orEmpty()
    val interaction = remember { MutableInteractionSource() }

    Column(
        modifier
            .fillMaxWidth()
            .prismPressScale(interaction)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = cell.name,
                style = bodyStyle(),
                fontWeight = FontWeight(600),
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = detail,
                    style = footnoteStyle(),
                    color = prismTextMuted(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (statusText.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = statusText,
                        style = footnoteStyle(),
                        fontWeight = FontWeight(600),
                        color = statusColor,
                        maxLines = 1,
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
    Box(
        modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = footnoteStyle(),
            fontWeight = FontWeight(600),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            // 小胶囊标题就是这一段的标题：读屏按标题跳「上午课程 / 生活速览 / 今日待办」。
            modifier = Modifier.semantics { heading() },
        )
    }
}

/** 生活速览：一张卡里左右两格（电费 / 洗浴），中间一条 1dp 竖分隔线。 */
@Composable
private fun TodayLifeSection(
    electricBalance: ElectricBalance?,
    lowElectricThreshold: Int,
    showerArea: ShowerArea?,
    onOpenElectric: () -> Unit,
    onOpenShower: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val low = ElectricLowState.isLow(electricBalance, lowElectricThreshold)
    // 卡片保持中性底，所以低电量强调色用「中性底上可读」的 warning() 前景色，
    // 而不是只适合配 warningContainer 底色的 onWarningContainer()。
    val warn = PrismStatus.warning()
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    icon = Icons.Rounded.Bolt,
                    label = if (low) "电费 · 余量偏低" else "电费",
                    accent = if (low) warn else MaterialTheme.colorScheme.onSurfaceVariant,
                    value = electricBalance?.let { "${it.kwh} 度" } ?: "—",
                    valueColor = if (low) warn else MaterialTheme.colorScheme.onSurface,
                    subtitle = electricBalance?.let {
                        if (it.todayUse.isBlank()) "今日用量未知" else "今日 ${it.todayUse} 度"
                    } ?: "查看余额与用量",
                    onClick = onOpenElectric,
                )
                Box(
                    Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                )
                TodayLifeCell(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics { collectionItemInfo = CollectionItemInfo(0, 1, 1, 1) },
                    icon = Icons.Rounded.WaterDrop,
                    label = "洗浴",
                    accent = MaterialTheme.colorScheme.onSurfaceVariant,
                    value = showerArea?.let { "${it.idleNum} / ${it.totalNum}" } ?: "—",
                    subtitle = showerArea?.let {
                        if (it.queueNum > 0) "空闲 · 排队 ${it.queueNum} 人" else "空闲"
                    } ?: "查看空闲设备与排队",
                    onClick = onOpenShower,
                )
            }
        }
    }
}

/** 生活速览单格：顶行图标 + 标签、大数值、脚注说明；整格可点、带按压缩放。 */
@Composable
private fun TodayLifeCell(
    icon: ImageVector,
    label: String,
    value: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier
            .prismPressScale(interaction)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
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
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = footnoteStyle(),
            color = prismTextMuted(),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 今日待办：常驻一张卡；空态柔和一行，有待办则逐条行 + 细分隔线。 */
@Composable
private fun TodayTodoSection(
    todos: List<TodoItem>,
    onOpenEvaluation: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenElectric: () -> Unit,
    onOpenHomework: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TodaySectionLabel(if (todos.isEmpty()) "今日待办" else "今日待办 · ${todos.size}")
        PrismCard(
            // 空态不是集合：只有真有待办时才报「共 N 条」和行位置。
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (todos.isEmpty()) {
                        Modifier
                    } else {
                        Modifier.semantics { collectionInfo = CollectionInfo(rowCount = todos.size, columnCount = 1) }
                    },
                ),
            containerColor = surfaceColorOf(SurfaceLevel.Card),
            contentPadding = PaddingValues(0.dp),
        ) {
            if (todos.isEmpty()) {
                Text(
                    text = "暂无待办",
                    style = footnoteStyle(),
                    color = prismTextMuted(),
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                todos.forEachIndexed { index, todo ->
                    TodayTodoRow(
                        todo = todo,
                        onClick = when (todo.deepLink) {
                            "evaluation" -> onOpenEvaluation
                            "exams" -> onOpenExams
                            "electric" -> onOpenElectric
                            "homework" -> onOpenHomework
                            else -> null
                        },
                        modifier = Modifier.semantics {
                            collectionItemInfo = CollectionItemInfo(index, 1, 0, 1)
                        },
                    )
                    if (index < todos.lastIndex) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .height(1.dp)
                                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                        )
                    }
                }
            }
        }
    }
}

/** 待办单行：图标徽章 + 标题/副标题 + 尾部箭头；没有可跳转目标时不可点、不显示箭头。 */
@Composable
private fun TodayTodoRow(
    todo: TodoItem,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val icon = when (todo.type) {
        "evaluation" -> Icons.Rounded.RateReview
        "exam" -> Icons.Rounded.Event
        "lowElectric" -> Icons.Rounded.Bolt
        "homework" -> Icons.AutoMirrored.Rounded.Assignment
        else -> Icons.Rounded.Event
    }
    val interaction = remember { MutableInteractionSource() }
    val pressModifier = if (onClick != null) {
        Modifier
            .prismPressScale(interaction)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick,
            )
    } else {
        Modifier
    }
    Row(
        modifier
            .fillMaxWidth()
            .then(pressModifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = todo.title,
                style = bodyStyle(),
                fontWeight = FontWeight(600),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (todo.subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = todo.subtitle,
                    style = footnoteStyle(),
                    color = prismTextMuted(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onClick != null) {
            Spacer(Modifier.width(8.dp))
            Icon(
                Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = prismTextMuted(),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

// ---------------- 文案 / 分组辅助 ----------------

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
    config: TimetableScheduleConfig,
): List<Pair<String, List<CourseCell>>> {
    if (cells.isEmpty()) return emptyList()
    val buckets = List(3) { mutableListOf<CourseCell>() }
    cells.forEach { cell ->
        val startHour = TimetableSchedule.courseSchedule(cell, config)?.start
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

// ---------------- 计算逻辑（保持不变） ----------------

/** 计算正在上的课与下一节课；每门课按地点楼号自动选择作息。 */
private fun computeCurrentNext(
    cells: List<CourseCell>,
    config: TimetableScheduleConfig,
    now: Long,
): Pair<CourseCell?, CourseCell?> {
    if (cells.isEmpty()) return null to null
    fun startOf(cell: CourseCell): Long? {
        val start = TimetableSchedule.courseSchedule(cell, config)?.start ?: return null
        return SemesterCalc.timeToMillisToday(start, now)
    }
    fun endOf(cell: CourseCell): Long? {
        val end = TimetableSchedule.courseSchedule(cell, config)?.end ?: return null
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

/** 距下一节课开始的文案：分钟向下取整，超过一小时也照常显示分钟数。 */
private fun countdownText(
    cell: CourseCell,
    config: TimetableScheduleConfig,
    now: Long,
): String? {
    val start = TimetableSchedule.courseSchedule(cell, config)?.start ?: return null
    val startMs = SemesterCalc.timeToMillisToday(start, now) ?: return null
    val minutes = ((startMs - now) / 60_000L).toInt().coerceAtLeast(0)
    return if (minutes > 0) "距上课 $minutes 分钟" else "即将上课"
}

private fun currentRemainingText(
    cell: CourseCell,
    config: TimetableScheduleConfig,
    now: Long,
): String? {
    val end = TimetableSchedule.courseSchedule(cell, config)?.end ?: return null
    val endMs = SemesterCalc.timeToMillisToday(end, now) ?: return null
    val totalSec = ((endMs - now) / 1000).coerceAtLeast(0)
    val minutes = totalSec / 60
    return if (minutes > 0) "距下课 %d 分钟".format(minutes) else "距下课不足 1 分钟"
}

private fun classProgress(
    cell: CourseCell,
    isCurrent: Boolean,
    config: TimetableScheduleConfig,
    now: Long,
): Float {
    val info = TimetableSchedule.courseSchedule(cell, config) ?: return 0.2f
    val startMs = SemesterCalc.timeToMillisToday(info.start, now) ?: return 0.2f
    val endMs = SemesterCalc.timeToMillisToday(info.end, now) ?: return 0.2f
    return if (isCurrent) {
        if (endMs <= startMs) 0.2f else ((now - startMs).toFloat() / (endMs - startMs)).coerceIn(0f, 1f)
    } else {
        // 下一节课：把“最近一小时”作为倒计时轨道，超过一小时显示 0。
        val diff = (startMs - now).coerceAtLeast(0L)
        (1f - diff / 3_600_000f).coerceIn(0f, 1f)
    }
}
