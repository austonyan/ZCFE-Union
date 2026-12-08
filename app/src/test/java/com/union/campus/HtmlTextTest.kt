package com.union.campus

import com.union.campus.core.NoticeBlock
import com.union.campus.core.NoticeSpan
import com.union.campus.core.htmlToPlainText
import com.union.campus.core.parseNoticeContent
import com.union.campus.core.text
import org.junit.Assert.assertEquals
import org.junit.Test

/** 教务通知正文：HTML 清洗、实体解码与块级结构。 */
class HtmlTextTest {

    @Test
    fun splitsParagraphsAndCollapsesWhitespace() {
        val blocks = parseNoticeContent("<p>第一段</p>\n<p>第二段  有空格</p>")
        assertEquals(
            listOf(
                NoticeBlock.Paragraph(listOf(NoticeSpan("第一段"))),
                NoticeBlock.Paragraph(listOf(NoticeSpan("第二段 有空格"))),
            ),
            blocks,
        )
    }

    @Test
    fun ignoresAttributesWithoutLeakingMarkup() {
        val blocks = parseNoticeContent("""<p style="text-indent:2em;color:red">正文</p>""")
        assertEquals(listOf(NoticeBlock.Paragraph(listOf(NoticeSpan("正文")))), blocks)
    }

    @Test
    fun decodesNamedAndNumericEntities() {
        val blocks = parseNoticeContent("<p>&nbsp;&ldquo;考试&rdquo; &amp; &#160; &#x4E2D;</p>")
        assertEquals("“考试” & 中", blocks.single().text)
    }

    @Test
    fun doubleEncodedEntitiesAreDecoded() {
        assertEquals("“通知”", htmlToPlainText("&amp;ldquo;通知&amp;rdquo;"))
    }

    @Test
    fun dropsScriptAndStyleBlocks() {
        val blocks = parseNoticeContent(
            "<style>p { color: red; }</style><script>alert('x')</script><p>正文</p>",
        )
        assertEquals(listOf(NoticeBlock.Paragraph(listOf(NoticeSpan("正文")))), blocks)
    }

    @Test
    fun dropsDoctypeAndComments() {
        val blocks = parseNoticeContent("<!DOCTYPE html><!-- 注释 --><p>正文</p>")
        assertEquals(listOf(NoticeBlock.Paragraph(listOf(NoticeSpan("正文")))), blocks)
    }

    @Test
    fun escapedHtmlIsParsedInsteadOfShown() {
        val blocks = parseNoticeContent("&lt;p&gt;转义&lt;/p&gt;")
        assertEquals(listOf(NoticeBlock.Paragraph(listOf(NoticeSpan("转义")))), blocks)
    }

    @Test
    fun keepsListMarkersAndDepth() {
        val blocks = parseNoticeContent(
            "<ol><li>一</li><li>二</li></ol><ul><li>甲<ul><li>乙</li></ul></li></ul>",
        )
        assertEquals(
            listOf(
                NoticeBlock.Bullet("1.", 0, listOf(NoticeSpan("一"))),
                NoticeBlock.Bullet("2.", 0, listOf(NoticeSpan("二"))),
                NoticeBlock.Bullet("•", 0, listOf(NoticeSpan("甲"))),
                NoticeBlock.Bullet("•", 1, listOf(NoticeSpan("乙"))),
            ),
            blocks,
        )
    }

    @Test
    fun keepsInlineEmphasisAndLinks() {
        val blocks = parseNoticeContent(
            """<p>请<strong>注意</strong><a href="https://example.com/a?b=1&amp;c=2">链接</a></p>""",
        )
        val spans = (blocks.single() as NoticeBlock.Paragraph).spans
        assertEquals(
            listOf(
                NoticeSpan("请"),
                NoticeSpan("注意", bold = true),
                NoticeSpan("链接", link = "https://example.com/a?b=1&c=2"),
            ),
            spans,
        )
    }

    @Test
    fun unsafeLinksKeepTextButDropHref() {
        val blocks = parseNoticeContent("""<p><a href="javascript:alert(1)">点我</a></p>""")
        val spans = (blocks.single() as NoticeBlock.Paragraph).spans
        assertEquals(listOf(NoticeSpan("点我")), spans)
    }

    @Test
    fun plainTextKeepsLinesAndBullets() {
        val blocks = parseNoticeContent("紫荆校区\n因故调课\n- 第一节\n1. 第二节")
        assertEquals(
            listOf(
                NoticeBlock.Paragraph(listOf(NoticeSpan("紫荆校区"))),
                NoticeBlock.Paragraph(listOf(NoticeSpan("因故调课"))),
                NoticeBlock.Bullet("-", 0, listOf(NoticeSpan("第一节"))),
                NoticeBlock.Bullet("1.", 0, listOf(NoticeSpan("第二节"))),
            ),
            blocks,
        )
    }

    @Test
    fun mapsHeadingsQuotesAndDividers() {
        val blocks = parseNoticeContent("<h1>标题</h1><blockquote>引用</blockquote><hr><p>尾</p>")
        assertEquals(
            listOf(
                NoticeBlock.Heading(1, listOf(NoticeSpan("标题"))),
                NoticeBlock.Quote(listOf(NoticeSpan("引用"))),
                NoticeBlock.Divider,
                NoticeBlock.Paragraph(listOf(NoticeSpan("尾"))),
            ),
            blocks,
        )
    }

    @Test
    fun tableCellsBecomeSeparatedText() {
        val blocks = parseNoticeContent("<table><tr><td>科目</td><td>时间</td></tr></table>")
        assertEquals("科目  时间", blocks.single().text)
    }

    @Test
    fun doesNotTreatComparisonsAsTags() {
        val blocks = parseNoticeContent("<p>1 &lt; 2 且 3 &gt; 2</p>")
        assertEquals("1 < 2 且 3 > 2", blocks.single().text)
    }

    @Test
    fun plainTextFlattensBlocks() {
        assertEquals(
            "第一段\n• 列表\n第二段",
            htmlToPlainText("<p>第一段</p><ul><li>列表</li></ul><p>第二段</p>"),
        )
    }

    @Test
    fun emptyInputStaysEmpty() {
        assertEquals(emptyList<NoticeBlock>(), parseNoticeContent(""))
        assertEquals("", htmlToPlainText("  \n "))
    }
}
