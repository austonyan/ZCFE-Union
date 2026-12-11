package com.union.campus.ui.screens.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.union.campus.ui.prism.PrismMotion
import com.union.campus.ui.prism.rememberPrismMotion

/** 局部 Expressive 形状只用于引导焦点，输入与操作仍保持原生顺序。 */
@Composable
internal fun OnboardingIntro(title: String, description: String, icon: ImageVector) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp, 24.dp, 8.dp, 24.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Icon(icon, null, Modifier.padding(16.dp).size(28.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * 表单错误条：出现时淡入并轻微上移，而不是瞬间插入把下面的按钮顶下去。
 *
 * 调用方始终保留这个零尺寸锚点，由 AnimatedVisibility 负责入场、退场和高度收缩，
 * 避免错误消失时整块瞬间移除、把后续按钮向上顶跳。
 */
@Composable
internal fun OnboardingError(message: String?) {
    val motion = rememberPrismMotion()
    val visibleMessage = message.orEmpty()
    AnimatedVisibility(
        visible = visibleMessage.isNotBlank(),
        enter = expandVertically(animationSpec = motion.tween(PrismMotion.Quick)) +
            fadeIn(motion.tween(PrismMotion.Quick)) +
            slideInVertically(
                animationSpec = motion.tween(PrismMotion.Quick),
                initialOffsetY = { fullHeight -> -fullHeight / 12 },
            ),
        exit = shrinkVertically(animationSpec = motion.tween(PrismMotion.Fast)) +
            fadeOut(motion.tween(PrismMotion.Fast)) +
            slideOutVertically(
                animationSpec = motion.tween(PrismMotion.Fast),
                targetOffsetY = { fullHeight -> -fullHeight / 12 },
            ),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ) {
            Text(visibleMessage, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
