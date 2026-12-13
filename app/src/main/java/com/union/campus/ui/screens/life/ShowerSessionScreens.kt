package com.union.campus.ui.screens.life

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.union.campus.core.AppError
import com.union.campus.core.userFacingMessage
import com.union.campus.data.repo.formatShowerEpoch
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.ElectricStats
import com.union.campus.domain.ShowerOrder
import com.union.campus.domain.ShowerSessionState
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismAlertDialog
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismSwitch
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.bodyStyle
import com.union.campus.ui.prism.pageTitleStyle
import com.union.campus.ui.prism.prismFocusRing
import com.union.campus.ui.prism.rememberPrismHaptics
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.ui.prism.surfaceColorOf
import com.union.campus.ui.prism.footnoteStyle
import java.util.Locale
import kotlinx.coroutines.delay

// ---------------- 洗浴会话 ----------------

/** 能解析时去重币种并走两位金额格式；不能解析时只去空白，保留服务端原文。 */
private fun formatShowerAmount(raw: String): String {
    val compact = raw.filterNot(Char::isWhitespace)
    if (compact.isBlank()) return ""

    val amount = compact
        .dropWhile { it == '¥' || it == '￥' }
        .removeSuffix("元")
        .replace(",", "")
        .toDoubleOrNull()
        ?.takeIf { it.isFinite() }
        ?: return compact
    return "¥${ElectricStats.formatMoney(amount)}"
}

/**
 * 洗浴中全屏页：计时、屏幕常亮与结束洗浴。
 *
 * 洗浴进行中不允许跳转其他页面：本页没有返回箭头、没有账单入口，系统返回键只弹
 * 结束确认。唯一出口是「结束洗浴」，成功后回到进入前的页面。
 *
 * 结束结果不明时进入“结束结果待确认”：锁定页内只读核对设备状态与账单摘要，
 * 确认结束后再清理会话，避免让用户只能重复提交结束请求。
 *
 * 布局复用 [ShowerLockedScaffold] + [LockedMetricCard]，与预约锁定页保持同一骨架。
 */
