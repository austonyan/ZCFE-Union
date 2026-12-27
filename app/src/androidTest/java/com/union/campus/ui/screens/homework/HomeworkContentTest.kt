package com.union.campus.ui.screens.homework

import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.union.campus.domain.XxtHomework
import com.union.campus.domain.XxtHomeworkRules
import com.union.campus.domain.XxtHomeworkSnapshot
import com.union.campus.domain.XxtNotice
import com.union.campus.ui.theme.UnionTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

/**
 * 作业页就绪态的设备端渲染回归：分组标题、倒计时徽标与筛选芯片都来自真实组合。
 * 用固定快照渲染，不需要账号与网络。
 */
@RunWith(AndroidJUnit4::class)
class HomeworkContentTest {

    @get:Rule
    val compose = createComposeRule()

    private val now = System.currentTimeMillis()

    private fun hw(key: String, title: String, hours: Double?, done: Boolean = false) = XxtHomework(
        key = key,
        courseId = "1",
        clazzId = "2",
        courseName = "高等数学",
        title = title,
        status = if (done) "已提交" else "未提交",
        url = "",
        done = done,
        deadlineAt = hours?.let { now + (it * TimeUnit.HOURS.toMillis(1)).toLong() } ?: 0L,
    )

    private fun render(snapshot: XxtHomeworkSnapshot, showAll: Boolean = false) {
        compose.setContent {
            UnionTheme(darkTheme = false, dynamicColor = false, presetColor = "teal") {
                HomeworkReadyContent(
                    snapshot = snapshot,
                    showAll = showAll,
                    syncing = false,
                    progress = "",
                    onShowAllChange = {},
                )
            }
        }
    }

    @Test
    fun showsPendingSummaryGroupsAndBadges() {
        render(
            XxtHomeworkSnapshot(
                items = listOf(
                    hw("a", "第一次作业", 5.5),
                    hw("b", "第二次作业", 50.0),
                    hw("c", "已完成作业", 5.5, done = true),
                ),
                syncedAt = now,
                courseCount = 1,
            ),
        )

        compose.onNodeWithText("未交 2 项").assertExists()
        compose.onNodeWithText("第一次作业").assertExists()
        compose.onNodeWithText("24 小时内 · 1").assertExists()
        compose.onNodeWithText("3 天内 · 1").assertExists()
        // 倒计时徽标：5 小时（单位用中文，不再用 h）
        compose.onNodeWithText("第一次作业").assert(hasText("5 小时"))
        // 默认只看未交，已交作业不占位置
        compose.onNodeWithText("已完成作业").assertDoesNotExist()
        capture("xxt-homework-ready.png")
    }

    /** 把当前组合渲染成 PNG，落在应用外部目录，方便 adb pull 回来人工复核。 */
    private fun capture(name: String) {
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null)
            ?: return
        FileOutputStream(File(dir, name)).use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun showAllIncludesSubmittedItems() {
        render(
            XxtHomeworkSnapshot(
                items = listOf(
                    hw("a", "第一次作业", 5.5),
                    hw("c", "已完成作业", 5.5, done = true),
                ),
                syncedAt = now,
                courseCount = 1,
            ),
            showAll = true,
        )

        compose.onNodeWithText("全部 2").assertExists()
        compose.onNodeWithText("已完成作业").assertExists()
        compose.onNodeWithText("已交 · 1").assertExists()
    }

