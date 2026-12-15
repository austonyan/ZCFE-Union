package com.union.campus.ui.common

import com.union.campus.core.AppError
import com.union.campus.core.TimeText
import com.union.campus.core.UiErrorBus
import com.union.campus.core.logDebugDetail
import com.union.campus.core.toAppError
import com.union.campus.core.userFacingMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** 主线程协程助手（屏幕一次性动作）。 */
val UiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

fun launchUi(block: suspend () -> Unit): Job = UiScope.launch {
    try {
        block()
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        // 屏幕内自行 catch 的不会走到这里；未兜住的异常记录日志后交给全局错误出口，
        // 由 UnionApp 显示 error snackbar，避免用户看到「点了没反应」。
        e.logDebugDetail("launchUi")
        android.util.Log.e("launchUi", "界面操作未捕获异常：${e.userFacingMessage()}", e)
        UiErrorBus.emit(e.userFacingMessage())
    }
}

/** 屏幕级 UI 状态：Loading / Ready(带更新时间) / Empty / Failed。 */
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>

    /**
     * 已就绪内容。[failedMessage] 非空表示“刷新失败但保留了上次成功快照”，
     * 此时仍展示 [data]，由页面在内容上方叠加失败横幅，而不是整页替换为 Failed。
     * [failedAuth] 记录那次失败是不是登录失效：会话过期后 `isBound()` 仍为真，
     * 横幅要据此给出「登录」而不是注定失败的「重试」。
     */
    data class Ready<T>(
        val data: T,
        val updatedAt: Long = 0L,
        val failedMessage: String? = null,
        val failedAuth: Boolean = false,
    ) : UiState<T>

    data class Empty(val hint: String = "") : UiState<Nothing>
    data class Failed(val message: String, val isAuth: Boolean = false) : UiState<Nothing>
}

fun <T> UiState<T>.dataOrNull(): T? = (this as? UiState.Ready<T>)?.data

/** 列表型请求 → UiState；空列表 = 正常空态。 */
suspend fun <T> runListUi(block: suspend () -> List<T>): UiState<List<T>> = try {
    val result = block()
    if (result.isEmpty()) UiState.Empty() else UiState.Ready(result)
} catch (e: AppError.AuthExpired) {
    UiState.Failed(e.userMessage, isAuth = true)
} catch (e: AppError) {
    UiState.Failed(e.userMessage)
} catch (e: Exception) {
    UiState.Failed(e.toAppError().userMessage)
}

/**
 * 页面加载失败 → 提示：鉴权失效与普通 [AppError] 用既定说法（不加前缀），
 * 其它异常加 [genericPrefix] 并只给可读原因，不把类名/堆栈甩给用户。
 */
fun Throwable.toPageFailure(genericPrefix: String): UiFailure = when (this) {
    is AppError.AuthExpired -> UiFailure(userMessage, isAuth = true)
    is AppError -> UiFailure(userMessage)
    else -> UiFailure("$genericPrefix：${userFacingMessage()}")
}

/**
 * 页面加载统一落点：成功即 Ready(数据, 更新时间)；失败按「已有快照 → 磁盘缓存 → 整页失败」回退。
 *
 * 快照/缓存命中仍返回新的 Ready 实例并带上失败横幅信息（failedMessage/failedAuth），
 * 页面据此保留内容只叠横幅；[toastOnSnapshot] 非空时在回退命中时额外回调一次
 * （调用方在「瞬时提示」与「持久横幅」间二选一使用，不要双写）。
 * [block] 与 [loadCache] 的 CancellationException 原样上抛，不进失败映射。
 */
suspend fun <T> runPageLoad(
    genericPrefix: String,
    snapshot: Pair<T, Long>? = null,
    loadCache: (suspend () -> Pair<T, Long>?)? = null,
    toastOnSnapshot: ((UiFailure) -> Unit)? = null,
    block: suspend () -> Pair<T, Long>,
): UiState<T> = try {
    val (data, updatedAt) = block()
    UiState.Ready(data, updatedAt)
} catch (e: kotlinx.coroutines.CancellationException) {
    throw e
} catch (e: Exception) {
    val failure = e.toPageFailure(genericPrefix)
    val fallback = snapshot ?: loadCache?.invoke()
    if (fallback != null) {
        toastOnSnapshot?.invoke(failure)
        UiState.Ready(
            fallback.first,
            fallback.second,
            failedMessage = failure.message,
            failedAuth = failure.isAuth,
        )
    } else {
        UiState.Failed(failure.message, isAuth = failure.isAuth)
    }
}

/** 时间戳 → "14:30 更新"（时间格式统一走 [TimeText]）。 */
fun formatUpdatedAt(ms: Long): String = if (ms <= 0) "" else "${TimeText.time(ms)} 更新"
