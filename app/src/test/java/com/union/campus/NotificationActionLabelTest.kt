package com.union.campus

import com.union.campus.ui.common.notificationActionLabel
import com.union.campus.work.UnionNotifications.DeliveryStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 通知投递缺口的动作文案：四态 × 能否再弹框逐一核对，
 * 与绑定完成屏、提醒中心现行写法保持一致（canAsk 只影响未授权一态）。
 */
class NotificationActionLabelTest {

    @Test
    fun allowedHasNoAction() {
        assertNull(notificationActionLabel(DeliveryStatus.Allowed, canAskPermission = true))
        assertNull(notificationActionLabel(DeliveryStatus.Allowed, canAskPermission = false))
    }

    @Test
    fun permissionMissingDependsOnCanAsk() {
        assertEquals(
            "允许通知",
            notificationActionLabel(DeliveryStatus.PermissionMissing, canAskPermission = true),
        )
        assertEquals(
            "去系统设置",
            notificationActionLabel(DeliveryStatus.PermissionMissing, canAskPermission = false),
        )
    }

    @Test
    fun appDisabledAlwaysGoesToAppSettings() {
        assertEquals(
            "去系统设置",
            notificationActionLabel(DeliveryStatus.AppDisabled, canAskPermission = true),
        )
        assertEquals(
            "去系统设置",
            notificationActionLabel(DeliveryStatus.AppDisabled, canAskPermission = false),
        )
    }

    @Test
    fun channelBlockedAlwaysGoesToChannelSettings() {
        assertEquals(
            "渠道设置",
            notificationActionLabel(DeliveryStatus.ChannelBlocked, canAskPermission = true),
        )
        assertEquals(
            "渠道设置",
            notificationActionLabel(DeliveryStatus.ChannelBlocked, canAskPermission = false),
        )
    }
}
