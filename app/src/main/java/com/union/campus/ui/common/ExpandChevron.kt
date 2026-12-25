package com.union.campus.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.size
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ChevronDown
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import com.union.campus.ui.prism.PrismIconSize
import com.union.campus.ui.prism.PrismTextRole
import com.union.campus.ui.prism.color
import com.union.campus.ui.prism.rememberPrismMotion

/**
 * 可展开行的尾部箭头：展开角度动画、旋转与已展开/已收起语义收在一处。
 *
 * 整行（标题、副标题与点击）仍由调用方持有，这里只替换行尾那枚箭头；
 * 箭头图标与着色可由调用方指定，缺省沿用学习通作业/通知行的 Rounded 档与次级色，
 * 帮助页等保留原图标/着色的调用点显式传入即可（形态等价，不借统一之名改观感）。
 */
@Composable
fun ExpandChevron(
    expanded: Boolean,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    icon: ImageVector = Lucide.ChevronDown,
    exposeStateSemantics: Boolean = true,
) {
    val motion = rememberPrismMotion()
    val arrowAngle by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = motion.defaultSpatial(),
        label = "expand-chevron",
    )
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint ?: PrismTextRole.Secondary.color(),
        modifier = modifier
            .semantics {
                if (exposeStateSemantics) stateDescription = expansionStateLabel(expanded)
            }
            .size(PrismIconSize.Chevron)
            .rotate(arrowAngle),
    )
}

internal fun canExpandPreview(itemCount: Int, previewLimit: Int, showAll: Boolean = false): Boolean =
    !showAll && itemCount > previewLimit

internal fun expansionStateLabel(expanded: Boolean): String = if (expanded) "已展开" else "已收起"
