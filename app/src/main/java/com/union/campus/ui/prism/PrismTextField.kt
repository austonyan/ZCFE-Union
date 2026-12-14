package com.union.campus.ui.prism

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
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

/**
 * 密码可见性尾部切换按钮：[visible] 为当前是否明文显示，图标与读屏文案描述「点下去后的动作」，
 * 与三登录屏现行写法逐字一致（可见时给 VisibilityOff +「隐藏密码」，否则 Visibility +「显示密码」）。
 */
@Composable
fun PasswordVisibilityTrailingIcon(
    visible: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PrismIconButton(
        icon = if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
        contentDescription = if (visible) "隐藏密码" else "显示密码",
        modifier = modifier,
        onClick = onToggle,
    )
}

/** Prism 输入框：连续圆角 16、聚焦 2dp 主色、卡片底、错误内联。 */
@Composable
fun PrismTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    /** 正常状态下的说明（例如「验证码已发送」）；出错时不显示，避免把状态说明当错误播报。 */
    supportingText: String? = null,
    /** 校验/请求失败时真正的修正原因；只有它在错误态展示并作为 semantics.error 播报。 */
    errorText: String? = null,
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
    // 错误态只说修正原因，正常态才说字段说明：两者混用会把「验证码已发送」播报成错误。
    val helper = if (isError) errorText ?: supportingText else supportingText
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            // 标记用户名/密码等语义，让系统密码管理器能识别、填充与保存。
            .then(if (contentType != null) Modifier.contentType(contentType) else Modifier)
            // 让 TalkBack 读出「错在哪」，而不只是通用 Invalid input。
            .semantics {
                if (isError) helper?.let { this.error(it) }
            },
        label = { Text(label) },
        leadingIcon = leadingIcon?.let { icon ->
            { Icon(icon, contentDescription = null) }
        },
        trailingIcon = trailingIcon,
        supportingText = helper?.let { text ->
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
