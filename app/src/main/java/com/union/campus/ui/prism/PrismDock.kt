package com.union.campus.ui.prism

import android.annotation.SuppressLint
import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBars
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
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
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.glass.ContinuousRoundedCornerShape
import dev.chrisbanes.haze.glass.hazeGlass
import kotlin.math.roundToInt

/**
 * 全面屏底部留白：Dock（含其下方系统导航栏 inset）占用的高度。
 *
 * 页面内容现在铺满到屏幕底部、绘制到 Dock 与系统导航栏后方，因此各页面主滚动容器
 * 需在原有底部留白之外追加这个值，保证末项能滚到 Dock 之上、不被玻璃栏遮住。
 * 由 [PrismNavigationScaffold] 提供：有 Dock 时为 96dp + navigationBars，无 Dock（宽屏 Rail /
 * 详情页）时只等于 navigationBars；默认 0（Preview / 测试 / 未包裹场景）。
 */
public val LocalPrismBottomInset = compositionLocalOf { 0.dp }

/** Tab 自己的稳定留白：即使当前提交路由还是详情，预览 Tab 也预留完整 Dock 高度。 */
val LocalPrismTabBottomInset = compositionLocalOf { 0.dp }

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
 * 选中项沿用 PrismChip/PrismSegmented 的 secondaryContainer/onSecondaryContainer 配色语义，
 * 但指示器本身是「一块清透玻璃」：胶囊圆角（与底栏同款 50 圆角，非方形圆角）
 * 复用与底栏同一 haze 源做半透明玻璃（低 alpha 底色 + 白色低 alpha tint + 上缘 rim 高光），
 * 无源时退回半透明静态玻璃，不再使用有机形状或纯实色。
 *
 * 玻璃：仅在 compact（非 Rail）且 Dock 可见时由 [PrismNavigationScaffold] 注册模糊源，
 * 这里读取 [LocalPrismHazeState] 做清透玻璃；无源（Preview/测试/详情页/宽屏）时退回静态半透明玻璃。
 *
 * 长按滑动选择（scrub-select）：长按 Dock 后胶囊跟手在不同 tab 间滑动，松手切到候选 tab。
 * 不排序、不改 tabs 顺序、不持久化——只改变选中项与本地交互态。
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
    // 选中指示器：胶囊圆角（与底栏同款 50 圆角），不是方形圆角；与按压涟漪的圆形观感一致。
    // 不再使用有机形状。玻璃剪影同样用 ContinuousRoundedCornerShape(50) 交给 haze，圆角吻合。
    val indicatorShape = prismShape(PrismPillRadius)
    val selectedIndex = tabs.indexOf(current).coerceAtLeast(0)
    val density = LocalDensity.current

    // 长按滑动选择（scrub-select）的本地交互态：不排序、不改 tabs 顺序、不持久化。
    var scrubActive by remember { mutableStateOf(false) }
    // 胶囊左边缘的像素位置（相对 Row 内容坐标），跟手时逐帧更新。
    var scrubOffsetPx by remember { mutableFloatStateOf(0f) }
    var scrubCandidate by remember { mutableStateOf<Screen?>(null) }
    // 长按滑动松手后，selectable 的 onClick 仍会在抬起时触发；用截止时间抑制这次误触。
    var suppressClickUntil by remember { mutableLongStateOf(0L) }
    // pointerInput 只按 tabs/格宽重建，闭包里的 onSelect/current 用最新值，避免旧闭包。
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentTab by rememberUpdatedState(current)

    // 玻璃源在 @Preview / 测试 / 详情页 / 宽屏 Rail 中缺省（LocalPrismHazeState == null）：
    // 此时退回原有实色卡片底，几何、指示器动画与语义完全不变。
    val hazeState = LocalPrismHazeState.current
    val dark = LocalPrismDark.current
    // 浅色页面下 surfaceContainer 与页面约 1.06:1 几乎同色；改用卡片/白档
    // （surfaceColorOf(Card)：亮色为纯白，对 Page 约 1.22:1），像一张浮起的卡片。
    val dockSurface = surfaceColorOf(SurfaceLevel.Card)
    // 清透玻璃样式：真胶囊形状 + 更低 alpha 的半透明底（比旧版 0.62 更清透）+ 白色低 alpha
    // tint + 上下缘高光；以入参为键 remember，避免每次重组替换样式。
    val dockGlassShape = remember { ContinuousRoundedCornerShape(50, PrismSmoothing) }
    val dockGlassStyle = rememberPrismGlassStyle(
        shape = dockGlassShape,
        backgroundColor = dockSurface.copy(alpha = if (dark) 0.44f else 0.49f),
        tint = Color.White.copy(alpha = if (dark) 0.10f else 0.05f),
        rimIntensity = if (dark) 0.18f else 0.42f,
        fallbackColor = dockSurface,
    )
    // 有源走 hazeGlass（半透明玻璃显示页面内容）；无源走空 Modifier（实色兜底）。
    val dockGlass = remember(hazeState, dockGlassStyle) {
        if (hazeState != null) {
            Modifier.hazeGlass(
                input = HazeInput.Sources(hazeState),
                style = dockGlassStyle,
                performanceMode = HazePerformanceMode.Balanced,
            )
        } else {
            Modifier
        }
    }

    // 选中指示器的「清透玻璃」：与底栏复用同一 haze 源与玻璃语言——低 alpha 容器底色 +
    // 白色低 alpha tint + 上缘 rim 高光，使选中块像一小片清透玻璃，而不是实色胶囊。
    // 剪影用与 [indicatorShape] 一致的胶囊圆角（50、PrismSmoothing）的 ContinuousRoundedCornerShape，
    // 让 haze 的玻璃圆角与 PrismShape 的连续圆角吻合。以入参为键 remember，避免重组替换样式。
    val indicatorSurfaceColor = MaterialTheme.colorScheme.secondaryContainer
    val indicatorGlassShape = remember {
        ContinuousRoundedCornerShape(50, PrismSmoothing)
    }
    val indicatorGlassStyle = rememberPrismGlassStyle(
        shape = indicatorGlassShape,
        backgroundColor = indicatorSurfaceColor.copy(alpha = if (dark) 0.38f else 0.42f),
        tint = Color.White.copy(alpha = if (dark) 0.08f else 0.10f),
        rimIntensity = if (dark) 0.22f else 0.40f,
        fallbackColor = indicatorSurfaceColor,
    )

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
            .then(dockGlass)
            // 有玻璃时由 GlassStyle 的 rimHighlight 提供高光边；无玻璃（实色兜底）时补 1px 渐变高光描边。
            .then(if (hazeState == null) Modifier.prismEdge(pill) else Modifier),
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
            // Row 与指示器同在 4dp 内边距的内容坐标；itemWidthPx 取内容宽 / tab 数，
            // pointerInput 挂在 Row 上，其坐标天然就是 Row 内部坐标，无需再扣 padding。
            val itemWidthPx = with(density) { itemWidth.toPx() }
            // 指示器左边缘像素位置：只在布局期读取（见下 offset{} lambda）。拖动期由 pointerInput
            // 直接写入 scrubOffsetPx、松手/换选中后由 animate 逐帧收拢进 indicatorOffsetPx；
            // 两条路径都不在组合期读 State，故拖动时整条 Dock 不会每帧重组。
            var indicatorOffsetPx by remember { mutableFloatStateOf(selectedIndex * itemWidthPx) }
            // 非拖拽时（点击/外部 current 变化换选中，或松手后收拢）弹簧动画到选中格；
            // 拖动期跳过，位置完全交给 scrubOffsetPx 跟手。
            LaunchedEffect(selectedIndex, itemWidthPx, scrubActive) {
                if (!scrubActive) {
                    val targetPx = selectedIndex * itemWidthPx
                    if (indicatorOffsetPx != targetPx) {
                        animate(
                            initialValue = indicatorOffsetPx,
                            targetValue = targetPx,
                            animationSpec = motion.fastSpatial(),
                        ) { value, _ -> indicatorOffsetPx = value }
                    }
                }
            }
            Box(
                Modifier
                    // lambda 重载：偏移量在布局阶段读取；lambda 内读 State 只触发布局、不触重组。
                    .offset {
                        // 拖动期直接跟手；否则用 animate 维护的收拢位置。二者都只在布局期读。
                        val px = if (scrubActive) scrubOffsetPx else indicatorOffsetPx
                        IntOffset(px.roundToInt(), 0)
                    }
                    .fillMaxHeight()
                    .fillMaxWidth(1f / tabs.size)
                    // 选中态「清透玻璃」：有 haze 源时复用与底栏同一源做 hazeGlass（低 alpha 容器底色 +
                    // 白色低 alpha tint + 上缘 rim 高光）；无源（Preview/测试/详情页/宽屏）时退回半透明
                    // 静态玻璃：低 alpha 容器色填充 + 顶部白色高光 + 顶部 1px rim + 底部柔和内阴影，
                    // 不退纯实色。几何（fillMaxHeight / 1/格宽）与位置（offset）保持不变。
                    .then(
                        if (hazeState != null) {
                            Modifier.hazeGlass(
                                input = HazeInput.Sources(hazeState),
                                style = indicatorGlassStyle,
                                performanceMode = HazePerformanceMode.Balanced,
                            )
                        } else {
                            Modifier
                                .clip(indicatorShape)
                                .drawWithCache {
                                    val fillAlpha = if (dark) 0.30f else 0.40f
                                    val topAlpha = if (dark) 0.10f else 0.16f
                                    val sheen = Brush.verticalGradient(
                                        colors = listOf(Color.White.copy(alpha = topAlpha), Color.Transparent),
                                        startY = 0f,
                                        endY = size.height * 0.7f,
                                    )
                                    val innerShadow = Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.Black.copy(alpha = if (dark) 0.10f else 0.06f),
                                        ),
                                        startY = size.height * 0.55f,
                                        endY = size.height,
                                    )
                                    onDrawWithContent {
                                        drawContent()
                                        drawRect(color = indicatorSurfaceColor.copy(alpha = fillAlpha))
                                        drawRect(brush = sheen)
                                        drawRect(brush = innerShadow)
                                        drawLine(
                                            color = Color.White.copy(alpha = topAlpha * 0.9f),
                                            start = Offset(0f, 0f),
                                            end = Offset(size.width, 0f),
                                            strokeWidth = 1f,
                                        )
                                    }
                                }
                        },
                    )
                    // testTag 必须排在 offset 之后：排在之前会附着在位移前的静态
                    // 布局包装层上，语义边界不包含位移量，测不出指示器真实移动到哪。
                    .testTag("dock-indicator"),
            )
            Row(
                Modifier
                    .fillMaxSize()
                    .selectableGroup()
                    .pointerInput(tabs, itemWidthPx) {
                        // 长按后跟手滑动：胶囊横向跟随手指，经过哪个 tab 就高亮哪个；
                        // 松手切到候选 tab。不排序、不改 tabs 顺序、不持久化。
                        detectDragGesturesAfterLongPress(
                            onDragStart = { offset ->
                                scrubActive = true
                                val fingerX = offset.x.coerceIn(0f, itemWidthPx * tabs.size)
                                // 胶囊左边缘 = 手指 − 半格，钳制在首尾格内。
                                scrubOffsetPx = (fingerX - itemWidthPx / 2f)
                                    .coerceIn(0f, itemWidthPx * (tabs.size - 1))
                                scrubCandidate = tabs[
                                    (scrubOffsetPx / itemWidthPx).roundToInt()
                                        .coerceIn(0, tabs.lastIndex)
                                ]
                                haptics.select()
                                // 拖拽期间抑制松手后 selectable 的 onClick 误触。
                                suppressClickUntil = Long.MAX_VALUE
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val fingerX = change.position.x
                                    .coerceIn(0f, itemWidthPx * tabs.size)
                                scrubOffsetPx = (fingerX - itemWidthPx / 2f)
                                    .coerceIn(0f, itemWidthPx * (tabs.size - 1))
                                val next = tabs[
                                    (scrubOffsetPx / itemWidthPx).roundToInt()
                                        .coerceIn(0, tabs.lastIndex)
                                ]
                                if (next != scrubCandidate) {
                                    scrubCandidate = next
                                    haptics.tap()
                                }
                            },
                            onDragEnd = {
                                val target = scrubCandidate
                                // 把收拢起点对齐到松手瞬间的位置，避免切回动画值时跳一下。
                                indicatorOffsetPx = scrubOffsetPx
                                scrubActive = false
                                scrubCandidate = null
                                // 抬起后短暂抑制 clickable 的 onClick，避免覆盖刚选中的 tab。
                                suppressClickUntil = SystemClock.uptimeMillis() + 150L
                                if (target != null && target != currentTab) {
                                    haptics.select()
                                    currentOnSelect(target)
                                }
                            },
                            onDragCancel = {
                                indicatorOffsetPx = scrubOffsetPx
                                scrubActive = false
                                scrubCandidate = null
                                suppressClickUntil = SystemClock.uptimeMillis() + 150L
                            },
                        )
                    },
            ) {
                tabs.forEach { tab ->
                    // selectable 语义恒按真实选中（current）；视觉高亮在滑动时跟随候选 tab。
                    val selected = tab == current
                    val active = tab == (scrubCandidate ?: current)
                    val interactionSource = remember { MutableInteractionSource() }
                    val contentColor by animateColorAsState(
                        targetValue = if (active) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = motion.defaultEffects(),
                        label = "dock-color",
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = when {
                            active && motion.enabled -> if (scrubActive) 1.18f else 1.12f
                            else -> 1f
                        },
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
                                    // 长按滑动松手后的误触保护：截止时间内忽略，防止覆盖目标 tab。
                                    if (SystemClock.uptimeMillis() >= suppressClickUntil && !selected) {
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
                                    imageVector = tab.tabIcon(selected = active),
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
// 页面必须铺满全屏并绘制到 Dock/系统导航栏后方，因此这里有意不应用 Scaffold 的
// innerPadding（底部留白改由 LocalPrismBottomInset 交给各页面滚动容器处理）。
@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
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
    // 页面内容在 compact 且 Dock 可见时注册为 Haze 模糊源；状态经 CompositionLocal 下发给 Dock。
    // 详情页（showNavigation=false）与宽屏 Rail 都不注册源，模糊开销只落在可见 Dock 的区块。
    val hazeState = rememberHazeState()
    BoxWithConstraints(modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val showNavigation = current in tabs
        // Dock 是否可见：compact 且当前在 Tab 页。决定 Haze 源、底部留白与渐变。
        val dockShown = !useRail && showNavigation
        val hazeOn = dockShown
        // 系统导航栏 inset（手势条/三键导航）：滚动内容底部留白要用真实像素换算。
        val navBottom = with(LocalDensity.current) {
            WindowInsets.navigationBars.getBottom(this).toDp()
        }
        // 顶部全宽垂直渐变遮罩只从主题主色取色，亮/暗两套透明度。
        val primary = MaterialTheme.colorScheme.primary
        val tint = if (LocalPrismDark.current) 0.16f else 0.12f
        // 根 Box 用 Page 底色铺满整个脚手架（含状态栏与系统导航栏区域）；
        // Scaffold 容器透明，避免盖住顶层渐变，也避免在 Dock/导航栏后方漏出另一层实色。
        Box(Modifier.fillMaxSize().background(surfaceColorOf(SurfaceLevel.Page))) {
            // 顶部全宽垂直渐变：从屏幕最顶（y=0，含状态栏）向下渐隐到透明。
            // 放在内容下层（背景层）：只给页头/页面底色提供柔和的竖向过渡，
            // 不覆盖卡片与文字，避免变成蒙在内容上的色罩；纯绘制层不拦截触摸。
            if (showNavigation) {
                // 状态栏高度在组合期取好（DrawScope 内不能调用 @Composable 的 WindowInsets getter）。
                val statusBarPx = with(LocalDensity.current) {
                    WindowInsets.statusBars.getTop(this).toFloat()
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val endY = statusBarPx + 132.dp.toPx()
                            val brush = Brush.verticalGradient(
                                colors = listOf(
                                    primary.copy(alpha = tint),
                                    primary.copy(alpha = tint * 0.4f),
                                    Color.Transparent,
                                ),
                                startY = 0f,
                                endY = endY,
                            )
                            onDrawBehind { drawRect(brush, size = Size(size.width, endY)) }
                        },
                )
            }
            CompositionLocalProvider(
                LocalPrismHazeState provides hazeState,
                // 有 Dock：8dp 上 + 80dp 胶囊 + 8dp 下 + 导航栏；无 Dock：只留导航栏。
                LocalPrismBottomInset provides if (dockShown) 96.dp + navBottom else navBottom,
                // 以页面身份而非当前提交路由决定内容留白。手势期间 current 不变，
                // 外层 Dock/Rail 仍在提交后才显示；Tab 预览与落定使用完全相同的几何。
                LocalPrismTabBottomInset provides if (useRail) navBottom else 96.dp + navBottom,
            ) {
                Row(Modifier.fillMaxSize()) {
                    if (useRail && showNavigation) {
                        PrismNavigationRail(tabs, current, onSelect, lifeActive = lifeActive)
                    }
                    Scaffold(
                        modifier = Modifier.weight(1f),
                        // 透明容器让根 Box 的 Page 底色与顶部渐变透出；系统栏 inset 由外层统一消费。
                        containerColor = Color.Transparent,
                        // 根因：containerColor 为 Color.Transparent，透明色不在主题配色表中，
                        // contentColor 默认取 contentColorFor(Transparent) 会回落到外层
                        // LocalContentColor（主题根节点默认 Color.Black），使页面内依赖默认前景色
                        // 的文本在深色模式下发黑。显式给出 onSurface，修正整棵内容树。
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        contentWindowInsets = WindowInsets(0),
                        snackbarHost = {
                            // 有 Dock 时 Scaffold 自动把 snackbar 放到 bottomBar 上方；
                            // 无 Dock（详情页）时自己避开系统导航栏，避免贴到手势条。
                            if (dockShown) {
                                snackbarHost()
                            } else {
                                Box(Modifier.navigationBarsPadding()) { snackbarHost() }
                            }
                        },
                        bottomBar = {
                            if (dockShown) {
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
                        content = { _ ->
                            // 传给 NavHost 的 padding 为 0：页面铺满全屏、绘制到 Dock 与系统导航栏
                            // 后方；Dock 作为 bottomBar 覆盖在内容之上，让 Haze 采样到真实滚动内容。
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .then(if (hazeOn) Modifier.hazeSource(hazeState) else Modifier),
                            ) {
                                content(PaddingValues(0.dp))
                            }
                        },
                    )
                }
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
