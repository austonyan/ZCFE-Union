package com.union.campus.domain

import com.union.campus.navigation.Screen
import kotlinx.serialization.Serializable
import java.util.Locale

@Serializable
data class RemainingCourse(
    val code: String = "",
    val name: String = "",
    val credits: Double = 0.0,
    val category: String = "",
    val suggestedTermRaw: String = "",
    val raw: Map<String, String> = emptyMap(),
)

@Serializable
data class AcademicProgressCategory(
    val name: String,
    /** 官方「类别（课程环节数）」中的 kchjs 原文，不当成培养方案总门数。 */
    val courseCountRaw: String = "",
    /** dqyxxf：官方「当前应修学分」，不是毕业要求或已经修过的学分。 */
    val currentRequiredCredits: Double = 0.0,
    /** dqyhxf：官方「当前已获学分」。 */
    val obtainedCredits: Double = 0.0,
    /** dqwhxf：官方「当前未获学分」，不能据此反推毕业缺口。 */
    val notObtainedCredits: Double = 0.0,
    /** hxxdkc：当前未获学分弹窗明细，不是全部培养方案未修清单。 */
    val remainingCourses: List<RemainingCourse> = emptyList(),
)

@Serializable
data class AcademicProgressData(
    val gradeYearRaw: String = "",
    val majorRaw: String = "",
    val categories: List<AcademicProgressCategory> = emptyList(),
    val fetchedAt: Long = 0L,
)

@Serializable
data class TrainingCourse(
    /** H5 getPyfa 不提供课码；保留空串，不能与有效成绩按课码做差集。 */
    val code: String = "",
    val name: String = "",
    val credits: Double = 0.0,
    val category: String = "",
    val suggestedTermRaw: String = "",
    /** getPyfa 的 sjhj 实践环节（名称取 hjmc）为 true，llkc 理论课为 false；旧缓存无此字段时按 false 解码，随缓存刷新纠正。 */
    val isPractice: Boolean = false,
)

/** 培养方案按建议学期原文聚合的一组；termIndex 是 [AcademicProgressCalc.suggestedTermIndex] 归一化序号，未知学期为 null。 */
data class TrainingTermGroup(
    val title: String,
    val termIndex: Int?,
    val courses: List<TrainingCourse>,
)

data class OverdueInfo(val count: Int = 0, val firstCourseName: String = "")

/**
 * v3 口径：getXqjs 只呈现官方「入学以来修读情况」，不计算毕业要求/毕业缺口。
 * 官方列依次为「类别（课程环节数）」「当前应修学分」「当前已获学分」「当前未获学分」。
 * hxxdkc 在点击当前未获时展示于「还需修读学分」弹窗；空明细不等于毕业已修满。
 * 类别实测含必修/限选/任选/环节，全部动态保留；空学分由解析层记 0，不能用两列相加补应修。
 *
 * getPyfa 必须带 yhzh 映射的 userID；返回理论/实践两组，父 xq 是建议学年学期，子 kc 是课程。
 * 该接口没有课码与已修标记。本轮明确采用有效成绩及格课程名精确匹配（仅 trim，绝不模糊匹配），
 * 只派生「已过建议学期且未命中已修名称」的必修提醒，不把方案行学分之和当毕业要求。
 * 学业进展页的「已修」标记与 [AcademicProgressCalc.isEarnedTrainingCourse] 共用同一匹配规则，
 * 仅理论课打标；已获集合不可用（null）时不打任何标记，不能把未知当成未修。
 */
object AcademicProgressCalc {
    fun currentRequiredCredits(cat: AcademicProgressCategory): Double = cat.currentRequiredCredits

    fun obtainedFraction(cat: AcademicProgressCategory): Float {
        val required = currentRequiredCredits(cat)
        if (!required.isFinite() || required <= 0.0 || !cat.obtainedCredits.isFinite()) return 0f
        return (cat.obtainedCredits / required).coerceIn(0.0, 1.0).toFloat()
    }

    fun totalObtained(data: AcademicProgressData): Double = data.categories.sumOf { it.obtainedCredits }

