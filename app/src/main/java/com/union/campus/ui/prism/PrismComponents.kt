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
import androidx.compose.foundation.background
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.constrainHeight
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// 字号角色已收口到 PrismTokens.kt（pageTitle / headline / body / subheadline /
// footnote / caption1 / caption2 / display / metric / metricCompact / metricSmall）。

// ---------------- 卡片 ----------------

/**
 * Prism 卡片：中性 raised surface、语义 Card 圆角、ink 按压、无阴影。
 */
@Composable
fun PrismCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = surfaceColorOf(LocalSurfaceLevel.current.next()),
    corner: Float = PrismShapeRole.Card,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val haptics = rememberPrismHaptics()
    val click = onClick
    val motion = rememberPrismMotion()
    val density = LocalDensity.current
    val shape = remember(corner, density.density) {
        PrismShape(corner * density.density)
    }
    val fill by animateColorAsState(
        targetValue = containerColor,
        animationSpec = motion.defaultEffects(),
        label = "card-container",
    )
    if (click != null) {
        // 点按统一提供 ink、缩放与轻触感；抬起比按下慢，才有重量感。
        val interaction = remember { MutableInteractionSource() }
        Surface(
            modifier = modifier
                .prismPressScale(interaction, target = PrismPressScale.CardRow)
                .prismEdge(shape)
                .clip(shape)
                .prismFocusRing(interaction, shape)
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
            Column(Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(modifier = modifier.prismEdge(shape), color = fill, shape = shape) {
            Column(Modifier.padding(contentPadding), content = content)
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
                modifier = Modifier.size(18.dp),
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
 * dividerStart 为旧调用保留；连接间隙已替代分隔线。
 *
 * 放在已带页面左右边距的 Column 里；行内容应是 PrismRow 这类整行组件。
 */
@Composable
@Suppress("UNUSED_PARAMETER")
fun PrismGroupedList(
    modifier: Modifier = Modifier,
    dividerStart: Dp = PrismSpace.RowHorizontal,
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
    val connectedShapes = remember {
        listOf(
            RoundedCornerShape(PrismShapeRole.GroupInner.dp),
            RoundedCornerShape(topStart = PrismShapeRole.GroupOuter.dp, topEnd = PrismShapeRole.GroupOuter.dp,
                bottomStart = PrismShapeRole.GroupInner.dp, bottomEnd = PrismShapeRole.GroupInner.dp),
            RoundedCornerShape(topStart = PrismShapeRole.GroupInner.dp, topEnd = PrismShapeRole.GroupInner.dp,
                bottomStart = PrismShapeRole.GroupOuter.dp, bottomEnd = PrismShapeRole.GroupOuter.dp),
            RoundedCornerShape(PrismShapeRole.GroupOuter.dp),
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

/** 分组行：高 ≥56、水平 16、标题 17/副标题 15、ink 按压。 */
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
                            .prismPressScale(interaction, target = PrismPressScale.CardRow)
                            .prismFocusRing(interaction, RoundedCornerShape(6.dp))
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
            }
            if (trailing != null) {
                trailing()
            } else if (onClick != null) {
                androidx.compose.material3.Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    // 导航性图标需 ≥3:1：用完整 onSurfaceVariant，仅禁用态才压暗。
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/** 分组分隔线（hairline，默认从行标题端缩进）。 */
@Composable
fun GroupDivider(
    modifier: Modifier = Modifier,
    startPadding: Dp = PrismSpace.RowHorizontal,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = startPadding)
            .height(1.dp)
            // 官方 M3：分割线使用 outlineVariant，而不是 onSurface 叠 alpha。
            .background(MaterialTheme.colorScheme.outlineVariant),
    )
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
            style = headlineStyle().copy(fontWeight = androidx.compose.ui.text.font.FontWeight(500)),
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
    trailing: (@Composable () -> Unit)? = null,
) {
    PrismCard(
        modifier = modifier,
        onClick = onClick,
        containerColor = containerColor,
        corner = if (compact) PrismShapeRole.Card else PrismShapeRole.Hero,
        contentPadding = PaddingValues(if (compact) 14.dp else 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Box(
                    Modifier
                        .size(if (compact) 28.dp else 40.dp)
                        // 内圆角必须小于外圆角（卡 16 / padding 20），否则视觉上"嵌死"。
                        .clip(prismShape(if (compact) PrismCorner.Sm else 12f))
                        .background(accent.withAlpha(PrismAlpha.ContainerTint)),
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.material3.Icon(
                        icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(if (compact) 17.dp else PrismIconSize.Badge),
                    )
                }
                Spacer(Modifier.width(if (compact) 8.dp else 12.dp))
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

/**
 * 入口卡：整行（或双列 compact）可点，统一今天页双列卡、教务常用功能与生活页全宽入口。
 */
@Composable
fun PrismEntryCard(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    badge: String? = null,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null,
    containerColor: Color = surfaceColorOf(LocalSurfaceLevel.current.next()),
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    accent: Color = MaterialTheme.colorScheme.primary,
) {
    PrismCard(
        modifier = modifier,
        onClick = onClick,
        containerColor = containerColor,
        contentPadding = PaddingValues(if (compact) 14.dp else 16.dp),
    ) {
        if (compact) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(prismShape(PrismCorner.Sm))
                            .background(accent.withAlpha(PrismAlpha.ContainerTint)),
                        contentAlignment = Alignment.Center,
                    ) {
                        androidx.compose.material3.Icon(
                            icon, contentDescription = null, tint = accent,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                if (badge != null) MetaChip(badge, color = accent.withAlpha(PrismAlpha.ContainerTint))
            }
            Spacer(Modifier.height(8.dp))
            Text(title, style = bodyStyle(), color = contentColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(prismShape(12f))
                            .background(accent.withAlpha(PrismAlpha.ContainerTint)),
                        contentAlignment = Alignment.Center,
                    ) {
                        androidx.compose.material3.Icon(
                            icon, contentDescription = null, tint = accent,
                            modifier = Modifier.size(PrismIconSize.Badge),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                }
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            title,
                            style = bodyStyle(),
                            fontWeight = androidx.compose.ui.text.font.FontWeight(600),
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (badge != null) {
                            Spacer(Modifier.width(8.dp))
                            MetaChip(badge, color = accent.withAlpha(PrismAlpha.ContainerTint))
                        }
                    }
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            subtitle,
                            style = footnoteStyle(),
                            color = prismTextMuted(contentColor),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (onClick != null) {
                    Spacer(Modifier.width(8.dp))
                    androidx.compose.material3.Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = prismTextFaint(contentColor),
                        modifier = Modifier.size(PrismIconSize.Chevron),
                    )
                }
            }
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
    icon: ImageVector? = Icons.Rounded.Notifications,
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
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                IconBadge(icon, container = content.withAlpha(PrismAlpha.ContainerTint), tint = content)
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = bodyStyle(),
                    fontWeight = androidx.compose.ui.text.font.FontWeight(600),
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
                Spacer(Modifier.width(8.dp))
                PrismTextButton(onClick = onAction) {
                    Text(actionLabel, color = content)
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
            .prismFocusRing(interaction, RoundedCornerShape(6.dp), enabled = enabled)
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
            .clip(prismShape(12f))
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
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StaggerItem(shown, 0) {
            // 空态与加载态共用调和容器，图标使用完整的 onContainer 配对。
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(prismShape(PrismShapeRole.Hero))
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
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
    val density = LocalDensity.current
    val shape = remember { PrismShape(PrismCorner.Sm * density.density, 0.4f) }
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
        targetValue = if (pressed && enabled && !loading) PrismShapeRole.SelectedControl else 28f,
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
        AnimatedVisibility(
            visibleState = visibility,
            modifier = modifier.fillMaxWidth(0.92f).widthIn(max = 348.dp),
            enter = PrismSpec.dialogEnter(motion),
            exit = PrismSpec.dialogExit(motion),
        ) {
            Surface(
                modifier = Modifier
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
                color = surfaceColorOf(SurfaceLevel.Card),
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
