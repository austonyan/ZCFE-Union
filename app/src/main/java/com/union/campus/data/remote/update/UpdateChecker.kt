package com.union.campus.data.remote.update

import com.union.campus.data.remote.HttpBase
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** GitHub Release 上的最新版本信息。 */
data class AppRelease(
    val version: String,
    val pageUrl: String,
    val notes: String,
    val publishedAt: String,
    val apkUrl: String? = null,
)

sealed interface UpdateCheckResult {
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data class NewerAvailable(val release: AppRelease) : UpdateCheckResult
}

/**
 * 检查更新：只读拉取 GitHub 最新 Release，与当前 versionName 比较。
 * 同时提取 Release 中的 APK 资产，交给关于页在应用内下载与安装。
 */
object UpdateChecker {

    const val LatestReleaseApi =
        "https://api.github.com/repos/austonyan/ZCFE-Union/releases/latest"
    const val ReleasesPage = "https://github.com/austonyan/ZCFE-Union/releases"
    const val RepositoryPage = "https://github.com/austonyan/ZCFE-Union"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** 与其它客户端共用连接池 / 线程池，只保留本模块 8s 超时。 */
    private val client: OkHttpClient = HttpBase.derivedBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    /** 阻塞调用；请在 IO 线程执行。网络或解析失败直接抛异常，由调用方提示。 */
    fun check(currentVersion: String): UpdateCheckResult {
        val request = Request.Builder()
            .url(LatestReleaseApi)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "ZCFE-Union (Android)")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            val body = response.body.string()
            val root = json.parseToJsonElement(body).jsonObject
            val tag = root["tag_name"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                ?: error("missing tag_name")
            val release = AppRelease(
                version = normalizeVersion(tag),
                pageUrl = root["html_url"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                    ?: ReleasesPage,
                notes = stripHtmlComments(root["body"]?.jsonPrimitive?.content.orEmpty()),
                publishedAt = root["published_at"]?.jsonPrimitive?.content.orEmpty(),
                apkUrl = root["assets"]?.jsonArray
                    ?.mapNotNull { asset ->
                        val objectValue = asset.jsonObject
                        val name = objectValue["name"]?.jsonPrimitive?.content.orEmpty()
                        val url = objectValue["browser_download_url"]?.jsonPrimitive?.content
                            ?.takeIf { it.isNotBlank() }
                        (name to url?.takeIf { name.endsWith(".apk", ignoreCase = true) })
                    }
                    ?.firstOrNull { (name, url) -> url != null && name.startsWith("ZCFE-Union-") }
                    ?.second
                    ?: root["assets"]?.jsonArray
                        ?.firstNotNullOfOrNull { asset ->
                            val objectValue = asset.jsonObject
                            val name = objectValue["name"]?.jsonPrimitive?.content.orEmpty()
                            objectValue["browser_download_url"]?.jsonPrimitive?.content
                                ?.takeIf { name.endsWith(".apk", ignoreCase = true) && it.isNotBlank() }
                        },
            )
            val current = normalizeVersion(currentVersion)
            return if (compareVersions(release.version, current) > 0) {
                UpdateCheckResult.NewerAvailable(release)
            } else {
                UpdateCheckResult.UpToDate(current)
            }
        }
    }
}

/**
 * 去掉 Release 正文里的 HTML 注释模板（`<!-- ... -->`，含跨行）。
 *
 * GitHub Release 正文若直接取自 RELEASE_NOTES.md，会把文件开头的模板说明注释一起带出来；
 * App 侧不信任远端格式，统一在这里剥掉，避免更新弹窗里露出 `<-- release: ... -->` 之类模板。
 */
internal fun stripHtmlComments(raw: String): String {
    if (raw.isEmpty()) return raw
    // 非贪婪匹配跨行注释块；未闭合的注释则从 <!-- 起全部截掉。
    var text = Regex("(?s)<!--.*?-->").replace(raw, " ")
    val open = text.indexOf("<!--")
    if (open >= 0) text = text.substring(0, open)
    return text.trim()
}

/** "v0.2.55" / "V0.2.55" → "0.2.55"；"0.2.56-debug" → "0.2.56"。 */
internal fun normalizeVersion(raw: String): String =
    raw.trim()
        .removePrefix("v")
        .removePrefix("V")
        .substringBefore('-')
        .substringBefore('+')

/** 逐段数字比较；缺失段按 0 补。 */
internal fun compareVersions(a: String, b: String): Int {
    val left = normalizeVersion(a).split('.').map { it.toIntOrNull() ?: 0 }
    val right = normalizeVersion(b).split('.').map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(left.size, right.size)) {
        val diff = left.getOrElse(i) { 0 }.compareTo(right.getOrElse(i) { 0 })
        if (diff != 0) return diff
    }
    return 0
}
