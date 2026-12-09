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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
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

/** 表单里能承接错误的字段：提交失败时焦点落到第一个出错的字段。 */
private enum class HomeworkLoginField { Account, Password }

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
    // 校验错误挂到具体字段上，服务端错误另走表单级提示（没有字段可归因）。
    var accountError by rememberSaveable { mutableStateOf<String?>(null) }
    var passwordError by rememberSaveable { mutableStateOf<String?>(null) }
    var formError by rememberSaveable { mutableStateOf<String?>(null) }
    var passwordVisible by remember { mutableStateOf(false) }

    val accountFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }
    // 焦点请求必须发生在出错字段重新组合之后，交给 LaunchedEffect 排队；
    // 处理完立刻清空，同一个字段再次出错时还能重新定位。
    var focusTarget by remember { mutableStateOf<HomeworkLoginField?>(null) }
    LaunchedEffect(focusTarget) {
        when (focusTarget) {
            HomeworkLoginField.Account -> runCatching { accountFocus.requestFocus() }
            HomeworkLoginField.Password -> runCatching { passwordFocus.requestFocus() }
            null -> Unit
        }
        focusTarget = null
    }

    // 返回时若有未提交的输入，先确认放弃；什么都没填则直接返回。
    val guardedBack = rememberDiscardInputGuard(
        hasInput = account.isNotBlank() || password.isNotBlank(),
        onBack = onBack,
    )

    fun submit() {
        if (loading) return
        val name = account.trim()
        // 字段级校验：错误同时挂到输入框（isError/supportingText）与读屏语义上。
        accountError = if (name.isBlank()) "输入学习通手机号或学号" else null
        passwordError = if (password.isBlank()) "输入学习通密码" else null
        formError = null
        val firstInvalid = when {
            accountError != null -> HomeworkLoginField.Account
            passwordError != null -> HomeworkLoginField.Password
            else -> null
        }
        if (firstInvalid != null) {
            focusTarget = firstInvalid
            return
        }
        loading = true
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
                formError = e.userMessage
            } catch (e: Exception) {
                haptics.error()
                formError = "登录失败：${e.userFacingMessage()}"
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
                    "登录后按截止时间列出未交作业。",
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
                        "只读同步 · 登录凭证仅加密保存在本机",
                        style = footnoteStyle(),
                        color = prismTextMuted(MaterialTheme.colorScheme.onPrimaryContainer),
                    )
                }
            }

            PrismTextField(
                value = account,
                onValueChange = { account = it; accountError = null; formError = null },
                label = "手机号或学号",
                modifier = Modifier.focusRequester(accountFocus),
                contentType = ContentType.Username,
                leadingIcon = Icons.Outlined.Person,
                supportingText = accountError,
                isError = accountError != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                enabled = !loading,
            )
            PrismTextField(
                value = password,
                onValueChange = { password = it; passwordError = null; formError = null },
                label = "学习通密码",
                modifier = Modifier.focusRequester(passwordFocus),
                contentType = ContentType.Password,
                leadingIcon = Icons.Outlined.Lock,
                supportingText = passwordError,
                isError = passwordError != null,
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
                subtitle = if (rememberPassword) "登录已失效时尝试自动登录" else "不保存密码，失效后手动登录",
                checked = rememberPassword,
                enabled = !loading,
                onCheckedChange = { rememberPassword = it },
            )

            // 服务端错误没有可归因的字段：用 polite live region 播报，不抢焦点。
            formError?.let { message ->
                Text(
                    message,
                    style = footnoteStyle(),
                    color = PrismTextRole.Danger.color(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite },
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
                "遇到图形验证码时，应用内暂无输入入口，可稍后再试。",
                style = footnoteStyle(),
                color = PrismTextRole.Secondary.color(),
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}
