package com.union.campus.data.remote.jw

import com.union.campus.core.AppError
import com.union.campus.core.AppJson
import com.union.campus.core.boolOrNull
import com.union.campus.core.crypto.JwCrypto
import com.union.campus.data.remote.HttpBase
import com.union.campus.data.remote.executeText
import com.union.campus.data.remote.executeTextString
import com.union.campus.data.remote.readCancellable
import com.union.campus.data.remote.formBody
import com.union.campus.data.remote.noReplayClient
import com.union.campus.data.remote.oneShotBody
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.Locale

/**
 * 教务系统客户端：CAS 统一认证 + 喜鹊儿 H5 JSON API。
 * 协议细节依据 allAPI.md §1.2/1.3（郑州财经学院部署）。
 */
internal data class JwEndpoints(
    val authUrl: String = "https://authserver.zzife.edu.cn/authserver",
    val jwUrl: String = "https://jw.zzife.edu.cn",
)

class JwClient internal constructor(
    val cookieJar: UnionCookieJar,
    endpoints: JwEndpoints,
) {
    constructor(cookieJar: UnionCookieJar = UnionCookieJar()) : this(cookieJar, JwEndpoints())

    val authUrl = endpoints.authUrl
    val jwUrl = endpoints.jwUrl

    private val json = AppJson.instance

    private val courseSearchRequests = CourseSearchRequests { action, params -> h5Call(action, params) }

    private val schoolCalendarRequests = SchoolCalendarRequests { action, params -> h5Call(action, params) }

    /**
     * 与其它客户端共用连接池 / 线程池，只保留本模块超时。
     * cookieJar 必须显式传入：教务会话只存在本实例的 [UnionCookieJar] 里，
     * 基础 client 不带任何 cookie 存储。
     */
    private val client: OkHttpClient = HttpBase.derivedClient(
        connectSec = 20,
        readSec = 30,
        writeSec = 20,
        cookieJar = cookieJar,
        followRedirects = true,
    )

    /** CAS 登录写客户端：只关连接失败重试，followRedirects 保持读客户端的 true。 */
    internal val casWriteClient: OkHttpClient = client.noReplayClient()

    var studentNo: String = ""

    companion object {
        private val UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/120.0.0.0 Mobile Safari/537.36"
        private val CAS_SERVICE = "https://jw.zzife.edu.cn/caslogin"
    }

    // ---------------- CAS 登录 ----------------

    /** 步骤①：拉登录页，解析 pwdEncryptSalt 与 execution。 */
    private suspend fun fetchLoginPage(): Pair<String, String> = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("$authUrl/login?service=${urlEncode(CAS_SERVICE)}")
            .header("User-Agent", UA)
            .get()
            .build()
        client.executeText(req, networkError = { it }) { resp ->
            val body = resp.body.string()
            if (!resp.isSuccessful || body.isEmpty()) throw AppError.Network("登录页响应异常 HTTP ${resp.code}")
            val salt = Regex("id=\"pwdEncryptSalt\"\\s+value=\"([^\"]+)\"").find(body)?.groupValues?.get(1)
                ?: Regex("name=\"pwdEncryptSalt\"\\s+value=\"([^\"]+)\"").find(body)?.groupValues?.get(1)
            val execution = Regex("id=\"execution\"\\s+value=\"([^\"]+)\"").find(body)?.groupValues?.get(1)
                ?: Regex("name=\"execution\"\\s+value=\"([^\"]+)\"").find(body)?.groupValues?.get(1)
            if (salt == null || execution == null) {
                // 已登录（带着有效会话访问）时登录页可能被跳转，视为成功
                val hint = Regex("<title>([^<]{0,60})</title>").find(body)?.groupValues?.get(1)
                    ?: body.replace(Regex("\\s+"), " ").take(80)
                throw AppError.Upstream("登录页缺少加密参数：$hint")
            }
            salt to execution
        }
    }

    /**
     * 步骤②：是否需要验证码。
     *
     * 学校 CAS 定制主题使用 `checkNeedCaptcha.htl`，返回 JSON `{"isNeed":false}`；
     * 旧版 Apereo 主题的 `needCaptcha.html` 返回纯文本 `true`/`false`。
     * 注意不能对 HTML 页面做 contains("true") 判断：错误页里的 JS 也含 "true"。
     */
    suspend fun needCaptcha(username: String, salt: String = ""): Boolean = withContext(Dispatchers.IO) {
        val jsonUrl = "$authUrl/checkNeedCaptcha.htl".toHttpUrl().newBuilder()
            .addQueryParameter("username", username)
            .addQueryParameter("_", System.currentTimeMillis().toString())
            .build()
        val jsonBody = runCatching {
            val req = Request.Builder()
                .url(jsonUrl)
                .header("User-Agent", UA)
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Accept", "application/json, text/plain, */*")
                .get()
                .build()
            client.executeTextString(req)
        }.getOrDefault("")
        val isNeed = parseCheckNeedCaptcha(jsonBody)
        if (isNeed != null) return@withContext isNeed

        // 兼容旧版 CAS：纯文本 true/false（只看开头，不扫描整页）
        val legacyUrl = "$authUrl/needCaptcha.html".toHttpUrl().newBuilder()
            .addQueryParameter("username", username)
            .addQueryParameter("pwdEncrypt2", salt)
            .addQueryParameter("_", System.currentTimeMillis().toString())
            .build()
        val legacyBody = runCatching {
            val req = Request.Builder().url(legacyUrl).header("User-Agent", UA).get().build()
            client.executeTextString(req)
        }.getOrDefault("")
        parseLegacyNeedCaptcha(legacyBody)
    }

    /** 拉取验证码图片（需与登录共用 CookieJar）。 */
    suspend fun fetchCaptchaImage(username: String): ByteArray = withContext(Dispatchers.IO) {
        val url = "$authUrl/getCaptcha.htl".toHttpUrl().newBuilder()
            .addQueryParameter("_", System.currentTimeMillis().toString())
            .build()
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Referer", "$authUrl/login")
            .get()
            .build()
        client.executeText(req, networkError = { it }) { resp ->
            if (!resp.isSuccessful) throw AppError.Network("验证码获取失败 HTTP ${resp.code}")
            resp.body.bytes()
        }
    }

    /**
     * 步骤③④：提交登录并建立教务会话。
     * @throws AppError.InvalidCaptcha 图形验证码错误（errormessages 文案判定）
     * @throws AppError.BadCredentials 账号或密码错误（errormessages 解析）
     * @throws AppError.AuthExpired / Upstream 其它异常
     */
    suspend fun login(username: String, password: String, captcha: String = "") = withContext(Dispatchers.IO) {
        // 丢弃旧教务域会话，防止 verifySession 误认旧账号；保留 authserver 验证码 Cookie。
        // CAS 登录页若仍携带旧 SSO，fetchLoginPage 的重定向分支会另行清理。
        cookieJar.clearDomain("jw.zzife.edu.cn")
        studentNo = username
        val (salt, execution) = try {
            fetchLoginPage()
        } catch (e: AppError.Upstream) {
            // 旧 SSO / 旧会话可能把登录页重定向走；清一次 Cookie 再试
            cookieJar.clear()
            fetchLoginPage()
        }

        val captchaNeeded = captcha.isBlank() && needCaptcha(username, salt)
        if (captchaNeeded) {
            throw AppError.Validation("请输入图形验证码后重试")
        }

        val form = formBody(
            "username" to username,
            "password" to JwCrypto.encryptCasPassword(password, salt),
            "captcha" to captcha,
            "_eventId" to "submit",
            "cllt" to "userNameLogin",
            "dllt" to "generalLogin",
            "lt" to "",
            "execution" to execution,
            "rememberMe" to "true",
            "rmShown" to "1",
        )
        // 必须带 service 参数：CAS 对不带 service 的 POST 直接返回 500
        val postUrl = "$authUrl/login?service=${urlEncode(CAS_SERVICE)}"
        val req = Request.Builder()
            .url(postUrl)
            .header("User-Agent", UA)
            .header("Referer", postUrl)
            .post(oneShotBody(form))
            .build()
        casWriteClient.executeText(req, networkError = { it }) { resp ->
            if (!resp.isSuccessful) {
                val snippet = runCatching { resp.body.string().take(120) }.getOrNull().orEmpty()
                throw AppError.Upstream("登录请求失败 HTTP ${resp.code}${if (snippet.isBlank()) "" else "：$snippet"}")
            }
            val body = resp.body.string()
            // 密码错误：返回登录页含 errormessages
            val errMsg = Regex("id=\"(?:msg|errorMsg)\"[^>]*>([^<]{2,80})<")
                .find(body)?.groupValues?.get(1)
                ?: Regex("\"errormessages\"\\s*:\\s*\"([^\"]+)\"").find(body)?.groupValues?.get(1)
            if (errMsg != null && errMsg.isNotBlank() && !errMsg.contains("成功")) {
                // 验证码错和密码错是两回事：前者要清答案刷新图片，后者才让用户改密码。
                throw if (isCaptchaErrorMessage(errMsg)) {
                    AppError.InvalidCaptcha(AppError.Module.JW, errMsg)
                } else {
                    AppError.BadCredentials(AppError.Module.JW, errMsg)
                }
            }
            // CAS 盐过期会返回新的登录页且无错误文案
            if (body.contains("pwdEncryptSalt") && errMsg == null) {
                throw AppError.AuthExpired(AppError.Module.JW, "登录参数已过期，请重试")
            }
        }
        if (!verifySession()) {
            throw AppError.BadCredentials(AppError.Module.JW, "教务会话建立失败")
        }
    }

    /** 步骤④：验证教务会话（homes.html 含 KINGOSOFT，或任一轻量 H5 接口成功）。 */
    suspend fun verifySession(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("$jwUrl/frame/homes.html")
                .header("User-Agent", UA)
                .get()
                .build()
            client.executeText(req) { it.body.string().contains("KINGOSOFT") == true }
        }.getOrDefault(false)
    }

    // ---------------- H5 API ----------------

    /** 按课程名/教师名查教学班，page 从 1 开始；不缓存关键词或响应，空白查询不发请求。 */
    suspend fun searchTeachingClasses(semesterDm: String, keyword: String, page: Int = 1): JsonElement =
        courseSearchRequests.searchTeachingClasses(semesterDm, keyword, page)

    /** 教学班代码来自 getckkb.skbj，响应 resultSet 内的 bjdm 才是行政班代码。 */
    suspend fun classesByTeachingClass(semesterDm: String, teachingClassCode: String): JsonElement =
        courseSearchRequests.classesByTeachingClass(semesterDm, teachingClassCode)

    /** 校历详情（getxl）：按学期单个对象返回，参数拆分见 [SchoolCalendarRequests]。 */
    suspend fun schoolCalendar(semesterDm: String): JsonElement =
        schoolCalendarRequests.schoolCalendar(semesterDm)

    /**
     * 统一 H5 调用：注入通用参数 → 拼接 qs → of_encrypt/getMd5_2 → POST /wap/{name}.action。
     * 已有键不覆盖；响应做会话失效检测。
     */
    internal val singleAttemptClient by lazy {
        client.newBuilder().retryOnConnectionFailure(false).followRedirects(false).build()
    }

    suspend fun h5Call(action: String, params: Map<String, String> = emptyMap(), allowRetry: Boolean = true): JsonElement =
        withContext(Dispatchers.IO) {
            val biz = buildMap {
                put("userid", studentNo)
                put("userId", studentNo)
                put("yhzh", studentNo)
                put("usertype", "STU")
                putAll(params)
            }
            val qs = biz.entries.joinToString("&") { "${it.key}=${it.value}" }
            // 没有 H5 加密常量时 param 会原样发出，服务端一律回「无效访问请求」；
            // 与其让课表/成绩显示成空，不如直接说清是构建配置缺失（常见于本机 debug 包）。
            // 用 ConfigMissing 让这句话作为 userMessage 上屏；Upstream 会把原因藏进 debugDetail。
            if (JwCrypto.H5_ENCRYPT_KEY.isEmpty()) {
                throw AppError.ConfigMissing(
                    "应用缺少教务配置，课表与成绩无法加载。请向应用维护者反馈",
                )
            }
            val param = JwCrypto.ofEncrypt(qs)
            val param2 = JwCrypto.getMd5_2(qs)
            val form = formBody(
                "action" to "jw_apply",
                "param" to param,
                "param2" to param2,
                "timestamp" to System.currentTimeMillis().toString(),
            )
            val req = Request.Builder()
                .url("$jwUrl/wap/$action.action")
                .header("User-Agent", UA)
                .header("Referer", "$jwUrl/h5/index.html")
                .post(if (!allowRetry) oneShotBody(form) else form)
                .build()
            val body = if (allowRetry && (action == "getJsxx" || action == "GetJxlbyXQ")) {
                client.readCancellable(req)
            } else (if (allowRetry) client else singleAttemptClient).executeText(req) { resp ->
                if (!allowRetry && !resp.isSuccessful) throw java.io.IOException("HTTP ${resp.code}")
                resp.body.string()
            }
            detectSessionInvalid(body)
            parseResponse(action, body)
        }

    /**
     * 教务 H5 响应解析。
     *
     * 多数接口返回标准 JSON，但 `MyXjda` 服务器实际返回的是 JavaScript 对象字面量：
     * `{'resultSet':[{...,dminfo:{'yxbdm':'02'}}]}`（单引号 + 未加引号的键）。
     * 先按标准 JSON 解析，失败后再做宽松归一化；空响应/HTML 页面给出明确错误。
     */
    private fun parseResponse(action: String, body: String): JsonElement {
        val text = body.trim().removePrefix("\uFEFF").trim()
        if (text.isEmpty()) throw AppError.Upstream("$action: 教务返回空响应")
        try {
            return json.parseToJsonElement(text)
        } catch (_: Exception) {
            // 继续尝试宽松格式
        }
        val normalized = normalizeLooseJson(text)
        try {
            return json.parseToJsonElement(normalized)
        } catch (_: Exception) {
            val hint = if (text.startsWith("<")) {
                "教务返回网页，未返回数据"
            } else {
                text.replace(Regex("\\s+"), " ").take(80)
            }
            throw AppError.Upstream("$action: 教务响应解析失败（$hint）")
        }
    }

    /** 会话失效的三种形态（HTTP 恒为 200）。 */
    private fun detectSessionInvalid(body: String) {
        if (body.contains("凭证已失效") || body.contains("无效访问请求") ||
            body.contains("\"type\":\"noLogin\"") || body.contains("\"type\":\"invalidSession\"") ||
            body.contains("\"type\": \"noLogin\"")
        ) {
            throw AppError.AuthExpired(AppError.Module.JW)
        }
    }

    private fun urlEncode(v: String): String =
        java.net.URLEncoder.encode(v, "UTF-8")
}

