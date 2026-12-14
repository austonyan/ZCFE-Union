package com.union.campus.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.union.campus.core.htmlToPlainText
import com.union.campus.data.store.EntityCache
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.Grade
import com.union.campus.domain.JwNotice
import com.union.campus.domain.SemesterCalc
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * 教务变化哨兵：后台周期检查教务新通知（公告/调课）与当前学期成绩变化，有新增才发系统通知。
 *
 * 这是第一个在后台联网查教务的 Worker（上课/考试提醒都只读本地缓存）：频率压到 6 小时一次，
 * 只在总开关与对应子开关都开、且教务已绑定时才产生网络请求；会话失效或上游失败静默跳过、
 * 不更新基线，等下一轮重试，绝不凭空报警。后台提醒仍受系统省电限制，不保证准时。
 *
 * 去重口径与学习通一致：首次运行（或开关重新开启后清基线再运行）只把当前状态记为基线、不补发存量；
 * 通知只有送达成功才把新条并入基线，送达被系统拦截时下一轮还会重试同一条摘要。
 */
class JwChangeWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        try {
            val settings = ServiceLocator.settings
            if (!settings.remindEnabled.first()) return Result.success()
            val noticesOn = settings.remindJwNotice.first()
            val gradesOn = settings.remindGradeUpdate.first()
            if (!noticesOn && !gradesOn) return Result.success()
            val jw = ServiceLocator.jwRepository
            if (!jw.isBound()) return Result.success()
            val semesterDm = settings.currentSemesterDm.first()
                .ifBlank { SemesterCalc.guessSemesterDm() }
            runJwChangeChecks(
                cache = ServiceLocator.entities,
                semesterDm = semesterDm,
                noticesEnabled = noticesOn,
                gradesEnabled = gradesOn,
                fetchNotices = { jw.notices(forceRefresh = true) },
                fetchGrades = { jw.grades(semesterDm, effective = true, forceRefresh = true).grades },
                notifyNotices = { changes ->
                    val first = changes.items.first()
                    val isChange = first.kind == "change"
                    val title = htmlToPlainText(first.title)
                        .ifBlank { if (isChange) "调课通知" else "教务通知" }
                    val suffix = if (changes.items.size > 1) {
                        "（共 ${changes.items.size} 条新通知）"
                    } else {
                        ""
                    }
                    UnionNotifications.notify(
                        context = applicationContext,
                        id = NOTICE_NOTIFICATION_ID,
                        title = if (isChange) "教务通知 · 调课更新" else "教务通知有更新",
                        text = "$title$suffix",
                        deepLink = "notices",
                    )
                },
                notifyGrades = { changes ->
                    val first = changes.courses.first()
                    val name = first.courseName.trim().ifBlank { "课程" }
                    val text = when {
                        changes.courses.size > 1 -> "$name 等 ${changes.courses.size} 门成绩更新"
                        first.score.isNotBlank() -> "$name：${first.score.trim()}"
                        else -> "$name 成绩已发布"
                    }
                    UnionNotifications.notify(
                        context = applicationContext,
                        id = GRADE_NOTIFICATION_ID,
                        title = "成绩更新",
                        text = text,
                        deepLink = "grades",
                    )
                },
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 后台检查失败不打扰：会话失效等下一轮或用户打开应用时恢复。
        }
        return Result.success()
    }

    companion object {
        private const val PERIODIC_NAME = "union_jw_change"
        private const val ONE_SHOT_NAME = "union_jw_change_once"

        /** 低电费每日任务用 2001、洗浴到号用 2002，这里顺延分配且不与 hashCode 段冲突。 */
        const val NOTICE_NOTIFICATION_ID = 2003
        const val GRADE_NOTIFICATION_ID = 2004

        /**
         * 每 6 小时一次；不在应用启动时补跑一轮联网检查（区别于只读缓存的其它 Worker），
         * 避免频繁打开应用就反复打教务。开关重新开启时由界面 [requestRun] 立即建基线。
         */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<JwChangeWorker>(6, TimeUnit.HOURS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request,
            )
        }

        /** 开关重新开启后立即跑一轮：基线已在界面侧清掉，这一轮只建基线、不补发存量。 */
        fun requestRun(context: Context) {
            val request = OneTimeWorkRequestBuilder<JwChangeWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                ONE_SHOT_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }
}

/**
 * 哨兵基线：通知指纹集合 + 按学期隔离的成绩分数表。
 *
 * 通知不用仓库的 `id`：它是 `news_序号`/`change_序号` 的位置编号，列表增删一条全体位移，
 * 按 id 比对会误报。用内容指纹（见 [noticeFingerprint]）比对集合。
 * 成绩按学期分表存放：切到新学期首次取数时该表不存在，按「未建基线」只记录不通知；
 * 通知条目随 `jw.` 前缀在教务解绑/清缓存时一并删除（`clearModuleCache`）。
 */
@Serializable
internal data class JwChangeBaseline(
    /** null 表示还没为通知建过基线（首次运行只记录当前集合，不通知）。 */
    val notices: List<String>? = null,
    /** 学期代码 → 课程键 → 分数值原文；缺某个学期表示该学期还没建基线。 */
    val grades: Map<String, Map<String, String>> = emptyMap(),
)

internal const val JW_CHANGE_BASELINE_KEY = "jw.change.baseline.v1"

/** 新增通知（调课条目排在最前，供通知文案优先展示）。 */
internal data class JwNoticeChanges(val items: List<JwNotice>)

/** 新增或分数变化的成绩（按上游列表顺序）。 */
internal data class GradeChanges(val courses: List<Grade>)

