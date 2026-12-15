package com.union.campus.data.repo

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** 上游字段名不稳定的宽松解析工具。 */
object Parse {

    /** 依次尝试多个候选键，取第一个非空字符串。 */
    fun str(obj: JsonObject, vararg keys: String): String {
        for (k in keys) {
            val v = obj[k]
            val s = (v as? JsonPrimitive)?.content ?: v?.toString()?.removeSurrounding("\"")
            if (!s.isNullOrBlank() && s != "null") return s
        }
        return ""
    }

    /**
     * 只认标量字段的多键取值：依次尝试候选键，取第一个 trim 后非空且不恰为 "null" 字面的标量。
     * 对象/数组、JsonNull、空白与恰为 "null"（大小写敏感，trim 后比较）的标量都跳到下一键；
     * 数字、布尔（含 0 与 false）都是有效标量，不跳。全部候选都不可用时返回 null。
     */
    fun strOrNull(obj: JsonObject, vararg keys: String): String? {
        for (k in keys) {
            val raw = (obj[k] as? JsonPrimitive)?.contentOrNull ?: continue
            val s = raw.trim()
            if (s.isBlank() || s == "null") continue
            return s
        }
        return null
    }

    /** [strOrNull] 的非空版：全部候选都不可用时返回空串而非 null。 */
    fun strTrimmed(obj: JsonObject, vararg keys: String): String = strOrNull(obj, *keys).orEmpty()

    fun int(obj: JsonObject, vararg keys: String): Int =
        str(obj, *keys).toIntOrNull() ?: 0

    /** 递归找第一个数组（不同接口包裹层级不一）。 */
    fun firstArray(element: JsonElement?): JsonArray? = when (element) {
        is JsonArray -> element
        is JsonObject -> element.values.firstNotNullOfOrNull { firstArray(it) }
        else -> null
    }

    /** 直接取某键的数组，若无则递归找。 */
    fun array(obj: JsonElement, vararg keys: String): JsonArray? {
        val json = obj as? JsonObject ?: return firstArray(obj)
        for (k in keys) {
            val arr = json[k] as? JsonArray
            if (arr != null) return arr
        }
        return firstArray(json)
    }

    /** 数组元素转 JsonObject（跳过原始值）。 */
    fun objects(arr: JsonArray?): List<JsonObject> =
        arr?.mapNotNull { it as? JsonObject } ?: emptyList()
}
