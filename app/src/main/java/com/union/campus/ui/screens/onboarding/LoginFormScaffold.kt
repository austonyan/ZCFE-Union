package com.union.campus.ui.screens.onboarding

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.union.campus.ui.common.ScrollablePageColumn
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismIconButton
import com.union.campus.ui.prism.PrismProgressRail
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.footnoteStyle

/**
 * 登录/绑定表单页的共用骨架：顶栏帮助 → 进度条 → intro → 内容 → 错误条+提交按钮 →
 * 提交后区域 → 稍后绑定 → 页脚动作 → 脚注，顺序固定。
 *
 * 稍后绑定的回退（如 onSkip ?: onNext）由调用点求值后经 [onSkip] 传入，本骨架不做回退；
 * [skipLabel] 与 [onSkip] 皆非空才渲染。帮助动作在 [helpContentDescription] 与 [onHelp] 皆非空时渲染。
 */
@Composable
internal fun LoginFormScaffold(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    showProgress: Boolean = true,
    progressStep: Int,
    progressTotal: Int = 5,
    helpContentDescription: String? = null,
    onHelp: (() -> Unit)? = null,
    intro: @Composable () -> Unit = {},
    error: String?,
    submitLabel: String,
    submitIcon: ImageVector = Icons.AutoMirrored.Rounded.Login,
    submitLoading: Boolean,
    submitEnabled: Boolean = true,
    onSubmit: () -> Unit,
    skipLabel: String? = OnboardingCopy.SkipBinding,
    skipEnabled: Boolean = true,
    onSkip: (() -> Unit)? = null,
    afterSubmit: @Composable () -> Unit = {},
    footerActions: @Composable () -> Unit = {},
    footnote: String? = null,
    content: @Composable () -> Unit,
) {
    UnionScreenScaffold(
        onBack = onBack,
        actions = {
            if (helpContentDescription != null && onHelp != null) {
                PrismIconButton(
                    icon = Icons.AutoMirrored.Outlined.HelpOutline,
                    contentDescription = helpContentDescription,
                    onClick = onHelp,
                )
            }
        },
    ) { padding ->
        ScrollablePageColumn(
            padding = padding,
            modifier = modifier,
            ime = true,
        ) {
            if (showProgress) {
                PrismProgressRail(
                    step = progressStep,
                    total = progressTotal,
                    labels = OnboardingCopy.StepLabels,
                )
            }
            intro()
            content()
            Column(Modifier.fillMaxWidth()) {
                OnboardingError(error)
                PrismButton(
                    onClick = onSubmit,
                    loading = submitLoading,
                    enabled = submitEnabled,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(submitIcon, null)
                    Text(submitLabel, maxLines = 1)
                }
            }
            afterSubmit()
            if (skipLabel != null && onSkip != null) {
                PrismTextButton(
                    onClick = onSkip,
                    enabled = skipEnabled,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Schedule, null)
                    Text(skipLabel, maxLines = 1)
                }
            }
            footerActions()
            footnote?.let {
                Text(
                    it,
                    style = footnoteStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
