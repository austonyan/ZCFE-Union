package com.union.campus.core

/**
 * 教务通知正文：HTML → 结构化块。
 *
 * 教务系统的公告正文是 CMS 生成的富文本，直接塞进 Text 会露出标签、CSS 和未解码的实体。
 * 这里用一个很小的状态机把它拆成段落级块与行内片段：
 * - 丢弃 script/style/head 等不可见内容与注释；
 * - 先解实体再切标签，转义过的 HTML（`&lt;p&gt;`）也能按标签处理，不会把源码露出来；
 * - 识别标题、段落、列表、引用、分隔线与表格行；
 * - 行内只保留加粗/斜体/下划线/链接，其余标记一律剥掉。
 *
 * 不做完整 HTML 渲染（不引入 WebView），拿不准的标记当普通字符剥掉。
 */

/** 行内文字片段：同一段文字共享一组样式。 */
data class NoticeSpan(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val link: String? = null,
)

/** 通知正文的段落级块；行内样式收在 spans 里。 */
sealed interface NoticeBlock {
    data class Heading(val level: Int, val spans: List<NoticeSpan>) : NoticeBlock
    data class Paragraph(val spans: List<NoticeSpan>) : NoticeBlock
    data class Bullet(val marker: String, val depth: Int, val spans: List<NoticeSpan>) : NoticeBlock
    data class Quote(val spans: List<NoticeSpan>) : NoticeBlock
    data object Divider : NoticeBlock
}

/** 块内纯文字（列表项不含标记）。 */
val NoticeBlock.text: String
    get() = when (this) {
        is NoticeBlock.Heading -> spans
        is NoticeBlock.Paragraph -> spans
        is NoticeBlock.Bullet -> spans
        is NoticeBlock.Quote -> spans
        NoticeBlock.Divider -> emptyList()
    }.joinToString("") { it.text }

/**
 * 把通知正文解析成可渲染的块。
 *
 * 纯文本（调课信息等）按行拆段，`-`/`•`/`1.` 这类前缀识别成列表项；
 * HTML 走 [NoticeHtmlParser]，连续的块级标记会自然合并。
 */
fun parseNoticeContent(raw: String): List<NoticeBlock> {
    if (raw.isBlank()) return emptyList()
    val normalized = raw
        .replace("\r\n", "\n")
        .replace('\r', '\n')
    // 先解实体再切标签：转义过的 HTML 也要按标签处理；注释/声明在解码后再清一遍。
    val source = decodeHtmlEntities(normalized)
        .replace(HTML_COMMENT, "")
        .replace(HTML_DECLARATION, "")
    return if (TAG.containsMatchIn(source)) {
        NoticeHtmlParser(source).parse()
    } else {
        parsePlainNotice(source)
    }
}

/** 只要纯文本时用（列表标题、搜索、无障碍描述）：在 [parseNoticeContent] 的结果上摊平。 */
fun htmlToPlainText(raw: String): String =
    parseNoticeContent(raw).joinToString("\n") { block ->
        when (block) {
            is NoticeBlock.Bullet -> "${block.marker} ${block.text}"
            is NoticeBlock.Heading -> block.text
            is NoticeBlock.Paragraph -> block.text
            is NoticeBlock.Quote -> block.text
            NoticeBlock.Divider -> ""
        }
    }.trim()

// ---------------- 纯文本 ----------------

private val PLAIN_BULLET = Regex("""^([-*•·]|\d{1,2}[.、)])\s+(.+)$""")

private fun parsePlainNotice(source: String): List<NoticeBlock> =
    source.lines().mapNotNull { line ->
        val text = line.trim()
        if (text.isEmpty()) {
            null
        } else {
            val bullet = PLAIN_BULLET.matchEntire(text)
            if (bullet != null) {
                NoticeBlock.Bullet(
                    marker = bullet.groupValues[1],
                    depth = 0,
                    spans = listOf(NoticeSpan(bullet.groupValues[2].trim())),
                )
            } else {
                NoticeBlock.Paragraph(listOf(NoticeSpan(text)))
            }
        }
    }

// ---------------- HTML ----------------

/**
 * 逐段扫描 HTML：标签只用来切换块/行内状态，文字进当前缓冲区，
 * 遇到块边界就把缓冲区收成一个 [NoticeBlock]。
 */
private class NoticeHtmlParser(private val source: String) {
    private val blocks = mutableListOf<NoticeBlock>()
    private val spans = mutableListOf<NoticeSpan>()
    private val styles = mutableListOf<OpenStyle>()
    private val lists = mutableListOf<ListState>()
    private val itemMarkers = mutableListOf<String>()
    private var headingLevel = 0
    private var quoteDepth = 0
    private var preDepth = 0
    private var skipTag: String? = null

    fun parse(): List<NoticeBlock> {
        var cursor = 0
        while (cursor < source.length) {
            val tag = TAG.find(source, cursor)
            if (tag == null) {
                appendText(source.substring(cursor))
                break
            }
            if (tag.range.first > cursor) {
                appendText(source.substring(cursor, tag.range.first))
            }
            handleTag(tag)
            cursor = tag.range.last + 1
        }
        flush()
        return blocks
    }

