package com.union.campus.data.repo

import android.util.Log
import com.union.campus.core.AccountCheck
import com.union.campus.core.AccountCheckState
import com.union.campus.core.AppError
import com.union.campus.core.runAccountCheck
import com.union.campus.data.remote.xxt.XxtClient
import com.union.campus.data.store.CacheTtl
import com.union.campus.data.store.CredentialAccess
import com.union.campus.data.store.EntityCache
import com.union.campus.data.store.SettingsStore
import com.union.campus.domain.XxtHomework
import com.union.campus.domain.XxtHomeworkRules
import com.union.campus.domain.XxtHomeworkSnapshot
import com.union.campus.domain.XxtReminderSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.util.concurrent.TimeUnit

/**
 * 学习通仓库：会话恢复、课程与作业同步、缓存、提醒去重日志。
 *
 * 手动刷新同步作业和通知，后台仅同步开启的来源。同步作业时每轮拉课程与作业列表，
 * 详情页只为“未完成且没读到截止时间”的作业补，每次最多 8 条、失败不中断整轮。
 */
class XxtRepository internal constructor(
    private val client: XxtClient,
    private val store: EntityCache,
    private val credentials: CredentialAccess,
    private val reminderSettings: suspend () -> XxtReminderSettings,
) {
    constructor(client: XxtClient, store: EntityCache, credentials: CredentialAccess, settings: SettingsStore) :
        this(client, store, credentials, {
            XxtReminderSettings(
                enabled = settings.remindEnabled.first(),
                homework = settings.remindXxtHomework.first(),
                notices = settings.remindXxtNotice.first(),
            )
        })

    // 后台和手动同步共享同一个客户端与快照，串行合并，避免旧结果覆盖刚更新的另一路。
    private val syncLock = Mutex()

    // 会话代次：登录成功与退登各递增一次；确保退登/换号后旧任务不会把 Cookie/状态写回。
    private val sessionMonitor = Any()

    @Volatile
    private var sessionGeneration = 0L
    private val todoSessionIdentity = RepositorySessionIdentity()

    internal fun todoSessionToken(): RepositorySessionToken? =
        todoSessionIdentity.snapshot { credentials.load().xxtAccount }

    private val _sessionState = MutableStateFlow(SessionState.UNKNOWN)
    val sessionState: StateFlow<SessionState> = _sessionState

    enum class SessionState { UNKNOWN, VALID, EXPIRED, NOT_BOUND }

    private val jsonMap = MapSerializer(String.serializer(), Long.serializer())

    companion object {
        private const val KEY_SNAPSHOT = "xxt.homework"
        private const val KEY_JOURNAL = "xxt.reminder.journal"
        private const val MAX_DETAIL_PER_SYNC = 8
        private val DETAIL_REFRESH_MS = TimeUnit.HOURS.toMillis(6)
        private val JOURNAL_KEEP_MS = TimeUnit.DAYS.toMillis(14)
    }

    // ---------------------------------------------------------------- 账号与会话

    fun isBound(): Boolean = credentials.load().xxtAccount.isNotBlank()

    /**
     * 学习通体检：以已保存账号为准，并区分未绑定、会话失效与网络/上游异常。
     *
     * 与教务/洗浴/电费同一套结论：cookie 还活着就是正常；cookie 失效但有保存的密码时
     * 自动续期一次（和后台同步的行为一致），没有密码才算「登录失效」。
     */
    suspend fun checkAccount(): AccountCheck = syncLock.withLock {
        val generation = sessionGeneration
        val account = credentials.load().xxtAccount
        runAccountCheck(bound = isBound()) {
            ensureLogin()
            // 体检期间已退登/换号：结论作废，避免把旧账号的探测结果当成当前账号可用。
            if (generation != sessionGeneration || credentials.load().xxtAccount != account) {
                AccountCheck(AccountCheckState.UNBOUND)
            } else {
                AccountCheck(AccountCheckState.OK)
            }
        }
    }

    /** 冷启动恢复 cookie；cookie 失效时不主动登录，等用户操作或后台同步再处理。 */
    suspend fun restoreSession() = syncLock.withLock {
        if (_sessionState.value != SessionState.UNKNOWN) return@withLock
        val cred = credentials.load()
        if (cred.xxtAccount.isBlank()) {
            _sessionState.value = SessionState.NOT_BOUND
            return@withLock
        }
        if (cred.xxtCookies.isNotBlank()) client.restoreCookies(cred.xxtCookies)
        _sessionState.value = SessionState.UNKNOWN
    }

    /**
     * 登录并保存会话。remember=true 时保存密码（Keystore 加密），否则只留账号。
     *
     * 登录会改写共享 CookieJar：先快照旧会话，client.login / checkLogin 任一失败、抛错或
     * 取消都会整体回滚旧会话，避免登录失败后旧账号用新账号 Cookie 拉数据；成功才原子提交凭证。
     */
    suspend fun login(account: String, password: String, remember: Boolean) = syncLock.withLock {
        val name = account.trim()
        if (name.isBlank() || password.isBlank()) {
            throw AppError.Validation("输入学习通账号与密码")
        }
        val previous = client.sessionSnapshot()
        todoSessionIdentity.begin()
        try {
            try {
                client.login(name, password)
                if (!client.checkLogin()) {
                    throw AppError.BadCredentials(AppError.Module.XXT, "学习通登录未通过校验，请重试")
                }
            } catch (e: CancellationException) {
                client.restoreSession(previous)
                throw e
            } catch (e: Throwable) {
                client.restoreSession(previous)
                throw e
            }
            // 成功：递增会话代次并原子提交凭证，只保留新账号会话，清掉旧账号快照。
            synchronized(sessionMonitor) {
                sessionGeneration++
                credentials.update { it.copy(
                    xxtAccount = name,
                    xxtPassword = if (remember) password else "",
                    xxtCookies = client.exportCookies(),
                ) }
                _sessionState.value = SessionState.VALID
            }
            clearAccountCache()
        } finally {
            todoSessionIdentity.end()
        }
    }

    /**
     * 退登：与登录/同步统一走 [syncLock] 串行，并递增会话代次作废在途任务。
     * 退登前已在内存里的旧 Cookie 会被清空；退登后迟到的旧代次响应写 Cookie、
     * persistSession、_sessionState 都会因代次/账号不匹配被丢弃。
     */
    suspend fun logout() = syncLock.withLock {
        todoSessionIdentity.begin()
        try {
            synchronized(sessionMonitor) {
                sessionGeneration++
                client.clearSession()
                credentials.update { it.copy(xxtAccount = "", xxtPassword = "", xxtCookies = "") }
                clearAccountCache()
                _sessionState.value = SessionState.NOT_BOUND
            }
        } finally {
            todoSessionIdentity.end()
        }
    }

    /**
     * 提交会话状态/凭证，但只在代次与账号仍与操作开始时一致时生效。
     * 退登或换号之后，旧任务迟到的写入会被判为过期而丢弃，避免旧 Cookie/VALID 复活。
     */
    private fun commitSession(
        generation: Long,
        account: String,
        state: SessionState,
        persistCookies: Boolean,
    ) {
        synchronized(sessionMonitor) {
            if (generation != sessionGeneration) return
            if (credentials.load().xxtAccount != account) return
            if (persistCookies) {
                runCatching { credentials.update { it.copy(xxtCookies = client.exportCookies()) } }
            }
            _sessionState.value = state
        }
    }

    private suspend fun ensureLogin() {
        val cred = credentials.load()
        val generation = sessionGeneration
        val account = cred.xxtAccount
        if (account.isBlank()) {
            commitSession(generation, account, SessionState.NOT_BOUND, persistCookies = false)
            throw AppError.AuthExpired(AppError.Module.XXT, "还没有绑定学习通账号")
        }
        if (cred.xxtCookies.isNotBlank() && client.cookieJar.isEmpty()) {
            client.restoreCookies(cred.xxtCookies)
        }
        if (client.checkLogin()) {
            commitSession(generation, account, SessionState.VALID, persistCookies = false)
            return
        }
        if (cred.xxtPassword.isBlank()) {
            commitSession(generation, account, SessionState.EXPIRED, persistCookies = false)
            throw AppError.AuthExpired(AppError.Module.XXT, "会话已失效，请登录学习通")
        }
        client.login(account, cred.xxtPassword)
        commitSession(generation, account, SessionState.VALID, persistCookies = true)
    }

    // ---------------------------------------------------------------- 缓存与同步

    @Synchronized
    fun cached(): XxtHomeworkSnapshot? = store.read(KEY_SNAPSHOT, XxtHomeworkSnapshot.serializer())?.data

    @Synchronized
    private fun clearAccountCache() {
        store.remove(KEY_SNAPSHOT)
        store.remove(KEY_JOURNAL)
    }

    private fun freshCache() = cached()?.takeIf {
        System.currentTimeMillis() - it.syncedAt in 0L until CacheTtl.XXT_HOMEWORK
    }

    private enum class Trigger { LOAD, REFRESH, REMINDER }
    private data class Scope(val homework: Boolean, val notices: Boolean)

    // 排队前留住本轮引用。结果只由持锁者读写；完成即换轮，后续独立刷新不会复用旧结果。
    private class Round {
        var result: Result<SyncResult>? = null
        var skippedNotices = false
        var remainingNotices: SyncResult? = null
    }

    @Volatile
    private var rounds = listOf(Scope(true, true), Scope(true, false), Scope(false, true)).associateWith { Round() }

    suspend fun snapshot(
        refresh: Boolean = false,
        onProgress: (String) -> Unit = {},
    ): XxtHomeworkSnapshot {
        return requireNotNull(request(if (refresh) Trigger.REFRESH else Trigger.LOAD, onProgress)).snapshot
    }

    /** 手动刷新仍请求两路，课程请求失败照旧向今天页报告失败。 */
    suspend fun sync(onProgress: (String) -> Unit = {}): XxtHomeworkSnapshot = snapshot(true, onProgress)

    internal data class SyncResult(
        val snapshot: XxtHomeworkSnapshot,
        val fresh: XxtReminderSettings,
        /** 仅来自本轮成功课程，绝不从合并了失败旧项的展示快照反推。 */
        val freshHomeworkKeys: Set<String> = emptySet(),
        val foregroundError: Exception? = null,
    )

    internal suspend fun syncForReminders(deliver: (SyncResult) -> Unit = {}): SyncResult? =
        request(Trigger.REMINDER, {}, deliver)

    private suspend fun request(
        trigger: Trigger,
        onProgress: (String) -> Unit,
        deliver: (SyncResult) -> Unit = {},
    ): SyncResult? {
        val session = todoSessionToken()
        val queued = rounds
        if (trigger == Trigger.LOAD && session != null) {
            freshCache()?.let {
                if (session == todoSessionToken()) return SyncResult(it, XxtReminderSettings(false, false, false))
            }
        }
        return syncLock.withLock {
            if (session == null || session != todoSessionToken()) {
                if (trigger == Trigger.REMINDER) return@withLock null
                throw AppError.AuthExpired(AppError.Module.XXT)
            }
            // 以两路同步时间为准；等锁期间其它请求可能已填充缓存。
            if (trigger == Trigger.LOAD) {
                freshCache()?.let { return@withLock SyncResult(it, XxtReminderSettings(false, false, false)) }
            }
            val enabled = if (trigger == Trigger.REMINDER) reminderSettings() else XxtReminderSettings(true, true, true)
            if (trigger == Trigger.REMINDER) resetDisabledBaselines(enabled)
            if (!enabled.anyEnabled) return@withLock null
            val scope = Scope(enabled.homework, enabled.notices)
            val round = queued.getValue(scope)
            val outcome = round.result ?: try {
                Result.success(syncSources(enabled, trigger, round, onProgress))
            } catch (e: CancellationException) {
                throw e // 取消只影响发起者，排队者可接手本轮。
            } catch (e: Exception) {
                Result.failure(e)
            }.also {
                round.result = it
                rounds = rounds + (scope to Round())
            }
            // 前台遇到课程目录异常立即退出，不改缓存；同轮后台只补未请求的通知。
            val result = if (trigger == Trigger.REMINDER && round.skippedNotices) {
                round.remainingNotices ?: syncSources(
                    XxtReminderSettings(true, false, true), trigger, round, onProgress,
                ).also { round.remainingNotices = it }
            } else outcome.getOrThrow()
            if (trigger != Trigger.REMINDER) result.foregroundError?.let { throw it }
            // 投递与日志更新也持有会话锁，避免并发 Worker 重发或换号后写回。
            deliver(result)
            result
        }
    }

    /** 开启前调用，覆盖两次 Worker 之间的关→开、撤销暂停和恢复默认值。 */
    internal suspend fun resetDisabledReminderBaselines() = withContext(Dispatchers.IO) {
        resetDisabledBaselines(reminderSettings())
    }

    @Synchronized
    private fun resetDisabledBaselines(enabled: XxtReminderSettings) {
        if (enabled.homework && enabled.notices) return
        val previous = cached() ?: return
        val reset = previous.copy(
            homeworkBaselineAt = if (enabled.homework) previous.homeworkBaselineAt else 0L,
            noticesBaselineAt = if (enabled.notices) previous.noticesBaselineAt else 0L,
        )
        if (reset != previous) store.write(KEY_SNAPSHOT, XxtHomeworkSnapshot.serializer(), reset)
    }

    private suspend fun syncSources(
        sources: XxtReminderSettings,
        trigger: Trigger,
        round: Round,
        onProgress: (String) -> Unit,
    ): SyncResult {
        val generation = sessionGeneration
        val account = credentials.load().xxtAccount
        onProgress("正在检查学习通登录状态…")
        ensureLogin()
        val now = System.currentTimeMillis()
        val previous = cached() ?: XxtHomeworkSnapshot()
        val errors = mutableListOf<String>()
        var foregroundError: Exception? = null
        val homework = if (sources.homework) {
            try {
                syncHomework(previous, now, errors, onProgress)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (trigger != Trigger.REMINDER) {
                    round.skippedNotices = true
                    throw e
                }
                foregroundError = e
                errors += "作业列表未更新"
                null
            }
        } else null
        val notices = if (sources.notices) {
            onProgress("正在同步学习通通知…")
            try {
                val prev = previous.notices.associateBy { it.noticeId }
                client.fetchNotices().distinctBy { it.noticeId }.map { notice ->
                    notice.copy(firstSeenAt = prev[notice.noticeId]?.firstSeenAt ?: now)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is AppError.AuthExpired) {
                    if (trigger != Trigger.REMINDER) throw e
                    if (foregroundError == null) foregroundError = e
                }
                errors += if (e is AppError) "通知：${e.userMessage}" else "学习通通知未更新"
                null
            }
        } else null

        // 网络请求可能跨过一次关开或解绑。落盘前重读开关与基线，失败/跳过的来源不参与投递。
        val enabled = reminderSettings()
        return synchronized(this) {
            // 落盘前再校验一次会话和账号。
            if (generation != sessionGeneration) throw AppError.AuthExpired(AppError.Module.XXT)
            if (credentials.load().xxtAccount != account) throw AppError.AuthExpired(AppError.Module.XXT)
            val base = cached() ?: XxtHomeworkSnapshot()
            val fresh = XxtReminderSettings(
                enabled = true,
                homework = enabled.homework && homework?.updated == true,
                notices = enabled.notices && notices != null,
            )
            if (trigger == Trigger.REMINDER && homework?.updated != true && notices == null) {
                return@synchronized SyncResult(base, fresh, foregroundError = foregroundError)
            }
            val updatedAt = System.currentTimeMillis()
            // 总体时间只代表完整同步；部分成功的逐项新鲜度另经 SyncResult 传给提醒编排。
            val homeworkAt = if (homework?.complete == true) updatedAt else base.homeworkSyncedAt
            val noticesAt = if (notices != null) updatedAt else base.noticesSyncedAt
            // 全部课程失败时不能用空的本轮结果覆盖旧快照，或推进作业更新时间。
            val work = homework?.takeIf { it.updated }
            val snapshot = XxtHomeworkSnapshot(
                items = work?.items ?: base.items,
                courseCount = work?.courseCount ?: base.courseCount,
                notices = notices ?: base.notices,
                errors = errors,
                syncedAt = minOf(homeworkAt, noticesAt),
                homeworkSyncedAt = homeworkAt,
                noticesSyncedAt = noticesAt,
                homeworkBaselineAt = when {
                    !enabled.homework -> 0L
                    fresh.homework && base.homeworkBaselineAt == 0L -> now
                    else -> base.homeworkBaselineAt
                },
                noticesBaselineAt = when {
                    !enabled.notices -> 0L
                    fresh.notices && base.noticesBaselineAt == 0L -> now
                    else -> base.noticesBaselineAt
                },
            )
            val freshKeys = homework?.freshKeys.orEmpty()
            seedJournal(base, snapshot, freshKeys)
            store.write(KEY_SNAPSHOT, XxtHomeworkSnapshot.serializer(), snapshot)
            commitSession(generation, account, SessionState.VALID, persistCookies = true)
            SyncResult(snapshot, fresh, freshKeys, foregroundError)
        }
    }

    private data class HomeworkResult(
        val items: List<XxtHomework>,
        val courseCount: Int,
        val updated: Boolean,
        val complete: Boolean,
        val freshKeys: Set<String>,
    )

    private suspend fun syncHomework(
        previous: XxtHomeworkSnapshot,
        now: Long,
        errors: MutableList<String>,
        onProgress: (String) -> Unit,
    ): HomeworkResult {
        val prevItems = previous.items.associateBy { it.key }
        onProgress("正在获取课程列表…")
        val courses = client.fetchCourses()
        if (courses.isEmpty()) {
            // 请求成功的空目录是权威结果；请求失败由异常路径保留原快照。
            return HomeworkResult(emptyList(), 0, updated = true, complete = true, freshKeys = emptySet())
        }

        val items = mutableListOf<XxtHomework>()
        val failedCourses = mutableSetOf<Pair<String, String>>()
        var updated = false
        courses.forEachIndexed { index, course ->
            onProgress("正在同步 ${index + 1}/${courses.size} · ${course.name}")
            val page = try {
                client.fetchHomeworkList(course)
            } catch (e: CancellationException) {
                throw e
            } catch (e: AppError) {
                errors += "${course.name}：${e.userMessage}"
                failedCourses += course.courseId to course.clazzId
                return@forEachIndexed
            } catch (e: Exception) {
                // 这里以前静默吞成「同步失败」，异常类型看不到；留一行告警便于定位解析/线程问题。
                Log.w("XxtSync", "course ${course.name} failed", e)
                errors += "${course.name}：作业同步未完成"
                failedCourses += course.courseId to course.clazzId
                return@forEachIndexed
            }
            updated = true // 成功的空列表同样是有效结果。
            page.items.forEach { work ->
                val key = XxtHomeworkRules.assignmentKey(
                    course.courseId, course.clazzId, work.url, work.title,
                )
                val prev = prevItems[key]
                items += XxtHomework(
                    key = key,
                    courseId = course.courseId,
                    clazzId = course.clazzId,
                    courseName = course.name,
                    title = work.title,
                    status = work.status,
                    url = work.url,
                    done = !XxtHomeworkRules.isPending(work.status),
                    deadlineRaw = prev?.deadlineRaw.orEmpty(),
                    deadlineAt = prev?.deadlineAt ?: 0L,
                    startRaw = prev?.startRaw.orEmpty(),
                    questionCount = prev?.questionCount ?: 0,
                    fullScore = prev?.fullScore.orEmpty(),
                    detailCheckedAt = prev?.detailCheckedAt ?: 0L,
                    firstSeenAt = prev?.firstSeenAt ?: now,
                )
            }
        }

        fillDetails(items, now, onProgress, errors)
        // 只保留失败课程；成功的空列表是权威删除结果，不能把旧作业捡回来。
        val retained = retainFailedCourseHomework(items, previous.items, failedCourses)
        return HomeworkResult(
            items = retained.sortedWith(
                compareBy({ it.done }, { if (it.deadlineAt == 0L) Long.MAX_VALUE else it.deadlineAt }),
            ),
            courseCount = courses.size,
            updated = updated,
            complete = failedCourses.isEmpty(),
            freshKeys = items.mapTo(mutableSetOf()) { it.key },
        )
    }

    /** 只补“未完成且没读到时间”的详情，每次最多 8 条；失败不打断整轮。 */
    private suspend fun fillDetails(
        items: MutableList<XxtHomework>,
        now: Long,
        onProgress: (String) -> Unit,
        errors: MutableList<String>,
    ) {
        val targets = items.filter {
            !it.done && (it.deadlineAt == 0L || now - it.detailCheckedAt > DETAIL_REFRESH_MS)
        }.take(MAX_DETAIL_PER_SYNC)
        targets.forEach { item ->
            onProgress("正在补全截止时间 · ${item.title}")
            val detail = try {
                client.fetchHomeworkDetail(item.url)
            } catch (e: CancellationException) {
                throw e
            } catch (e: AppError) {
                if (e is AppError.Upstream && e.userMessage.contains("验证码")) {
                    errors += e.userMessage
                    return@forEach
                }
                return@forEach
            } catch (e: Exception) {
                return@forEach
            }
            val deadlineAt = XxtHomeworkRules.nearestDeadline(
                detail.deadlineRaw, java.time.LocalDate.now(),
            )
            val updated = item.copy(
                deadlineRaw = detail.deadlineRaw,
                deadlineAt = deadlineAt,
                startRaw = detail.startRaw,
                questionCount = detail.questionCount,
                fullScore = detail.fullScore,
                detailCheckedAt = System.currentTimeMillis(),
            )
            val idx = items.indexOfFirst { it.key == item.key }
            if (idx >= 0) items[idx] = updated
        }
    }

    /** 两路各自首次成功才记入日志。另一来源有缓存或旧日志均不能跳过本次建基线。 */
    private fun seedJournal(previous: XxtHomeworkSnapshot, snapshot: XxtHomeworkSnapshot, freshHomeworkKeys: Set<String>) {
        val seeds = buildList {
            if (previous.homeworkBaselineAt == 0L && snapshot.homeworkBaselineAt > 0L) {
                snapshot.items.filter { it.key in freshHomeworkKeys }.forEach { add(it.key to "new") }
            }
            if (previous.noticesBaselineAt == 0L && snapshot.noticesBaselineAt > 0L) {
                snapshot.notices.forEach { add(it.noticeId to "notice") }
            }
        }
        markReminded(seeds, snapshot)
    }

    // ---------------------------------------------------------------- 提醒日志

    /** "key|tag" → 发送时间，用于同一档只提醒一次。 */
    @Synchronized
    fun journal(): Map<String, Long> = store.read(KEY_JOURNAL, jsonMap)?.data.orEmpty()

    @Synchronized
    fun markReminded(entries: List<Pair<String, String>>, snapshot: XxtHomeworkSnapshot) {
        if (entries.isEmpty()) return
        val now = System.currentTimeMillis()
        // 同一通知可能长期未读或移出窗口后再次返回。通知 ID 随解绑/清缓存清除，不按作业档位过期。
        val current = snapshot.items.mapTo(mutableSetOf()) { "${it.key}|new" }
        val journal = journal()
            .filter { (key, at) -> key.endsWith("|notice") || key in current || now - at < JOURNAL_KEEP_MS }
            .toMutableMap()
        entries.forEach { (key, tag) -> journal["$key|$tag"] = now }
        store.write(KEY_JOURNAL, jsonMap, journal)
    }

}
