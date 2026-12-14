package com.union.campus.ui.screens.me

import com.union.campus.data.remote.electric.electricSetupDescription
import com.union.campus.data.remote.electric.hasConfirmedElectricRoom

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shower
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.union.campus.core.maskAccount
import com.union.campus.core.maskedAccountOrNull
import com.union.campus.data.store.CredentialStore
import com.union.campus.di.ServiceLocator
import com.union.campus.ui.common.pageWidth
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.LocalPrismMessenger
import com.union.campus.ui.prism.PrismAnimatedText
import com.union.campus.ui.prism.PrismCard
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismIconButton
import com.union.campus.ui.prism.PrismLoadingIndicator
import com.union.campus.ui.prism.PrismPageHeader
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.PrismShapeRole
import com.union.campus.ui.prism.PrismSpace
import com.union.campus.ui.prism.footnoteStyle
import com.union.campus.ui.prism.pageTitleStyle
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.subheadlineStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ---------------- 我的 ----------------

/**
 * 凭证快照：每次回到页面（ON_RESUME）重新读取，登录/退出后立即刷新。
 *
 * 读取含 Keystore 解密与 JSON 解析，全部放到 IO 调度器执行一次，结果通过
 * [produceState] 提供内存快照；组合主线程不再做同步磁盘/解密。刷新期间保留上一帧快照
 * （produceState 换 key 不清空旧值），恢复页面时不会闪一下「未绑定」。
 * 首帧取自 [CredentialStore.lastSnapshot]：它由 [CredentialStore.load] / save / clear
 * 一起维护，所以退出、清除数据、换账号之后不会残留已经失效的凭证。
 * 脱敏由 [maskedAccountOrNull] 等纯函数基于快照字段完成，不再为展示二次读取凭证。
 */
@Composable
internal fun rememberCredentialSnapshot(
    store: CredentialStore,
): Pair<CredentialStore.Credentials, () -> Unit> {
    val lifecycleOwner = LocalLifecycleOwner.current
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) revision++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val snapshot by produceState(
        initialValue = store.lastSnapshot() ?: CredentialStore.Credentials(),
        revision,
    ) {
        value = withContext(Dispatchers.IO) { store.load() }
    }
    return snapshot to { revision++ }
}

/**
 * 我的 = 账号。四个平台一行一个，行尾徽标承担「是否绑定」与「体检结论」；
 * 账号行只展示 [maskAccount] 统一的掩码（前 3 位 + 4 个星号 + 后 4 位），不再写用途说明。
 * 体检是这一组的行内动作，结果直接写回徽标，不再另起一张「账号检查」卡。
 * 提醒中心与设置是唯一的应用入口；帮助、关于、隐私统一放在设置里。
 */
