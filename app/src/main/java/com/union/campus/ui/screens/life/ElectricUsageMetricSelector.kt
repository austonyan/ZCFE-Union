package com.union.campus.ui.screens.life

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.union.campus.ui.prism.PrismSegmented

/**
 * Q4：每日用量/费用选择器统一走 [PrismSegmented]。
 * 保留本文件名与签名仅为兼容既有调用与契约测试；ButtonGroup 双轨实现已删除，
 * 两处（周/日）现为同一组件、同一全宽均分口径。
 * [groupLabel] 仅首页透传「本周用量/本周费用」作整组读屏描述；明细页沿用既有标题、不传该值。
 */
@Composable
internal fun ElectricUsageMetricSelector(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    groupLabel: String? = null,
) {
    PrismSegmented(
        options = listOf("用量", "费用"),
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        modifier = modifier,
        groupLabel = groupLabel,
    )
}
