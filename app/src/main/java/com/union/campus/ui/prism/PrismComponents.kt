package com.union.campus.ui.prism

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import com.composables.icons.lucide.Bell
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Lucide
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.dialog
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.constrainHeight
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// 字号角色已收口到 PrismTokens.kt（pageTitle / headline / body / subheadline /
// footnote / caption1 / caption2 / display / metric / metricCompact / metricSmall）。

// ---------------- 卡片 ----------------

/**
 * Prism 卡片：中性 raised surface、语义 Card 圆角、ink 按压、按圆角角色决定落影。
 *
 * 现代层级规则：只有 Hero 主卡（[corner] == [PrismShapeRole.Hero]）保留硬件落影，标准卡
 * 一律不投影，改用 tonal 底色 + [prismEdge] 渐变高光边表达层级，避免 51 张普通卡都带
 * 阴影、像贴纸堆叠。需要时仍可显式传 [elevated] 覆盖（如局部强调的列表卡）。
 *
 * 图片 Hero：[heroImage] 不为空时作为卡面底图铺满整张卡（[ContentScale.Crop] 居中裁剪，
 * 裁剪对齐取 [heroImageAlignment]，默认居中），Hero 圆角/落影/按压/点击语义全部沿用。
 * [heroImageScrim] 是叠在底图之上、内容之下的一层半透明遮罩，用于把底图压到稳定底色、
 * 保证其上的前景色对比度（典型写法是传主题容器的低透明度副本，如 primaryContainer 的 0.72~0.9）；
 * 传 [Color.Unspecified] 则不画遮罩。[containerColor] 仍是卡面不透明兜底（阴影只落卡外），
 * 也是未设遮罩时底图透出的底色。无 [heroImage] 时绘制顺序与观感和原来完全一致。
 */
@Composable
fun PrismCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = surfaceColorOf(LocalSurfaceLevel.current.next()),
    corner: Float = PrismShapeRole.Card,
    contentPadding: PaddingValues = PaddingValues(PrismSpace.Card),
    elevated: Boolean = corner == PrismShapeRole.Hero,
    meshPainter: Painter? = null,
    heroImage: Painter? = null,
    heroImageScrim: Color = Color.Unspecified,
    heroImageAlignment: Alignment = Alignment.Center,
    content: @Composable ColumnScope.() -> Unit,
) {
    val haptics = rememberPrismHaptics()
    val click = onClick
    val motion = rememberPrismMotion()
    val density = LocalDensity.current
    val shape = remember(corner, density.density) {
        PrismShape(corner * density.density)
    }
    val elevation = if (elevated) PrismElevation.Card else PrismElevation.None
    val fill by animateColorAsState(
        targetValue = containerColor,
        animationSpec = motion.defaultEffects(),
        label = "card-container",
    )
    // 底色始终是不透明 containerColor：阴影只落在卡片外圈，绝不会透过卡面染成一整块灰。
    // Mesh 氛围只在 Surface 内部、内容 Column 上叠一层低 alpha 绘制（Surface 已按 shape 裁剪），
    // 不再由调用方在外层 clip + 透明底（那会让 clip 先于阴影、阴影透出成灰块）。
    if (click != null) {
        // 点按统一提供 ink、缩放与轻触感；抬起比按下慢，才有重量感。
        val interaction = remember { MutableInteractionSource() }
        Surface(
            modifier = modifier
                .prismPressChain(
                    interaction,
                    shape,
                    target = PrismPressScale.CardRow,
                    // 硬件落影与描边都排在 Surface 背景之前：阴影画在节点外圈，
                    // 高光边落在背景之上，二者都裁不到内容文字。
                    afterPress = Modifier.prismShadow(shape, elevation).prismEdge(shape),
                )
                .clickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    role = Role.Button,
                    onClick = {
                        haptics.tap()
                        click()
                    },
                ),
            color = fill,
            shape = shape,
        ) {
            PrismCardContent(
                contentPadding = contentPadding,
                meshPainter = meshPainter,
                heroImage = heroImage,
                heroImageScrim = heroImageScrim,
                heroImageAlignment = heroImageAlignment,
                content = content,
            )
        }
    } else {
        Surface(
            modifier = modifier.prismShadow(shape, elevation).prismEdge(shape),
            color = fill,
            shape = shape,
        ) {
            PrismCardContent(
                contentPadding = contentPadding,
                meshPainter = meshPainter,
                heroImage = heroImage,
                heroImageScrim = heroImageScrim,
                heroImageAlignment = heroImageAlignment,
                content = content,
            )
        }
    }
}

