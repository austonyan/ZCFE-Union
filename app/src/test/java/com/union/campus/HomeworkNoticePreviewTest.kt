package com.union.campus.ui.screens.homework

import com.union.campus.domain.XxtNotice
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 通知列表不做隐性截断（A02）：默认视图只预览 5 条并给出剩余数量，
 * 「全部」或点过「查看全部通知」后 7 条未读必须全部可达。
 */
class HomeworkNoticePreviewTest {

    private fun notices(count: Int): List<XxtNotice> = (1..count).map {
        XxtNotice(noticeId = "n$it", title = "通知 $it")
    }

    @Test
    fun defaultViewPreviewsFive() {
        val all = notices(7)
        val preview = previewNotices(all, showAll = false, expanded = false)

        assertEquals(5, preview.size)
        // 剩余数量就是标题统计和列表可见数量之间的差，入口按这个数字显示。
        assertEquals(2, all.size - preview.size)
        assertEquals("通知 5", preview.last().title)
    }

    @Test
    fun expandedShowsEveryNotice() {
        val all = notices(7)
        assertEquals(7, previewNotices(all, showAll = false, expanded = true).size)
    }

    @Test
    fun showAllIsNotTruncatedByThePreview() {
        val all = notices(7)
        assertEquals(7, previewNotices(all, showAll = true, expanded = false).size)
    }

    @Test
    fun shortListsAreNotPaddedOrTruncated() {
        val all = notices(3)
        assertEquals(all, previewNotices(all, showAll = false, expanded = false))
    }
}