    private fun handleTag(tag: MatchResult) {
        val closing = tag.groupValues[1].isNotEmpty()
        val name = tag.groupValues[2].lowercase()
        val attrs = tag.groupValues[3]

        // 不可见内容整段跳过，连里面的 CSS/JS 文本都不进正文。
        if (skipTag != null) {
            if (closing && name == skipTag) skipTag = null
            return
        }
        if (!closing && name in SKIP_TAGS) {
            skipTag = name
            return
        }

        when (name) {
            "br" -> flush()
            "hr" -> addDivider()
            "td", "th" -> if (!closing) appendRaw("  ")
            "b", "strong", "i", "em", "u", "ins", "a" ->
                if (closing) closeStyle(name) else openStyle(name, attrs)
            "li" -> {
                flush()
                if (closing) itemMarkers.removeLastOrNull() else itemMarkers += nextMarker()
            }
            "ol" -> {
                flush()
                if (closing) lists.removeLastOrNull() else lists += ListState(ordered = true)
            }
            "ul" -> {
                flush()
                if (closing) lists.removeLastOrNull() else lists += ListState(ordered = false)
            }
            "h1", "h2", "h3", "h4", "h5", "h6" -> {
                flush()
                headingLevel = if (closing) 0 else name.drop(1).toInt()
            }
            "blockquote" -> {
                flush()
                quoteDepth = if (closing) (quoteDepth - 1).coerceAtLeast(0) else quoteDepth + 1
            }
            "pre" -> {
                flush()
                preDepth = if (closing) (preDepth - 1).coerceAtLeast(0) else preDepth + 1
            }
            in BLOCK_TAGS -> flush()
        }
    }

    private fun addDivider() {
        flush()
        if (blocks.lastOrNull() != NoticeBlock.Divider) blocks += NoticeBlock.Divider
    }

    private fun appendText(raw: String) {
        if (raw.isEmpty() || skipTag != null) return
        // pre 保留换行与缩进；普通正文按 HTML 规则把连续空白压成一个空格。
        appendRaw(if (preDepth > 0) raw else HTML_WHITESPACE.replace(raw, " "))
    }

    private fun appendRaw(text: String) {
        if (text.isEmpty()) return
        val style = currentStyle()
        val last = spans.lastOrNull()
        if (last != null && last.sameStyleAs(style)) {
            spans[spans.lastIndex] = last.copy(text = last.text + text)
        } else {
            spans += NoticeSpan(
                text = text,
                bold = style.bold,
                italic = style.italic,
                underline = style.underline,
                link = style.link,
            )
        }
    }

    private fun flush() {
        val cleaned = trimSpans(spans)
        spans.clear()
        if (cleaned.isEmpty()) return
        val block = when {
            headingLevel > 0 -> NoticeBlock.Heading(headingLevel, cleaned)
            itemMarkers.isNotEmpty() -> NoticeBlock.Bullet(
                marker = itemMarkers.last(),
                depth = (lists.size - 1).coerceAtLeast(0),
                spans = cleaned,
            )
            quoteDepth > 0 -> NoticeBlock.Quote(cleaned)
            else -> NoticeBlock.Paragraph(cleaned)
        }
        blocks += block
    }

    private fun nextMarker(): String {
        val list = lists.lastOrNull() ?: return "•"
        return if (list.ordered) {
            list.count += 1
            "${list.count}."
        } else {
            "•"
        }
    }

    private fun openStyle(tag: String, attrs: String) {
        val style = when (tag) {
            "b", "strong" -> SpanStyle(bold = true)
            "i", "em" -> SpanStyle(italic = true)
            "u", "ins" -> SpanStyle(underline = true)
            // 只放行 http(s)/mailto：正文里的其它 scheme 不交给系统处理。
            "a" -> SpanStyle(link = hrefOf(attrs)?.takeIf(::isSafeLink))
            else -> SpanStyle()
        }
        styles += OpenStyle(tag, style)
    }

    private fun closeStyle(tag: String) {
        val index = styles.indexOfLast { it.tag == tag }
        if (index >= 0) styles.removeAt(index)
    }

    private fun currentStyle(): SpanStyle = styles.fold(SpanStyle()) { acc, open ->
        SpanStyle(
            bold = acc.bold || open.style.bold,
            italic = acc.italic || open.style.italic,
            underline = acc.underline || open.style.underline,
            link = open.style.link ?: acc.link,
        )
    }
}

private data class SpanStyle(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val link: String? = null,
)

private data class OpenStyle(val tag: String, val style: SpanStyle)

private data class ListState(val ordered: Boolean, var count: Int = 0)

private fun NoticeSpan.sameStyleAs(style: SpanStyle): Boolean =
    bold == style.bold && italic == style.italic && underline == style.underline && link == style.link