/**
 * 卡片内层：Surface 已按 shape 裁剪。绘制顺序（自下而上）：
 * Surface 的 containerColor（不透明兜底，阴影只落卡外）→ [heroImage] 底图（Crop 居中裁剪）
 * → [heroImageScrim] 半透明遮罩 → [meshPainter] 氛围（叠在内容 Column 的 base 上）
 * → 内容 Column（padding）。无底图/遮罩时绘制结果与旧实现一致。
 */
@Composable
private fun PrismCardContent(
    contentPadding: PaddingValues,
    meshPainter: Painter?,
    heroImage: Painter?,
    heroImageScrim: Color,
    heroImageAlignment: Alignment,
    content: @Composable ColumnScope.() -> Unit,
) {
    val base = if (meshPainter != null) {
        // 撑满卡片宽度，保证 Mesh 覆盖整张卡（内容 Column 默认可能按内容宽度收缩）。
        Modifier.fillMaxWidth().prismMeshBackground(painter = meshPainter)
    } else {
        Modifier
    }
    if (heroImage == null && heroImageScrim == Color.Unspecified) {
        // 无底图/遮罩：与旧实现逐字一致，不额外包 Box，避免改变 wrap-content 卡片的宽度行为。
        Column(base.padding(contentPadding), content = content)
    } else {
        Box(Modifier.fillMaxWidth()) {
            // 底图铺满整张卡：foundation Image + Crop，居中裁剪到 Hero 形状内（Surface 已按 shape 裁）。
            if (heroImage != null) {
                Image(
                    painter = heroImage,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = heroImageAlignment,
                    modifier = Modifier.matchParentSize(),
                )
            }
            // 遮罩压在底图之上、内容之下：把底图统一的压到容器色，保证前景对比度。
            if (heroImageScrim != Color.Unspecified) {
                Box(Modifier.matchParentSize().background(heroImageScrim))
            }
            Column(base.padding(contentPadding), content = content)
        }
    }
}

/** 卡片头：图标 18 + 标题 headline/onSurface（不再叠 alpha，避免层级被压灰）。 */
@Composable
fun CardHeader(title: String, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) {
            androidx.compose.material3.Icon(
                icon, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(PrismIconSize.Chevron),
            )
        }
        Text(
            title,
            style = headlineStyle(),
            color = MaterialTheme.colorScheme.onSurface,
            // 卡片头是分区标题：标记 heading 后读屏能按标题在卡片间跳转。
            modifier = Modifier.semantics { heading() },
        )
    }
}

// ---------------- 连接式分组列表 ----------------

/**
 * 连接式分组：外角 24、内角 6、行间 2dp；中性容器，不给整组染色。
 * 由实际测量的子项决定首尾，条件增删行不会破坏形状。
 * 懒行版见 PrismRecordRow（1+1 上下 padding 实现同一 2dp 间隙，见 PrismRecordTable），勿再写第三种分隔。
 *
 * 放在已带页面左右边距的 Column 里；行内容应是 PrismRow 这类整行组件。
 */
@Composable
fun PrismGroupedList(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val shape = prismShape(PrismShapeRole.GroupOuter)
    val container = surfaceColorOf(SurfaceLevel.Card)
    val outer = with(density) { PrismShapeRole.GroupOuter.dp.toPx() }
    val inner = with(density) { PrismShapeRole.GroupInner.dp.toPx() }
    val gap = with(density) { 2.dp.roundToPx() }
    // Measure writes, draw-cache reads; animation redraws reuse paths rather than allocate one per row/frame.
    val measuredRows = remember { PrismMeasuredRows() }
    val pathCache = remember {
        PrismGroupPathCache { width, height, topCorner, bottomCorner ->
            Path().apply {
                val top = CornerRadius(topCorner)
                val bottom = CornerRadius(bottomCorner)
                addRoundRect(RoundRect(
                    left = 0f, top = 0f, right = width, bottom = height.toFloat(),
                    topLeftCornerRadius = top, topRightCornerRadius = top,
                    bottomLeftCornerRadius = bottom, bottomRightCornerRadius = bottom,
                ))
            }
        }
    }
    // 连接角走连续圆角（与外框 PrismShape 同源）；中间两项为首/末行拼角，0/3 为均匀角。
    val connectedShapes = remember(density.density) {
        val outerPx = outer
        val innerPx = inner
        listOf(
            PrismShape(innerPx),
            prismCornersShapePx(
                topLeftPx = outerPx,
                topRightPx = outerPx,
                bottomRightPx = innerPx,
                bottomLeftPx = innerPx,
            ),
            prismCornersShapePx(
                topLeftPx = innerPx,
                topRightPx = innerPx,
                bottomRightPx = outerPx,
                bottomLeftPx = outerPx,
            ),
            PrismShape(outerPx),
        )
    }
    Layout(
        content = content,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .drawWithCache {
                val rowHeights = measuredRows.heights.value
                val paths = pathCache.paths(rowHeights, size.width, outer, inner)
                onDrawWithContent {
                    var y = 0f
                    paths.forEachIndexed { index, path ->
                        translate(top = y) { drawPath(path, container) }
                        y += rowHeights[index] + gap
                    }
                    drawContent()
                }
            },
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val rowHeights = placeables.map { it.height }.toIntArray()
        measuredRows.update(rowHeights)
        val height = constraints.constrainHeight(rowHeights.sum() + gap * (placeables.size - 1).coerceAtLeast(0))
        layout(constraints.maxWidth, height) {
            var y = 0
            placeables.forEachIndexed { index, placeable ->
                // Clip the row's own ink to its connected shape as well as the group outline.
                val shapeIndex = (if (index == 0) 1 else 0) + (if (index == placeables.lastIndex) 2 else 0)
                placeable.placeRelativeWithLayer(0, y) {
                    this.shape = connectedShapes[shapeIndex]
                    clip = true
                }
                y += placeable.height + gap
            }
        }
    }
}

