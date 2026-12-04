package com.union.campus.core

/**
 * 轻量 HTML → 纯文本。
 *
 * 只处理教务通知正文里常见的少量标签与实体：去掉标签，
 * 把 `<br>` / `<p>` / `<div>` 转成换行，解码常用实体，压缩连续空白。
 * 不做完整 HTML 渲染（不引入 WebView），拿不准的标记一律当普通字符剥掉。
 */

/** 块级换行标记：开始/结束的 br、p、div 都当作换行。 */
private val HTML_BLOCK_BREAK = Regex("""(?i)<\s*(?:br|/?p|/?div)\b[^>]*>""")

/** 剩余任意标签。 */
private val HTML_TAG = Regex("""<[^>]*>""")

/** 行内连续空白（含 &nbsp; 解出的普通空格与不换行空格）。 */
private val HTML_SPACES = Regex("""[ \t\u00A0]+""")

/** 连续三个以上换行压成最多一个空行。 */
private val HTML_BLANK_LINES = Regex("""\n{3,}""")

fun htmlToPlainText(raw: String): String {
    if (raw.isEmpty()) return raw
    var text = HTML_BLOCK_BREAK.replace(raw, "\n")
    text = HTML_TAG.replace(text, "")
    text = decodeHtmlEntities(text)
    text = HTML_SPACES.replace(text, " ")
    text = text.lines().joinToString("\n") { it.trim() }
    text = HTML_BLANK_LINES.replace(text, "\n\n")
    return text.trim()
}

private fun decodeHtmlEntities(text: String): String = text
    .replace("&nbsp;", " ")
    .replace("&lt;", "<")
    .replace("&gt;", ">")
    .replace("&quot;", "\"")
    .replace("&#39;", "'")
    .replace("&amp;", "&")
