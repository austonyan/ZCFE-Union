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
import androidx.compose.animation.SizeTransform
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
import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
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
    const val Shimmer = 1500
    // Material3 1.5.0 LoadingIndicator.kt 原周期/弹簧：共享驱动，不改变原生形变手感。
    internal const val LoadingRotation = 4666
    internal const val LoadingMorphInterval = 650L
    internal const val LoadingMorphDamping = 0.6f
    internal const val LoadingMorphStiffness = 200f
    internal const val LoadingMorphThreshold = 0.1f

    // 既有组件节奏只收编命名，不并入相邻时长档，以保留原有手感。
    const val RefreshRotation = 900
    const val MessageDwell = 3200L
    const val ActionDwell = 5000L
    const val StaggerStep = 50
    // 品牌扫光与消息停留即使同值，也各自维护独立语义。
    const val BrandScan = 3200
    /** 图表逐柱入场步进（ElectricBarChart.kt 由生活图表组接入）。 */
    const val ChartStagger = 30

    val StandardEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val Accelerate = CubicBezierEasing(0.3f, 0f, 1f, 1f)

    /** 剩余时长入口由配置包装：PrismControls 的错峰入场、PrismPress 的交互时序。 */
    fun <T> tween(
        durationMillis: Int = Standard,
        delayMillis: Int = 0,
    ): TweenSpec<T> =
        tween(durationMillis = durationMillis, delayMillis = delayMillis, easing = StandardEasing)

    /** 显式缓动周期/退场：Skeleton、RefreshButton、About 扫光与 SnapSheet 共用进度。 */
    fun <T> tween(
        durationMillis: Int,
        easing: Easing,
    ): TweenSpec<T> =
        androidx.compose.animation.core.tween(durationMillis = durationMillis, easing = easing)

    /** 手势例外：TimetableScreen、sheetIn/wheelSettle 保留原参数，调用方仍须经配置 spec 闸。 */
    fun <T> springSmooth(stiffness: Float = 380f): FiniteAnimationSpec<T> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = stiffness)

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
        return animationScalesEnabled(animator, transition)
    }
}

/** 仅抽取判定层供无设备测试；读取时机/默认值/观察者不变，正倍率只认开闭。 */
internal fun animationScalesEnabled(animatorScale: Float, transitionScale: Float): Boolean =
    animatorScale > 0f && transitionScale > 0f

/**
 * 语义化动效规格：页面/标签/面板/按压统一从这里取，
 * 避免各处手写时长与缓动导致节奏漂移。
 */
object PrismSpec {
    // 按压弹簧参数仅收编命名（数值保留，不得借收编改值）；
    // 阻尼不同于 springSmooth 的无回弹，故仍走 spring() 并具名引用。
    private const val PressDownDampingRatio = 0.7f
    private const val PressDownStiffness = 900f
    private const val PressUpDampingRatio = 0.9f
    private const val PressUpStiffness = 500f
    private const val WheelSettleStiffness = Spring.StiffnessMediumLow

    /** 课表跟手松手吸附例外（§4.4）：与手势时序耦合，只命名原刚度，不离散入格。 */
    const val TimetableSettleStiffness = Spring.StiffnessMediumLow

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

