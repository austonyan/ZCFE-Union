package com.union.campus.ui.prism

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.AnimationVector
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.DurationBasedAnimationSpec
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VectorizedFiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalContext

/** 统一动效 token：时长、缓动与弹簧。 */
object PrismMotion {
    const val Instant = 90
    const val Fast = 140
    const val Quick = 180
    const val NavEnter = 210
    const val Standard = 220
    const val PushFade = 240
    const val Emphasized = 300
    const val Slow = 500
    const val Shimmer = 1500

    // 既有组件节奏只收编命名，不并入相邻时长档，以保留原有手感。
    const val TextSwap = 160
    const val RefreshRotation = 900
    const val MessageDwell = 3200L
    const val ActionDwell = 5000L
    const val StaggerStep = 50
    const val DialogExitExtra = 20
    // 品牌扫光与消息停留即使同值，也各自维护独立语义。
    const val BrandScan = 3200
    /** 图表逐柱入场步进（ElectricBarChart.kt 由生活图表组接入）。 */
    const val ChartStagger = 30

    val StandardEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val Decelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val Accelerate = CubicBezierEasing(0.3f, 0f, 1f, 1f)

    fun <T> tween(
        durationMillis: Int = Standard,
        delayMillis: Int = 0,
    ): TweenSpec<T> =
        tween(durationMillis = durationMillis, delayMillis = delayMillis, easing = StandardEasing)

    /** 指定缓动的补间：进场用 Decelerate，退场用 Accelerate。 */
    fun <T> tween(
        durationMillis: Int,
        easing: Easing,
    ): TweenSpec<T> =
        androidx.compose.animation.core.tween(durationMillis = durationMillis, easing = easing)

    fun <T> springSmooth(stiffness: Float = 380f): FiniteAnimationSpec<T> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = stiffness)

    fun <T> springSnappy(stiffness: Float = 720f): FiniteAnimationSpec<T> =
        spring(dampingRatio = 0.82f, stiffness = stiffness)

    /**
     * 非组合入口：读取系统「动画时长缩放」与「过渡动画缩放」。
     * 任一为 0 即视为用户关闭动画（开发者选项 / 无障碍减少动效）。
     * 本配置只认开闭，不额外按 0.5×/2× 等倍率改写时长或弹簧参数。
     * 组件内优先使用 [rememberPrismMotion]，以便同一处读取、统一退化。
     */
    fun animationsEnabled(context: Context): Boolean {
        val resolver = context.contentResolver
        val animator = Settings.Global.getFloat(
            resolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
        val transition = Settings.Global.getFloat(
            resolver,
            Settings.Global.TRANSITION_ANIMATION_SCALE,
            1f,
        )
        return animator > 0f && transition > 0f
    }
}

/**
 * 语义化动效规格：页面/标签/面板/按压统一从这里取，
 * 避免各处手写时长与缓动导致节奏漂移。
 */
object PrismSpec {
    // 按压/入场弹簧参数仅收编命名（数值保留，不得借收编改值）；
    // 阻尼与 springSmooth(1f)/springSnappy(0.82f) 均不同，故仍走 spring() 并具名引用。
    private const val PressDownDampingRatio = 0.7f
    private const val PressDownStiffness = 900f
    private const val PressUpDampingRatio = 0.9f
    private const val PressUpStiffness = 500f
    private const val EntranceDampingRatio = 0.7f
    private const val EntranceStiffness = 320f
    private const val WheelSettleStiffness = Spring.StiffnessMediumLow

    /** 课表跟手松手吸附例外（§4.4）：与手势时序耦合，只命名原刚度，不离散入格。 */
    const val TimetableSettleStiffness = Spring.StiffnessMediumLow

    /** Compact Dock 指示胶囊的弹簧刚度；保留原有 560f 手感。 */
    const val DockIndicatorStiffness = 560f

    /** 居中确认框进场：淡入 + 轻微缩放。 */
    fun dialogEnter(motion: PrismMotionConfig): EnterTransition = motion.transitions.dialogEnter

