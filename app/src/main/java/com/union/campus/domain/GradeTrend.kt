package com.union.campus.domain

/**
 * 跨学期成绩趋势的一个学期点。
 *
 * [gpa]/[weightedAverage] 与成绩页单学期绩点尺同口径：用 [computeGpa] 计算后数值化，
 * 返回「—」的学期记 null，不修改 [computeGpa] 的既有返回。
 * [earnedCredits] 只累计及格课程（GradeBand 优秀/良好/中等/及格）且学分可解析的学分，
 * 缺考、缓考、不及格与不可解析学分不计入，避免虚高。
 * [failed] 为 true 的缺口点没有成绩，仅用于折线上留出断点与「未加载」提示。
 */
data class SemesterGradePoint(
    val semesterDm: String,
    val label: String,
    val gpa: Double? = null,
    val weightedAverage: Double? = null,
    val earnedCredits: Double = 0.0,
    val courseCount: Int = 0,
    val hasGrades: Boolean = false,
    val failed: Boolean = false,
)

/** 趋势构建输入：某学期的展示标签与有效成绩；[data] 为 null 表示该学期取数失败。 */
data class SemesterGradeEntry(
    val semesterDm: String,
    val label: String,
    val data: GradesData? = null,
)

/**
 * 构建跨学期成绩趋势：
 * - 按 [SemesterGradeEntry.semesterDm] 升序；
 * - 成功但 0 门成绩的学期不进入趋势（未出成绩/空响应，不是「0 分」）；
 * - 取数失败的学期保留为 failed 缺口点，供折线断开与「未加载」提示；
 * - [SemesterGradePoint.courseCount] 是该学期成绩条数（含缺考/缓考），
 *   [SemesterGradePoint.earnedCredits] 只计及格且学分可解析的课程。
 */
fun buildGradeTrend(entries: List<SemesterGradeEntry>): List<SemesterGradePoint> =
    entries.asSequence()
        .filter { it.semesterDm.isNotBlank() }
        .sortedBy { it.semesterDm }
        .mapNotNull { entry ->
            val data = entry.data
            if (data == null) {
                SemesterGradePoint(
                    semesterDm = entry.semesterDm,
                    label = entry.label,
                    failed = true,
                )
            } else {
                if (data.grades.isEmpty()) return@mapNotNull null
                val summary = computeGpa(data.grades)
                SemesterGradePoint(
                    semesterDm = entry.semesterDm,
                    label = entry.label,
                    gpa = summary.gpa.toDoubleOrNull(),
                    weightedAverage = summary.weightedAverage.toDoubleOrNull(),
                    earnedCredits = earnedCreditsOf(data.grades),
                    courseCount = data.grades.size,
                    hasGrades = true,
                    failed = false,
                )
            }
        }
        .toList()

private val passingBands = setOf(
    GradeBand.Excellent,
    GradeBand.Good,
    GradeBand.Medium,
    GradeBand.Pass,
)

/** 只有及格且学分可解析的课程计入该学期已获学分。 */
private fun earnedCreditsOf(grades: List<Grade>): Double = grades.sumOf { grade ->
    if (gradeBandOf(grade.score, grade.gpa) !in passingBands) return@sumOf 0.0
    grade.credits.trim().toDoubleOrNull()
        ?.takeIf { it.isFinite() && it >= 0.0 }
        ?: 0.0
}

/**
 * 学期紧凑标签：24 秋 / 25 春 / 25 夏。
 *
 * dm 尾位约定 0=秋（当年）、1=春（次年）、2=夏（次年）；无法识别的 dm 原样返回，不猜学期。
 */
fun semesterTrendLabel(semesterDm: String): String {
    val dm = semesterDm.trim()
    val year = dm.take(4).toIntOrNull()?.takeIf { it > 0 } ?: return dm
    if (dm.length <= 4) return dm
    val shortYear = (year % 100).toString().padStart(2, '0')
    val nextShortYear = ((year + 1) % 100).toString().padStart(2, '0')
    return when (dm.last()) {
        '0' -> "$shortYear 秋"
        '1' -> "$nextShortYear 春"
        '2' -> "$nextShortYear 夏"
        else -> dm
    }
}
