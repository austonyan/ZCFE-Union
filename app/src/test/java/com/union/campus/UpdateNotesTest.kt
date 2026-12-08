package com.union.campus

import com.union.campus.data.remote.update.stripHtmlComments
import com.union.campus.ui.screens.me.releaseNoteSections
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
    fun releaseNotesKeepEachBulletOnItsOwnLine() {
        val raw = """
            <!-- release: v0.4.0 -->
            ### 新增
            - 统一异步状态
            - 课表补上刷新入口

            ### 修复
            - 通知深链
        """.trimIndent()
        val sections = releaseNoteSections(raw)
        assertEquals(2, sections.size)
        assertEquals("新增", sections[0].title)
        assertEquals(listOf("统一异步状态", "课表补上刷新入口"), sections[0].items)
        assertEquals("修复", sections[1].title)
        assertEquals(listOf("通知深链"), sections[1].items)
    }

    @Test
    fun releaseNotesStripListMarkersAndInlineMarkup() {
        val raw = """
            ### 体验
            1. 明细表补 **分组** 语义
            * [发布页](https://example.com) 的链接文字
        """.trimIndent()
        val section = releaseNoteSections(raw).single()
        assertEquals("体验", section.title)
        assertEquals(listOf("明细表补 分组 语义", "发布页 的链接文字"), section.items)
    }

    @Test
    fun releaseNotesWithoutSectionsFallBackToPlaceholder() {
        val section = releaseNoteSections("").single()
        assertEquals("更新内容", section.title)
        assertEquals(listOf("本次更新暂无详细说明。"), section.items)
    }

    @Test
    fun dropsUnclosedTrailingComment() {
        val raw = "- 正文\n<!-- 没闭合的模板说明"
        val out = stripHtmlComments(raw)
        assertFalse(out.contains("没闭合"))
        assertEquals("- 正文", out)
    }
}
