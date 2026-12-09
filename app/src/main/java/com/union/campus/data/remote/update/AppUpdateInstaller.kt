package com.union.campus.data.remote.update

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.union.campus.data.remote.HttpBase
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

/** 下载并交给系统 Package Installer 安装应用更新。 */
object AppUpdateInstaller {

    private const val ApkMimeType = "application/vnd.android.package-archive"
    private const val UpdatesDirectory = "updates"

    private val client: OkHttpClient = HttpBase.derivedBuilder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    /** API 26 起需要用户允许当前应用安装未知来源应用。 */
    fun canInstallPackages(context: Context): Boolean =
        context.packageManager.canRequestPackageInstalls()

    /** 打开当前应用的「安装未知应用」设置页。 */
    fun openInstallPermissionSettings(context: Context): Boolean {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            "package:${context.packageName}".toUri(),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    /**
     * 下载 Release APK 到缓存目录。临时文件下载完成后才改名，避免安装半包文件。
     * [onCall] 把本次下载的底层 [Call] 暴露给调用方：取消下载时据此 `call.cancel()`，
     * 让阻塞的 `execute()`/读流立即抛出 IOException 退出，而不是干等。每个任务使用独立
     * 临时文件名，取消后立即重试也不会和旧任务写进同一个 `.apk.part`。
     * [onProgress] 在主线程回调，total 为 -1 时表示服务器没有返回文件大小。
     */
    suspend fun downloadApk(
        context: Context,
        release: AppRelease,
        onCall: (Call) -> Unit = {},
        onProgress: suspend (downloaded: Long, total: Long) -> Unit = { _, _ -> },
    ): File {
        val url = release.apkUrl?.takeIf { it.isNotBlank() }
            ?: throw IOException("该版本没有可用的 APK 安装包")
        val directory = File(context.cacheDir, UpdatesDirectory).apply { mkdirs() }
        val target = File(directory, "union-${release.version}.apk")
        if (target.isFile && target.length() > 0L) return target
        // 每个下载任务隔离临时文件：按任务唯一名生成，旧任务尚未结束时新任务不会复写同一份。
        val temporary = File(directory, "union-${release.version}-${UUID.randomUUID()}.apk.part")

        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/octet-stream")
            .header("User-Agent", "ZCFE-Union (Android)")
            .build()
        val call = client.newCall(request)
        onCall(call)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) throw IOException("下载失败：HTTP ${response.code}")
                val body = response.body
                val total = body.contentLength()
                var downloaded = 0L
                var reported = 0L
                body.byteStream().use { input ->
                    temporary.outputStream().buffered().use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            downloaded += count
                            if (downloaded == total || downloaded - reported >= ProgressStep) {
                                reported = downloaded
                                onProgress(downloaded, total)
                            }
                        }
                    }
                }
            }
            if (!temporary.isFile || temporary.length() <= 0L) {
                throw IOException("下载文件为空")
            }
            if (!temporary.renameTo(target)) {
                throw IOException("下载文件保存失败")
            }
            return target
        } catch (e: Exception) {
            // 失败或取消都清理本任务的临时文件，避免残留与下一次下载竞争。
            temporary.delete()
            throw e
        }
    }

    /** 使用 FileProvider 将缓存 APK 交给系统安装器。 */
    fun install(context: Context, apk: File) {
        check(apk.isFile) { "安装包不存在" }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apk,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, ApkMimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private const val ProgressStep = 128 * 1024L
}