    fun totalCurrentRequired(data: AcademicProgressData): Double = data.categories.sumOf(::currentRequiredCredits)

    /**
     * dm 尾位仍为 0=秋、1=春、2=夏；所有比较统一用 year * 3 + term 三槽序号。
     * 不能再乘 2：同学年夏季 2 会与下一学年秋季 0 碰撞。序号只是内部比较值，不是 dm。
     */
    fun termIndexFromDm(dm: String): Int? {
        val text = normalizeTerm(dm)
        val compact = compactDm.matchEntire(text) ?: extendedDm.matchEntire(text) ?: return null
        val year = compact.groupValues[1].toInt()
        if (year <= 0) return null
        return year * 3 + compact.groupValues.last().toInt()
    }

    /**
     * 绝对形式中紧凑 dm 尾位是 0/1/2，官方父 xq 的第一/二/三学期是自然序号 1/2/3，
     * 分别落入同一学年的秋/春/夏槽，最终统一 year * 3 + slot。
     * 相对「第X学期」须有 zxnj 入学学年：第1/2/3学期是入学年秋/春/夏，
     * 第4学期是次年秋，以 (X-1)/3 与 (X-1)%3 换算；无基年、裸序数或大二上不猜。
     * 这采用教务每学年三槽，而非通常的两学期算法，避免夏季/次年秋的序号碰撞。
     */
    fun suggestedTermIndex(raw: String, gradeYearRaw: String = ""): Int? {
        val text = normalizeTerm(raw)
        termIndexFromDm(text)?.let { return it }
        relativeTerm.matchEntire(text)?.let { match ->
            val year = normalizeTerm(gradeYearRaw).takeIf { Regex("\\d{4}").matches(it) }
                ?.toIntOrNull()?.takeIf { it > 0 } ?: return null
            val number = naturalNumber(match.groupValues[1])?.takeIf { it in 1..99 } ?: return null
            return (year + (number - 1) / 3) * 3 + (number - 1) % 3
        }
        val match = yearRangeTerm.matchEntire(text) ?: yearTerm.matchEntire(text) ?: return null
        val year = match.groupValues[1].toInt()
        if (year <= 0) return null
        if (match.groupValues.size == 4 && match.groupValues[2].toInt() != year + 1) return null
        val term = when (match.groupValues.last()) {
            "0", "1", "一", "上", "秋", "秋季" -> 0
            "2", "二", "下", "春", "春季" -> 1
            "3", "三", "夏", "夏季" -> 2
            else -> return null
        }
        return year * 3 + term
    }

    /** 仅供当前未获明细的展示；培养方案提醒使用 [overduePlanCourses]，不以 hxxdkc 冒充方案。 */
    fun isOverdue(
        course: RemainingCourse,
        parentCategory: String,
        currentTermIndex: Int,
        gradeYearRaw: String = "",
    ): Boolean {
        val category = course.category.ifBlank { parentCategory }
        if (!category.contains("必修")) return false
        val suggested = suggestedTermIndex(course.suggestedTermRaw, gradeYearRaw) ?: return false
        return suggested < currentTermIndex
    }

    /** firstCourseName 取建议学期最早的落后必修；同学期保持上游顺序。 */
    fun overdueRequired(data: AcademicProgressData, currentTermIndex: Int): OverdueInfo {
        val overdue = data.categories.flatMap { category ->
            category.remainingCourses.filter { isOverdue(it, category.name, currentTermIndex, data.gradeYearRaw) }
        }
        val first = overdue.minByOrNull { suggestedTermIndex(it.suggestedTermRaw, data.gradeYearRaw) ?: Int.MAX_VALUE }
        return OverdueInfo(overdue.size, first?.name.orEmpty())
    }

    fun notObtainedRequiredCredits(data: AcademicProgressData): Double = data.categories
        .filter { it.name.contains("必修") }
        .sumOf { it.notObtainedCredits }

