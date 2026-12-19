package com.union.campus.ui.prism

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

import com.union.campus.ui.theme.PrismType

/**
 * Prism 设计令牌：页面层不再自造字号、透明度与间距。
 *
 * 节奏：页面 16 / 区间 28 / 区内 12；分组头 T24 B8。
 * 间距阶梯：所有直写 dp 只能落在 2/4/6/8/10/12/16/20/24 阶梯内（标题到副文统一 4dp）；
 * 页面级 ≥12dp 的间距强制走令牌（[PrismSpace] 各档），小间距直写须在阶梯内。
 * 图标-文字横距三档语义：徽标/行内动作 4-6、标准图文 8、标题引用 12。
 * 透明度只用于非文字元素（分隔线 / 描边 / 容器底 / 骨架 / 图表网格与柱体）。
 * 文字不再叠第二层 alpha：次要文字走 [prismTextMuted]（onSurfaceVariant 1.0），
 * 第三层注记走 [prismTextFaint]（只压一档 0.85，仍 ≥4.5:1）。
 */

object PrismSpace {
    /** 页面左右边距。 */
    val Page = 16.dp

    /** 区间内部（分组头之后、卡片之间）的间距。 */
    val Item = 12.dp

    /** 标准卡内边距。 */
    val Card = 16.dp

    /** Hero 卡（大容器/主卡）内边距。仅 Hero 大卡使用，标准卡走 [Card]。 */
    val CardHero = 20.dp

    /** 课程信息浮卡纵向内距：经预览确认的 18dp 例外，横向仍走 [Card]。 */
    val CourseInfoVertical = 18.dp

    /** 紧凑卡内边距。仅地基内指标紧凑卡与提示条横边距使用，页面不得使用。 */
    val CardCompact = 14.dp

    /** 分组头：上 24 / 下 8。 */
    val SectionHeaderTop = 24.dp
    val SectionHeaderBottom = 8.dp

    /** 页面底部留白。 */
    val Bottom = 24.dp

    /** 列表行左右内边距。 */
    val RowHorizontal = 16.dp
}

object PrismAlpha {
    /** 旧提示档位：文字层请改用 [prismTextFaint]；这里保留给图表网格/柱体等非文字用途。 */
    const val Hint = 0.55f

    /**
     * 第三层文字（注记、轴标签）的唯一 alpha：压在 onSurfaceVariant 上的一层。
     * 实测亮色 9 套预设最差 5.21:1（surfaceContainerHigh）/ 6.02:1（纯白），暗色 ≥6.80:1。
     */
    const val Faint = 0.85f

    /** 禁用。 */
    const val Disabled = 0.38f

    /** 分隔线（旧值，渐变/遮罩类仍可用）。 */
    const val Divider = 0.14f

    /** 列表分隔线：深色下 0.14 会发白，统一降到 0.10。 */
    const val DividerSoft = 0.10f

    /** 浅色底（chip、徽标容器）。 */
    const val ContainerTint = 0.14f

    /** 描边、极弱分隔。 */
    const val Border = 0.08f

    /** 卡片边缘描边（亮色压边专用，见 PrismEdge）。 */
    const val BorderStrong = 0.30f

    /** GPA 尺三段色带（非文字图表，由浅到深）。 */
    const val ChartBandLow = 0.06f
    const val ChartBandMid = 0.09f
    const val ChartBandHigh = 0.12f

    /** 滚轮中央选中带底色（非文字）。 */
    const val WheelSelectionBand = 0.5f

    /** 开关/滑杆未选中轨道。 */
    const val Track = 0.12f

    /** 骨架屏。 */
    const val Skeleton = 0.06f
    const val SkeletonHighlight = 0.11f

    /** 弹层遮罩。 */
    const val ScrimLight = 0.20f
    const val ScrimDark = 0.48f

    /** 课程标题渐隐色带（非文字）：亮/暗分别取课程前景色的 22% / 18%。 */
    const val CourseTitleBandLight = 0.22f
    const val CourseTitleBandDark = 0.18f

    /** 弹层把手。 */
    const val Grip = 0.60f

    /** 按压 ink / tint（交互层，不是文字层级）。 */
    const val PressInk = 0.10f
    const val PressTint = 0.25f
    const val PressLift = 0.20f

    /** 指针悬停 / 键盘聚焦的状态叠加（弱于按压，保证外接键盘与鼠标也有反馈）。 */
    const val Hover = 0.06f
    const val Focus = 0.12f
}

/**
 * 材质阴影令牌（Tier 1 Prism 材质核心）。
 *
 * 阴影是"静态材质"而不是逐帧动画：半径/偏移固定，只随亮/暗主题切换透明度。
 * 亮色用两层落影（大范围环境影 + 贴地紧影）把卡片从页面抬起；
 * 暗色落影更重，并叠一条内阴影顶边高光，模拟受光边；
 * [InsetAlpha] 供内嵌/未选中控件做"凹槽"感。
 *
 * 具体颜色在 [PrismShadow] 修饰符里从 `MaterialTheme.colorScheme.shadow` 取，
 * 这样动态取色与暗色预设都能参与，而不是固定黑/白 alpha。
 */
