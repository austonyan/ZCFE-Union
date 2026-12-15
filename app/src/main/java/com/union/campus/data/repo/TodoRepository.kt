package com.union.campus.data.repo

import com.union.campus.core.TimeText
import com.union.campus.core.userFacingMessage
import com.union.campus.data.store.CacheTtl
import com.union.campus.data.store.SettingsStore
import com.union.campus.domain.AcademicProgressCalc
import com.union.campus.domain.AcademicProgressData
import com.union.campus.domain.ElectricBalance
import com.union.campus.domain.ElectricRoom
import com.union.campus.domain.ElectricStats
import com.union.campus.domain.EvaluationItem
import com.union.campus.domain.Exam
import com.union.campus.domain.ExamGroups
import com.union.campus.domain.LowElectricReminder
import com.union.campus.domain.LowElectricSettings
import com.union.campus.domain.SemesterCalc
import com.union.campus.domain.TodoItem
import com.union.campus.domain.TrainingCourse
import com.union.campus.domain.XxtHomeworkSnapshot
import com.union.campus.domain.classifyExams
import com.union.campus.domain.parseExamTimeRange
import com.union.campus.navigation.Screen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale

/**
 * 待办聚合：评教 / 考试倒计时 / 学业进展 / 低电费 / 学习通作业，来源各仓库最近一次落盘结果。
 *
 * 只返回 [TodoSnapshot]：待办项、加载状态和各来源错误分开表达。只有“全部来源都成功且确实
 * 没有待办”才是真空态；某来源失败时保留上一次成功快照，避免把失败显示成“暂无待办”。
 */