/** Snapshot 高度只由 draw cache 观察；measure 比较普通镜像，避免尺寸写回重组/重测。 */
internal class PrismMeasuredRows {
    private var previous = IntArray(0)
    val heights = mutableStateOf(previous)

    fun update(next: IntArray) {
        if (!previous.contentEquals(next)) {
            previous = next
            heights.value = next
        }
    }
}

/** 路径用行内坐标：一行展开只失效其高度，后续行平移不需要重建 Path。 */
internal class PrismGroupPathCache<T>(private val create: (Float, Int, Float, Float) -> T) {
    private data class Key(val width: Float, val height: Int, val top: Float, val bottom: Float)
    private var previous = emptyMap<Key, T>()

    fun paths(heights: IntArray, width: Float, outer: Float, inner: Float): List<T> {
        val next = mutableMapOf<Key, T>()
        val paths = heights.indices.map { index ->
            val key = Key(width, heights[index], if (index == 0) outer else inner,
                if (index == heights.lastIndex) outer else inner)
            next.getOrPut(key) {
                previous[key] ?: create(key.width, key.height, key.top, key.bottom)
            }
        }
        // 只留本帧使用的几何，不能随弹簧产生的不同高度无限积攒缓存。
        previous = next
        return paths
    }
}

/**
 * 分组行：高 ≥56、水平 16、标题 17/副标题 15、ink 按压。
 * 标题和副标题默认各限两行；[belowSubtitle] 在同一文字列内独立排版，不占副标题行数。
 */
@Composable
fun PrismRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    subtitleMaxLines: Int = 2,
    titleMaxLines: Int = 2,
    belowSubtitle: @Composable (() -> Unit)? = null,
) {
    // 有点击动作的行补齐缩放与 tap 触觉；无 onClick 的行不触发反馈。
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberPrismHaptics()
    val click = onClick
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                // 整行是一个读屏节点：标题、副标题、尾部金额一起播报，
                // 否则不可点击的行会被拆成几段分别朗读。
                .semantics(mergeDescendants = true) {}
                .then(
                    if (click != null) {
                        Modifier
                            .prismPressChain(
                                interaction,
                                prismShape(PrismShapeRole.GroupInner),
                                target = PrismPressScale.CardRow,
                                clipShape = null,
                            )
                            .clickable(
                                interactionSource = interaction,
                                indication = LocalIndication.current,
                                role = Role.Button,
                                onClick = {
                                    haptics.tap()
                                    click()
                                },
                            )
                    } else {
                        Modifier
                    },
                )
                .defaultMinSize(minHeight = 56.dp)
                .padding(horizontal = PrismSpace.RowHorizontal, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (leading != null) leading()
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = bodyStyle(),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = titleMaxLines,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        style = subheadlineStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = subtitleMaxLines,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                belowSubtitle?.invoke()
            }
            if (trailing != null) {
                trailing()
            } else if (onClick != null) {
                androidx.compose.material3.Icon(
                    Lucide.ChevronRight,
                    contentDescription = null,
                    // 导航性图标需 ≥3:1：用完整 onSurfaceVariant，仅禁用态才压暗。
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(PrismIconSize.Chevron),
                )
            }
        }
    }
}

/**
 * 分区：分组头 T24 B8 + 内容区间 12。页面只写这一个节奏。
 * 放在已带页面左右边距（16）的 Column / LazyColumn item 里。
 */
@Composable
fun PrismSection(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        SectionHeader(title, action = action)
        Column(
            verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
            content = content,
        )
    }
}