    /**
     * 内容替换淡入淡出：进场走 defaultEffects、退场走 fastEffects，尺寸变化跟随 defaultSpatial；
     * 动效关闭时连尺寸转场一起停掉（与 study/life 各页现行的手写块同规）。
     * 这里在 AnimatedContent 的 transitionSpec 作用域之外，作用域限定的 `using` 不可用，
     * 故直接以 ContentTransform 构造器落同等字段（等价于块内 `(enter togetherWith exit).using(sizeTransform)`）。
     */
    fun fadeContentTransform(motion: PrismMotionConfig): ContentTransform =
        if (motion.enabled) {
            ContentTransform(
                targetContentEnter = fadeIn(motion.defaultEffects()),
                initialContentExit = fadeOut(motion.fastEffects()),
                sizeTransform = SizeTransform { _, _ -> motion.defaultSpatial() },
            )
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

    /** 预测返回：背景保持几何稳定；只让前景轻缩小，避免两页同时淡出造成重影。
     * NavHost 用同一 SeekableTransitionState 驱动，线性 tween 可单调 seek / 反向取消。
     * 不附加水平位移，左右边缘行为一致，也不把普通 pop 的弹簧带入手势时间轴。
     */
    fun predictivePopEnter(motion: PrismMotionConfig): EnterTransition =
        if (motion.enabled) motion.transitions.predictivePopEnter else EnterTransition.None

    fun predictivePopExit(motion: PrismMotionConfig): ExitTransition =
        if (motion.enabled) motion.transitions.predictivePopExit else ExitTransition.None

    /** 面板：临界阻尼，避免过冲露出底部缝隙。进场与拖拽吸附共用此规格。 */
    val sheetIn: FiniteAnimationSpec<Float> = PrismMotion.springSmooth(420f)

    /** 滚轮松手吸附：保留原中低刚度与无回弹阻尼，组件不再透传 Compose 刚度常量。 */
    val wheelSettle: FiniteAnimationSpec<Float> = PrismMotion.springSmooth(WheelSettleStiffness)

    /** 按压：按下快、回弹略慢。 */
    val pressDown: FiniteAnimationSpec<Float> =
        spring<Float>(dampingRatio = PressDownDampingRatio, stiffness = PressDownStiffness)
    val pressUp: FiniteAnimationSpec<Float> =
        spring<Float>(dampingRatio = PressUpDampingRatio, stiffness = PressUpStiffness)
}

/** 每份配置缓存一组成对转场，避免重组/快速切页时重建 slide lambda 与延迟包装。 */
internal class PrismTransitionSpecs(motion: PrismMotionConfig) {
    // alpha 恒为 1：只提供相同时间轴，不对背景做几何变化或交叉淡入。
    val predictivePopEnter = fadeIn(
        initialAlpha = 1f,
        animationSpec = motion.tween(PrismMotion.Standard, LinearEasing),
    )
    val predictivePopExit = scaleOut(
        targetScale = 0.96f,
        animationSpec = motion.tween(PrismMotion.Standard, LinearEasing),
    )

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
 * 方案说明：底层 tween/手势弹簧是普通函数，读系统设置需要 Context，无法直接感知开关。
 * 因此由 [PrismMotionProvider] 在应用根部观察一次系统设置，把配置经 [LocalPrismMotionConfig]
 * 下发；组件统一调用 [rememberPrismMotion] 取同一份配置，再把 spec 交给动画 API。
 * [prismAnimationsEnabled] 通过 ContentObserver 监听设置变化，开关切换后随重组自动生效。
 *
 * 根部只观察一次的好处：同屏几十个卡片/按钮/指示不再各自读两次系统设置、各注册两个
 * ContentObserver，额外读取与注册数量不再随组件数增长。
 *
 * 原生 M3 减少动效例外（10-M7；S6 按 Material3 1.5.0 复核）：
 * - 主题与 Prism 桥虽共用 scheme，原生组件仍不经过本配置的 snap 闸；以下不宣称已接入。
 * - 设备为 redroid 限 1 核、Android 14 / API 34；外置仪器使用真实 Activity / 重组与截图，
 *   未注入测试时钟。W/T/A 分别为 window_animation_scale / transition_animation_scale /
 *   animator_duration_scale；运行期切换 111 / 000 / 101 / 110 / 011 五组并读回确认。
 *   Prism 在 111 / 011 启用、000 / 101 / 110 关闭，仅能证明自定义 spec 的闸门生效。
 *
 * ① 销账（该实现无自主时间动画，不是证明原生组件已接入 Prism）：
 * - `PrismSlider` 的默认 Thumb / Track：五组交互后稳定采样一致；1.5 源码按 interaction / value
 *   直接选择尺寸与轨道几何，无 settle 动画工厂；auto-snap 是刻度量化而非时间动画。
 * - [PrismDropdownField] 尾部图标：五组展开切换后稳定采样一致；原生 TrailingIcon 仅直接赋值
 *   rotate(if (expanded) 180f else 0f)，无旋转动画工厂；菜单本体另列③，不能一起销账。
 *
 * ② 参数接入 snap：本批无此项。以下保留项没有公开 animationSpec / None 参数；
 *   更换组件、嵌套主题或重写 state / indicator slot 不算包装层直接传入 snap，本步不改执行代码。
 *
 * ③ 保留登记（五组均触发；T=0、A=1 的 101 仍有原生过渡，不能以 Prism 已 snap 推断停止）：
 * - `PrismDock.kt` 的 `NavigationRailItem` 选中指示器：101 仍有过渡；内部 alpha / size 使用
 *   DefaultEffects / FastSpatial，无公开 spec 参数，继续保留原生例外。
 * - [PrismDropdownField] 的 `ExposedDropdownMenu`：101 展开仍有过渡；内部 Menu 的 scale / alpha
 *   使用 FastSpatial / FastEffects，公开参数不提供过渡 spec，继续保留（不含已销账的尾部图标）。
 * - [PrismRefreshContainer] 默认下拉指示器 / 回位：101 仍转动且回位有过渡；内部 Crossfade、
 *   无限 CircularProgressIndicator 与默认 state.animateTo 均未暴露 spec。运行中 111 → 000 → 111
 *   观察到转动停止 / 恢复，但不证明所有回位已 snap；与 [PrismRefreshButton] 同读 refreshing
 *   不等于原生指示器、手势 / 回位接入本配置，继续保留例外。
 * - `Checkbox` / `RadioButton`：101 勾选 / 选中仍有过渡；内部状态几何 / 颜色使用原生 spec，
 *   无公开 spec 参数，继续保留，不能由主题共用 scheme 推断已适配。
 * - `OutlinedTextField`：101 聚焦变化仍保留原生过渡；内部 label / border / color 无公开 spec 参数。
 *   聚焦采样与光标影响限制精确停动判断，光标变化不作销账依据，继续保留。
 * - `DatePicker`：101 切月仍有过渡；原生状态转场无公开 spec 参数，继续保留。
 * - 普通 `DropdownMenu`：101 展开仍有过渡；与暴露式菜单同用内部 scale / alpha spec，
 *   无公开 spec 参数，继续保留，不能因未列入旧注释而漏记。
 *
 * 仅登记、不启用：`PullToRefreshDefaults.LoadingIndicator` 在 1.5 可经 PullToRefreshBox 的
 * state / indicator slot 显式接入，但当前 [PrismRefreshContainer] 不透传两参数；内部 Crossfade +
 * ContainedLoadingIndicator 无 animationSpec 参数。其 reduced-motion 未实测、不可销账；不新增 OptIn。
 * 证据：/tmp/opencode/motion-s6/ 下 native-api-proof.json、runtime-analysis.json 与三套
 * runtime-instrumentation 日志（主探针、extra、static），均通过；docker-limits.json 记录限核。
 * 验证边界：上述是容器行为 / API 证据；采样间隔不是动画时长、帧耗或真机手感证据。
 * 真机主观手感仍未验证，尤其不得把 A=0 后采样稳定当作全部原生过渡精确停动的证明。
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