class TodoRepository constructor(
    private val jw: JwRepository,
    private val electric: ElectricRepository,
    private val xxt: XxtRepository,
    private val settings: SettingsStore,
) {
    /** 评教没有缓存来源，进程内记住最近一次实时结果，供未刷新的聚合复用。 */
    private var lastEvaluations: List<EvaluationItem>? = null

    /** 进程内最近一次成功快照：刷新失败时回退，避免把已显示的待办清空。 */
    private var lastGood: TodoSnapshot? = null

    private val _changes = MutableSharedFlow<Unit>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    private val nearestExamEnd = MutableStateFlow<Long?>(null)

    /** 今天页停留到考试结束时也重读缓存。改期或关提醒会取消旧计时，页面离开后停止收集。 */
    val changes: Flow<Unit> = merge(_changes, channelFlow {
        nearestExamEnd.collectLatest { end ->
            if (end != null) {
                delay(end - System.currentTimeMillis())
                send(Unit)
            }
        }
    })

    fun notifySourcesChanged() {
        _changes.tryEmit(Unit)
    }

    /**
     * 从缓存聚合待办。
     *
     * 各来源刷新策略见 [TodoSource]：
     * - 评教只有实时接口（无落盘缓存），因此 [refresh] 为 true 时才请求一次；
     * - 考试、学业进展与学习通在 [refresh] 为 true 时强制刷新一次，否则只读最近一次缓存；
     * - 电费只读缓存（余额由今天页刷新后写入同一批数据，待办随即从这批数据派生）。
     *
     * [attempted] / [failed] 只统计真正发起的请求，未绑定或只读缓存都不计。
     */
    suspend fun localTodos(
        refresh: Boolean = false,
        now: Long = System.currentTimeMillis(),
    ): TodoSnapshot {
        if (!settings.remindEnabled.first()) {
            // 提醒总开关关闭：不进入任何来源，空列表是确定的，不是“未加载”。
            nearestExamEnd.value = null
            return TodoSnapshot(updatedAt = now)
        }
        val agg = TodoAggregation()
        // 五开关只读一次，取数门控与纯函数聚合共用同一份值。
        val flags = TodoRemindFlags(
            evaluation = settings.remindEvaluation.first(),
            exam = settings.remindExam.first(),
            academicProgress = settings.remindAcademicProgress.first(),
            lowElectric = settings.remindLowElectric.first(),
            homework = settings.remindXxtHomework.first(),
        )

        // 评教：待评数（无缓存，显式刷新时实时请求；未刷新时用进程内最近一次结果）。
        // 取数编排保留在本层，计数与成项交给纯函数。
        val evaluations: List<EvaluationItem>? = if (flags.evaluation) {
            if (refresh && jw.isBound()) {
                agg.attempt(TodoSource.Evaluation) { jw.pendingEvaluations().also { lastEvaluations = it } }
            } else {
                lastEvaluations
            }
        } else null

        // 刷新失败也按当前时刻重算缓存，不能把上次选中的已结束场次捡回来。
        val exams: List<Exam> = if (flags.exam && jw.isBound()) {
            val semesterDm = readSemesterDm(now)
            val fresh = if (refresh) {
                agg.attempt(TodoSource.Exam) { jw.exams(semesterDm, forceRefresh = true) }
            } else null
            (fresh ?: agg.cached { jw.cachedExams(semesterDm) })?.exams.orEmpty()
        } else emptyList()

        // 学业进展：进展与培养方案属于同一来源；已修完整集合单独取，失败不连累前两者、也不抑制必修当前未获兜底。
        // 取数编排保留在本层；earned==null 时传空方案的口径收进纯函数。
        var progress: AcademicProgressData? = null
        var plan: List<TrainingCourse>? = null
        var earnedCourseNames: Set<String>? = null
        var currentTermIndex: Int? = null
        if (flags.academicProgress && jw.isBound()) {
            val progressAndPlan = if (refresh) {
                agg.attempt(TodoSource.Progress) {
                    jw.academicProgress(forceRefresh = true) to jw.trainingPlan(forceRefresh = true)
                }
            } else {
                agg.cached {
                    val cachedProgress = jw.cachedAcademicProgress() ?: return@cached null
                    cachedProgress to jw.cachedTrainingPlan()
                }
            }
            // 已修完整集合只服务于落后判定：取数失败时以「不可用」参与生成（不判落后），
            // 绝不把整个 Progress 源判失败而丢弃已成功的进展/方案，也不抑制必修当前未获兜底。
            earnedCourseNames = if (refresh) {
                try {
                    jw.earnedCourseNames()
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                    null
                }
            } else {
                jw.cachedEarnedCourseNames()
            }
            if (progressAndPlan != null) {
                progress = progressAndPlan.first
                plan = progressAndPlan.second
                currentTermIndex = readProgressTermIndex(refresh)
            }
        }

        // 低电费：只读缓存（今天页刷新电费后写入，待办从同一批数据派生）；已预算项由本层取好交给纯函数。
        val lowElectric: TodoItem? = if (flags.lowElectric && electric.isBound()) {
            agg.cached { electric.cachedLowElectricTodo(settings.lowElectricSettings.first(), now) }
        } else null

        // 学习通作业：缓存优先，显式刷新时同步一次（未绑定/失败都保留已有的作业项）
        val homework: XxtHomeworkSnapshot? = if (flags.homework) {
            if (refresh && xxt.isBound()) {
                agg.attempt(TodoSource.Homework) { xxt.snapshot(refresh = true) }
            } else {
                agg.cached { xxt.cached() }
            }
        } else null

        // 五源组装、成项文案与过期过滤统一交给纯函数；attempt 统计与 lastGood 回退仍留在本层。
        val result = aggregateTodos(
            TodoSourceInputs(
                evaluations = evaluations,
                exams = exams,
                progress = progress,
                plan = plan,
                earnedCourseNames = earnedCourseNames,
                currentTermIndex = currentTermIndex,
                lowElectric = lowElectric,
                homework = homework,
            ),
            flags,
            now,
        )
        nearestExamEnd.value = result.nearestExamEndMs
        val visible = result.items
        val snapshot = TodoSnapshot(
            items = visible,
            loading = false,
            attempted = agg.attempted,
            failed = agg.failed,
            errors = agg.errors,
            updatedAt = now,
        )
        // 失败但一条待办都没聚合出来时保留上一次成功快照：旧结果不因失败消失。
        val previous = lastGood
        return if (visible.isEmpty() && agg.failed > 0 && previous != null && previous.items.isNotEmpty()) {
            previous.copy(
                // 电费每次都能从当前选择的缓存得出低/正常/未知，不能因其它来源失败
                // 把另一间房或已变成未知/正常的旧低电量待办捡回来。
                // 学业进展只有本来源刷新失败时才沿用旧项；关闭开关、解绑或提醒条件消除后，
                // 不能被其它来源失败捡回来。
                items = previous.items.filterNot { item ->
                    item.source == "electric" || item.type == "exam" ||
                        (item.type == "progress" && agg.errors.none { it.source == TodoSource.Progress })
                },
                loading = false,
                attempted = agg.attempted,
                failed = agg.failed,
                errors = agg.errors,
            )
        } else {
            if (agg.failed == 0) lastGood = snapshot
            snapshot
        }
    }

    /**
     * 只读缓存聚合待办（不产生任何网络请求），供桌面小组件渲染。
     *
     * 与 [localTodos] 同一套聚合口径与提醒开关，但数据全部来自各仓库最近一次落盘缓存：
     * 考试倒计时（jw.cachedExams）、学业进展（进展 / v2 培养方案 / 已修课程名缓存）、
     * 低电费（electric.cachedRoom / cachedBalance）、
     * 学习通未交作业（xxt.cached）。评教没有缓存来源（每次实时请求教务），缓存路径不出现评教。
     * 学期代码只看本地设置：考试解不出来按月份估算；学业进展不估算，未知学期时仅按必修当前未获提示。
     */
    suspend fun cachedTodos(now: Long = System.currentTimeMillis()): TodoSnapshot {
        if (!settings.remindEnabled.first()) return TodoSnapshot(updatedAt = now)
        // 五开关只读一次供取数门控与纯函数共用；本路径的绑定差异 deliberate 保留：
        // 考试/低电费/学习通不查绑定（只读缓存），学业进展仍查 jw.isBound()，评教不取数（inputs.evaluations 留空）。
        val flags = TodoRemindFlags(
            evaluation = settings.remindEvaluation.first(),
            exam = settings.remindExam.first(),
            academicProgress = settings.remindAcademicProgress.first(),
            lowElectric = settings.remindLowElectric.first(),
            homework = settings.remindXxtHomework.first(),
        )

        var exams: List<Exam> = emptyList()
        if (flags.exam) runCatching {
            val semesterDm = readSemesterDm(now)
            exams = jw.cachedExams(semesterDm)?.exams.orEmpty()
        }

        var progress: AcademicProgressData? = null
        var plan: List<TrainingCourse>? = null
        var earnedCourseNames: Set<String>? = null
        var currentTermIndex: Int? = null
        if (flags.academicProgress && jw.isBound()) runCatching {
            // 先在块内取齐再一次性写入外层变量：块内任一读取抛错都与原实现一致地整源放弃，不留部分输入。
            val cachedProgress = jw.cachedAcademicProgress() ?: return@runCatching
            val cachedPlan = jw.cachedTrainingPlan()
            val cachedEarned = jw.cachedEarnedCourseNames()
            val cachedTermIndex = readProgressTermIndex(refresh = false)
            progress = cachedProgress
            plan = cachedPlan
            earnedCourseNames = cachedEarned
            currentTermIndex = cachedTermIndex
        }

        var lowElectric: TodoItem? = null
        if (flags.lowElectric) runCatching {
            lowElectric = electric.cachedLowElectricTodo(settings.lowElectricSettings.first(), now)
        }

        var homework: XxtHomeworkSnapshot? = null
        if (flags.homework) runCatching {
            homework = xxt.cached()
        }

        // 末段组装（评教为空、考试、学业进展、低电费、学习通与过期过滤）统一交给纯函数。
        val result = aggregateTodos(
            TodoSourceInputs(
                exams = exams,
                progress = progress,
                plan = plan,
                earnedCourseNames = earnedCourseNames,
                currentTermIndex = currentTermIndex,
                lowElectric = lowElectric,
                homework = homework,
            ),
            flags,
            now,
        )
        return TodoSnapshot(
            items = result.items,
            updatedAt = now,
        )
    }

    private suspend fun readSemesterDm(now: Long): String =
        withContext(Dispatchers.IO) {
            settings.currentSemesterDm.first().ifBlank { SemesterCalc.guessSemesterDm(now) }
        }

    /** 缓存聚合不能触发 currentSemesterDm 的联网兜底，也不拿猜测学期做落后判定。 */
    private suspend fun readProgressTermIndex(refresh: Boolean): Int? = try {
        val dm = if (refresh) jw.currentSemesterDm() else settings.currentSemesterDm.first()
        AcademicProgressCalc.termIndexFromDm(dm)
    } catch (t: Throwable) {
        if (t is CancellationException) throw t
        null
    }
}