    /** 居中确认框退场：effects 淡出 + spatial 缩小。 */
    fun dialogExit(motion: PrismMotionConfig): ExitTransition = motion.transitions.dialogExit

    /** 轻提示进场规格；仅动效开启时使用，关闭时由宿主直接禁用转场。 */
    fun snackbarEnter(motion: PrismMotionConfig): EnterTransition = motion.transitions.snackbarEnter

    /** 轻提示退场规格；仅动效开启时使用，关闭时由宿主直接禁用转场。 */
    fun snackbarExit(motion: PrismMotionConfig): ExitTransition = motion.transitions.snackbarExit

    /** 标签页：fade-through + 0.98→1 微缩放，退场略微放大避免画面塌陷。 */
    fun tabEnter(motion: PrismMotionConfig): EnterTransition = motion.transitions.tabEnter
    fun tabExit(motion: PrismMotionConfig): ExitTransition = motion.transitions.tabExit

    /**
     * 内容替换：先退场、再延迟淡入，无 tab 的微缩放。
     * 延迟保留具名时长下限，并至少等 fastEffects 退场结束；曲线取 scheme，
     * 减少动效时连尺寸转场一起取消。
     */
    fun fadeThrough(motion: PrismMotionConfig): ContentTransform =
        if (motion.enabled) {
            motion.transitions.fadeThroughEnter togetherWith motion.transitions.fadeThroughExit
        } else {
            ContentTransform(
                targetContentEnter = EnterTransition.None,
                initialContentExit = ExitTransition.None,
                sizeTransform = null,
            )
        }

    /** 详情页 push：约 24dp 位移，不再满屏横滑。 */
    fun pushEnter(motion: PrismMotionConfig): EnterTransition = motion.transitions.pushEnter
    fun pushExit(motion: PrismMotionConfig): ExitTransition = motion.transitions.pushExit

    /** pop：push 的对称方向。 */
    fun popEnter(motion: PrismMotionConfig): EnterTransition = motion.transitions.popEnter
    fun popExit(motion: PrismMotionConfig): ExitTransition = motion.transitions.popExit

    /** 面板：临界阻尼，避免过冲露出底部缝隙。进场与拖拽吸附共用此规格。 */
    val sheetIn: FiniteAnimationSpec<Float> = PrismMotion.springSmooth(420f)

    /**
     * GPA 指针落位：复刻此前借用 [sheetIn] 的临界阻尼 420 规格（数值保留），
     * 独立语义避免指针借用面板进场规格；不复用阻尼 0.7/刚度 320 的 [entranceBouncy] 以免改变手感。
     */
    val pointerLand: FiniteAnimationSpec<Float> = PrismMotion.springSmooth(420f)

    /** 滚轮松手吸附：保留原中低刚度与无回弹阻尼，组件不再透传 Compose 刚度常量。 */
    val wheelSettle: FiniteAnimationSpec<Float> = PrismMotion.springSmooth(WheelSettleStiffness)

    /** 按压：按下快、回弹略慢。 */
    val pressDown: FiniteAnimationSpec<Float> =
        spring<Float>(dampingRatio = PressDownDampingRatio, stiffness = PressDownStiffness)
    val pressUp: FiniteAnimationSpec<Float> =
        spring<Float>(dampingRatio = PressUpDampingRatio, stiffness = PressUpStiffness)

    /** 入场强调：轻微过冲的落位（引导完成勾选等），比 [pressDown] 软。 */
    val entranceBouncy: FiniteAnimationSpec<Float> =
        spring<Float>(dampingRatio = EntranceDampingRatio, stiffness = EntranceStiffness)
}

/** 每份配置缓存一组成对转场，避免重组/快速切页时重建 slide lambda 与延迟包装。 */
internal class PrismTransitionSpecs(motion: PrismMotionConfig) {
    // 普通转场用 default × effects/spatial；tab 退场是快速让位，两段同取 fast。
    val tabEnter = fadeIn(motion.defaultEffects()) +
        scaleIn(initialScale = 0.98f, animationSpec = motion.defaultSpatial())
    val tabExit = fadeOut(motion.fastEffects()) +
        scaleOut(targetScale = 1.01f, animationSpec = motion.fastSpatial())

