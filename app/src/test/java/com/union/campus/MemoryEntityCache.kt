package com.union.campus

import com.union.campus.data.store.EntityCache
import com.union.campus.data.store.EntityStore
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/**
 * 测试用内存 [EntityCache]：各仓储单测共用同一份假实现，不再每类各抄一份。
 *
 * [values] 与 [readKeys] 公开供断言直接查看原始 JSON 与读过的键；
 * [reads] / [writes] 计数可选查看（不看即忽略）。条目的 updatedAt 由调用方经
 * [now] 显式选档：固定 1L（不依赖真实时钟的用例）或系统时间（按真实时刻的用例），
 * 不设默认，避免悄悄用错一档。
 */
class MemoryEntityCache(
    private val now: () -> Long,
) : EntityCache {
    val values = linkedMapOf<String, String>()
    val readKeys = mutableListOf<String>()

    var reads = 0
        private set
    var writes = 0
        private set

    override fun <T> read(key: String, serializer: KSerializer<T>): EntityStore.Entry<T>? {
        reads++
        readKeys += key
        return values[key]?.let { EntityStore.Entry(Json.decodeFromString(serializer, it), now()) }
    }

    override fun <T> write(key: String, serializer: KSerializer<T>, data: T) {
        writes++
        values[key] = Json.encodeToString(serializer, data)
    }

    override fun remove(key: String) { values.remove(key) }
    override fun removeByPrefix(prefix: String) { values.keys.removeAll { it.startsWith(prefix) } }
}