    /**
     * 课程类别须自身含「必修」；实践 hjlb 未写必修时不能因其属于实践组就计入。
     * 返回按建议学期由早到晚的未获必修，同学期保留方案顺序；名称只去首尾空白后精确匹配。
     */
    fun overduePlanCourses(
        plan: List<TrainingCourse>,
        earnedCourseNames: Set<String>,
        currentTermIndex: Int,
        gradeYearRaw: String = "",
    ): List<TrainingCourse> {
        val earned = normalizedEarnedCourseNames(earnedCourseNames)
        return plan.mapNotNull { course ->
            if (!course.category.contains("必修") || course.name.isBlank() || course.name.trim() in earned) return@mapNotNull null
            val term = suggestedTermIndex(course.suggestedTermRaw, gradeYearRaw) ?: return@mapNotNull null
            if (term < currentTermIndex) course to term else null
        }.sortedBy { it.second }.map { it.first }
    }

    /** 已获课程名归一化：只去首尾空白后精确比较，空名剔除；与 [overduePlanCourses] 共用同一口径。 */
    fun normalizedEarnedCourseNames(earnedCourseNames: Set<String>): Set<String> =
        earnedCourseNames.map(String::trim).filter(String::isNotBlank).toSet()

    /**
     * 培养方案「已修」标记判定：仅理论课按名称 trim 后精确命中已获集合时为 true。
     * 实践环节不打标：其完成情况在教务侧以环节类别学分呈现，环节名（hjmc）与成绩课程名
     * 并非同一命名域，名称相等不足以断言环节已完成（[overduePlanCourses] 对必修环节的
     * 已获过滤是待办提醒的保守口径，与此处肯定标记的证据要求不同）。
     * [earnedCourseNames] 为 null 表示成绩快照不可用或不完整，此时一律 false，
     * 不能把未知集合冒充成未修；空名课程同样不匹配。
     */
    fun isEarnedTrainingCourse(course: TrainingCourse, earnedCourseNames: Set<String>?): Boolean {
        if (course.isPractice || earnedCourseNames == null) return false
        val name = course.name.trim()
        if (name.isBlank()) return false
        return name in normalizedEarnedCourseNames(earnedCourseNames)
    }

    /** 一组课程中打「已修」标记的数量，与逐行 [isEarnedTrainingCourse] 同一匹配结果；成绩不可用时为 0（调用方据 null 隐藏计数）。 */
    fun earnedTrainingCourseCount(courses: List<TrainingCourse>, earnedCourseNames: Set<String>?): Int {
        if (earnedCourseNames == null) return 0
        val earned = normalizedEarnedCourseNames(earnedCourseNames)
        return courses.count { course ->
            !course.isPractice && course.name.isNotBlank() && course.name.trim() in earned
        }
    }

    /**
     * 一组课程中理论课（非实践环节）总数，与 [earnedTrainingCourseCount] 分子同口径（仅 !isPractice）。
     * 抽屉「已修 X/Y」的分母必须用它，不能用 `courses.size` 把实践环节计入，否则比例永不达标。
     */
    fun theoryCourseCount(courses: List<TrainingCourse>): Int = courses.count { !it.isPractice }

    /**
     * 按建议学期原文分组（父组学年学期原文，空学期归「建议学期待定」，与页面既有分组一致），
     * 按归一化学期序号升序；序号无法归一的组排在已知组之后，同学期保持首次出现顺序。
     */
    fun trainingTermGroups(
        courses: List<TrainingCourse>,
        gradeYearRaw: String = "",
    ): List<TrainingTermGroup> {
        if (courses.isEmpty()) return emptyList()
        return courses.groupBy { course ->
            course.suggestedTermRaw.ifBlank { "建议学期待定" }
        }.entries.map { (title, group) ->
            TrainingTermGroup(
                title = title,
                termIndex = suggestedTermIndex(title, gradeYearRaw),
                courses = group,
            )
        }.sortedBy { it.termIndex ?: Int.MAX_VALUE }
    }

