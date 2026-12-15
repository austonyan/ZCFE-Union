package com.union.campus.core

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/**
 * JsonObject 标量取值的统一扩展。
 *
 * 与仓库层 Parse 的有意差异：本组扩展**不做 trim**、**不做 null 字面判缺失**——
 * 字符串 `"null"` 原样返回，JSON null（[JsonNull]）/ 对象 / 数组一律返 null。
 * 空串与空白的归一化仍归 Parse，本层不合并其语义。
 */

/**
 * 取标量文本：仅 JsonPrimitive 返回其 content；
 * 缺失、[JsonNull]、JsonObject、JsonArray 返 null。
 * 字符串 `"null"` 字面原样返回 `"null"`，不判缺失。
 */
fun JsonObject.textOrNull(key: String): String? {
    val element = this[key] ?: return null
    if (element is JsonNull) return null
    val primitive = element as? JsonPrimitive ?: return null
    return primitive.content
}

/** [textOrNull] 的非空版：缺失 / 非标量时返 [default]（默认空串）。 */
fun JsonObject.text(key: String, default: String = ""): String = textOrNull(key) ?: default

/** 取整数：标量文本走 `toIntOrNull`，故字符串 `"42"` 与数字 42 同样解析；非标量 / JsonNull 返 null。 */
fun JsonObject.intOrNull(key: String): Int? = textOrNull(key)?.toIntOrNull()

/**
 * 取布尔：布尔标量优先 [booleanOrNull]；字符串仅严格小写 `"true"` / `"false"` 认，
 * `"True"` 等其它写法返 null。非标量 / JsonNull 返 null。
 */
fun JsonObject.boolOrNull(key: String): Boolean? {
    val primitive = this[key] as? JsonPrimitive ?: return null
    if (primitive.isString) {
        return when (primitive.content) {
            "true" -> true
            "false" -> false
            else -> null
        }
    }
    return primitive.booleanOrNull
}
