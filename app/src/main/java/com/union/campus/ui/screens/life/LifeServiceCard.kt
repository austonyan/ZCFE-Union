package com.union.campus.ui.screens.life

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.CircleAlert
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismSpec
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismSkeleton
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.metricStyle
import com.union.campus.ui.prism.prismTextMuted
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.PrismAlpha
import com.union.campus.ui.prism.PrismIconSize
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.surfaceColorOf
import com.union.campus.ui.prism.withAlpha

/**
 * 生活入口：位置、实时读数和下一步分层，不把长名称挤进指标行。
 *
 * 字阶全部走 Prism 角色（headline / subheadline / metric / footnote），
 * 指标数字与单位拆成两段并按基线对齐，调整 Prism token 时整卡同步。
 * 首屏等待时用骨架占位，读数区不留「—」这种既像失败又像空数据的灰字。
 *
 * 动效与电费图表口径一致：主指标数值变化走 PrismAnimatedText 同款 effects/spatial 滚动；
 * 卡面状态色（文字/图标）随 PrismCard 已内置的容器色过渡同步；首次组合淡入并轻微上浮。
 */
@Composable
internal fun LifeServiceCard(
    title: String,
    location: String,
    value: String,
    detail: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    container: Color = surfaceColorOf(SurfaceLevel.Card),
    onContainer: Color = MaterialTheme.colorScheme.onSurface,
    status: String? = null,
    statusIcon: ImageVector = icon,
    statusAction: (@Composable () -> Unit)? = null,
    loading: Boolean = false,
    meshPainter: Painter? = null,
) {
    val motion = rememberPrismMotion()
    // 状态色过渡：PrismCard 已按 defaultEffects 过渡容器色，文字/图标同步走同一规格，
    // 低电量切换时整卡配色一起走完，不会出现底色渐入、文字硬切。
    val animatedOnContainer by animateColorAsState(
        targetValue = onContainer,
        animationSpec = motion.defaultEffects(),
        label = "life-service-on-container",
    )
    // 入场：首次组合淡入并轻微上浮，alpha/位移成对取 effects/spatial；
    // 关闭动效时直接展示。用 graphicsLayer 而不是 AnimatedVisibility，避免切换时卡片高度抖动。
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val enterAlpha by animateFloatAsState(
        targetValue = if (entered || !motion.enabled) 1f else 0f,
        animationSpec = motion.defaultEffects(),
        label = "life-service-enter-alpha",
    )
    val enterProgress by animateFloatAsState(
        targetValue = if (entered || !motion.enabled) 1f else 0f,
        animationSpec = motion.defaultSpatial(),
        label = "life-service-enter",
    )

    PrismCard(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = enterAlpha
                // 在图层块里读进度并换算像素：逐帧只刷新图层，不触发重组。
                translationY = (1f - enterProgress) * 8.dp.toPx()
            },
        onClick = onClick,
        containerColor = container,
        corner = PrismShapeRole.Hero,
        contentPadding = PaddingValues(PrismSpace.CardHero),
        meshPainter = meshPainter,
    ) {
        // 登记例外（A7）：Hero 大卡行首裸图标保留，不套 IconBadge 容器。
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PrismSpace.Item)) {
            Icon(icon, null, tint = animatedOnContainer, modifier = Modifier.size(PrismIconSize.Row))
            Column(Modifier.weight(1f)) {
                Text(title, style = headlineStyle(), color = animatedOnContainer)
                Text(location, style = subheadlineStyle(), color = prismTextMuted(animatedOnContainer))
            }
            if (onClick != null) Icon(Lucide.ChevronRight, null, tint = animatedOnContainer, modifier = Modifier.size(PrismIconSize.Chevron))
        }
        if (loading) {
            // 等待占位：形状贴近读数区，加载完成时卡片高度不跳。
            // 读屏只报一句「标题 正在加载」并附不确定进度，不逐块念骨架。
            Column(
                Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        contentDescription = "$title 正在加载"
                        progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                    },
            ) {
                Spacer(Modifier.height(16.dp))
                PrismSkeleton(Modifier.width(140.dp).height(36.dp))
                Spacer(Modifier.height(10.dp))
                PrismSkeleton(Modifier.fillMaxWidth(0.6f).height(12.dp))
            }
        } else if (value != "—") {
            Spacer(Modifier.height(16.dp))
            // 数字与单位拆开：数字用指标字阶，单位降到说明字阶并按基线对齐；
            // 数值刷新时整行滚动切换，读屏仍一次读出「12.34 度」。
            AnimatedMetricValue(
                value = value,
                numberColor = animatedOnContainer,
                unitColor = prismTextMuted(animatedOnContainer),
            )
            Spacer(Modifier.height(4.dp))
            Text(detail, style = footnoteStyle(), color = prismTextMuted(animatedOnContainer))
        } else {
            // Missing data is guidance, not a giant metric; keep the next service in view.
            Spacer(Modifier.height(12.dp))
            Text(detail, style = footnoteStyle(), color = prismTextMuted(animatedOnContainer))
        }
        status?.let {
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = animatedOnContainer.withAlpha(PrismAlpha.DividerSoft))
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(statusIcon, null, tint = animatedOnContainer, modifier = Modifier.size(PrismIconSize.Card))
                Text(
                    text = it,
                    style = footnoteStyle(),
                    color = animatedOnContainer,
                    modifier = Modifier.weight(1f),
                )
                statusAction?.invoke()
            }
        }
    }
}

