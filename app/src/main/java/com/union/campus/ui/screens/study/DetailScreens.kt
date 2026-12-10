package com.union.campus.ui.screens.study

import android.content.Intent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.union.campus.UnionApplicationHolder
import com.union.campus.core.TimeText
import com.union.campus.domain.CourseCell
import com.union.campus.domain.Exam
import com.union.campus.domain.Grade
import com.union.campus.domain.assessmentText
import com.union.campus.ui.common.GoLoginButton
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
import com.union.campus.ui.prism.PrismCorner
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismIconButton
import com.union.campus.ui.prism.PrismRefreshButton
import com.union.campus.ui.prism.PrismMotion
import com.union.campus.ui.prism.PrismNoticeBanner
import com.union.campus.ui.prism.PrismNoticeTone
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.PrismSpec
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.pageTitleStyle
import com.union.campus.ui.prism.prismCourseContainer
import com.union.campus.ui.prism.prismCourseOnContainer
import com.union.campus.ui.prism.prismShape
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.subheadlineStyle
import java.time.LocalDate
import java.time.ZoneId

// ---------------- 课程详情 ----------------

/** 课程详情：课程信息、本周安排、课程说明与操作。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseDetailScreen(
    cell: CourseCell,
    onBack: () -> Unit,
    onOpenTimetable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    UnionScreenScaffold(
        title = "课程详情",
        onBack = onBack,
        modifier = modifier,
    ) { padding ->
        val messenger = LocalPrismMessenger.current
        // 只让来源色面板轻微展开，正文与操作保持稳定。
        var entered by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { entered = true }
        val motion = rememberPrismMotion()
        val enter by animateFloatAsState(
            targetValue = if (entered) 1f else 0f,
            animationSpec = motion.spec(PrismSpec.sheetIn),
            label = "course-detail-enter",
        )
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .animateContentSize(motion.tween(PrismMotion.Quick))
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PrismCard(
                modifier = Modifier.fillMaxWidth().graphicsLayer {
                    val scale = 0.98f + 0.02f * enter
                    scaleX = scale
                    scaleY = scale
                },
                containerColor = prismCourseContainer(cell.name),
                corner = PrismCorner.Xxl,
                contentPadding = PaddingValues(20.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        cell.name,
                        style = pageTitleStyle(),
                        color = prismCourseOnContainer(cell.name),
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        Icons.AutoMirrored.Rounded.MenuBook,
                        contentDescription = null,
                        tint = prismCourseOnContainer(cell.name),
                        modifier = Modifier.size(28.dp),
                    )
                }
                Spacer(Modifier.height(20.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = prismCourseOnContainer(cell.name),
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        cell.weeks.ifBlank { "周次未提供" },
                        style = subheadlineStyle(),
                        color = prismCourseOnContainer(cell.name),
                    )
                }
            }

            PrismSection(title = "上课安排") {
                PrismGroupedList {
                    PrismRow(
                        title = "上课节次",
                        subtitle = cell.sections.ifBlank { "以教务课表为准" },
                        leading = { CourseDetailIcon(Icons.Rounded.CalendarMonth, cell.name) },
                    )
                    PrismRow(
                        title = "上课地点",
                        subtitle = cell.location.ifBlank { "暂未提供" },
                        leading = { CourseDetailIcon(Icons.Rounded.MeetingRoom, cell.name) },
                    )
                    PrismRow(
                        title = "授课教师",
                        subtitle = cell.teacher.ifBlank { "暂未提供" },
                        leading = { CourseDetailIcon(Icons.Rounded.Person, cell.name) },
                    )
                }
                Text(
                    "来自教务课表",
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (cell.note.isNotBlank()) {
                PrismCard {
                    CardHeader("课程说明")
                    Spacer(Modifier.height(8.dp))
                    Text(cell.note, style = subheadlineStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            PrismButton(onClick = onOpenTimetable, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Group, null)
                Spacer(Modifier.width(8.dp))
                Text("查看课表")
            }
            PrismButton(
                filled = false,
                onClick = {
                    if (addToCalendar(cell.name, "${cell.weeks} ${cell.sections} ${cell.location}")) {
                        messenger.success("已打开日历，确认后保存日程")
                    } else {
                        messenger.error("未找到可用的日历应用，无法创建日程")
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.CalendarMonth, null)
                Spacer(Modifier.width(8.dp))
                Text("在日历中创建")
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun CourseDetailIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, courseName: String) {
    Surface(
        shape = prismShape(PrismCorner.Md),
        color = prismCourseContainer(courseName),
        contentColor = prismCourseOnContainer(courseName),
    ) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}

/** 系统日历插入（无 WRITE_CALENDAR 权限时跳转日历应用）；返回是否成功拉起。 */
fun addToCalendar(title: String, detail: String): Boolean {
    val ctx = UnionApplicationHolder.appContext ?: return false
    val intent = Intent(Intent.ACTION_INSERT).apply {
        data = android.provider.CalendarContract.Events.CONTENT_URI
        putExtra(android.provider.CalendarContract.Events.TITLE, title)
        putExtra(android.provider.CalendarContract.Events.DESCRIPTION, detail)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching { ctx.startActivity(intent) }.isSuccess
}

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
    if (range == null) return ExamCalendarResult.NeedsTime("请补填考试时间后重试")
    val location = exam.location.takeIf { it.isNotBlank() && it != "以教务通知为准" }
    val detail = "${exam.time} ${exam.location}" +
        (if (exam.seatNo.isNotBlank()) " · 座位 ${exam.seatNo}" else "")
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

// ---------------- 成绩详情 ----------------

/** 成绩详情：单门成绩与绩点解释。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GradeDetailScreen(
    grade: Grade,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = rememberPrismMotion()
    val messenger = LocalPrismMessenger.current
    UnionScreenScaffold(
        title = "成绩详情",
        onBack = onBack,
        modifier = modifier,
        actions = {
            PrismIconButton(
                icon = Icons.Outlined.Share,
                contentDescription = "复制成绩",
                onClick = {
                    val text = "${grade.courseName}：${grade.score} · ${grade.credits} 学分（学号已隐藏）— 来自 郑财校园"
                    val clipboard = UnionApplicationHolder.clipboard
                    if (clipboard == null) {
                        messenger.error("复制失败，系统剪贴板不可用")
                    } else {
                        runCatching {
                            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("union", text))
                        }.onSuccess {
                            messenger.success("成绩已复制，可粘贴分享")
                        }.onFailure {
                            messenger.error("复制失败，可重试")
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .animateContentSize(motion.tween(PrismMotion.Quick))
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PrismCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
            ) {
                Text(grade.courseName, style = pageTitleStyle(), color = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.height(4.dp))
                Text(
                    "${grade.score} · ${grade.gpa.ifBlank { "—" }} 绩点 · ${grade.credits.ifBlank { "—" }} 学分",
                    style = subheadlineStyle(),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            PrismGroupedList {
                PrismRow(title = "课程性质", subtitle = grade.category.ifBlank { "—" })
                PrismRow(title = "考核方式", subtitle = grade.assessmentText().ifBlank { "—" })
            }

            if (grade.score.toDoubleOrNull()?.let { it < 60 } == true) {
                PrismNoticeBanner(
                    title = "课程成绩低于 60 分",
                    message = "补考或重修安排见教务通知",
                    tone = PrismNoticeTone.Error,
                    icon = Icons.Rounded.Info,
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

// ---------------- 考试 ----------------

/** 考试：最近考试倒计时、全部考试、冲突提醒、加入日历。 */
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
        title = "考试",
        onBack = onBack,
        modifier = modifier,
        actions = {
            // A19/C24：顶栏常驻刷新入口，加载/刷新期间禁用重复触发。
            PrismRefreshButton(
                refreshing = refreshing,
                contentDescription = "刷新考试安排",
                enabled = !loading && !refreshing,
                onClick = onRetry,
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val conflict = findExamConflict(exams)
            if (conflict != null) {
                PrismNoticeBanner(
                    title = "冲突提醒",
                    message = "$conflict 请与教务确认",
                    tone = PrismNoticeTone.Warning,
                )
            } else if (hasUnknownExamTime(exams)) {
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
            val examsState: UiState<List<Exam>> = when {
                loading -> UiState.Loading
                currentError != null && exams.isEmpty() ->
                    UiState.Failed(currentError, isAuth = isAuth)
                exams.isEmpty() -> UiState.Empty()
                else -> UiState.Ready(exams)
            }
            val loginAction: (@Composable () -> Unit)? =
                onOpenCredentials?.let { login -> ({ GoLoginButton(onClick = login) }) }
            StateContent(
                state = examsState,
                emptyIcon = Icons.Rounded.Event,
                emptyTitle = "暂无考试安排",
                // A19：正常空态也暴露刷新入口，加载期间禁用重复触发。
                emptyAction = {
                    PrismButton(
                        onClick = onRetry,
                        enabled = !loading && !refreshing,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("刷新考试安排") }
                },
                authAction = loginAction,
                onRetry = onRetry,
            ) { currentExams ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (currentError != null) {
                        UiFailureBanner(
                            failure = UiFailure(message = currentError, isAuth = isAuth),
                            onRetry = onRetry,
                            onLogin = onOpenCredentials,
                        )
                    }
                    val first = currentExams.first()
                    PrismCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
                    ) {
                        Text(first.courseName, style = pageTitleStyle(), color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${first.time}\n${first.location}" + (if (first.seatNo.isNotBlank()) " · 座位 ${first.seatNo}" else ""),
                            style = subheadlineStyle(),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    PrismSection(title = "全部考试") {
                        PrismGroupedList {
                            exams.forEach { exam ->
                                PrismRow(
                                    title = exam.courseName,
                                    subtitle = "${TimeText.normalize(exam.time)} · ${exam.location}",
                                    leading = { IconBadge(Icons.Rounded.Event) },
                                    onClick = { onOpenExam(exam) },
                                )
                            }
                        }
                    }
                    // A20：批量创建不再连续拉起日历编辑器；日程创建收敛到单场考试详情页。
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** 考试时间段：[startMs, endMs) 的绝对毫秒区间。 */
private data class ExamTimeRange(val startMs: Long, val endMs: Long)

private val examDateRegex = Regex("""(\d{4})\D{1,3}(\d{1,2})\D{1,3}(\d{1,2})""")
private val examClockRegex = Regex("""(\d{1,2}):(\d{2})""")

/**
 * A21：解析考试时间文本为同日区间。文本里取日期 + 起止时刻（HH:mm），
 * 无法解析或缺起止时刻时返回 null（视为未知时段，跳过自动核对）。
 */
private fun parseExamTimeRange(raw: String): ExamTimeRange? {
    if (raw.isBlank() || raw.contains("待定")) return null
    val date = examDateRegex.find(raw)?.let { match ->
        runCatching {
            LocalDate.of(
                match.groupValues[1].toInt(),
                match.groupValues[2].toInt(),
                match.groupValues[3].toInt(),
            )
        }.getOrNull()
    } ?: return null
    val clocks = examClockRegex.findAll(raw).map { it.destructured }.toList()
    if (clocks.size < 2) return null
    fun toMinute(parts: MatchResult.Destructured): Int? {
        val hour = parts.component1().toIntOrNull() ?: return null
        val minute = parts.component2().toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }
    val startMinute = toMinute(clocks[0]) ?: return null
    val endMinute = toMinute(clocks[1]) ?: return null
    if (endMinute <= startMinute) return null
    val base = date.atStartOfDay(ZoneId.systemDefault())
    return ExamTimeRange(
        base.plusMinutes(startMinute.toLong()).toInstant().toEpochMilli(),
        base.plusMinutes(endMinute.toLong()).toInstant().toEpochMilli(),
    )
}

/** 存在无法解析的时段（时间待定/缺起止），自动核对会跳过这些考试。 */
fun hasUnknownExamTime(exams: List<Exam>): Boolean =
    exams.any { parseExamTimeRange(it.time) == null }

/**
 * A21：检测同日时间区间相交的考试。只比较解析出的起止时刻，重叠但文本不同的时段也能报出；
 * 无法解析的考试跳过，不参与误报。
 */
fun findExamConflict(exams: List<Exam>): String? {
    val ranges = exams.map { parseExamTimeRange(it.time) }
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
    val motion = rememberPrismMotion()
    val messenger = LocalPrismMessenger.current
    UnionScreenScaffold(
        title = "考试详情",
        onBack = onBack,
        modifier = modifier,
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .animateContentSize(motion.tween(PrismMotion.Quick))
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PrismCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
            ) {
                Text(exam.courseName, style = pageTitleStyle(), color = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.height(4.dp))
                Text("${TimeText.normalize(exam.time)}\n${exam.location}" + (if (exam.seatNo.isNotBlank()) " · 座位 ${exam.seatNo}" else ""), style = subheadlineStyle(), color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            PrismSection(title = "考试信息") {
                PrismGroupedList {
                    PrismRow(title = "考试地点", subtitle = exam.location, leading = { IconBadge(Icons.Rounded.Info) })
                    PrismRow(title = "考试性质", subtitle = exam.note.ifBlank { "以教务通知为准" }, leading = { IconBadge(Icons.Rounded.Info) })
                    PrismRow(title = "座位号", subtitle = exam.seatNo.ifBlank { "—" }, leading = { IconBadge(Icons.Rounded.Info) })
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
                Icon(Icons.Rounded.CalendarMonth, null)
                Spacer(Modifier.width(8.dp))
                Text("在日历中创建")
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
