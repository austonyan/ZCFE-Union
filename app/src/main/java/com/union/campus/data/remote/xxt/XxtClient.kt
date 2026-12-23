package com.union.campus.data.remote.xxt

import com.union.campus.core.AppError
import com.union.campus.core.AppJson
import com.union.campus.core.boolOrNull
import com.union.campus.core.crypto.XxtCrypto
import com.union.campus.core.text
import com.union.campus.core.textOrNull
import com.union.campus.data.remote.HttpBase
import com.union.campus.data.remote.executeText
import com.union.campus.data.remote.formBody
import com.union.campus.data.remote.noReplayClient
import com.union.campus.data.remote.oneShotBody
import com.union.campus.data.repo.XxtParse
import com.union.campus.domain.XxtCourse
import com.union.campus.domain.XxtNotice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * 学习通会话 Cookie：只服务 *.chaoxing.com，整段导出便于加密持久化。
 *
 * 会话代次（generation）：退登/切号会调用 [clear] / [restore] 递增代次。每个请求通过
 * [withGeneration] 标记自己开始时所属的代次；若请求进行中发生了退登/切号（代次已不同），
 * 迟到的响应在 [saveFromResponse] 里会被直接丢弃，避免旧账号 Cookie 在退登后又被塞回内存 Jar。
 */
class XxtCookieJar : CookieJar {
    private val store = LinkedHashMap<String, Cookie>()
    private val lock = Any()

    @Volatile
    private var generation = 0L

    /** 请求执行线程上标记的会话代次；null 表示不参与代次校验（无并发风险的直接调用）。 */
    private val requestGeneration = ThreadLocal<Long>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val requestGen = requestGeneration.get()
        synchronized(lock) {
            if (requestGen != null && requestGen != generation) return
            cookies.forEach { store[it.name] = it }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> = synchronized(lock) { store.values.toList() }

    fun export(): String = synchronized(lock) {
        store.values.joinToString("; ") { "${it.name}=${it.value}" }
    }

    fun restore(header: String) {
        synchronized(lock) {
            generation++
            store.clear()
            header.split(';').map { it.trim() }.filter { it.contains('=') }.forEach { pair ->
                val name = pair.substringBefore('=').trim()
                val value = pair.substringAfter('=').trim()
                if (name.isEmpty()) return@forEach
                store[name] = Cookie.Builder()
                    .name(name)
                    .value(value)
                    .domain("chaoxing.com")
                    .path("/")
                    .build()
            }
        }
    }

    fun clear() {
        synchronized(lock) {
            generation++
            store.clear()
        }
    }

    fun isEmpty(): Boolean = synchronized(lock) { store.isEmpty() }

    fun currentGeneration(): Long = generation

    /**
     * 在请求执行线程上标记本请求所属的会话代次，直到 [block] 返回。
     * OkHttp 在同一次同步执行内回调 [saveFromResponse]，因此中途退登/切号递增代次后，
     * 本次响应写回的 Cookie 会被判定为旧代次而丢弃。
     */
    fun <T> withGeneration(block: () -> T): T {
        val previous = requestGeneration.get()
        requestGeneration.set(generation)
        try {
            return block()
        } finally {
            if (previous == null) requestGeneration.remove() else requestGeneration.set(previous)
        }
    }
}

/**
 * 学习通只读客户端。
 *
 * 协议来自 xxt-assistant 的实测结论：
 * - 登录 POST passport2.chaoxing.com/fanyalogin，uname/password 走 AES-128-CBC；
 * - 作业列表必须带课程中间页的 workEnc 签名与 t / stuenc 伴随参数；
 * - 截止时间只存在于详情页“作答时间: MM-DD HH:mm 至 MM-DD HH:mm”。
 *
 * 只做查询，不做任何提交/答题/刷课请求；请求之间强制限速。
 */
/** 学习通各接口地址；默认是线上地址，单元测试可指向本地 mock 服务验证整条链路。 */
data class XxtEndpoints(
    val login: String = "https://passport2.chaoxing.com/fanyalogin",
    val base: String = "https://i.chaoxing.com/base",
    val courseList: String = "https://mooc2-ans.chaoxing.com/mooc2-ans/visit/courselistdata",
    val courseMiddle: String = "https://mooc1.chaoxing.com/visit/stucoursemiddle",
    val workList: String = "https://mooc1.chaoxing.com/mooc2/work/list",
    val notices: String = "https://notice.chaoxing.com/pc/notice/getNoticeList",
    val noticeReferer: String = "https://notice.chaoxing.com/pc/notice/myNotice",
)

class XxtClient(
    val cookieJar: XxtCookieJar = XxtCookieJar(),
    private val endpoints: XxtEndpoints = XxtEndpoints(),
) {

    private val json = AppJson.instance

    // 仓库 syncLock 串行访问会话、签名和节流状态；单调时钟避免系统校时拉长等待。
    private var lastRequestAt: Long? = null

    /** 课程页签名与 cookie 绑定，缓存到本次会话结束。 */
    private val signatureCache = mutableMapOf<String, CachedSignatures>()

    data class Signatures(
        val enc: String,
        val openc: String,
        val workEnc: String,
    )

    internal data class CachedSignatures(val at: Long, val value: Signatures)

    /**
     * 与其它客户端共用连接池 / 线程池，只保留本模块超时。
     * cookieJar 必须显式传入：学习通会话只存在本实例的 [XxtCookieJar] 里，
     * 与教务的 UnionCookieJar 完全独立，共用连接池不会串 cookie。
     */
    private val http = HttpBase.derivedClient(
        connectSec = 15,
        readSec = 25,
        writeSec = 15,
        cookieJar = cookieJar,
        followRedirects = true,
    ).newBuilder()
        // 每次请求开始时打上会话代次标记，退登/切号后迟到的响应不会把旧 Cookie 写回 Jar。
        .addInterceptor { chain -> cookieJar.withGeneration { chain.proceed(chain.request()) } }
        .build()

    /** 登录写客户端：只关连接失败重试，followRedirects 保持读客户端的 true。 */
    internal val writeHttp: OkHttpClient = http.noReplayClient()

    companion object {
        private const val UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/124.0.0.0 Mobile Safari/537.36"
        private const val NO_PERMISSION_MARKER = "没有此页面访问权限"
        private val SIGNATURE_TTL_MS = TimeUnit.HOURS.toMillis(6)
    }

    // ---------------------------------------------------------------- 请求基础设施

    private suspend fun throttle() {
        lastRequestAt?.let { delay(600L - TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - it)) }
        lastRequestAt = System.nanoTime()
    }

