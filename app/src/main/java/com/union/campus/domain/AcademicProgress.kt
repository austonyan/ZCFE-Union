package com.union.campus.domain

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
        val earned = earnedCourseNames.map(String::trim).filter(String::isNotBlank).toSet()
        return plan.mapNotNull { course ->
            if (!course.category.contains("必修") || course.name.isBlank() || course.name.trim() in earned) return@mapNotNull null
            val term = suggestedTermIndex(course.suggestedTermRaw, gradeYearRaw) ?: return@mapNotNull null
            if (term < currentTermIndex) course to term else null
        }.sortedBy { it.second }.map { it.first }
    }

    /**
     * 今日页与缓存聚合共用。任何必修方案建议学期可解析（包括已获课程）即只走主判定，
     * 无落后返回 null，不能再被当前未获数值触发；当前学期未知/没有可解析必修方案时才退路。
     * earnedCourseNames 必须由完整有效成绩快照提供；缓存尚不完整时调用方不能拿空集合冒充。
     */
    fun todoItem(
        progress: AcademicProgressData,
        plan: List<TrainingCourse>,
        earnedCourseNames: Set<String>,
        currentTermIndex: Int?,
    ): TodoItem? {
        val hasSuggestedTerm = plan.any { course ->
            course.category.contains("必修") && suggestedTermIndex(course.suggestedTermRaw, progress.gradeYearRaw) != null
        }
        val title: String
        val subtitle: String
        if (currentTermIndex != null && hasSuggestedTerm) {
            val overdue = overduePlanCourses(plan, earnedCourseNames, currentTermIndex, progress.gradeYearRaw)
            if (overdue.isEmpty()) return null
            title = "${overdue.size} 门必修已过建议学期还没修"
            subtitle = overdue.first().name
        } else {
            val notObtained = notObtainedRequiredCredits(progress)
            if (!notObtained.isFinite() || notObtained <= 0.0) return null
            val credits = String.format(Locale.ROOT, "%.1f", notObtained).removeSuffix(".0")
            title = "必修当前未获 $credits 学分"
            subtitle = "点进学业进展页看当前修读情况"
        }
        return TodoItem(
            id = "academic_progress",
            source = "jw",
            type = "progress",
            title = title,
            subtitle = subtitle,
            deepLink = "academic-progress",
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
