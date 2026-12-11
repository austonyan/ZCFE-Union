package com.union.campus.ui.prism

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/**
 * 松手吸附任务的持有者：手势内部只有一个「当前吸附」，新拖动把它取消。
 *
 * 用普通字段而不是 snapshot state：任务起停是手势内部事件，不该让调用方重组。
 *
 * 拖动与吸附互斥：新拖动开始先 [cancelNow] 取消旧吸附（拖动热路径不能挂起），
 * 被取消的任务记进 pending；新的吸附任务启动时先 [awaitIdle] 等它真正结束，
 * 才允许提交与收尾。已取消的任务在下一个挂起点就会退出，`ensureActive` 再挡住
 * 收尾写入，所以它不可能在新手势之后改写位移或替用户翻页。
 */
private class PrismSettleSlot {
    private var current: Job? = null
    private var pending: Job? = null

    /** 同步取消旧吸附：立刻停手，等它收尾的事交给 [awaitIdle]。 */
    fun cancelNow() {
        val running = current
        current = null
        if (running != null) {
            running.cancel()
            pending = running
        }
    }

    /** 取消并等待旧吸附真正结束（已经在协程里的调用方用这个版本）。 */
    suspend fun cancelAndAwait() {
        cancelNow()
        awaitIdle()
    }

    /** 等被取消的旧任务完全结束，之后再开始新的吸附。 */
    suspend fun awaitIdle() {
        val waiting = pending ?: return
        pending = null
        waiting.cancelAndJoin()
    }

    /** 登记新的吸附任务。 */
    fun set(job: Job) {
        current = job
    }
}

/**
 * 从 NumberWheel 抽出的「跟手拖动 + 松手吸附」核心，供数值滚轮与课表周切换共用。
 *
 * 拖动时把像素偏移直接 snap 到手指位移（跟手无延迟，不再等到松手才动），
 * 松手后交给 [onSettle] 自行决定落点并做弹簧回位 / 翻页。两处的手势驱动完全一致，
 * 只是落点规则不同：滚轮吸附到整格，课表按位移/甩速翻到上一周或下一周。
 * §4.4 跟手例外：本层不建动画；调用方保留 wheelSettle / TimetableSettleStiffness，
 * 吸附弹簧经 motion.spec(...) 过 snap 闸，不把手势时序换成离散格。
 *
 * @param offset 承担跟随位移的像素 float 状态：纵向是内容上移量，横向是 translationX。
 *   用普通状态而非 Animatable，是为了让调用方能在同一帧里同时改位移和页号
 *   （翻页提交时 pivot：先改位移再改页号，任何单独一次写入都会闪一帧）。
 * @param axis 拖动方向
 * @param bounds 拖动过程中的偏移夹取范围，避免把手感拖出边界
 * @param dragSign 位移与手指 delta 的关系：滚轮用 -1（上滑 → 偏移增大），
 *   课表用 +1（左滑 → translationX 减小，内容向左走）
 * @param onSettle 松手回调，此时 [offset] 停在松手位置，可读到最终偏移与甩动速度（px/s），
 *   在此 animate 到目标偏移。
 * @param onDragStart 按下即触发（早于越过 touch slop）。课表用它预取相邻周，
 *   让拖到一半时邻周数据已经就位；滚轮不需要，默认空实现。
 *
 * 两个工厂都定义为 Modifier 扩展（Compose 规范：modifier 工厂必须是扩展函数、
 * 必须消费 receiver），内部 remember 的手势状态在组合期创建，语义与原
 * remember* 函数完全一致，只是调用姿势变成了链式追加。
 *
 * 拖动态与吸附态是互斥的两个阶段：松手任务保存在 [PrismSettleSlot] 里，新一次拖动
 * 先取消并等它结束（同时停掉动画器），旧吸附就不会再和手指抢位移，也不会替用户
 * 把上一次的手势提交成一次翻页。
 */
@Composable
fun Modifier.followDrag(
    offset: Animatable<Float, AnimationVector1D>,
    axis: Orientation,
    bounds: ClosedFloatingPointRange<Float>,
    dragSign: Float = -1f,
    onDragStart: () -> Unit = {},
    onSettle: suspend (velocityPxPerSecond: Float) -> Unit,
): Modifier {
    val scope = rememberCoroutineScope()
    val settle = remember { PrismSettleSlot() }
    val dragState = rememberDraggableState { delta ->
        scope.launch {
            // 拖动优先：取消上一次吸附并等它结束，再停掉动画器，最后才跟手写位移。
            settle.cancelAndAwait()
            offset.stop()
            offset.snapTo((offset.value + dragSign * delta).coerceIn(bounds))
        }
    }
    return this.then(
        Modifier.draggable(
            orientation = axis,
            state = dragState,
            onDragStarted = { onDragStart() },
            onDragStopped = { velocity ->
                settle.set(
                    scope.launch {
                        // 与 followDragFloat 同一条规矩：被取消的旧吸附彻底结束前，
                        // 本次吸附不再开始写同一个动画器。
                        settle.awaitIdle()
                        onSettle(velocity)
                    },
                )
            },
        ),
    )
}