object PrismShadow {
    /** 环境阴影：大范围、低密度，撑起悬浮层次。 */
    val AmbientRadius = 24.dp
    val AmbientSpread = 0.dp
    val AmbientOffsetY = 10.dp
    const val AmbientAlphaLight = 0.10f
    const val AmbientAlphaDark = 0.55f

    /** 贴地阴影：小范围、紧贴底面，让卡片"坐"在页面上。 */
    val GroundedRadius = 6.dp
    val GroundedSpread = 0.dp
    val GroundedOffsetY = 2.dp
    const val GroundedAlphaLight = 0.10f
    const val GroundedAlphaDark = 0.40f

    /** 暗色顶边高光：内阴影从顶缘向下压，形成受光边。 */
    val EdgeHighlightRadius = 1.dp
    val EdgeHighlightSpread = 0.dp
    val EdgeHighlightOffsetY = 1.dp
    const val EdgeHighlightAlphaLight = 0.24f
    const val EdgeHighlightAlphaDark = 0.14f

    /** 内凹阴影：沿内缘压一圈，制造"陷进页面"的凹槽感（未选分段、内嵌控件）。 */
    val InsetRadius = 8.dp
    val InsetSpread = 0.dp
    val InsetOffsetY = 2.dp
    const val InsetAlphaLight = 0.06f
    const val InsetAlphaDark = 0.35f

    /** 浮层（Dock / Sheet / Dialog）在基准上额外放大的落影。 */
    val FloatingAmbientRadius = 32.dp
    val FloatingAmbientOffsetY = 16.dp
    const val FloatingExtraAlphaLight = 0.08f
    const val FloatingExtraAlphaDark = 0.55f

    /** 控制件（按钮/分段）比卡片更小的落影半径与偏移。 */
    val ControlAmbientRadius = 16.dp
    val ControlAmbientOffsetY = 6.dp
    val ControlGroundedRadius = 4.dp
    val ControlGroundedOffsetY = 1.dp
}

object PrismIconSize {
    val Toolbar: Dp = 24.dp
    val Row: Dp = 24.dp
    val Card: Dp = 20.dp
    val Dock: Dp = 28.dp
    val Badge: Dp = 24.dp
    val Chevron: Dp = 18.dp

    /** 小号图标（紧凑指标卡内联图标，16dp）。 */
    val Small: Dp = 16.dp
}

/** 页面标题（32/38 w700）。尺寸定义在 [PrismType.PageTitle]，此处仅作语义别名。 */
@Composable
fun pageTitleStyle(): TextStyle = PrismType.PageTitle

/** 分组头/卡片头（18/24 w600）。 */
@Composable
fun headlineStyle(): TextStyle = PrismType.SectionTitle

/** 详情页顶栏标题（20/26 w600）。 */
@Composable
fun detailBarTitleStyle(): TextStyle = PrismType.DetailBarTitle

/** 对话框标题（M3 Headline Small 24/32，保留 Prism w600 字重）。 */
@Composable
fun dialogHeadlineStyle(): TextStyle = PrismType.DialogHeadline

/** 对话框正文（M3 Body Medium 14/20）。 */
@Composable
fun dialogBodyStyle(): TextStyle = PrismType.DialogBody

/** 课程信息浮卡标题（20/28 w650）。 */
@Composable
fun courseInfoTitleStyle(): TextStyle = PrismType.CourseInfoTitle

/** 课程信息浮卡时段（14/21 w600，等宽数字）。 */
@Composable
fun courseInfoTimeStyle(): TextStyle = PrismType.CourseInfoTime

/** 课程信息浮卡字段标签（12/18 w400）。 */
@Composable
fun courseInfoLabelStyle(): TextStyle = PrismType.CourseInfoLabel

/** 列表标题（17/22 w400）。 */
@Composable
fun bodyStyle(): TextStyle = PrismType.ListTitle

/** 列表标题强调档（17/22 w600）：提示条标题、明细金额等需与行标题区分处。 */
@Composable
fun bodyEmphasizedStyle(): TextStyle = PrismType.BodyEmphasized

/** 列表副标题/正文（15/20）。 */
@Composable
fun subheadlineStyle(): TextStyle = PrismType.Subhead

/** 长文正文（16/26）：通知、协议等连续段落，比列表副标题更适合久读。 */
@Composable
fun readingStyle(): TextStyle = PrismType.Reading

/** footer（13/18）。 */
@Composable
fun footnoteStyle(): TextStyle = PrismType.Footnote