    @Test
    fun collapsedPendingRowShowsFullDeadlineWithLongCourseAt320dpAnd2x() {
        // 概览只显示最近一项，给目标行不同的截止时间，防止误测概览或展开详情。
        val nearest = hw("near", "随堂练习", 3.0)
        val target = hw("long", "期末报告", 50.0).copy(
            courseId = "3",
            courseName = "跨学科数据分析与智能决策方法综合实践专题（双语教学实验班）".repeat(3),
        )
        val snapshot = XxtHomeworkSnapshot(items = listOf(nearest, target), syncedAt = now, courseCount = 2)
        val deadline = XxtHomeworkRules.formatDeadline(target.deadlineAt)
        assertTrue(deadline, Regex("""\d{4}\.\d{2}\.\d{2} \d{2}:\d{2}""").matches(deadline))
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                UnionTheme(darkTheme = false, dynamicColor = false, presetColor = "teal") {
                    HomeworkReadyContent(
                        snapshot = snapshot,
                        showAll = false,
                        syncing = false,
                        progress = "",
                        onShowAllChange = {},
                        modifier = Modifier.requiredWidth(320.dp),
                    )
                }
            }
        }

        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(target.title))
        compose.onNodeWithText(target.title).performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "已收起"))
        // 独立 Text 和带课程名前缀的副标题都允许换行；语义文本本身无法证明末尾可见。
        val node = compose.onNodeWithText(deadline, substring = true, useUnmergedTree = true)
        val layouts = mutableListOf<TextLayoutResult>()
        node.performScrollTo().assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals("截止时间应对应唯一文字布局", 1, layouts.size)
        val layout = layouts.single()
        val text = layout.layoutInput.text.text
        val bounds = node.fetchSemanticsNode().boundsInRoot
        val details = "deadline=$deadline text=$text lines=${layout.lineCount} size=${layout.size} bounds=$bounds"
        assertTrue(details, text.contains(deadline))
        assertTrue(details, layout.lineCount > 0)
        assertEquals(details, text.trimEnd().length, layout.getLineEnd(layout.lineCount - 1, visibleEnd = true))
        assertFalse(details, layout.didOverflowHeight)
        assertTrue(details, bounds.width + 1f >= layout.size.width && bounds.height + 1f >= layout.size.height)
        val lastDigit = layout.getBoundingBox(text.indexOf(deadline) + deadline.lastIndex)
        assertTrue(details, lastDigit.width > 0f && lastDigit.height > 0f)
        assertTrue(details, lastDigit.left >= -1f && lastDigit.right <= layout.size.width + 1f)
        assertTrue(details, lastDigit.top >= -1f && lastDigit.bottom <= layout.size.height + 1f)
        // Clip 可能保留完整逻辑行尾；逐行核对实际边界，允许像素取整的 1px 误差。
        for (line in 0 until layout.lineCount) {
            assertFalse(details, layout.isLineEllipsized(line))
            assertTrue(details, layout.getLineLeft(line) >= -1f && layout.getLineRight(line) <= layout.size.width + 1f)
            assertTrue(details, layout.getLineTop(line) >= -1f && layout.getLineBottom(line) <= layout.size.height + 1f)
        }
    }

    @Test
    fun unknownDeadlineIsExplicit() {
        render(
            XxtHomeworkSnapshot(
                items = listOf(hw("d", "没有时间的作业", null)),
                syncedAt = now,
                courseCount = 1,
            ),
        )
        compose.onNodeWithText("截止未知 · 1").assertExists()
        compose.onAllNodesWithText("截止未知").assertCountEquals(2)
        val row = compose.onNodeWithText("没有时间的作业")
        row.assert(hasText("截止未知"))
        row.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "已收起"))
        row.performClick().assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "已展开"))
    }

    @Test
    fun expandedNoticesLoseControlWhenFilteredOrReducedToFive() {
        val notices = (1..6).map { XxtNotice("n$it", "通知 $it", content = "正文 $it", sender = "学院") }
        val snapshot = mutableStateOf(XxtHomeworkSnapshot(items = emptyList(), notices = notices, syncedAt = now, courseCount = 1))
        compose.setContent {
            UnionTheme {
                HomeworkReadyContent(snapshot = snapshot.value, showAll = false, syncing = false, progress = "", onShowAllChange = {})
            }
        }
        compose.onNodeWithText("展开全部（还有 1 条）").performScrollTo().performClick()
        compose.onNodeWithText("收起").assertExists()
        compose.onNodeWithText("全部通知").performScrollTo().performClick()
        compose.onNodeWithText("收起").assertDoesNotExist()
        compose.onNodeWithText("未读通知").performClick()
        compose.onNodeWithText("收起").assertExists()
        compose.runOnIdle { snapshot.value = snapshot.value.copy(notices = notices.take(5)) }
        compose.onNodeWithText("收起").assertDoesNotExist()
        compose.onNodeWithText("通知 5").assertExists()
    }

    /** A01：没有作业但有通知时，通知、课程数与同步时间都还在（不再传空快照进空态）。 */
    @Test
    fun keepsNoticesWhenThereIsNoHomework() {
        render(
            XxtHomeworkSnapshot(
                items = emptyList(),
                notices = listOf(
                    XxtNotice(
                        noticeId = "n1",
                        title = "关于期末考试安排的通知",
                        content = "请于本周五前确认考场",
                        sender = "教务处",
                        publishTime = "1795000000000",
                        read = false,
                    ),
                ),
                syncedAt = now,
                courseCount = 3,
            ),
        )

        // 作业区自己给空态，通知区照旧列出通知。
        compose.onNodeWithText("课程里还没有作业").assertExists()
        compose.onNodeWithText("学习通通知 · 1 条未读").assertExists()
        compose.onNodeWithText("关于期末考试安排的通知").assertExists()
        compose.onNodeWithText("3 门课程", substring = true).assertExists()
    }

    @Test
    fun opensRowsBeyondTheViewportAndFallsBackToTheNoticeSectionOnTheSamePage() {
        val snapshot = XxtHomeworkSnapshot(
            items = (1..18).map { hw("h$it", "作业 $it", null).copy(questionCount = it) },
            notices = (1..16).map { XxtNotice("n$it", "通知 $it", content = "完整正文 $it", sender = "学院") },
            syncedAt = now,
            courseCount = 1,
            errors = listOf("部分课程未更新"),
        )
        val link = mutableStateOf<String?>("homework?noticeId=n16")
        val all = mutableStateOf(false)
        compose.setContent {
            UnionTheme(darkTheme = false, dynamicColor = false, presetColor = "teal") {
                HomeworkReadyContent(
                    snapshot = snapshot,
                    showAll = all.value,
                    syncing = false,
                    progress = "",
                    onShowAllChange = { all.value = it },
                    deepLink = link.value,
                    onDeepLinkConsumed = { if (link.value == it) link.value = null },
                )
            }
        }
        compose.onNodeWithText("完整正文 16").assertIsDisplayed()
        compose.runOnIdle { link.value = "homework?homeworkKey=h18" }
        compose.onNodeWithText("共 18 题").assertIsDisplayed()
        compose.runOnIdle { link.value = "homework?noticeId=removed" }
        compose.onNodeWithText("学习通通知 · 16 条未读").assertIsDisplayed()
        compose.onNodeWithText("共 18 题").assertDoesNotExist()
    }

    @Test
    fun rendersUnreadNotices() {
        render(
            XxtHomeworkSnapshot(
                items = listOf(hw("a", "第一次作业", 5.5)),
                notices = listOf(
                    XxtNotice(
                        noticeId = "n1",
                        title = "关于期末考试安排的通知",
                        content = "请于本周五前确认考场",
                        sender = "教务处",
                        publishTime = "1795000000000",
                        read = false,
                    ),
                ),
                syncedAt = now,
                courseCount = 1,
            ),
        )

        compose.onNodeWithText("学习通通知 · 1 条未读").assertExists()
        compose.onNodeWithText("关于期末考试安排的通知").assertExists()
        compose.onNodeWithText("未读").assertExists()
        capture("xxt-homework-notices.png")
    }
}
