package com.union.campus.ui.screens.me

import com.union.campus.data.remote.electric.electricSetupDescription

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.BookOpen
import com.composables.icons.lucide.CircleAlert
import com.composables.icons.lucide.CircleCheck
import com.composables.icons.lucide.LogOut
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.School
import com.composables.icons.lucide.ShowerHead
import com.composables.icons.lucide.Zap
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.union.campus.R
import com.union.campus.core.maskedAccountOrNull
import com.union.campus.core.userFacingMessage
import com.union.campus.di.ServiceLocator
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.ScrollablePageColumn
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismDark
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismActionRow
import com.union.campus.ui.prism.PrismAlertDialog
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismIconSize
import com.union.campus.ui.prism.PrismLoadingIndicator
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.PrismStatus
import com.union.campus.ui.prism.PrismTextButton
import com.union.campus.ui.prism.bodyStyle
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.headlineStyle
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.work.ClassLiveScheduler
import com.union.campus.work.UnionNotifications

/**
 * 平台 Hero 卡的遮罩透明度：把 primaryContainer 以该 alpha 叠在平台底片上，压回容器色。
 *
 * 底片取「纯白 + 纯黑」两种极值像素为最坏情况（sRGB 通道 alpha 混合 out = pc·α + base·(1-α)），
 * 目标是让 onPrimaryContainer 在 9 套预设 × 亮暗共 18 套上对比度都 ≥4.5（实测 ≥4.6）。
 * 取各模式在此口径下能达标的最小 alpha（亮 0.88 / 暗 0.91，底图约剩 12% / 9% 可见）。
 * 凭证 Hero 有意不再叠 Mesh：0.16 的 mesh 会把卡面进一步拉离容器色，暗色 / 白底时会吃掉对比度
 * 余量（实测掉到 ~3.3–3.9），故这层装饰在凭证卡上去掉，只在这里用 scrim 守住文字对比度。
 * 数值由 CredentialHeroContrastTest 校准，改这里会同步被单测守住。
 */
internal const val CredentialHeroScrimAlphaLight = 0.88f
internal const val CredentialHeroScrimAlphaDark = 0.91f

// ---------------- 凭证中心 ----------------

/**
 * 记录上次在凭证中心看到的已绑定平台。
 *
 * 组件级 remember 在跳去登录页时会被导航销毁，只有进程级快照才能在补绑返回后
 * 对比出「刚刚绑定成功」。进程重启后为 null，首次进入只做初始化，不会误弹。
 */
private object CredentialBindWatch {
    var lastBound: Set<AccountPlatform>? = null
}

/**
 * 凭证中心：四个平台各自登录、重新登录或退出，互不影响。
 *
 * 体检入口与我的页共用同一份结论（[AccountHealthController]）：这里不再把四条结果
 * 拼成一句话弹窗，而是逐平台列出结论，失败原因就地展示。
 */
