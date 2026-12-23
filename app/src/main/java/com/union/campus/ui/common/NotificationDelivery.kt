package com.union.campus.ui.common

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.union.campus.work.UnionNotifications

/**
 * 系统通知投递状态：运行时权限 / 应用通知总开关 / 渠道三道关卡的真实状态。
 *
 * 与提醒偏好（`remindEnabled` 等）分开持有：偏好只说明用户想不想要，
 * 这里说明系统放不放行。绑定完成屏与提醒中心默认检查校园提醒，关于页显式检查更新渠道；
 * 各处共用读取与恢复逻辑，各自的标题/副文案仍留调用点本地拼装。
 */
class NotificationDeliveryState(
    initialStatus: UnionNotifications.DeliveryStatus,
    initialCanAskPermission: Boolean,
    private val channelId: String = UnionNotifications.CHANNEL_ID,
) {
    var status by mutableStateOf(initialStatus)
        private set

    /** 系统是否还会弹授权框：问过且不再提示，就只剩去系统设置这一条路。 */
    var canAskPermission by mutableStateOf(initialCanAskPermission)
        private set

    /** 重读真实投递状态：权限或系统设置回来后调用（[rememberNotificationDelivery] 已接 ON_RESUME）。 */
    fun refresh(context: Context) {
        status = UnionNotifications.deliveryStatus(context, channelId)
        canAskPermission = UnionNotifications.canRequestPostNotificationPermission(context)
    }

    /**
     * 主动恢复：按缺口分别申请权限或进系统/渠道设置，不改变提醒偏好。
     *
     * @param onUnavailable 打开设置页失败时回调：参数为 true 表示渠道设置打开失败，
     * 为 false 表示应用通知设置打开失败；默认静默（绑定完成屏的行为）。
     */
    fun recover(
        context: Context,
        onUnavailable: (Boolean) -> Unit = {},
    ) {
        status = UnionNotifications.deliveryStatus(context, channelId)
        when (status) {
            UnionNotifications.DeliveryStatus.Allowed -> Unit
            UnionNotifications.DeliveryStatus.PermissionMissing -> {
                // Android 13 起同一权限还能再问一次，所以先按系统实际状态判断还能不能弹框；
                // 只有系统不再弹（永久拒绝）时才只能去应用通知设置里授予。
                canAskPermission = UnionNotifications.canRequestPostNotificationPermission(context)
                if (canAskPermission &&
                    UnionNotifications.requestPostNotificationPermission(context)
                ) {
                    // 结果不需要回调：ON_RESUME 会重读 deliveryStatus。
                    return
                }
                if (!UnionNotifications.openAppNotificationSettings(context)) onUnavailable(false)
            }
            UnionNotifications.DeliveryStatus.AppDisabled -> {
                if (!UnionNotifications.openAppNotificationSettings(context)) onUnavailable(false)
            }
            UnionNotifications.DeliveryStatus.ChannelBlocked -> {
                if (!UnionNotifications.openChannelNotificationSettings(context, channelId)) onUnavailable(true)
            }
        }
    }
}

/**
 * 持有 [NotificationDeliveryState] 并在 ON_RESUME 时刷新：
 * 权限框或系统设置回来后重读，三处开关都可能在那边被改动，权限结果不需要回调。
 */
@Composable
fun rememberNotificationDelivery(channelId: String = UnionNotifications.CHANNEL_ID): NotificationDeliveryState {
    val context = LocalContext.current
    val state = remember(context, channelId) {
        NotificationDeliveryState(
            initialStatus = UnionNotifications.deliveryStatus(context, channelId),
            initialCanAskPermission = UnionNotifications.canRequestPostNotificationPermission(context),
            channelId = channelId,
        )
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        state.refresh(context)
    }
    return state
}

/**
 * 投递缺口对应的唯一动作文案：四态与绑定完成屏、提醒中心现行写法逐字一致。
 * [canAskPermission] 只影响 PermissionMissing 一态（还能弹框就先申请，否则去系统设置）。
 */
fun notificationActionLabel(
    status: UnionNotifications.DeliveryStatus,
    canAskPermission: Boolean,
): String? = when (status) {
    UnionNotifications.DeliveryStatus.Allowed -> null
    UnionNotifications.DeliveryStatus.PermissionMissing ->
        if (canAskPermission) "允许通知" else "去系统设置"
    UnionNotifications.DeliveryStatus.AppDisabled -> "去系统设置"
    UnionNotifications.DeliveryStatus.ChannelBlocked -> "渠道设置"
}
