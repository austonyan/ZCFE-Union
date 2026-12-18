package com.union.campus.ui.prism

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.House
import com.composables.icons.lucide.Lucide
import com.union.campus.navigation.Screen
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.glass.ContinuousRoundedCornerShape
import dev.chrisbanes.haze.glass.hazeGlass

/**
 * tab 图标选择：选中取实心图标，未选优先描边图标，其次回落实心图标，均缺省时用 Home。
 * 函数名与 [Screen.tabIcon] 属性同名，调用方以 `tab.tabIcon(selected)` 形式与属性读取区分。
 */
internal fun Screen.tabIcon(selected: Boolean): ImageVector =
    if (selected) {
        tabIcon ?: Lucide.House
    } else {
        tabIconOutlined ?: tabIcon ?: Lucide.House
    }

/**
 * 生活页洗浴状态语义：[show] 时声明「洗浴中」状态描述，否则不声明。
 * 原位替换 Dock/Rail 各自的手写 semantics，链上位置不变。
 */
@Composable
internal fun Modifier.prismLifeActiveSemantics(show: Boolean): Modifier =
    semantics { if (show) stateDescription = "洗浴中" }

/** 生活页洗浴中状态点：成功色 6dp 圆点；对齐与偏移由调用方经 [modifier] 承接（Dock 带偏移、Rail 无）。 */
@Composable
internal fun LifeActiveDot(
    show: Boolean,
    modifier: Modifier = Modifier,
) {
    if (show) {
        PrismStatusDot(
            color = PrismStatus.success(),
            modifier = modifier,
            size = 6,
        )
    }
}

/**
 * Prism 底部 dock：选中胶囊滑动、图标/文字颜色过渡、触感反馈。
 * 选中项沿用 PrismChip/PrismSegmented 的 secondaryContainer/onSecondaryContainer 配色；
 * 胶囊形状保留导航指示器自身的形态。
 * 与分组列表/卡片共享调和色阶；中等及以上窗口由原生 NavigationRail 接替。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PrismDock(
    tabs: List<Screen>,
    current: Screen?,
    onSelect: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    lifeActive: Boolean = false,
) {
    if (tabs.isEmpty()) return
    val haptics = rememberPrismHaptics()
    val motion = rememberPrismMotion()
    val pill = prismShape(PrismPillRadius)
    // 选中指示器用有机形状点缀（不替换底栏本体的胶囊）。
    val indicatorShape = rememberPrismOrganicShape(MaterialShapes.Cookie4Sided)
    val selectedIndex = tabs.indexOf(current).coerceAtLeast(0)

    // 玻璃源在 @Preview / 测试中缺省（LocalPrismHazeState == null）：此时退回原有实色
    // 卡片底，几何、指示器动画与语义完全不变。
    val hazeState = LocalPrismHazeState.current
    val dark = LocalPrismDark.current
    // 浅色页面下 surfaceContainer 与页面约 1.06:1 几乎同色；改用卡片/白档
    // （surfaceColorOf(Card)：亮色为纯白，对 Page 约 1.22:1），像一张浮起的卡片。
    val dockSurface = surfaceColorOf(SurfaceLevel.Card)
    // 玻璃样式：真胶囊形状 + 半透明卡片底色/低透明 tint + 适度上下缘高光；
    // 以入参为键 remember，避免每次重组替换样式。
    val dockGlassShape = remember { ContinuousRoundedCornerShape(50, PrismSmoothing) }
    val dockGlassStyle = rememberPrismGlassStyle(
        shape = dockGlassShape,
        backgroundColor = dockSurface.copy(alpha = if (dark) 0.55f else 0.62f),
        tint = dockSurface.copy(alpha = 0.10f),
        rimIntensity = if (dark) 0.18f else 0.42f,
        fallbackColor = dockSurface,
    )
    // 有源走 hazeGlass（玻璃背景半透明显示）；无源走空 Modifier。
    val dockGlass = remember(hazeState, dockGlassStyle) {
        if (hazeState != null) {
            Modifier.hazeGlass(input = HazeInput.Sources(hazeState), style = dockGlassStyle)
        } else {
            Modifier
        }
    }

    Surface(
        modifier = modifier
            // 底栏几何（可测不变量）：胶囊底边 = 窗口底边 − 导航栏 inset − 调用方外边距，
            // 胶囊自身高度恒为 80dp，不随 inset 缩放。inset 由 Dock 自己消费，
            // 与 PrismNavigationRail 的 windowInsets 保持一致；否则边到边布局下
            // 手势条/三键导航会压住胶囊底部。几何回归可比对 dock 节点的
            // bottom 与 WindowInsets.navigationBars.bottom 之差来验证。
            .navigationBarsPadding()
            .fillMaxWidth()
            .height(80.dp)
            // 浮层落影：底栏是浮在页面上的重点容器。落影排在玻璃之前，玻璃画在其上可见。
            .prismShadow(pill, PrismElevation.Floating)
            .then(dockGlass),
        shape = pill,
        // 有玻璃源时 Surface 自身背景透明，把卡片底交给 hazeGlass；否则维持实色卡片底。
        color = if (hazeState != null) Color.Transparent else dockSurface,
        // 透明底会让默认 contentColor 失去来源；显式给出与实色卡片底一致的 onSurface。
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(4.dp)) {
            val itemWidth = maxWidth / tabs.size.toFloat()
            val indicatorOffset by animateDpAsState(
                targetValue = itemWidth * selectedIndex,
                animationSpec = motion.fastSpatial(),
                label = "dock-indicator",
            )
            Box(
                Modifier
                    // lambda 重载：偏移量在布局阶段读取，动画每帧只触发布局而非重组。
                    .offset { IntOffset(indicatorOffset.roundToPx(), 0) }
                    .fillMaxHeight()
                    .fillMaxWidth(1f / tabs.size)
                    .clip(indicatorShape)
                    .background(
                        MaterialTheme.colorScheme.secondaryContainer,
                    )
                    // testTag 必须排在 offset 之后：排在之前会附着在位移前的静态
                    // 布局包装层上，语义边界不包含位移量，测不出指示器真实移动到哪。
                    .testTag("dock-indicator"),
            )
            Row(Modifier.fillMaxSize().selectableGroup()) {
                tabs.forEach { tab ->
                    val selected = tab == current
                    val interactionSource = remember { MutableInteractionSource() }
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = motion.defaultEffects(),
                        label = "dock-color",
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected && motion.enabled) 1.12f else 1f,
                        animationSpec = motion.fastSpatial(),
                        label = "dock-icon-scale",
                    )
                    Box(
                        modifier = Modifier
                            .testTag("dock-tab-${tabs.indexOf(tab)}")
                            .weight(1f)
                            .fillMaxHeight()
                            .prismPressChain(interactionSource, pill, target = PrismPressScale.Dock)
                            .prismLifeActiveSemantics(show = lifeActive && tab == Screen.Life)
                            .selectable(
                                selected = selected,
                                interactionSource = interactionSource,
                                indication = LocalIndication.current,
                                role = Role.Tab,
                                onClick = {
                                    if (!selected) {
                                        haptics.select()
                                        onSelect(tab)
                                    }
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box {
                                Icon(
                                    imageVector = tab.tabIcon(selected = selected),
                                    contentDescription = null,
                                    tint = contentColor,
                                    modifier = Modifier.size(PrismIconSize.Dock).scale(iconScale),
                                )
                                LifeActiveDot(
                                    show = lifeActive && tab == Screen.Life,
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 3.dp, y = (-2).dp),
                                )
                            }
                            Text(
                                text = tab.title,
                                color = contentColor,
                                style = dockLabelStyle(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Compact 保留五项 Dock；Medium+ 改为原生导航轨，共享同一返回栈。 */
