package com.union.campus.ui.prism

import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 自绘 Foundation 控件的统一键盘焦点轮廓。
 *
 * 只复用调用方已有的 InteractionSource，不创建第二个焦点目标；因此应把本修饰符
 * 放在同一目标的 clip/background 之后、clickable/selectable/toggleable 之前。
 * 原生 M3 控件已有自身 indication，不应再叠本轮廓。
 */
@Composable
fun Modifier.prismFocusRing(
    interactionSource: InteractionSource,
    shape: Shape,
    color: Color = MaterialTheme.colorScheme.primary,
    width: Dp = 3.dp,
    enabled: Boolean = true,
): Modifier {
    if (!enabled) return this
    val focused by interactionSource.collectIsFocusedAsState()
    return if (focused) border(width, color, shape) else this
}
