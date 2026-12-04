package com.union.campus.ui.common

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.union.campus.ui.prism.PrismButton

/**
 * 复用的「去登录」动作：未绑定或登录失效的空态统一提供一次点击即可到达的入口。
 *
 * 去向由调用方通过 [onClick] 决定——默认跳「我的 → 凭证中心」重新登录教务，
 * 学习通等独立登录体系可改为跳对应登录页。
 */
@Composable
fun GoLoginButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String = "去登录",
) {
    PrismButton(onClick = onClick, modifier = modifier) {
        Text(text)
    }
}
