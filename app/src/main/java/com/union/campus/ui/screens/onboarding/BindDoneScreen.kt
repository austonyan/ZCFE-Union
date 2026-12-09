package com.union.campus.ui.screens.onboarding

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shower
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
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
import com.union.campus.core.maskAccount
import com.union.campus.data.store.CredentialStore
import com.union.campus.di.ServiceLocator
import com.union.campus.ui.common.UnionScreenScaffold
import com.union.campus.ui.common.launchUi
import com.union.campus.ui.prism.IconBadge
import com.union.campus.ui.prism.PrismButton
import com.union.campus.ui.prism.PrismGroupedList
import com.union.campus.ui.prism.PrismProgressRail
import com.union.campus.ui.prism.PrismRow
import com.union.campus.ui.prism.PrismSection
import com.union.campus.ui.prism.PrismSpec
import com.union.campus.ui.prism.PrismToggleRow
import com.union.campus.ui.prism.pageTitleStyle
import com.union.campus.ui.prism.rememberPrismMotion
import com.union.campus.ui.prism.subheadlineStyle
import com.union.campus.work.UnionNotifications
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** 绑定完成：四套账号就绪状态 + 开启提醒 + 进入应用。 */
@Composable
fun BindDoneScreen(
    onEnter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = ServiceLocator.settings
    val credentials = ServiceLocator.credentials
    var remindOn by remember { mutableStateOf(true) }
    var shown by remember { mutableStateOf(false) }
    // 凭证含 Keystore 解密与 JSON 解析，统一放到 IO 读一次；组合主线程不再同步读盘。
    // 首帧用最近一次的凭证快照，避免读到真实账号前先闪一句「0 个平台账号」。
    var cred by remember { mutableStateOf(credentials.lastSnapshot() ?: CredentialStore.Credentials()) }

    LaunchedEffect(Unit) {
        remindOn = settings.remindEnabled.first()
        cred = withContext(Dispatchers.IO) { credentials.load() }
        shown = true
    }

    val motion = rememberPrismMotion()
    val checkScale by animateFloatAsState(
        targetValue = if (shown) 1f else 0.92f,
        animationSpec = motion.spec(PrismSpec.entranceBouncy),
        label = "bind-done-check",
    )
    val checkCorner by animateDpAsState(
        targetValue = if (shown) 24.dp else 40.dp,
        animationSpec = motion.springSmooth(),
        label = "bind-done-shape",
    )

    val context = LocalContext.current

    fun enter() {
        launchUi {
            settings.setOnboardingDone()
            settings.setBoundDone(true)
            onEnter()
        }
    }

    // 权限结果不需要回调：进入应用后，「提醒中心」与系统设置都能看到真实状态。
    fun needsNotificationPermission(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !UnionNotifications.canPost(context)

    val jwBound = cred.jwStudentNo.isNotBlank()
    val xxtBound = cred.xxtAccount.isNotBlank()
    val showerBound = cred.showerToken.isNotBlank()
    val electricBound = cred.electricAccount.isNotBlank()
    val boundCount = listOf(jwBound, xxtBound, showerBound, electricBound).count { it }

    UnionScreenScaffold(
        title = "账号设置",
        modifier = modifier,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PrismProgressRail(
                step = 5,
                total = 5,
                labels = listOf("欢迎", "教务", "学习通", "洗浴", "电费"),
            )
            Surface(
                shape = RoundedCornerShape(checkCorner, checkCorner, 8.dp, checkCorner),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .graphicsLayer {
                        scaleX = checkScale
                        scaleY = checkScale
                    },
            ) {
                Icon(Icons.Rounded.CheckCircle, null, Modifier.padding(20.dp).size(40.dp))
            }
            Text("设置完成", style = pageTitleStyle())
            Text(
                if (boundCount == 4) "四个平台账号已保存。" else "已保存 $boundCount 个平台账号，其余可在凭证中心补绑。",
                style = subheadlineStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            PrismSection(title = "账号状态") {
                PrismGroupedList {
                    StatusRow(
                        title = "教务",
                        subtitle = if (jwBound) "学号 ${maskAccount(cred.jwStudentNo)}" else "在凭证中心登录",
                        ok = jwBound, icon = Icons.Rounded.School,
                    )
                    StatusRow(
                        title = "学习通",
                        subtitle = if (xxtBound) "账号 ${maskAccount(cred.xxtAccount)}" else "在学习通作业页登录",
                        ok = xxtBound, icon = Icons.AutoMirrored.Rounded.Assignment,
                    )
                    StatusRow(
                        title = "洗浴",
                        subtitle = if (showerBound) "手机 ${maskAccount(cred.showerMobile)}" else "可在凭证中心补绑",
                        ok = showerBound, icon = Icons.Rounded.Shower,
                    )
                    StatusRow(
                        title = "电费",
                        subtitle = if (electricBound) "学号 ${maskAccount(cred.electricAccount)}" else "可在凭证中心补绑",
                        ok = electricBound, icon = Icons.Rounded.Bolt,
                    )
                }
            }

            PrismSection(title = "提醒") {
                PrismGroupedList {
                    PrismToggleRow(
                        title = "开启提醒",
                        subtitle = "上课、考试、作业与低电量",
                        checked = remindOn,
                        onCheckedChange = { on ->
                            remindOn = on
                            launchUi { settings.setRemindEnabled(on) }
                            if (on && needsNotificationPermission()) {
                                UnionNotifications.requestPostNotificationPermissionOnce(context)
                            }
                        },
                        leading = { Icon(Icons.Rounded.Notifications, null) },
                    )
                }
            }

            PrismButton(
                onClick = {
                    if (remindOn && needsNotificationPermission()) {
                        // 先叫出系统授权框，再进入应用；拒绝也不拦进入。
                        UnionNotifications.requestPostNotificationPermissionOnce(context)
                    }
                    enter()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("进入应用")
                Spacer(Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, null)
            }

            Spacer(Modifier.height(16.dp))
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
            Text(if (ok) "已保存" else "未绑定", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        },
    )
}