    // 周期规格只在桥内建一次；调用方仍须停建关闭动效/无消费者时的驱动。
    internal val shimmerSpec by lazy(LazyThreadSafetyMode.NONE) { repeatingFloat(PrismMotion.Shimmer) }
    internal val refreshRotationSpec by lazy(LazyThreadSafetyMode.NONE) { repeatingFloat(PrismMotion.RefreshRotation) }
    internal val brandScanSpec by lazy(LazyThreadSafetyMode.NONE) { repeatingFloat(PrismMotion.BrandScan) }
    internal val loadingRotationSpec by lazy(LazyThreadSafetyMode.NONE) { repeatingFloat(PrismMotion.LoadingRotation) }
    // 此处保留 M3 1.5 原生弹簧，不替换成六格，否则会改变已有小加载器的形变轨迹。
    internal val loadingMorphSpec: FiniteAnimationSpec<Float> by lazy(LazyThreadSafetyMode.NONE) {
        if (enabled) spring(
            dampingRatio = PrismMotion.LoadingMorphDamping,
            stiffness = PrismMotion.LoadingMorphStiffness,
            visibilityThreshold = PrismMotion.LoadingMorphThreshold,
        ) else snap()
    }

    private fun repeatingFloat(duration: Int): InfiniteRepeatableSpec<Float> {
        check(enabled) { "关闭动效时不得创建无限规格" }
        return infiniteRepeatable(animation = tween(duration, LinearEasing), repeatMode = RepeatMode.Restart)
    }

    fun <T> fastEffects(): FiniteAnimationSpec<T> = fastEffectsSpec as FiniteAnimationSpec<T>
    fun <T> defaultEffects(): FiniteAnimationSpec<T> = defaultEffectsSpec as FiniteAnimationSpec<T>
    fun <T> slowEffects(): FiniteAnimationSpec<T> = slowEffectsSpec as FiniteAnimationSpec<T>
    fun <T> fastSpatial(): FiniteAnimationSpec<T> = fastSpatialSpec as FiniteAnimationSpec<T>
    fun <T> defaultSpatial(): FiniteAnimationSpec<T> = defaultSpatialSpec as FiniteAnimationSpec<T>
    fun <T> slowSpatial(): FiniteAnimationSpec<T> = slowSpatialSpec as FiniteAnimationSpec<T>

    /** 包装一个已有 spec：关闭动画时直接 snap，否则原样返回。 */
    fun <T> spec(normalSpec: FiniteAnimationSpec<T>): FiniteAnimationSpec<T> =
        if (enabled) normalSpec else snap()

    // S9 保留有调用的时长入口：PrismControls.kt 的 PrismReveal 错峰与退场、
    // PrismPress.kt 的 hover/focus/press 时序；无调用的配置 spring 包装已删除。
    // PrismReveal 的既有 fade/slide 仍共用时长，未在补测批次另改编排或规格语义。
    fun <T> tween(
        durationMillis: Int = PrismMotion.Standard,
        delayMillis: Int = 0,
    ): FiniteAnimationSpec<T> =
        if (enabled) PrismMotion.tween(durationMillis, delayMillis) else snap()

    /**
     * 显式缓动入口；保留时长型规格，供线性扫光/旋转的 infiniteRepeatable 使用。
     * 剩余调用：PrismSkeleton.kt、PrismRefreshButton.kt、AboutScreen.kt 的周期，
     * PrismSnapSheet.kt 的共享进度退场（Quick + Accelerate）；不是六格迁移遗漏的自由数值。
     * 无限动画调用方仍须按 [enabled] 停建驱动，不能无限重复关闭动效后的零时长 snap。
     */
    fun <T> tween(
        durationMillis: Int,
        easing: Easing,
    ): DurationBasedAnimationSpec<T> =
        if (enabled) PrismMotion.tween(durationMillis, easing) else snap()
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
    CompositionLocalProvider(LocalPrismMotionConfig provides config) {
        PrismShimmerScope {
            PrismLoadingScope(content)
        }
    }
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
