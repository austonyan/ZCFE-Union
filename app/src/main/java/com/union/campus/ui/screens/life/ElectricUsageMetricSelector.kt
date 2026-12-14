package com.union.campus.ui.screens.life

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.union.campus.ui.prism.PrismSegmented

/**
 * Q4：每日用量/费用选择器统一走 [PrismSegmented]。
 * 保留本文件名与签名仅为兼容既有调用与契约测试；ButtonGroup 双轨实现已删除，
 * 两处（周/日）现为同一组件、同一全宽均分口径。
 */
@Composable
internal fun ElectricUsageMetricSelector(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    PrismSegmented(
        options = listOf("用量", "费用"),
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        modifier = modifier,
    )
}