/** 导航/chip（12/16 w600）。 */
@Composable
fun caption1Style(): TextStyle = PrismType.Caption

/** 按钮标签（15/20 w600）；按钮内文字统一用这一档，窄按钮也不换行。 */
@Composable
fun buttonLabelStyle(): TextStyle = PrismType.ButtonLabel

/** 底部导航栏标签（11/14 w600）：Caption2 规格，比 caption1 再小一档，5 个 tab 才能并排放下。 */
@Composable
fun dockLabelStyle(): TextStyle = PrismType.DockLabel

/** 最小注记（11/14 w500），不再出现 8/9sp。 */
@Composable
fun caption2Style(): TextStyle = PrismType.Caption2

/** 仪表盘大数字（40/44 w700，等宽数字）。 */
@Composable
fun displayStyle(): TextStyle = PrismType.Display.copy(fontFeatureSettings = "tnum")

/** 指标主数字（36/42 w700，等宽数字）。 */
@Composable
fun metricStyle(): TextStyle = PrismType.Metric.copy(fontFeatureSettings = "tnum")

/** 指标次数字（双列卡，24/28 w700，等宽数字）。 */
@Composable
fun metricCompactStyle(): TextStyle = PrismType.MetricCompact.copy(fontFeatureSettings = "tnum")

/** 指标小数字（卡片内联，20/24 w600，等宽数字）。 */
@Composable
fun metricSmallStyle(): TextStyle = PrismType.MetricSmall.copy(fontFeatureSettings = "tnum")


/** 页面/卡片使用的形状：参数为 dp，内部按 density 换算，避免再次漏乘。 */
@Composable
fun prismShape(radius: Float, smoothing: Float = PrismSmoothing): PrismShape {
    val density = LocalDensity.current.density
    return remember(radius, smoothing, density) { PrismShape(radius * density, smoothing) }
}

/**
 * 供 `MaterialTheme(shapes = ...)` 使用：M3 原生组件（Button / Card / Chip / Slider / Menu）
 * 采用官方形状角色的单调映射，避免"Chip 比 Card 更圆"这类角色错配。
 *
 * 这些值只喂给原生 M3 组件；Prism 自绘组件仍走 [prismShape] 的品牌连续圆角
 * （卡 20 / 主卡 28 / 对话框 34 / sheet 38 等），两种体系互不影响。
 */
val PrismMaterialShapes: Shapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/** 统一的透明度入口：页面不再直接写 copy(alpha = …)。 */
fun Color.withAlpha(value: Float): Color = copy(alpha = value)

/**
 * 语义化次要文字色：只用一层，不再叠 alpha。
 *
 * 页面/卡片上直接用 [MaterialTheme.colorScheme.onSurfaceVariant]（1.0）。该令牌本身
 * 已按对比度校准：亮色默认主题在 surfaceContainerHigh(#E1EAEA) 上 9.14:1、
 * surfaceContainerLowest(#FFFFFF) 上 11.19:1；9 套预设最差 7.58 / 9.30。
 * 旧写法再乘 0.72 会掉到 3.81–4.32:1，这就是要修的双重压暗。
 *
 * 彩色容器（primaryContainer 等）传入配套的内容色 [base]（onXContainer）：原样返回。
 * onXContainer/container 已由色板按 ≥4.5:1 配对，再乘 alpha 反而掉档；层级交给
 * 字号与字重，而不是继续压颜色（onSurfaceVariant 放在预设的 tertiaryContainer 上
 * 只有约 2:1，不能替代容器内容色）。
 */
@Composable
fun prismTextMuted(base: Color = MaterialTheme.colorScheme.onSurface): Color =
    if (base == MaterialTheme.colorScheme.onSurface) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        base
    }

/**
 * 第三层文字色（轴标签、占位说明、极弱注记）：onSurfaceVariant 只压一档
 * [PrismAlpha.Faint]（0.85）。
 *
 * 实测（WCAG 2.x）：亮色默认主题 6.08:1（页面）/ 7.08:1（卡片）；9 套预设最差
 * 5.21:1 / 6.02:1；暗色默认主题 9.27 / 8.36，预设最差 8.09 / 6.80 —— 全部 ≥4.5。
 * 彩色容器不适用（onXContainer 再压会掉到约 3.5），此时返回 [base] 原色。
 */
@Composable
fun prismTextFaint(base: Color = MaterialTheme.colorScheme.onSurface): Color =
    if (base == MaterialTheme.colorScheme.onSurface) {
        MaterialTheme.colorScheme.onSurfaceVariant.withAlpha(PrismAlpha.Faint)
    } else {
        base
    }

/** 分组头间距（T24 B8）。 */
val PrismSectionHeaderPadding = PaddingValues(
    start = 0.dp,
    end = 0.dp,
    top = PrismSpace.SectionHeaderTop,
    bottom = PrismSpace.SectionHeaderBottom,
)
