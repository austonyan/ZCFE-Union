package com.union.campus

import com.union.campus.data.remote.xxt.XxtClient
import com.union.campus.data.remote.xxt.XxtEndpoints
import com.union.campus.data.repo.XxtRepository
import com.union.campus.data.store.CredentialAccess
import com.union.campus.data.store.CredentialStore
import com.union.campus.domain.XxtHomework
import com.union.campus.domain.XxtHomeworkSnapshot
import com.union.campus.domain.XxtReminderSettings
import com.union.campus.work.runXxtReminders
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 真实仓库 + 本机合成 HTTP；不访问学习通，不使用真实账号。 */
class XxtCourseRetention075Test {
    @Test fun failedCourseKeepsOldWorkSuccessfulEmptyDeletesAndAllFailedDoesNotAdvanceTime() = runBlocking {
        Fixture().use { server ->
            val cache = MemoryEntityCache(now = { System.currentTimeMillis() })
            val old = listOf(work("2001"), work("2002"))
            cache.write("xxt.homework", XxtHomeworkSnapshot.serializer(), XxtHomeworkSnapshot(
                items = old, courseCount = 2, syncedAt = 123L, homeworkSyncedAt = 123L, noticesSyncedAt = 123L,
            ))
            val credentials = object : CredentialAccess {
                private var value = CredentialStore.Credentials(xxtAccount = "fixture", xxtCookies = "JSESSIONID=fixture")
                override fun load() = value
                override fun save(credentials: CredentialStore.Credentials) { value = credentials }
            }
            val root = "http://127.0.0.1:${server.port}"
            val endpoints = XxtEndpoints(
                login = "$root/login", base = "$root/base", courseList = "$root/courses",
                courseMiddle = "$root/middle", workList = "$root/works", notices = "$root/notices", noticeReferer = "$root/notices",
            )
            val repo = XxtRepository(XxtClient(endpoints = endpoints), cache, credentials) {
                XxtReminderSettings(enabled = true, homework = true, notices = true)
            }

            server.failDirectory.set(true)
            assertTrue("manual refresh reports directory failure", runCatching { repo.snapshot(refresh = true) }.isFailure)
            assertEquals(old, repo.cached()!!.items)
            assertEquals(2, repo.cached()!!.courseCount)
            assertEquals(123L, repo.cached()!!.homeworkSyncedAt)
            runXxtReminders(repo) { error("directory failure cannot emit homework") }
            assertEquals("background failure also retains old work", old, repo.cached()!!.items)
            assertEquals(2, repo.cached()!!.courseCount)
            assertEquals(123L, repo.cached()!!.homeworkSyncedAt)
            server.failDirectory.set(false)

            // A 成功空：旧 A 必须删除；B 失败：旧 B 必须保留。
            val partial = repo.snapshot(refresh = true)
            assertEquals(listOf(old[1]), partial.items)
            assertEquals("课程列表已刷新", 2, partial.courseCount)
            assertEquals(1, partial.errors.size)
            assertEquals("部分成功不推进完整作业同步时间", 123L, partial.homeworkSyncedAt)

            server.failA.set(true)
            val failed = repo.snapshot(refresh = true)
            assertEquals(partial.items, failed.items)
            assertEquals(partial.homeworkSyncedAt, failed.homeworkSyncedAt)
            assertEquals(2, failed.errors.size)

            server.failA.set(false)
            server.failB.set(false)
            val empty = repo.snapshot(refresh = true)
            assertTrue(empty.items.isEmpty())
            assertTrue(empty.errors.isEmpty())

            cache.write("xxt.homework", XxtHomeworkSnapshot.serializer(), XxtHomeworkSnapshot(items = old, courseCount = 2))
            server.emptyCourses.set(true)
            val emptyDirectory = repo.snapshot(refresh = true)
            assertTrue("成功空课程目录权威清除旧作业", emptyDirectory.items.isEmpty())
            assertEquals("成功空课程目录清除课程计数", 0, emptyDirectory.courseCount)
            assertTrue(emptyDirectory.errors.isEmpty())
        }
    }