/** 五来源提醒开关，默认全开；由编排层从设置读一次后传入纯函数，取数门控共用同一份值。 */
internal data class TodoRemindFlags(
    val evaluation: Boolean = true,
    val exam: Boolean = true,
    val academicProgress: Boolean = true,
    val lowElectric: Boolean = true,
    val homework: Boolean = true,
)

/**
 * 待办纯聚合的输入集合，只装编排层已决定好的数据：
 * - [evaluations] 为 null 表示评教不可用（无实时结果或未取数），不产出评教项；
 * - [earnedCourseNames] 为 null 表示已修完整集合不完整/不可用，不判落后（见 [aggregateTodos]）；
 * - [lowElectric] 为编排层已预算好的低电费待办项（可为 null）；
 * - [homework] 为学习通快照（null 表示无可用快照）。
 * 纯函数内不做绑定/刷新门控：两条编排路径的绑定差异 deliberate 留在编排层。
 */
internal data class TodoSourceInputs(
    val evaluations: List<EvaluationItem>? = null,
    val exams: List<Exam> = emptyList(),
    val progress: AcademicProgressData? = null,
    val plan: List<TrainingCourse>? = null,
    val earnedCourseNames: Set<String>? = null,
    val currentTermIndex: Int? = null,
    val lowElectric: TodoItem? = null,
    val homework: XxtHomeworkSnapshot? = null,
)

