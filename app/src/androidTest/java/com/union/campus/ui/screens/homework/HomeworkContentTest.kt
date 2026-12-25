package com.union.campus.ui.screens.homework

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.union.campus.domain.XxtHomework
import com.union.campus.domain.XxtHomeworkSnapshot
import com.union.campus.domain.XxtNotice
import com.union.campus.ui.theme.UnionTheme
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
