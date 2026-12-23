package com.union.campus.data.remote

import com.union.campus.core.AppError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import kotlinx.coroutines.withContext
import okhttp3.CookieJar
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import okio.BufferedSink
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 进程级共享的 OkHttp 基础客户端。
 *
 * 五个业务客户端（教务 / 学习通 / 电费 / 洗浴 / 更新检查）原先各自 `OkHttpClient.Builder()`，
 * 于是各自持有一份连接池、一个 Dispatcher 线程池、一份 DNS 与缓存，
 * 既重复占用资源，也无法互相复用已经建立的 TLS 连接。
 *
 * 这里只建一个基础 client，各处用 [derivedClient]（即 `base.newBuilder()` 后套本模块超时）派生：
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

    /**
     * 派生客户端并套上本模块超时：[connectSec] / [readSec] 必填，
     * [writeSec] / [cookieJar] / [followRedirects] 不传则保持 OkHttp 默认
     * （如电费/洗浴原先就不设 writeTimeout，不在此统一补齐）。
     */
    fun derivedClient(
        connectSec: Int,
        readSec: Int,
        writeSec: Int? = null,
        cookieJar: CookieJar? = null,
        followRedirects: Boolean? = null,
    ): OkHttpClient {
        val builder = derivedBuilder()
            .connectTimeout(connectSec.toLong(), TimeUnit.SECONDS)
            .readTimeout(readSec.toLong(), TimeUnit.SECONDS)
        writeSec?.let { builder.writeTimeout(it.toLong(), TimeUnit.SECONDS) }
        cookieJar?.let { builder.cookieJar(it) }
        followRedirects?.let { builder.followRedirects(it) }
        return builder.build()
    }
}

/** 仅供只读查询。读完并关闭响应后再恢复调用方，读 body 期间也能取消。 */
internal suspend fun OkHttpClient.readCancellable(request: Request): String =
    suspendCancellableCoroutine { continuation ->
        val call = newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                continuation.resumeWith(Result.failure(AppError.Network(e.message)))
            }

            override fun onResponse(call: Call, response: Response) {
                val text = try {
                    response.use { it.body.string() }
                } catch (e: IOException) {
                    return onFailure(call, e)
                } catch (e: Exception) {
                    return continuation.resumeWith(Result.failure(e))
                }
                continuation.resumeWith(Result.success(text))
            }
        })
    }

/**
 * 从已建的读客户端派生「不重放连接失败」的客户端。
 *
 * 只改 `retryOnConnectionFailure(false)`；经 `newBuilder()` 派生，超时、CookieJar、
 * 连接池 / Dispatcher 与源客户端完全一致。写路径若还需禁止跟随重定向，
 * 调用方在派生结果上继续等价关两种 redirect。
 */
fun OkHttpClient.noReplayClient(): OkHttpClient = newBuilder().retryOnConnectionFailure(false).build()

/**
 * 把 [body] 包成一次性请求体：[isOneShot] 为真，[writeTo] 第二次写入抛 [IOException]，
 * 阻止 OkHttp 对 408/503/认证等 follow-up 重发同一写请求。
 * [contentType] / [contentLength] 直接委托、不守护。
 */
internal fun oneShotBody(body: RequestBody): RequestBody {
    val written = AtomicBoolean(false)
    return object : RequestBody() {
        override fun contentType() = body.contentType()
        override fun contentLength() = body.contentLength()
        override fun isOneShot() = true
        override fun writeTo(sink: BufferedSink) {
            if (!written.compareAndSet(false, true)) {
                throw IOException("one-shot body already written")
            }
            body.writeTo(sink)
        }
    }
}

/**
 * 在 IO 上执行请求并在用完后关闭响应：等价于 `newCall(request).execute().use(block)`，
 * 成功判定（HTTP 状态码、业务码等）仍由调用方在 [block] 里完成。
 *
 * 需要状态码、请求地址或重定向链等元数据、或读非文本响应体（如 bytes）时
 * 调用方传自己的 [block]；在其中抛出的 AppError 原样上抛、不被吞。
 * 只取响应体文本的站点走下面无泛型的 executeTextString，不占 executeText 的尾随 lambda 槽位。
 *
 * [networkError] 承接逐站既有的网络失败形态：默认把 IOException 转成
 * [AppError.Network]（原样保留其 message 作 debugDetail）；原先直接上抛 IOException 的
 * 站点传 `{ it }` 原样保留；学习通传带「学习通连接失败」兜底文案的版本。
 * CancellationException 不是 IOException，不会被转成网络错误。
 */
suspend fun <T> OkHttpClient.executeText(
    request: Request,
    networkError: (IOException) -> Throwable = { AppError.Network(it.message) },
    block: (Response) -> T,
): T = withContext(Dispatchers.IO) {
    try {
        newCall(request).execute().use(block)
    } catch (e: IOException) {
        throw networkError(e)
    }
}

/** 取响应体文本的无泛型入口：不传 [block] 的站点直接走这里，返回值定型 String、无推断歧义。 */
suspend fun OkHttpClient.executeTextString(
    request: Request,
    networkError: (IOException) -> Throwable = { AppError.Network(it.message) },
): String = executeText<String>(request, networkError) { it.body.string() }
