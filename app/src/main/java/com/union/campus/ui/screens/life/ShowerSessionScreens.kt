package com.union.campus.ui.screens.life

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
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
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.ShowerSessionState
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismAlertDialog
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSwitch
import com.union.campus.ui.prism.SectionHeader
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.bodyStyle
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.rememberPrismHaptics
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.ui.prism.surfaceColorOf
import java.util.Locale
import kotlinx.coroutines.delay

// ---------------- 洗浴会话 ----------------

/**
 * 洗浴中全屏页：计时、计费提示、屏幕常亮与结束洗浴。
 *
 * 洗浴进行中不允许跳转其他页面：本页没有返回箭头、没有账单入口，系统返回键只弹
 * 结束确认。唯一出口是「结束洗浴」，成功后回到进入前的页面。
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

    // 洗浴进行中拦截系统返回：不离开页面，改为弹出结束确认。
    BackHandler(enabled = result == null) { endConfirm = true }

    if (endConfirm) {
        PrismAlertDialog(
            title = "结束洗浴",
            body = "确认关闭设备并结束洗浴？",
            confirmText = "结束洗浴",
            destructive = true,
            onConfirm = {
                endConfirm = false
                ending = true
                launchUi {
                    try {
                        shower.endShower()
                        ending = false
                        messenger.success("已结束洗浴")
                        haptics.success()
                        onBack()
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: AppError) {
                        ending = false
                        result = "结束失败：${e.userMessage}。洗浴可能已结束，请稍后查看账单确认，勿重复操作。"
                    } catch (e: Exception) {
                        ending = false
                        result = "结束失败：${e.userFacingMessage()}。洗浴可能已结束，请稍后查看账单确认，勿重复操作。"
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
            confirmText = "确定",
            dismissText = null,
            onConfirm = { result = null },
            onDismiss = { result = null },
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(surfaceColorOf(SurfaceLevel.Page)),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconBadge(
                    Icons.Rounded.WaterDrop,
                    container = MaterialTheme.colorScheme.secondaryContainer,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Column(Modifier.weight(1f)) {
                    Text("洗浴进行中", style = headlineStyle(), color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        "本页已锁定，结束洗浴前无法切换到其他页面",
                        style = footnoteStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            LifeServiceCard(
                title = session.deviceName,
                location = "${session.buildingName} ${session.areaName}".trim(),
                value = "使用中",
                detail = "离开前请结束洗浴并确认设备已关闭。",
                icon = Icons.Rounded.Schedule,
                container = surfaceColorOf(SurfaceLevel.Card),
                onContainer = MaterialTheme.colorScheme.onSurface,
            )

            SectionHeader("本次洗浴")
            PrismCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = surfaceColorOf(SurfaceLevel.Card),
            ) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    val minutes = elapsedSec / 60
                    val secs = elapsedSec % 60
                    Text(
                        // 时钟是纯数字展示，用 ROOT 固定阿拉伯数字与冒号，不随设备语言漂移。
                        text = String.format(Locale.ROOT, "%02d:%02d", minutes, secs),
                        style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        "已使用时长",
                        style = footnoteStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            SectionHeader("计费提示")
            PrismGroupedList {
                PrismRow(
                    title = "已使用时长",
                    subtitle = "按实际时长计费，以最终账单为准",
                    leading = { IconBadge(Icons.Rounded.Info) },
                )
            }

            PrismCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = surfaceColorOf(SurfaceLevel.Card),
            ) {
                // 整行可点：和设置页的开关行同一套语义（role=Switch），开关本身只作指示。
                val screenOnInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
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
                    Column(Modifier.weight(1f)) {
                        Text("屏幕常亮", style = bodyStyle())
                        Text(
                            "停留本页时不自动锁屏",
                            style = footnoteStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    PrismSwitch(
                        checked = keepScreenOn,
                        interactive = false,
                        interactionSource = screenOnInteraction,
                    )
                }
            }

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
            Text(
                "结束后将返回上一页，账单可在生活页重新查看。",
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}