/** 聚合结果：已按顺序组装并做完过期过滤的待办项，及最近一场考试的结束时刻（无则 null）。 */
internal data class TodoAggregationResult(
    val items: List<TodoItem>,
    val nearestExamEndMs: Long? = null,
)

/**
 * 五源待办纯聚合，顺序与现行两条路径一致：评教→考试→学业进展→低电费→学习通→过期过滤。
 * 只消费编排层决定好的 [inputs] 与 [flags]，不在此处加绑定/刷新门控。
 */
internal fun aggregateTodos(
    inputs: TodoSourceInputs,
    flags: TodoRemindFlags = TodoRemindFlags(),
    now: Long = System.currentTimeMillis(),
): TodoAggregationResult {
    val todos = mutableListOf<TodoItem>()
    var nearestExamEndMs: Long? = null

    if (flags.evaluation) {
        val pendingCount = inputs.evaluations?.count { it.isPending } ?: 0
        if (pendingCount > 0) {
            todos += TodoItem(
                id = "evaluations",
                source = "jw",
                type = "evaluation",
                title = "$pendingCount 门课程待评",
                subtitle = "逐门确认并提交，截止时间以教务为准",
                dueText = "",
                deepLink = Screen.Evaluation.route,
            )
        }
    }

    if (flags.exam) {
        val examGroups = classifyExams(inputs.exams, now)
        nearestExamEndMs = examGroups.nearest?.range?.endMs
        examGroups.examTodo()?.let { todos += it }
    }

    if (flags.academicProgress) {
        inputs.progress?.let { progress ->
            AcademicProgressCalc.todoItem(
                progress = progress,
                // 已修集合不可用（earnedCourseNames == null）时传空方案，避免拿未知已修冒充全部未修而误报落后；
                // 但必修当前未获仍按官方汇总提示，兜底不受影响。
                plan = if (inputs.earnedCourseNames == null) emptyList() else inputs.plan.orEmpty(),
                earnedCourseNames = inputs.earnedCourseNames.orEmpty(),
                currentTermIndex = inputs.currentTermIndex,
            )?.let { todos += it }
        }
    }

    if (flags.lowElectric) {
        inputs.lowElectric?.let { todos += it }
    }

    if (flags.homework) {
        homeworkTodo(inputs.homework, now)?.let { todos += it }
    }

    val visible = todos.filterNot { isTodoExpired(it, todayOf(now), now) }
    return TodoAggregationResult(items = visible, nearestExamEndMs = nearestExamEndMs)
}

