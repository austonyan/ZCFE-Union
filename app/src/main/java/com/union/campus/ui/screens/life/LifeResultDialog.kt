package com.union.campus.ui.screens.life

import androidx.compose.runtime.Composable
import com.union.campus.ui.prism.PrismAlertDialog

/**
 * 生活域单按钮结果框：只有「关闭」一个出口（参照同文件域 TopUpDialog 先例走 [PrismAlertDialog]）。
 * [message] 为 null 时不渲染，调用方无需再包一层 if 判断结果是否为空。
 */
@Composable
fun LifeResultDialog(
    title: String,
    message: String?,
    onDismiss: () -> Unit,
) {
    if (message == null) return
    PrismAlertDialog(
        title = title,
        body = message,
        confirmText = "关闭",
        dismissText = null,
        onConfirm = onDismiss,
        onDismiss = onDismiss,
    )
}
