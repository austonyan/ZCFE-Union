package com.union.campus.ui.prism

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle

/**
 * 数字/短文本变化：上滑淡入，配合等宽数字避免宽度跳动。
 * 不用于每秒计时器，避免持续动画。
 *
 * 动效统一从 [rememberPrismMotion] 取：系统关闭过渡动画（含无障碍「移除动画」）时
 * 不再滑入淡入，也不建 AnimatedContent——新旧文本直接换掉，连尺寸转场一起取消。
 */
@Composable
fun PrismAnimatedText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = Color.Unspecified,
    contentAlignment: Alignment = Alignment.CenterStart,
) {
    val motion = rememberPrismMotion()
    if (!motion.enabled) {
        // 减少动效：直接渲染当前文本（等宽数字保留），不进入任何转场。
        Text(
            text = text,
            modifier = modifier,
            style = style.copy(fontFeatureSettings = "tnum"),
            color = color,
        )
        return
    }
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            // 位移与淡变成对取格；/3 保留文本原有的几何位移比例。
            ((slideInVertically(motion.defaultSpatial()) { it / 3 } + fadeIn(motion.defaultEffects())) togetherWith
                (slideOutVertically(motion.defaultSpatial()) { -it / 3 } + fadeOut(motion.defaultEffects())))
                .using(SizeTransform { _, _ -> motion.defaultSpatial() })
        },
        contentAlignment = contentAlignment,
        label = "prism-animated-text",
    ) { value ->
        Text(
            text = value,
            modifier = modifier,
            style = style.copy(fontFeatureSettings = "tnum"),
            color = color,
        )
    }
}