/**
 * 学习通作业折叠成一条待办：未交且截止在未来的先取三天内要交的（多条时标题带项数），
 * 否则取最近一条；没有未交作业时返回 null（明细在作业页）。
 */
internal fun homeworkTodo(
    snapshot: XxtHomeworkSnapshot?,
    now: Long = System.currentTimeMillis(),
): TodoItem? {
    val pending = snapshot?.pending.orEmpty().filter { it.deadlineAt > now }
    val soon = pending.filter { it.deadlineAt <= now + 3 * 24 * 3600_000L }
    val nearest = (if (soon.isNotEmpty()) soon else pending).minByOrNull { it.deadlineAt } ?: return null
    return TodoItem(
        id = "xxt_homework",
        source = "xxt",
        type = "homework",
        title = if (soon.size > 1) "学习通 ${soon.size} 项作业待交"
        else "学习通作业：${nearest.title}",
        // 倒计时不在仓库里烤死：页面按 deadlineAt 每分钟重算。
        subtitle = nearest.courseName,
        dueText = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA)
            .format(Date(nearest.deadlineAt)),
        deepLink = Screen.Homework.route,
        deadlineAt = nearest.deadlineAt,
    )
}

/** 低电费待办纯成项：由当前房间与同一份余额快照派生（天数预测 / 度数兜底两种文案形态）。 */
internal fun lowElectricTodo(
    room: ElectricRoom,
    balance: ElectricBalance,
    settings: LowElectricSettings,
    now: Long,
): TodoItem? {
    val reminder = ElectricStats.lowElectricReminder(
        room.roomVerify, balance, settings, now, CacheTtl.ELECTRIC_BALANCE,
    ) ?: return null
    return TodoItem(
        id = "low_electric",
        source = "electric",
        type = "lowElectric",
        title = reminder.title,
        subtitle = when (reminder) {
            is LowElectricReminder.Days -> "${room.fullName} · ${reminder.cutoff}"
            is LowElectricReminder.Kwh -> "${room.fullName} · 剩余 ${balance.kwh} 度 · ${TimeText.dateTime(now)}"
        },
        deepLink = Screen.Electric.route,
    )
}

/** 今天页和纯缓存聚合都只读当前房间的同一份余额、七日用量快照；取数后委托 [lowElectricTodo] 成项。 */
internal fun ElectricRepository.cachedLowElectricTodo(settings: LowElectricSettings, now: Long): TodoItem? {
    val room = cachedRoom() ?: return null
    val balance = cachedBalance(room.roomVerify) ?: return null
    return lowElectricTodo(room, balance, settings, now)
}

/** 两条待办路径都只展示考试页 Hero 对应的那一场。 */
internal fun ExamGroups.examTodo(): TodoItem? = nearest?.exam?.let { exam ->
    TodoItem(
        id = "exam_countdown",
        source = "jw",
        type = "exam",
        title = "考试倒计时",
        subtitle = "${exam.courseName} · ${TimeText.normalize(exam.time)}",
        deepLink = Screen.Exams.route,
    )
}