/**
 * [followDrag] 的普通状态版本：位移直接写进 float 状态，不经过 Animatable。
 *
 * 课表需要它，因为翻页提交要「位移滑满一页」和「换页号」在同一帧完成——
 * Animatable.snapTo 是挂起函数，归零那一帧会露出旧页，视觉上闪一下。
 * 回调顺序固定为：先 [onCommit]（同时改位移与页号），再 [onSettle] 收尾。
 *
 * 跟手写位移是同步的（不引入一帧延迟）；新拖动开始时同步取消旧吸附，
 * 本次吸附在旧任务真正结束前不会提交，连续拖周因此不会被上一次的动画覆盖。
 *
 * @param offset 跟着手指走的像素位移
 * @param onCommit 松手后决定落点的地方，可以在这里 animate 调用方自己的 Animatable
 * @param onSettle 提交完成后的收尾（例如预取下一批邻周）
 */
@Composable
fun Modifier.followDragFloat(
    offset: MutableState<Float>,
    axis: Orientation,
    bounds: ClosedFloatingPointRange<Float>,
    dragSign: Float = 1f,
    onDragStart: () -> Unit = {},
    onCommit: suspend (velocityPxPerSecond: Float) -> Unit,
    onSettle: suspend () -> Unit = {},
): Modifier {
    val scope = rememberCoroutineScope()
    val settle = remember { PrismSettleSlot() }
    val dragState = rememberDraggableState { delta ->
        // 跟手是同步热路径，不能挂起：先取消旧吸附（取消后它不会再写位移），再写位移。
        settle.cancelNow()
        offset.value = (offset.value + dragSign * delta).coerceIn(bounds)
    }
    return this.then(
        Modifier.draggable(
            orientation = axis,
            state = dragState,
            onDragStarted = { onDragStart() },
            onDragStopped = { velocity ->
                settle.set(
                    scope.launch {
                        // 旧吸附彻底结束后才开始本次提交：两者不会同时写同一份位移。
                        settle.awaitIdle()
                        // 提交（换页）由调用方负责，并自行在动画被打断时不提交。
                        onCommit(velocity)
                        // 收尾写入（预取等）只在本次手势仍是当前任务时执行：
                        // 新手势已经接管时这里已被取消，ensureActive 直接退出。
                        ensureActive()
                        onSettle()
                    },
                )
            },
        ),
    )
}

/**
 * 课表周切换的落点判定：把松手位置的位移 + 甩速投影换算成要翻几周。
 *
 * 位移优先于甩速——只要松手时已经拖过整页的一半，就按拖的方向翻一页，
 * 这样「慢慢拖到一半以上再松手」也能换周，和手势直觉一致。位移不足半页时
 * 才看甩速：够快就顺着甩的方向翻，否则回位。
 *
 * @param offset 松手时的 translationX，负数表示内容左移（朝下一周）
 * @param pageWidth 一页的宽度（px）
 * @param velocity 甩速（px/s），负数为向左
 * @return -1 上一周、0 回位、1 下一周
 */
internal fun settleTarget(
    offset: Float,
    pageWidth: Float,
    velocity: Float,
): Int {
    if (pageWidth <= 0f) return 0
    val projected = offset + velocity * DragFlickProjection
    val half = pageWidth * 0.5f
    // 拖过半页：方向说了算，甩速只可能同向加强。
    if (offset <= -half) return 1
    if (offset >= half) return -1
    // 未过半页：只有甩得够快才翻页，阈值随页宽走，避免小屏/大屏手感不一致。
    if (projected <= -half * DragFlingRatio) return 1
    if (projected >= half * DragFlingRatio) return -1
    return 0
}

/** 甩动落点预判系数：松手时按速度多走约 0.12 秒的位移，再交给落点规则吸附 / 翻页。 */
internal const val DragFlickProjection = 0.12f

/**
 * 甩动翻页阈值占半页的比例：投影位移要到半页的 60% 才认作「甩了一页」。
 * 调高会更黏手（要甩得更狠），调低容易误翻。
 */
internal const val DragFlingRatio = 0.6f