    /**
     * 整段业务块切到 IO 上完成后才回调用方线程（拼装、解析等非网络段落）。
     *
     * 之前只有 execute() 在 IO 里，`ResponseBody.string()` 会回到调用方线程：
     * 从主线程（rememberCoroutineScope 启动的同步）读 body 时会抛
     * NetworkOnMainThreadException，整轮同步被误报成「同步失败」。
     * 现在响应体的读取由 executeText 在 IO 内完成，这里保留是为了让块内其余
     * 同步工作（解析、拼装）也留在 IO，而不是只护住请求执行这一段。
     */
    private suspend fun <T> io(block: suspend () -> T): T = withContext(Dispatchers.IO) { block() }

    /** 学习通的网络失败口径：保留 IOException 的 message，缺失时给本站兜底文案。 */
    private val xxtNetworkError: (IOException) -> Throwable =
        { AppError.Network(it.message ?: "学习通连接失败") }

    private suspend fun <T> get(
        url: String,
        referer: String = "https://i.chaoxing.com/",
        block: (Response) -> T,
    ): T {
        throttle()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Accept-Language", "zh-CN,zh;q=0.9")
            .header("Referer", referer)
            .get()
            .build()
        return http.executeText(request, networkError = xxtNetworkError, block)
    }

    private suspend fun <T> postForm(
        url: String,
        form: Map<String, String>,
        referer: String,
        write: Boolean = false,
        block: (Response) -> T,
    ): T {
        throttle()
        val body = formBody(form)
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Accept-Language", "zh-CN,zh;q=0.9")
            .header("Referer", referer)
            .post(if (write) oneShotBody(body) else body)
            .build()
        return (if (write) writeHttp else http).executeText(request, networkError = xxtNetworkError, block)
    }

    private suspend fun bodyText(url: String, referer: String = "https://i.chaoxing.com/"): String =
        get(url, referer) { resp ->
            val body = resp.body.string().orEmpty()
            if (XxtParse.isAntispider(resp.request.url.toString(), body)) {
                throw AppError.Upstream(userMessage = "学习通触发了验证码拦截，请稍后再同步")
            }
            // 同步中途会话过期时，页面会 302 到 passport2/mlogin 并返回 200 —— 不能当成
            // “这门课没有作业”，否则页面会安静地显示成已交完。
            if (!resp.isSuccessful) throw AppError.Network("学习通返回 HTTP ${resp.code}")
            if (XxtParse.looksLikeLogin(resp.request.url.toString(), body) || resp.redirectedToPassport()) {
                throw AppError.AuthExpired(AppError.Module.XXT, "学习通会话已失效")
            }
            body
        }

