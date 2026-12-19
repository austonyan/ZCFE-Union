package com.union.campus.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.union.campus.R

// MiSans VF 可变字体（小米 MiSans，免费商用，见 docs/reference/misans-license.txt）。
// 子集见 app/src/main/res/font/misans_vf.ttf：仅保留 wght 轴（400–700）与工程所需字符，
// 无 opsz 轴，故只设置 weight；权重档 400/500/600/650/700 与 Prism 字阶一一对应。
private fun misansFont(weight: Int): Font = Font(
    resId = R.font.misans_vf,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

private val MiSansFamily = FontFamily(
    misansFont(400),
    misansFont(500),
    misansFont(600),
    misansFont(650),
    misansFont(700),
)

// M3 Expressive 的 emphasized 样式 ≈ 标题/按钮/标签用更粗字重（600），正文用常规字重
private fun TextStyle.emphasized(weight: Int = 600) = copy(
    fontFamily = MiSansFamily,
    fontWeight = FontWeight(weight),
)

private fun TextStyle.regular() = copy(
    fontFamily = MiSansFamily,
    fontWeight = FontWeight(400),
)

/** 统一改写尺寸，避免每个样式函数各自 `.copy(fontSize = …)`。 */
private fun TextStyle.sized(size: Float, lineHeight: Float, weight: Int) = copy(
    fontFamily = MiSansFamily,
    fontWeight = FontWeight(weight),
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
)

private val Defaults = Typography()

/**
 * Prism 字阶（iOS Dynamic Type 档 × MiSans VF）。
 *
 * 尺寸全部只在 [PrismType] 定义一次；`PrismTokens` 里的 `pageTitleStyle` 等只是语义别名，
 * 页面层不再出现 `copy(fontSize = …)`，改字号只改这里。
 * 页面层只许用 Prism 别名（PrismTokens 的语义函数）；M3 字阶 [UnionTypography] 仅供原生组件内部，页面不得直用。
 */
object PrismType {
    /** 页面标题 32/38 w700：CJK 大标题收紧字距（−0.3sp），更像现代杂志式版面。 */
    val PageTitle = Defaults.headlineSmall.sized(32f, 38f, 700).copy(letterSpacing = (-0.3).sp)

    /** 分组头/卡片头 18/24 w600：与正文 17/22 拉开一档，页内层级更清楚。 */
    val SectionTitle = Defaults.titleMedium.sized(18f, 24f, 600)

    /** 列表标题 17/22 w400 */
    val ListTitle = Defaults.bodyLarge.sized(17f, 22f, 400)

    /** 列表副标题/正文 15/20 w400 */
    val Subhead = Defaults.bodyMedium.sized(15f, 20f, 400)

    /** 长文阅读 16/26 w400：通知正文、协议等连续段落，行高留足久读空间。 */
    val Reading = Defaults.bodyLarge.sized(16f, 26f, 400)

    /** footer 13/18 w400 */
    val Footnote = Defaults.bodySmall.sized(13f, 18f, 400)

    /** 导航/chip 12/16 w600 */
    val Caption = Defaults.labelMedium.sized(12f, 16f, 600)

    /** 按钮标签 15/20 w600 */
    val ButtonLabel = Defaults.labelLarge.sized(15f, 20f, 600)

    /** 最小注记 11/14 w500 */
    val Caption2 = Defaults.labelSmall.sized(11f, 14f, 500)

    /** 底部导航标签 11/14 w600 */
    val DockLabel = Defaults.labelSmall.sized(11f, 14f, 600)

    /** 列表标题强调 17/22 w600（提示条标题、明细金额） */
    val BodyEmphasized = Defaults.bodyLarge.sized(17f, 22f, 600)

    /** 分段控件选中标签 12/16 w700：与未选档的字重差即状态语法 */
    val SegmentLabelSelected = Defaults.labelMedium.sized(12f, 16f, 700)

    /** 分段控件未选标签 12/16 w500 */
    val SegmentLabelUnselected = Defaults.labelMedium.sized(12f, 16f, 500)

    /** 仪表盘大数字 40/44 w700（负字距，四位数不散） */
    val Display = Defaults.displayMedium.sized(40f, 44f, 700).copy(letterSpacing = (-0.5).sp)

    /** 指标主数字 36/42 w700（负字距，单位缩到脚注后数字才"立"得住） */
    val Metric = Defaults.headlineSmall.sized(36f, 42f, 700).copy(letterSpacing = (-0.4).sp)

    /** 指标次数字 24/28 w700 */
    val MetricCompact = Defaults.titleLarge.sized(24f, 28f, 700).copy(letterSpacing = (-0.3).sp)

    /** 指标小数字 20/24 w600 */
    val MetricSmall = Defaults.titleMedium.sized(20f, 24f, 600)

    /** 对话框标题 24/32 w600：对齐 M3 Headline Small，保留 Prism 字重。 */
    val DialogHeadline = Defaults.headlineSmall.sized(24f, 32f, 600)

    /** 详情页顶栏标题 20/26 w600：比分组头大一档、比页面大标题小一档。 */
    val DetailBarTitle = Defaults.titleLarge.sized(20f, 26f, 600)

    /** 对话框正文 14/20 w400：对齐 M3 Body Medium。 */
    val DialogBody = Defaults.bodyMedium.sized(14f, 20f, 400)

    /** 课程浮卡标题 20/28 w650：独立于页面标题与确认框标题。 */
    val CourseInfoTitle = Defaults.titleLarge.sized(20f, 28f, 650)

    /** 课程浮卡时段 14/21 w600，等宽数字。 */
    val CourseInfoTime = Defaults.labelLarge.sized(14f, 21f, 600)
        .copy(fontFeatureSettings = "tnum")

    /** 课程浮卡字段标签 12/18 w400，值沿用 Subhead。 */
    val CourseInfoLabel = Defaults.labelMedium.sized(12f, 18f, 400)
}

val UnionTypography = Typography(
    displayLarge = Defaults.displayLarge.emphasized(),
    displayMedium = Defaults.displayMedium.emphasized(),
    displaySmall = Defaults.displaySmall.emphasized(),
    headlineLarge = Defaults.headlineLarge.emphasized(),
    headlineMedium = Defaults.headlineMedium.emphasized(),
    headlineSmall = Defaults.headlineSmall.emphasized(),
    titleLarge = Defaults.titleLarge.emphasized(),
    titleMedium = Defaults.titleMedium.emphasized(),
    titleSmall = Defaults.titleSmall.emphasized(),
    bodyLarge = Defaults.bodyLarge.regular(),
    bodyMedium = Defaults.bodyMedium.regular(),
    bodySmall = Defaults.bodySmall.regular(),
    labelLarge = Defaults.labelLarge.emphasized(),
    labelMedium = Defaults.labelMedium.emphasized(500),
    labelSmall = Defaults.labelSmall.emphasized(500),
)