    // 保留原几何比例与 push/pop 对称方向：前景 /12，背景 /24，不是时长 token。
    val pushEnter = slideInHorizontally(animationSpec = motion.defaultSpatial()) { it / 12 } +
        fadeIn(motion.defaultEffects())
    val pushExit = slideOutHorizontally(animationSpec = motion.defaultSpatial()) { -it / 24 } +
        fadeOut(motion.defaultEffects())
    val popEnter = slideInHorizontally(animationSpec = motion.defaultSpatial()) { -it / 24 } +
        fadeIn(motion.defaultEffects())
    val popExit = slideOutHorizontally(animationSpec = motion.defaultSpatial()) { it / 12 } +
        fadeOut(motion.defaultEffects())

    // dialog 是允许 slowSpatial 的 hero 入场；alpha 仍走非空间的 defaultEffects。
    val dialogEnter = fadeIn(motion.defaultEffects()) +
        scaleIn(initialScale = 0.92f, animationSpec = motion.slowSpatial())
    val dialogExit = fadeOut(motion.defaultEffects()) +
        scaleOut(targetScale = 0.94f, animationSpec = motion.defaultSpatial())
    val snackbarEnter = slideInVertically(animationSpec = motion.defaultSpatial()) { it } +
        fadeIn(motion.defaultEffects())
    val snackbarExit = slideOutVertically(animationSpec = motion.defaultSpatial()) { it } +
        fadeOut(motion.defaultEffects())

    val fadeThroughExit = fadeOut(motion.fastEffects())
    val fadeThroughEnter = fadeIn(
        if (motion.enabled) {
            // 弹簧没有 delayMillis 入口：只包装时间轴，不复制/反推 scheme 的参数。
            val exit = motion.fastEffects<Float>().vectorize(Float.VectorConverter)
            val zero = AnimationVector1D(0f)
            val one = AnimationVector1D(1f)
            val delayNanos = maxOf(
                PrismMotion.Instant * 1_000_000L,
                exit.getDurationNanos(one, zero, zero),
            )
            DelayedPrismSpec(motion.defaultEffects(), delayNanos)
        } else {
            motion.defaultEffects()
        },
    )
}

/** 仅编排“何时开始”；实际曲线、总时长与结束速度仍由主题规格决定。 */
private class DelayedPrismSpec<T>(
    private val spec: FiniteAnimationSpec<T>,
    private val delayNanos: Long,
) : FiniteAnimationSpec<T> {
    override fun <V : AnimationVector> vectorize(
        converter: TwoWayConverter<T, V>,
    ): VectorizedFiniteAnimationSpec<V> {
        val animation = spec.vectorize(converter)
        return object : VectorizedFiniteAnimationSpec<V> by animation {
            override fun getDurationNanos(initialValue: V, targetValue: V, initialVelocity: V): Long =
                delayNanos + animation.getDurationNanos(initialValue, targetValue, initialVelocity)

            override fun getValueFromNanos(
                playTimeNanos: Long,
                initialValue: V,
                targetValue: V,
                initialVelocity: V,
            ): V = if (playTimeNanos < delayNanos) initialValue else animation.getValueFromNanos(
                playTimeNanos - delayNanos, initialValue, targetValue, initialVelocity,
            )

            override fun getVelocityFromNanos(
                playTimeNanos: Long,
                initialValue: V,
                targetValue: V,
                initialVelocity: V,
            ): V = if (playTimeNanos < delayNanos) initialVelocity else animation.getVelocityFromNanos(
                playTimeNanos - delayNanos, initialValue, targetValue, initialVelocity,
            )
        }
    }
}

// 仅供没有根部 Provider 的独立预览/测试兜底；正式链路必须消费主题提供的 scheme。
private val FallbackPrismMotionScheme = MotionScheme.expressive()