/** 解析 `checkNeedCaptcha.htl` 的 JSON；不是 JSON 时返回 null（交给旧版文本判断）。 */
internal fun parseCheckNeedCaptcha(body: String): Boolean? = runCatching {
    val obj = kotlinx.serialization.json.Json.parseToJsonElement(body).jsonObject
    obj.boolOrNull("isNeed")
}.getOrNull()

/**
 * 旧版 `needCaptcha.html` 返回纯文本 `true`/`false`。
 * 只认开头：学校定制主题的 HTML 错误页里也含 `"true"`，不能 contains 判断。
 */
internal fun parseLegacyNeedCaptcha(body: String): Boolean =
    body.trim().lowercase().startsWith("true")

/**
 * 把 JavaScript 对象字面量归一化成严格 JSON。
 *
 * 教务 `MyXjda` 返回 `{'resultSet':[{'xh':'1',dminfo:{'a':'b'}}]}`：
 * - 单引号字符串 → 双引号；
 * - 未加引号的对象键 → 加双引号；
 * - 去掉尾随逗号。
 *
 * 只处理语法层面的差异，不改变字段值。
 */
internal fun normalizeLooseJson(input: String): String {
    val out = StringBuilder(input.length + 32)
    var i = 0
    var inString = false
    var quote = '"'
    while (i < input.length) {
        val c = input[i]
        if (inString) {
            when {
                c == '\\' -> {
                    out.append(c)
                    if (i + 1 < input.length) {
                        out.append(input[i + 1])
                        i += 2
                        continue
                    }
                }
                c == quote -> {
                    out.append('"')
                    inString = false
                }
                c == '"' -> out.append("\\\"")
                c == '\n' -> out.append("\\n")
                c == '\r' -> out.append("\\r")
                c == '\t' -> out.append("\\t")
                else -> out.append(c)
            }
        } else {
            when (c) {
                '\'' -> {
                    inString = true
                    quote = '\''
                    out.append('"')
                }
                '"' -> {
                    inString = true
                    quote = '"'
                    out.append('"')
                }
                else -> out.append(c)
            }
        }
        i++
    }
    return quoteUnquotedKeys(out.toString())
        .replace(Regex(",\\s*([}\\]])"), "$1")
}

