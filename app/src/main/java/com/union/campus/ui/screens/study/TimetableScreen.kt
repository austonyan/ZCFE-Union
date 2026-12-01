package com.union.campus.ui.screens.study

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.union.campus.core.TimeText
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.BuildingGroup
import com.union.campus.domain.CourseCell
import com.union.campus.domain.MorningSlot
import com.union.campus.domain.Semester
import com.union.campus.domain.SemesterCalc
import com.union.campus.domain.TimetableData
import com.union.campus.domain.TimetableSchedule
import com.union.campus.domain.TimetableScheduleConfig
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.common.pageWidth
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismAlpha
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismIconButton
import com.union.campus.ui.prism.PrismLoadingBlock
import com.union.campus.ui.prism.PrismMotion
import com.union.campus.ui.prism.PrismPageHeader
import com.union.campus.ui.prism.PrismShape
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.DragFlickProjection
import com.union.campus.ui.prism.caption1Style
import com.union.campus.ui.prism.buttonLabelStyle
import com.union.campus.ui.prism.caption2Style
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.prismCoursePalette
import com.union.campus.ui.prism.prismTextFaint
import com.union.campus.ui.prism.prismTextMuted
import com.union.campus.ui.prism.rememberFollowDrag
import com.union.campus.ui.prism.rememberPrismHaptics
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.withAlpha
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import kotlin.math.abs