/** 分组头：headline/onSurfaceVariant，T24 B8；action 在右侧（如“查看全部”）。 */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(PrismSectionHeaderPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = headlineStyle(),
            color = MaterialTheme.colorScheme.onSurface,
            // 只有标题本身是 heading 节点；右侧动作保持独立节点，
            // 读屏按标题跳分区时不会把「查看全部」一起读进标题里。
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        action?.invoke(this)
    }
}

/** 分组 footer：footnote，T8。 */
@Composable
fun SectionFooter(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = footnoteStyle(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(top = 8.dp),
    )
}

// ---------------- 统一卡片与提示 ----------------

/**
 * 指标卡：图标 + 标签 + 等宽大数字 + 脚注。
 * 统一替代 LifeMetricCard、电费顶部卡与成绩 GPA 卡。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PrismMetricCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    containerColor: Color = surfaceColorOf(LocalSurfaceLevel.current.next()),
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    accent: Color = MaterialTheme.colorScheme.primary,
    compact: Boolean = false,
    meshPainter: Painter? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    PrismCard(
        modifier = modifier,
        onClick = onClick,
        containerColor = containerColor,
        corner = if (compact) PrismShapeRole.Card else PrismShapeRole.Hero,
        contentPadding = PaddingValues(if (compact) PrismSpace.CardCompact else PrismSpace.CardHero),
        // 紧凑指标卡常嵌在其它容器里：关掉落影，避免小卡叠影把层级压乱。
        elevated = !compact,
        meshPainter = meshPainter,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
        ) {
            if (icon != null) {
                // Hero 徽标用有机形状点缀；紧凑态的 28dp 小图标仍走连续圆角小方块。
                val badgeShape = if (compact) {
                    prismShape(PrismCorner.Sm)
                } else {
                    rememberPrismOrganicShape(MaterialShapes.Cookie4Sided)
                }
                Box(
                    Modifier
                        .size(if (compact) 28.dp else 40.dp)
                        // 内圆角必须小于外圆角（卡 16 / padding 20），否则视觉上"嵌死"。
                        .clip(badgeShape)
                        .background(accent.withAlpha(PrismAlpha.ContainerTint)),
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.material3.Icon(
                        icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(if (compact) PrismIconSize.Small else PrismIconSize.Badge),
                    )
                }
            }
            Text(
                label,
                style = if (compact) footnoteStyle() else subheadlineStyle(),
                color = prismTextMuted(contentColor),
                modifier = Modifier.weight(1f),
            )
            trailing?.invoke()
        }
        Spacer(Modifier.height(if (compact) 8.dp else 10.dp))
        PrismAnimatedText(
            text = value,
            style = if (compact) metricCompactStyle() else metricStyle(),
            color = contentColor,
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                style = footnoteStyle(),
                color = prismTextMuted(contentColor),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

enum class PrismNoticeTone { Info, Success, Warning, Error }

/** 提示条：统一上课提醒、低余额、洗浴排队、电费警告四种场景。 */
@Composable
fun PrismNoticeBanner(
    title: String,
    modifier: Modifier = Modifier,
    message: String? = null,
    tone: PrismNoticeTone = PrismNoticeTone.Info,
    icon: ImageVector? = Lucide.Bell,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val container = when (tone) {
        PrismNoticeTone.Info -> PrismStatus.infoContainer()
        PrismNoticeTone.Success -> PrismStatus.successContainer()
        PrismNoticeTone.Warning -> PrismStatus.warningContainer()
        PrismNoticeTone.Error -> MaterialTheme.colorScheme.errorContainer
    }
    val content = when (tone) {
        PrismNoticeTone.Info -> PrismStatus.onInfoContainer()
        PrismNoticeTone.Success -> PrismStatus.onSuccessContainer()
        PrismNoticeTone.Warning -> PrismStatus.onWarningContainer()
        PrismNoticeTone.Error -> MaterialTheme.colorScheme.onErrorContainer
    }
    PrismCard(
        modifier = modifier,
        onClick = onClick,
        containerColor = container,
        contentPadding = PaddingValues(horizontal = PrismSpace.CardCompact, vertical = 12.dp),
    ) {
        val stacked = LocalDensity.current.fontScale >= 1.5f
        if (stacked && actionLabel != null && onAction != null) {
            // 2.0× 大字号：图标 + 标题/说明独占第一行，动作另起一行右对齐，
            // 避免动作宽文字与文案同行争宽把标题折成 4–5 行、message 被提前省略。
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (icon != null) {
                        IconBadge(icon, container = content.withAlpha(PrismAlpha.ContainerTint), tint = content)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            title,
                            style = bodyEmphasizedStyle(),
                            color = content,
                        )
                        if (!message.isNullOrBlank()) {
                            Text(
                                message,
                                style = footnoteStyle(),
                                color = prismTextMuted(content),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    PrismTextButton(onClick = onAction) {
                        Text(actionLabel, color = content)
                    }
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (icon != null) {
                    IconBadge(icon, container = content.withAlpha(PrismAlpha.ContainerTint), tint = content)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        style = bodyEmphasizedStyle(),
                        color = content,
                    )
                    if (!message.isNullOrBlank()) {
                        Text(
                            message,
                            style = footnoteStyle(),
                            color = prismTextMuted(content),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (actionLabel != null && onAction != null) {
                    PrismTextButton(onClick = onAction) {
                        Text(actionLabel, color = content)
                    }
                }
            }
        }
    }
}

/** 开关行内边距与间距：与 [PrismToggleRow] 的两种排布共用同一套节奏。 */
private val ToggleRowGap = 12.dp
private val ToggleRowStackGap = 8.dp

/**
 * 设置开关行：整行可点，开关只作指示，触控目标 ≥48dp。
 *
 * 排布按「实测文本宽度」切换，而不是先按固定比例分配宽度再压省略号：
 * - 行内：标题、数值动作、开关排在一行，标题拿到自己需要的完整宽度（不换行、不截断）。
 * - 上下：标题（含说明）独占一行、开关仍贴在行尾，数值动作落到标题下方并左对齐，
 *   与标题保持同一视觉列；320dp 窗口 + 2.0 倍字号下每一项都完整可读。
 */
@Composable
fun PrismToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    /**
     * 行内动作（如数值胶囊）：默认排在开关左侧，开关始终贴住行尾，
     * 同一分组里所有开关的右边缘保持对齐；空间不足时自动移到标题下方。
     * 条件显隐请用 [PrismInlineActionReveal] 包裹（淡入 + 横向展开），不要手写规格。
     */
    inlineAction: (@Composable () -> Unit)? = null,
) {
    val haptics = rememberPrismHaptics()
    val motion = rememberPrismMotion()
    // 整行是唯一的开关目标；把按下的交互流共享给右侧指示器，按下时滑块也会跟着放大。
    val interaction = remember { MutableInteractionSource() }
    val titleColor = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        // M3：禁用文字用 onSurface 38%，不再保留正常对比度。
        MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.Disabled)
    }
    val subtitleColor = if (enabled) {
        prismTextMuted()
    } else {
        MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.Disabled)
    }
    Layout(
        content = {
            if (leading != null) leading()
            // 副标题增减/换行时标题列高度同步缓动，避免整行高度硬跳。
            Column(Modifier.animateContentSize(motion.defaultSpatial())) {
                Text(
                    title,
                    style = bodyStyle(),
                    color = titleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        style = footnoteStyle(),
                        color = subtitleColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (inlineAction != null) inlineAction()
            PrismSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                interactive = false,
                interactionSource = interaction,
            )
        },
        modifier = modifier
            .fillMaxWidth()
            .prismFocusRing(interaction, prismShape(PrismShapeRole.GroupInner), enabled = enabled)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = androidx.compose.ui.semantics.Role.Switch,
                interactionSource = interaction,
                onValueChange = {
                    haptics.toggle()
                    onCheckedChange(it)
                },
            )
            .defaultMinSize(minHeight = 56.dp)
            // 行内动作按 48dp 触控区算，纵向内边距收窄到 4dp，行高仍是 56dp。
            .padding(
                horizontal = PrismSpace.RowHorizontal,
                vertical = if (inlineAction != null) 4.dp else 8.dp,
            ),
    ) { measurables, constraints ->
        val gap = ToggleRowGap.roundToPx()
        val stackGap = ToggleRowStackGap.roundToPx()
        val unbounded = Constraints()
        val rowWidth = constraints.maxWidth

        // 子项顺序：leading? → 标题列 → 数值动作? → 开关（永远排最后）。
        // 动作通常被 PrismInlineActionReveal 包住，收起期间它不发出 measurable，子项数量会
        // 少一个，所以下标从「开关在最后」倒推，不能假设动作一定在列表里。
        val switchIndex = measurables.lastIndex
        val withoutAction = if (leading != null) 3 else 2
        val actionIndex = if (inlineAction != null && measurables.size > withoutAction) {
            switchIndex - 1
        } else {
            -1
        }
        val titleIndex = switchIndex - if (actionIndex >= 0) 2 else 1
        val leadingIndex = if (leading != null && titleIndex > 0) 0 else -1

        val leadingPlaceable = if (leadingIndex >= 0) measurables[leadingIndex].measure(unbounded) else null
        val switchPlaceable = measurables[switchIndex].measure(unbounded)
        val actionPlaceable = if (actionIndex >= 0) measurables[actionIndex].measure(unbounded) else null

        val leadingWidth = leadingPlaceable?.width ?: 0
        val switchWidth = switchPlaceable.width
        val actionWidth = actionPlaceable?.width ?: 0
        val titleStart = if (leadingWidth > 0) leadingWidth + gap else 0

        // 标题最多能拿到多少宽度（上下排布时开关仍占行尾）。
        val stackedTitleWidth = (rowWidth - titleStart - switchWidth - gap).coerceAtLeast(0)
        // 动作只在有宽度时占预算：展开动画起点宽度为 0，此时先按行内排布。
        val inlineTitleWidth = (stackedTitleWidth - if (actionWidth > 0) actionWidth + gap else 0)
            .coerceAtLeast(0)

        // 只量一次：按「上下排布」的宽度量，量出来的宽度就是标题真实需要的宽度。
        // 装得进行内预算就说明不会换行、不会被截断，直接用这份测量结果摆放。
        val titlePlaceable = measurables[titleIndex].measure(Constraints(maxWidth = stackedTitleWidth))
        val inline = titlePlaceable.width <= inlineTitleWidth

        if (inline) {
            val contentHeight = maxOf(
                titlePlaceable.height,
                switchPlaceable.height,
                actionPlaceable?.height ?: 0,
                leadingPlaceable?.height ?: 0,
            )
            val height = maxOf(contentHeight, constraints.minHeight).coerceAtMost(constraints.maxHeight)
            layout(rowWidth, height) {
                leadingPlaceable?.placeRelative(0, (height - leadingPlaceable.height) / 2)
                titlePlaceable.placeRelative(titleStart, (height - titlePlaceable.height) / 2)
                val switchX = rowWidth - switchWidth
                actionPlaceable?.let {
                    it.placeRelative(switchX - gap - it.width, (height - it.height) / 2)
                }
                switchPlaceable.placeRelative(switchX, (height - switchPlaceable.height) / 2)
            }
        } else {
            // 空间不足：标题说明独立一行，数值动作落到标题下方并左对齐，
            // 开关仍留在第一行行尾，归属关系不变。
            val lineHeight = maxOf(
                titlePlaceable.height,
                switchPlaceable.height,
                leadingPlaceable?.height ?: 0,
            )
            val actionHeight = actionPlaceable?.height ?: 0
            val contentHeight = lineHeight + if (actionPlaceable != null) stackGap + actionHeight else 0
            val height = maxOf(contentHeight, constraints.minHeight).coerceAtMost(constraints.maxHeight)
            val top = (height - contentHeight) / 2
            layout(rowWidth, height) {
                leadingPlaceable?.placeRelative(0, top + (lineHeight - leadingPlaceable.height) / 2)
                titlePlaceable.placeRelative(titleStart, top + (lineHeight - titlePlaceable.height) / 2)
                switchPlaceable.placeRelative(
                    rowWidth - switchWidth,
                    top + (lineHeight - switchPlaceable.height) / 2,
                )
                actionPlaceable?.placeRelative(titleStart, top + lineHeight + stackGap)
            }
        }
    }
}

