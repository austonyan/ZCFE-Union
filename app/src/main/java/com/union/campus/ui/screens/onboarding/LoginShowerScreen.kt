package com.union.campus.ui.screens.onboarding

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.union.campus.core.AppError
import com.union.campus.di.ServiceLocator
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.rememberDiscardInputGuard
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismAnimatedText
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismIconButton
import com.union.campus.ui.prism.PrismMessageTone
import com.union.campus.ui.prism.PrismProgressRail
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.PrismTextField
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.rememberPrismMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 登录洗浴：大白U帮手机号 + 密码，支持验证码登录。 */
@Composable
fun LoginShowerScreen(
    onBack: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    showProgress: Boolean = true,
    skipLabel: String = OnboardingCopy.SkipBinding,
    onSkip: (() -> Unit)? = null,
) {
    val shower = ServiceLocator.showerRepository
    val messenger = LocalPrismMessenger.current
    val motion = rememberPrismMotion()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val mobileFocus = remember { FocusRequester() }
    val secretFocus = remember { FocusRequester() }
    var mobile by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var smsCode by rememberSaveable { mutableStateOf("") }
    var useSms by rememberSaveable { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var sendingSms by remember { mutableStateOf(false) }
    var smsSentMobile by rememberSaveable { mutableStateOf("") }
    var smsSentAt by rememberSaveable { mutableLongStateOf(0L) }
    var resendSeconds by remember { mutableIntStateOf(0) }
    // 字段校验原因与请求级错误分开：编辑字段时只清本字段的旧原因。
    var mobileError by rememberSaveable { mutableStateOf<String?>(null) }
    var secretError by rememberSaveable { mutableStateOf<String?>(null) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var passwordVisible by remember { mutableStateOf(false) }
    val busy = loading || sendingSms
    val smsSentToCurrent = smsSentMobile.isNotBlank() && smsSentMobile == mobile.trim()

    // 返回时若有未提交的输入，先确认放弃；什么都没填则直接返回。
    val guardedBack = rememberDiscardInputGuard(
        hasInput = mobile.isNotBlank() || password.isNotBlank() || smsCode.isNotBlank(),
        onBack = onBack,
    )

    LaunchedEffect(smsSentAt) {
        while (smsSentAt > 0L) {
            val elapsed = SystemClock.elapsedRealtime() - smsSentAt
            resendSeconds = if (elapsed in 0L until 60_000L) {
                ((60_000L - elapsed + 999L) / 1_000L).toInt()
            } else 0
            if (resendSeconds == 0) break
            delay(1_000L)
        }
    }

    fun sendSms() {
        if (loading || sendingSms) return
        val phone = mobile.trim()
        if (phone.isBlank()) {
            mobileError = OnboardingCopy.MobileNumberRequired
            mobileFocus.requestFocus()
            return
        }
        if (phone == smsSentMobile && SystemClock.elapsedRealtime() - smsSentAt in 0L until 60_000L) {
            useSms = true
            secretError = null
            error = null
            return
        }
        sendingSms = true
        error = null
        focusManager.clearFocus()
        scope.launch {
            try {
                shower.clientSendSms(phone)
                messenger.feedback(PrismMessageTone.Success)
                smsSentMobile = phone
                smsSentAt = SystemClock.elapsedRealtime()
                smsCode = ""
                secretError = null
                useSms = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: AppError) {
                messenger.feedback(PrismMessageTone.Error)
                error = e.userMessage
            } catch (e: Exception) {
                messenger.feedback(PrismMessageTone.Error)
                error = "验证码发送失败，请稍后重试"
            } finally {
                sendingSms = false
            }
        }
    }

    fun doLogin() {
        if (loading || sendingSms) return
        mobileError = if (mobile.isBlank()) OnboardingCopy.MobileNumberRequired else null
        secretError = when {
            !useSms && password.isBlank() -> "请输入密码"
            useSms && smsCode.isBlank() -> "请输入短信验证码"
            else -> null
        }
        when {
            mobileError != null -> { mobileFocus.requestFocus(); return }
            secretError != null -> { secretFocus.requestFocus(); return }
        }
        loading = true
        error = null
        focusManager.clearFocus()
        scope.launch {
            try {
                if (useSms) {
                    shower.clientFastLogin(mobile.trim(), smsCode.trim())
                } else {
                    shower.login(mobile.trim(), password)
                }
                messenger.feedback(PrismMessageTone.Success)
                onNext()
            } catch (e: CancellationException) {
                throw e
            } catch (e: AppError) {
                messenger.feedback(PrismMessageTone.Error)
                error = e.userMessage
            } catch (e: Exception) {
                messenger.feedback(PrismMessageTone.Error)
                error = "登录失败，请稍后重试"
            } finally {
                loading = false
            }
        }
    }

    UnionScreenScaffold(
        onBack = guardedBack,
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = PrismSpace.Page, end = PrismSpace.Page, bottom = PrismSpace.Bottom),
            verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
        ) {
            if (showProgress) {
                PrismProgressRail(
                    step = 4,
                    total = 5,
                    labels = OnboardingCopy.StepLabels,
                )
            }
            OnboardingIntro(
                title = "登录洗浴",
                description = "登录后可查看空闲设备、排队与账单。",
                icon = Icons.Rounded.Phone,
                showTitle = !showProgress,
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .animateContentSize(motion.defaultSpatial()),
                verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
            ) {
                // 密码登录 ↔ 验证码登录：小标题随模式上滑淡入，和下面换掉输入框的是同一次变化。
                PrismAnimatedText(
                    text = if (useSms) "短信验证码登录" else "密码登录",
                    style = headlineStyle(),
                )
                PrismTextField(
                    value = mobile,
                    onValueChange = {
                        mobile = it
                        smsCode = ""
                        mobileError = null
                        error = null
                    },
                    label = "手机号",
                    contentType = ContentType.Username,
                    modifier = Modifier.focusRequester(mobileFocus),
                    enabled = !busy,
                    isError = mobileError != null,
                    errorText = mobileError,
                    leadingIcon = Icons.Rounded.Phone,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Next,
                    ),
                )
                if (!useSms) {
                    PrismTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            secretError = null
                            error = null
                        },
                        label = "密码",
                        contentType = ContentType.Password,
                        modifier = Modifier.focusRequester(secretFocus),
                        enabled = !busy,
                        isError = secretError != null,
                        errorText = secretError,
                        leadingIcon = Icons.Rounded.Lock,
                        visualTransformation = if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            PrismIconButton(
                                icon = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (passwordVisible) "隐藏密码" else "显示密码",
                                onClick = { passwordVisible = !passwordVisible },
                            )
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                doLogin()
                            },
                        ),
                    )
                } else {
                    PrismTextField(
                        value = smsCode,
                        onValueChange = {
                            smsCode = it
                            secretError = null
                            error = null
                        },
                        label = "短信验证码",
                        modifier = Modifier.focusRequester(secretFocus),
                        enabled = !busy,
                        isError = secretError != null,
                        errorText = secretError,
                        leadingIcon = Icons.Rounded.Sms,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                doLogin()
                            },
                        ),
                        supportingText = if (smsSentToCurrent) "验证码已发送至当前手机号" else "发送验证码后再登录",
                    )
                }
            }
            Column(Modifier.fillMaxWidth()) {
                OnboardingError(error)
                PrismButton(
                    onClick = { doLogin() },
                    loading = loading,
                    enabled = !sendingSms,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Login, null)
                    Text("登录", maxLines = 1)
                }
            }

            PrismTextButton(
                onClick = {
                    if (!useSms) {
                        useSms = true
                        secretError = null
                        error = null
                    } else {
                        focusManager.clearFocus()
                        useSms = false
                        secretError = null
                        error = null
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Sms, null)
                Text(if (useSms) "密码登录" else "短信登录")
            }

            if (useSms) {
                val coolingDown = smsSentToCurrent && resendSeconds > 0
                AnimatedVisibility(
                    visible = sendingSms,
                    enter = expandVertically(motion.defaultSpatial()) + fadeIn(motion.defaultEffects()),
                    exit = shrinkVertically(motion.fastSpatial()) + fadeOut(motion.fastEffects()),
                ) {
                    Text(
                        "验证码发送中…",
                        style = footnoteStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                PrismButton(
                    onClick = { sendSms() },
                    filled = false,
                    loading = sendingSms,
                    enabled = !loading && !coolingDown,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (coolingDown) "${resendSeconds} 秒后可发送验证码" else "发送验证码")
                }
            }

            PrismTextButton(
                onClick = onSkip ?: onNext,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.Schedule, null)
                Text(skipLabel, maxLines = 1)
            }

            Text(
                "账号凭证仅加密保存在本机。",
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