    @Test fun mergedFailedCourseIsDisplayOnlyWhileSuccessfulCourseStillDeliversFreshHomework() = runBlocking {
        Fixture().use { server ->
            server.freshA.set(true)
            val now = System.currentTimeMillis()
            val oldFailed = work("2002").copy(
                done = false,
                status = "未提交",
                deadlineAt = now + 3_600_000L,
                firstSeenAt = now - 60_000L,
            )
            val cache = MemoryEntityCache(now = { System.currentTimeMillis() })
            cache.write("xxt.homework", XxtHomeworkSnapshot.serializer(), XxtHomeworkSnapshot(
                items = listOf(work("2001"), oldFailed),
                courseCount = 2,
                syncedAt = now - 60_000L,
                homeworkSyncedAt = now - 60_000L,
                homeworkBaselineAt = now - 120_000L,
            ))
            val credentials = object : CredentialAccess {
                private var value = CredentialStore.Credentials(xxtAccount = "fixture", xxtCookies = "JSESSIONID=fixture")
                override fun load() = value
                override fun save(credentials: CredentialStore.Credentials) { value = credentials }
            }
            val root = "http://127.0.0.1:${server.port}"
            val endpoints = XxtEndpoints(
                login = "$root/login", base = "$root/base", courseList = "$root/courses",
                courseMiddle = "$root/middle", workList = "$root/works", notices = "$root/notices", noticeReferer = "$root/notices",
            )
            val repo = XxtRepository(XxtClient(endpoints = endpoints), cache, credentials) {
                XxtReminderSettings(enabled = true, homework = true, notices = true)
            }

            val sent = mutableListOf<String>()
            assertTrue(runXxtReminders(repo) { sent += it.key; true })

            assertTrue("失败课程可留在展示快照", repo.cached()!!.items.contains(oldFailed))
            assertEquals("成功A可提醒，失败B虽同样满足新作业/截止条件但不可提醒", listOf("2001:3001:9001"), sent)
            assertTrue("failed B must not be journaled as delivered", repo.journal().keys.none { it.startsWith("${oldFailed.key}|") })
        }
    }

    private fun work(course: String) = XxtHomework(
        key = course, courseId = course, clazzId = "3001", courseName = course,
        title = "旧作业 $course", status = "已提交", url = "https://example.invalid/work/$course", done = true,
    )

    private class Fixture : AutoCloseable {
        val failA = AtomicBoolean(false)
        val failB = AtomicBoolean(true)
        val emptyCourses = AtomicBoolean(false)
        val failDirectory = AtomicBoolean(false)
        val freshA = AtomicBoolean(false)
        private val socket = ServerSocket(0)
        val port: Int get() = socket.localPort
        private val worker = thread(isDaemon = true, name = "xxt-retention-075-fixture") {
            while (!socket.isClosed) {
                try {
                    socket.accept().use { connection ->
                        val reader = connection.getInputStream().bufferedReader()
                        val path = reader.readLine()?.split(' ')?.getOrNull(1) ?: return@use
                        var length = 0
                        while (true) {
                            val header = reader.readLine() ?: break
                            if (header.isEmpty()) break
                            if (header.startsWith("Content-Length:", true)) length = header.substringAfter(':').trim().toInt()
                        }
                        repeat(length) { reader.read() }
                        val (status, body) = when (path.substringBefore('?')) {
                            "/base" -> 200 to "<title>个人空间</title><script>var fid = '427';</script>"
                            "/courses" -> if (failDirectory.get()) 503 to "offline directory" else 200 to (
                                if (emptyCourses.get()) "" else listOf("2001", "2002").joinToString("") { course ->
                                    """<div class="course"><a href="https://mooc1.chaoxing.com/visit/stucoursemiddle?courseid=$course&amp;clazzid=3001&amp;cpi=1"><span class="course-name" title="$course">$course</span></a></div>"""
                                }
                            )
                            "/middle" -> 200 to """<input type="hidden" id="enc" value="E"><input type="hidden" id="openc" value="O"><input type="hidden" id="workEnc" value="W">"""
                            "/works" -> if ((path.contains("courseId=2001") && failA.get()) || (path.contains("courseId=2002") && failB.get())) {
                                503 to "offline fixture"
                            } else 200 to if (freshA.get() && path.contains("courseId=2001")) {
                                """<ul><li class="clearfix" goTask="true" data="http://127.0.0.1:$port/detail?workId=9001"><p class="overHidden2">fresh A</p><p class="status">未提交</p></li></ul>"""
                            } else "<ul></ul>"
                            "/detail" -> 200 to "<h1>fresh A</h1>"
                            "/notices" -> 200 to """{"status":true,"notices":{"lastPage":true,"list":[]}}"""
                            else -> 404 to "not found"
                        }
                        val bytes = body.toByteArray(Charsets.UTF_8)
                        val header = "HTTP/1.1 $status Fixture\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                        connection.getOutputStream().apply {
                            write(header.toByteArray(Charsets.UTF_8))
                            write(bytes)
                            flush()
                        }
                    }
                } catch (_: Exception) {
                    if (socket.isClosed) return@thread
                }
            }
        }

        override fun close() {
            socket.close()
            worker.join(500)
        }
    }
}