/**
 * 开关行行内动作的条件显隐：淡入/淡出取 effects，横向展开/收缩取 spatial。
 * 供 [PrismToggleRow] 的 inlineAction 收口使用；关闭动效时规格退化为 snap。
 */
@Composable
fun PrismInlineActionReveal(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val motion = rememberPrismMotion()
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(motion.defaultEffects()) +
            expandHorizontally(motion.defaultSpatial()),
        exit = fadeOut(motion.defaultEffects()) +
            shrinkHorizontally(motion.defaultSpatial()),
    ) {
        content()
    }
}

/** 工具栏原生图标按钮：48dp 触控，contentDescription 必填。 */
@Composable
fun PrismIconButton(
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    enabled: Boolean = true,
) {
    val haptics = rememberPrismHaptics()
    val motion = rememberPrismMotion()
    val animatedTint by animateColorAsState(
        targetValue = if (enabled) tint else tint.withAlpha(PrismAlpha.Disabled),
        animationSpec = motion.defaultEffects(),
        label = "icon-button-tint",
    )
    IconButton(
        onClick = {
            haptics.tap()
            onClick()
        },
        modifier = modifier.size(48.dp),
        enabled = enabled,
    ) {
        androidx.compose.material3.Icon(
            icon,
            contentDescription = contentDescription,
            tint = animatedTint,
            modifier = Modifier.size(PrismIconSize.Toolbar),
        )
    }
}