/** 给 `{key:` / `,key:` 形式补双引号（字符串内部不处理）。 */
private fun quoteUnquotedKeys(s: String): String {
    val sb = StringBuilder(s.length + 16)
    var i = 0
    var inString = false
    while (i < s.length) {
        val c = s[i]
        if (inString) {
            sb.append(c)
            when {
                c == '\\' && i + 1 < s.length -> {
                    sb.append(s[i + 1])
                    i += 2
                    continue
                }
                c == '"' -> inString = false
            }
            i++
            continue
        }
        if (c == '"') {
            inString = true
            sb.append(c)
            i++
            continue
        }
        if (c.isLetter() || c == '_' || c == '$') {
            val prev = sb.lastOrNull { !it.isWhitespace() }
            if (prev == '{' || prev == ',') {
                var j = i
                while (j < s.length && (s[j].isLetterOrDigit() || s[j] == '_' || s[j] == '$')) j++
                var k = j
                while (k < s.length && s[k].isWhitespace()) k++
                if (k < s.length && s[k] == ':') {
                    sb.append('"').append(s, i, j).append('"')
                    i = j
                    continue
                }
            }
        }
        sb.append(c)
        i++
    }
    return sb.toString()
}

/** 简单内存 CookieJar；JSESSIONID 由 CredentialStore 持久化恢复。 */
class UnionCookieJar : CookieJar {
    private val cookies = java.util.concurrent.CopyOnWriteArrayList<Cookie>()

