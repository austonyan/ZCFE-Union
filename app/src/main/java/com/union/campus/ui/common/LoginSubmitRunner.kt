package com.union.campus.ui.common

import com.union.campus.core.AppError
import com.union.campus.core.logDebugDetail
import com.union.campus.ui.prism.PrismMessageTone
import com.union.campus.ui.prism.PrismMessenger
import kotlinx.coroutines.CancellationException

/** 登录提交的结果：调用方据此承接导航、验证码刷新等各自的善后，不由运行器代做。 */
sealed interface LoginSubmitOutcome {
    data object Success : LoginSubmitOutcome

    /** 服务端/业务错误已按 [AppError.userMessage] 上屏；原始细节已按调用方传入的 tag 进日志。 */
    data class AppFailed(val error: AppError) : LoginSubmitOutcome

    /** 非 [AppError] 的异常，已按调用方的 genericError 上屏。 */
    data object GenericFailed : LoginSubmitOutcome
}

/**
 * 登录类提交的统一外壳：置位 loading、清空旧错误、执行 [block]、按结果发消息/反馈，
 * 最后必定放下 loading。[CancellationException] 原样放行（沿途只放下 loading）。
 *
 * [setError] 收到的空字符串表示清空；[successMessage] 非空时发文本成功消息，为空时只发 Success 反馈。
 * 验证码一类的善后不要塞进这里：等本函数返回（loading 已放下）后由调用方按 [LoginSubmitOutcome] 承接。
 */
suspend fun runLoginSubmit(
    messenger: PrismMessenger,
    tag: String,
    genericError: (Throwable) -> String,
    successMessage: String? = null,
    setLoading: (Boolean) -> Unit,
    setError: (String) -> Unit,
    block: suspend () -> Unit,
): LoginSubmitOutcome {
    setLoading(true)
    setError("")
    try {
        block()
        if (!successMessage.isNullOrEmpty()) {
            messenger.success(successMessage)
        } else {
            messenger.feedback(PrismMessageTone.Success)
        }
        return LoginSubmitOutcome.Success
    } catch (e: CancellationException) {
        throw e
    } catch (e: AppError) {
        messenger.feedback(PrismMessageTone.Error)
        // 原始异常细节只进日志；上屏只展示可读原因，不拼 debugDetail。
        e.logDebugDetail(tag)
        setError(e.userMessage)
        return LoginSubmitOutcome.AppFailed(e)
    } catch (e: Exception) {
        messenger.feedback(PrismMessageTone.Error)
        setError(genericError(e))
        return LoginSubmitOutcome.GenericFailed
    } finally {
        setLoading(false)
    }
}