@Composable
fun CredentialsCenterScreen(
    onBack: () -> Unit,
    onLogoutAll: () -> Unit,
    onLoginAcademic: () -> Unit,
    onLoginShower: () -> Unit,
    onLoginElectric: () -> Unit,
    onLoginXxt: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val messenger = LocalPrismMessenger.current
    val context = LocalContext.current
    val motion = rememberPrismMotion()
    val scope = rememberCoroutineScope()
    val health = rememberAccountHealth()
    val (cred, refreshCred) = rememberCredentialSnapshot(ServiceLocator.credentials)
    var confirmLogout by remember { mutableStateOf(false) }
    var logoutTarget by remember { mutableStateOf<AccountPlatform?>(null) }
    // 凭证变化即作废旧体检结论；退出后徽标与结论区同步回到「未绑定」，不再留着「正常」。
    LaunchedEffect(cred) { health.onCredentialsChanged() }

    if (confirmLogout) {
        PrismAlertDialog(
            title = "确认退出全部账号",
            body = "退出四个平台并清除缓存与登录状态，此操作不可撤销。" +
                "不会停止洗浴或取消预约/排队；洗浴密码与当天上课提醒记录仍保留。" +
                "要连同设置一并清除，请用「隐私与安全 → 清除全部数据」。",
            confirmText = "确认退出全部账号",
            destructive = true,
            onConfirm = {
                confirmLogout = false
                launchUi {
                    ServiceLocator.jwRepository.logout()
                    ServiceLocator.xxtRepository.logout()
                    ServiceLocator.showerRepository.logout()
                    ServiceLocator.electricRepository.clearLocalAccount()
                    ServiceLocator.entities.removeAll()
                    // 教务课表缓存已清：常驻闹钟与通知一并取消，不留无源常驻。
                    ClassLiveScheduler.cancelEverything(context)
                    onLogoutAll()
                }
            },
            onDismiss = { confirmLogout = false },
        )
    }
    logoutTarget?.let { target ->
        val platformImpact = when (target) {
            AccountPlatform.Jw -> "清除教务登录状态及课表、成绩缓存。"
            AccountPlatform.Xxt -> "清除学习通登录状态及已同步的作业、通知。"
            AccountPlatform.Shower -> "清除洗浴登录状态与会话、预约记录；不会停止设备或取消预约/排队；洗浴密码仍保留。"
            AccountPlatform.Electric -> "清除本机电费账号、房间选择和用电缓存，保留完美校园的房间绑定。"
        }
        // 电费与「绑定/重新绑定」成对，单平台退出改称「解绑」；正文保留与房间级解绑的区分句。
        val isElectric = target == AccountPlatform.Electric
        PrismAlertDialog(
            title = if (isElectric) "确认解绑电费账号" else "确认退出${target.label}账号",
            body = if (isElectric) {
                "只解绑电费账号，此操作不可撤销，其他平台不受影响。$platformImpact"
            } else {
                "只退出${target.label}，此操作不可撤销，其他平台不受影响。$platformImpact"
            },
            confirmText = if (isElectric) "确认解绑电费账号" else "确认退出${target.label}账号",
            destructive = true,
            onConfirm = {
                logoutTarget = null
                launchUi {
                    try {
                        when (target) {
                            AccountPlatform.Jw -> {
                                ServiceLocator.jwRepository.logout()
                                // 退出教务后课表来源失效：常驻立即取消（重新绑定后由启动对账重排）。
                                ClassLiveScheduler.cancelEverything(context)
                            }
                            AccountPlatform.Xxt -> ServiceLocator.xxtRepository.logout()
                            AccountPlatform.Shower -> ServiceLocator.showerRepository.logout()
                            AccountPlatform.Electric -> ServiceLocator.electricRepository.clearLocalAccount()
                        }
                        refreshCred()
                        messenger.success(
                            if (isElectric) "已解绑电费账号" else "已退出${target.label}账号",
                        )
                    } catch (e: Exception) {
                        messenger.error(
                            if (isElectric) {
                                "解绑电费失败：${e.userFacingMessage()}"
                            } else {
                                "退出${target.label}失败：${e.userFacingMessage()}"
                            },
                        )
                    }
                }
            },
            onDismiss = { logoutTarget = null },
        )
    }

    val bound = cred.boundPlatforms()

    // 补绑/首次绑定成功后：如果提醒开着却还没拿到系统通知权限，自动申请一次。
    // 未走过引导（跳过绑定）的用户原本永远拿不到 Android 13+ 的通知授权，
    // 上课/作业提醒会一条都不发；这里补上。只在新绑定某个平台时触发，
    // 且全局只自动弹一次（被拒后不反复骚扰，提醒中心仍可手动开启）。
    val remindEnabled by ServiceLocator.settings.remindEnabled.collectAsState(initial = true)
    // 用进程级记录而不是 remember：从本页跳去登录页时，导航会销毁本页的普通
    // remember 状态，返回后重组成新实例。只有存在组件外的快照，才能在补绑返回时
    // 对比出「刚刚多绑定了一个平台」。
    val boundPlatforms = bound.filterValues { it }.keys
    LaunchedEffect(bound) {
        val prev = CredentialBindWatch.lastBound
        CredentialBindWatch.lastBound = boundPlatforms
        if (prev == null) return@LaunchedEffect
        val newlyBound = boundPlatforms.any { it !in prev }
        if (newlyBound && remindEnabled &&
            UnionNotifications.shouldRequestPostNotificationPermission(context)
        ) {
            // 文案说明为什么要通知：上课、作业提醒依赖系统通知。
            messenger.info("开启通知权限后，上课与作业提醒才能送达")
            UnionNotifications.requestPostNotificationPermissionOnce(context)
        }
    }

    UnionScreenScaffold(
        onBack = onBack,
        modifier = modifier,
    ) { padding ->
        ScrollablePageColumn(
            padding = padding,
        ) {
            Text(
                "四个平台独立登录，凭证仅本机加密保存。",
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            PlatformCard(
                platform = AccountPlatform.Jw,
                icon = Lucide.School,
                bound = bound.getValue(AccountPlatform.Jw),
                accountLine = maskedAccountOrNull(cred.jwStudentNo),
                purpose = "用于课表、成绩、考试与评教",
                state = health.stateOf(AccountPlatform.Jw),
                actionLabel = if (bound.getValue(AccountPlatform.Jw)) "重新登录" else "登录",
                onAction = onLoginAcademic,
                onLogout = { logoutTarget = AccountPlatform.Jw },
                modifier = Modifier.animateContentSize(motion.defaultSpatial()),
            )

            PlatformCard(
                platform = AccountPlatform.Xxt,
                icon = Lucide.BookOpen,
                bound = bound.getValue(AccountPlatform.Xxt),
                accountLine = maskedAccountOrNull(cred.xxtAccount),
                purpose = "用于同步课程作业与通知，只读不代提交",
                state = health.stateOf(AccountPlatform.Xxt),
                actionLabel = if (bound.getValue(AccountPlatform.Xxt)) "重新登录" else "登录",
                onAction = onLoginXxt,
                onLogout = { logoutTarget = AccountPlatform.Xxt },
                modifier = Modifier.animateContentSize(motion.defaultSpatial()),
            )

            PlatformCard(
                platform = AccountPlatform.Shower,
                icon = Lucide.ShowerHead,
                bound = bound.getValue(AccountPlatform.Shower),
                accountLine = maskedAccountOrNull(cred.showerMobile),
                purpose = "用于洗浴、排队与账单",
                state = health.stateOf(AccountPlatform.Shower),
                actionLabel = if (bound.getValue(AccountPlatform.Shower)) "重新登录" else "登录",
                onAction = onLoginShower,
                onLogout = { logoutTarget = AccountPlatform.Shower },
                modifier = Modifier.animateContentSize(motion.defaultSpatial()),
            )

            PlatformCard(
                platform = AccountPlatform.Electric,
                icon = Lucide.Zap,
                bound = bound.getValue(AccountPlatform.Electric),
                accountLine = cred.electricSetupDescription(),
                purpose = "用于查询本人宿舍余额与用量",
                state = health.stateOf(AccountPlatform.Electric),
                actionLabel = if (bound.getValue(AccountPlatform.Electric)) "重新绑定" else "绑定",
                onAction = onLoginElectric,
                onLogout = { logoutTarget = AccountPlatform.Electric },
                modifier = Modifier.animateContentSize(motion.defaultSpatial()),
            )

            PrismSection("账号体检") {
                PrismCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(motion.defaultSpatial()),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("检查全部账号", style = headlineStyle())
                        }
                        // 检查中 ↔ 可检查：按钮和转圈同一位置交叉淡入，避免行尾控件"闪一下"。
                        Crossfade(
                            targetState = health.checking,
                            animationSpec = motion.fastEffects(),
                            label = "credential-check-action",
                        ) { checking ->
                            if (checking) {
                                PrismLoadingIndicator(size = 20.dp)
                            } else {
                                PrismTextButton(onClick = {
                                    health.check(scope) { results ->
                                        val toast = accountCheckToastMessage(results)
                                        messenger.show(toast.text, toast.tone)
                                    }
                                }, enabled = !health.checking) {
                                    Icon(Lucide.RefreshCw, null)
                                    Text("检查", maxLines = 1)
                                }
                            }
                        }
                    }
                    // 结论区随体检展开/收起，四条结论不再突然插进卡片底部。
                    AnimatedVisibility(
                        visible = health.states.isNotEmpty(),
                        enter = fadeIn(motion.defaultEffects()),
                        exit = fadeOut(motion.fastEffects()),
                    ) {
                        Column {
                            Spacer(Modifier.height(4.dp))
                            AccountPlatform.All.forEach { platform ->
                                CheckResultRow(
                                    platform = platform,
                                    bound = bound.getValue(platform),
                                    state = health.stateOf(platform),
                                    detail = health.detailOf(platform),
                                )
                            }
                        }
                    }
                }
            }

            PrismTextButton(
                onClick = { confirmLogout = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Lucide.LogOut, null)
                Text("退出全部账号")
            }
        }
    }
}