@Composable
fun PrismNavigationScaffold(
    tabs: List<Screen>,
    current: Screen?,
    onSelect: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    lifeActive: Boolean = false,
    snackbarHost: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    // 页面滚动内容注册为 Haze 模糊源；state 经 CompositionLocal 下发，Dock 与
    // Dialog（SnapSheet/AlertDialog）都从这里取用，保证同一窗口共享一份模糊源。
    val hazeState = rememberHazeState()
    BoxWithConstraints(modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val showNavigation = current in tabs
        CompositionLocalProvider(LocalPrismHazeState provides hazeState) {
            Row(Modifier.fillMaxSize()) {
                if (useRail && showNavigation) {
                    PrismNavigationRail(tabs, current, onSelect, lifeActive = lifeActive)
                }
                Scaffold(
                    modifier = Modifier.weight(1f),
                    containerColor = surfaceColorOf(SurfaceLevel.Page),
                    snackbarHost = snackbarHost,
                    bottomBar = {
                        if (!useRail && showNavigation) {
                            PrismDock(
                                tabs = tabs,
                                current = current,
                                onSelect = onSelect,
                                lifeActive = lifeActive,
                                modifier = Modifier
                                    .testTag("compact-navigation")
                                    .padding(horizontal = PrismSpace.Page, vertical = 8.dp),
                            )
                        }
                    },
                    content = { padding ->
                        // 内容 Box 覆盖整个 Scaffold 绘制区（含 Dock 身后），
                        // 让 Dock 玻璃能采样到页面滚动内容。
                        Box(Modifier.fillMaxSize().hazeSource(hazeState)) {
                            content(padding)
                        }
                    },
                )
            }
        }
    }
}

@Composable
fun PrismNavigationRail(
    tabs: List<Screen>,
    current: Screen?,
    onSelect: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    lifeActive: Boolean = false,
) {
    val haptics = rememberPrismHaptics()
    NavigationRail(
        modifier = modifier
            .testTag("medium-navigation")
            .width(96.dp)
            .fillMaxHeight()
            .verticalScroll(rememberScrollState()),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical),
    ) {
        tabs.forEach { tab ->
            val selected = tab == current
            // 小屏 Dock 使用滑动胶囊与图标缩放；中大屏 Rail 保留 M3 指示器，按 M11 登记为形态差异。
            NavigationRailItem(
                selected = selected,
                onClick = {
                    if (!selected) {
                        haptics.select()
                        onSelect(tab)
                    }
                },
                icon = {
                    Box {
                        Icon(
                            tab.tabIcon(selected = selected),
                            contentDescription = null,
                        )
                        LifeActiveDot(
                            show = lifeActive && tab == Screen.Life,
                            modifier = Modifier.align(Alignment.TopEnd),
                        )
                    }
                },
                label = {
                    Text(tab.title, style = dockLabelStyle(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                modifier = Modifier.prismLifeActiveSemantics(show = lifeActive && tab == Screen.Life),
            )
        }
    }
}
