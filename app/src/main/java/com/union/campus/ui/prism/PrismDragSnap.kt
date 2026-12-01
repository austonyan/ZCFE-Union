package com.union.campus.ui.prism

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.runtime.Composable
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
 * @param offset 承担跟随位移的像素 Animatable：纵向是内容上移量，横向是 translationX
 * @param axis 拖动方向
 * @param bounds 拖动过程中的偏移夹取范围，避免把手感拖出边界
 * @param dragSign 位移与手指 delta 的关系：滚轮用 -1（上滑 → 偏移增大），
 *   课表用 +1（左滑 → translationX 减小，内容向左走）
 * @param onSettle 松手回调，此时 [offset] 停在松手位置，可读到最终偏移与甩动速度（px/s），
 *   在此 animate 到目标偏移。
 */
@Composable
fun rememberFollowDrag(
    offset: Animatable<Float, AnimationVector1D>,
    axis: Orientation,
    bounds: ClosedFloatingPointRange<Float>,
    dragSign: Float = -1f,
    onSettle: suspend (velocityPxPerSecond: Float) -> Unit,
): Modifier {
    val scope = rememberCoroutineScope()
    val dragState = rememberDraggableState { delta ->
        scope.launch { offset.snapTo((offset.value + dragSign * delta).coerceIn(bounds)) }
    }
    return Modifier.draggable(
        orientation = axis,
        state = dragState,
        onDragStopped = { velocity -> scope.launch { onSettle(velocity) } },
    )
}

/** 甩动落点预判系数：松手时按速度多走约 0.12 秒的位移，再交给落点规则吸附 / 翻页。 */
internal const val DragFlickProjection = 0.12f