/**
 * 一个平台的凭证卡：图片 Hero 底片 + 名称/脱敏账号 + 状态徽标 + 用途 + 操作。
 * 四个平台统一卡面（各自平台底片 + primaryContainer 主题色上色），用徽标表达状态，
 * 不再用四种容器色暗示优先级。
 *
 * [accountLine] 是 [maskedAccountOrNull] 的结果：四个平台共用同一套掩码，
 * 未绑定时为 null，账号行整行省略，绑定与否只由徽标表达。
 * [purpose] 统一写成「用于……」的一句话。
 *
 * 卡面比例：底片宽高比约 1.59~1.62；手机内容宽约 328dp，[heightIn] 至少 196dp 让卡片宽高比
 * ≈1.67，ContentScale.Crop 只裁极少上下边、不切断 logo；不锁死高度，2.0 倍字号下仍能自然长高。
 */
@Composable
private fun PlatformCard(
    platform: AccountPlatform,
    icon: ImageVector,
    bound: Boolean,
    accountLine: String?,
    purpose: String,
    state: AccountCheckUi,
    actionLabel: String,
    onAction: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = LocalPrismDark.current
    // 每个平台一张底片；按 platform 取，调用处无需重复传。
    val heroImage = painterResource(
        when (platform) {
            AccountPlatform.Jw -> R.drawable.hero_jw
            AccountPlatform.Xxt -> R.drawable.hero_xxt
            AccountPlatform.Shower -> R.drawable.hero_shower
            AccountPlatform.Electric -> R.drawable.hero_electric
        },
    )
    // 遮罩用 primaryContainer 副本：把底图压回容器色，保证 onPrimaryContainer 对比度；亮暗分别取值。
    val scrimAlpha = if (dark) CredentialHeroScrimAlphaDark else CredentialHeroScrimAlphaLight
    val scrim = MaterialTheme.colorScheme.primaryContainer.copy(alpha = scrimAlpha)
    val contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    // 有意不加 Mesh：0.16 的 mesh 会进一步拉离容器色，暗色 / 白底时吃掉文字对比度余量；
    // 凭证卡只用 scrim 保证 onPrimaryContainer 达标（见 CredentialHeroContrastTest）。

    PrismCard(
        // 绑定/解绑后账号行会增减，卡片高度变化由调用方统一走 animateContentSize，避免整卡跳一下。
        modifier = modifier.fillMaxWidth().heightIn(min = 196.dp),
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        corner = PrismShapeRole.Hero,
        contentPadding = PaddingValues(PrismSpace.CardHero),
        heroImage = heroImage,
        heroImageAlignment = Alignment.Center,
        heroImageScrim = scrim,
    ) {
        val headerFontScale = LocalDensity.current.fontScale
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // 复用体检结论行的判定口径：窄宽或大字号时徽标移到下一行。
            val stacked = maxWidth < 260.dp || headerFontScale >= 1.5f
            val labelText: @Composable () -> Unit = {
                Text(platform.label, style = headlineStyle(), color = contentColor)
                if (!accountLine.isNullOrBlank()) {
                    Text(
                        accountLine,
                        style = subheadlineStyle(),
                        color = contentColor,
                    )
                }
            }
            if (stacked) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(PrismSpace.Item),
                    ) {
                        IconBadge(
                            icon,
                            container = MaterialTheme.colorScheme.primary,
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                        Column(Modifier.weight(1f)) { labelText() }
                    }
                    AccountStatusPill(bound = bound, state = state)
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PrismSpace.Item),
                ) {
                    // 图标块与教务主卡一致：primary 实底 + onPrimary 图标（不用低 alpha 底）。
                    IconBadge(
                        icon,
                        container = MaterialTheme.colorScheme.primary,
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                    Column(Modifier.weight(1f)) { labelText() }
                    AccountStatusPill(bound = bound, state = state)
                }
            }
        }
        Spacer(Modifier.height(PrismSpace.Item))
        Text(purpose, style = footnoteStyle(), color = contentColor)
        Spacer(Modifier.height(PrismSpace.Item))
        PrismActionRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
            if (bound) {
                // 退出/解绑：error 在多数预设的 primaryContainer 上只有 2.1~4.98:1，不达标；
                // 改用完整 onPrimaryContainer（在卡面上 ≥4.5），保留 LogOut 图标的退出语义。
                PrismTextButton(onClick = onLogout) {
                    Icon(
                        Lucide.LogOut,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(PrismIconSize.Chevron),
                    )
                    Text(
                        if (platform == AccountPlatform.Electric) "解绑" else "退出",
                        color = contentColor,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            // 已绑定「重新登录/重新绑定」由 outlined（primary 文字 + outline 边框）改为 inverse tonal
            // filled：onPrimaryContainer 实底 + primaryContainer 文字。原配色 primary 仅 3.5~、outline
            // 仅 1.5~3.3:1 均不达标；反相配对由色板保证 ≥4.5。未绑定主按钮保持默认 primary/onPrimary。
            PrismButton(
                onClick = onAction,
                filled = true,
                containerColor = if (bound) MaterialTheme.colorScheme.onPrimaryContainer else null,
                contentColor = if (bound) MaterialTheme.colorScheme.primaryContainer else null,
            ) {
                Text(actionLabel, maxLines = 1)
            }
        }
    }
}

