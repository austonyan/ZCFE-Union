package com.union.campus.data.remote

import okhttp3.FormBody

/**
 * 统一表单构造：逐项 `Builder.add`，保序、保空值。
 * 不接 UA / Referer 等头参数——各站请求头仍在调用处原样设置。
 */
internal fun formBody(vararg pairs: Pair<String, String>): FormBody =
    FormBody.Builder().apply { pairs.forEach { (k, v) -> add(k, v) } }.build()

/** [Map] 重载：按 Map 迭代序逐项加入（`linkedMapOf` 的插入序因此保持）。 */
internal fun formBody(fields: Map<String, String>): FormBody =
    FormBody.Builder().apply { fields.forEach { (k, v) -> add(k, v) } }.build()