/** 通知内容指纹：类型/标题/日期/来源/正文去首尾空白后 SHA-256；列表顺序变化不影响比对。 */
internal fun noticeFingerprint(notice: JwNotice): String {
    val raw = listOf(notice.kind, notice.title, notice.date, notice.source, notice.body)
        .joinToString("\u0000") { it.trim() }
    return MessageDigest.getInstance("SHA-256")
        .digest(raw.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
}

/** 成绩课程键：优先课程代码，缺失时用课程名（与仓库聚合已修课程名的口径同源）。 */
internal fun gradeKey(grade: Grade): String =
    grade.courseCode.trim().ifBlank { grade.courseName.trim() }

/** 成绩比对值只看分数原文：分数还是空白（成绩行先发布、分数后填）也算一次待通知的变化。 */
internal fun gradeValue(grade: Grade): String = grade.score.trim()

/**
 * 一轮检查的编排（纯逻辑 + 注入的取数/通知），与 WorkManager 解耦方便单测：
 * - 每个来源独立：取数失败（抛异常/通知为空）只跳过该来源、不动其基线，另一来源照常处理；
 * - 基线为 null/缺该学期时只记录当前状态，不通知（首次开启、重新开启清基线后、学期切换）；
 * - 有新增时先通知，送达成功才更新基线；被系统拦截（权限/渠道）时基线不动，下一轮重试同一条；
 * - 通知与成绩基线都只增不减（并入本轮所见）：`notices()` 内部两路各自吞异常，某一路上游失败时
 *   返回半份列表，直接替换基线会让恢复后的旧条目被误报为新增；代价是被上游彻底删除的条目
 *   指纹会留在基线里（条目极少、且重新出现同一条本身就该提示，代价可接受）。
 */
internal suspend fun runJwChangeChecks(
    cache: EntityCache,
    semesterDm: String,
    noticesEnabled: Boolean,
    gradesEnabled: Boolean,
    fetchNotices: suspend () -> List<JwNotice>,
    fetchGrades: suspend () -> List<Grade>,
    notifyNotices: (JwNoticeChanges) -> Boolean,
    notifyGrades: (GradeChanges) -> Boolean,
) {
    var baseline = cache.read(JW_CHANGE_BASELINE_KEY, JwChangeBaseline.serializer())?.data
        ?: JwChangeBaseline()

    fun persist(updated: JwChangeBaseline) {
        baseline = updated
        cache.write(JW_CHANGE_BASELINE_KEY, JwChangeBaseline.serializer(), updated)
    }

    if (noticesEnabled) {
        val fetched = try {
            fetchNotices()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        // 空列表按失败处理：仓库对单个来源的失败是吞掉的，两路全失败时返回空——
        // 若按「现在没有通知」替换基线，恢复后整页旧条目会被误报为新增。
        if (!fetched.isNullOrEmpty()) {
            val distinct = fetched.distinctBy(::noticeFingerprint)
            val current = distinct.map(::noticeFingerprint)
            val known = baseline.notices
            if (known == null) {
                persist(baseline.copy(notices = current))
            } else {
                val knownSet = known.toSet()
                val fresh = distinct.filter { noticeFingerprint(it) !in knownSet }
                if (fresh.isNotEmpty()) {
                    val ordered = fresh.filter { it.kind == "change" } +
                        fresh.filter { it.kind != "change" }
                    if (notifyNotices(JwNoticeChanges(ordered))) {
                        persist(baseline.copy(notices = (knownSet + current).toList()))
                    }
                }
            }
        }
    }

    if (gradesEnabled) {
        val fetched = try {
            fetchGrades()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        if (fetched != null) {
            val current = fetched.associate { gradeKey(it) to gradeValue(it) }
            val known = baseline.grades[semesterDm]
            if (known == null) {
                persist(baseline.copy(grades = baseline.grades + (semesterDm to current)))
            } else {
                val changed = fetched.filter {
                    gradeKey(it) !in known || known[gradeKey(it)] != gradeValue(it)
                }.distinctBy(::gradeKey)
                if (changed.isNotEmpty()) {
                    if (notifyGrades(GradeChanges(changed))) {
                        // 与通知基线同口径只增不减（本轮取到的覆盖同名旧值）：上游暂时掉行的课程
                        // 恢复同分数时不误报，恢复后分数不同仍会被上面的变化判定逮住。
                        persist(
                            baseline.copy(
                                grades = baseline.grades +
                                    (semesterDm to (known + current)),
                            ),
                        )
                    }
                }
            }
        }
    }
}

/**
 * 开关重新开启时清掉对应来源的基线：下一轮运行只建基线、不补发暂停期间的存量变化
 * （对齐学习通的基线重置口径）。在界面侧先清、再入队立即运行，避免关→开窗口内的变化被漏记上下文。
 */
internal suspend fun clearJwChangeBaseline(
    cache: EntityCache,
    notices: Boolean,
    grades: Boolean,
) {
    if (!notices && !grades) return
    // 界面侧调用：实体缓存是文件读写，切到 IO 线程再碰磁盘。
    withContext(Dispatchers.IO) {
        val current = cache.read(JW_CHANGE_BASELINE_KEY, JwChangeBaseline.serializer())?.data
            ?: JwChangeBaseline()
        val updated = current.copy(
            notices = if (notices) null else current.notices,
            grades = if (grades) emptyMap() else current.grades,
        )
        if (updated != current) {
            cache.write(JW_CHANGE_BASELINE_KEY, JwChangeBaseline.serializer(), updated)
        }
    }
}