/**
 * 体检结论行：只在本页展示逐平台结论，正常/失效/不可用各自的图标与语义色。
 *
 * 平台名保留自然宽度，结论用剩余空间并换行，长结论文案不再把平台名挤没；
 * 窄屏或大字号下改为「平台在上、原因在下」，整行合并成一条朗读语义。
 */
@Composable
private fun CheckResultRow(
    platform: AccountPlatform,
    bound: Boolean,
    state: AccountCheckUi,
    detail: String?,
) {
    val motion = rememberPrismMotion()
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        val stacked = maxWidth < 240.dp || fontScale >= 1.5f
        // 结论从「检查中」落到正常/失效/不可用时淡入替换，不做硬切。
        val trailing: @Composable () -> Unit = {
            Crossfade(
                targetState = state,
                animationSpec = motion.fastEffects(),
                label = "check-result-state",
            ) { current ->
                CheckResultTrailing(current, bound, detail, showElectricDetail = platform == AccountPlatform.Electric)
            }
        }
        if (stacked) {
            Column(Modifier.semantics(mergeDescendants = true) {}) {
                Text(platform.label, style = bodyStyle())
                Spacer(Modifier.height(4.dp))
                trailing()
            }
        } else {
            Row(
                Modifier.semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(platform.label, style = bodyStyle())
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f)) { trailing() }
            }
        }
    }
}

