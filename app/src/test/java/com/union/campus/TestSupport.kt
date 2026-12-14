package com.union.campus

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertFalse

/**
 * 测试侧共享的 JSON/fixture 加载与字节码断言：各测试类不再各抄一份 companion 助手。
 *
 * 路径约定保留三种既有写法，由调用方把全路径传给 [fixtureJson]：
 * `/fixtures/<name>`、`/fixtures/shower_<name>_synthetic.json`、
 * `/academic_progress/<name>.json`（含直接写全名的内联加载）。
 */

/** 解析一段（可带缩进的）JSON 原文为 [JsonElement]；与既有 companion `json()` 同义。 */
fun jsonElement(raw: String): JsonElement = Json.parseToJsonElement(raw.trimIndent())

/** 解析一段 JSON 原文为 [JsonObject]；与既有 `obj()` 助手同义。 */
fun jsonObjectOf(raw: String): JsonObject = jsonElement(raw).jsonObject

/** 按 classpath 全路径（如 `/fixtures/x.json`）读取 fixture 并解析为 [JsonElement]。 */
fun fixtureJson(path: String): JsonElement {
    val text = requireNotNull(MemoryEntityCache::class.java.getResourceAsStream(path)) {
        "fixture not found on test classpath: $path"
    }.bufferedReader().use { it.readText() }
    return jsonElement(text)
}

/**
 * 断言 [type] 自身字节码不含任一禁止串（如 SettingsStore 写入依赖）。
 * 资源按 `${type.simpleName}.class` 相对类型所在包读取，与既有逐字断言同义。
 */
fun classBytesNotContain(type: Class<*>, vararg forbidden: String) {
    val bytecode = requireNotNull(type.getResourceAsStream("${type.simpleName}.class")) {
        "class bytes not found: ${type.name}"
    }.use { String(it.readBytes(), Charsets.ISO_8859_1) }
    forbidden.forEach { assertFalse("bytecode of ${type.simpleName} must not contain \"$it\"", bytecode.contains(it)) }
}
