package com.union.campus.ui.screens.study

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Calendar
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.TrendingUp
import com.composables.icons.lucide.TriangleAlert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import com.union.campus.core.AppError
import com.union.campus.core.userFacingMessage
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.AcademicProgressCalc
import com.union.campus.domain.AcademicProgressCategory
import com.union.campus.domain.AcademicProgressData
import com.union.campus.domain.RemainingCourse
import com.union.campus.domain.SemesterGradePoint
import com.union.campus.domain.formatCredits
import com.union.campus.domain.TrainingCourse
import com.union.campus.ui.common.GoLoginButton
import com.union.campus.ui.common.UiFailure
import com.union.campus.ui.common.UiFailureBanner
import com.union.campus.ui.common.UiState
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.formatUpdatedAt
import com.union.campus.ui.common.runPageLoad
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismCopy
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismIconSize
import com.union.campus.ui.prism.PrismProgressRail
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismRefreshContainer
import com.union.campus.ui.prism.PrismScreenState
import com.union.campus.ui.prism.PrismScreenStateContent
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.LocalPrismBottomInset
import com.union.campus.ui.prism.RefreshFeedbackMode
import com.union.campus.ui.prism.SectionFooter
import com.union.campus.ui.prism.SkeletonCard
import com.union.campus.ui.prism.SkeletonChartCard
import com.union.campus.ui.prism.SkeletonPage
import com.union.campus.ui.prism.SkeletonRow
import com.union.campus.ui.prism.SkeletonTextLines
import com.union.campus.ui.prism.bodyStyle
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.metricSmallStyle
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.subheadlineStyle
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 学业进展只读页：教务汇总数字与未修清单不在页面内重新对账。 */
@Composable
fun AcademicProgressScreen(
    onBack: () -> Unit,
    onOpenCredentials: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val jw = ServiceLocator.jwRepository
    val messenger = LocalPrismMessenger.current
    val scope = rememberCoroutineScope()
    var screen by remember { mutableStateOf(PrismScreenState<AcademicProgressData>()) }
    var loading by remember { mutableStateOf(false) }
    var currentTermIndex by remember { mutableStateOf<Int?>(null) }
    var trainingCourses by remember { mutableStateOf<List<TrainingCourse>>(emptyList()) }
    var trainingLoading by remember { mutableStateOf(false) }
    var trainingFailure by remember { mutableStateOf<String?>(null) }
    // 有效及格课程名集合：null 表示快照不可用/不完整（不打 tag、不显示计数），空集合表示已知完整但无已获课。
    var earnedCourseNames by remember { mutableStateOf<Set<String>?>(null) }
    // 已修集合完整性：true 全部学期成功（抽屉可精确计数）；false 部分学期失败（显示「部分学期成绩暂不可用」并加 +）；
    // null 未知/不可用（全失败或尚未取到），沿用既有失败提示语义、不误报精确计数。
    var earnedNamesComplete by remember { mutableStateOf<Boolean?>(null) }
    // 跨学期成绩趋势：与已修名共用同一次全学期有效成绩取数，不额外发成绩请求。
    var trendPoints by remember { mutableStateOf<List<SemesterGradePoint>>(emptyList()) }
    var trendLoading by remember { mutableStateOf(false) }
    var trendPartialFail by remember { mutableStateOf(false) }
    // 0=绩点、1=加权均分；跨旋转保留用户选择，默认绩点。
    var trendMetricIndex by rememberSaveable { mutableIntStateOf(0) }

    fun reportFailure(message: String, isAuth: Boolean = false) {
        val snapshot = screen.data
        screen = screen.withPhase(
            if (snapshot == null) {
                UiState.Failed(message, isAuth = isAuth)
            } else {
                UiState.Ready(
                    snapshot,
                    snapshot.fetchedAt,
                    failedMessage = message,
                    failedAuth = isAuth,
                )
            },
        )
    }

    suspend fun loadProgress(forceRefresh: Boolean) {
        // 快照时间与原失败保留口径一致，取数据自带的 fetchedAt（不是外层 Ready 的 updatedAt）。
        val snapshot = screen.data?.let { it to it.fetchedAt }
        // 预置缓存仍在取数前同一时机吃下：失败时刚预置的内容经 loadCache 按失败时刻的
        // 画面快照回退，与原 catch 里读 screen.data 的口径一致（此处二级只读内存，不另读盘）。
        val result = runPageLoad(
            genericPrefix = "学业进展加载失败",
            snapshot = snapshot,
            loadCache = { screen.data?.let { it to it.fetchedAt } },
        ) {
            if (screen.data == null) {
                val cached = withContext(Dispatchers.IO) { jw.cachedAcademicProgress() }
                if (cached != null) {
                    screen = screen.withPhase(UiState.Ready(cached, cached.fetchedAt))
                        .withRefreshing(true)
                }
            }
            // 当前学期独立容错：取不到时不推测、不标记任何课程为落后。
            currentTermIndex = try {
                AcademicProgressCalc.termIndexFromDm(jw.currentSemesterDm())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            val data = jw.academicProgress(forceRefresh = forceRefresh)
            data to data.fetchedAt
        }
        screen = if (result is UiState.Ready && result.failedMessage == null) {
            screen.withPhase(result).withRefreshing(true)
        } else {
            screen.withPhase(result)
        }
    }

    suspend fun loadEarnedNames() {
        // 先吃完整缓存快照即时打标/出图，再逐学期拉取同一批有效成绩增量并入：任一学期成功即打标，
        // 不再等全字典串行拉完才一次性赋值。趋势点与已修名共用这一次取数，不新增第二次全学期请求。
        // 失败保留已有并集与已显示趋势（可能仍为 null/空），不新增错误横幅，也不把不可用冒充成「全部未修」。
        val cached = withContext(Dispatchers.IO) { jw.cachedEarnedCourseNames() }
        if (cached != null) {
            earnedCourseNames = cached
            earnedNamesComplete = true // 只读缓存只有全部学期齐全才返回非 null，是完整快照。
        }
        val cachedTrend = withContext(Dispatchers.IO) { jw.cachedGradeTrend() }
        if (cachedTrend != null) trendPoints = cachedTrend
        val hadTrendBeforeFetch = trendPoints.isNotEmpty()

        trendLoading = true
        try {
            val aggregate = withContext(Dispatchers.IO) {
                jw.progressGradeAggregate(
                    onSemesterEarnedNames = { partial ->
                        // 回调来自后台取数协程：状态一律切回主线程赋值，与同文件其它路径一致。
                        withContext(Dispatchers.Main) {
                            earnedCourseNames = earnedCourseNames.orEmpty() + partial
                        }
                    },
                    onSemesterGradePoint = { point ->
                        withContext(Dispatchers.Main) {
                            trendPoints = trendPoints.withPoint(point)
                        }
                    },
                )
            }
            aggregate.earned?.let { earned ->
                earnedCourseNames = earnedCourseNames.orEmpty() + earned.names
                earnedNamesComplete = earned.complete
            }
            // 全部学期失败（earned=null）时不拿全缺口列表覆盖已有缓存/上一次结果；
            // 没有可显示的点时才落到缺口列表，由趋势区显示「暂不可用」而不是假装有数据。
            trendPoints = if (aggregate.earned == null && hadTrendBeforeFetch) {
                trendPoints
            } else {
                aggregate.trend
            }
            trendPartialFail = when {
                aggregate.earned != null -> !aggregate.earned.complete
                else -> aggregate.trend.isNotEmpty()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 保留 cached 与已增量并入的部分并集；无可用快照时培养方案照常展示，只是不打 tag。
            // 全失败维持既有静默/失败提示语义，不改写 earnedNamesComplete。
            // 有可显示趋势时标注部分学期未加载，避免把旧图当成本次刷新结果。
            trendPartialFail = trendPoints.isNotEmpty()
        } finally {
            trendLoading = false
        }
    }

    suspend fun loadTrainingPlan(forceRefresh: Boolean) {
        trainingLoading = true
        trainingFailure = null
        try {
            // 仓库自身提供一天缓存：首次 false 优先缓存，手动刷新 true 绕过缓存。
            trainingCourses = withContext(Dispatchers.IO) { jw.trainingPlan(forceRefresh = forceRefresh) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 仅记录该区失败，不清空已显示列表，也不改进度区的四态与失败横幅。
            trainingFailure = "培养方案加载失败：${e.userFacingMessage()}" +
                if (trainingCourses.isNotEmpty()) "，显示上次课程" else ""
        } finally {
            trainingLoading = false
        }
    }

    fun load(forceRefresh: Boolean = false) {
        if (loading) return
        loading = true
        screen = if (screen.data == null) {
            screen.withPhase(UiState.Loading).withRefreshing(forceRefresh)
        } else {
            screen.withRefreshing(true)
        }
        // 页面自己的协程作用域：离开页面后取消请求，不让迟到结果覆盖已离开的页面。
        scope.launch {
            try {
                val bound = withContext(Dispatchers.IO) { jw.isBound() }
                if (!bound) {
                    currentTermIndex = null
                    earnedCourseNames = null
                    earnedNamesComplete = null
                    trendPoints = emptyList()
                    trendLoading = false
                    trendPartialFail = false
                    trainingCourses = emptyList()
                    trainingFailure = null
                    screen = screen.withPhase(UiState.Empty("我的 → 凭证中心"))
                    if (forceRefresh) messenger.info("登录教务后查看学业进展")
                    return@launch
                }
                // 三个来源并行且各自处理失败，进度请求失败也不取消培养方案与已获名称请求。
                coroutineScope {
                    launch { loadProgress(forceRefresh) }
                    launch { loadTrainingPlan(forceRefresh) }
                    launch { loadEarnedNames() }
                }
                val ready = screen.phase as? UiState.Ready
                if (forceRefresh && ready != null && ready.failedMessage == null && trainingFailure == null) {
                    // 部分学期成绩失败时不能只报「已刷新」：改为明确提示部分暂不可用。
                    if (earnedNamesComplete == false || trendPartialFail) {
                        messenger.info("部分学期成绩暂不可用")
                    } else {
                        messenger.success("已刷新")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: AppError.AuthExpired) {
                reportFailure(e.userMessage, isAuth = true)
            } catch (e: Exception) {
                reportFailure("学业进展加载失败：${e.userFacingMessage()}")
            } finally {
                screen = screen.withRefreshing(false)
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { load() }

    val data = screen.data
    // fetchedAt 由仓库/缓存提供；没有可信时间戳时不拿当前时间冒充更新时间。
    val subtitle = listOfNotNull(
        data?.majorRaw?.takeIf { it.isNotBlank() },
        data?.gradeYearRaw?.takeIf { it.isNotBlank() }?.let { "年级 $it" },
        screen.updatedAt.takeIf { it > 0L }?.let(::formatUpdatedAt),
    ).joinToString(" · ").ifBlank { null }

    UnionScreenScaffold(
        onBack = onBack,
        subtitle = subtitle,
        modifier = modifier,
        actions = {
            PrismRefreshButton(
                refreshing = screen.refreshing,
                contentDescription = "刷新学业进展",
                enabled = screen.phase !is UiState.Loading,
                onClick = { load(forceRefresh = true) },
            )
        },
    ) { padding ->
        PrismRefreshContainer(
            feedbackMode = RefreshFeedbackMode.Toolbar,
            refreshing = screen.refreshing,
            onRefresh = { load(forceRefresh = true) },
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
                PrismScreenStateContent(
                    state = screen,
                    emptyIcon = Lucide.TrendingUp,
                    emptyTitle = "登录教务后查看学业进展",
                    emptyAction = { GoLoginButton(onClick = onOpenCredentials) },
                    authAction = { GoLoginButton(onClick = onOpenCredentials) },
                    onRetry = { load(forceRefresh = true) },
                    loadingContent = { AcademicProgressSkeleton() },
                ) { current ->
                    Column(verticalArrangement = Arrangement.spacedBy(PrismSpace.Item)) {
                        val ready = screen.phase as? UiState.Ready
                        ready?.failedMessage?.let { message ->
                            UiFailureBanner(
                                failure = UiFailure(message, isAuth = ready.failedAuth),
                                onRetry = { load(forceRefresh = true) },
                                onLogin = onOpenCredentials,
                            )
                        }
                        if (current.categories.isEmpty()) {
                            NullStatus(
                                icon = Lucide.TrendingUp,
                                title = "暂无修读情况",
                                subtitle = "请稍后刷新",
                            )
                        } else {
                            AcademicProgressContent(current, currentTermIndex)
                        }
                        // 趋势插在「修读概览」之后、「培养方案」之前；成绩取不到也不影响两侧区块。
                        GradeTrendSection(
                            points = trendPoints,
                            loading = trendLoading,
                            partialFailure = trendPartialFail,
                            metricIndex = trendMetricIndex,
                            onMetricChange = { trendMetricIndex = it },
                            onRetry = { load(forceRefresh = true) },
                        )
                        if (current.categories.isNotEmpty()) {
                            AcademicTrainingPlanSection(
                                courses = trainingCourses,
                                earnedCourseNames = earnedCourseNames,
                                earnedNamesComplete = earnedNamesComplete,
                                currentTermIndex = currentTermIndex,
                                gradeYearRaw = current.gradeYearRaw,
                                loading = trainingLoading,
                                failure = trainingFailure,
                            )
                        }
                        SectionFooter("修读情况以教务为准")
                    }
                }
            }
        }
    }
}

/**
 * 学业进展骨架：贴合 [AcademicProgressContent] 的 Ready 排版。
 *
 * 入学以来概览主卡（标题 + 三项指标 + 学分进度条）→「类别修读情况」分组头 +
 * 两个类别行（名称 / 数字 / 学分轨）→「未修课程」分组头 + 两门课程行 → 成绩趋势图卡。
 * 横向边距由外层滚动列提供，故传 0。
 */
@Composable
private fun AcademicProgressSkeleton() {
    SkeletonPage(horizontalPadding = 0.dp, topPadding = 8.dp) {
        // 概览主卡：三列指标与学分进度轨都收在同一张卡里。
        SkeletonCard(height = 176.dp)

        // 类别修读情况：分组头 + 两个类别行（三行文字近似名称/数字/进度）。
        SkeletonTextLines(lines = 1)
        repeat(2) {
            SkeletonRow(leading = false, lines = 3)
        }

        // 未修课程：分组头 + 两门课程（课程名 + 学分/类别，右侧门数）。
        SkeletonTextLines(lines = 1)
        repeat(2) {
            SkeletonRow(leading = false, lines = 2, trailing = true)
        }

        // 成绩趋势卡（标题线 + 折线柱体）。
        SkeletonChartCard(height = 160.dp)
    }
}

@Composable
private fun AcademicProgressContent(data: AcademicProgressData, currentTermIndex: Int?) {
    // 上游没有总计字段，分别汇总入学以来的当前应修、已获与未获，不从课程清单反推。
    val obtained = AcademicProgressCalc.totalObtained(data)
    val currentRequired = AcademicProgressCalc.totalCurrentRequired(data)
    val notObtained = data.categories.sumOf { it.notObtainedCredits }
    val obtainedFraction = AcademicProgressCalc.obtainedFraction(
        AcademicProgressCategory(
            name = "总计",
            currentRequiredCredits = currentRequired,
            obtainedCredits = obtained,
            notObtainedCredits = notObtained,
        ),
    )
    PrismCard {
        Column(verticalArrangement = Arrangement.spacedBy(PrismSpace.Item)) {
            Text("入学以来修读情况", style = headlineStyle(), modifier = Modifier.semantics { heading() })
            AcademicProgressMetrics(currentRequired, obtained, notObtained)
            if (currentRequired > 0.0) {
                AcademicCreditRail(
                    fraction = obtainedFraction,
                    label = "入学以来修读情况",
                    obtainedCredits = obtained,
                    notObtainedCredits = notObtained,
                )
                Text(
                    "获得率 ${obtainedRate(obtainedFraction)}",
                    style = subheadlineStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    PrismSection(title = "类别修读情况") {
        PrismGroupedList {
            // 类别与顺序完全由教务返回决定，不写死必修/限选/任选三行。
            data.categories.forEach { category -> AcademicCategoryRow(category) }
        }
    }
    val remaining = data.categories.flatMap { category ->
        category.remainingCourses.map { course -> category.name to course }
    }
    PrismSection(
        title = "未修课程",
        action = {
            Text(
                "${remaining.size} 门",
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    ) {
        if (remaining.isEmpty()) {
            NullStatus(
                icon = Lucide.TrendingUp,
                title = if (notObtained > 0.0) "暂无未修明细" else "暂无未修课程",
                subtitle = if (notObtained > 0.0) {
                    "仍有未获学分，请核对教务"
                } else {
                    "可到教务核对"
                },
            )
        } else {
            // 当前未获明细固定按类别分组；学期原文照显，相对学期由计算层按入学年归一。
            remaining.groupBy { (parentCategory, course) ->
                course.category.ifBlank { parentCategory }.ifBlank { "未分类" }
            }.forEach { (category, courses) ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        category,
                        style = footnoteStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    PrismGroupedList {
                        courses.forEach { (parentCategory, course) ->
                            val overdue = currentTermIndex?.let {
                                AcademicProgressCalc.isOverdue(course, parentCategory, it, data.gradeYearRaw)
                            } ?: false
                            AcademicRemainingCourseRow(course, category, overdue)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AcademicTrainingPlanSection(
    courses: List<TrainingCourse>,
    earnedCourseNames: Set<String>?,
    earnedNamesComplete: Boolean?,
    currentTermIndex: Int?,
    gradeYearRaw: String,
    loading: Boolean,
    failure: String?,
) {
    var sheetOpen by remember { mutableStateOf(false) }
    var selectedTermTitle by remember { mutableStateOf<String?>(null) }
    val groupByTerm = courses.any { it.suggestedTermRaw.isNotBlank() }
    // suggestedTermRaw 是父组学年学期原文；理论课与环节课程共用分组，组内顺序与既有展示一致。
    val termGroups = if (groupByTerm) {
        AcademicProgressCalc.trainingTermGroups(courses, gradeYearRaw)
    } else {
        emptyList()
    }
    // 未手动选过、或所选学期在刷新后已不存在时回落默认学期规则，不保留悬空标题。
    val selectedGroup = termGroups.firstOrNull { it.title == selectedTermTitle }
        ?: termGroups.firstOrNull {
            it.title == AcademicProgressCalc.defaultTrainingTermTitle(termGroups, currentTermIndex)
        }
    PrismSection(title = "培养方案") {
        if (failure != null) {
            Text(failure, style = footnoteStyle(), color = MaterialTheme.colorScheme.error)
        }
        if (courses.isEmpty()) {
            Text(
                if (loading) PrismCopy.Loading else "未获取到课程，请下拉刷新",
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (groupByTerm) {
            val group = selectedGroup
            if (group != null) {
                SemesterSelectorRow(
                    termTitle = group.title,
                    pickerOpen = sheetOpen,
                    onClick = { sheetOpen = true },
                )
                PrismGroupedList {
                    group.courses.forEach { course ->
                        AcademicTrainingCourseRow(course, earnedCourseNames)
                    }
                }
            }
        } else {
            // 全部课程均无建议学期时沿既有类别分组整段展示，不提供学期选择（无学期可归一）。
            courses.groupBy { course -> course.category.ifBlank { "未分类" } }.forEach { (title, group) ->
                Column {
                    // 组标题只叠 headline 字阶，不再叠 SectionHeader 的 T24（外层 PrismSection 已给间距）。
                    Text(
                        title,
                        style = headlineStyle(),
                        modifier = Modifier.semantics { heading() },
                    )
                    PrismGroupedList {
                        group.forEach { course ->
                            AcademicTrainingCourseRow(course, earnedCourseNames)
                        }
                    }
                }
            }
        }
    }
    if (termGroups.isNotEmpty()) {
        SemesterPickerSheet(
            visible = sheetOpen,
            onDismiss = { sheetOpen = false },
            items = termGroups,
            leading = Lucide.Calendar,
            title = { it.title },
            detail = { group ->
                val earned = earnedCourseNames
                if (earned == null) {
                    ""
                } else {
                    // 分子分母同口径（仅 !isPractice）：实践环节不计入分母，否则比例永不达标。
                    val done = AcademicProgressCalc.earnedTrainingCourseCount(group.courses, earned)
                    val total = AcademicProgressCalc.theoryCourseCount(group.courses)
                    if (earnedNamesComplete == true) "已修 $done/$total" else "已修 $done/$total+"
                }
            },
            selected = { it.title == selectedGroup?.title },
            key = { it.title },
            onItemClick = { group ->
                selectedTermTitle = group.title
                sheetOpen = false
            },
        )
    }
}

@Composable
private fun AcademicTrainingCourseRow(course: TrainingCourse, earnedCourseNames: Set<String>?) {
    AcademicCourseRow(
        title = course.name.ifBlank { course.code.ifBlank { "未命名课程" } },
        subtitle = buildList {
            add("${formatCredits(course.credits)} 学分")
            add(course.category.ifBlank { "未分类" })
        }.joinToString(" · "),
        suggestedTermRaw = course.suggestedTermRaw,
        // 理论课按有效及格课程名精确匹配打「已修」tag；实践环节不打标，成绩不可用（null）时零 tag。
        earned = AcademicProgressCalc.isEarnedTrainingCourse(course, earnedCourseNames),
    )
}

@Composable
internal fun AcademicProgressMetrics(currentRequired: Double, obtained: Double, notObtained: Double) {
    val metrics = listOf("当前应修" to currentRequired, "已获学分" to obtained, "未获学分" to notObtained)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val numberStyle = metricSmallStyle()
    val labelStyle = footnoteStyle()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // A weighted Row rounds each 16dp gap before sharing integer pixels. Use the
        // smallest possible slot, not a fractional dp quotient that can admit overflow.
        val slotPx = ((constraints.maxWidth - 2 * with(density) { 16.dp.roundToPx() }) / 3)
            .coerceAtLeast(0)
        val stacked = metrics.any { (label, value) ->
            maxOf(
                measurer.measure(formatCredits(value), numberStyle, softWrap = false).size.width,
                measurer.measure(label, labelStyle, softWrap = false).size.width,
            ) > slotPx
        }
        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(PrismSpace.Item)) {
                metrics.forEach { (label, value) -> ProgressCreditMetric(label, value) }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                metrics.forEach { (label, value) -> ProgressCreditMetric(label, value, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ProgressCreditMetric(label: String, credits: Double, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(formatCredits(credits), style = metricSmallStyle())
        Text(label, style = footnoteStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AcademicCategoryRow(category: AcademicProgressCategory) {
    val name = category.name.ifBlank { "未分类" }
    val currentRequired = AcademicProgressCalc.currentRequiredCredits(category)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PrismSpace.RowHorizontal, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(name, style = bodyStyle())
        Text(
            "当前应修 ${formatCredits(currentRequired)} · " +
                "已获 ${formatCredits(category.obtainedCredits)} · " +
                "未获 ${formatCredits(category.notObtainedCredits)} 学分",
            style = subheadlineStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (currentRequired > 0.0) {
            val fraction = AcademicProgressCalc.obtainedFraction(category)
            AcademicCreditRail(
                fraction = fraction,
                label = name,
                obtainedCredits = category.obtainedCredits,
                notObtainedCredits = category.notObtainedCredits,
            )
            Text(
                "获得率 ${obtainedRate(fraction)}",
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 复用步骤轨的色阶与形状，单段叠加裁切成真实比例；不改公共组件的引导流程语义。 */
@Composable
private fun AcademicCreditRail(
    fraction: Float,
    label: String,
    obtainedCredits: Double,
    notObtainedCredits: Double,
) {
    val value = fraction.coerceIn(0f, 1f)
    val progress = animateFloatAsState(
        targetValue = value,
        animationSpec = rememberPrismMotion().defaultSpatial(),
        label = "academic-credit-progress",
    )
    Box(
        Modifier.clearAndSetSemantics {
            contentDescription = "$label，已获 ${formatCredits(obtainedCredits)} 学分，" +
                "未获 ${formatCredits(notObtainedCredits)} 学分"
            progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
        },
    ) {
        PrismProgressRail(step = 0, total = 1)
        PrismProgressRail(
            step = 1,
            total = 1,
            modifier = Modifier.drawWithContent {
                val width = size.width * progress.value.coerceIn(0f, 1f)
                val left = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
                clipRect(left = left, right = left + width) {
                    this@drawWithContent.drawContent()
                }
            },
        )
    }
}

@Composable
private fun AcademicRemainingCourseRow(course: RemainingCourse, category: String, overdue: Boolean) {
    AcademicCourseRow(
        title = course.name.ifBlank { course.code.ifBlank { "未命名课程" } },
        subtitle = "${formatCredits(course.credits)} 学分 · $category",
        suggestedTermRaw = course.suggestedTermRaw,
        overdue = overdue,
    )
}

/** 未修清单与培养方案共用只读课程行的间距、字阶与合并朗读语义。 */
@Composable
private fun AcademicCourseRow(
    title: String,
    subtitle: String,
    suggestedTermRaw: String,
    overdue: Boolean = false,
    earned: Boolean = false,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = PrismSpace.RowHorizontal, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, style = bodyStyle())
        Text(
            subtitle,
            style = subheadlineStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (suggestedTermRaw.isNotBlank()) {
            Text(
                "建议学期：$suggestedTermRaw",
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (earned) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    Lucide.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(PrismIconSize.Chevron),
                )
                Text(
                    "已修",
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        if (overdue) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    Lucide.TriangleAlert,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(PrismIconSize.Chevron),
                )
                Text(
                    "必修已过建议学期",
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

/** 增量趋势点按学期 dm 替换并保持升序；避免回调与最终结果重复同一个学期。 */
private fun List<SemesterGradePoint>.withPoint(point: SemesterGradePoint): List<SemesterGradePoint> =
    (filterNot { it.semesterDm == point.semesterDm } + point).sortedBy { it.semesterDm }

private fun obtainedRate(fraction: Float): String = String.format(Locale.ROOT, "%.1f%%", fraction * 100f)