// ---------------- 信息展示 ----------------

/** 带图标容器的列表行 leading（40dp 圆角容器 + 24dp 图标）。 */
@Composable
fun IconBadge(
    icon: ImageVector,
    container: Color = MaterialTheme.colorScheme.primary.withAlpha(PrismAlpha.ContainerTint),
    tint: Color = MaterialTheme.colorScheme.primary,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(prismShape(PrismIconBadgeRadius))
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.material3.Icon(
            icon, contentDescription = null,
            tint = tint,
            modifier = Modifier.size(PrismIconSize.Badge),
        )
    }
}

/**
 * 空状态：插图 + 文案 stagger 入场（[PrismMotion.StaggerStep] 步进 + 12dp 上浮）。
 */
@Composable
fun NullStatus(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    action: (@Composable () -> Unit)? = null,
) {
    val motion = rememberPrismMotion()
    // 减少动效时首帧即视为已显示，避免空一帧后由 LaunchedEffect 才置真。
    var shown by remember { mutableStateOf(!motion.enabled) }
    LaunchedEffect(Unit) { shown = true }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StaggerItem(shown, 0) {
            // 空态与加载态共用调和容器，图标使用完整的 onContainer 配对。
            PrismStateIconBox(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                morphOnAppear = true,
            ) {
                androidx.compose.material3.Icon(
                    icon, contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(32.dp),
                )
            }
        }
        StaggerItem(shown, 1) {
            Text(title, style = headlineStyle(), color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        }
        if (subtitle.isNotBlank()) {
            StaggerItem(shown, 2) {
                Text(
                    subtitle, style = subheadlineStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (action != null) {
            StaggerItem(shown, 3) { action() }
        }
    }
}

@Composable
private fun StaggerItem(shown: Boolean, index: Int, content: @Composable () -> Unit) {
    PrismReveal(visible = shown, index = index) { content() }
}

/** 小状态胶囊（MetaChip 风格：raised 底、sm8、caption2）。 */
@Composable
fun MetaChip(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val shape = prismShape(PrismCorner.Sm)
    Surface(
        modifier = modifier,
        color = color.takeIf { it != Color.Unspecified }
            ?: surfaceColorOf(SurfaceLevel.Inset),
        shape = shape,
    ) {
        Text(
            text,
            style = caption2Style(),
            color = contentColor,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
        )
    }
}

// ---------------- 原生 M3 按钮 + Prism 连续圆角与按压 ----------------

/**
 * 原生 M3 按钮：保留 Prism 胶囊形变、至少 48dp 触控尺寸和加载宽度。
 * @param filled true = FilledButton（primary 底）；false = OutlinedButton
 */
@Composable
fun PrismButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    enabled: Boolean = true,
    loading: Boolean = false,
    containerColor: Color? = null,
    contentColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val haptics = rememberPrismHaptics()
    val motion = rememberPrismMotion()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val radius by animateFloatAsState(
        targetValue = if (pressed && enabled && !loading) PrismShapeRole.SelectedControl else PrismShapeRole.Hero,
        animationSpec = motion.fastSpatial(),
        label = "button-shape",
    )
    val pill = prismShape(radius)
    val base = if (filled) {
        Pair(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
    } else {
        Pair(Color.Transparent, MaterialTheme.colorScheme.primary)
    }
    val colors = (containerColor ?: base.first) to (contentColor ?: base.second)
    val resolvedContent = colors.second.takeIf { enabled }
        ?: MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.Disabled)
    val buttonColors = ButtonDefaults.buttonColors(
        containerColor = if (filled) colors.first else Color.Transparent,
        contentColor = colors.second,
        // Loading blocks repeat submissions, but keeps the action's active tonal pairing.
        disabledContainerColor = if (!filled) Color.Transparent else if (enabled) colors.first else {
            MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.Track)
        },
        disabledContentColor = resolvedContent,
    )
    val buttonModifier = modifier
        .prismPressScale(interaction, target = PrismPressScale.Button, enabled = enabled && !loading)
        // 实心按钮才加落影：描边按钮是透明底，落影会露出没有填充的阴影块。
        .then(
            if (filled && enabled && !loading) {
                Modifier.prismShadow(pill, PrismElevation.Control)
            } else {
                Modifier
            },
        )
        .defaultMinSize(minWidth = 64.dp, minHeight = 48.dp)
        .minimumInteractiveComponentSize()
        .semantics {
            if (loading) progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
        }
    val action = {
        haptics.tap()
        onClick()
    }
    // loading 进出时标签与转圈交叉淡入淡出，避免标签硬切消失。
    val contentAlpha by animateFloatAsState(
        targetValue = if (loading) 0f else 1f,
        animationSpec = motion.defaultEffects(),
        label = "button-loading-content",
    )
    val buttonContent: @Composable RowScope.() -> Unit = {
        // Keep the label measured and announced while loading; hide only its pixels.
        Box {
            Row(
                Modifier.padding(contentPadding).graphicsLayer { alpha = contentAlpha },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CompositionLocalProvider(LocalTextStyle provides buttonLabelStyle()) { content() }
            }
            if (loading) {
                PrismLoadingIndicator(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clearAndSetSemantics {}
                        .graphicsLayer { alpha = 1f - contentAlpha },
                    size = 18.dp,
                    color = resolvedContent,
                )
            }
        }
    }
    WithPressLook(PressLook.Tint) {
        if (filled) {
            Button(
                onClick = action,
                modifier = buttonModifier,
                enabled = enabled && !loading,
                shape = pill,
                colors = buttonColors,
                elevation = null,
                contentPadding = PaddingValues(0.dp),
                interactionSource = interaction,
                content = buttonContent,
            )
        } else {
            OutlinedButton(
                onClick = action,
                modifier = buttonModifier,
                enabled = enabled && !loading,
                shape = pill,
                colors = buttonColors,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outline.takeIf { enabled }
                        ?: MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.Track),
                ),
                contentPadding = PaddingValues(0.dp),
                interactionSource = interaction,
                content = buttonContent,
            )
        }
    }
}

