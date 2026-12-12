package com.union.campus.ui.screens.study

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.union.campus.core.AppError
import com.union.campus.core.userFacingMessage
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.AcademicProgressCalc
import com.union.campus.domain.AcademicProgressCategory
import com.union.campus.domain.AcademicProgressData
import com.union.campus.domain.RemainingCourse
import com.union.campus.domain.TrainingCourse
import com.union.campus.ui.common.GoLoginButton
import com.union.campus.ui.common.UiFailure
import com.union.campus.ui.common.UiFailureBanner
import com.union.campus.ui.common.UiState
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.formatUpdatedAt
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismProgressRail
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismRefreshContainer
import com.union.campus.ui.prism.PrismScreenState
import com.union.campus.ui.prism.PrismScreenStateContent
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.SectionFooter
import com.union.campus.ui.prism.SectionHeader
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
        try {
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
            screen = screen.withPhase(UiState.Ready(data, data.fetchedAt)).withRefreshing(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: AppError.AuthExpired) {
            reportFailure(e.userMessage, isAuth = true)
        } catch (e: AppError) {
            reportFailure(e.userMessage)
        } catch (e: Exception) {
            reportFailure("学业进展加载失败：${e.userFacingMessage()}")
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
                if (trainingCourses.isNotEmpty()) "，已保留上次课程" else ""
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
                    trainingCourses = emptyList()
                    trainingFailure = null
                    screen = screen.withPhase(UiState.Empty("我的 → 凭证中心"))
                    if (forceRefresh) messenger.info("登录教务后才能查看学业进展")
                    return@launch
                }
                // 两个来源并行且各自处理失败，进度请求失败也不取消培养方案请求。
                coroutineScope {
                    launch { loadProgress(forceRefresh) }
                    launch { loadTrainingPlan(forceRefresh) }
                }
                val ready = screen.phase as? UiState.Ready
                if (forceRefresh && ready != null && ready.failedMessage == null && trainingFailure == null) {
                    messenger.success("已刷新")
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
            refreshing = screen.refreshing,
            onRefresh = { load(forceRefresh = true) },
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
                PrismScreenStateContent(
                    state = screen,
                    emptyIcon = Icons.AutoMirrored.Rounded.TrendingUp,
                    emptyTitle = "登录教务后查看学业进展",
                    emptyAction = { GoLoginButton(onClick = onOpenCredentials) },
                    authAction = { GoLoginButton(onClick = onOpenCredentials) },
                    onRetry = { load(forceRefresh = true) },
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
                                icon = Icons.AutoMirrored.Rounded.TrendingUp,
                                title = "学业进展尚未生成",
                                subtitle = "教务暂未提供修读情况，请稍后刷新",
                            )
                        } else {
                            AcademicProgressContent(current, currentTermIndex)
                            AcademicTrainingPlanSection(
                                courses = trainingCourses,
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
            Text("入学以来修读情况", style = headlineStyle())
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ProgressCreditMetric("当前应修", currentRequired, Modifier.weight(1f))
                ProgressCreditMetric("已获学分", obtained, Modifier.weight(1f))
                ProgressCreditMetric("未获学分", notObtained, Modifier.weight(1f))
            }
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
                icon = Icons.AutoMirrored.Rounded.TrendingUp,
                title = if (notObtained > 0.0) "暂未提供未修课程明细" else "暂无未修课程",
                subtitle = if (notObtained > 0.0) {
                    "教务仍显示未获学分，请以教务修读情况为准"
                } else {
                    "教务当前未列出待修课程"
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
    loading: Boolean,
    failure: String?,
) {
    PrismSection(title = "培养方案") {
        if (failure != null) {
            Text(failure, style = footnoteStyle(), color = MaterialTheme.colorScheme.error)
        }
        if (courses.isEmpty()) {
            Text(
                if (loading) "培养方案加载中…" else "培养方案暂未获取到课程，下拉刷新重试",
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val groupByTerm = courses.any { it.suggestedTermRaw.isNotBlank() }
            // suggestedTermRaw 是父组学年学期原文；理论课与环节课程共用分组，
            // groupBy 保持首次出现顺序，混合列表中的空学期不丢弃。
            courses.groupBy { course ->
                if (groupByTerm) {
                    course.suggestedTermRaw.ifBlank { "建议学期待定" }
                } else {
                    course.category.ifBlank { "未分类" }
                }
            }.forEach { (title, group) ->
                Column {
                    // SectionHeader 自带 heading 语义，与本页各分区标题一致。
                    SectionHeader(title)
                    PrismGroupedList {
                        group.forEach { course ->
                            // 培养方案没有可靠的课程匹配依据，只展示清单，不推断已修/未修状态。
                            AcademicCourseRow(
                                title = course.name.ifBlank { course.code.ifBlank { "未命名课程" } },
                                subtitle = buildList {
                                    add("${progressCredits(course.credits).removeSuffix(".0")} 学分")
                                    add(course.category.ifBlank { "未分类" })
                                }.joinToString(" · "),
                                suggestedTermRaw = course.suggestedTermRaw,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressCreditMetric(label: String, credits: Double, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(progressCredits(credits), style = metricSmallStyle())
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
            "当前应修 ${progressCredits(currentRequired)} · " +
                "已获 ${progressCredits(category.obtainedCredits)} · " +
                "未获 ${progressCredits(category.notObtainedCredits)} 学分",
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
            contentDescription = "$label，已获 ${progressCredits(obtainedCredits)} 学分，" +
                "未获 ${progressCredits(notObtainedCredits)} 学分"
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
        subtitle = "${progressCredits(course.credits)} 学分 · $category",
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
        if (overdue) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    "必修课已过建议学期",
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

private fun progressCredits(value: Double): String = String.format(Locale.ROOT, "%.1f", value)

private fun obtainedRate(fraction: Float): String = String.format(Locale.ROOT, "%.1f%%", fraction * 100f)
