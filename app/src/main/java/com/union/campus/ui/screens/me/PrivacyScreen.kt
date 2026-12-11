package com.union.campus.ui.screens.me

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.ScreenshotMonitor
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.union.campus.di.ServiceLocator
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismAlertDialog
import com.union.campus.ui.prism.PrismAnimatedText
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismMotion
import com.union.campus.ui.prism.PrismNumberWheelSheet
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismStatus
import com.union.campus.ui.prism.PrismToggleRow
import com.union.campus.ui.prism.PrismValueChip
import com.union.campus.ui.prism.caption2Style
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.rememberPrismMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

// ---------------- 隐私与安全 ----------------

/** 缓存占用的人类可读文本：不足 1 MB 显示 KB，否则显示 MB。 */
private fun formatCacheSize(bytes: Long): String = if (bytes < 1024L * 1024L) {
    "${(bytes + 1023L) / 1024L} KB"
} else {
    String.format(Locale.US, "%.1f MB", bytes / 1024.0 / 1024.0)
}

/** 隐私与安全：生物识别、自动锁定、防截屏、日志脱敏、清缓存与清数据。 */
@Composable
fun PrivacyScreen(
    onBack: () -> Unit,
    onWipeAll: () -> Unit,
    modifier: Modifier = Modifier,
    requestBiometric: suspend () -> Boolean = { true },
) {
    val settings = ServiceLocator.settings
    val entities = ServiceLocator.entities
    val messenger = LocalPrismMessenger.current
    val motion = rememberPrismMotion()
    val scope = rememberCoroutineScope()

    val biometric by settings.biometricUnlock.collectAsState(initial = false)
    val autoLock by settings.autoLock.collectAsState(initial = true)
    val autoLockMinutes by settings.autoLockMinutes.collectAsState(initial = 5)
    val screenshotBlock by settings.screenshotBlock.collectAsState(initial = false)

    var confirmWipe by remember { mutableStateOf(false) }
    var confirmClearCache by remember { mutableStateOf(false) }
    var autoLockSheet by remember { mutableStateOf(false) }
    var biometricBusy by remember { mutableStateOf(false) }
    // 缓存字节数用原生 Long 状态，避免 Long 装箱。
    var cacheBytes by remember { mutableLongStateOf(0L) }
    var cacheMeasured by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        cacheBytes = withContext(Dispatchers.IO) { entities.totalSizeBytes() }
        cacheMeasured = true
    }

    if (confirmClearCache) {
        PrismAlertDialog(
            title = "清除缓存",
            body = "删除课表、成绩、洗浴会话等本机缓存；凭证、设置和当天上课提醒记录会保留。" +
                "下次进入相应页面会重新获取。",
            confirmText = "清除缓存",
            destructive = true,
            onConfirm = {
                confirmClearCache = false
                launchUi {
                    withContext(Dispatchers.IO) { entities.removeAll() }
                    cacheBytes = withContext(Dispatchers.IO) { entities.totalSizeBytes() }
                    cacheMeasured = true
                    messenger.success("已清除业务缓存 · 当前缓存 ${formatCacheSize(cacheBytes)}")
                }
            },
            onDismiss = { confirmClearCache = false },
        )
    }
    if (confirmWipe) {
        PrismAlertDialog(
            title = "清除全部数据",
            body = "删除四个平台的凭证、本机业务缓存和设置，并回到欢迎页，不可撤销。" +
                "当天已发过的上课提醒记录仍保留；不会停止洗浴，也不会取消预约或排队。",
            confirmText = "清除全部数据", destructive = true,
            onConfirm = {
                confirmWipe = false
                launchUi {
                    ServiceLocator.jwRepository.logout()
                    ServiceLocator.xxtRepository.logout()
                    ServiceLocator.showerRepository.logout()
                    ServiceLocator.electricRepository.unbindAccount()
                    entities.removeAll()
                    ServiceLocator.credentials.clear()
                    ServiceLocator.settings.clearAll()
                    onWipeAll()
                }
            },
            onDismiss = { confirmWipe = false },
        )
    }
    UnionScreenScaffold(
        onBack = onBack,
        modifier = modifier,
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PrismGroupedList {
                PrismToggleRow(
                    title = "生物识别解锁",
                    leading = { IconBadge(Icons.Outlined.Fingerprint) },
                    checked = biometric,
                    enabled = !biometricBusy,
                    onCheckedChange = { on ->
                        if (biometricBusy) return@PrismToggleRow
                        biometricBusy = true
                        scope.launch {
                            try {
                                if (!on || requestBiometric()) {
                                    settings.setBiometricUnlock(on)
                                } else {
                                    messenger.warning("验证未通过，未开启生物识别解锁")
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                messenger.error("生物识别设置未保存，请稍后重试")
                            } finally {
                                biometricBusy = false
                            }
                        }
                    },
                )
                PrismToggleRow(
                    title = "自动锁定",
                    subtitle = if (!biometric) "需先开启生物识别解锁" else null,
                    leading = { IconBadge(Icons.Outlined.LockClock) },
                    checked = autoLock,
                    enabled = biometric,
                    inlineAction = {
                        AnimatedVisibility(
                            visible = biometric && autoLock,
                            enter = fadeIn(motion.tween(PrismMotion.Fast)) +
                                expandHorizontally(motion.spec(PrismMotion.springSmooth())),
                            exit = fadeOut(motion.tween(PrismMotion.Fast)) +
                                shrinkHorizontally(motion.spec(PrismMotion.springSmooth())),
                        ) {
                            PrismValueChip(
                                text = "$autoLockMinutes 分钟",
                                enabled = biometric,
                                // 数值胶囊会独立聚焦：声明用途，读屏才知道改的是哪一项。
                                purpose = "自动锁定延迟",
                                onClick = { autoLockSheet = true },
                            )
                        }
                    },
                    onCheckedChange = { on ->
                        launchUi { settings.setAutoLock(on) }
                    },
                )
                PrismToggleRow(
                    title = "防截屏",
                    leading = { IconBadge(Icons.Outlined.ScreenshotMonitor) },
                    checked = screenshotBlock,
                    onCheckedChange = { on ->
                        launchUi { settings.setScreenshotBlock(on) }
                    },
                )
                PrismRow(
                    title = "日志脱敏",
                    subtitle = "已开启",
                    leading = { IconBadge(Icons.Outlined.Shield) },
                    trailing = {
                        Icon(
                            Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = PrismStatus.success(),
                            modifier = Modifier.size(20.dp),
                        )
                    },
                )
            }
            Text(
                "生物识别解锁使用指纹或面容验证。防截屏开启后，全应用禁止截屏与录屏。",
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            PrismGroupedList {
                PrismRow(
                    title = "清除缓存",
                    subtitle = "删除课表、成绩、洗浴会话等本机缓存，保留凭证、设置和当天上课提醒记录",
                    leading = { IconBadge(Icons.Outlined.CleaningServices) },
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (cacheMeasured) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        "当前缓存",
                                        style = caption2Style(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    PrismAnimatedText(
                                        text = formatCacheSize(cacheBytes),
                                        style = footnoteStyle(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    },
                    onClick = { confirmClearCache = true },
                )
                PrismRow(
                    title = "清除全部数据", subtitle = "删除凭证、缓存与设置；保留当天上课提醒记录，不影响洗浴设备状态",
                    leading = { IconBadge(Icons.Outlined.DeleteForever) },
                    onClick = { confirmWipe = true },
                )
            }

            Spacer(Modifier.height(12.dp))
        }
    }

    PrismNumberWheelSheet(
        visible = autoLockSheet,
        title = "自动锁定延迟",
        subtitle = "离开超过所选时长后，再次进入需验证（1–60 分钟）",
        unit = "分钟",
        range = 1..60,
        value = autoLockMinutes,
        onConfirm = { minutes ->
            autoLockSheet = false
            // 成功提示放到持久化成功之后：写入失败时不再先报成功再报错。
            launchUi {
                settings.setAutoLockMinutes(minutes)
                messenger.success("自动锁定已设为离开 $minutes 分钟")
            }
        },
        onDismiss = { autoLockSheet = false },
    )
}
