package com.union.campus.data.store

import android.content.Context
import com.union.campus.core.AppJson
import kotlinx.serialization.KSerializer
import java.io.File

/**
 * 实体缓存：JSON 文件落盘（filesDir/cache_data/），带 updatedAt 元数据。
 * 课表/成绩/考试/通知/洗浴区域/电费余额等读缓存统一走这里。
 */
interface EntityCache {
    fun <T> read(key: String, serializer: KSerializer<T>): EntityStore.Entry<T>?
    fun <T> write(key: String, serializer: KSerializer<T>, data: T)
    fun remove(key: String)
    fun removeByPrefix(prefix: String)
}

// 二轮待办（暂不迁 cachedOrFetch）：semesterList 空响应回退、notices 双源吞错、无 TTL 组、Electric balance、Shower areas/devices 空门槛、Xxt snapshot payload 时间。
/**
 * 纯 TTL 缓存回源：非强制刷新且缓存条目未过期（now()-updatedAt < ttlMs，严格小于）时
 * 直接返回缓存；否则执行 [fetch]、写入缓存再返回新值。[fetch] 抛出的异常原样上抛且不写缓存。
 * 只适用于「命中即返回、未命中即回源」的纯 TTL 场景；空响应回退、双源吞错、空结果不落盘等
 * 带额外门槛的路径不走这里（见 JwRepository 首轮迁移外的二轮待办注释）。
 */
suspend fun <T> EntityCache.cachedOrFetch(
    key: String,
    serializer: KSerializer<T>,
    ttlMs: Long,
    forceRefresh: Boolean = false,
    now: () -> Long = { System.currentTimeMillis() },
    fetch: suspend () -> T,
): T {
    if (!forceRefresh) {
        val cached = read(key, serializer)
        if (cached != null && now() - cached.updatedAt < ttlMs) return cached.data
    }
    val data = fetch()
    write(key, serializer, data)
    return data
}

class EntityStore(private val context: Context) : EntityCache {

    private val dir: File by lazy {
        File(context.filesDir, "cache_data").apply { mkdirs() }
    }
    private val json = AppJson.instance

    /** 缓存条目：payload + 更新时间。 */
    data class Entry<T>(val data: T, val updatedAt: Long)

    override fun <T> read(key: String, serializer: KSerializer<T>): Entry<T>? = try {
        val file = fileFor(key)
        if (!file.exists()) return null
        val text = file.readText()
        val obj = json.parseToJsonElement(text) as? kotlinx.serialization.json.JsonObject ?: return null
        val updatedAt = obj["updatedAt"]?.toString()?.removeSurrounding("\"")?.toLongOrNull() ?: 0L
        val payload = obj["payload"]?.toString()
            ?: return null
        Entry(json.decodeFromString(serializer, payload), updatedAt)
    } catch (_: Exception) {
        null
    }

    override fun <T> write(key: String, serializer: KSerializer<T>, data: T) {
        try {
            val payload = json.encodeToString(serializer, data)
            // 手动拼包装避免类型擦除问题
            val wrapped = """{"updatedAt":"${System.currentTimeMillis()}","payload":$payload}"""
            fileFor(key).writeText(wrapped)
        } catch (_: Exception) {
            // 缓存失败不影响主流程
        }
    }

    override fun remove(key: String) {
        fileFor(key).delete()
    }

    fun removeAll() {
        dir.listFiles()?.forEach { it.delete() }
    }

    /** 按模块前缀清理：key 形如 "jw.timetable.202620261"。 */
    override fun removeByPrefix(prefix: String) {
        dir.listFiles()?.filter { it.name.startsWith(prefix) }?.forEach { it.delete() }
    }

    fun totalSizeBytes(): Long = dir.listFiles()?.sumOf { it.length() } ?: 0L

    private fun fileFor(key: String) = File(dir, key.replace('/', '_').replace(':', '_') + ".json")
}

/** 缓存 TTL（毫秒），按 power.md §4.5.5。 */
object CacheTtl {
    const val CALENDAR = 30L * 24 * 3600_000
    const val ELECTRIC_BALANCE = 10L * 60_000
    const val SHOWER_STATE = 30_000L

    /** 教务通知：10 分钟缓存，新公告最多等 10 分钟就能看到；手动刷新可立即绕过。 */
    const val NOTICES = 10L * 60_000

    /** 学籍档案：基本不变，缓存一天，避免每次进页面都打教务。 */
    const val STUDENT_RECORD = 24L * 3600_000

    /** 学习通作业：列表很轻，15 分钟缓存避免页面反复打网络。 */
    const val XXT_HOMEWORK = 15L * 60_000
}
