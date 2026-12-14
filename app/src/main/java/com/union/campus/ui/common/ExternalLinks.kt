package com.union.campus.ui.common

import android.content.Intent
import android.content.Context
import androidx.core.net.toUri
import com.union.campus.UnionApplicationHolder
import com.union.campus.ui.prism.PrismMessenger

/** 外部跳转地址：充值小程序与教务找回密码。 */
object ExternalLinks {
    const val ShowerTopUp = "https://ur.alipay.com/_4nxyEZlWjjtkKJQIAIcpCk"
    const val ElectricTopUp = "https://ur.alipay.com/_7pzqnfDTdCJERAdDgLmAPP"
    const val RetrievePassword = "https://authserver.zzife.edu.cn/retrieve-password/retrievePassword/index.html"

    /** 应用内「帮助与常见问题」的反馈入口。 */
    const val Feedback = "https://github.com/austonyan/ZCFE-Union/issues"
}

/** Open a trusted link and return whether the system accepted the handoff. */
fun openExternalLink(
    url: String,
    context: Context? = UnionApplicationHolder.appContext,
    onFailure: () -> Unit = {},
): Boolean {
    if (context == null) {
        onFailure()
        return false
    }
    val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val opened = runCatching { context.startActivity(intent); true }.getOrDefault(false)
    if (!opened) onFailure()
    return opened
}

/**
 * 带全局轻提示的打开：失败时经 [messenger] 播报调用方给定的 [failureMessage]。
 * 各站失败文案不同，由调用方传入；返回值与 [openExternalLink] 一致。
 */
fun openExternalLinkOrError(
    url: String,
    messenger: PrismMessenger,
    failureMessage: String,
    context: Context? = UnionApplicationHolder.appContext,
): Boolean = openExternalLink(url, context) { messenger.error(failureMessage) }