@Composable
fun ShowerSessionScreen(
    session: ShowerSessionState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shower = ServiceLocator.showerRepository
    val settings = ServiceLocator.settings
    val messenger = LocalPrismMessenger.current
    val haptics = rememberPrismHaptics()
    val keepScreenOn by settings.keepScreenOn.collectAsState(initial = true)
    val view = LocalView.current
    // 秒级计时器：Int 原生状态，避免每秒重组路径上的自动装箱。
    var elapsedSec by remember { mutableIntStateOf(((System.currentTimeMillis() - session.startedAt) / 1000).toInt()) }
    var endConfirm by remember { mutableStateOf(false) }
    var ending by remember { mutableStateOf(false) }
    // 结束结果待确认：请求失败时不清会话，先进入只读核对页。
    var endResultPending by remember { mutableStateOf(false) }
    var verifying by remember { mutableStateOf(false) }
    var summary by remember { mutableStateOf<ShowerOrder?>(null) }
    var summaryError by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<String?>(null) }

    DisposableEffect(keepScreenOn) {
        view.keepScreenOn = keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            elapsedSec = ((System.currentTimeMillis() - session.startedAt) / 1000).toInt()
        }
    }

    // 进入待确认后只读核对一次账单摘要；失败保留说明，不阻断退出。
    LaunchedEffect(endResultPending) {
        if (!endResultPending) return@LaunchedEffect
        verifying = true
        try {
            summary = shower.latestOrderSummary()
            summaryError = if (summary == null) "未能读取账单摘要，请稍后重试" else null
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: AppError) {
            summaryError = "读取账单摘要失败：${e.userMessage}"
        } catch (e: Exception) {
            summaryError = "读取账单摘要失败：${e.userFacingMessage()}"
        } finally {
            verifying = false
        }
    }

    /** 向服务端核对是否仍有未完成订单；已结束才清会话并返回。 */
    fun verifyEndResult() {
        if (verifying) return
        verifying = true
        launchUi {
            try {
                when (shower.verifyEnded()) {
                    true -> {
                        shower.clearActiveSession()
                        messenger.success("已确认结束洗浴")
                        onBack()
                    }
                    false -> {
                        result = "核对结果：设备仍在运行。请继续洗浴，确认结束后再退出。"
                    }
                    else -> {
                        result = "核对结果不明：请稍后重试，或以账单显示为准。"
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: AppError) {
                result = "核对失败：${e.userMessage}"
            } catch (e: Exception) {
                result = "核对失败：${e.userFacingMessage()}"
            } finally {
                verifying = false
            }
        }
    }

    /** 账单已显示本次结束后，确认清理本地会话。 */
    fun confirmEndedLocally() {
        if (verifying) return
        verifying = true
        launchUi {
            try {
                shower.clearActiveSession()
                messenger.success("已确认结束洗浴")
                onBack()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                result = "退出失败：${e.userFacingMessage()}"
            } finally {
                verifying = false
            }
        }
    }

    // 洗浴进行中拦截系统返回：不离开页面，改为弹出结束确认；待确认时保持锁定。
    BackHandler(enabled = result == null) {
        if (!endResultPending) endConfirm = true
    }

    if (endConfirm) {
        PrismAlertDialog(
            title = "结束洗浴",
            body = "确认关闭设备并结束洗浴？",
            confirmText = "结束洗浴",
            destructive = true,
            onConfirm = {
                endConfirm = false
                if (!ending) {
                    ending = true
                    launchUi {
                        try {
                            shower.endShower()
                            ending = false
                            messenger.success("已结束洗浴")
                            onBack()
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: AppError) {
                            ending = false
                            endResultPending = true
                            result = "结束结果未确认：${e.userMessage}。洗浴可能已结束，请核对账单后再退出。"
                        } catch (e: Exception) {
                            ending = false
                            endResultPending = true
                            result = "结束结果未确认：${e.userFacingMessage()}。洗浴可能已结束，请核对账单后再退出。"
                        }
                    }
                }
            },
            onDismiss = { endConfirm = false },
        )
    }
    if (result != null) {
        PrismAlertDialog(
            title = "结束结果",
            body = result ?: "",
            confirmText = "关闭",
            dismissText = null,
            onConfirm = { result = null },
            onDismiss = { result = null },
        )
    }

    val elapsedText = String.format(Locale.ROOT, "%02d:%02d", elapsedSec / 60, elapsedSec % 60)

    if (endResultPending) {
        // 按 Q19 暂定，待确认态刻意硬切为只读锁定页，避免过渡期间仍暴露结束操作。
        // 结束结果待确认：整页只读。核对完成或账单显示已结束后才清理会话。
        val summaryMatches = summary?.let { s ->
            (s.orderSn.isNotBlank() && s.orderSn == session.orderSn) ||
                (s.time.isNotBlank() && s.time == formatShowerEpoch(session.startedAt.toString()))
        } ?: false
        ShowerLockedScaffold(
            icon = Icons.Rounded.StopCircle,
            title = "结束结果待确认",
            subtitle = "设备可能已停止，请核对后再退出",
            modifier = modifier,
            primaryMetric = {
                LockedMetricCard(
                    // 时钟是纯数字展示，用 ROOT 固定阿拉伯数字与冒号，不随设备语言漂移。
                    value = elapsedText,
                    label = "已用时长",
                    progress = 1f,
                    supporting = "结束请求已发出，结果未确认；请勿重复提交。",
                )
            },
            details = {
                PrismCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = surfaceColorOf(SurfaceLevel.Card),
                    corner = 28f,
                ) {
                    Text(
                        session.deviceName,
                        style = pageTitleStyle(),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        listOf(session.buildingName, session.areaName)
                            .map { it.trim() }
                            .filter { it.isNotBlank() }
                            .joinToString(" · "),
                        style = subheadlineStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (session.orderSn.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "订单号 ${session.orderSn}",
                            style = footnoteStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "开始于 ${formatShowerEpoch(session.startedAt.toString())}",
                        style = footnoteStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                PrismCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = surfaceColorOf(SurfaceLevel.Card),
                    corner = 28f,
                ) {
                    Text("账单摘要", style = pageTitleStyle(), color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(4.dp))
                    val s = summary
                    when {
                        verifying -> ShowerLoadingRow("正在读取账单摘要")
                        s != null -> {
                            Text(
                                "${s.time} · ${s.deviceName}",
                                style = subheadlineStyle(),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                listOf(s.durationText, formatShowerAmount(s.amount))
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                    .ifBlank { "记录已生成" },
                                style = footnoteStyle(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        else -> Text(
                            summaryError ?: "暂无账单记录",
                            style = subheadlineStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            actions = {
                PrismButton(
                    onClick = { verifyEndResult() },
                    enabled = !verifying,
                    loading = verifying,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("重新核对结束结果")
                }
                PrismButton(
                    onClick = { confirmEndedLocally() },
                    enabled = !verifying && summaryMatches,
                    filled = false,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (summaryMatches) "账单显示已结束，退出" else "账单未显示本次记录")
                }
                PrismButton(
                    onClick = {
                        // 核对表明仍在洗浴：回到计时页，可再走一次受 busy 保护的结束流程。
                        endResultPending = false
                        result = null
                    },
                    enabled = !verifying,
                    filled = false,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("继续洗浴")
                }
            },
        )
        return
    }

    ShowerLockedScaffold(
        icon = Icons.Rounded.WaterDrop,
        modifier = modifier,
        primaryMetric = {
            LockedMetricCard(
                // 时钟是纯数字展示，用 ROOT 固定阿拉伯数字与冒号，不随设备语言漂移。
                value = elapsedText,
                label = "已用时长",
                // 洗浴中无剩余比例概念，用整圈表达“持续进行”，与预约页共用同一环。
                progress = 1f,
            )
        },
        details = {
            PrismCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = surfaceColorOf(SurfaceLevel.Card),
                corner = 28f,
            ) {
                Text(
                    session.deviceName,
                    style = pageTitleStyle(),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    listOf(session.buildingName, session.areaName)
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    style = subheadlineStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            PrismCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = surfaceColorOf(SurfaceLevel.Card),
                corner = 28f,
            ) {
                // 整行可点：和设置页的开关行同一套语义（role=Switch），开关本身只作指示。
                val screenOnInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        // 与 PrismToggleRow 同款：焦点轮廓放在 toggleable 之前、6dp 圆角，
                        // 复用同一 InteractionSource，不新增第二个焦点目标。
                        .prismFocusRing(screenOnInteraction, RoundedCornerShape(6.dp))
                        .toggleable(
                            value = keepScreenOn,
                            role = Role.Switch,
                            interactionSource = screenOnInteraction,
                            onValueChange = { on ->
                                haptics.toggle()
                                launchUi { settings.setKeepScreenOn(on) }
                            },
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("屏幕常亮", style = bodyStyle(), modifier = Modifier.weight(1f))
                    PrismSwitch(
                        checked = keepScreenOn,
                        interactive = false,
                        interactionSource = screenOnInteraction,
                    )
                }
            }
        },
        actions = {
            PrismButton(
                onClick = { endConfirm = true },
                enabled = !ending,
                loading = ending,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.StopCircle, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("结束洗浴")
            }
        },
    )
}
