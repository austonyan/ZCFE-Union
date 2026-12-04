package com.union.campus.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HistoryToggleOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.union.campus.ui.prism.NullStatus
import com.union.campus.ui.prism.PrismButton

/**
 * 详情页对象在进程被杀后恢复不到时的兜底页面。
 *
 * 之前的做法是直接 popBackStack，用户从最近任务回来会「莫名其妙」被打回上一级；
 * 这里改成可读的过期提示 + 明确的返回动作，用户知道发生了什么也能自己退回去。
 */
@Composable
fun ExpiredDetailScreen(
    onBack: () -> Unit,
    title: String = "内容已过期",
    modifier: Modifier = Modifier,
) {
    UnionScreenScaffold(
        title = title,
        onBack = onBack,
        modifier = modifier,
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center,
        ) {
            NullStatus(
                icon = Icons.Outlined.HistoryToggleOff,
                title = "这条内容已经不在内存里了",
                subtitle = "应用在后台被系统回收，重新打开列表再点一次就能看到最新的内容。",
                action = {
                    PrismButton(onClick = onBack) { Text("返回列表") }
                },
            )
        }
    }
}