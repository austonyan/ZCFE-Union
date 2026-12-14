package com.union.campus.ui.screens.study

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.union.campus.core.userFacingMessage
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.BuildingGroup
import com.union.campus.domain.MorningSlot
import com.union.campus.domain.Semester
import com.union.campus.domain.TimetableSchedule
import com.union.campus.domain.TimetableScheduleConfig
import com.union.campus.ui.common.GoLoginButton
import com.union.campus.ui.common.UiFailure
import com.union.campus.ui.common.UiFailureBanner
import com.union.campus.ui.common.TimetableSchedulePicker
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismRecordEntry
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSnapSheet
import com.union.campus.ui.prism.prismRecordGroup
import com.union.campus.ui.prism.prismRecordItems
import com.union.campus.ui.prism.PrismSkeleton
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.PrismAlpha
import com.union.campus.ui.prism.withAlpha
import com.union.campus.ui.theme.PrismFontScale
import com.union.campus.ui.prism.caption1Style
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.subheadlineStyle

/** 课表设置：教学楼作息与完整节次时间预览。 */
@Composable
fun TimetableSettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    // 学期列表未绑定时卡片内的「去登录」动作；默认空实现，既有调用点无需改动。
    onOpenCredentials: () -> Unit = {},
) {
    val settings = ServiceLocator.settings
    val jw = ServiceLocator.jwRepository
    val motion = rememberPrismMotion()
    // 节次圆徽标按固定网格惯例锁定字号：除以实际 fontScale，24dp 圆域与布局不变。
    val fontScale = LocalDensity.current.fontScale.coerceIn(PrismFontScale.Min, PrismFontScale.Grid)
    val savedSemesterDm by settings.timetableSemesterDm.collectAsState(initial = "")
    // 学期列表单独维护加载状态：加载异常不再被转成空列表，失败保留旧列表并可重试。
    var semesterListState by remember { mutableStateOf<SemesterListState>(SemesterListState.Loading) }
    var semesterListRefreshing by remember { mutableStateOf(false) }
    var semesterSheetOpen by remember { mutableStateOf(false) }
    // 已显示的学期列表：加载中/失败时沿用上一次结果，避免列表闪空。
    val semesters = when (val state = semesterListState) {
        is SemesterListState.Ready -> state.semesters
        is SemesterListState.Failed -> state.previous
        SemesterListState.Loading -> emptyList()
    }
    // 教务当前学期只用于「跟随教务」选项，不混用已固定学期。
    // 失败态也保留已知道的当前学期：否则刷新失败会把「当前」退回「未同步」，
    // 与保留下来的旧列表（其中有「· 当前学期」标记）自相矛盾。
    val currentSemesterDm = when (val state = semesterListState) {
        is SemesterListState.Ready -> state.currentDm
        is SemesterListState.Failed -> state.currentDm
        SemesterListState.Loading -> ""
    }
    val currentSemesterLabel = semesters.firstOrNull { it.dm == currentSemesterDm }?.name
        ?: currentSemesterDm.ifBlank { SemesterNotSynced }
    val activeSemesterDm = savedSemesterDm.ifBlank { currentSemesterDm }
    val activeSemesterLabel = semesters.firstOrNull { it.dm == activeSemesterDm }?.name
        ?: activeSemesterDm.ifBlank { SemesterNotSynced }
    val semesterListFailure = semesterListState as? SemesterListState.Failed
    // 内容也要随状态保留快照：退场卡不能再读取最新状态，否则新旧两层会一起瞬切。
    val semesterCardContent = when {
        semesterListState is SemesterListState.Loading -> SemesterCardContent.Loading
        semesters.isEmpty() -> {
            val unbound = (semesterListState as? SemesterListState.Ready)?.bound == false
            SemesterCardContent.Empty(
                if (unbound) {
                    "登录教务后选择学期。当前：$activeSemesterLabel。"
                } else {
                    "暂未获取到学期列表。当前：$activeSemesterLabel。"
                },
                unbound = unbound,
            )
        }
        else -> SemesterCardContent.Ready(
            title = if (savedSemesterDm.isBlank()) FollowAcademicSemester else activeSemesterLabel,
            subtitle = if (savedSemesterDm.isBlank()) currentSemesterDetail(currentSemesterLabel) else "已固定此学期",
        )
    }

    /** 读学期列表：绑定状态与列表结果一起提交，失败保留旧列表。 */
    suspend fun loadSemesters(forceRefresh: Boolean = false) {
        if (semesterListRefreshing) return
        val previous = semesters
        semesterListRefreshing = true
        if (previous.isEmpty()) semesterListState = SemesterListState.Loading
        try {
            if (!jw.isBound()) {
                // 未绑定：不拿网络结果冒充学期列表，保留旧列表交给下面的登录引导。
                semesterListState = SemesterListState.Ready(bound = false, semesters = previous, currentDm = "")
                return
            }
            val current = jw.currentSemesterDm()
            runCatching { jw.semesterList(forceRefresh = forceRefresh) }.fold(
                onSuccess = { list -> semesterListState = SemesterListState.Ready(true, list, current) },
                onFailure = { e ->
                    semesterListState = SemesterListState.Failed(e.userFacingMessage(), previous, current)
                },
            )
        } finally {
            semesterListRefreshing = false
        }
    }
    LaunchedEffect(Unit) { loadSemesters() }

    val jLate by settings.timetableJLate.collectAsState(initial = true)
    val fallbackValue by settings.timetableFallbackGroup.collectAsState(initial = 1)
    val fallbackGroup = if (fallbackValue == 2) BuildingGroup.S1ToS6AndJ7 else BuildingGroup.J1ToJ6
    val config = TimetableScheduleConfig(
        j1ToJ6Slot = if (jLate) MorningSlot.Late else MorningSlot.Early,
        fallbackGroup = fallbackGroup,
    )
    val sSlot = config.slotFor(BuildingGroup.S1ToS6AndJ7)
    val jSlot = config.slotFor(BuildingGroup.J1ToJ6)
    val sEnd4 = TimetableSchedule.sectionTimes(sSlot).first { it.section == 4 }.end
    val jEnd4 = TimetableSchedule.sectionTimes(jSlot).first { it.section == 4 }.end
    val commonTimes = TimetableSchedule.sectionTimes(MorningSlot.Early)
        .filter { it.section !in 3..4 }
    val (dinnerStart, dinnerEnd) = TimetableSchedule.dinnerRange()

    UnionScreenScaffold(
        onBack = onBack,
        modifier = modifier,
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = PrismSpace.Page, end = PrismSpace.Page, bottom = PrismSpace.Bottom),
            verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
        ) {
            PrismSection(title = "学期") {
            AnimatedContent(
                targetState = semesterCardContent,
                contentKey = { it::class },
                transitionSpec = {
                    if (motion.enabled) {
                        (fadeIn(motion.defaultEffects()) togetherWith fadeOut(motion.fastEffects()))
                            .using(SizeTransform { _, _ -> motion.defaultSpatial() })
                    } else {
                        (EnterTransition.None togetherWith ExitTransition.None).using(null)
                    }
                },
                label = "semester-list-state",
            ) { content ->
                when (content) {
                    SemesterCardContent.Loading -> PrismCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = PrismSpace.Card, vertical = PrismSpace.Item),
                    ) {
                        // 两行文本骨架为登记例外（S23）：4f 小圆角无对应 Role 保留，6f 用 GroupInner。
                        Column(
                            Modifier.semantics(mergeDescendants = true) {
                                contentDescription = "正在加载学期列表"
                                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                            },
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PrismSkeleton(Modifier.fillMaxWidth(0.62f).height(16.dp), corner = PrismShapeRole.GroupInner)
                            PrismSkeleton(Modifier.fillMaxWidth(0.38f).height(12.dp), corner = 4f)
                        }
                    }
                    is SemesterCardContent.Empty -> PrismCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = PrismSpace.Card, vertical = PrismSpace.Item),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = content.message,
                                style = subheadlineStyle(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            // 未绑定才给「去登录」；已绑定但列表为空只是暂未获取到，不给登录入口。
                            if (content.unbound) {
                                GoLoginButton(onClick = onOpenCredentials)
                            }
                        }
                    }
                    is SemesterCardContent.Ready -> PrismCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        PrismRow(
                            title = content.title,
                            subtitle = content.subtitle,
                            leading = { IconBadge(Icons.Rounded.Event) },
                            onClick = { semesterSheetOpen = true },
                        )
                    }
                }
            }
            // 失败可重试：保留已显示的学期列表，失败走统一持久横幅。
            semesterListFailure?.let { failure ->
                UiFailureBanner(
                    failure = UiFailure(failure.message),
                    onRetry = { launchUi { loadSemesters(forceRefresh = true) } },
                )
            }
        }

            PrismSection(title = "教学楼作息") {
            TimetableSchedulePicker(
                jLate = jLate,
                onJLateChange = { late -> launchUi { settings.setTimetableJLate(late) } },
                fallbackGroup = fallbackGroup,
                onFallbackGroupChange = { group ->
                    launchUi {
                        settings.setTimetableFallbackGroup(
                            if (group == BuildingGroup.J1ToJ6) 1 else 2,
                        )
                    }
                },
            )
            }
            PrismSection(title = "其余节次") {
            PrismCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = PrismSpace.Card, vertical = PrismSpace.Item),
            ) {
                commonTimes.forEach { time ->
                    if (time.section == TimetableSchedule.LUNCH_AFTER_SECTION + 1) {
                        BreakLine("第 3、4 节见上方 · 午休 S 组 $sEnd4 起、J 组 $jEnd4 起")
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(24.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "${time.section}",
                                style = caption1Style().copy(fontSize = (12f / fontScale).sp, lineHeight = (16f / fontScale).sp),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Spacer(Modifier.weight(1f))
                        Text(
                            "${time.start}–${time.end}",
                            style = subheadlineStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    if (time.section == TimetableSchedule.DINNER_AFTER_SECTION) {
                        BreakLine("晚休 $dinnerStart–$dinnerEnd")
                    }
                }
            }
            }
        }
    }

    // 保留组件调用位置：收起动画期间仍参与组合，不在条件里直接卸载。
    if (semesterSheetOpen || semesters.isNotEmpty()) {
        val semesterEntries = buildList {
            add(
                PrismRecordEntry(
                    title = FollowAcademicSemester,
                    // 只显示教务当前学期，不能混用已固定学期。
                    detail = currentSemesterDetail(currentSemesterLabel),
                    selected = savedSemesterDm.isBlank(),
                    key = "",
                ),
            )
            semesters.forEach { semester ->
                add(
                    PrismRecordEntry(
                        title = semester.name,
                        detail = buildString {
                            append(semester.shortLabel)
                            if (semester.isCurrent) append(" · 当前学期")
                        },
                        selected = savedSemesterDm == semester.dm,
                        key = semester.dm,
                    ),
                )
            }
        }
        PrismSnapSheet(
            visible = semesterSheetOpen,
            onDismiss = { semesterSheetOpen = false },
            paneTitle = "选择学期",
        ) {
            LazyColumn(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = PrismSpace.Page, vertical = 8.dp)
                    .prismRecordGroup(count = semesterEntries.size, selectable = true),
            ) {
                item(key = "current-semester-label") {
                    Text(
                        text = currentSemesterLabel,
                        style = footnoteStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                prismRecordItems(
                    items = semesterEntries,
                    leading = Icons.Rounded.Event,
                    title = { it.title },
                    detail = { it.detail },
                    selected = { it.selected },
                    key = { it.key.orEmpty() },
                    // 学期单选即时生效：写入后关闭面板，不再提供确认钮。
                    onItemClick = { entry ->
                        val target = entry.key.orEmpty()
                        if (savedSemesterDm != target) {
                            launchUi { settings.setTimetableSemesterDm(target) }
                        }
                        semesterSheetOpen = false
                    },
                )
            }
        }
    }
}

