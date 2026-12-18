package com.union.campus.ui.screens.me

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Grade
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Shower
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.LowElectricMode
import com.union.campus.domain.LowElectricSettings
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.ScrollablePageColumn
import com.union.campus.ui.common.notificationActionLabel
import com.union.campus.ui.common.rememberNotificationDelivery
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismInlineActionReveal
import com.union.campus.ui.prism.PrismMessageTone
import com.union.campus.ui.prism.PrismNoticeBanner
import com.union.campus.ui.prism.PrismNoticeTone
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismNumberWheelSheet
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.PrismSegmented
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.PrismToggleRow
import com.union.campus.ui.prism.PrismValueChip
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.work.ClassLiveScheduler
import com.union.campus.work.JwChangeWorker
import com.union.campus.work.UnionNotifications
import com.union.campus.work.clearJwChangeBaseline
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

// ---------------- 提醒中心 ----------------

/**
 * 提醒中心：与真实生效范围一致——总开关联动、阈值可调。
 *
 * 开关行标明提醒出现的位置。需要调数值的开关在开启后于开关旁边露出数值胶囊，
 * 点胶囊从底部弹出滚轮选择，数值只作为行内动作存在，不再单独占一张卡片。
 */
@Composable
fun RemindersCenterScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = ServiceLocator.settings
    val messenger = LocalPrismMessenger.current
    val motion = rememberPrismMotion()
    val context = LocalContext.current
    // 真实投递状态（权限 / 总开关 / 渠道）与提醒偏好是两件事，这里只放前者。
    // 从系统设置、权限框回来时由 rememberNotificationDelivery 的 ON_RESUME 重新读一次。
    val deliveryState = rememberNotificationDelivery()

    // 精确闹钟授权是另一道系统关卡：从系统授权页回来时在 ON_RESUME 重读，未授权行随之消失。
    var canExactAlarm by remember { mutableStateOf(ClassLiveScheduler.canScheduleExactAlarms(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        canExactAlarm = ClassLiveScheduler.canScheduleExactAlarms(context)
    }

    /**
     * 主动恢复：先重读状态，再按缺口走不同的路——
     * 运行时未授权先申请权限，系统不再弹框或总开关关闭进应用通知设置，渠道关闭进渠道设置。
     * 打开设置页失败时按缺口类型给出对应警告（回调参数 true 为渠道、false 为应用通知设置）。
     */
    fun requestNotifications() {
        deliveryState.recover(context) { channel ->
            if (channel) {
                messenger.warning("无法打开通知渠道设置。请在手机设置中找到「校园提醒」并允许。")
            } else {
                messenger.warning("无法打开通知设置。请在手机设置中找到本应用并允许通知。")
            }
        }
    }

    // 首帧不让默认值冒充真实偏好：值未就绪前对应开关禁用，避免用假值误操作。
    val remindEnabled: Boolean? by settings.remindEnabled.collectAsState(initial = null)
    val remindClass: Boolean? by settings.remindClass.collectAsState(initial = null)
    val remindClassLive: Boolean? by settings.remindClassLive.collectAsState(initial = null)
    val remindExam: Boolean? by settings.remindExam.collectAsState(initial = null)
    val remindAcademicProgress: Boolean? by settings.remindAcademicProgress.collectAsState(initial = null)
    val remindLowElectric: Boolean? by settings.remindLowElectric.collectAsState(initial = null)
    val remindEvaluation: Boolean? by settings.remindEvaluation.collectAsState(initial = null)
    val remindXxt: Boolean? by settings.remindXxtHomework.collectAsState(initial = null)
    val remindXxtNotice: Boolean? by settings.remindXxtNotice.collectAsState(initial = null)
    val remindJwNotice: Boolean? by settings.remindJwNotice.collectAsState(initial = null)
    val remindGradeUpdate: Boolean? by settings.remindGradeUpdate.collectAsState(initial = null)
    val remindShowerQueue: Boolean? by settings.remindShowerQueue.collectAsState(initial = null)
    val classLead: Int? by settings.remindClassLead.collectAsState(initial = null)
    val lowElectric by settings.lowElectricSettings.collectAsState(initial = null)
    val lowByDays = lowElectric?.mode == LowElectricMode.DAYS
    val lowUnit = if (lowByDays) "天" else "度"
    val lowThreshold = if (lowByDays) lowElectric?.daysThreshold else lowElectric?.kwhThreshold

    var classLeadSheet by rememberSaveable { mutableStateOf(false) }
    var thresholdSheet by rememberSaveable { mutableStateOf(false) }
    // 恢复默认值是一次批量写入，保存期间禁用入口，避免半恢复状态下重复提交。
    // 不能用 rememberSaveable：进程重建后没有在途协程会把它改回来，入口会一直不可用。
    var restoring by remember { mutableStateOf(false) }

    /**
     * 保存动作：成功提示放在持久化成功之后，写入失败时不再先报成功再报错。
     * [success] 只有 [block] 正常完成才发送。
     */
    fun set(success: String? = null, block: suspend () -> Unit) = launchUi {
        block()
        if (success != null) messenger.success(success)
    }

    // 先按旧开关重置暂停来源的基线，再开启，避免两次后台轮询间的关开漏记。
    // jwNotices/jwGrades 为本次开启要清基线的教务来源（总开关与恢复默认值时按开启后的子开关状态传入）。
    suspend fun changeReminder(
        on: Boolean,
        jwNotices: Boolean = false,
        jwGrades: Boolean = false,
        save: suspend () -> Unit,
    ) {
        if (on) {
            ServiceLocator.xxtRepository.resetDisabledReminderBaselines()
            if (jwNotices || jwGrades) {
                clearJwChangeBaseline(
                    ServiceLocator.entities,
                    notices = jwNotices,
                    grades = jwGrades,
                )
                JwChangeWorker.requestRun(context)
            }
        }
        save()
    }

    // 状态卡片文案：先说清「偏好开着、系统没放行」的区别，再给出这一种缺口对应的唯一动作。
    val blockedTitle = when (deliveryState.status) {
        UnionNotifications.DeliveryStatus.Allowed -> null
        UnionNotifications.DeliveryStatus.PermissionMissing ->
            if (remindEnabled == true) "提醒已开启，但通知未授权" else "通知未授权"
        UnionNotifications.DeliveryStatus.AppDisabled ->
            if (remindEnabled == true) "提醒已开启，但系统通知已关闭" else "系统通知已关闭"
        UnionNotifications.DeliveryStatus.ChannelBlocked -> "「校园提醒」渠道已关闭"
    }
    val blockedBody = when (deliveryState.status) {
        UnionNotifications.DeliveryStatus.Allowed -> ""
        UnionNotifications.DeliveryStatus.PermissionMissing ->
            "系统还没允许本应用发送通知。允许后，已开启的提醒会立即恢复送达。"
        UnionNotifications.DeliveryStatus.AppDisabled ->
            "系统设置里本应用的通知被关闭。重新允许后，已开启的提醒才会送达。"
        UnionNotifications.DeliveryStatus.ChannelBlocked ->
            "应用通知已允许，但「校园提醒」渠道被关闭，提醒无法送达。到渠道设置里重新打开即可。"
    }
    val blockedAction = notificationActionLabel(
        status = deliveryState.status,
        canAskPermission = deliveryState.canAskPermission,
    )
    val blockedContent = if (blockedTitle != null && blockedAction != null) {
        Triple(blockedTitle, blockedBody, blockedAction)
    } else {
        null
    }
    var lastBlockedContent by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    LaunchedEffect(blockedContent) {
        blockedContent?.let { lastBlockedContent = it }
    }

    UnionScreenScaffold(
        onBack = onBack,
        modifier = modifier,
    ) { padding ->
        ScrollablePageColumn(
            padding = padding,
        ) {
            AnimatedVisibility(
                visible = blockedContent != null,
                enter = fadeIn(motion.fastEffects()) +
                    expandVertically(motion.defaultSpatial()),
                exit = fadeOut(motion.fastEffects()) +
                    shrinkVertically(motion.defaultSpatial()),
            ) {
                val content = blockedContent ?: lastBlockedContent
                if (content != null) {
                    val (title, body, action) = content
                    PrismNoticeBanner(
                        title = title,
                        message = body,
                        tone = PrismNoticeTone.Warning,
                        actionLabel = action,
                        onAction = { requestNotifications() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(motion.defaultSpatial()),
                    )
                }
            }
            PrismSection("提醒") {
                PrismGroupedList {
                    PrismToggleRow(
                        title = "总开关",
                        subtitle = "控制下方各项提醒",
                        leading = { IconBadge(Icons.Outlined.Notifications) },
                        checked = remindEnabled ?: true,
                        enabled = remindEnabled != null,
                        onCheckedChange = { on ->
                            // 先申请系统通知权限，再在持久化成功后给出提示。
                            if (on) requestNotifications()
                            launchUi {
                                changeReminder(
                                    on,
                                    jwNotices = remindJwNotice ?: true,
                                    jwGrades = remindGradeUpdate ?: true,
                                ) { settings.setRemindEnabled(on) }
                                // 总开关变化同步常驻对账：关闭即取消闹钟与常驻，开启即重排。
                                ClassLiveScheduler.reconcile(context)
                                if (on) {
                                    if (deliveryState.status == UnionNotifications.DeliveryStatus.Allowed) {
                                        messenger.success("提醒已开启")
                                    } else {
                                        messenger.warning("提醒已开启，允许系统通知后才会送达")
                                    }
                                } else {
                                    // 用户可控：暂停是误触时可直接撤销，不用回到开关再点一次。
                                    messenger.show(
                                        text = "已暂停全部提醒",
                                        tone = PrismMessageTone.Info,
                                        actionLabel = "撤销",
                                        onAction = {
                                            set {
                                                changeReminder(
                                                    true,
                                                    jwNotices = remindJwNotice ?: true,
                                                    jwGrades = remindGradeUpdate ?: true,
                                                ) { settings.setRemindEnabled(true) }
                                            }
                                        },
                                    )
                                }
                            }
                        },
                    )
                }
            }

            PrismSection("课程与考试") {
                PrismGroupedList {
                    PrismToggleRow(
                        title = "上课提醒",
                        subtitle = "系统通知和课前横幅",
                        leading = { IconBadge(Icons.Outlined.Schedule) },
                        checked = remindClass ?: true,
                        enabled = remindEnabled == true,
                        inlineAction = {
                            PrismInlineActionReveal(visible = remindClass == true) {
                                PrismValueChip(
                                    text = "${classLead ?: 10} 分钟",
                                    enabled = remindEnabled == true,
                                    // 数值胶囊会独立聚焦：声明用途，读屏才知道改的是哪一项。
                                    purpose = "课前提醒时间",
                                    onClick = { classLeadSheet = true },
                                )
                            }
                        },
                        onCheckedChange = { on ->
                            set {
                                settings.setRemindClass(on)
                                ClassLiveScheduler.reconcile(context)
                            }
                            if (on) requestNotifications()
                        },
                    )
                    PrismToggleRow(
                        title = "上课常驻通知",
                        subtitle = "课前倒计时、已上课与课中进度常驻状态栏",
                        leading = { IconBadge(Icons.Outlined.Schedule) },
                        checked = remindClassLive ?: true,
                        enabled = remindEnabled == true && remindClass == true,
                        onCheckedChange = { on ->
                            set {
                                settings.setRemindClassLive(on)
                                ClassLiveScheduler.reconcile(context)
                            }
                            if (on) requestNotifications()
                        },
                    )
                    if (remindClassLive == true && !canExactAlarm) {
                        PrismRow(
                            title = "精确闹钟未授权",
                            subtitle = "未授权时常驻切换可能延迟几分钟",
                            leading = { IconBadge(Icons.Outlined.Schedule) },
                            trailing = {
                                PrismTextButton(
                                    onClick = {
                                        if (!ClassLiveScheduler.openExactAlarmSettings(context)) {
                                            messenger.warning("无法打开授权页。请在手机设置中找到本应用并允许闹钟和提醒。")
                                        }
                                    },
                                ) { Text("去授权") }
                            },
                        )
                    }
                    PrismToggleRow(
                        title = "考试提醒",
                        subtitle = "系统通知和今天待办",
                        leading = { IconBadge(Icons.Outlined.Grade) },
                        checked = remindExam ?: true,
                        enabled = remindEnabled == true,
                        onCheckedChange = { on ->
                            set { settings.setRemindExam(on) }
                            // 与上课提醒一致：开启即补系统通知权限，否则“系统通知”实际送达不了。
                            if (on) requestNotifications()
                        },
                    )
                    PrismToggleRow(
                        title = "学业进展",
                        subtitle = "仅今天待办",
                        leading = { IconBadge(Icons.Outlined.School) },
                        checked = remindAcademicProgress ?: true,
                        enabled = remindEnabled == true,
                        onCheckedChange = { on -> set { settings.setRemindAcademicProgress(on) } },
                    )
                    PrismToggleRow(
                        title = "评教待办",
                        subtitle = "仅今天待办",
                        leading = { IconBadge(Icons.Outlined.RateReview) },
                        checked = remindEvaluation ?: true,
                        enabled = remindEnabled == true,
                        onCheckedChange = { on -> set { settings.setRemindEvaluation(on) } },
                    )
                    PrismToggleRow(
                        title = "教务通知",
                        subtitle = "系统通知 · 新公告与调课",
                        leading = { IconBadge(Icons.Rounded.Campaign) },
                        checked = remindJwNotice ?: true,
                        enabled = remindEnabled == true,
                        onCheckedChange = { on ->
                            set {
                                settings.setRemindJwNotice(on)
                                if (on) {
                                    // 先清基线再入队：这一轮只把当前通知记为基线，不补发存量。
                                    clearJwChangeBaseline(
                                        ServiceLocator.entities,
                                        notices = true,
                                        grades = false,
                                    )
                                    JwChangeWorker.requestRun(context)
                                }
                            }
                            if (on) requestNotifications()
                        },
                    )
                    PrismToggleRow(
                        title = "成绩更新",
                        subtitle = "系统通知 · 新增或分数变化",
                        leading = { IconBadge(Icons.Rounded.Grade) },
                        checked = remindGradeUpdate ?: true,
                        enabled = remindEnabled == true,
                        onCheckedChange = { on ->
                            set {
                                settings.setRemindGradeUpdate(on)
                                if (on) {
                                    clearJwChangeBaseline(
                                        ServiceLocator.entities,
                                        notices = false,
                                        grades = true,
                                    )
                                    JwChangeWorker.requestRun(context)
                                }
                            }
                            if (on) requestNotifications()
                        },
                    )
                }
            }

            PrismSection("生活") {
                PrismGroupedList {
                    Column(Modifier.animateContentSize(motion.defaultSpatial())) {
                        PrismToggleRow(
                            title = "低电量提醒",
                            subtitle = "系统通知和今天待办",
                            leading = { IconBadge(Icons.Outlined.Bolt) },
                            checked = remindLowElectric ?: true,
                            enabled = remindEnabled == true,
                            onCheckedChange = { on -> set { settings.setRemindLowElectric(on) } },
                        )
                        if (remindLowElectric == true && lowThreshold != null) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = PrismSpace.RowHorizontal).padding(bottom = PrismSpace.Item),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PrismSegmented(
                                    options = listOf("按剩余度数", "按预计天数"),
                                    selectedIndex = if (lowByDays) 1 else 0,
                                    onSelect = { index ->
                                        set {
                                            settings.setLowElectricMode(if (index == 1) LowElectricMode.DAYS else LowElectricMode.KWH)
                                            ServiceLocator.todoRepository.notifySourcesChanged()
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    enabled = remindEnabled == true,
                                    groupLabel = "低电量提醒",
                                )
                                PrismValueChip(
                                    text = "$lowThreshold $lowUnit",
                                    enabled = remindEnabled == true,
                                    purpose = if (lowByDays) "预计可用天数阈值" else "低电量阈值",
                                    onClick = { thresholdSheet = true },
                                )
                            }
                        }
                    }
                    PrismToggleRow(
                        title = "洗浴排队",
                        subtitle = "系统通知和页内到号提示",
                        leading = { IconBadge(Icons.Outlined.Shower) },
                        checked = remindShowerQueue ?: true,
                        enabled = remindEnabled == true,
                        onCheckedChange = { on -> set { settings.setRemindShowerQueue(on) } },
                    )
                }
            }

            PrismSection("学习通") {
                PrismGroupedList {
                    PrismToggleRow(
                        title = "学习通作业",
                        subtitle = "系统通知和今天待办",
                        leading = { IconBadge(Icons.AutoMirrored.Outlined.Assignment) },
                        checked = remindXxt ?: true,
                        enabled = remindEnabled == true,
                        onCheckedChange = { on -> set { changeReminder(on) { settings.setRemindXxtHomework(on) } } },
                    )
                    PrismToggleRow(
                        title = "学习通通知",
                        subtitle = "系统通知 · 新未读消息",
                        leading = { IconBadge(Icons.Outlined.Notifications) },
                        checked = remindXxtNotice ?: true,
                        enabled = remindEnabled == true,
                        onCheckedChange = { on -> set { changeReminder(on) { settings.setRemindXxtNotice(on) } } },
                    )
                }
            }

            PrismTextButton(
                onClick = {
                    if (!restoring) {
                        restoring = true
                        launchUi {
                            try {
                                changeReminder(true, jwNotices = true, jwGrades = true) {
                                    settings.restoreReminderDefaults()
                                }
                                ClassLiveScheduler.reconcile(context)
                                messenger.success("已恢复默认提醒设置")
                            } finally {
                                restoring = false
                            }
                        }
                    }
                },
                enabled = !restoring,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("恢复默认提醒设置")
            }

            Text(
                "后台提醒可能延迟，重要事项需打开应用确认。",
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    PrismNumberWheelSheet(
        visible = classLeadSheet,
        title = "课前提醒时间",
        subtitle = "上课前多少分钟发出提醒（1–60 分钟）",
        unit = "分钟",
        range = 1..60,
        value = classLead ?: 10,
        onConfirm = { minutes ->
            classLeadSheet = false
            set("上课提醒已设为课前 $minutes 分钟") { settings.setRemindClassLead(minutes) }
        },
        onDismiss = { classLeadSheet = false },
    )

    if (lowThreshold != null) {
        PrismNumberWheelSheet(
            visible = thresholdSheet,
            title = if (lowByDays) "预计可用天数阈值" else "低电量阈值",
            subtitle = if (lowByDays) "按近 7 天用量预计，低于该天数时提醒" else "剩余电量低于该值时提醒（每天约 20:00 检查）",
            unit = lowUnit,
            range = if (lowByDays) LowElectricSettings.DaysRange else 1..60,
            value = lowThreshold,
            onConfirm = { value ->
                thresholdSheet = false
                set("低电量提醒已设为 $value $lowUnit") {
                    if (lowByDays) {
                        settings.setLowElectricDaysThreshold(value)
                        ServiceLocator.todoRepository.notifySourcesChanged()
                    } else {
                        settings.setLowElectricThreshold(value)
                    }
                }
            },
            onDismiss = { thresholdSheet = false },
        )
    }
}
