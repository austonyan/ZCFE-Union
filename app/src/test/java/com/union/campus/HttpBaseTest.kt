package com.union.campus

import com.union.campus.data.remote.HttpBase
import com.union.campus.data.remote.jw.UnionCookieJar
import com.union.campus.data.remote.noReplayClient
import com.union.campus.data.remote.xxt.XxtCookieJar
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

/**
 * 基础 client 派生回归：五个业务客户端改为 `HttpBase.derivedBuilder()` 后，
 * 必须真的共享连接池 / Dispatcher（而不是又各自 new 一份），
 * 同时各自的超时与 CookieJar 仍独立生效。
 */
class HttpBaseTest {

    @Test
    fun derivedClientsShareConnectionPoolAndDispatcher() {
        val jw = HttpBase.derivedBuilder().connectTimeout(20, TimeUnit.SECONDS).build()
        val xxt = HttpBase.derivedBuilder().connectTimeout(15, TimeUnit.SECONDS).build()
        val update = HttpBase.derivedBuilder().connectTimeout(8, TimeUnit.SECONDS).build()

        assertSame(HttpBase.client.connectionPool, jw.connectionPool)
        assertSame(HttpBase.client.connectionPool, xxt.connectionPool)
        assertSame(HttpBase.client.connectionPool, update.connectionPool)
        assertSame(HttpBase.client.dispatcher, jw.dispatcher)
        assertSame(HttpBase.client.dispatcher, xxt.dispatcher)
        assertSame(HttpBase.client.dispatcher, update.dispatcher)
    }

    @Test
    fun derivedClientsKeepTheirOwnTimeouts() {
        val jw = HttpBase.derivedBuilder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
        val update = HttpBase.derivedBuilder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()

        assertEquals(20_000, jw.connectTimeoutMillis)
        assertEquals(30_000, jw.readTimeoutMillis)
        assertEquals(8_000, update.connectTimeoutMillis)
        assertEquals(8_000, update.readTimeoutMillis)
        // 基础 client 的超时不被派生设置污染
        assertEquals(10_000, HttpBase.client.connectTimeoutMillis)
    }

    @Test
    fun noReplayClientSharesPoolAndKeepsTimeouts() {
        val jar = UnionCookieJar()
        val source = HttpBase.derivedClient(
            connectSec = 15,
            readSec = 25,
            writeSec = 15,
            cookieJar = jar,
        )
        val write = source.noReplayClient()

        assertFalse(write.retryOnConnectionFailure)
        assertSame(source.connectionPool, write.connectionPool)
        assertSame(source.dispatcher, write.dispatcher)
        assertEquals(source.connectTimeoutMillis, write.connectTimeoutMillis)
        assertEquals(source.readTimeoutMillis, write.readTimeoutMillis)
        assertEquals(source.writeTimeoutMillis, write.writeTimeoutMillis)
        assertSame(jar, write.cookieJar)
    }

    @Test
    fun baseClientStoresNoCookies() {
        assertSame(CookieJar.NO_COOKIES, HttpBase.client.cookieJar)
    }

    @Test
    fun jwAndXxtCookieJarsStayIsolated() {
        val jwJar = UnionCookieJar()
        val xxtJar = XxtCookieJar()
        val jw = HttpBase.derivedBuilder().cookieJar(jwJar).build()
        val xxt = HttpBase.derivedBuilder().cookieJar(xxtJar).build()

        assertSame(jwJar, jw.cookieJar)
        assertSame(xxtJar, xxt.cookieJar)

        xxtJar.saveFromResponse(
            "https://i.chaoxing.com/".toHttpUrl(),
            listOf(
                Cookie.Builder().name("_uid").value("xxt-session").domain("chaoxing.com").path("/").build(),
            ),
        )
        // 学习通的会话不会出现在教务 CookieJar 里，也不会被带进教务域名请求
        assertTrue(jwJar.loadForRequest("https://jw.zzife.edu.cn/".toHttpUrl()).isEmpty())
        assertEquals(emptyList<Cookie>(), jwJar.loadForRequest("https://i.chaoxing.com/".toHttpUrl()))
        assertTrue(jwJar.snapshot().isEmpty())
        // 学习通自己的 Cookie 仍然可用
        assertEquals(
            listOf("xxt-session"),
            xxtJar.loadForRequest("https://i.chaoxing.com/".toHttpUrl()).map { it.value },
        )
    }
}