    // ---------------------------------------------------------------- 登录

    /**
     * 账号密码登录；成功后会话 cookie 留在 jar 里，由仓库负责持久化。
     * @throws AppError.BadCredentials 账号/密码错误（或需要网页端验证码）
     */
    suspend fun login(account: String, password: String) {
        io {
            // 登录会切换到共享会话：先清掉旧 Jar 与签名缓存，避免新旧账号 Cookie 混合；
            // 旧会话已由 XxtRepository.login 在调用前快照，失败/取消会整体回滚。
            cookieJar.clear()
            signatureCache.clear()
            val form = linkedMapOf(
                "fid" to "-1",
                "uname" to XxtCrypto.loginEncrypt(account),
                "password" to XxtCrypto.loginEncrypt(password),
                "refer" to "https%3A%2F%2Fi.chaoxing.com",
                "t" to "true",
                "forbidotherlogin" to "0",
                "validate" to "",
                "doubleFactorLogin" to "0",
                "independentId" to "0",
            )
            val text = postForm(endpoints.login, form, "https://passport2.chaoxing.com/login", write = true) { resp ->
                resp.body.string().orEmpty()
            }
            val obj = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull()
                ?: throw AppError.Upstream("登录响应不是 JSON：" + XxtParse.stripTags(text).take(80))
            // 登录站口径：boolOrNull 优先，字符串保留外层 ignoreCase 的 "true" 回退（与通知站分开）。
            val status = obj.boolOrNull("status")
                ?: obj.text("status").equals("true", ignoreCase = true)
            if (!status) {
                val msg = obj["msg2"]?.jsonPrimitive?.content
                    ?: obj["msg"]?.jsonPrimitive?.content
                    ?: "学习通登录未完成，请稍后重试"
                throw AppError.BadCredentials(AppError.Module.XXT, msg)
            }
            signatureCache.clear()
            if (cookieJar.isEmpty()) {
                // 少数节点先返回 302 再种 cookie，这里补一次主页访问把会话落全
                runCatching { get(endpoints.base) { it.body.string() } }
            }
        }
    }

    /** 登录态是否仍有效（用 i.chaoxing.com/base 探测，未登录会被 302 到 passport2）。 */
    suspend fun checkLogin(): Boolean = io {
        if (cookieJar.isEmpty()) return@io false
        get(endpoints.base) { resp ->
            val body = resp.body.string().orEmpty()
            resp.isSuccessful &&
                !XxtParse.looksLikeLogin(resp.request.url.toString(), body) &&
                !resp.redirectedToPassport()
        }
    }

    /** 顺着 priorResponse 检查是否被重定向到 passport2（移动端会跳 mlogin）。 */
    private fun Response.redirectedToPassport(): Boolean {
        var cursor: Response? = this
        while (cursor != null) {
            if (cursor.request.url.host == "passport2.chaoxing.com") return true
            cursor = cursor.priorResponse
        }
        return false
    }

    fun exportCookies(): String = cookieJar.export()

    fun restoreCookies(header: String) {
        cookieJar.restore(header)
        signatureCache.clear()
    }

    /** 登录前的旧会话快照（Cookie 与签名缓存），用于登录失败/取消时整体回滚。 */
    internal class SessionSnapshot internal constructor(
        internal val cookies: String,
        internal val signatures: Map<String, CachedSignatures>,
    )

    internal fun sessionSnapshot(): SessionSnapshot =
        SessionSnapshot(cookieJar.export(), LinkedHashMap(signatureCache))

    internal fun restoreSession(snapshot: SessionSnapshot) {
        cookieJar.restore(snapshot.cookies)
        signatureCache.clear()
        signatureCache.putAll(snapshot.signatures)
    }

    fun clearSession() {
        cookieJar.clear()
        signatureCache.clear()
    }

    // ---------------------------------------------------------------- 课程与作业

    /** 个人主页里的 fid（学校标识），课程列表接口需要。 */
    private suspend fun fetchFid(): String {
        val body = bodyText(endpoints.base)
        return Regex("\"fid\"\\s*:\\s*\"?(\\d+)\"?").find(body)?.groupValues?.get(1)
            ?: Regex("var fid = '(\\d+)'").find(body)?.groupValues?.get(1)
            ?: "0"
    }

