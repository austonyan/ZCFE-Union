package com.union.campus.ui.common

import android.content.Intent
import android.content.Context
import androidx.core.net.toUri
import com.union.campus.UnionApplicationHolder

/** 外部跳转地址：充值小程序与教务找回密码。 */
object ExternalLinks {
    const val ShowerTopUp = "https://ur.alipay.com/_4nxyEZlWjjtkKJQIAIcpCk"
    const val ElectricTopUp = "https://ur.alipay.com/_7pzqnfDTdCJERAdDgLmAPP"
    const val RetrievePassword = "https://authserver.zzife.edu.cn/retrieve-password/retrievePassword/index.html"

    /** 应用内「帮助与常见问题」的反馈入口。 */
    const val Feedback = "https://github.com/austonyan/ZCFE-Union/issues"

    /** 洗浴与电费充值共用的提示文案；支付密码只在支付宝内输入。 */
    const val TopUpTip = "将跳转支付宝官方小程序完成充值，本应用不处理支付密码。"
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