/**
 * 主指标读数：数字与单位分两段按基线对齐；数值刷新时整行按 PrismAnimatedText 同一规格
 * （spatial 位移 + effects 淡入淡出）滚动切换，与图表标签、用量页主指标数字口径一致。
 * 系统关闭动效时直接换值，不建转场；数字/单位文本语义保持不变。
 */
@Composable
private fun AnimatedMetricValue(
    value: String,
    numberColor: Color,
    unitColor: Color,
) {
    val motion = rememberPrismMotion()
    if (!motion.enabled) {
        MetricLine(value, numberColor, unitColor)
        return
    }
    AnimatedContent(
        targetState = value,
        transitionSpec = {
            ((slideInVertically(motion.defaultSpatial()) { it / 3 } + fadeIn(motion.defaultEffects())) togetherWith
                (slideOutVertically(motion.defaultSpatial()) { -it / 3 } + fadeOut(motion.defaultEffects())))
                .using(SizeTransform { _, _ -> motion.defaultSpatial() })
        },
        contentAlignment = Alignment.TopStart,
        label = "life-service-metric",
    ) { current ->
        MetricLine(current, numberColor, unitColor)
    }
}

/** 数字用指标字阶、单位降到说明字阶并按基线对齐；整行合并成一条读屏语义。 */
@Composable
private fun MetricLine(
    value: String,
    numberColor: Color,
    unitColor: Color,
) {
    val (number, unit) = splitMetric(value)
    // 非数值文案（「无法识别 / 暂无记录」等）走 headline 字阶，避免 metric 大字号在 2.0× 下被硬裁。
    val numberStyle = if (number.any { it.isDigit() }) metricStyle() else headlineStyle()
    Row(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
    ) {
        Text(
            text = number,
            style = numberStyle,
            color = numberColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.alignByBaseline(),
        )
        if (unit.isNotBlank()) {
            Text(
                text = unit,
                style = subheadlineStyle(),
                color = unitColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = 6.dp)
                    .alignByBaseline(),
            )
        }
    }
}

/** 把「12.34 度」「3 个空闲」拆成数字与单位；没有单位时单位段为空。 */
private fun splitMetric(value: String): Pair<String, String> {
    val text = value.trim()
    val split = text.lastIndexOf(' ')
    if (split <= 0 || split == text.lastIndex) return text to ""
    return text.substring(0, split) to text.substring(split + 1)
}

