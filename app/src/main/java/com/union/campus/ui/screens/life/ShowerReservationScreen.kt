package com.union.campus.ui.screens.life

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.union.campus.domain.ShowerReservation
import com.union.campus.ui.prism.PrismAlertDialog
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismStatus
import com.union.campus.ui.prism.SurfaceLevel
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.pageTitleStyle
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.ui.prism.surfaceColorOf
import java.util.Locale

/**
 * 预约成功后的全屏锁定页。
 *
 * 页面只保留两个出口：启动已预约的设备，或取消预约。预约期间设备列表/排队入口
 * 都不再渲染，系统返回键也只弹说明、不离开本页，避免误操作导致预约被占用。
 *
 * 布局复用 [ShowerLockedScaffold] + [LockedMetricCard]，与洗浴中页保持同一骨架。
 */
@Composable
fun ShowerReservationScreen(
    reservation: ShowerReservation,
    buildingName: String,
    busy: Boolean,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onExpired: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var backAttempted by remember { mutableStateOf(false) }
    // 秒级倒计时以服务端下发的 expiresAt 为起点，本地只负责递减显示。
    val remaining = rememberReservationRemaining(reservation.expiresAt)
    LaunchedEffect(remaining) {
        if (remaining <= 0) onExpired()
    }

    // 预约锁定期间不允许系统返回离开本页；只提示先启动或取消。
    BackHandler { backAttempted = true }
    if (backAttempted) {
        PrismAlertDialog(
            title = "预约已锁定",
            body = "请先启动设备或取消预约，再离开本页。",
            confirmText = "知道了",
            dismissText = null,
            onConfirm = { backAttempted = false },
            onDismiss = { backAttempted = false },
        )
    }

    val urgent = remaining <= 60
    val timerColor = if (urgent) PrismStatus.warning() else MaterialTheme.colorScheme.primary
    val total = reservation.maxWaitSeconds.coerceAtLeast(1)
    val fraction = (remaining.toFloat() / total).coerceIn(0f, 1f)
    val buildingText = buildingName.buildingLabelOrEmpty()
    val areaText = reservation.areaName.ifBlank { "当前区域" }

    ShowerLockedScaffold(
        icon = Icons.Rounded.Schedule,
        title = "预约已锁定",
        subtitle = "启动设备或取消预约前，本页不会离开",
        modifier = modifier,
        primaryMetric = {
            LockedMetricCard(
                // 倒计时是纯数字展示，固定阿拉伯数字与冒号，不随设备语言漂移。
                value = String.format(Locale.ROOT, "%02d:%02d", remaining / 60, remaining % 60),
                label = "剩余预约时间",
                progress = fraction,
                accent = timerColor,
                supporting = if (remaining > 0) {
                    "请在倒计时内启动设备。超时后应用会尝试释放预约，结果以页面状态为准。"
                } else {
                    "预约已过期，正在释放预约。若页面未自动退出，可手动取消预约。"
                },
                supportingAccent = if (urgent) PrismStatus.warning() else null,
            )
        },
        details = {
            PrismCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = surfaceColorOf(SurfaceLevel.Card),
                corner = 28f,
            ) {
                Text(
                    reservation.deviceName,
                    style = pageTitleStyle(),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (buildingText.isBlank()) areaText else "$buildingText · $areaText",
                    style = subheadlineStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        actions = {
            PrismButton(
                onClick = onStart,
                enabled = remaining > 0 && !busy,
                loading = busy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("启动设备")
            }
            PrismButton(
                onClick = onCancel,
                enabled = !busy,
                filled = false,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Rounded.WaterDrop, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("取消预约")
            }
        },
        footer = "预约期间已暂停其他设备的预约与排队，避免同时占用设备。",
    )
}

/** 只在楼栋名有效时做展示规范化，空名不强行补“未命名楼栋”。 */
private fun String.buildingLabelOrEmpty(): String =
    if (isBlank()) "" else buildingLabel(this)