@Composable
fun ProfileScreen(
    onOpenCredentials: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val messenger = LocalPrismMessenger.current
    val scope = rememberCoroutineScope()
    val health = rememberAccountHealth()
    val motion = rememberPrismMotion()

    val (cred, _) = rememberCredentialSnapshot(ServiceLocator.credentials)
    val bound = mapOf(
        AccountPlatform.Jw to cred.jwStudentNo.isNotBlank(),
        AccountPlatform.Xxt to cred.xxtAccount.isNotBlank(),
        AccountPlatform.Shower to cred.showerToken.isNotBlank(),
        AccountPlatform.Electric to cred.hasConfirmedElectricRoom(),
    )
    // 凭证变化（登录/退出/补绑后回到本页）即作废旧体检结论，避免徽标留着过期的「正常」。
    LaunchedEffect(cred) { health.onCredentialsChanged() }

    fun runCheck() {
        health.check(scope) { results ->
            val toast = accountCheckToastMessage(results)
            messenger.show(toast.text, toast.tone)
        }
    }

    Column(
        modifier
            .pageWidth()
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            // 例外登记（P03）：Tab 页顶 4dp 为全应用 Tab 页统一节奏，保留。
            .padding(
                start = PrismSpace.Page,
                end = PrismSpace.Page,
                top = 4.dp,
                bottom = PrismSpace.Bottom,
            ),
        verticalArrangement = Arrangement.spacedBy(PrismSpace.Item),
    ) {
        PrismPageHeader(
            // 与今天、生活同一套页头结构：大标题 + 一行稳定说明 + 右侧动作。
            subtitle = "管理平台账号与应用设置",
            actions = {
                PrismIconButton(
                    icon = Icons.Outlined.Settings,
                    contentDescription = "设置",
                    onClick = onOpenSettings,
                )
            },
        )
        PrismCard(
            modifier = Modifier.fillMaxWidth(),
            corner = PrismShapeRole.Hero,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(PrismSpace.CardHero),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // 品牌例外登记（P18/D6）：叶子形头像保留 RoundedCornerShape(24,24,8,24)，不走 prismShape。
                Surface(
                    shape = RoundedCornerShape(24.dp, 24.dp, 8.dp, 24.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Icon(Icons.Outlined.Person, null, Modifier.padding(16.dp).size(28.dp))
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("我的账号", style = pageTitleStyle())
                    Text(
                        listOfNotNull(
                            "郑州财经学院",
                            cred.jwStudentNo.takeIf { it.isNotBlank() }?.let { "学号 ${maskAccount(it)}" },
                        ).joinToString(" · "),
                        style = subheadlineStyle(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            // 绑定/退出会让计数变化：等宽数字 + 上滑淡入，宽度不抖。
            PrismAnimatedText(
                text = "已保存 ${bound.count { it.value }} / ${AccountPlatform.All.size} 个平台账号",
                style = footnoteStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        PrismSection("平台账号") {
            PrismGroupedList {
                PrismRow(
                    title = AccountPlatform.Jw.label,
                    subtitle = maskedAccountOrNull(cred.jwStudentNo),
                    leading = { IconBadge(Icons.Outlined.School) },
                    trailing = {
                        AccountStatusPill(
                            bound = bound.getValue(AccountPlatform.Jw),
                            state = health.stateOf(AccountPlatform.Jw),
                        )
                    },
                    subtitleMaxLines = Int.MAX_VALUE,
                    onClick = onOpenCredentials,
                )
                PrismRow(
                    title = AccountPlatform.Xxt.label,
                    subtitle = if (bound.getValue(AccountPlatform.Xxt)) {
                        maskedAccountOrNull(cred.xxtAccount)
                    } else {
                        null
                    },
                    leading = { IconBadge(Icons.AutoMirrored.Outlined.MenuBook) },
                    trailing = {
                        AccountStatusPill(
                            bound = bound.getValue(AccountPlatform.Xxt),
                            state = health.stateOf(AccountPlatform.Xxt),
                        )
                    },
                    subtitleMaxLines = Int.MAX_VALUE,
                    onClick = onOpenCredentials,
                )
                PrismRow(
                    title = AccountPlatform.Shower.label,
                    subtitle = if (bound.getValue(AccountPlatform.Shower)) {
                        maskedAccountOrNull(cred.showerMobile)
                    } else {
                        null
                    },
                    leading = { IconBadge(Icons.Outlined.Shower) },
                    trailing = {
                        AccountStatusPill(
                            bound = bound.getValue(AccountPlatform.Shower),
                            state = health.stateOf(AccountPlatform.Shower),
                        )
                    },
                    subtitleMaxLines = Int.MAX_VALUE,
                    onClick = onOpenCredentials,
                )
                PrismRow(
                    title = AccountPlatform.Electric.label,
                    subtitle = cred.electricSetupDescription(),
                    leading = { IconBadge(Icons.Outlined.Bolt) },
                    trailing = {
                        AccountStatusPill(
                            bound = bound.getValue(AccountPlatform.Electric),
                            state = health.stateOf(AccountPlatform.Electric),
                        )
                    },
                    subtitleMaxLines = Int.MAX_VALUE,
                    onClick = onOpenCredentials,
                )
                PrismRow(
                    title = "检查全部账号",
                    leading = { IconBadge(Icons.Outlined.Sync) },
                    trailing = {
                        Crossfade(
                            targetState = health.checking,
                            animationSpec = motion.fastEffects(),
                            label = "profile-check-indicator",
                        ) { checking ->
                            if (checking) {
                                PrismLoadingIndicator(size = 20.dp)
                            } else {
                                Spacer(Modifier.size(20.dp))
                            }
                        }
                    },
                    onClick = if (health.checking) null else ({ runCheck() }),
                )
            }
        }

        PrismSection("应用") {
            PrismGroupedList {
                PrismRow(
                    title = "提醒中心",
                    subtitle = "上课、考试、作业与低电量提醒",
                    leading = { IconBadge(Icons.Outlined.Notifications) },
                    onClick = onOpenReminders,
                )
                PrismRow(
                    title = "设置",
                    subtitle = "外观、课表、通知与隐私",
                    leading = { IconBadge(Icons.Outlined.Settings) },
                    onClick = onOpenSettings,
                )
            }
        }
    }
}