/** 单个数据源的首屏状态：等待 / 未绑定 / 已绑定但失败 / 有数据。 */
internal sealed interface SourceState<out T> {
    data object Loading : SourceState<Nothing>
    data object Unbound : SourceState<Nothing>
    data class Failed(val message: String) : SourceState<Nothing>
    data class Ready<T>(val data: T) : SourceState<T>
}

/**
 * 生活卡就绪态的展示参数：由各卡的 ready 转换给出，状态壳原样喂给 [LifeServiceCard]。
 * [container]/[onContainer] 为 null 时用 [LifeServiceCard] 的默认卡面（Card 本色 / onSurface）。
 */
internal data class LifeServiceReadyContent(
    val location: String,
    val value: String,
    val detail: String,
    val status: String? = null,
    val statusIcon: ImageVector? = null,
    val container: Color? = null,
    val onContainer: Color? = null,
)

/**
 * 生活服务卡状态壳：等待占位 / 未绑定引导 / 失败重试 / 正常读数四态互斥，
 * 三态（Loading/Unbound/Failed）映射到 [LifeServiceCard] 的既有参数，
 * Ready 交给调用方的 [ready] 转换成本壳的就绪参数；[LifeServiceCard] 本体不改。
 *
 * onClick 三态约定与现行一致：Loading/Failed 为 null，Unbound/Ready 走 [onOpen]；
 * Failed 带 ErrorOutline 与「重试」文字钮。整卡恒全宽（壳内 AnimatedContent 已 fillMaxWidth）。
 */
@Composable
internal fun <T> LifeServiceStateCard(
    state: SourceState<T>,
    title: String,
    icon: ImageVector,
    label: String,
    unboundLocation: String,
    unboundDetail: String,
    failedLocation: String,
    // modifier 作为第一个可选参数（Lint ModifierParameter）。
    modifier: Modifier = Modifier,
    failedStatus: String = "可重试，或检查网络与账号状态",
    // 四态（Loading/Unbound/Failed/Ready）共用同一卡面 Mesh 气韵；低 alpha 叠在不透明容器内，不压低文字对比度。
    meshPainter: Painter? = null,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
    // @Composable 与 StateContent 的 ready 同形态：各卡在 lambda 内逐字沿用现行 @Composable 取色调用。
    ready: @Composable (T) -> LifeServiceReadyContent,
) {
    val motion = rememberPrismMotion()
    AnimatedContent(
        targetState = state,
        contentKey = { it::class },
        transitionSpec = { PrismSpec.fadeContentTransform(motion) },
        modifier = modifier.fillMaxWidth(),
        label = label,
    ) { cardState ->
        when (cardState) {
            SourceState.Loading -> LifeServiceCard(
                title = title,
                location = "",
                value = "—",
                detail = "",
                icon = icon,
                loading = true,
                onClick = null,
                meshPainter = meshPainter,
            )

            SourceState.Unbound -> LifeServiceCard(
                title = title,
                location = unboundLocation,
                value = "—",
                detail = unboundDetail,
                icon = icon,
                onClick = onOpen,
                meshPainter = meshPainter,
            )

            is SourceState.Failed -> LifeServiceCard(
                title = title,
                location = failedLocation,
                value = "—",
                detail = cardState.message,
                icon = icon,
                // 失败也可能来自账号状态加载，此时无法断言已绑定。
                status = failedStatus,
                statusIcon = Lucide.CircleAlert,
                statusAction = { PrismTextButton(onClick = onRetry) { Text("重试") } },
                onClick = null,
                meshPainter = meshPainter,
            )

            is SourceState.Ready -> {
                val content = ready(cardState.data)
                LifeServiceCard(
                    title = title,
                    location = content.location,
                    value = content.value,
                    detail = content.detail,
                    icon = icon,
                    status = content.status,
                    statusIcon = content.statusIcon ?: icon,
                    onClick = onOpen,
                    container = content.container ?: surfaceColorOf(SurfaceLevel.Card),
                    onContainer = content.onContainer ?: MaterialTheme.colorScheme.onSurface,
                    meshPainter = meshPainter,
                )
            }
        }
    }
}
