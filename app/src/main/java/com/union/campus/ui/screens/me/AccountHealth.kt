package com.union.campus.ui.screens.me

import com.union.campus.core.AccountCheck
import com.union.campus.core.AccountCheckState
import com.union.campus.di.ServiceLocator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * 一次账号体检：四个平台并行探测，任一平台异常不影响其它平台。
 *
 * 结论由各仓库的 `checkAccount()` 给出：未绑定、登录失效与网络不可用分开返回，
 * 不再用「异常/未绑定」笼统覆盖。学习通与教务是两套独立凭证，分开探测，
 * 任一失效只影响自己的结论。
 */
internal suspend fun checkAllAccounts(): List<Pair<AccountPlatform, AccountCheck>> = coroutineScope {
    // 绑定判断会读取本地加密凭证，统一放到 IO，避免体检时卡住界面
    val jw = async(Dispatchers.IO) { safely { ServiceLocator.jwRepository.checkAccount() } }
    val xxt = async(Dispatchers.IO) { safely { ServiceLocator.xxtRepository.checkAccount() } }
    val shower = async(Dispatchers.IO) { safely { ServiceLocator.showerRepository.checkAccount() } }
    val electric = async(Dispatchers.IO) { safely { ServiceLocator.electricRepository.checkAccount() } }
    listOf(
        AccountPlatform.Jw to jw.await(),
        AccountPlatform.Xxt to xxt.await(),
        AccountPlatform.Shower to shower.await(),
        AccountPlatform.Electric to electric.await(),
    )
}

private suspend fun safely(block: suspend () -> AccountCheck): AccountCheck = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    AccountCheck(AccountCheckState.UNAVAILABLE)
}

/** 体检结论的展示文案（全档）；未绑定与登录失效不再共用同一句话，Unavailable 透传 [detail]。 */
internal val AccountCheck.displayText: String
    get() = if (identityVerified != null) detail ?: accountStatusText(toUiState(), detail, AccountStatusStyle.Full)
        else accountStatusText(toUiState(), detail, AccountStatusStyle.Full)
