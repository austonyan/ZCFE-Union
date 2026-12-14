package com.union.campus.work

import com.union.campus.data.store.EntityCache
import com.union.campus.data.store.EntityStore
import com.union.campus.domain.Grade
import com.union.campus.domain.JwNotice
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 教务变化哨兵编排：首次/重开只建基线不补发、新增只报一次、取数失败与空列表不动基线、
 * 通知被系统拦截时下轮重试、双源独立、成绩按学期隔离。取数与通知都注入替身，基线走内存缓存。
 */
class JwChangeTest {

    private val term = "20260"
    private val cache = MemoryCache()

    private fun notice(
        title: String,
        kind: String = "news",
        id: String = "news_0",
        date: String = "2026-11-01",
        body: String = "正文$title",
    ) = JwNotice(id = id, title = title, date = date, source = "教务科", kind = kind, body = body)

    private fun grade(code: String, score: String, name: String = "课程$code") = Grade(
        courseCode = code,
        courseName = name,
        credits = "3",
        score = score,
        gpa = "",
        category = "",
    )

    private fun seed(
        notices: List<JwNotice>? = null,
        grades: Map<String, Map<String, String>> = emptyMap(),
    ) {
        cache.write(
            JW_CHANGE_BASELINE_KEY,
            JwChangeBaseline.serializer(),
            JwChangeBaseline(notices = notices?.map(::noticeFingerprint), grades = grades),
        )
    }

    private fun baseline(): JwChangeBaseline? =
        cache.read(JW_CHANGE_BASELINE_KEY, JwChangeBaseline.serializer())?.data

    private fun runOnce(
        noticesEnabled: Boolean = true,
        gradesEnabled: Boolean = true,
        semesterDm: String = term,
        fetchNotices: suspend () -> List<JwNotice> = { emptyList() },
        fetchGrades: suspend () -> List<Grade> = { emptyList() },
        noticesAccepted: Boolean = true,
        gradesAccepted: Boolean = true,
    ): Pair<List<JwNoticeChanges>, List<GradeChanges>> {
        val noticeAttempts = mutableListOf<JwNoticeChanges>()
        val gradeAttempts = mutableListOf<GradeChanges>()
        runBlocking {
            runJwChangeChecks(
                cache = cache,
                semesterDm = semesterDm,
                noticesEnabled = noticesEnabled,
                gradesEnabled = gradesEnabled,
                fetchNotices = fetchNotices,
                fetchGrades = fetchGrades,
                notifyNotices = { noticeAttempts += it; noticesAccepted },
                notifyGrades = { gradeAttempts += it; gradesAccepted },
            )
        }
        return noticeAttempts to gradeAttempts
    }

    @Test
    fun firstRunBaselinesBothSourcesWithoutNotifyAndStaysQuiet() {
        val notices = listOf(notice("放假通知"), notice("高等数学调课", kind = "change", id = "change_0"))
        val grades = listOf(grade("K1", "80"), grade("K2", ""))
        val (n1, g1) = runOnce(fetchNotices = { notices }, fetchGrades = { grades })
        assertTrue(n1.isEmpty())
        assertTrue(g1.isEmpty())
        assertEquals(notices.map(::noticeFingerprint).toSet(), baseline()?.notices?.toSet())
        assertEquals(mapOf("K1" to "80", "K2" to ""), baseline()?.grades?.get(term))

        // 同样的数据再跑一轮仍然安静：存量不会被当成新增补发。
        val (n2, g2) = runOnce(fetchNotices = { notices }, fetchGrades = { grades })
        assertTrue(n2.isEmpty())
        assertTrue(g2.isEmpty())
    }