@Composable
private fun BreakLine(text: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 36.dp, top = 2.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .height(1.dp)
                .weight(1f)
                .background(MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.DividerSoft)),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text,
            style = footnoteStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .height(1.dp)
                .weight(1f)
                .background(MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.DividerSoft)),
        )
    }
}

/**
 * 学期列表加载状态：加载中 / 就绪（含绑定状态与教务当前学期）/ 失败（保留旧列表与当前学期）。
 * 绑定状态、列表与当前学期一起提交，避免「已登录」与学期列表、当前学期错位。
 */
private sealed interface SemesterListState {
    object Loading : SemesterListState

    data class Ready(
        val bound: Boolean,
        val semesters: List<Semester>,
        val currentDm: String,
    ) : SemesterListState

    data class Failed(
        val message: String,
        val previous: List<Semester>,
        val currentDm: String,
    ) : SemesterListState
}

private const val SemesterNotSynced = "学期未同步"
private const val FollowAcademicSemester = "跟随教务"

private fun currentSemesterDetail(label: String): String = "当前：$label"

/** 学期卡的渲染快照；状态键只分三档，同档内容更新不重复播放整卡转场。 */
private sealed interface SemesterCardContent {
    data object Loading : SemesterCardContent
    data class Empty(val message: String, val unbound: Boolean = false) : SemesterCardContent
    data class Ready(val title: String, val subtitle: String) : SemesterCardContent
}
