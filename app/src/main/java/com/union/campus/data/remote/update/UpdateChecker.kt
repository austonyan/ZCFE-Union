package com.union.campus.data.remote.update

import com.union.campus.core.textOrNull
import com.union.campus.data.remote.HttpBase
import com.union.campus.data.remote.executeText
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import okhttp3.Request

/** GitHub Release 上的最新版本信息。 */
data class AppRelease(
    val version: String,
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
    private val client: OkHttpClient = HttpBase.derivedClient(connectSec = 8, readSec = 8)

    /** 网络或解析失败直接抛异常，由调用方提示。 */
    suspend fun check(currentVersion: String): UpdateCheckResult {
        val request = Request.Builder()
            .url(LatestReleaseApi)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "ZCFE-Union (Android)")
            .build()
        return client.executeText(request, networkError = { it }) { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            val body = response.body.string()
            val root = json.parseToJsonElement(body).jsonObject
            val tag = root.textOrNull("tag_name")?.takeIf { it.isNotBlank() }
                ?: error("missing tag_name")
            val release = AppRelease(
                version = normalizeVersion(tag),
                notes = stripHtmlComments(root.textOrNull("body").orEmpty()),
                publishedAt = root.textOrNull("published_at").orEmpty(),
                apkUrl = root["assets"]?.jsonArray
                    ?.mapNotNull { asset ->
                        val objectValue = asset.jsonObject
                        val name = objectValue.textOrNull("name").orEmpty()
                        val url = objectValue.textOrNull("browser_download_url")
                            ?.takeIf { it.isNotBlank() }
                        (name to url?.takeIf { name.endsWith(".apk", ignoreCase = true) })
                    }
                    ?.firstOrNull { (name, url) -> url != null && name.startsWith("ZCFE-Union-") }
                    ?.second
                    ?: root["assets"]?.jsonArray
                        ?.firstNotNullOfOrNull { asset ->
                            val objectValue = asset.jsonObject
                            val name = objectValue.textOrNull("name").orEmpty()
                            objectValue.textOrNull("browser_download_url")
                                ?.takeIf { name.endsWith(".apk", ignoreCase = true) && it.isNotBlank() }
                        },
            )
            val current = normalizeVersion(currentVersion)
            if (compareVersions(release.version, current) > 0) {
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

/** 自动检查更新的合法间隔（小时）：6 / 12 / 24（每天）/ 72（每 3 天）。 */
internal val AllowedUpdateCheckIntervals = setOf(6, 12, 24, 72)

/** 默认间隔：每天一次。 */
internal const val DefaultUpdateCheckIntervalHours = 24

/**
 * 把任意间隔值归一到白名单：合法值原样返回，其余（含越界、0、负数）一律落到默认 24 小时。
 * 读取与写入两处都走这里，历史脏数据与调用点误传都不会落成非法周期。
 */
internal fun normalizeUpdateIntervalHours(raw: Int): Int =
    if (raw in AllowedUpdateCheckIntervals) raw else DefaultUpdateCheckIntervalHours

/**
 * 是否应为这个新版本发通知：同一版本不重复提醒；空版本（解析失败/缺失）绝不通知，
 * 避免把一次异常结果当成「有新版本」打扰用户。
 */
internal fun shouldNotifyUpdateVersion(version: String, lastNotifiedVersion: String): Boolean =
    version.isNotBlank() && version != lastNotifiedVersion

/**
 * doWork 的核心判定：把一次检查结果与「上次已通知版本」收敛为一个可测动作，
 * 与 WorkManager / 通知投递解耦，便于纯 JVM 单测覆盖。
 */
internal sealed interface UpdateCheckDecision {
    /** 已是最新：仅记录检查时间。 */
    data object UpToDate : UpdateCheckDecision

    /** 有新版本且未通知过：需要发通知。 */
    data class Notify(val version: String) : UpdateCheckDecision

    /** 有新版本但同一版本已通知过：仅记录检查时间，不重复打扰。 */
    data class AlreadyNotified(val version: String) : UpdateCheckDecision
}

internal fun decideUpdateCheck(
    result: UpdateCheckResult,
    lastNotifiedVersion: String,
): UpdateCheckDecision = when (result) {
    is UpdateCheckResult.UpToDate -> UpdateCheckDecision.UpToDate
    is UpdateCheckResult.NewerAvailable -> {
        val version = result.release.version
        if (shouldNotifyUpdateVersion(version, lastNotifiedVersion)) {
            UpdateCheckDecision.Notify(version)
        } else {
            UpdateCheckDecision.AlreadyNotified(version)
        }
    }
}
