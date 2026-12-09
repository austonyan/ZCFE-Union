package com.union.campus

import com.union.campus.core.AppError
import com.union.campus.core.toAppError
import com.union.campus.core.userFacingMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 容错原则：屏幕提示只展示用户能看懂的说法。
 * 原始异常文案（类名、HTTP 片段、堆栈首行）留在 debugDetail 里，不上屏。
 */
class AppErrorCopyTest {

    @Test
    fun unknownExceptionDoesNotShowRawMessage() {
        val raw = RuntimeException("java.net.UnknownHostException: xxt.chaoxing.com")
        assertEquals("操作失败，请稍后重试", raw.userFacingMessage())
        val mapped = raw.toAppError()
        assertTrue(mapped is AppError.Unknown)
        assertEquals("操作失败，请稍后重试", mapped.userMessage)
        // 原始文案仍保留在 debugDetail，便于排查但不直接展示。
        assertEquals("java.net.UnknownHostException: xxt.chaoxing.com", (mapped as AppError.Unknown).debugDetail)
    }

    @Test
    fun ioExceptionMapsToNetworkCopy() {
        val timeout = java.io.IOException("timeout after 10000ms")
        assertEquals(AppError.Network().userMessage, timeout.userFacingMessage())
        val mapped = timeout.toAppError()
        assertTrue(mapped is AppError.Network)
        assertEquals("timeout after 10000ms", (mapped as AppError.Network).debugDetail)
    }

    @Test
    fun appErrorKeepsItsOwnCopy() {
        val validation = AppError.Validation("请输入手机号")
        assertEquals("请输入手机号", validation.userFacingMessage())
        assertSame(validation, validation.toAppError())

        val expired = AppError.AuthExpired(AppError.Module.JW)
        assertEquals("教务登录已失效，请重新登录", expired.userFacingMessage())
    }

    /**
     * 带 debugDetail 的错误：屏幕文案仍然只有 userMessage，
     * 原始异常 / HTML 片段只留在 debugDetail（进日志），绝不拼进提示。
     */
    @Test
    fun debugDetailNeverLeaksIntoUserCopy() {
        val raw = "<html><body>java.lang.NullPointerException at JwClient.kt:42</body></html>"
        val errors = listOf(
            AppError.Network(raw),
            AppError.Upstream(raw),
            AppError.Unknown(raw),
            AppError.AuthExpired(AppError.Module.SHOWER, raw),
            AppError.BadCredentials(AppError.Module.XXT, raw),
        )
        errors.forEach { error ->
            val copy = error.userFacingMessage()
            assertEquals(error.userMessage, copy)
            assertFalse(copy, copy.contains("<"))
            assertFalse(copy, copy.contains("java."))
            assertFalse(copy, copy.contains("Exception"))
            assertEquals(raw, error.debugDetail)
        }
    }

    @Test
    fun upstreamKeepsDefaultCopyUnlessOverridden() {
        assertEquals("服务响应异常，稍后重试", AppError.Upstream().userMessage)
        assertEquals("服务响应异常，稍后重试", AppError.Upstream("原始响应片段").userMessage)
        assertEquals("原始响应片段", AppError.Upstream("原始响应片段").debugDetail)
        assertEquals(
            "学习通触发了验证码拦截，请稍后再同步",
            AppError.Upstream(userMessage = "学习通触发了验证码拦截，请稍后再同步").userMessage,
        )
    }

    @Test
    fun buildConfigMissingMessageIsVisibleNotHiddenInDebugDetail() {
        val reason = "应用缺少教务配置，课表与成绩无法加载。请向应用维护者反馈"
        val error = AppError.ConfigMissing(reason)
        // 这句话必须作为 userMessage 上屏；Upstream 会把原因藏进 debugDetail。
        assertEquals(reason, error.userFacingMessage())
        assertEquals(reason, error.userMessage)
        assertEquals(null, error.debugDetail)
    }

    /** 验证码错误不能借用「账号或密码不正确」，否则用户会去改本来正确的密码。 */
    @Test
    fun invalidCaptchaHasItsOwnActionableCopy() {
        val raw = "<div id=\"msg\">验证码错误</div>"
        val error = AppError.InvalidCaptcha(AppError.Module.JW, raw)
        assertEquals("教务图形验证码不正确，请重新输入", error.userFacingMessage())
        assertFalse(error.userMessage == AppError.BadCredentials(AppError.Module.JW).userMessage)
        // 服务端原文只留在 debugDetail（进日志），不上屏。
        assertEquals(raw, error.debugDetail)
        assertFalse(error.userFacingMessage().contains("<"))
    }
}