    @Test
    fun newNoticeNotifiesOnceChangesFirstAndPartialFetchDoesNotForgetOldOnes() {
        val newsA = notice("旧公告", id = "news_0")
        val changeX = notice("英语调课", kind = "change", id = "change_0")
        seed(notices = listOf(newsA, changeX))

        // 位置 id 全变、顺序打乱内容不变的旧条不应误报；新调课排最前、新公告次之，一轮只报一条摘要。
        val newsB = notice("新公告", id = "news_1", date = "2026-11-03")
        val changeY = notice("体育调课", kind = "change", id = "change_9", date = "2026-11-03")
        val shuffled = listOf(
            newsB,
            changeX.copy(id = "change_3"),
            newsA.copy(id = "news_7"),
            changeY,
        )
        val (attempts, _) = runOnce(
            gradesEnabled = false,
            fetchNotices = { shuffled },
        )
        assertEquals(1, attempts.size)
        assertEquals(listOf("体育调课", "新公告"), attempts.single().items.map { it.title })
        val (again, _) = runOnce(gradesEnabled = false, fetchNotices = { shuffled })
        assertTrue(again.isEmpty())

        // 某一路上游失败返回半份列表时不能忘了另一半：恢复后旧条目不重复报。
        val (partial, _) = runOnce(gradesEnabled = false, fetchNotices = { listOf(newsA) })
        assertTrue(partial.isEmpty())
        val (recovered, _) = runOnce(
            gradesEnabled = false,
            fetchNotices = { listOf(newsA, changeX, newsB, changeY) },
        )
        assertTrue(recovered.isEmpty())
    }

    @Test
    fun emptyNoticesFetchIsTreatedAsFailureAndKeepsBaseline() {
        val a = notice("公告甲")
        seed(notices = listOf(a))
        val (attempts, _) = runOnce(gradesEnabled = false, fetchNotices = { emptyList() })
        assertTrue(attempts.isEmpty())
        assertEquals(listOf(noticeFingerprint(a)), baseline()?.notices)

        val b = notice("公告乙", date = "2026-11-02")
        val (next, _) = runOnce(gradesEnabled = false, fetchNotices = { listOf(a, b) })
        assertEquals(listOf("公告乙"), next.single().items.map { it.title })
    }

    @Test
    fun noticesFailureKeepsBaselineWhileGradesStillNotify() {
        val a = notice("公告甲")
        seed(notices = listOf(a), grades = mapOf(term to mapOf("K1" to "80")))
        val (n, g) = runOnce(
            fetchNotices = { throw RuntimeException("会话失效") },
            fetchGrades = { listOf(grade("K1", "85")) },
        )
        assertTrue(n.isEmpty())
        assertEquals(listOf("K1"), g.single().courses.map { it.courseCode })
        assertEquals(listOf(noticeFingerprint(a)), baseline()?.notices)
        assertEquals(mapOf("K1" to "85"), baseline()?.grades?.get(term))

        // 通知恢复后旧条目不补报。
        val (n2, _) = runOnce(
            fetchNotices = { listOf(a) },
            fetchGrades = { listOf(grade("K1", "85")) },
        )
        assertTrue(n2.isEmpty())
    }

    @Test
    fun blockedNoticeDeliveryRetriesNextRun() {
        val a = notice("公告甲")
        val b = notice("公告乙", date = "2026-11-02")
        seed(notices = listOf(a))
        val fetched = listOf(a, b)

        val (blocked, _) = runOnce(
            gradesEnabled = false,
            fetchNotices = { fetched },
            noticesAccepted = false,
        )
        assertEquals(listOf("公告乙"), blocked.single().items.map { it.title })
        // 没送达就不记基线：下一轮还会重试同一条摘要。
        assertEquals(listOf(noticeFingerprint(a)), baseline()?.notices)

        val (retried, _) = runOnce(gradesEnabled = false, fetchNotices = { fetched })
        assertEquals(listOf("公告乙"), retried.single().items.map { it.title })
        val (quiet, _) = runOnce(gradesEnabled = false, fetchNotices = { fetched })
        assertTrue(quiet.isEmpty())
    }

    @Test
    fun gradesNewChangedAndBlankFillingAreDetectedOnce() {
        seed(grades = mapOf(term to mapOf("K1" to "80", "K2" to "")))
        val fetched = listOf(
            grade("K2", "75"), // 空白分数填入
            grade("K1", "80"), // 没变
            grade("K3", "90"), // 新课程
        )
        val (_, attempts) = runOnce(noticesEnabled = false, fetchGrades = { fetched })
        assertEquals(listOf("K2", "K3"), attempts.single().courses.map { it.courseCode })
        val (_, again) = runOnce(noticesEnabled = false, fetchGrades = { fetched })
        assertTrue(again.isEmpty())
    }

