package com.union.campus.ui.screens.study

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import com.union.campus.ui.prism.PrismIconButton
import com.union.campus.ui.prism.PrismTextField

/**
 * 学习区共用搜索框：课程/通知/成绩/班级选择四处同形。
 * 搜索确认先收起焦点，再执行可选的 [onSearch]（如课程远程搜索立即请求）。
 */
@Composable
fun StudySearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    clearContentDescription: String = "清除搜索",
    onSearch: () -> Unit = {},
) {
    val focusManager = LocalFocusManager.current
    PrismTextField(
        value = query,
        onValueChange = onQueryChange,
        label = label,
        modifier = modifier,
        leadingIcon = Icons.Rounded.Search,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {
            focusManager.clearFocus()
            onSearch()
        }),
        trailingIcon = if (query.isEmpty()) {
            null
        } else {
            {
                PrismIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = clearContentDescription,
                    onClick = { onQueryChange("") },
                )
            }
        },
    )
}