/**
 * 一次聚合的请求统计：只有真正发起的来源才进入 attempted/failed。
 * 放在独立类里是为了在聚合过程中复用带类型参数的 [attempt]。
 */
private class TodoAggregation {
    var attempted = 0
        private set
    var failed = 0
        private set
    val errors = mutableListOf<TodoSourceError>()

    /** 发起一次真实请求；异常转成来源错误，不中断其它来源。 */
    suspend fun <T> attempt(key: TodoSource, block: suspend () -> T?): T? {
        attempted++
        return runSource(key, block)
    }

    /** 只读缓存：失败也不算“请求失败”，因为它本来就没发起请求。 */
    suspend fun <T> cached(block: suspend () -> T?): T? = runSource(null, block)

    private suspend fun <T> runSource(key: TodoSource?, block: suspend () -> T?): T? = try {
        block()
    } catch (t: Throwable) {
        if (t is CancellationException) throw t
        if (key != null) {
            failed++
            errors += TodoSourceError(key, t.userFacingMessage())
        }
        null
    }
}

/** 待办来源；[policy] 声明该来源在聚合时能不能联网。 */
enum class TodoSource(val label: String, val policy: TodoRefreshPolicy) {
    Evaluation("评教", TodoRefreshPolicy.NetworkOnly),
    Exam("考试", TodoRefreshPolicy.CacheThenNetwork),
    Progress("学业进展", TodoRefreshPolicy.CacheThenNetwork),
    Homework("学习通", TodoRefreshPolicy.CacheThenNetwork),
}

/** 来源刷新策略：决定 [TodoRepository.localTodos] 是否发起真实请求。 */
enum class TodoRefreshPolicy {
    /** 只有实时接口、没有落盘缓存；仅显式刷新时请求一次。 */
    NetworkOnly,

    /** 读落盘缓存；显式刷新时强制拉一次。 */
    CacheThenNetwork,
}

/** 单个来源的失败原因；[source] 为 null 表示整个聚合过程抛出的兜底错误。 */
data class TodoSourceError(val source: TodoSource?, val message: String)

/**
 * 待办快照。
 *
 * [attempted] / [failed] 只统计真正发起的来源请求，用来区分「一个来源都没刷新」和「全部失败」。
 */
data class TodoSnapshot(
    val items: List<TodoItem> = emptyList(),
    val loading: Boolean = false,
    val attempted: Int = 0,
    val failed: Int = 0,
    val errors: List<TodoSourceError> = emptyList(),
    val updatedAt: Long = 0L,
) {
}

/**
 * 考试精确到交卷时刻，跨日也保留仍在进行的场次。其它待办优先按 [TodoItem.deadlineAt]
 * 的日期判断（当天截止的作业仍保留），没有原始截止时间时退回文本日期。
 */
internal fun isTodoExpired(
    todo: TodoItem,
    today: LocalDate = LocalDate.now(),
    now: Long = System.currentTimeMillis(),
): Boolean {
    if (todo.type == "exam") {
        val range = parseExamTimeRange(todo.subtitle.substringAfter(" · "))
        if (range != null) {
            val endDate = todayOf(range.endMs)
            return if (endDate == today) range.hasEnded(now) else endDate.isBefore(today)
        }
    }
    if (todo.deadlineAt > 0L) return todayOf(todo.deadlineAt).isBefore(today)
    val due = parseDate(todo.dueText)
    val exam = if (todo.type == "exam") parseDate(todo.subtitle) else null
    return (due != null && due.isBefore(today)) || (exam != null && exam.isBefore(today))
}

private fun todayOf(ms: Long): LocalDate =
    Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()

/** 从文本中提取 yyyy-MM-dd；解析不到返回 null（不误删无日期待办）。 */
private fun parseDate(text: String): LocalDate? {
    val m = Regex("(\\d{4})-(\\d{2})-(\\d{2})").find(text) ?: return null
    return runCatching {
        LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
    }.getOrNull()
}
