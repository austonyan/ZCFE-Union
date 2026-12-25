package com.union.campus.ui.screens.study

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Calendar
import com.composables.icons.lucide.CalendarDays
import com.composables.icons.lucide.Hash
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.MapPin
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.union.campus.UnionApplicationHolder
import com.union.campus.core.TimeText
import com.union.campus.domain.Exam
import com.union.campus.domain.ExamGroups
import com.union.campus.domain.Grade
import com.union.campus.domain.GradeBand
import com.union.campus.domain.assessmentText
import com.union.campus.domain.classifyExams
import com.union.campus.domain.gradeBandOf
import com.union.campus.domain.isCancelled
import com.union.campus.domain.parseExamTimeRange
import com.union.campus.ui.common.GoLoginButton
import com.union.campus.ui.common.prismSharedBounds
import com.union.campus.ui.common.ScrollablePageColumn
import com.union.campus.ui.common.StateContent
import com.union.campus.ui.common.UiFailure
import com.union.campus.ui.common.UiFailureBanner
import com.union.campus.ui.common.UiState
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.prism.CardHeader
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismRefreshContainer
import com.union.campus.ui.prism.PrismNoticeBanner
import com.union.campus.ui.prism.PrismNoticeTone
import com.union.campus.ui.prism.PrismPillRadius
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.RefreshFeedbackMode
import com.union.campus.ui.prism.SkeletonCard
import com.union.campus.ui.prism.SkeletonPage
import com.union.campus.ui.prism.SkeletonRow
import com.union.campus.ui.prism.SkeletonTextLines
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.ui.prism.surfaceColorOf
import kotlinx.coroutines.delay

/** 单场考试日历插入的结果。 */
private sealed interface ExamCalendarResult {
    data object Success : ExamCalendarResult
    data object NoCalendarApp : ExamCalendarResult
    data class NeedsTime(val hint: String) : ExamCalendarResult
}

/**
 * A22：把考试日程按结构化时间与地点写入日历编辑器，避免落库默认日期。
 * 可解析时传 EXTRA_EVENT_BEGIN_TIME / EXTRA_EVENT_END_TIME 与 EVENT_LOCATION；
 * 时间无法解析时明确提示补填，不静默保存到默认日期。
 * 地点只是可选项：未公布考场（「以教务通知为准」）不该挡住整条日程，缺了就留空由用户补。
 */
private fun addExamToCalendar(exam: Exam): ExamCalendarResult {
    val ctx = UnionApplicationHolder.appContext ?: return ExamCalendarResult.NoCalendarApp
    val range = parseExamTimeRange(exam.time)
    if (range == null) return ExamCalendarResult.NeedsTime("考试时间待确认，暂不能创建日历。请返回考试安排刷新后再试。")
    val location = exam.location.takeIf { it.isNotBlank() && it != "以教务通知为准" }
    val detail = "${exam.time} ${exam.location}" +
        (if (exam.seatNo.isNotBlank()) " · 座位号 ${exam.seatNo}" else "")
    val intent = Intent(Intent.ACTION_INSERT).apply {
        data = android.provider.CalendarContract.Events.CONTENT_URI
        putExtra(android.provider.CalendarContract.Events.TITLE, exam.courseName)
        putExtra(android.provider.CalendarContract.Events.DESCRIPTION, detail)
        putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, range.startMs)
        putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, range.endMs)
        if (location != null) {
            putExtra(android.provider.CalendarContract.Events.EVENT_LOCATION, location)
        }
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return if (runCatching { ctx.startActivity(intent) }.isSuccess) {
        ExamCalendarResult.Success
    } else {
        ExamCalendarResult.NoCalendarApp
    }
}

/**
 * 详情页 Hero 卡（成绩详情/考试列表/考试详情/独立课程预览共用）：
 * 中性卡面 + 左侧 3dp primary 竖条作唯一品牌强调，标题 headline + 副行说明。
 */
