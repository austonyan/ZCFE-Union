package com.union.campus.ui.prism

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 滑块相对轨道左边的位移。
 *
 * 未选中固定贴左 4dp；选中贴右且保留 4dp 内边距。单独抽出来是为了让「开 / 关」
 * 的位置能被单测覆盖——上一版这里漏了 checked 判断，两个状态滑块都在右侧。
 */
internal fun switchThumbOffsetDp(checked: Boolean, thumbSize: Dp): Dp =
    if (checked) 52.dp - thumbSize - 4.dp else 4.dp