/**
 * 组合内动效配置：系统关闭动画时，本工厂输出的 Prism spec 统一退化为 [snap]。
 *
 * 方案说明：`PrismMotion.tween/spring*` 是普通函数，读系统设置需要 Context，无法直接感知开关。
 * 因此由 [PrismMotionProvider] 在应用根部观察一次系统设置，把配置经 [LocalPrismMotionConfig]
 * 下发；组件统一调用 [rememberPrismMotion] 取同一份配置，再把 spec 交给动画 API。
 * [prismAnimationsEnabled] 通过 ContentObserver 监听设置变化，开关切换后随重组自动生效。
 *
 * 根部只观察一次的好处：同屏几十个卡片/按钮/指示不再各自读两次系统设置、各注册两个
 * ContentObserver，额外读取与注册数量不再随组件数增长。
 *
 * 原生 M3 减少动效已知例外（10-M7，以下均未宣称接入本配置）：
 * - 主题与 Prism 桥虽共用 scheme，原生组件仍不经过本配置的 snap 闸。
 * - `PrismDock.kt` 的 `NavigationRailItem` 选中指示器仍走 M3 默认动画。
 * - [PrismSlider] 的原生 Slider、[PrismDropdownField] 的菜单/尾部图标仍走 M3 默认动画。
 * - [PrismRefreshContainer] 使用 M3 默认 indicator（与此前今日页直用原生下拉刷新容器一致），
 *   该指示器与 [PrismRefreshButton] 的旋转同读 refreshing；原生下拉刷新容器的
 *   指示器动画与手势/回位实现本身尚未注入本配置。
 * 真机验证状态：上述原生例外尚未验证。需逐项检查系统两项动画缩放为零及运行期切换，
 * 不得以 Prism 自定义动效已 snap 推断原生组件也已停止动画。
 */
