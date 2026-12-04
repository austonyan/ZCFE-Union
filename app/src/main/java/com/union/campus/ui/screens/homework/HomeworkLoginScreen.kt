package com.union.campus.ui.screens.homework

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.union.campus.core.AppError
import com.union.campus.core.logDebugDetail
import com.union.campus.core.userFacingMessage
import com.union.campus.di.ServiceLocator
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.rememberDiscardInputGuard
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismAlpha
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismCorner
import com.union.campus.ui.prism.PrismProgressRail
import com.union.campus.ui.prism.PrismTextField
import com.union.campus.ui.prism.PrismTextRole
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.PrismToggleRow
import com.union.campus.ui.prism.bodyStyle
import com.union.campus.ui.prism.color
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.prismTextMuted
import com.union.campus.ui.prism.rememberPrismHaptics
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.ui.prism.withAlpha
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 登录学习通：手机号/学号 + 密码。只读说明放在表单上方，
 * 让用户先知道这个入口不会提交作业，再决定是否填密码。
 */
@Composable
fun HomeworkLoginScreen(
    onBack: () -> Unit,
    onLoggedIn: () -> Unit,
    modifier: Modifier = Modifier,
    showProgress: Boolean = false,
    onSkip: (() -> Unit)? = null,
) {
    val repo = ServiceLocator.xxtRepository
    val messenger = LocalPrismMessenger.current
    val haptics = rememberPrismHaptics()
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    var account by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var rememberPassword by rememberSaveable { mutableStateOf(true) }
    var loading by remember { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var passwordVisible by remember { mutableStateOf(false) }

    // 返回时若有未提交的输入，先确认放弃；什么都没填则直接返回。
    val guardedBack = rememberDiscardInputGuard(
        hasInput = account.isNotBlank() || password.isNotBlank(),
        onBack = onBack,
    )

    fun submit() {
        if (loading) return
        val name = account.trim()
        if (name.isBlank()) { error = "输入学习通手机号或学号"; return }
        if (password.isBlank()) { error = "输入学习通密码"; return }
        loading = true
        error = null
        scope.launch {
            try {
                repo.login(name, password, rememberPassword)
                haptics.success()
                messenger.success("已登录学习通")
                onLoggedIn()
            } catch (e: CancellationException) {
                throw e
            } catch (e: AppError) {
                haptics.error()
                // 原始异常细节只进日志，不要拼进提示（否则会把 HTML/类名展示给用户）。
                e.logDebugDetail("HomeworkLogin")
                error = e.userMessage
            } catch (e: Exception) {
                haptics.error()
                error = "登录失败：${e.userFacingMessage()}"
            } finally {
                loading = false
            }
        }
    }

    UnionScreenScaffold(
        title = "登录学习通",
        onBack = guardedBack,
        modifier = modifier,
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (showProgress) {
                PrismProgressRail(
                    step = 3,
                    total = 5,
                    labels = listOf("欢迎", "教务", "学习通", "洗浴", "电费"),
                )
            }
            PrismCard(
                modifier = Modifier.fillMaxWidth(),
                corner = PrismCorner.Xxl,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    "作业截止提醒",
                    style = headlineStyle(),
                    color = prismTextMuted(MaterialTheme.colorScheme.onPrimaryContainer),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "登录后按截止时间列出未交作业，并在截止前提醒。",
                    style = subheadlineStyle(),
                    color = prismTextMuted(MaterialTheme.colorScheme.onPrimaryContainer),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "提醒需在「我的 → 提醒中心」开启总开关和作业提醒，并允许系统通知。",
                    style = footnoteStyle(),
                    color = prismTextMuted(MaterialTheme.colorScheme.onPrimaryContainer),
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(
                        Icons.Outlined.Lock,
                        container = prismTextMuted(MaterialTheme.colorScheme.onPrimaryContainer)
                            .withAlpha(PrismAlpha.ContainerTint),
                        tint = prismTextMuted(MaterialTheme.colorScheme.onPrimaryContainer),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "只读 · 账号密码仅加密保存在本机",
                        style = footnoteStyle(),
                        color = prismTextMuted(MaterialTheme.colorScheme.onPrimaryContainer),
                    )
                }
            }

            PrismTextField(
                value = account,
                onValueChange = { account = it; error = null },
                label = "手机号或学号",
                contentType = ContentType.Username,
                leadingIcon = Icons.Outlined.Person,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                enabled = !loading,
            )
            PrismTextField(
                value = password,
                onValueChange = { password = it; error = null },
                label = "学习通密码",
                contentType = ContentType.Password,
                leadingIcon = Icons.Outlined.Lock,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                visualTransformation = if (passwordVisible) VisualTransformation.None
                else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (passwordVisible) "隐藏密码" else "显示密码",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
                enabled = !loading,
            )

            PrismToggleRow(
                title = "记住密码",
                subtitle = if (rememberPassword) "登录状态过期后自动重新登录" else "只保存账号，过期后手动登录",
                checked = rememberPassword,
                enabled = !loading,
                onCheckedChange = { rememberPassword = it },
            )

            error?.let {
                Text(
                    it,
                    style = footnoteStyle(),
                    color = PrismTextRole.Danger.color(),
      
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            PrismButton(
                onClick = { submit() },
                loading = loading,
                enabled = !loading,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (loading) "正在登录…" else "登录学习通")
            }

            onSkip?.let { skip ->
                PrismTextButton(onClick = skip, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Schedule, null)
                    Spacer(Modifier.width(8.dp))
                    Text("稍后绑定", maxLines = 1)
                }
            }

            Text(
                "遇到图形验证码时，应用内暂无输入入口，可稍后再试，或到学习通查看。",
                style = footnoteStyle(),
                color = PrismTextRole.Secondary.color(),
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}