/** 课表：页头、周次切换、网格课表；作息在右上角设置，空教室入口留在生活与教务页。 */
@Suppress("UnusedContentLambdaTargetStateParameter")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimetableScreen(
    onOpenCourse: (CourseCell) -> Unit,
    onOpenTimetableSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val jw = ServiceLocator.jwRepository
    val entities = ServiceLocator.entities
    val settings = ServiceLocator.settings
    val haptics = rememberPrismHaptics()
    val motion = rememberPrismMotion()

    var semesters by remember { mutableStateOf<List<Semester>>(emptyList()) }
    // 学期/周次用 rememberSaveable：进入课程详情再返回时，恢复用户翻到的那一周。
    var semesterDm by rememberSaveable { mutableStateOf("") }
    var week by rememberSaveable { mutableIntStateOf(1) }
    var maxWeek by rememberSaveable { mutableIntStateOf(25) }
    var timetable by remember { mutableStateOf<TimetableData?>(null) }
    
    var weekDirection by remember { mutableIntStateOf(0) }
    var currentWeek by remember { mutableIntStateOf(1) }
    var nowTick by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val jLate by settings.timetableJLate.collectAsState(initial = true)
    val fallbackValue by settings.timetableFallbackGroup.collectAsState(initial = 1)
    val scheduleConfig = TimetableScheduleConfig(
        j1ToJ6Slot = if (jLate) MorningSlot.Late else MorningSlot.Early,
        fallbackGroup = if (fallbackValue == 2) BuildingGroup.S1ToS6AndJ7 else BuildingGroup.J1ToJ6,
    )

    /**
     * 加载学期课表。keepWeek = true 用于从课程详情返回：沿用 rememberSaveable 里的周次，
     * 不把 week 重置成教务返回的当前周；换学期/首次加载仍以 data.week 为准。
     */
    suspend fun loadSemester(dm: String, force: Boolean = false, keepWeek: Boolean = false) {
        if (dm.isBlank()) return
        currentWeek = SemesterCalc.currentWeek(dm, settings.firstWeekStart.first())
        if (!force && dm == semesterDm && timetable != null) return
        semesterDm = dm
        weekDirection = 0
        val requestWeek = if (keepWeek) week else 0
        val data = if (jw.isBound()) {
            runCatching { jw.timetable(dm, requestWeek) }.getOrNull()
        } else {
            null
        }
        if (data != null) {
            timetable = data
            if (!keepWeek) week = data.week
            maxWeek = data.maxWeek
        } else if (!keepWeek) {
            week = currentWeek
            entities.read("jw.timetable.$dm.w$week", TimetableData.serializer())?.let { timetable = it.data }
        }
    }

    LaunchedEffect(Unit) {
        if (jw.isBound()) {
            semesters = runCatching { jw.semesterList() }.getOrDefault(emptyList())
        }
        if (semesterDm.isBlank()) {
            // 首次进入：学期以设置为准。
            val saved = settings.timetableSemesterDm.first()
            loadSemester(saved.ifBlank { jw.currentSemesterDm() }, force = true)
        } else {
            // 从课程详情返回：先用缓存恢复用户翻到的那一周，缓存命中就不再走网络。
            if (timetable == null) {
                entities.read("jw.timetable.$semesterDm.w$week", TimetableData.serializer())?.let {
                    timetable = it.data
                    maxWeek = it.data.maxWeek
                }
            }
            loadSemester(semesterDm, keepWeek = true)
        }
        // 学期选择在「课程表设置」里完成；设置保存后这里立刻跟着换学期（周次归到 data.week）。
        settings.timetableSemesterDm.collect { next ->
            val target = next.ifBlank { jw.currentSemesterDm() }
            if (target.isNotBlank() && target != semesterDm) loadSemester(target)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            nowTick = System.currentTimeMillis()
            kotlinx.coroutines.delay(30_000L)
        }
    }

    fun changeWeek(delta: Int) {
        val newWeek = (week + delta).coerceIn(1, maxWeek)
        if (newWeek == week) return
        weekDirection = delta
        haptics.select()
        week = newWeek
        entities.read("jw.timetable.$semesterDm.w$newWeek", TimetableData.serializer())?.let { timetable = it.data }
        if (jw.isBound()) {
            launchUi { runCatching { timetable = jw.timetable(semesterDm, newWeek, forceRefresh = true) } }
        }
    }

    // 周末不设开关：哪边有课就显示到哪一列，周六没课时不硬留一个空列。
    fun hasCourses(day: Int): Boolean = timetable?.days
        ?.firstOrNull { it.day == day }
        ?.cells
        ?.any { it.startSection <= TimetableSchedule.MAX_SECTION && it.endSection >= 1 }
        ?: false
    val dayCount = when {
        hasCourses(7) -> 7
        hasCourses(6) -> 6
        else -> 5
    }
    val semesterLabel = timetable?.semesterName?.takeIf { it.isNotBlank() }
        ?: semesters.firstOrNull { it.dm == semesterDm }?.name
        ?: semesterDm
    val weekStartDate = runCatching { LocalDate.parse(timetable?.weekStart.orEmpty()) }.getOrNull()
    val weekRange = weekStartDate?.let {
        "${TimeText.monthDay(it)} - ${TimeText.monthDay(it.plusDays(4))}"
    }.orEmpty()

    fun goThisWeek() {
        weekDirection = 0
        haptics.select()
        launchUi {
            runCatching { jw.timetable(semesterDm, 0, forceRefresh = true) }
                .getOrNull()?.let { data ->
                    timetable = data
                    week = data.week
                    maxWeek = data.maxWeek
                }
        }
    }

    Column(
        modifier
            .pageWidth()
            .fillMaxSize()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PrismPageHeader(
            title = "课程表",
            // 第一行学期，第二行日期：学期名长，放上面读起来更稳。
            subtitle = listOfNotNull(
                semesterLabel.takeIf { it.isNotBlank() },
                weekRange.takeIf { it.isNotBlank() },
            ).joinToString("\n"),
            actions = {
                PrismIconButton(
                    icon = Icons.Outlined.Settings,
                    contentDescription = "课程表设置",
                    onClick = onOpenTimetableSettings,
                )
            },
        )

        WeekSwitcher(
            week = week,
            maxWeek = maxWeek,
            currentWeek = currentWeek,
            onPrevious = { changeWeek(-1) },
            onNext = { changeWeek(1) },
            onThisWeek = { goThisWeek() },
        )

        // 左右拖动切周：复用 NumberWheel 的「跟手拖动 + 松手吸附」逻辑（见 PrismDragSnap）。
        // 拖动时整块课表跟手横向平移；松手按位移/甩速预判翻到相邻周，否则弹簧回位到 0。
        // 竖向滚动仍归课表自己：横向 draggable 只认横向手势，越过 slop 才接管。
        val density = LocalDensity.current
        val flingDistance = with(density) { 56.dp.toPx() }
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            val widthPx = with(density) { maxWidth.toPx() }
            // 拖动位移收在 ±半屏内：既能跟手看清方向，又不会把大块空白拖进视野。
            val weekOffset = remember { Animatable(0f) }
            val weekDrag = rememberFollowDrag(
                offset = weekOffset,
                axis = Orientation.Horizontal,
                bounds = -widthPx * 0.5f..widthPx * 0.5f,
                dragSign = 1f,
            ) { velocity ->
                // 按甩动速度预判落点：向左甩 → 下一周，向右甩 → 上一周，否则回位。
                val projected = weekOffset.value + velocity * DragFlickProjection
                val advance = if (abs(projected) > flingDistance) {
                    if (projected < 0f) 1 else -1
                } else {
                    0
                }
                if (advance != 0 && (week + advance) in 1..maxWeek) changeWeek(advance)
                weekOffset.animateTo(
                    0f,
                    spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationX = weekOffset.value }
                    .then(weekDrag),
            ) {
                if (!jw.isBound() && timetable == null) {
                    NullStatus(
                        icon = Icons.Rounded.MenuBook,
                        title = "登录后查看课表",
                        subtitle = "请在「我的 → 凭证中心」登录教务以同步课表",
                    )
                } else {
                    AnimatedContent(
                        targetState = week,
                        modifier = Modifier.fillMaxSize(),
                        transitionSpec = {
                            if (weekDirection == 0) {
                                fadeIn(motion.tween(PrismMotion.Quick)) togetherWith
                                    fadeOut(motion.tween(PrismMotion.Fast))
                            } else {
                                val direction = if (weekDirection > 0) 1 else -1
                                (slideInHorizontally(motion.tween(PrismMotion.Emphasized)) { it / 6 * direction } +
                                    fadeIn(motion.tween(PrismMotion.Quick))) togetherWith
                                    (slideOutHorizontally(motion.tween(PrismMotion.Emphasized)) { -it / 6 * direction } +
                                        fadeOut(motion.tween(PrismMotion.Fast)))
                            }
                        },
                        label = "timetable-week",
                    ) { _ ->
                        TimetableGrid(
                            timetable = timetable,
                            dayCount = dayCount,
                            config = scheduleConfig,
                            nowTick = nowTick,
                            isCurrentWeek = week == currentWeek,
                            onOpenCourse = onOpenCourse,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}

/** 周切换：方向按钮围绕周次，本周状态和返回动作占用同一位置。 */
@Composable
internal fun WeekSwitcher(
    week: Int,
    maxWeek: Int,
    currentWeek: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onThisWeek: () -> Unit,
) {
    val density = LocalDensity.current
    val pill = remember(density.density) { PrismShape(64f * density.density) }
    val labelWidth = rememberTextMeasurer().measure("返回本周", style = buttonLabelStyle(), maxLines = 1, softWrap = false).size.width
    val returnWidth = maxOf(88.dp, with(density) { labelWidth.toDp() } + 26.dp)
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            modifier = Modifier.weight(1f),
            shape = pill,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                PrismIconButton(
                    icon = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                    contentDescription = "上一周",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = onPrevious,
                    enabled = week > 1,
                )
                Column(
                    Modifier.weight(1f).padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "第 $week 周",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                    Text(
                        text = "共 $maxWeek 周",
                        style = caption2Style(),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                    )
                }
                PrismIconButton(
                    icon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = "下一周",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = onNext,
                    enabled = week < maxWeek,
                )
            }
        }
        Box(Modifier.width(returnWidth), contentAlignment = Alignment.Center) {
            if (week == currentWeek) {
                Text(
                    "本周",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                PrismTextButton(onClick = onThisWeek) {
                    Text("返回本周", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun TimetableGrid(
    timetable: TimetableData?,
    dayCount: Int,
    config: TimetableScheduleConfig,
    nowTick: Long,
    isCurrentWeek: Boolean,
    onOpenCourse: (CourseCell) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (timetable == null) {
        Box(modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
            PrismLoadingBlock(label = "课表加载中")
        }
        return
    }

    val density = LocalDensity.current
    val fontScale = density.fontScale.coerceIn(0.8f, 1.4f)
    // 6/7 列时每列只剩约 44dp，字号和留白都要跟着收，否则课名只能看到两三个字。
    val isCompact = dayCount > 5
    val dayShape = remember(density.density) { PrismShape(8f * density.density) }
    val blockShape = remember(density.density) { PrismShape(10f * density.density) }
    val tagShape = remember(density.density) { PrismShape(4f * density.density) }
    // 课表是固定网格：字号按 dp 锁死（除以系统 fontScale），不跟着系统字号一起放大，
    // 否则 1.25/1.4 倍字号下格子只能容下三四个字，永远和参考图对不齐。
    fun fixedSp(dp: Float): TextUnit = (dp / fontScale).sp
    val timeStyle = caption2Style().copy(
        fontSize = fixedSp(if (isCompact) 9f else 9.5f),
        lineHeight = fixedSp(if (isCompact) 10f else 10.5f),
        letterSpacing = 0.sp,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )
    val sectionStyle = footnoteStyle().copy(
        fontSize = fixedSp(12f),
        lineHeight = fixedSp(14f),
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )
    val headerStyle = footnoteStyle().copy(
        fontSize = fixedSp(if (isCompact) 11.5f else 13f),
        lineHeight = fixedSp(if (isCompact) 14f else 16f),
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )

    // 课名 12.5dp、地点/教师 10dp，与参考图一致；7 列时各降 1dp。
    val nameLineDp = if (isCompact) 12.5f else 13.5f
    val metaLineDp = if (isCompact) 10f else 11f
    val cellNameStyle = caption1Style().copy(
        fontSize = fixedSp(if (isCompact) 11.5f else 12.5f),
        lineHeight = fixedSp(nameLineDp),
        letterSpacing = 0.sp,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )
    val cellMetaStyle = caption2Style().copy(
        fontSize = fixedSp(if (isCompact) 9f else 10f),
        lineHeight = fixedSp(metaLineDp),
        letterSpacing = 0.sp,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
    )

    // 只有显示本周时才有「今天」；翻到其他周不沿用今天的列高亮。
    val today = if (isCurrentWeek) SemesterCalc.dayOfWeek(nowTick) else 0
    val weekStart = runCatching { LocalDate.parse(timetable.weekStart) }.getOrNull()
    val nowMinutes = minutesOfDay(nowTick)
    val maxSection = TimetableSchedule.MAX_SECTION

    BoxWithConstraints(modifier.fillMaxSize()) {
        val displayedDays = timetable.days.filter { it.day in 1..dayCount }
        val allCells = displayedDays.flatMap { it.cells }
            .filter { it.startSection <= maxSection && it.endSection >= 1 }
        val hasEvening = allCells.any { it.endSection >= TimetableSchedule.EVENING_START_SECTION }
        val visibleEnd = if (hasEvening) maxSection else TimetableSchedule.DINNER_AFTER_SECTION
        // 第 3、4 节 J 组和 S 组差 20 分钟。时间栏只显示一套：看这一节本周实际有课的楼栋，
        // 两种楼都出现时取占多数的那套，这一节没课就用设置里的默认组。
        fun groupForSection(section: Int): BuildingGroup {
            val counts = displayedDays.asSequence()
                .flatMap { it.cells.asSequence() }
                .filter { it.startSection == section }
                .mapNotNull { TimetableSchedule.buildingGroupOf(it.location) }
                .groupingBy { it }
                .eachCount()
            return counts.maxByOrNull { it.value }?.key ?: config.fallbackGroup
        }
        val times = (1..visibleEnd).associateWith { section ->
            TimetableSchedule.sectionTimes(config.slotFor(groupForSection(section)))
                .first { it.section == section }
        }

        val breakHeight = 18.dp * fontScale
        val headerHeight = 40.dp * fontScale
        val gridPadding = 4.dp
        val timeWidth = if (isCompact) 33.dp else 38.dp
        val breakCount = (if (visibleEnd > TimetableSchedule.LUNCH_AFTER_SECTION) 1 else 0) +
            (if (visibleEnd > TimetableSchedule.DINNER_AFTER_SECTION) 1 else 0)
        val rowsRoom = maxHeight - gridPadding * 2 - headerHeight - 4.dp - breakHeight * breakCount
        // 8 节以内按可用高度均分；有 9、10 节或大字号时保底行高，卡片内部滚动。
        val minRowHeight = 42.dp * fontScale
        val rowHeight = (rowsRoom / visibleEnd).coerceIn(minRowHeight, 56.dp * fontScale)

        fun isBreakAfter(section: Int): Boolean =
            section == TimetableSchedule.LUNCH_AFTER_SECTION ||
                section == TimetableSchedule.DINNER_AFTER_SECTION

        fun sectionTop(section: Int): Dp {
            var y = 0.dp
            for (i in 1 until section) {
                y += rowHeight
                if (isBreakAfter(i)) y += breakHeight
            }
            return y
        }

        fun blockHeight(start: Int, end: Int): Dp {
            var h = 0.dp
            for (i in start..end) {
                h += rowHeight
                if (i < end && isBreakAfter(i)) h += breakHeight
            }
            return maxOf(h - 2.dp, 1.dp)
        }

        val totalHeight = sectionTop(visibleEnd) + rowHeight
        var nowY: Dp? = null
        if (isCurrentWeek) {
            for (section in 1..visibleEnd) {
                val time = times[section] ?: continue
                val start = parseMinutesOfDay(time.start) ?: continue
                val end = parseMinutesOfDay(time.end) ?: continue
                if (nowMinutes in start..end) {
                    val fraction = (nowMinutes - start).toFloat() / (end - start).coerceAtLeast(1)
                    nowY = sectionTop(section) + rowHeight * fraction
                    break
                }
                if (nowMinutes < start) {
                    nowY = sectionTop(section)
                    break
                }
            }
        }

        PrismCard(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                horizontal = if (isCompact) 3.dp else 4.dp,
                vertical = gridPadding,
            ),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
            Row(Modifier.fillMaxWidth()) {
                Spacer(Modifier.width(timeWidth))
                (1..dayCount).forEach { day ->
                    val isToday = day == today
                    Column(
                        Modifier
                            .weight(1f)
                            .padding(horizontal = if (isCompact) 1.dp else 2.dp)
                            .clip(dayShape)
                            .background(
                                if (isToday) MaterialTheme.colorScheme.primaryContainer.withAlpha(PrismAlpha.ContainerTint)
                                else Color.Transparent,
                            )
                            .padding(vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            dayName(day),
                            style = headerStyle,
                            fontWeight = if (isToday) FontWeight(700) else FontWeight(500),
                            color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val date = weekStart?.plusDays((day - 1).toLong())
                        if (date != null) {
                            Text(
                                TimeText.monthDay(date),
                                style = headerStyle,
                                color = if (isToday) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))

            Box(Modifier.fillMaxWidth().height(totalHeight)) {
                Row(Modifier.fillMaxSize()) {
                    Box(Modifier.width(timeWidth).fillMaxHeight()) {
                        for (section in 1..visibleEnd) {
                            Column(
                                Modifier
                                    .offset(y = sectionTop(section))
                                    .height(rowHeight)
                                    .fillMaxWidth()
                                    .padding(horizontal = 1.dp)
                                    .clearAndSetSemantics { },
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    "$section",
                                    style = sectionStyle,
                                    fontWeight = FontWeight(700),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                                times[section]?.let { time ->
                                    Text(
                                        time.start,
                                        style = timeStyle,
                                        color = prismTextMuted(),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                    Text(
                                        time.end,
                                        style = timeStyle,
                                        color = prismTextFaint(),
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }

                    Row(Modifier.weight(1f).fillMaxHeight()) {
                        (1..dayCount).forEach { day ->
                            val cells = displayedDays.firstOrNull { it.day == day }?.cells.orEmpty()
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .background(
                                        if (day == today) {
                                            MaterialTheme.colorScheme.primaryContainer.withAlpha(PrismAlpha.ContainerTint)
                                        } else {
                                            Color.Transparent
                                        },
                                    ),
                            ) {
                                for (section in 1..visibleEnd) {
                                    Box(
                                        Modifier
                                            .offset(y = sectionTop(section))
                                            .fillMaxWidth()
                                            .height(1.dp)
                                            .background(MaterialTheme.colorScheme.outlineVariant.withAlpha(PrismAlpha.Divider)),
                                    )
                                }
                                Box(
                                    Modifier
                                        .align(Alignment.CenterEnd)
                                        .width(1.dp)
                                        .fillMaxHeight()
                                        .background(MaterialTheme.colorScheme.outlineVariant.withAlpha(PrismAlpha.Border)),
                                )
                                cells.forEach { cell ->
                                    if (cell.startSection > maxSection || cell.endSection < 1) return@forEach
                                    if (cell.startSection > visibleEnd) return@forEach
                                    val start = cell.startSection.coerceIn(1, visibleEnd)
                                    val end = cell.endSection.coerceIn(start, visibleEnd)
                                    val blockH = blockHeight(start, end)
                                    val (bg, onBg) = prismCoursePalette(cell.name)
                                    val scheduleInfo = TimetableSchedule.courseSchedule(cell, config)
                                    val sectionLabel = if (end > start) "第 $start–$end 节" else "第 $start 节"
                                    val shownLocation = displayLocation(cell.location)
                                    // TalkBack 一句读完：课名、节次、地点、时间。
                                    val spoken = listOfNotNull(
                                        cell.name.takeIf { it.isNotBlank() },
                                        sectionLabel,
                                        shownLocation.takeIf { it.isNotBlank() }?.let { "地点 $it" },
                                        scheduleInfo?.let { "${it.start} 至 ${it.end}" },
                                    ).joinToString("，")
                                    Box(
                                        Modifier
                                            .offset(y = sectionTop(start))
                                            .height(blockH)
                                            .fillMaxWidth()
                                            .padding(horizontal = 0.5.dp, vertical = 1.dp)
                                            .clip(blockShape)
                                            .background(bg)
                                            // 先清空内部所有语义，再挂一条完整描述；触摸仍由 clickable 处理。
                                            .clearAndSetSemantics {
                                                contentDescription = spoken
                                                onClick(label = "查看课程") {
                                                    onOpenCourse(cell)
                                                    true
                                                }
                                            }
                                            .clickable { onOpenCourse(cell) },
                                    ) {
                                        // 行数按块高算：先保证课名，再依次给地点、教师、时间留位，
                                        // 短块不硬塞三行元信息，长块也不会只显示两行课名。
                                        val innerVertical = 2.dp
                                        val usable = blockH.value - innerVertical.value * 2
                                        // 系统字号放大后行高按 dp 一起涨，行数要按缩放后的行高算。
                                        
                                        // 先给教室/教师留位，课名最多 4 行：超长课名一律省略号，不能把下面信息挤出去。
                                        val wantMeta = (if (shownLocation.isNotBlank()) 1 else 0) +
                                            (if (cell.teacher.isNotBlank()) 1 else 0)
                                        val metaRows = when {
                                            usable >= wantMeta * metaLineDp + nameLineDp -> wantMeta
                                            usable >= metaLineDp + nameLineDp -> 1
                                            else -> 0
                                        }
                                        val showLocationRow = metaRows >= 1 && shownLocation.isNotBlank()
                                        val showTeacherRow = metaRows >= 2 && cell.teacher.isNotBlank()
                                        val nameLines = ((usable - metaRows * metaLineDp) / nameLineDp)
                                            .toInt().coerceIn(1, 4)
                                        Column(
                                            Modifier
                                                .fillMaxSize()
                                                .padding(
                                                    horizontal = if (isCompact) 2.5.dp else 3.dp,
                                                    vertical = innerVertical,
                                                ),
                                            // 内容整体居中：短课名的块不会顶在卡片上沿。
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            Text(
                                                cell.name,
                                                style = cellNameStyle,
                                                color = onBg,
                                                maxLines = nameLines,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center,
                                            )
                                            if (showLocationRow) {
                                                Text(
                                                    "@$shownLocation",
                                                    style = cellMetaStyle,
                                                    color = prismTextMuted(onBg),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center,
                                                )
                                            }
                                            if (showTeacherRow) {
                                                Text(
                                                    cell.teacher,
                                                    style = cellMetaStyle,
                                                    color = prismTextMuted(onBg),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (visibleEnd > TimetableSchedule.LUNCH_AFTER_SECTION) {
                    val lunchEnd = times[TimetableSchedule.LUNCH_AFTER_SECTION]?.end.orEmpty()
                    BreakBand(
                        label = "午休 $lunchEnd 起",
                        y = sectionTop(TimetableSchedule.LUNCH_AFTER_SECTION) + rowHeight,
                        height = breakHeight,
                    )
                }
                if (visibleEnd > TimetableSchedule.DINNER_AFTER_SECTION) {
                    val (start, end) = TimetableSchedule.dinnerRange()
                    BreakBand(
                        label = "晚休 $start–$end",
                        y = sectionTop(TimetableSchedule.DINNER_AFTER_SECTION) + rowHeight,
                        height = breakHeight,
                    )
                }

                nowY?.let { y ->
                    Box(
                        Modifier
                            .offset(y = y)
                            .fillMaxWidth()
                            .height(1.5.dp)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                    Box(
                        Modifier
                            .offset(x = timeWidth - 4.dp, y = y - 3.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                    )
                    Box(
                        Modifier
                            // 徽标收在时间栏里，不再盖住周一第一节课的名字。
                            .offset(x = timeWidth - 32.dp, y = y - 9.dp)
                            .clip(tagShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    ) {
                        Text(
                            "现在",
                            style = caption2Style().copy(fontSize = fixedSp(10f)),
                            fontWeight = FontWeight(700),
                            color = MaterialTheme.colorScheme.onPrimary,
                            maxLines = 1,
                        )
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun BreakBand(label: String, y: Dp, height: Dp) {
    Box(
        Modifier
            .offset(y = y)
            .fillMaxWidth()
            .height(height)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = caption2Style(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

private fun dayName(day: Int): String =
    listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日").getOrElse(day - 1) { "" }

/** 课表格子里只显示教务地点方括号内的教室号，例如「知会楼(S1)[S1-301]」→「S1-301」。 */
private val locationBracketRegex = Regex("""\[([^\]]*)]|【([^】]*)】""")

/** 中日韩汉字：方括号里混进来的说明文字（[多媒体]、[线上]）要剔掉，只留教室号。 */
private val cjkRegex = Regex("""[\u3400-\u4dbf\u4e00-\u9fa5]""")

private fun displayLocation(location: String): String {
    val inside = locationBracketRegex.find(location)
        ?.groupValues
        ?.drop(1)
        ?.firstOrNull { it.isNotBlank() }
        ?.trim()
        .orEmpty()
    val cleaned = inside.replace(cjkRegex, "").replace(Regex("""\s{2,}"""), " ").trim()
    if (cleaned.isNotBlank()) return cleaned
    // 括号里只有中文（没有教室号）时退回括号外的部分，别让格子里出现一长串说明。
    return location.replace(locationBracketRegex, "").trim()
}

private fun minutesOfDay(now: Long): Int {
    val cal = java.util.Calendar.getInstance().apply { timeInMillis = now }
    return cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
}

private fun parseMinutesOfDay(text: String): Int? {
    val parts = text.split(":")
    if (parts.size != 2) return null
    val hour = parts[0].toIntOrNull() ?: return null
    val minute = parts[1].toIntOrNull() ?: return null
    return hour * 60 + minute
}
