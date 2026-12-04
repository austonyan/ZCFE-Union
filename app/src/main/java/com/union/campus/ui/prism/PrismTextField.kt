package com.union.campus.ui.prism

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.autofill.contentType
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.VisualTransformation

/** Prism 输入框：连续圆角 16、聚焦 2dp 主色、卡片底、错误内联。 */
@Composable
fun PrismTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    supportingText: String? = null,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    /** 键盘动作回调；默认由 Compose 自己处理（如默认隐藏键盘）。 */
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 6,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    /** 系统自动填充/密码管理器的内容类型；非空时把字段标记给 Autofill 服务。 */
    contentType: ContentType? = null,
    enabled: Boolean = true,
    readOnly: Boolean = false,
) {
    val shape = prismShape(PrismShapeRole.Field)
    val container = surfaceColorOf(SurfaceLevel.Card)
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            // 标记用户名/密码等语义，让系统密码管理器能识别、填充与保存。
            .then(if (contentType != null) Modifier.contentType(contentType) else Modifier)
            // 让 TalkBack 读出「错在哪」，而不只是通用 Invalid input。
            .semantics {
                if (isError) supportingText?.let { this.error(it) }
            },
        label = { Text(label) },
        leadingIcon = leadingIcon?.let { icon ->
            { Icon(icon, contentDescription = null) }
        },
        trailingIcon = trailingIcon,
        supportingText = supportingText?.let { text ->
            {
                Text(
                    text = text,
                    style = footnoteStyle(),
                    color = if (isError) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        isError = isError,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        visualTransformation = visualTransformation,
        enabled = enabled,
        readOnly = readOnly,
        shape = shape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            focusedContainerColor = container,
            unfocusedContainerColor = container,
            errorBorderColor = MaterialTheme.colorScheme.error,
            // Keep text on its validated neutral surface; use error for outline/supporting text.
            errorContainerColor = container,
            cursorColor = MaterialTheme.colorScheme.primary,
        ),
    )
}