    @Test
    fun gradesDroppedRowRestoredWithSameScoreStaysQuietButDifferentScoreNotifies() {
        seed(grades = mapOf(term to mapOf("K1" to "80", "K2" to "70")))
        // 上游发布中暂时缺了 K2：不通知、基线不忘 K2。
        val (_, partial) = runOnce(
            noticesEnabled = false,
            fetchGrades = { listOf(grade("K1", "80")) },
        )
        assertTrue(partial.isEmpty())
        val (_, restored) = runOnce(
            noticesEnabled = false,
            fetchGrades = { listOf(grade("K1", "80"), grade("K2", "70")) },
        )
        assertTrue(restored.isEmpty())
        val (_, changed) = runOnce(
            noticesEnabled = false,
            fetchGrades = { listOf(grade("K1", "80"), grade("K2", "71")) },
        )
        assertEquals(listOf("K2"), changed.single().courses.map { it.courseCode })
    }

    @Test
    fun gradesUninitializedSemesterBaselinesSilently() {
        seed(grades = mapOf("20251" to mapOf("OLD" to "60")))
        val (_, attempts) = runOnce(
            noticesEnabled = false,
            fetchGrades = { listOf(grade("K1", "88")) },
        )
        assertTrue(attempts.isEmpty())
        assertEquals(mapOf("K1" to "88"), baseline()?.grades?.get(term))
        assertEquals(mapOf("OLD" to "60"), baseline()?.grades?.get("20251"))

        val (_, changed) = runOnce(
            noticesEnabled = false,
            fetchGrades = { listOf(grade("K1", "90")) },
        )
        assertEquals(listOf("K1"), changed.single().courses.map { it.courseCode })
    }

    @Test
    fun disabledSourcesAreNotFetchedAndWriteNoBaseline() {
        var noticeFetches = 0
        var gradeFetches = 0
        runOnce(
            noticesEnabled = false,
            gradesEnabled = false,
            fetchNotices = { noticeFetches++; listOf(notice("公告甲")) },
            fetchGrades = { gradeFetches++; listOf(grade("K1", "80")) },
        )
        assertEquals(0, noticeFetches)
        assertEquals(0, gradeFetches)
        assertNull(baseline())
    }

    @Test
    fun clearBaselinePerSourceRebaselinesOnlyThatSource() {
        val a = notice("公告甲")
        seed(notices = listOf(a), grades = mapOf(term to mapOf("K1" to "80")))

        runBlocking { clearJwChangeBaseline(cache, notices = true, grades = false) }
        assertNull(baseline()?.notices)
        assertEquals(mapOf("K1" to "80"), baseline()?.grades?.get(term))

        // 通知重新建基线期间不补发存量；成绩侧照常检测到变化。
        val (n, g) = runOnce(
            fetchNotices = { listOf(a) },
            fetchGrades = { listOf(grade("K1", "81")) },
        )
        assertTrue(n.isEmpty())
        assertEquals(listOf("K1"), g.single().courses.map { it.courseCode })

        runBlocking { clearJwChangeBaseline(cache, notices = false, grades = true) }
        val (_, g2) = runOnce(
            noticesEnabled = false,
            fetchGrades = { listOf(grade("K1", "81")) },
        )
        assertTrue(g2.isEmpty())
    }

    private class MemoryCache : EntityCache {
        private val values = mutableMapOf<String, String>()
        override fun <T> read(key: String, serializer: KSerializer<T>): EntityStore.Entry<T>? =
            values[key]?.let { EntityStore.Entry(Json.decodeFromString(serializer, it), 1L) }

        override fun <T> write(key: String, serializer: KSerializer<T>, data: T) {
            values[key] = Json.encodeToString(serializer, data)
        }

        override fun remove(key: String) { values.remove(key) }
        override fun removeByPrefix(prefix: String) { values.keys.removeAll { it.startsWith(prefix) } }
    }
}