@Composable
private fun CheckResultTrailing(state: AccountCheckUi, bound: Boolean, detail: String?, showElectricDetail: Boolean = false) {
    // 电费的“本机主体证据 / 接口可达 / 有无房间”是三个不同事实，不能压成“正常/未绑定”。
    if (showElectricDetail && state != AccountCheckUi.Checking && !detail.isNullOrBlank()) {
        Text(detail, style = footnoteStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    // 未绑定优先：退出后旧结论不再显示，避免「正常 / 登录已失效」误导。
    if (!bound) {
        Text(
            accountStatusText(AccountCheckUi.Unbound, detail = null, style = AccountStatusStyle.Full),
            style = footnoteStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val text = accountStatusText(state, detail, AccountStatusStyle.Full)
    when (state) {
        AccountCheckUi.Ok -> CheckResultIcon(Lucide.CircleCheck, PrismStatus.success(), text)
        AccountCheckUi.Expired -> CheckResultIcon(
            Lucide.CircleAlert,
            MaterialTheme.colorScheme.error,
            text,
        )
        AccountCheckUi.Unavailable -> CheckResultIcon(
            Lucide.CircleAlert,
            PrismStatus.warning(),
            text,
        )
        AccountCheckUi.Checking -> Row(verticalAlignment = Alignment.CenterVertically) {
            PrismLoadingIndicator(size = 12.dp)
            Spacer(Modifier.width(6.dp))
            Text("检查中", style = footnoteStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        else -> Text(text, style = footnoteStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CheckResultIcon(
    icon: ImageVector,
    tint: Color,
    text: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(PrismIconSize.Chevron),
        )
        Spacer(Modifier.width(6.dp))
        Text(text, style = footnoteStyle(), color = tint)
    }
}