@Composable
fun ProvideContentColor(color: Color, content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.material3.LocalContentColor provides color,
        content = content,
    )
}

/** 文字按钮。 */
@Composable
fun PrismTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val haptics = rememberPrismHaptics()
    WithPressLook(PressLook.Tint) {
        TextButton(
            onClick = {
                haptics.tap()
                onClick()
            },
            enabled = enabled,
            modifier = modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            shape = prismShape(Float.MAX_VALUE),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ProvideContentColor(MaterialTheme.colorScheme.primary.takeIf { enabled }
                    ?: MaterialTheme.colorScheme.onSurface.withAlpha(PrismAlpha.Disabled)) {
                    CompositionLocalProvider(LocalTextStyle provides buttonLabelStyle()) { content() }
                }
            }
        }
    }
}

// ---------------- 对话框（iOS Alert：34dp 连续圆角、348dp、最后一个动作填充） ----------------

@Composable
fun PrismAlertDialog(
    title: String,
    body: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dismissText: String? = PrismCopy.Cancel,
    destructive: Boolean = false,
) {
    val motion = rememberPrismMotion()
    val scope = rememberCoroutineScope()
    val visibility = remember { MutableTransitionState(false) }
    LaunchedEffect(Unit) { visibility.targetState = true }

    // 先播放收回动画，再卸载对话框窗口；按钮/返回键都走这里，退出不再是硬切。
    fun close(action: () -> Unit) {
        if (!visibility.targetState) return
        visibility.targetState = false
        scope.launch {
            // S2 退出曲线已由 scheme 决定，不能仍按旧 tween 的固定时长截断弹簧。
            if (motion.enabled) snapshotFlow { visibility.isIdle && !visibility.currentState }.first { it }
            action()
        }
    }

    androidx.compose.ui.window.Dialog(onDismissRequest = { close(onDismiss) }) {
        val density = LocalDensity.current
        val shape = remember(density.density) { PrismShape(PrismCorner.Alert * density.density) }
        val alertSurface = surfaceColorOf(SurfaceLevel.Card)
        AnimatedVisibility(
            visibleState = visibility,
            modifier = modifier.fillMaxWidth(0.92f).widthIn(max = 348.dp),
            enter = PrismSpec.dialogEnter(motion),
            exit = PrismSpec.dialogExit(motion),
        ) {
            Surface(
                modifier = Modifier
                    // 对话框是浮层：落影最重，排在 Surface 背景之前；高光边落在实色卡面之上。
                    .prismShadow(shape, PrismElevation.Floating)
                    .prismEdge(shape)
                    .fillMaxWidth()
                    .semantics {
                        this.paneTitle = title
                        dialog()
                        dismiss {
                            close(onDismiss)
                            true
                        }
                    },
                shape = shape,
                // 静态实色 Surface：不再依赖毛玻璃模糊，任何主题/设备下都可读、几何与语义不变。
                color = alertSurface,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Column(Modifier.padding(top = 24.dp, start = 20.dp, end = 20.dp, bottom = 16.dp)) {
                    Text(
                        title,
                        style = dialogHeadlineStyle(),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    // 正文限高并可滚动：长说明（清除数据、全部退出）在大字号下不会顶出屏幕。
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        Text(
                            body,
                            style = dialogBodyStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(20.dp))
                    PrismDialogActions(
                        confirmText = confirmText,
                        dismissText = dismissText,
                        destructive = destructive,
                        onDismiss = { close(onDismiss) },
                        // Capture/submit the selected value before dismissal clears caller state.
                        onConfirm = { close { onConfirm(); onDismiss() } },
                    )
                }
            }
        }
    }
}