    fun restore(loaded: List<Cookie>) {
        loaded.forEach(::put)
    }

    fun snapshot(): List<Cookie> = cookies.toList()

    override fun loadForRequest(url: HttpUrl): List<Cookie> =
        cookies.filter { it.matches(url) }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        cookies.forEach(::put)
    }

    fun clear() = cookies.clear()

    fun clearDomain(domain: String) {
        cookies.removeAll {
            it.domain == domain || it.domain.endsWith(".$domain") || (!it.hostOnly && domain.endsWith(".${it.domain}"))
        }
    }

    /**
     * 按 (name, domain, path) 覆盖。
     *
     * 不能只按 name 去重：authserver 与 jw 会各写一个 JSESSIONID，
     * 只按 name 去重会丢掉教务域上的会话，导致登录后一直提示“未能建立会话”。
     */
    private fun put(cookie: Cookie) {
        cookies.removeAll {
            it.name == cookie.name && it.domain == cookie.domain && it.path == cookie.path
        }
        cookies.add(cookie)
    }
}

/**
 * CAS 的 errormessages 是不是在说「图形验证码」。
 *
 * 学校 CAS 定制主题对验证码错与密码错都用同一段 errormessages 返回，
 * 旧实现一律转成 BadCredentials，页面就引导用户去改本来正确的密码。
 * 只按文案明确提到验证码/校验码时才判为验证码错误；其余保持账号密码错误。
 */
