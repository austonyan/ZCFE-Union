package com.union.campus

import android.content.Context

/** 全局上下文持有（intent 用 Activity 上下文）。 */
object UnionApplicationHolder {
    var appContext: Context? = null
        private set

    fun init(context: Context) {
        appContext = context.applicationContext
    }
}
