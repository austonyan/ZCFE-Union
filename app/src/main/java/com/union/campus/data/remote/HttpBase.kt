package com.union.campus.data.remote

import okhttp3.OkHttpClient

/**
 * 进程级共享的 OkHttp 基础客户端。
 *
 * 五个业务客户端（教务 / 学习通 / 电费 / 洗浴 / 更新检查）原先各自 `OkHttpClient.Builder()`，
 * 于是各自持有一份连接池、一个 Dispatcher 线程池、一份 DNS 与缓存，
 * 既重复占用资源，也无法互相复用已经建立的 TLS 连接。
 *
 * 这里只建一个基础 client，各处用 [derivedBuilder]（即 `base.newBuilder()`）派生：
 * OkHttp 的 `newBuilder()` 会与基础 client **共享** ConnectionPool / Dispatcher / Dns /
 * Authenticator / 缓存等，只有超时、CookieJar、followRedirects 这些显式改动才生效，
 * 因此各模块原有的超时与 cookie 行为保持不变。
 *
 * CookieJar 一律在派生处设置，基础 client 保持 OkHttp 默认（不存 cookie）。
 * 教务 `UnionCookieJar` 与学习通 `XxtCookieJar` 是两份互不相通的内存存储；
 * 共用连接池不会串 cookie —— cookie 是 client 在 HTTP 层自己读写的，
 * 与底层 socket 是否复用无关（连接也按 host/证书区分，不会跨站复用）。
 */
object HttpBase {

    /**
     * 基础 client：只作为原型，不直接发请求（各模块派生时都会覆盖自己的超时）。
     * 保持 OkHttp 默认值，避免派生后在未显式设置的字段上引入行为变化。
     */
    val client: OkHttpClient = OkHttpClient.Builder().build()

    /** 派生一个与 [client] 共享连接池 / 线程池的 builder。 */
    fun derivedBuilder(): OkHttpClient.Builder = client.newBuilder()
}