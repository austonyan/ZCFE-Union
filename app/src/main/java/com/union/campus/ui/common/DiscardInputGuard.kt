package com.union.campus.ui.common

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.union.campus.ui.prism.PrismAlertDialog

/**
 * 表单返回守卫：有未提交的输入时先确认「放弃填写？」，没有输入直接返回。
 *
 * 返回的 [guardedBack] 给顶栏返回箭头用；仅有输入时接管系统返回，
 * 空表单交还 NavHost，保留系统预测返回的页面预览。
 */
@Composable
fun rememberDiscardInputGuard(hasInput: Boolean, onBack: () -> Unit): () -> Unit {
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val guardedBack = {
        if (hasInput) confirmDiscard = true else onBack()
    }
    BackHandler(enabled = hasInput) { guardedBack() }
    if (confirmDiscard) {
        PrismAlertDialog(
            title = "放弃填写？",
            body = "未提交的内容不会保存。",
            confirmText = "放弃填写",
            dismissText = "继续填写",
            destructive = true,
            onConfirm = {
                confirmDiscard = false
                onBack()
            },
            onDismiss = { confirmDiscard = false },
        )
    }
    return guardedBack
}
