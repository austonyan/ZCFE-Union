package com.union.campus.ui.screens.me

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.union.campus.core.AccountCheck
import com.union.campus.core.AccountCheckState
import com.union.campus.data.remote.electric.hasConfirmedElectricRoom
import com.union.campus.data.store.CredentialStore
import com.union.campus.ui.prism.PrismLoadingIndicator
import com.union.campus.ui.prism.PrismMessageTone
import com.union.campus.ui.prism.PrismStatus
import com.union.campus.ui.prism.PrismTextRole
import com.union.campus.ui.prism.caption1Style
import com.union.campus.ui.prism.color
import com.union.campus.ui.prism.prismShape
import com.union.campus.ui.prism.prismTextMuted
import com.union.campus.ui.prism.rememberPrismMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * 账号体系里的四个平台。顺序即列表顺序：教务与学习通属学习，洗浴与电费属生活。
 * 标签是唯一主键：我的页、凭证中心、体检结果都用同一套说法，避免一处叫「教务」一处叫「教务系统」。
 */
internal enum class AccountPlatform(val label: String) {
    Jw("教务"),
    Xxt("学习通"),
    Shower("洗浴"),
    Electric("电费"),
    ;

    companion object {
        val All: List<AccountPlatform> = entries.toList()
    }
}

/**
 * 四个平台是否已绑定：全应用唯一的 bound 映射。
 *
 * 洗浴以 token 是否存在为准（不是手机号字段）：洗浴页的账号行也按同一 token 守卫
 * 决定是否展示，总之「有没有绑定」只认这一份事实。电费须有已确认房间才算绑定。
 * 平台顺序与 [AccountPlatform.All] 一致；图标仍留各调用点，不在这里决定。
 */
internal fun CredentialStore.Credentials.boundPlatforms(): Map<AccountPlatform, Boolean> = mapOf(
    AccountPlatform.Jw to jwStudentNo.isNotBlank(),
    AccountPlatform.Xxt to xxtAccount.isNotBlank(),
    AccountPlatform.Shower to showerToken.isNotBlank(),
    AccountPlatform.Electric to hasConfirmedElectricRoom(),
)

/** 体检结论的界面状态；Idle 表示还没检查过，只看「已保存 / 未绑定」。 */
internal enum class AccountCheckUi { Idle, Checking, Ok, Unbound, Expired, Unavailable }

internal fun AccountCheck.toUiState(): AccountCheckUi = when (state) {
    AccountCheckState.OK -> AccountCheckUi.Ok
    AccountCheckState.UNBOUND -> AccountCheckUi.Unbound
    AccountCheckState.EXPIRED -> AccountCheckUi.Expired
    AccountCheckState.UNAVAILABLE -> AccountCheckUi.Unavailable
}

/** 账号状态文案档位：[Short] 给徽标，[Full] 给结论行与体检提示。 */
internal enum class AccountStatusStyle { Short, Full }

/**
 * 账号状态文案唯一映射：徽标用短档，结论行/toast 用全档。
 *
 * 短文用于空间有限的徽标，长文用于结论行。没有体检详情时，两档都从这里取固定兜底，
 * 避免同一个状态在我的页、凭证中心和帮助页出现不同说法。
 * Unavailable 全档必须透传非空 [detail]，为空/空白时才兜底。
 */
internal fun accountStatusText(
    state: AccountCheckUi,
    detail: String?,
    style: AccountStatusStyle,
): String = when (state) {
    AccountCheckUi.Idle -> "已保存"
    AccountCheckUi.Checking -> if (style == AccountStatusStyle.Full) "正在检查" else "检查中"
    AccountCheckUi.Ok -> if (style == AccountStatusStyle.Full) "账号正常" else "正常"
    AccountCheckUi.Unbound -> "未绑定"
    AccountCheckUi.Expired -> if (style == AccountStatusStyle.Full) {
        "登录已失效，重新登录"
    } else {
        "登录已失效"
    }
    AccountCheckUi.Unavailable -> if (style == AccountStatusStyle.Full) {
        detail?.takeIf { it.isNotBlank() } ?: "暂时无法验证，请稍后重试"
    } else {
        "暂不可用"
    }
}

/**
 * 状态徽标文案：绑定状态与体检结论共用一个位置，同一时刻只表达一件事。
 *
 * 未绑定是本地事实，优先于任何体检结论：退出后即便还留着旧的「正常 / 登录已失效」，
 * 也只显示「未绑定」，不会用上一条体检结论误导用户。
 */
internal fun accountStatusLabel(bound: Boolean, state: AccountCheckUi): String =
    if (!bound) {
        "未绑定"
    } else {
        accountStatusText(state, detail = null, style = AccountStatusStyle.Short)
    }

/** 体检提示文案：默认只列失败项，全部正常时给一句结论。 */
internal fun accountCheckSummary(
    results: List<Pair<AccountPlatform, AccountCheck>>,
    onlyFailures: Boolean = true,
): String {
    val failed = results.filterNot { it.second.isOk }
    if (failed.isEmpty()) return "四个平台账号均正常"
    val lines = (if (onlyFailures) failed else results).map { (platform, check) ->
        "${platform.label}：${check.displayText}"
    }
    return lines.joinToString("；")
}

/** 体检结果转成的提示：一句话 + 语气，交给 PrismMessenger 展示。 */
internal data class AccountCheckToast(val text: String, val tone: PrismMessageTone)

/**
 * 把一次体检结果转成轻提示：四条结论固定为「全未绑定 / 有可处理失败 / 全正常 / 其余」，
 * 语气也随之固定。我的页与凭证中心共用同一条全未绑定提示文案。
 */