    /**
     * 默认展示学期：优先当前学期（页面已有的 termIndexFromDm 归一化结果）在组内的那一组；
     * 当前学期不在组内时取不超过当前学期的最近一组，全为未来学期时取最早一组；
     * 当前学期未知、或各组序号都无法归一时取排序后第一组。不借用年级推测任何学期。
     */
    fun defaultTrainingTermTitle(groups: List<TrainingTermGroup>, currentTermIndex: Int?): String? {
        if (groups.isEmpty()) return null
        if (currentTermIndex != null) {
            groups.firstOrNull { it.termIndex == currentTermIndex }?.let { return it.title }
            groups.filter { it.termIndex != null && it.termIndex < currentTermIndex }
                .maxByOrNull { it.termIndex!! }?.let { return it.title }
            groups.filter { it.termIndex != null && it.termIndex > currentTermIndex }
                .minByOrNull { it.termIndex!! }?.let { return it.title }
        }
        return groups.first().title
    }

    /**
     * 今日页与缓存聚合共用。有落后必修时优先提示；否则仅在必修当前未获学分（dqwhxf）> 0 时提示。
     * 当前未获只取官方必修类别汇总，不从培养方案或未获明细反推，避免把未来课程算进当前未获。
     * earnedCourseNames 必须由完整有效成绩快照提供；缓存尚不完整时调用方不能拿空集合冒充。
     */
    fun todoItem(
        progress: AcademicProgressData,
        plan: List<TrainingCourse>,
        earnedCourseNames: Set<String>,
        currentTermIndex: Int?,
    ): TodoItem? {
        val overdue = currentTermIndex?.let {
            overduePlanCourses(plan, earnedCourseNames, it, progress.gradeYearRaw)
        }.orEmpty()
        val title: String
        val subtitle: String
        if (overdue.isNotEmpty()) {
            title = "${overdue.size} 门必修已过建议学期未修"
            subtitle = overdue.first().name
        } else {
            val notObtained = notObtainedRequiredCredits(progress)
            if (!notObtained.isFinite() || notObtained <= 0.0) return null
            val credits = String.format(Locale.ROOT, "%.1f", notObtained).removeSuffix(".0")
            title = "必修当前未获 $credits 学分"
            subtitle = "查看学业进展"
        }
        return TodoItem(
            id = "academic_progress",
            source = "jw",
            type = "progress",
            title = title,
            subtitle = subtitle,
            deepLink = Screen.Progress.route,
        )
    }

    private fun normalizeTerm(raw: String): String = raw.trim()
        .replace(Regex("[\\s\\u3000]+"), "")
        .replace('－', '-').replace('—', '-').replace('–', '-')

    private val compactDm = Regex("^(\\d{4})([012])$")
    private val extendedDm = Regex("^(\\d{4})\\d{4}([012])$")
    private val yearRangeTerm = Regex("^(\\d{4})[-/](\\d{4})(?:学年度?)?(?:[-/]|第)?([0123一二三上下]|秋季?|春季?|夏季?)(?:学期)?$")
    private val yearTerm = Regex("^(\\d{4})(?:学年度?|年|[-/])(?:第)?([0123一二三上下]|秋季?|春季?|夏季?)(?:学期)?$")
    private val relativeTerm = Regex("^第([0-9一二三四五六七八九十]+)学期$")

    private fun naturalNumber(raw: String): Int? {
        raw.toIntOrNull()?.let { return it }
        fun digit(text: String) = when (text) {
            "一" -> 1
            "二" -> 2
            "三" -> 3
            "四" -> 4
            "五" -> 5
            "六" -> 6
            "七" -> 7
            "八" -> 8
            "九" -> 9
            else -> null
        }
        if (raw == "十") return 10
        if ('十' !in raw) return digit(raw)
        val parts = raw.split('十')
        if (parts.size != 2) return null
        val tens = if (parts[0].isEmpty()) 1 else digit(parts[0]) ?: return null
        val units = if (parts[1].isEmpty()) 0 else digit(parts[1]) ?: return null
        return tens * 10 + units
    }
}

/** 学分展示：一位小数并去掉尾零（12.0 显示为 12），成绩页与学业进展页共用同一口径。 */
fun formatCredits(value: Double): String = when {
    !value.isFinite() -> "—"
    kotlin.math.abs(value) >= 1e6 -> String.format(Locale.ROOT, "%.1e", value)
    else -> String.format(Locale.ROOT, "%.1f", value).removeSuffix(".0").let { if (it == "-0") "0" else it }
}