@Composable
internal fun DetailHeroCard(title: String, subtitle: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    PrismCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = surfaceColorOf(SurfaceLevel.Card),
        corner = PrismShapeRole.Hero,
        contentPadding = PaddingValues(PrismSpace.CardHero),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(PrismSpace.Item),
        ) {
            // 一条 primary 竖条替代整卡高饱和填充，保留品牌感又不压低整屏。
            Box(
                Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)),
            )
            Column(Modifier.weight(1f)) {
                Text(title, style = headlineStyle(), color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() })
                Spacer(Modifier.height(4.dp))
                Text(
                    subtitle,
                    style = subheadlineStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** 考试 Hero 副行：归一化时间、地点与可选座位号，考试列表与详情共用。 */
private fun examHeroSubtitle(exam: Exam): String =
    "${TimeText.normalize(exam.time)}\n${exam.location}" +
        (if (exam.seatNo.isNotBlank()) " · 座位号 ${exam.seatNo}" else "")

// ---------------- 成绩详情 ----------------

/**
 * 成绩行与成绩详情 Hero 的共享元素 key：两端都从同一 [Grade] 派生，保证完全一致；
 * 用 courseCode + 课名 + 分数 + 学分拼出，既避免跨学期同名课串 key，也避免列表复用错位。
 */
internal fun gradeSharedKey(grade: Grade): String =
    "grade:${grade.courseCode}|${grade.courseName}|${grade.score}|${grade.credits}"

/** 成绩详情：单门成绩与绩点解释。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GradeDetailScreen(
    grade: Grade,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    UnionScreenScaffold(
        onBack = onBack,
        modifier = modifier,
    ) { padding ->
        ScrollablePageColumn(padding = padding, animateSize = true) {
            DetailHeroCard(
                title = grade.courseName,
                subtitle = "${grade.score} · ${grade.gpa.ifBlank { "—" }} 绩点 · ${grade.credits.ifBlank { "—" }} 学分",
                // 与成绩列表 GradeRow 同 key：进入/退出时边界从列表行生长到 Hero 卡。
                modifier = Modifier.prismSharedBounds(gradeSharedKey(grade)),
            )

            PrismSection(title = "成绩详情") {
                PrismGroupedList {
                    PrismRow(title = "课程性质", subtitle = grade.category.ifBlank { "—" })
                    PrismRow(title = "考核方式", subtitle = grade.assessmentText().ifBlank { "—" })
                }
            }

            if (gradeBandOf(grade.score, grade.gpa) == GradeBand.Fail) {
                PrismNoticeBanner(
                    title = "课程成绩低于 60 分",
                    message = "补考或重修安排见教务通知",
                    tone = PrismNoticeTone.Error,
                )
            }
        }
    }
}

// ---------------- 考试 ----------------

/** 考试：最近考试、备考中和已结束分组、冲突提醒、加入日历。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamsScreen(
    exams: List<Exam>,
    loading: Boolean,
    error: String?,
    isAuth: Boolean,
    onRetry: () -> Unit,
    onOpenExam: (Exam) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    refreshing: Boolean = false,
    onOpenCredentials: (() -> Unit)? = null,
) {
    UnionScreenScaffold(
        onBack = onBack,
        modifier = modifier,
        actions = {
            // A19/C24：顶栏常驻刷新入口，加载/刷新期间禁用重复触发。
            PrismRefreshButton(
                refreshing = refreshing,
                contentDescription = "刷新考试安排",
                enabled = !loading,
                onClick = onRetry,
            )
        },
    ) { padding ->
        PrismRefreshContainer(
            feedbackMode = RefreshFeedbackMode.Toolbar,
            refreshing = refreshing,
            onRefresh = onRetry,
            modifier = Modifier.padding(padding),
        ) {
        ScrollablePageColumn(padding = PaddingValues(0.dp)) {
            val groups = rememberExamGroups(exams)
            val conflict = remember(exams) { findExamConflict(exams) }
            if (conflict != null) {
                PrismNoticeBanner(
                    title = "冲突提醒",
                    message = "${conflict}请与教务确认",
                    tone = PrismNoticeTone.Warning,
                )
            } else if (groups.unknown.isNotEmpty()) {
                // A21：时间待定或无法解析的时段跳过自动核对，明确说明无法自动判断。
                PrismNoticeBanner(
                    title = "部分考试时间待定",
                    message = "无法自动核对冲突，请以教务通知为准",
                    tone = PrismNoticeTone.Info,
                )
            }

            // 加载/失败/空白/内容统一走 StateContent：骨架与内容按状态类交叉淡化（进 Quick / 退 Fast）。
            // 只有真的没有数据时才整页报错；刷新失败保留上次结果并说明。
            val currentError = error
            val examsState: UiState<ExamGroups> = when {
                loading -> UiState.Loading
                currentError != null && groups.isEmpty ->
                    UiState.Failed(currentError, isAuth = isAuth)
                groups.isEmpty -> UiState.Empty()
                else -> UiState.Ready(groups)
            }
            val loginAction: (@Composable () -> Unit)? =
                onOpenCredentials?.let { login -> ({ GoLoginButton(onClick = login) }) }
            StateContent(
                state = examsState,
                emptyIcon = Lucide.Calendar,
                emptyTitle = if (isAuth) "登录教务后查看考试安排" else "暂无考试安排",
                // A19：正常空态也暴露刷新入口，加载期间禁用重复触发。
                emptyAction = if (isAuth && loginAction != null) {
                    loginAction
                } else {
                    {
                        PrismButton(
                            onClick = onRetry,
                            enabled = !loading && !refreshing,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("刷新考试安排") }
                    }
                },
                authAction = loginAction,
                onRetry = onRetry,
                loadingContent = { ExamsSkeleton() },
            ) { currentExams ->
                Column(verticalArrangement = Arrangement.spacedBy(PrismSpace.Item)) {
                    if (currentError != null) {
                        UiFailureBanner(
                            failure = UiFailure(message = currentError, isAuth = isAuth),
                            onRetry = onRetry,
                            onLogin = onOpenCredentials,
                        )
                    }
                    val heroExam = currentExams.nearest?.exam
                    heroExam?.let { first ->
                        DetailHeroCard(
                            title = first.courseName,
                            subtitle = "${examHeroSubtitle(first)}\n查看考试详情",
                            onClick = { onOpenExam(first) },
                        )
                    }
                    // 无法确认结束的场次放在备考列表末尾供查阅，不参与最近考试的选择。
                    // Hero 已展示最近一场，列表里排除它，避免同一场考试重复出现。
                    ExamSection("备考中", currentExams.preparingRows.filter { it != heroExam }, onOpenExam)
                    ExamSection("已结束", currentExams.ended.map { it.exam }, onOpenExam)
                    // A20：批量创建不再连续拉起日历编辑器；日程创建收敛到单场考试详情页。
                }
            }
        }
        }
    }
}

/**
 * 考试页骨架：贴合 [ExamsScreen] 的 Ready 排版。
 *
 * 最近一场考试 Hero（课程名 + 时间/地点两行）→「备考中」分组头 + 两场考试 →
 * 「已结束」分组头 + 两场考试。横向边距由外层 [ScrollablePageColumn] 提供，故传 0。
 */
@Composable
private fun ExamsSkeleton() {
    SkeletonPage(horizontalPadding = 0.dp, topPadding = 8.dp) {
        // 最近考试 Hero 卡（DetailHeroCard）。
        SkeletonCard(height = 112.dp, corner = PrismShapeRole.Hero)

        // 备考中：分组头 + 两行考试（图标 + 课程名 + 时间地点）。
        SkeletonTextLines(lines = 1)
        repeat(2) {
            SkeletonRow(leading = true, lines = 2)
        }

        // 已结束：分组头 + 两行考试。
        SkeletonTextLines(lines = 1)
        repeat(2) {
            SkeletonRow(leading = true, lines = 2)
        }
    }
}

/** 停留到交卷时刻或从后台回来时，按当前时间重新分组。 */
@Composable
private fun rememberExamGroups(exams: List<Exam>): ExamGroups {
    val lifecycleOwner = LocalLifecycleOwner.current
    var now by remember(exams) { mutableLongStateOf(System.currentTimeMillis()) }
    val groups = remember(exams, now) { classifyExams(exams, now) }
    val nextEnd = groups.preparing.minOfOrNull { it.range.endMs }
    LaunchedEffect(lifecycleOwner, exams, nextEnd) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            now = System.currentTimeMillis()
            if (nextEnd != null && nextEnd > now) {
                delay(nextEnd - now)
                now = System.currentTimeMillis()
            }
        }
    }
    return groups
}