    suspend fun fetchCourses(): List<XxtCourse> = io {
        val fid = fetchFid()
        val body = bodyText(
            "${endpoints.courseList}?courseType=1&courseFid=$fid&courseTeacherid=0&courseOrderBy=0",
            referer = endpoints.courseList,
        )
        XxtParse.parseCourses(body)
    }

    /** 课程中间页的隐藏签名；workEnc 才是作业列表能用的 enc。 */
    private suspend fun fetchSignatures(course: XxtCourse, refresh: Boolean): Signatures {
        val cacheKey = "${course.courseId}:${course.clazzId}"
        val cached = signatureCache[cacheKey]
        if (!refresh && cached != null && System.currentTimeMillis() - cached.at < SIGNATURE_TTL_MS) {
            return cached.value
        }
        val body = bodyText(
            "${endpoints.courseMiddle}?courseid=${course.courseId}&clazzid=${course.clazzId}" +
                "&cpi=${course.cpi}&ismooc2=1&v=2",
        )
        val value = Signatures(
            enc = XxtParse.hiddenValue(body, "enc"),
            openc = XxtParse.hiddenValue(body, "openc"),
            workEnc = XxtParse.hiddenValue(body, "workEnc"),
        )
        signatureCache[cacheKey] = CachedSignatures(System.currentTimeMillis(), value)
        return value
    }

    /** 某门课的作业列表；签名失效（页面提示无权限）时重拉课程页再试一次。 */
    suspend fun fetchHomeworkList(course: XxtCourse): XxtParse.WorkPage = io {
        fetchWorkList(course, refreshSignature = false)
            ?: fetchWorkList(course, refreshSignature = true)
            ?: throw AppError.Upstream("${course.name} 的作业签名已失效，稍后再试")
    }

    private suspend fun fetchWorkList(course: XxtCourse, refreshSignature: Boolean): XxtParse.WorkPage? {
        val sig = fetchSignatures(course, refreshSignature)
        if (sig.workEnc.isEmpty()) {
            throw AppError.Upstream("${course.name} 未开放作业（没有作业签名）")
        }
        val body = bodyText(
            "${endpoints.workList}?courseId=${course.courseId}&classId=${course.clazzId}" +
                "&cpi=${course.cpi}&ut=s&openc=${sig.openc}&enc=${sig.workEnc}" +
                "&t=${System.currentTimeMillis()}&stuenc=${sig.enc}&isdisplaytable=2",
            referer = endpoints.workList,
        )
        if (body.contains(NO_PERMISSION_MARKER)) return null
        return XxtParse.parseHomeworkList(body)
    }

    /** 作业详情（题量 / 满分 / 作答起止时间）。 */
    suspend fun fetchHomeworkDetail(url: String): XxtParse.WorkDetail = io {
        if (!url.startsWith("http")) throw AppError.Upstream("该作业没有可用的详情链接")
        XxtParse.parseHomeworkDetail(bodyText(url))
    }

    // ---------------------------------------------------------------- 通知

    /** 通知中心列表（游标翻页，只读）。 */
    suspend fun fetchNotices(limit: Int = 20, maxPages: Int = 2): List<XxtNotice> = io {
        val items = mutableListOf<XxtNotice>()
        var lastId = ""
        repeat(maxPages.coerceAtLeast(1)) {
            val form = linkedMapOf(
                "type" to "0", "notice_type" to "0", "lastValue" to lastId, "sort" to "0",
                "folderUUID" to "", "kw" to "", "startTime" to "", "endTime" to "",
                "gKw" to "", "gName" to "", "year" to "", "tag" to "", "fidsCode" to "",
                "filterSenderPuids" to "", "filterTags" to "",
            )
            val text = postForm(
                endpoints.notices, form, endpoints.noticeReferer,
            ) { it.body.string().orEmpty() }
            val payload = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull()
                ?: throw AppError.Upstream("通知接口返回的不是 JSON")
            // 通知站口径：精确比较小写 "true"，不做 ignoreCase（与登录站分开保留）。
            val status = payload.boolOrNull("status")
                ?: (payload.textOrNull("status") == "true")
            if (status == false) throw AppError.Upstream("通知接口返回失败")
            val page = XxtParse.parseNotices(payload)
            items += page.items
            lastId = page.lastId
            if (page.items.isEmpty() || page.lastPage || items.size >= limit) {
                return@io items.take(limit)
            }
        }
        items.take(limit)
    }
}