/** 去掉首尾空白并合并相邻同样式片段；只剩空白时返回空列表。 */
private fun trimSpans(input: List<NoticeSpan>): List<NoticeSpan> {
    val trimmed = input.toMutableList()
    while (trimmed.isNotEmpty() && trimmed.first().text.isBlank()) trimmed.removeAt(0)
    while (trimmed.isNotEmpty() && trimmed.last().text.isBlank()) trimmed.removeAt(trimmed.lastIndex)
    if (trimmed.isEmpty()) return emptyList()
    trimmed[0] = trimmed.first().copy(text = trimmed.first().text.trimStart())
    trimmed[trimmed.lastIndex] = trimmed.last().copy(text = trimmed.last().text.trimEnd())

    val merged = mutableListOf<NoticeSpan>()
    trimmed.forEach { span ->
        if (span.text.isEmpty()) return@forEach
        val last = merged.lastOrNull()
        if (last != null && last.bold == span.bold && last.italic == span.italic &&
            last.underline == span.underline && last.link == span.link
        ) {
            merged[merged.lastIndex] = last.copy(text = last.text + span.text)
        } else {
            merged += span
        }
    }
    return merged
}

private fun hrefOf(attrs: String): String? {
    val href = HREF_ATTR.find(attrs) ?: return null
    return href.groupValues.drop(2).firstOrNull { it.isNotBlank() }
        ?.let(::decodeHtmlEntities)
        ?.trim()
}

private fun isSafeLink(url: String): Boolean {
    val lower = url.lowercase()
    return lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("mailto:")
}

// ---------------- 实体 ----------------

/**
 * 解码 HTML 实体，最多迭代三轮：
 * 教务正文常见二次转义（`&amp;nbsp;`），只解一轮仍会把 `&nbsp;` 露给用户。
 */
internal fun decodeHtmlEntities(text: String): String {
    var current = text
    repeat(3) {
        val next = HTML_ENTITY.replace(current) { match ->
            entityValue(match.groupValues[1]) ?: match.value
        }
        if (next == current) return current
        current = next
    }
    return current
}

private fun entityValue(body: String): String? = when {
    body.startsWith("#x", ignoreCase = true) -> body.drop(2).toIntOrNull(16)?.let(::codePointToString)
    body.startsWith("#") -> body.drop(1).toIntOrNull()?.let(::codePointToString)
    else -> NAMED_ENTITIES[body.lowercase()]
}

private fun codePointToString(codePoint: Int): String? {
    if (codePoint <= 0 || codePoint > 0x10FFFF || codePoint in 0xD800..0xDFFF) return null
    return String(Character.toChars(codePoint))
}

private val NAMED_ENTITIES = mapOf(
    "nbsp" to " ", "ensp" to " ", "emsp" to " ", "thinsp" to " ",
    "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "amp" to "&",
    "ldquo" to "“", "rdquo" to "”", "lsquo" to "‘", "rsquo" to "’",
    "mdash" to "—", "ndash" to "–", "hellip" to "…", "middot" to "·", "bull" to "•",
    "times" to "×", "divide" to "÷", "plusmn" to "±", "deg" to "°",
    "copy" to "©", "reg" to "®", "trade" to "™",
    "laquo" to "«", "raquo" to "»", "sect" to "§", "para" to "¶",
    "rarr" to "→", "larr" to "←", "harr" to "↔",
    "le" to "≤", "ge" to "≥", "ne" to "≠",
    "euro" to "€", "pound" to "£", "yen" to "¥", "cent" to "¢",
    "sup2" to "²", "sup3" to "³", "frac12" to "½", "frac14" to "¼", "frac34" to "¾",
    "dagger" to "†", "permil" to "‰",
)

// ---------------- 正则与集合 ----------------

private val HTML_COMMENT = Regex("""<!--.*?(?:-->|$)""", RegexOption.DOT_MATCHES_ALL)

/** `<!DOCTYPE html>`、CDATA、`<?xml ...?>` 之类的声明。 */
private val HTML_DECLARATION = Regex("""<[!?][^>]*>""")

/** 一个完整的 HTML 标签：名字紧跟 `<`，属性里的 `>` 由引号保护。 */
private val TAG = Regex("""<(/?)([a-zA-Z][a-zA-Z0-9:-]*)((?:[^>"']|"[^"]*"|'[^']*')*)>""")

/** 普通正文里的连续空白（含 &nbsp; 解出的不换行空格）。 */
private val HTML_WHITESPACE = Regex("""[ \t\n\f\u00A0]+""")

private val HREF_ATTR = Regex("""(?i)\bhref\s*=\s*("([^"]*)"|'([^']*)'|([^\s>]+))""")

private val HTML_ENTITY = Regex("""&(#(?:[xX])?[0-9a-fA-F]+|[a-zA-Z][a-zA-Z0-9]*);""")

/** 内容不属于正文的标签：跳到对应结束标签为止。 */
private val SKIP_TAGS = setOf(
    "script", "style", "head", "title", "noscript", "iframe", "object", "embed", "svg", "template",
)

/** 段落级标签：开始或结束都视为一次块边界。 */
private val BLOCK_TAGS = setOf(
    "p", "div", "section", "article", "header", "footer", "main", "aside", "nav",
    "address", "figure", "figcaption", "table", "thead", "tbody", "tfoot", "tr",
    "dl", "dt", "dd", "form", "fieldset", "details", "summary", "center",
)