@Composable
private fun ExamSection(title: String, exams: List<Exam>, onOpenExam: (Exam) -> Unit) {
    if (exams.isEmpty()) return
    PrismSection(title = title) {
        PrismGroupedList {
            exams.forEach { exam ->
                PrismRow(
                    title = exam.courseName,
                    subtitle = "${TimeText.normalize(exam.time)} · ${exam.location}",
                    leading = { IconBadge(Lucide.Calendar) },
                    onClick = { onOpenExam(exam) },
                )
            }
        }
    }
}

/**
 * A21：检测时间区间相交的考试。只比较解析出的起止时刻，重叠但文本不同的时段也能报出；
 * 无法解析的考试跳过，不参与误报。
 */
fun findExamConflict(exams: List<Exam>): String? {
    val ranges = exams.map { if (it.isCancelled) null else parseExamTimeRange(it.time) }
    for (i in exams.indices) for (j in i + 1 until exams.size) {
        val a = ranges[i] ?: continue
        val b = ranges[j] ?: continue
        if (a.startMs < b.endMs && b.startMs < a.endMs) {
            return "「${exams[i].courseName}」与「${exams[j].courseName}」时间冲突，"
        }
    }
    return null
}

/** 考试详情：时间、地点、座位、形式与提醒。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamDetailScreen(
    exam: Exam,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val messenger = LocalPrismMessenger.current
    UnionScreenScaffold(
        onBack = onBack,
        modifier = modifier,
    ) { padding ->
        ScrollablePageColumn(padding = padding) {
            DetailHeroCard(title = exam.courseName, subtitle = examHeroSubtitle(exam))
            PrismSection(title = "考试信息") {
                PrismGroupedList {
                    PrismRow(title = "考试地点", subtitle = exam.location, leading = { IconBadge(Lucide.MapPin) })
                    PrismRow(title = "考试性质", subtitle = exam.note.ifBlank { "以教务通知为准" }, leading = { IconBadge(Lucide.Info) })
                    PrismRow(title = "座位号", subtitle = exam.seatNo.ifBlank { "—" }, leading = { IconBadge(Lucide.Hash) })
                }
            }
            PrismCard {
                CardHeader("考试待办")
                Spacer(Modifier.height(6.dp))
                Text(
                    "最近的考试会显示在今天页待办。",
                    style = subheadlineStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            PrismButton(
                onClick = {
                    // A22：单场详情按结构化时间与地点写入日历编辑器；无法解析时提示补填。
                    when (val result = addExamToCalendar(exam)) {
                        ExamCalendarResult.Success -> messenger.success("已打开日历，确认后保存日程")
                        is ExamCalendarResult.NeedsTime -> messenger.warning(result.hint)
                        ExamCalendarResult.NoCalendarApp -> messenger.error("未找到可用的日历应用，无法创建日程")
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Lucide.CalendarDays, null)
                Text("在日历中创建")
            }
        }
    }
}

/**
 * 考试详情骨架：贴合 [ExamDetailScreen] 的 Ready 排版。
 *
 * Hero（课程名 + 时间/地点）→「考试信息」分组头 + 三条字段行 →
 * 「考试待办」说明卡 → 整宽「在日历中创建」按钮。
 *
 * 本页由路由直接传入已就绪的 [Exam]，页面自身没有 Loading 分支；
 * 骨架先按页内结构备好，待页面/路由接入加载态时直接换上即可。
 */
@Composable
private fun ExamDetailSkeleton() {
    SkeletonPage(horizontalPadding = 0.dp, topPadding = 8.dp) {
        SkeletonCard(height = 112.dp, corner = PrismShapeRole.Hero)

        // 考试信息：分组头 + 地点 / 性质 / 座位号三行。
        SkeletonTextLines(lines = 1)
        repeat(3) {
            SkeletonRow(leading = true, lines = 2)
        }

        // 考试待办说明卡。
        SkeletonCard(height = 88.dp, corner = PrismShapeRole.Card)

        // 整宽日历按钮（胶囊形）。
        SkeletonCard(height = 48.dp, corner = PrismPillRadius)
    }
}
