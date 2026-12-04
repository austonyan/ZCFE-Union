package com.union.campus

import com.union.campus.data.remote.update.stripHtmlComments
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 更新正文过滤：不能把 RELEASE_NOTES.md 的模板注释原样展示给用户。 */
class UpdateNotesTest {

    @Test
    fun stripsLeadingSingleLineComment() {
        val raw = "<!-- release: v0.3.8 -->\n### 修复\n- 一些内容"
        val out = stripHtmlComments(raw)
        assertFalse(out.contains("<!--"))
        assertFalse(out.contains("release: v0.3.8"))
        assertTrue(out.contains("### 修复"))
        assertEquals("### 修复\n- 一些内容", out)
    }

    @Test
    fun stripsMultilineCommentBlock() {
        val raw = """
            <!--
            本文件是说明
            每次发版必须改标记
            -->
            - 修复某问题
        """.trimIndent()
        val out = stripHtmlComments(raw)
        assertFalse(out.contains("本文件是说明"))
        assertFalse(out.contains("<!--") || out.contains("-->"))
        assertEquals("- 修复某问题", out)
    }

    @Test
    fun keepsBodyWithNoComments() {
        val raw = "- 优化\n- 修复"
        assertEquals(raw, stripHtmlComments(raw))
    }

    @Test
    fun dropsUnclosedTrailingComment() {
        val raw = "- 正文\n<!-- 没闭合的模板说明"
        val out = stripHtmlComments(raw)
        assertFalse(out.contains("没闭合"))
        assertEquals("- 正文", out)
    }
}
