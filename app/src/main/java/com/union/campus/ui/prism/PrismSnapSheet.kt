package com.union.campus.ui.prism

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.glass.ContinuousRoundedCornerShape
import dev.chrisbanes.haze.glass.hazeGlass
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * SnapSheet（FlClash prism_ui 复刻）：
 * - 双 detent：9/16 ≈ 56.25% 与 0.9
 * - 临界阻尼弹簧（进场与拖拽吸附共用 [PrismSpec.sheetIn]，stiffness 420）
 * - 把手 32×4 r2，顶部留白 6
 * - 内容上滑先撑满 sheet 再滚动、下滑到顶再收回（NestedScrollConnection）
 * - 下拖减高度，只消费到最小档为止的可收缩距离；拖动阶段即时生效，松手/fling 才吸附档位
 * - 进出场共用一条进度：遮罩与面板同时淡入/下落，退出时先冻结高度再下滑
 * - ≥600dp 窗口（平板/横屏）面板限宽 640dp 居中；内容区顶部 8dp 渐隐
 */
object SnapSheetDefaults {
    const val Half = 0.5625f
    const val Full = 0.9f
}

@Composable
fun PrismSnapSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    startAt: Float = SnapSheetDefaults.Half,
    paneTitle: String = "选项面板",
    /**
     * 仅供测试寻址真正的面板节点（如 PrismSnapSheetGeometryTest），默认 null
     * 不影响任何现有调用方。打在带 paneTitle 语义的面板 Box 本身，而不是
     * content() 内部——内部区域已经被顶部把手留白和 navigationBars/ime padding
     * 挤掉一部分高度，不能代表面板的真实几何尺寸。
     */
    panelTestTag: String? = null,
    /**
     * 退场动画播完、面板真正离开组合后回调。调用方在 [visible] 转成 false 的这段时间里
     * 必须继续提供 [content]，在这里再清掉只为退场保留的数据（如发布信息、选择器层级）。
     */
    onHidden: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptics = rememberPrismHaptics()
    val motion = rememberPrismMotion()
    val rootHeight = LocalWindowInfo.current.containerSize.height
    // 平板/横屏判定按窗口宽度：≥600dp 时面板限宽 640dp 居中。
    val rootWidthDp = with(density) { LocalWindowInfo.current.containerSize.width.toDp() }
    val widePanel = rootWidthDp >= 600.dp
    val minPx = rootHeight * SnapSheetDefaults.Half
    val maxPx = rootHeight * SnapSheetDefaults.Full
    val midpoint = (SnapSheetDefaults.Half + SnapSheetDefaults.Full) / 2
    // 松手判定：本次手势内面板净高度变化小于该值就按最近档位吸附，避免抖动被当成方向。
    val detentBiasPx = with(density) { 8.dp.toPx() }

    // 面板高度分数：拖动/嵌套滚动阶段同步改这个值（不经过动画），松手/fling 才吸附到档位。
    val fraction = remember {
        mutableFloatStateOf(startAt.coerceIn(SnapSheetDefaults.Half, SnapSheetDefaults.Full))
    }
    // 0 = 完全收起，1 = 完全展开；遮罩与面板共用同一条进度，进出场严格同步。
    val progress = remember { Animatable(0f) }
    // 退出动画播放期间保持组合，播完再真正移除。
    var mounted by remember { mutableStateOf(visible) }
    // 吸附动画句柄：拖动期间只取消、不重启，避免每个增量都重跑一次弹簧。
    var settleJob by remember { mutableStateOf<Job?>(null) }
    // 本次手势内面板的净高度变化（px）：松手时据此选档位，吸附方向始终与拖动/惯性一致。
    var gestureNetPx by remember { mutableFloatStateOf(0f) }
    val currentOnHidden by rememberUpdatedState(onHidden)

    LaunchedEffect(visible, motion.enabled) {
        if (visible) {
            if (!mounted) {
                settleJob?.cancel()
                settleJob = null
                gestureNetPx = 0f
                fraction.floatValue = startAt.coerceIn(SnapSheetDefaults.Half, SnapSheetDefaults.Full)
            }
            mounted = true
            // §4.4 手势例外：进场与吸附共用 sheetIn，保留无过冲弹簧并经 spec 关闭动效。
            if (motion.enabled) progress.animateTo(1f, motion.spec(PrismSpec.sheetIn))
            else progress.snapTo(1f)
        } else if (mounted) {
            // 冻结当前高度：退出过程中不再按 fraction 重新测量，避免吸附与下滑叠加造成的卡顿。
            settleJob?.cancel()
            settleJob = null
            if (motion.enabled) {
                // 遮罩/面板共用手势面板进度，保留具名退场时序，避免拆开后卸载不同步。
                progress.animateTo(0f, motion.tween(PrismMotion.Quick, PrismMotion.Accelerate))
            } else {
                progress.snapTo(0f)
            }
            mounted = false
            // 组合已移除：调用方可以清掉为退场保留的最后内容。
            currentOnHidden?.invoke()
        }
    }

    if (!mounted) return

    /**
     * 按像素即时调整面板高度，返回真正被消费的像素（被最小/最大档截断后的实际值）。
     * 拖动阶段只改状态、不启动动画，松手后由 [settle] 统一吸附。
     */
    fun dragBy(deltaPx: Float): Float {
        // 退场期间冻结高度：面板已经在按 progress 下滑，此时任何拖动/惯性都不该再改 fraction，
        // 否则就是注释里要避免的「吸附与下滑叠加」。
        if (!visible) return 0f
        val current = fraction.floatValue * rootHeight
        val target = (current + deltaPx).coerceIn(minPx, maxPx)
        val consumed = target - current
        if (consumed != 0f) {
            settleJob?.cancel()
            settleJob = null
            fraction.floatValue = target / rootHeight
            gestureNetPx += consumed
        }
        return consumed
    }

    /** 吸附到档位：拖动期间的即时高度先落地，再统一动画过去。 */
    fun settle(target: Float) {
        // 退场已经在跑：退出路径只取消了旧弹簧，这里再拦一次，避免退场途中又启动新的吸附。
        if (!visible) return
        val destination = target.coerceIn(SnapSheetDefaults.Half, SnapSheetDefaults.Full)
        settleJob?.cancel()
        settleJob = null
        if (!motion.enabled || fraction.floatValue == destination) {
            fraction.floatValue = destination
            return
        }
        settleJob = scope.launch {
            animate(
                initialValue = fraction.floatValue,
                targetValue = destination,
                // §4.4 吸附与拖动时序耦合，不入离散格；保留具名弹簧并过 snap 闸。
                animationSpec = motion.spec(PrismSpec.sheetIn),
            ) { value, _ -> fraction.floatValue = value }
        }
    }

    /** 手势结束该停在哪一档：方向跟随本次净移动，几乎没动就取最近档位。 */
    fun settleDetent() {
        val net = gestureNetPx
        gestureNetPx = 0f
        settle(
            when {
                net > detentBiasPx -> SnapSheetDefaults.Full
                net < -detentBiasPx -> SnapSheetDefaults.Half
                fraction.floatValue > midpoint -> SnapSheetDefaults.Full
                else -> SnapSheetDefaults.Half
            },
        )
    }

    // visible / detentBiasPx 也在键里：连接对象会被 remember 住，若不重建，闭包里的
    // 「是否已退场」和松手偏置会一直是首次组合时的旧值。
    val scrollConnection = remember(rootHeight, minPx, maxPx, motion.enabled, visible, detentBiasPx) {
        object : NestedScrollConnection {
            // 上滑：面板未到最高档时先撑满面板，剩下的才交给内容滚动。
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (dy < 0f) {
                    // dy < 0 是向上拖：高度增加量 = -dy，dragBy 内部按到最高档的剩余距离截断。
                    val consumed = dragBy(-dy)
                    if (consumed > 0f) return Offset(0f, -consumed)
                }
                return Offset.Zero
            }

            // 下滑：内容已到顶，下拖收缩面板。只消费真正用于收缩的像素，
            // 到最小档后剩余部分交回调用方（例如继续触发下拉刷新）。
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                val dy = available.y
                if (dy > 0f) {
                    // dy > 0 是向下拖：高度减少量 = dy，上限是当前到最小高度的可收缩距离。
                    val shrinkable = fraction.floatValue * rootHeight - minPx
                    if (shrinkable > 0f) {
                        val want = dy.coerceAtMost(shrinkable)
                        val applied = -dragBy(-want)
                        if (applied > 0f) return Offset(0f, applied)
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                // 松手/fling 结束：统一吸附到档位，不留在中途高度。
                settleDetent()
                return Velocity.Zero
            }
        }
    }

    // 仅顶角圆角，底角恒为 0（不取 GroupInner），拼角走底层工厂。
    val topShape = remember(density.density) {
        prismCornersShapePx(
            topLeftPx = PrismCorner.Sheet * density.density,
            topRightPx = PrismCorner.Sheet * density.density,
            bottomRightPx = 0f,
            bottomLeftPx = 0f,
        )
    }
    val handleShape = prismShape(PrismHairlineRadius)
    val sheetSurface = surfaceColorOf(SurfaceLevel.Page)

    // Dialog 窗口内读取主窗口提供的模糊源（CompositionLocal 会继承进 Dialog 内容）；
    // 缺省为空（预览/测试/无 Scaffold）时面板保持原实色，拖拽/嵌套滚动/语义不变。
    val hazeState = LocalPrismHazeState.current
    val sheetDark = LocalPrismDark.current
    // 玻璃样式：顶部圆角 38dp（与 topShape 同源）+ 半透明 sheet 底色/低透明 tint。
    val sheetGlassShape = remember(density.density) {
        ContinuousRoundedCornerShape(
            topStart = PrismCorner.Sheet.dp,
            topEnd = PrismCorner.Sheet.dp,
            bottomEnd = 0.dp,
            bottomStart = 0.dp,
            smoothing = PrismSmoothing,
        )
    }
    val panelAlpha = if (sheetDark) 0.62f else 0.72f
    val sheetGlassStyle = rememberPrismGlassStyle(
        shape = sheetGlassShape,
        backgroundColor = sheetSurface.copy(alpha = panelAlpha),
        tint = sheetSurface.copy(alpha = 0.10f),
        rimIntensity = if (sheetDark) 0.16f else 0.36f,
        fallbackColor = sheetSurface,
    )
    val sheetGlass = remember(hazeState, sheetGlassStyle) {
        if (hazeState != null) {
            Modifier.hazeGlass(input = HazeInput.Sources(hazeState), style = sheetGlassStyle)
        } else {
            Modifier
        }
    }
    // 顶部渐隐底色：玻璃态用半透明面板色，避免整条盖住玻璃；实色态沿用原 sheet 色。
    val fadeBase = if (hazeState != null) sheetSurface.copy(alpha = panelAlpha) else sheetSurface

    PrismSheetWindow(visible, onDismiss, modifier) {
        val scrimColor = MaterialTheme.colorScheme.scrim
            .withAlpha(if (LocalPrismDark.current) PrismAlpha.ScrimDark else PrismAlpha.ScrimLight)
        Box(
            Modifier
                .fillMaxSize()
                .clearAndSetSemantics { }
                .graphicsLayer { alpha = progress.value }
                .background(scrimColor)
                .pointerInput(visible) {
                    detectTapGestures { if (visible) onDismiss() }
                },
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                // 平板/横屏：面板宽度上限 640dp 并水平居中；窄屏仍占满。圆角/拖拽/遮罩不受影响。
                .then(if (widePanel) Modifier.widthIn(max = 640.dp) else Modifier)
                .fillMaxWidth()
                .layout { measurable, constraints ->
                    // 高度在测量期读取：拖动/吸附时只重测面板这一块，不重组面板内容。
                    val height = (fraction.floatValue * rootHeight)
                        .roundToInt()
                        .coerceIn(0, constraints.maxHeight)
                    val placeable = measurable.measure(
                        Constraints.fixed(constraints.maxWidth, height),
                    )
                    layout(constraints.maxWidth, height) { placeable.place(0, 0) }
                }
                .then(if (panelTestTag != null) Modifier.testTag(panelTestTag) else Modifier)
                .semantics {
                    this.paneTitle = paneTitle
                    dismiss {
                        if (visible) {
                            onDismiss()
                            true
                        } else false
                    }
                    // 非触屏无障碍动作：按当前档位只暴露能改变档位的那一条，
                    // 展开到 Full、收起到 Half，复用现有 settle 吸附逻辑。
                    val atFull = fraction.floatValue > midpoint
                    customActions = if (atFull) {
                        listOf(
                            CustomAccessibilityAction("收起面板") {
                                settle(SnapSheetDefaults.Half)
                                true
                            },
                        )
                    } else {
                        listOf(
                            CustomAccessibilityAction("展开面板") {
                                settle(SnapSheetDefaults.Full)
                                true
                            },
                        )
                    }
                }
                .graphicsLayer { translationY = (1f - progress.value) * size.height }
                .draggable(
                    orientation = Orientation.Vertical,
                    // delta > 0 是向下拖：直接减高度，松手再吸附。
                    state = rememberDraggableState { delta -> dragBy(-delta) },
                    onDragStopped = { velocity ->
                        val v = velocity / rootHeight
                        // 手柄拖动自己按速度选档，别把手势净变化留给下一次嵌套滚动。
                        gestureNetPx = 0f
                        if (v > 1.2f) {
                            haptics.tap()
                            settleJob?.cancel()
                            settleJob = null
                            onDismiss()
                        } else {
                            val target = if (v < -0.05f || fraction.floatValue > midpoint) {
                                SnapSheetDefaults.Full
                            } else {
                                SnapSheetDefaults.Half
                            }
                            haptics.select()
                            settle(target)
                        }
                    },
                )
                // 面板是浮层：顶缘渐变阴影 + 顶边高光，排在裁剪与背景之前。
                // 有玻璃源时 hazeGlass 画半透明玻璃面板；无源时实色面板。
                .prismShadow(topShape, PrismElevation.Floating)
                .then(sheetGlass)
                .clip(topShape)
                .background(if (hazeState != null) Color.Transparent else sheetSurface)
                .nestedScroll(scrollConnection),
        ) {
            // 边到边 + 键盘：面板内容随 IME 抬高，避免输入框/选项被键盘遮挡。
            Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 6.dp)
                        .width(32.dp)
                        .height(4.dp)
                        .clip(handleShape)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.withAlpha(PrismAlpha.Grip)),
                )
                Box(Modifier.weight(1f)) {
                    content()
                    // 内容区顶部 8dp 渐隐：正文从把手下方淡出，既不直接贴住把手，
                    // 滚动时也有“内容在此消失”的连续性。渐变用面板同色，且不挂
                    // pointerInput，不拦截点击与无障碍语义。
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(fadeBase, fadeBase.withAlpha(0f)),
                                ),
                            ),
                    )
                }
            }
        }
    }
}

/** The platform window owns modal keyboard/accessibility focus; the content keeps Prism's detents. */
@Composable
private fun PrismSheetWindow(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = { if (visible) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = visible,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        // Keep the authored scrim, without a second platform dim layer.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        val dark = LocalPrismDark.current
        DisposableEffect(window, dark) {
            window?.let {
                it.setDimAmount(0f)
                // Only the Prism progress owns entry/exit, not a second platform window fade.
                it.setWindowAnimations(0)
                val controller = WindowCompat.getInsetsController(it, it.decorView)
                controller.isAppearanceLightStatusBars = !dark
                controller.isAppearanceLightNavigationBars = !dark
            }
            onDispose { }
        }
        Box(modifier.fillMaxSize(), content = content)
    }
}