internal fun isCaptchaErrorMessage(message: String): Boolean {
    val text = message.lowercase()
    return CAPTCHA_HINTS.any { text.contains(it) }
}

private val CAPTCHA_HINTS = listOf(
    "验证码",
    "验证碼",
    "校验码",
    "动态码",
    "captcha",
    "checkcode",
    "verifycode",
    "verification code",
)

/** 与客户端共用的只读请求构造器；注入 H5 调用，匿名 fake 可以核实实际发送的参数。 */
internal class SchoolCalendarRequests(
    private val request: suspend (String, Map<String, String>) -> JsonElement,
) {
    suspend fun schoolCalendar(semesterDm: String): JsonElement {
        if (semesterDm.isBlank()) throw AppError.Validation("请选择学期")
        return request(
            "getxl",
            mapOf(
                "xnxq" to semesterDm,
                "xn" to semesterDm.take(4),
                "xq" to semesterDm.drop(4),
            ),
        )
    }
}

/** 与客户端共用的只读请求构造器；注入 H5 调用，匿名 fake 可以核实实际发送的参数。 */
internal class CourseSearchRequests(
    private val request: suspend (String, Map<String, String>) -> JsonElement,
) {
    suspend fun searchTeachingClasses(semesterDm: String, keyword: String, page: Int = 1): JsonElement {
        if (keyword.isBlank()) return JsonObject(mapOf("resultSet" to JsonArray(emptyList())))
        if (page < 1) throw AppError.Validation("请选择有效页码")
        return request(
            "getckkb",
            mapOf(
                "xnxq" to semesterDm,
                "xn" to semesterDm.take(4),
                "xq" to semesterDm.drop(4),
                "page" to page.toString(),
                "pageSize" to "10",
                // 官方 h5ck.kc 将 cs 映射为 cxnr；只发 cs 会被服务端忽略。
                "cxnr" to escapeCourseSearchKeyword(keyword.trim()),
            ),
        )
    }

    suspend fun classesByTeachingClass(semesterDm: String, teachingClassCode: String): JsonElement {
        if (teachingClassCode.isBlank()) throw AppError.Validation("请选择教学班")
        return request(
            "gethbbj",
            mapOf(
                "xnxq" to semesterDm,
                "xn" to semesterDm.take(4),
                // 与 xq 一样取 dm 的学期段，但本接口的键必须是 xq_m。
                "xq_m" to semesterDm.drop(4),
                "skbjdm" to teachingClassCode,
            ),
        )
    }
}

/** JavaScript legacy escape()，与既有评教编码一致，不使用 UTF-8 URLEncoder 或双重转义。 */
internal fun escapeCourseSearchKeyword(value: String): String = buildString(value.length * 2) {
    value.forEach { char ->
        val code = char.code
        val safe = code in 'a'.code..'z'.code || code in 'A'.code..'Z'.code || code in '0'.code..'9'.code ||
            char in "@*_+-./"
        when {
            safe -> append(char)
            code < 256 -> append("%${code.toString(16).uppercase(Locale.ROOT).padStart(2, '0')}")
            else -> append("%u${code.toString(16).uppercase(Locale.ROOT).padStart(4, '0')}")
        }
    }
}
