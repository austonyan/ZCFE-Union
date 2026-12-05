package com.union.campus.ui.prism

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch

/**
 * 从 NumberWheel 抽出的「跟手拖动 + 松手吸附」核心，供数值滚轮与课表周切换共用。
 *
 * 拖动时把像素偏移直接 snap 到手指位移（跟手无延迟，不再等到松手才动），
 * 松手后交给 [onSettle] 自行决定落点并做弹簧回位 / 翻页。两处的手势驱动完全一致，
 * 只是落点规则不同：滚轮吸附到整格，课表按位移/甩速翻到上一周或下一周。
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
    val dragState = rememberDraggableState { delta ->
        scope.launch { offset.snapTo((offset.value + dragSign * delta).coerceIn(bounds)) }
    }
    return this.then(
        Modifier.draggable(
            orientation = axis,
            state = dragState,
            onDragStarted = { onDragStart() },
            onDragStopped = { velocity -> scope.launch { onSettle(velocity) } },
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
    val dragState = rememberDraggableState { delta ->
        offset.value = (offset.value + dragSign * delta).coerceIn(bounds)
    }
    return this.then(
        Modifier.draggable(
            orientation = axis,
            state = dragState,
            onDragStarted = { onDragStart() },
            onDragStopped = { velocity ->
                scope.launch {
                    onCommit(velocity)
                    onSettle()
                }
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