internal fun accountCheckToastMessage(
    results: List<Pair<AccountPlatform, AccountCheck>>,
): AccountCheckToast {
    val failures = results.filterNot { it.second.isOk }
    val actionable = failures.filter { it.second.state != AccountCheckState.UNBOUND }
    return when {
        results.all { it.second.state == AccountCheckState.UNBOUND } ->
            AccountCheckToast("还没有绑定平台账号，去凭证中心登录", PrismMessageTone.Info)
        actionable.isNotEmpty() ->
            AccountCheckToast(accountCheckSummary(actionable), PrismMessageTone.Warning)
        failures.isEmpty() ->
            AccountCheckToast("四个平台账号均正常", PrismMessageTone.Success)
        else ->
            AccountCheckToast("已保存的账号正常", PrismMessageTone.Success)
    }
}

/**
 * 四个平台的行内体检控制器。
 *
 * 结果写回 `states`，调用方直接把徽标绑到对应行上：不再弹一个把四条结论拼成一句的对话框，
 * 也不再为「我的」和「凭证中心」各写一份体检状态机。
 */
@Stable
internal class AccountHealthController {
    var checking by mutableStateOf(false)
        private set

    var states by mutableStateOf<Map<AccountPlatform, AccountCheckUi>>(emptyMap())
        private set

    /** 与 [states] 同批写入的失败原因，供结论行全档透传 detail；无结论时为空。 */
    var details by mutableStateOf<Map<AccountPlatform, String?>>(emptyMap())
        private set

    /**
     * 凭证修订号：登录 / 退出 / 补绑导致凭证变化时 +1。
     * 每次体检捕获起步修订号，写完结论前核对，凭证变过就丢弃这次旧结论，
     * 避免退出后旧请求把「正常」写回，覆盖「未绑定」。
     */
    private var revision = 0
    private var job: Job? = null

    fun stateOf(platform: AccountPlatform): AccountCheckUi =
        states[platform] ?: AccountCheckUi.Idle

    fun detailOf(platform: AccountPlatform): String? = details[platform]

    fun check(
        scope: CoroutineScope,
        onResult: (List<Pair<AccountPlatform, AccountCheck>>) -> Unit = {},
    ) {
        if (checking) return
        checking = true
        states = AccountPlatform.All.associateWith { AccountCheckUi.Checking }
        details = emptyMap()
        val startRevision = revision
        job = scope.launch {
            try {
                val results = checkAllAccounts()
                // 凭证在检查期间发生变化：废弃这次旧结论，结论区随退出同步失效。
                if (startRevision != revision) return@launch
                states = results.associate { (platform, check) -> platform to check.toUiState() }
                details = results.associate { (platform, check) -> platform to check.detail }
                onResult(results)
            } finally {
                // 凭证已变更时由 onCredentialsChanged 负责收尾，这里不覆盖它。
                if (startRevision == revision) checking = false
            }
        }
    }

    /** 凭证发生变化（登录 / 退出 / 补绑）：作废在途旧请求并清空结论。 */
    fun onCredentialsChanged() {
        revision++
        job?.cancel()
        job = null
        checking = false
        states = emptyMap()
        details = emptyMap()
    }
}

@Composable
internal fun rememberAccountHealth(): AccountHealthController = remember { AccountHealthController() }

/**
 * 账号状态徽标：先表达「有没有绑定」，体检后表达「还能不能用」。
 * 颜色只取语义色（成功 / 警告 / 错误），不新造一套色板。
 */
@Composable
internal fun AccountStatusPill(
    bound: Boolean,
    state: AccountCheckUi,
    modifier: Modifier = Modifier,
) {
    val container: Color
    val content: Color
    // 未绑定是本地事实：即便还留着旧的体检结论，也只显示中性「未绑定」，
    // 不用成功 / 警告 / 错误色暗示一个已经不存在的账号状态。
    if (!bound) {
        container = MaterialTheme.colorScheme.surfaceContainerHigh
        content = PrismTextRole.Secondary.color()
    } else when (state) {
        AccountCheckUi.Ok -> {
            container = PrismStatus.successContainer()
            content = PrismStatus.onSuccessContainer()
        }
        AccountCheckUi.Expired -> {
            container = MaterialTheme.colorScheme.errorContainer
            content = prismTextMuted(MaterialTheme.colorScheme.onErrorContainer)
        }
        AccountCheckUi.Unavailable -> {
            container = PrismStatus.warningContainer()
            content = PrismStatus.onWarningContainer()
        }
        else -> {
            container = MaterialTheme.colorScheme.secondaryContainer
            content = prismTextMuted(MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
    val motion = rememberPrismMotion()
    // 徽标在「已保存 / 检查中 / 正常 / 登录失效」之间切换：底色渐变 + 文案淡入，
    // 避免体检结果一次落四条时四个徽标同时"啪"地变色。
    val containerColor by animateColorAsState(container, motion.defaultEffects(), label = "account-pill-container")
    val contentColor by animateColorAsState(content, motion.defaultEffects(), label = "account-pill-content")
    Surface(
        modifier = modifier,
        shape = prismShape(Float.MAX_VALUE),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Crossfade(
            // 以文案为 key：绑定状态变化（已保存 ↔ 未绑定）也走同一次淡入。
            targetState = accountStatusLabel(bound, state),
            animationSpec = motion.fastEffects(),
            label = "account-pill-label",
        ) { label ->
            Row(
                Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state == AccountCheckUi.Checking) {
                    PrismLoadingIndicator(size = 12.dp, strokeWidth = 1.5.dp, color = content)
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    label,
                    style = caption1Style(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
