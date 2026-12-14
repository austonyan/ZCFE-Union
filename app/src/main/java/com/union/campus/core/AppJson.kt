package com.union.campus.core

import kotlinx.serialization.json.Json

/**
 * 进程级共享的宽容 JSON 实例：各客户端/存储原先各自 `Json { ignoreUnknownKeys = true }`，
 * 解析规则相同却重复构建配置；统一收口到这里只建一次。
 *
 * 注意这份实例没有 isLenient / encodeDefaults：更新检查（isLenient）与洗浴加密信封
 * （encodeDefaults）的特殊实例保持各自独立，不并入本单例。
 */
object AppJson {
    val instance: Json = Json { ignoreUnknownKeys = true }
}
