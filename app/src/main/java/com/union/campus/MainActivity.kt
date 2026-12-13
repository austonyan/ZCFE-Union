package com.union.campus

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.app.KeyguardManager

import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.union.campus.app.AppState
import com.union.campus.app.UnionApp
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.ThemePreferences
import com.union.campus.navigation.HomeworkTarget
import com.union.campus.ui.lock.AutoLockClock
import com.union.campus.ui.lock.LockGate
import com.union.campus.ui.theme.UnionTheme
import com.union.campus.work.UnionNotifications
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * 生物识别验证结果。取消与「不可用」必须区分开：
 * 取消 → 停在锁屏等重试；不可用 → 给一句能读懂的提示，不能卡死在锁屏上。
 */
sealed interface BiometricOutcome {

    /** 验证通过。 */
    data object Success : BiometricOutcome

    /** 用户主动取消（返回键/取消按钮）。 */
    data object Cancelled : BiometricOutcome

    /** 本机没有可用的验证方式，或验证被系统拒绝；[message] 可直接展示给用户。 */
    data class Unavailable(val message: String) : BiometricOutcome
}

class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // 品牌启动页：必须在 super.onCreate() 前安装，系统才会按启动主题绘制第一帧。
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        // 起始页判定（今天页/欢迎页）完成前保留启动画面，避免系统画面与 Compose 首帧之间闪出空白。
        // 锁屏期间由 LockGate 直接把 contentReady 置 true，锁屏就是首帧。
        splashScreen.setKeepOnScreenCondition { !AppState.contentReady }
        // 边到边：系统栏透明、内容延伸至系统栏下方，insets 统一交给 Compose
        enableEdgeToEdge()

        MainActivityHolder.attach(this)
        consumeDeepLink(intent)

        setContent {
            val screenshotBlock by ServiceLocator.settings.screenshotBlock.collectAsState(initial = false)
            if (screenshotBlock) {
                window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            val themeMode by ServiceLocator.settings.themeMode.collectAsState(initial = "system")
            val dynamicColor by ServiceLocator.settings.dynamicColor.collectAsState(initial = false)
            val presetColor by ServiceLocator.settings.themeColorPreset.collectAsState(initial = "teal")
            val resolvedTheme = ThemePreferences.resolve(
                rawMode = themeMode,
                rawPresetId = presetColor,
                requestedDynamicColor = dynamicColor,
                supportsDynamicColor = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S,
                systemDark = isSystemInDarkTheme(),
            )
            UnionTheme(
                darkTheme = resolvedTheme.resolvedDark,
                dynamicColor = resolvedTheme.effectiveDynamicColor,
                presetColor = resolvedTheme.resolvedPresetId,
            ) {
                // 自动锁定门控：开启时验证通过才渲染 UnionApp，取消/失败停在锁屏。
                LockGate { UnionApp() }
            }
        }
    }

    /** 通知点击时若任务已在栈顶，Activity 不会重建，需要在这里接一次。 */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeDeepLink(intent)
    }

    private fun consumeDeepLink(intent: Intent?) {
        val link = intent?.getStringExtra(UnionNotifications.EXTRA_DEEP_LINK)
        if (!link.isNullOrBlank()) {
            AppState.deepLink = link
            // 已交给 AppState 暂存，旋转重建时不要再次展开用户刚收起的条目。
            if (link.startsWith("${HomeworkTarget.Route}?")) intent.removeExtra(UnionNotifications.EXTRA_DEEP_LINK)
        }
    }

    override fun onPause() {
        super.onPause()
        // 自动锁定的判定基准：落盘，进程被系统回收后冷启动还能读回。
        AutoLockClock.recordLeft(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        MainActivityHolder.detach(this)
    }

    /** 生物识别验证（挂起直到结果）。 */
    suspend fun authenticate(): BiometricOutcome = suspendCancellableCoroutine { cont ->
        try {
            val authenticators = resolveAuthenticators()
            if (authenticators == null) {
                cont.resume(BiometricOutcome.Unavailable(noAuthenticatorMessage()))
                return@suspendCancellableCoroutine
            }
            val executor = ContextCompat.getMainExecutor(this)
            val prompt = BiometricPrompt(
                this,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        if (cont.isActive) cont.resume(BiometricOutcome.Success)
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        if (!cont.isActive) return
                        cont.resume(
                            when (errorCode) {
                                BiometricPrompt.ERROR_USER_CANCELED,
                                BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                                BiometricPrompt.ERROR_CANCELED,
                                -> BiometricOutcome.Cancelled
                                BiometricPrompt.ERROR_LOCKOUT ->
                                    BiometricOutcome.Unavailable("尝试次数过多，请稍后再验证")
                                BiometricPrompt.ERROR_LOCKOUT_PERMANENT ->
                                    BiometricOutcome.Unavailable("生物识别已被系统锁定，请先用锁屏密码解锁设备后再试")
                                else -> BiometricOutcome.Unavailable(
                                    errString.toString().ifBlank { "验证未完成，请重试" },
                                )
                            },
                        )
                    }
                },
            )
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle("解锁 郑财校园")
                .setSubtitle("使用生物识别或设备锁屏方式验证身份")
                .setAllowedAuthenticators(authenticators)
            // 只允许生物识别时必须显式给取消按钮；带 DEVICE_CREDENTIAL 的组合不允许设置。
            if (authenticators == BiometricManager.Authenticators.BIOMETRIC_WEAK) {
                info.setNegativeButtonText("取消")
            }
            prompt.authenticate(info.build())
            cont.invokeOnCancellation { prompt.cancelAuthentication() }
        } catch (e: Exception) {
            if (cont.isActive) {
                cont.resume(BiometricOutcome.Unavailable("本机暂时无法调起身份验证，请稍后重试"))
            }
        }
    }

    /**
     * 可选验证方式：优先「生物识别 + 设备锁屏密码」，退到纯生物识别。
     * Android 10 及以下的 canAuthenticate 不支持前一种组合，但提示框本身能走锁屏密码，
     * 所以设备设有锁屏时仍然尝试组合值，避免把用户挡在锁屏外面。
     */
    private fun resolveAuthenticators(): Int? {
        val manager = BiometricManager.from(this)
        val combined = BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (manager.canAuthenticate(combined) == BiometricManager.BIOMETRIC_SUCCESS) return combined
        if (manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
            BiometricManager.BIOMETRIC_SUCCESS
        ) {
            return BiometricManager.Authenticators.BIOMETRIC_WEAK
        }
        return if (isDeviceSecure()) combined else null
    }

    private fun isDeviceSecure(): Boolean =
        (getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)?.isDeviceSecure == true

    /** 没有任何可用验证方式时的可读提示（锁屏上直接展示）。 */
    private fun noAuthenticatorMessage(): String {
        val code = BiometricManager.from(this)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
        return if (code == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED) {
            "本机还没有录入指纹或面容。请在系统设置中录入，或设置锁屏密码后重试。"
        } else {
            "本机没有可用的指纹、面容或锁屏密码验证，暂时无法解锁。"
        }
    }
}

/** Compose 层访问 Activity 的桥。 */
object MainActivityHolder {
    private var activity: MainActivity? = null

    fun attach(a: MainActivity) {
        activity = a
    }

    fun detach(a: MainActivity) {
        // 配置变更（旋转等）时新实例的 onCreate 早于旧实例的 onDestroy，
        // 无条件置空会把刚接上的新实例也抹掉，锁屏就再也弹不出验证框。
        if (activity === a) activity = null
    }

    /** 调起一次身份验证；界面不在时视为「不可用」，绝不能当成通过。 */
    suspend fun authenticate(): BiometricOutcome =
        activity?.authenticate() ?: BiometricOutcome.Unavailable("应用界面未就绪，请重试")

    /** 只关心「是否通过」的调用点（隐私设置开关）。 */
    suspend fun requestBiometric(): Boolean = authenticate() == BiometricOutcome.Success

    /** 锁屏上的「退出应用」。 */
    fun exitApp() {
        activity?.finishAffinity()
    }
}
