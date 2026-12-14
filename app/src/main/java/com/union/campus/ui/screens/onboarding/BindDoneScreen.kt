package com.union.campus.ui.screens.onboarding

import com.union.campus.data.remote.electric.electricSetupDescription
import com.union.campus.data.remote.electric.hasConfirmedElectricRoom

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shower
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.union.campus.core.maskAccount
import com.union.campus.di.ServiceLocator
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.PrismToggleRow
import com.union.campus.ui.prism.caption1Style
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.work.UnionNotifications
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

// 登记例外（lead 裁决 O-08）：引导流叶子形 motif，终屏对勾块目标半径与 OnboardingIntro 同源（24/8），
// 入场动画的起始大半径（40）一并登记为命名常量。
private val BindDoneCheckCorner = 24.dp
private val BindDoneCheckCornerSmall = 8.dp
private val BindDoneCheckCornerExpanded = 40.dp

/** 绑定完成：四套账号就绪状态 + 开启提醒 + 进入应用。 */
@Composable
fun BindDoneScreen(
    onEnter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = ServiceLocator.settings
    val credentials = ServiceLocator.credentials
    var remindOn by remember { mutableStateOf<Boolean?>(null) }
    var shown by remember { mutableStateOf(false) }
    var credentialsLoaded by remember { mutableStateOf(false) }
    // 凭证含 Keystore 解密与 JSON 解析，统一放到 IO 读一次；组合主线程不再同步读盘。
    // 先保留最近一次快照，但读取完成前用行级占位，不把默认空凭证渲染成真实状态。
    var cred by remember { mutableStateOf(credentials.lastSnapshot()) }

    LaunchedEffect(Unit) {
        remindOn = settings.remindEnabled.first()
        cred = withContext(Dispatchers.IO) { credentials.load() }
        credentialsLoaded = true
        shown = true
    }

    val motion = rememberPrismMotion()
    val checkScale by animateFloatAsState(
        targetValue = if (shown) 1f else 0.92f,
        animationSpec = motion.defaultSpatial(),
        label = "bind-done-check",
    )
    val checkCorner by animateDpAsState(
        targetValue = if (shown) BindDoneCheckCorner else BindDoneCheckCornerExpanded,
        animationSpec = motion.defaultSpatial(),
        label = "bind-done-shape",
    )

    val context = LocalContext.current
    // 开关只表示「想不想收提醒」；能不能送达由 UnionNotifications 的三道关卡决定。
    // 与提醒中心共用同一个判断，两处展示的真实状态不会打架。
    var delivery by remember { mutableStateOf(UnionNotifications.deliveryStatus(context)) }
    // 系统是否还会弹授权框：问过且不再提示，就只剩去系统设置这一条路。
    var canAskPermission by remember {
        mutableStateOf(UnionNotifications.canRequestPostNotificationPermission(context))
    }

    // 权限框或系统设置回来后重读；权限结果不需要回调。
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        delivery = UnionNotifications.deliveryStatus(context)
        canAskPermission = UnionNotifications.canRequestPostNotificationPermission(context)
    }

    fun enter() {
        launchUi {
            settings.setOnboardingDone()
            settings.setBoundDone(true)
            onEnter()
        }
    }

    /** 主动恢复：按缺口分别申请权限或进系统/渠道设置，不改变提醒偏好。 */
    fun recoverDelivery() {
        delivery = UnionNotifications.deliveryStatus(context)
        when (delivery) {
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
                UnionNotifications.openAppNotificationSettings(context)
            }
            UnionNotifications.DeliveryStatus.AppDisabled ->
                UnionNotifications.openAppNotificationSettings(context)
            UnionNotifications.DeliveryStatus.ChannelBlocked ->
                UnionNotifications.openChannelNotificationSettings(context)
        }
    }

    val deliverySubtitle = when (delivery) {
        UnionNotifications.DeliveryStatus.Allowed -> "提醒可以送达"
        UnionNotifications.DeliveryStatus.PermissionMissing -> "未授权，提醒无法送达"
        UnionNotifications.DeliveryStatus.AppDisabled -> "系统通知已关闭，提醒无法送达"
        UnionNotifications.DeliveryStatus.ChannelBlocked -> "「校园提醒」渠道已关闭，提醒无法送达"
    }
    val deliveryAction = when (delivery) {
        UnionNotifications.DeliveryStatus.Allowed -> null
        UnionNotifications.DeliveryStatus.PermissionMissing ->
            if (canAskPermission) "允许通知" else "去系统设置"
        UnionNotifications.DeliveryStatus.AppDisabled -> "去系统设置"
        UnionNotifications.DeliveryStatus.ChannelBlocked -> "渠道设置"
    }

    val credSnapshot = cred
    val jwBound = credSnapshot?.jwStudentNo?.isNotBlank() == true
    val xxtBound = credSnapshot?.xxtAccount?.isNotBlank() == true
    val showerBound = credSnapshot?.showerToken?.isNotBlank() == true
    val electricBound = credSnapshot?.hasConfirmedElectricRoom() == true
    val boundCount = listOf(jwBound, xxtBound, showerBound, electricBound).count { it }

    UnionScreenScaffold(
        modifier = modifier,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = PrismSpace.Page, end = PrismSpace.Page, bottom = PrismSpace.Bottom),
            verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
        ) {
            Surface(
                shape = RoundedCornerShape(checkCorner, checkCorner, BindDoneCheckCornerSmall, checkCorner),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = checkScale
                        scaleY = checkScale
                    },
            ) {
                // 登记例外：对勾字形块 40dp 暂无对应 PrismIconSize 档位，保持现尺寸。
                Icon(Icons.Rounded.CheckCircle, null, Modifier.padding(20.dp).size(40.dp))
            }
            if (credentialsLoaded) {
                Text(
                    if (boundCount == 4) "四个平台账号已保存。" else "已保存 $boundCount 个平台账号，其余可在凭证中心补绑。",
                    style = subheadlineStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            PrismSection(title = "账号状态") {
                if (!credentialsLoaded) {
                    Text("账号状态加载中…", style = footnoteStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    PrismGroupedList {
                        StatusRow(
                            title = "教务",
                            subtitle = if (jwBound) "学号 ${maskAccount(credSnapshot?.jwStudentNo.orEmpty())}" else "可在凭证中心登录",
                            ok = jwBound, icon = Icons.Rounded.School,
                        )
                        StatusRow(
                            title = "学习通",
                            subtitle = if (xxtBound) "账号 ${maskAccount(credSnapshot?.xxtAccount.orEmpty())}" else "可在凭证中心登录",
                            ok = xxtBound, icon = Icons.AutoMirrored.Rounded.Assignment,
                        )
                        StatusRow(
                            title = "洗浴",
                            subtitle = if (showerBound) "手机 ${maskAccount(credSnapshot?.showerMobile.orEmpty())}" else "可在凭证中心登录",
                            ok = showerBound, icon = Icons.Rounded.Shower,
                        )
                        StatusRow(
                            title = "电费",
                            subtitle = credSnapshot?.electricSetupDescription().orEmpty(),
                            ok = electricBound, icon = Icons.Rounded.Bolt,
                        )
                    }
                }
            }

            PrismSection(title = "提醒") {
                val remindersEnabled = remindOn
                if (remindersEnabled == null) {
                    Text("提醒设置加载中…", style = footnoteStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else PrismGroupedList {
                    PrismToggleRow(
                        title = "开启提醒",
                        subtitle = "上课、考试、作业与低电量",
                        checked = remindersEnabled,
                        onCheckedChange = { on ->
                            remindOn = on
                            launchUi { settings.setRemindEnabled(on) }
                            // 自动申请只针对「运行时未授权」且全局只弹一次；
                            // 渠道关闭或总开关关闭要靠下面的系统设置入口。
                            if (on && delivery == UnionNotifications.DeliveryStatus.PermissionMissing) {
                                // 结果不需要回调：ON_RESUME 会重读 delivery 与能否再弹框。
                                UnionNotifications.requestPostNotificationPermissionOnce(context)
                            }
                        },
                        leading = { IconBadge(Icons.Rounded.Notifications) },
                    )
                    PrismRow(
                        title = "系统通知",
                        subtitle = deliverySubtitle,
                        leading = { IconBadge(Icons.Rounded.Notifications) },
                        trailing = {
                            if (deliveryAction != null) {
                                PrismTextButton(onClick = { recoverDelivery() }) {
                                    Text(deliveryAction, maxLines = 1)
                                }
                            } else {
                                Text(
                                    "已允许",
                                    style = caption1Style(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                        },
                    )
                }
            }

            PrismButton(
                onClick = {
                    if (remindOn == true && delivery == UnionNotifications.DeliveryStatus.PermissionMissing) {
                        // 先叫出系统授权框，再进入应用；拒绝也不拦进入。
                        UnionNotifications.requestPostNotificationPermissionOnce(context)
                    }
                    enter()
                },
                enabled = remindOn != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("进入应用")
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null)
            }

        }
    }
}

@Composable
private fun StatusRow(
    title: String,
    subtitle: String,
    ok: Boolean,
    icon: ImageVector,
) {
    PrismRow(
        title = title,
        subtitle = subtitle,
        leading = { IconBadge(icon) },
        trailing = {
            Text(if (ok) "已保存" else "未绑定", style = caption1Style(), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        },
    )
}
