package com.union.campus.ui.screens.onboarding

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.union.campus.core.AppError
import com.union.campus.core.logDebugDetail
import com.union.campus.di.ServiceLocator
import com.union.campus.ui.common.ExternalLinks
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.openExternalLink
import com.union.campus.ui.common.rememberDiscardInputGuard
import com.union.campus.ui.prism.PrismAlertDialog
import com.union.campus.ui.prism.PrismAnimatedText
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismIconButton
import com.union.campus.ui.prism.PrismMessageTone
import com.union.campus.ui.prism.PrismProgressRail
import com.union.campus.ui.prism.PrismTextField
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.rememberPrismMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 登录教务：学号 + 教务密码 + 验证码（按需）。 */
@Composable
fun LoginAcademicScreen(
    onBack: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    showProgress: Boolean = true,
    skipLabel: String = OnboardingCopy.SkipBinding,
    onSkip: (() -> Unit)? = null,
) {
    val jw = ServiceLocator.jwRepository
    val motion = rememberPrismMotion()
    val messenger = LocalPrismMessenger.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val studentFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }
    val captchaFocus = remember { FocusRequester() }

    var studentNo by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var captcha by rememberSaveable { mutableStateOf("") }
    var needCaptcha by rememberSaveable { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    // 字段校验原因与请求级错误分开：编辑字段时只清掉本字段的旧原因，不需要再提交一次。
    var studentError by rememberSaveable { mutableStateOf<String?>(null) }
    var passwordError by rememberSaveable { mutableStateOf<String?>(null) }
    var captchaError by rememberSaveable { mutableStateOf<String?>(null) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var passwordVisible by remember { mutableStateOf(false) }
    var helpVisible by rememberSaveable { mutableStateOf(false) }
    var captchaBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var captchaLoading by remember { mutableStateOf(false) }

    // 返回时若有未提交的输入，先确认放弃；什么都没填则直接返回。
    val guardedBack = rememberDiscardInputGuard(
        hasInput = studentNo.isNotBlank() || password.isNotBlank() || captcha.isNotBlank(),
        onBack = onBack,
    )

    fun refreshCaptcha() {
        if (studentNo.isBlank() || captchaLoading || loading) return
        val account = studentNo.trim()
        captchaLoading = true
        error = null
        captcha = ""
        captchaBitmap = null
        scope.launch {
            try {
                val bytes = jw.captchaImage(account)
                if (studentNo.trim() == account) {
                    captchaBitmap = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: AppError) {
                // 图片占位区本身提供失败说明与刷新入口，避免同一失败再进错误条。
            } catch (_: Exception) {
                // 图片占位区本身提供失败说明与刷新入口，避免同一失败再进错误条。
            } finally {
                captchaLoading = false
            }
        }
    }

    /** 校验并定位到首个错误字段；原因写到字段自己的 errorText 上。 */
    fun validate(): Boolean {
        studentError = if (studentNo.isBlank()) OnboardingCopy.StudentNumberRequired else null
        passwordError = if (password.isBlank()) "请输入密码" else null
        captchaError = if (needCaptcha && captcha.isBlank()) "请输入图形验证码" else null
        return when {
            studentError != null -> { studentFocus.requestFocus(); false }
            passwordError != null -> { passwordFocus.requestFocus(); false }
            captchaError != null -> { captchaFocus.requestFocus(); false }
            else -> true
        }
    }

    fun doLogin() {
        if (loading || captchaLoading || !validate()) return
        loading = true
        error = null
        focusManager.clearFocus()
        scope.launch {
            try {
                // 验证码（如需要）必须随表单提交，否则服务端会一直要求验证码
                jw.login(studentNo.trim(), password, captcha.trim())
                messenger.feedback(PrismMessageTone.Success)
                onNext()
            } catch (e: CancellationException) {
                throw e
            } catch (e: AppError.InvalidCaptcha) {
                messenger.feedback(PrismMessageTone.Error)
                // 原始服务端文案只进日志；提示固定为可读原因，并清空旧答案后换一张图。
                e.logDebugDetail("LoginAcademic")
                error = e.userMessage
                needCaptcha = true
                captcha = ""
                captchaError = null
                // 先解除 loading，refreshCaptcha 在请求进行中会拒绝刷新。
                loading = false
                refreshCaptcha()
            } catch (e: AppError.Validation) {
                messenger.feedback(PrismMessageTone.Error)
                e.logDebugDetail("LoginAcademic")
                error = e.userMessage
                if (e.reason.contains("验证码")) {
                    needCaptcha = true
                    captcha = ""
                    captchaError = null
                    loading = false
                    refreshCaptcha()
                }
            } catch (e: AppError) {
                messenger.feedback(PrismMessageTone.Error)
                // 原始异常细节只进日志；登录提示只展示可读原因，不拼 debugDetail。
                e.logDebugDetail("LoginAcademic")
                error = e.userMessage
            } catch (e: Exception) {
                messenger.feedback(PrismMessageTone.Error)
                error = "登录失败，请稍后重试"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        if (needCaptcha && captchaBitmap == null) refreshCaptcha()
    }

    if (helpVisible) {
        PrismAlertDialog(
            title = "教务登录帮助",
            body = "使用学号和教务密码。出现图形验证码时按图输入；看不清可点「刷新验证码」。",
            confirmText = "关闭",
            dismissText = null,
            onConfirm = { helpVisible = false },
            onDismiss = { helpVisible = false },
        )
    }

    UnionScreenScaffold(
        onBack = guardedBack,
        actions = {
            PrismIconButton(
                icon = Icons.AutoMirrored.Outlined.HelpOutline,
                contentDescription = "教务登录帮助",
                onClick = { helpVisible = true },
            )
        },
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (showProgress) {
                PrismProgressRail(
                    step = 2,
                    total = 5,
                    labels = OnboardingCopy.StepLabels,
                )
            }

            OnboardingIntro(
                title = "登录教务",
                description = "登录后可查看课表、成绩和考试。",
                icon = Icons.Rounded.Person,
            )
            PrismTextField(
                value = studentNo,
                onValueChange = {
                    studentNo = it
                    studentError = null
                    needCaptcha = false
                    captcha = ""
                    captchaBitmap = null
                    error = null
                },
                label = "学号",
                contentType = ContentType.Username,
                modifier = Modifier.focusRequester(studentFocus),
                isError = studentError != null,
                errorText = studentError,
                leadingIcon = Icons.Rounded.Person,
                enabled = !loading && !captchaLoading,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next,
                ),
            )
            Column(
                Modifier
                    .fillMaxWidth()
                    .animateContentSize(motion.defaultSpatial()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PrismTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        passwordError = null
                        error = null
                    },
                    label = "密码",
                    contentType = ContentType.Password,
                    modifier = Modifier.focusRequester(passwordFocus),
                    enabled = !loading,
                    isError = passwordError != null,
                    errorText = passwordError,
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
                        imeAction = if (needCaptcha) ImeAction.Next else ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus()
                            doLogin()
                        },
                    ),
                )
                if (needCaptcha) {
                    // 窄屏或大字号时状态文字与刷新按钮上下排列，恢复动作不会被长文案挤出屏幕。
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        // 这里比较的是「去掉页面 16dp 边距后的内容宽度」，不是窗口宽度：
                        // 横排实际需要 120dp 图片 + 12dp 间距 + 「刷新验证码」按钮 ≈ 230dp（1.0 字号），
                        // 用 360dp 判定会让最常见的 360dp 宽手机永远走上下排列。
                        val stacked = maxWidth < 260.dp || LocalDensity.current.fontScale >= 1.3f
                        // 图片取回来后交叉淡入替换"加载中"提示，不再闪一下。
                        val captchaImage: @Composable (Modifier) -> Unit = { imageModifier ->
                            Crossfade(
                                targetState = captchaBitmap,
                                modifier = imageModifier,
                                animationSpec = motion.fastEffects(),
                                label = "captcha-image",
                            ) { bmp ->
                                if (bmp != null) {
                                    // 图片按容器宽度铺满、固定 48dp 高；ContentScale 默认 Fit 保持比例并在盒内居中。
                                    // 容器尺寸由上层传入的 imageModifier 决定（横排 weight(1f) 且 120dp 上限 / 堆叠整宽）。
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "图形验证码",
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                    )
                                } else {
                                    PrismAnimatedText(
                                        text = if (captchaLoading) "图形验证码加载中…" else "图形验证码加载失败，可点「刷新验证码」",
                                        style = footnoteStyle(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        val refreshButton: @Composable (Modifier) -> Unit = { buttonModifier ->
                            PrismTextButton(
                                onClick = { refreshCaptcha() },
                                modifier = buttonModifier,
                                enabled = !captchaLoading && !loading,
                            ) {
                                Text("刷新验证码", maxLines = 1)
                            }
                        }
                        if (stacked) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                captchaImage(Modifier.fillMaxWidth())
                                refreshButton(Modifier.fillMaxWidth())
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                captchaImage(Modifier.weight(1f).widthIn(max = 120.dp))
                                refreshButton(Modifier)
                            }
                        }
                    }
                    PrismTextField(
                        value = captcha,
                        onValueChange = {
                            captcha = it
                            captchaError = null
                            error = null
                        },
                        label = "图形验证码",
                        modifier = Modifier.focusRequester(captchaFocus),
                        enabled = !loading && !captchaLoading,
                        isError = captchaError != null,
                        errorText = captchaError,
                        supportingText = if (captchaError == null) "按图片输入，看不清可刷新验证码" else null,
                        leadingIcon = Icons.Rounded.VerifiedUser,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                doLogin()
                            },
                        ),
                    )
                }
            }

            Column(Modifier.fillMaxWidth()) {
                OnboardingError(error)
                PrismButton(
                    onClick = { doLogin() },
                    loading = loading,
                    enabled = !captchaLoading,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Login, null)
                    Spacer(Modifier.width(8.dp))
                    Text("登录", maxLines = 1)
                }
            }

            Column(Modifier.fillMaxWidth()) {
                PrismTextButton(onClick = onSkip ?: onNext, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Schedule, null)
                    Spacer(Modifier.width(8.dp))
                    Text(skipLabel, maxLines = 1)
                }
                PrismTextButton(
                    onClick = {
                        openExternalLink(ExternalLinks.RetrievePassword, onFailure = {
                            messenger.error("找回密码页面未打开，可重试")
                        })
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("忘记密码？", maxLines = 1)
                }
            }

            Text(
                "可在学校统一认证页面找回密码。账号凭证仅加密保存在本机。",
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}
