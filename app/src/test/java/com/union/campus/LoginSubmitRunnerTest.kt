package com.union.campus

import com.union.campus.core.AppError
import com.union.campus.ui.common.LoginSubmitOutcome
import com.union.campus.ui.common.runLoginSubmit
import com.union.campus.ui.prism.PrismMessageTone
import com.union.campus.ui.prism.PrismMessenger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * [runLoginSubmit] 三路结果：成功发消息/反馈、AppError 上屏并返回、其它异常走通用文案，
 * 以及取消放行。用真实 [PrismMessenger]（最终类不能造假替身）+ loading/错误回调记录次序。
 */
class LoginSubmitRunnerTest {

    /** 记录 loading/错误回调的次序，并在关键时刻快照 messenger 的可见状态。 */
    private class Recorder {
        val messenger = PrismMessenger()
        val events = mutableListOf<String>()
        var loading: Boolean? = null
        var error: String? = null
        var textAtLoadingOff: String? = null
        var toneAtErrorSet: PrismMessageTone? = null

        val setLoading: (Boolean) -> Unit = { value ->
            loading = value
            events += "loading=$value"
            if (!value) textAtLoadingOff = messenger.current?.text
        }
        val setError: (String) -> Unit = { value ->
            error = value.ifBlank { null }
            events += "error=${value.ifBlank { "null" }}"
            if (value.isNotBlank()) toneAtErrorSet = messenger.feedbackTone
        }
    }

    @Test
    fun successWithMessageSendsSuccessTextBeforeLoadingOff() = runBlocking {
        val r = Recorder()
        val outcome = runLoginSubmit(
            messenger = r.messenger,
            tag = "Test",
            genericError = { "通用失败" },
            successMessage = "已登录学习通",
            setLoading = r.setLoading,
            setError = r.setError,
        ) {
            r.events += "block"
        }

        assertEquals(LoginSubmitOutcome.Success, outcome)
        assertEquals("已登录学习通", r.messenger.current?.text)
        assertEquals(PrismMessageTone.Success, r.messenger.current?.tone)
        assertNull(r.messenger.feedbackTone)
        assertEquals(false, r.loading)
        assertNull(r.error)
        // 次序：loading=true → 清空旧错误 → block → loading=false，且放下时成功消息已发出。
        assertEquals(listOf("loading=true", "error=null", "block", "loading=false"), r.events)
        assertEquals("已登录学习通", r.textAtLoadingOff)
    }

    @Test
    fun successWithoutMessageUsesFeedbackOnly() = runBlocking {
        val r = Recorder()
        val outcome = runLoginSubmit(
            messenger = r.messenger,
            tag = "Test",
            genericError = { "通用失败" },
            setLoading = r.setLoading,
            setError = r.setError,
        ) {
            r.events += "block"
        }

        assertEquals(LoginSubmitOutcome.Success, outcome)
        assertNull(r.messenger.current)
        assertEquals(PrismMessageTone.Success, r.messenger.feedbackTone)
        assertEquals(false, r.loading)
        assertEquals(listOf("loading=true", "error=null", "block", "loading=false"), r.events)
    }

    @Test
    fun appErrorShowsUserMessageAfterErrorFeedback() = runBlocking {
        val r = Recorder()
        // Validation 的 debugDetail 为空，logDebugDetail 直接返回，不触碰 android.util.Log 的桩。
        val failure = AppError.Validation("请输入手机号")
        val outcome = runLoginSubmit(
            messenger = r.messenger,
            tag = "Test",
            genericError = { "通用失败" },
            setLoading = r.setLoading,
            setError = r.setError,
        ) {
            throw failure
        }

        assertTrue(outcome is LoginSubmitOutcome.AppFailed)
        assertSame(failure, (outcome as LoginSubmitOutcome.AppFailed).error)
        assertEquals("请输入手机号", r.error)
        // 错误反馈先于上屏：写入错误时 feedbackTone 已是 Error。
        assertEquals(PrismMessageTone.Error, r.toneAtErrorSet)
        assertEquals(PrismMessageTone.Error, r.messenger.feedbackTone)
        assertNull(r.messenger.current)
        assertEquals(false, r.loading)
        assertEquals("loading=false", r.events.last())
    }

    @Test
    fun genericExceptionUsesGenericErrorMessage() = runBlocking {
        val r = Recorder()
        val outcome = runLoginSubmit(
            messenger = r.messenger,
            tag = "Test",
            genericError = { e -> "登录失败：${e.message}" },
            setLoading = r.setLoading,
            setError = r.setError,
        ) {
            throw RuntimeException("boom")
        }

        assertEquals(LoginSubmitOutcome.GenericFailed, outcome)
        assertEquals("登录失败：boom", r.error)
        assertEquals(PrismMessageTone.Error, r.messenger.feedbackTone)
        assertEquals(false, r.loading)
        assertEquals("loading=false", r.events.last())
    }

    @Test
    fun cancellationPropagatesAfterLoadingOffWithoutError() {
        val r = Recorder()
        var propagated = false
        runBlocking {
            try {
                runLoginSubmit(
                    messenger = r.messenger,
                    tag = "Test",
                    genericError = { "通用失败" },
                    setLoading = r.setLoading,
                    setError = r.setError,
                ) {
                    throw CancellationException("cancelled")
                }
            } catch (e: CancellationException) {
                propagated = true
            }
        }

        assertTrue(propagated)
        assertEquals(listOf("loading=true", "error=null", "loading=false"), r.events)
        assertNull(r.error)
        assertNull(r.messenger.current)
        assertNull(r.messenger.feedbackTone)
    }
}
