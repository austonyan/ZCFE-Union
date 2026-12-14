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
import com.union.campus.ui.prism.PrismIconSize
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.dialogBodyStyle
import com.union.campus.ui.prism.dialogHeadlineStyle
import com.union.campus.ui.prism.prismShape
import com.union.campus.ui.prism.rememberPrismMotion

// 登记例外（lead 裁决 O-08）：引导流叶子形图标块是品牌 motif，故意用非对称半径（24/24/8/24），
// 与 PrismShapeRole 的统一半径有意不同；半径提为命名常量，与终屏对勾块共用同一组数值。
private val OnboardingLeafCorner = 24.dp
private val OnboardingLeafCornerSmall = 8.dp

/** 局部 Expressive 形状只用于引导焦点，输入与操作仍保持原生顺序。
 *  [showTitle] 为 false 时只留说明文字：详情页脚手架顶栏已有逐字相同的页面标题
 *  （lead 裁决 O-01），页内不再重复大标题；无顶栏的欢迎页保持默认 true。 */
@Composable
internal fun OnboardingIntro(
    title: String,
    description: String,
    icon: ImageVector,
    showTitle: Boolean = true,
) {
    // 无标题且无说明（如绑定电费引导模式）时不占位，避免只剩一个图标块悬浮。
    if (!showTitle && description.isBlank()) return
    Row(
        Modifier.fillMaxWidth().padding(vertical = PrismSpace.Item),
        horizontalArrangement = Arrangement.spacedBy(PrismSpace.Page),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(
                OnboardingLeafCorner,
                OnboardingLeafCorner,
                OnboardingLeafCornerSmall,
                OnboardingLeafCorner,
            ),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Icon(icon, null, Modifier.padding(PrismSpace.Card).size(PrismIconSize.Dock))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (showTitle) {
                Text(title, style = dialogHeadlineStyle())
            }
            if (description.isNotBlank()) {
                Text(
                    description,
                    style = dialogBodyStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * 表单错误条：出现时淡入并轻微上移，而不是瞬间插入把下面的按钮顶下去。
 *
 * 调用方始终保留这个零尺寸锚点，由 AnimatedVisibility 负责入场、退场和高度收缩，
 * 避免错误消失时整块瞬间移除、把后续按钮向上顶跳。
 * 与错误条的间距归调用方列的 spacedBy(Item) 唯一负责，组件内不再自带底边距（lead 裁决 O-10）。
 */
@Composable
internal fun OnboardingError(message: String?) {
    val motion = rememberPrismMotion()
    val visibleMessage = message.orEmpty()
    // 保留展开/淡入/上移的既有并行编排与 1/12 位移，只换规格来源。
    AnimatedVisibility(
        visible = visibleMessage.isNotBlank(),
        enter = expandVertically(animationSpec = motion.defaultSpatial()) +
            fadeIn(motion.defaultEffects()) +
            slideInVertically(
                animationSpec = motion.defaultSpatial(),
                initialOffsetY = { fullHeight -> -fullHeight / 12 },
            ),
        exit = shrinkVertically(animationSpec = motion.fastSpatial()) +
            fadeOut(motion.fastEffects()) +
            slideOutVertically(
                animationSpec = motion.fastSpatial(),
                targetOffsetY = { fullHeight -> -fullHeight / 12 },
            ),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite },
            shape = prismShape(PrismShapeRole.Field),
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ) {
            Text(visibleMessage, Modifier.padding(PrismSpace.Card), style = dialogBodyStyle())
        }
    }
}
