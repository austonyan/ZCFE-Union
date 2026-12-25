package com.union.campus

import com.union.campus.domain.XxtHomeworkRules
import com.union.campus.domain.XxtNotice
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 审计 A02 / 通知文案截断回归契约：
 * - 系统通知正文按 120 字规则截断，原始快照仍保留全文；
 * - 通知列表默认 5 条预览 + 展开入口，长正文折叠预览按 48 字截断、展开后展示全文。
 */
class NotificationTruncationContractTest {

    @Test
    fun noticeReminderTruncatesLongBodyAt120CharsAndKeepsSender() {
        val content = "通".repeat(200)
        val reminder = XxtHomeworkRules.newNoticeReminders(
            listOf(XxtNotice(noticeId = "n-long", title = "长通知", content = content, sender = "教务处")),
        ).single()

        assertEquals("教务处\n" + "通".repeat(120), reminder.body)
        assertEquals(120, reminder.body.substringAfter("\n").length)
        assertFalse("超长正文不得整段塞进系统通知", reminder.body.contains("通".repeat(121)))
    }

    @Test
    fun noticeReminderKeepsContentAtOrBelowBoundaryVerbatim() {
        val exact = "边".repeat(120)
        val short = "短通知正文"
        val reminders = XxtHomeworkRules.newNoticeReminders(
            listOf(
                XxtNotice(noticeId = "n-exact", title = "边界", content = exact),
                XxtNotice(noticeId = "n-short", title = "短", content = short),
            ),
        ).associateBy { it.key }

        assertEquals(exact, reminders.getValue("n-exact").body)
        assertEquals(short, reminders.getValue("n-short").body)
        // 通知模型保留全文，展示/系统通知层才做截断，详情仍能读到完整内容。
        assertEquals(exact, XxtNotice(noticeId = "n-exact", title = "边界", content = exact).content)
    }

    @Test
    fun noticeListUsesPreviewNoticesWithExpandEntryAndCollapsedTextTruncation() {
        val source = source("ui/screens/homework/HomeworkScreen.kt")
        val row = source.substringAfter("private fun NoticeRow(")
            .substringBefore("/** 通知展开详情")
        val detail = source.substringAfter("private fun NoticeExpandedDetail(")
            .substringBefore("/** completeTime")

        assertTrue("列表通过 previewNotices 控制 5 条预览", source.contains("previewNotices(visibleNotices, noticeAll, noticesExpanded)"))
        assertTrue(
            "剩余通知必须给出带数量的展开全部入口",
            source.contains("val canExpandNotices = canExpandPreview(visibleNotices.size, NoticePreviewLimit, noticeAll)") &&
                source.contains("if (canExpandNotices)") &&
                source.contains("else \"\${PrismCopy.ExpandAll}（还有 \$hiddenNoticeCount 条）\""),
        )
        assertTrue("折叠预览正文按 48 字规则截断", row.contains("notice.content.take(48).takeIf { it.isNotBlank() && !expanded }"))
        assertTrue("展开详情展示全文，不再二次截断", detail.contains("Text(\n                notice.content,"))
    }

    private fun source(path: String): String {
        val relative = "src/main/java/com/union/campus/$path"
        return listOf(File(relative), File("app/$relative")).first { it.isFile }.readText()
    }
}