@Immutable
@Suppress("UNCHECKED_CAST")
class PrismMotionConfig internal constructor(
    /** 系统是否允许播放动画；为 false 时所有 spec 均为 [snap]。 */
    val enabled: Boolean,
    private val scheme: MotionScheme = FallbackPrismMotionScheme,
) {
    // Provider 以 remember(scheme, enabled) 缓存配置；六格在配置内各求值一次，
    // 即使自定义 scheme 每次返回新 spec，反复取用也不改变实例身份。
    // 与 MotionScheme 本身的泛型契约一致：值类型留到 vectorize(TwoWayConverter) 时确定。
    private val fastEffectsSpec = if (enabled) scheme.fastEffectsSpec<Any>() else snap()
    private val defaultEffectsSpec = if (enabled) scheme.defaultEffectsSpec<Any>() else snap()
    private val slowEffectsSpec = if (enabled) scheme.slowEffectsSpec<Any>() else snap()
    private val fastSpatialSpec = if (enabled) scheme.fastSpatialSpec<Any>() else snap()
    private val defaultSpatialSpec = if (enabled) scheme.defaultSpatialSpec<Any>() else snap()
    private val slowSpatialSpec = if (enabled) scheme.slowSpatialSpec<Any>() else snap()

    internal val transitions by lazy(LazyThreadSafetyMode.NONE) { PrismTransitionSpecs(this) }

    fun <T> fastEffects(): FiniteAnimationSpec<T> = fastEffectsSpec as FiniteAnimationSpec<T>
    fun <T> defaultEffects(): FiniteAnimationSpec<T> = defaultEffectsSpec as FiniteAnimationSpec<T>
    fun <T> slowEffects(): FiniteAnimationSpec<T> = slowEffectsSpec as FiniteAnimationSpec<T>
    fun <T> fastSpatial(): FiniteAnimationSpec<T> = fastSpatialSpec as FiniteAnimationSpec<T>
    fun <T> defaultSpatial(): FiniteAnimationSpec<T> = defaultSpatialSpec as FiniteAnimationSpec<T>
    fun <T> slowSpatial(): FiniteAnimationSpec<T> = slowSpatialSpec as FiniteAnimationSpec<T>

    /** 包装一个已有 spec：关闭动画时直接 snap，否则原样返回。 */
    fun <T> spec(normalSpec: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> =
        if (enabled) normalSpec else snap()

    // 迁移期保留以下旧工厂及参数语义；调用点迁完后再收敛，不在接桥步改变手感。
    fun <T> tween(
        durationMillis: Int = PrismMotion.Standard,
        delayMillis: Int = 0,
    ): FiniteAnimationSpec<T> =
        if (enabled) PrismMotion.tween(durationMillis, delayMillis) else snap()

    /**
     * 显式缓动入口；保留时长型规格，供线性扫光/旋转的 infiniteRepeatable 使用。
     * 无限动画调用方仍须按 [enabled] 停建驱动，不能无限重复关闭动效后的零时长 snap。
     */
    fun <T> tween(
        durationMillis: Int,
        easing: Easing,
    ): DurationBasedAnimationSpec<T> =
        if (enabled) PrismMotion.tween(durationMillis, easing) else snap()

    fun <T> springSmooth(stiffness: Float = 380f): FiniteAnimationSpec<T> =
        if (enabled) PrismMotion.springSmooth(stiffness) else snap()

    fun <T> springSnappy(stiffness: Float = 720f): FiniteAnimationSpec<T> =
        if (enabled) PrismMotion.springSnappy(stiffness) else snap()
}

/**
 * 根部下发的共享动效配置。null 表示当前没有根部提供者（组件被单独组合、预览或测试），
 * 读取方此时退回自己观察系统设置，行为与改造前一致。
 */
val LocalPrismMotionConfig = compositionLocalOf<PrismMotionConfig?> { null }

/**
 * 在应用根部安装唯一一次系统动效观察，子树共用同一份 [PrismMotionConfig]。
 * 设置变化时只让读取该配置的组件重组，仍然即时生效。
 */
@Composable
fun PrismMotionProvider(content: @Composable () -> Unit) {
    val enabled = prismAnimationsEnabled()
    val scheme = MaterialTheme.motionScheme
    val config = remember(scheme, enabled) { PrismMotionConfig(enabled, scheme) }
    CompositionLocalProvider(LocalPrismMotionConfig provides config, content = content)
}

/** 组件内统一入口：取得系统动画开关对应的 spec 工厂，装饰动效与状态过渡都从这里取。 */
@Composable
fun rememberPrismMotion(): PrismMotionConfig {
    // 根部已观察过系统设置：这里只读同一份配置，不再重复读设置/注册观察者。
    val shared = LocalPrismMotionConfig.current
    if (shared != null) return shared
    // 独立预览/测试没有 Provider：沿用自己观察系统开关 + 共享默认 scheme 的兼容路径。
    val enabled = prismAnimationsEnabled()
    return remember(enabled) { PrismMotionConfig(enabled) }
}

/**
 * 非组合入口（`Modifier.Node` / `IndicationNodeFactory`）：优先读根部下发的配置，
 * 让按压指示与控件读同一份开关；没有提供者时退回读系统设置。
 */
internal fun CompositionLocalConsumerModifierNode.currentPrismMotion(): PrismMotionConfig =
    currentValueOf(LocalPrismMotionConfig)
        ?: PrismMotionConfig(PrismMotion.animationsEnabled(currentValueOf(LocalContext)))

/**
 * 系统关闭动画时，骨架/呼吸点等装饰动效应停下。
 *
 * 用户可能在应用存活期间打开「移除动画」（无障碍/开发者选项），
 * 因此注册 ContentObserver 让开关即时生效，而不是只读一次。
 */
@Composable
fun prismAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    var enabled by remember(context) {
        mutableStateOf(PrismMotion.animationsEnabled(context))
    }
    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                enabled = PrismMotion.animationsEnabled(context)
            }
        }
        val resolver = context.contentResolver
        resolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer,
        )
        resolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.TRANSITION_ANIMATION_SCALE),
            false,
            observer,
        )
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return enabled
}
