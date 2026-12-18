package com.union.campus.work

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import android.os.Build
import android.provider.Settings
import com.union.campus.di.ServiceLocator
import com.union.campus.domain.ClassLivePlan
import com.union.campus.domain.ClassLiveTarget
import com.union.campus.domain.SemesterCalc
import com.union.campus.domain.TimetableData
import com.union.campus.domain.TimetableScheduleConfig
import com.union.campus.navigation.Screen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 上课常驻通知的调度层：AlarmManager 精确边界闹钟 + 分钟对账链。
 *
 * - 边界闹钟：每节课的提醒点（课前倒计时开始）/上课/已上课闪现结束/下课各排一个，
 *   优先 `setAlarmClock`（免 Doze 配额），无精确闹钟权限或失败时逐级降级
 *   `set(RTC_WAKEUP)`，永不静默丢失；状态栏会显示闹钟图标，这是边界闹钟的代价。
 * - 链式刷新：对账闹钟每次触发后在接收器里重排下一次（见 [ClassLivePlan.nextRefreshAt]），
 *   负责补发漏掉的边界、切换三态、更新进度文本、跨日重算本周课次。
 * - 全部入口（启动、开机、改时区、WorkManager 兜底周期、设置开关变化）最终都汇到
 *   [reconcile]：它按当前快照重排一切，重复调用幂等。
 */
object ClassLiveScheduler {

    const val ACTION_TRIGGER = "com.union.campus.action.CLASS_LIVE_TRIGGER"
    const val ACTION_START = "com.union.campus.action.CLASS_LIVE_START"
    const val ACTION_STARTED_END = "com.union.campus.action.CLASS_LIVE_STARTED_END"
    const val ACTION_END = "com.union.campus.action.CLASS_LIVE_END"
    const val ACTION_REFRESH = "com.union.campus.action.CLASS_LIVE_REFRESH"

    private val ALL_ACTIONS = listOf(ACTION_TRIGGER, ACTION_START, ACTION_STARTED_END, ACTION_END)

    private const val EXTRA_KEY = "live_key"
    private const val EXTRA_NAME = "live_name"
    private const val EXTRA_LOCATION = "live_location"
    private const val EXTRA_SECTIONS = "live_sections"
    private const val EXTRA_START_TEXT = "live_start_text"
    private const val EXTRA_END_TEXT = "live_end_text"
    private const val EXTRA_START_AT = "live_start_at"
    private const val EXTRA_END_AT = "live_end_at"
    private const val EXTRA_TRIGGER_AT = "live_trigger_at"

    private val REFRESH_REQUEST_CODE = ("union_class_live_refresh".hashCode() and 0x3fffffff)
        .let { if (it == 0) 1 else it }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** UI 开关变化后顺手触发一次对账（关闭时即全取消），不阻塞界面。 */
    fun requestReconcile(context: Context) {
        val app = context.applicationContext
        scope.launch { reconcile(app) }
    }

    suspend fun isEnabled(): Boolean {
        val settings = ServiceLocator.settings
        return settings.remindEnabled.first() &&
            settings.remindClass.first() &&
            settings.remindClassLive.first()
    }

    /**
     * 按当前本地课表缓存对账三态并重排全部闹钟。
     * 课表还没同步到（无缓存）时只排刷新链兜底，等课表落盘后自愈。
     */
    suspend fun reconcile(context: Context, now: Long = System.currentTimeMillis()) {
        if (!isEnabled()) {
            cancelEverything(context)
            return
        }
        val targets = loadTodayTargets(context, now)
        val snapshot = ClassLiveState.snapshot(context)
        val current = ClassLivePlan.currentAt(targets, now)
        val upcoming = ClassLivePlan.nextUpcoming(targets, now)

        when {
            current != null -> {
                val sameKey = snapshot?.target?.key == current.key
                val keepStarted = snapshot != null && sameKey &&
                    snapshot.stage == ClassLiveStage.STARTED &&
                    now < current.startAt + ClassLivePlan.STARTED_VISIBLE_MS
                if (!keepStarted) {
                    if (sameKey) {
                        ClassLiveState.updateStage(context, ClassLiveStage.IN_CLASS)
                    } else {
                        ClassLiveState.save(context, current, ClassLiveStage.IN_CLASS)
                    }
                    ClassLiveNotifications.cancelCountdown(context)
                    ClassLiveNotifications.cancelStarted(context)
                    ClassLiveNotifications.showInClass(context, current, now)
                }
            }

            upcoming != null && now >= upcoming.triggerAt -> {
                if (snapshot?.target?.key != upcoming.key) {
                    ClassLiveState.save(context, upcoming, ClassLiveStage.COUNTDOWN)
                } else {
                    ClassLiveState.updateStage(context, ClassLiveStage.COUNTDOWN)
                }
                ClassLiveNotifications.cancelStarted(context)
                ClassLiveNotifications.cancelInClass(context)
                alertOnce(context, upcoming, now)
                ClassLiveNotifications.showCountdown(context, upcoming, now)
            }

            else -> {
                val snap = snapshot
                if (snap != null &&
                    (snap.target.endAt <= now ||
                        (current?.key != snap.target.key && upcoming?.key != snap.target.key))
                ) {
                    ClassLiveNotifications.cancelAllLive(context)
                    ClassLiveState.clear(context)
                }
            }
        }

        scheduleBoundaries(context, targets, now)
        scheduleNextRefresh(context, targets, now)
    }

    /** 接收器统一入口：上课/下课走精确切换，其余动作走对账。 */
    suspend fun handleBoundary(context: Context, intent: Intent, now: Long = System.currentTimeMillis()) {
        when (intent.action) {
            ACTION_START -> {
                if (!isEnabled()) {
                    cancelEverything(context)
                    return
                }
                val intentTarget = targetFromIntent(intent)
                val target = intentTarget
                    ?: ClassLivePlan.currentAt(loadTodayTargets(context, now), now)
                if (target == null || now >= target.endAt) {
                    reconcile(context, now)
                    return
                }
                ClassLiveState.save(context, target, ClassLiveStage.STARTED)
                ClassLiveNotifications.cancelCountdown(context)
                ClassLiveNotifications.cancelInClass(context)
                ClassLiveNotifications.showStarted(context, target)
                // 顺手重排：包含本节 STARTED_END 闹钟，保证 15 秒后切换到课中进度；
                // 即使这次重排漏了，分钟对账链也会在窗口后补上切换。
                val targets = loadTodayTargets(context, now)
                scheduleBoundaries(context, targets, now)
                scheduleNextRefresh(context, targets, now)
            }

            ACTION_END -> {
                val intentTarget = targetFromIntent(intent)
                val snap = ClassLiveState.snapshot(context)
                if (snap != null && (intentTarget == null || snap.target.key == intentTarget.key)) {
                    ClassLiveNotifications.cancelAllLive(context)
                    ClassLiveState.clear(context)
                }
                reconcile(context, now)
            }

            else -> reconcile(context, now)
        }
    }

    /** 取消全部边界闹钟、刷新链与常驻通知并清状态（关开关/全关/解绑后调用）。 */
    fun cancelEverything(context: Context) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        ALL_ACTIONS.forEach { action ->
            ClassLiveState.scheduledCodes(context, action).forEach { code ->
                val pi = boundaryPendingIntent(context, action, code, forCancel = true)
                if (pi != null) runCatching { alarmManager.cancel(pi) }
            }
        }
        runCatching { alarmManager.cancel(refreshPendingIntent(context, forCancel = true)) }
        ClassLiveNotifications.cancelAllLive(context)
        ClassLiveState.clear(context)
        ClassLiveState.clearScheduledCodes(context)
    }

    private fun alertOnce(context: Context, target: ClassLiveTarget, now: Long) {
        // 与旧上课提醒共用去重记录：同课次只发一条系统提醒，边界闹钟与对账链都不重复。
        val firstTime = ClassReminderDedup.markFired(context, target.key)
        if (!firstTime) return
        val minutes = ClassLivePlan.minutesToStart(target, now)
        val title = if (minutes <= 0) "上课提醒" else "距上课 $minutes 分钟"
        val text = listOfNotNull(
            target.name.takeIf { it.isNotBlank() },
            target.location.takeIf { it.isNotBlank() },
            target.startText.takeIf { it.isNotBlank() }?.let { "$it 开始" },
        ).joinToString(" · ")
        UnionNotifications.notify(
            context = context,
            id = target.key.hashCode(),
            title = title,
            text = text,
            deepLink = Screen.Timetable.route,
            urgent = minutes <= 5,
        )
    }

    // ---- 今日课次 ----
    // 与今天页/桌面组件同一口径：当前学期优先，猜测学期兜底；浏览学期不参与。

    private suspend fun loadTodayTargets(context: Context, now: Long): List<ClassLiveTarget> {
        val settings = ServiceLocator.settings
        val semesterDm = settings.currentSemesterDm.first()
            .ifBlank { SemesterCalc.guessSemesterDm(now) }
        val week = SemesterCalc.currentWeek(semesterDm, settings.firstWeekStart.first(), now)
        val data = ServiceLocator.entities
            .read("jw.timetable.$semesterDm.w$week", TimetableData.serializer())
            ?.data
            ?: return emptyList()
        val config = TimetableScheduleConfig.fromStored(
            settings.timetableJLate.first(),
            settings.timetableFallbackGroup.first(),
        )
        val lead = settings.remindClassLead.first().coerceIn(1, 60)
        val cells = data.days.firstOrNull { it.day == SemesterCalc.dayOfWeek(now) }?.cells.orEmpty()
        return ClassLivePlan.targets(cells, config, now, lead, semesterDm, week)
    }

    // ---- 边界闹钟排程 ----

    private fun scheduleBoundaries(context: Context, targets: List<ClassLiveTarget>, now: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        cancelScheduledBoundaries(context, alarmManager)

        val codesByAction = mutableMapOf<String, MutableSet<Int>>()
        fun record(action: String, code: Int) {
            codesByAction.getOrPut(action) { mutableSetOf() }.add(code)
        }

        targets.filter { it.endAt > now }.forEach { target ->
            if (target.triggerAt > now) {
                val code = requestCode(target.key, ACTION_TRIGGER)
                val pi = boundaryPendingIntent(context, ACTION_TRIGGER, code, target)
                if (pi != null && setCourseBoundaryAlarm(alarmManager, target.triggerAt, pi)) {
                    record(ACTION_TRIGGER, code)
                }
            }
            if (target.startAt > now) {
                val code = requestCode(target.key, ACTION_START)
                val pi = boundaryPendingIntent(context, ACTION_START, code, target)
                if (pi != null && setCourseBoundaryAlarm(alarmManager, target.startAt, pi)) {
                    record(ACTION_START, code)
                }
            }
            val startedEndAt = target.startAt + ClassLivePlan.STARTED_VISIBLE_MS
            if (startedEndAt > now) {
                val code = requestCode(target.key, ACTION_STARTED_END)
                val pi = boundaryPendingIntent(context, ACTION_STARTED_END, code, target)
                if (pi != null && setExactOrInexactAlarm(alarmManager, startedEndAt, pi)) {
                    record(ACTION_STARTED_END, code)
                }
            }
            val code = requestCode(target.key, ACTION_END)
            val pi = boundaryPendingIntent(context, ACTION_END, code, target)
            if (pi != null && setCourseBoundaryAlarm(alarmManager, target.endAt, pi)) {
                record(ACTION_END, code)
            }
        }
        ClassLiveState.saveScheduledCodes(context, codesByAction)
    }

    private fun cancelScheduledBoundaries(context: Context, alarmManager: AlarmManager) {
        ALL_ACTIONS.forEach { action ->
            ClassLiveState.scheduledCodes(context, action).forEach { code ->
                val pi = boundaryPendingIntent(context, action, code, forCancel = true)
                if (pi != null) runCatching { alarmManager.cancel(pi) }
            }
        }
    }

    /** 课表边界：优先 setAlarmClock（免 Doze 配额），失败降级普通 RTC_WAKEUP。 */
    private fun setCourseBoundaryAlarm(
        alarmManager: AlarmManager,
        triggerAt: Long,
        pendingIntent: PendingIntent,
    ): Boolean {
        if (canScheduleExactAlarms(alarmManager)) {
            try {
                alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt, null), pendingIntent)
                return true
            } catch (_: SecurityException) {
                // 授权被撤销等：落到下面降级
            } catch (_: Exception) {
                // 落到下面降级
            }
        }
        return runCatching {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            true
        }.getOrDefault(false)
    }

    /** 刷新链/已上课闪现结束：精确但不显示闹钟图标；无权限降级非精确，仍会触发应急对账。 */
    private fun setExactOrInexactAlarm(
        alarmManager: AlarmManager,
        triggerAt: Long,
        pendingIntent: PendingIntent,
    ): Boolean {
        if (canScheduleExactAlarms(alarmManager)) {
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                return true
            } catch (_: SecurityException) {
                // 落到下面降级
            } catch (_: Exception) {
                // 落到下面降级
            }
        }
        return runCatching {
            alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            true
        }.getOrDefault(false)
    }

    private fun scheduleNextRefresh(context: Context, targets: List<ClassLiveTarget>, now: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val snapshot = ClassLiveState.snapshot(context)
        val inClassEndAt = snapshot
            ?.takeIf { it.stage == ClassLiveStage.IN_CLASS }
            ?.target?.endAt
        val countdownActive = snapshot?.stage == ClassLiveStage.COUNTDOWN
        val triggerAt = ClassLivePlan.nextRefreshAt(now, targets, inClassEndAt, countdownActive)
        val pi = refreshPendingIntent(context, forCancel = false)
        runCatching { alarmManager.cancel(pi) }
        setExactOrInexactAlarm(alarmManager, triggerAt, pi)
    }

    // ---- 精确闹钟授权 ----

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return false
        return canScheduleExactAlarms(alarmManager)
    }

    private fun canScheduleExactAlarms(alarmManager: AlarmManager): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return runCatching { alarmManager.canScheduleExactAlarms() }.getOrDefault(false)
    }

    /** 打开系统「闹钟和提醒」授权页；拉不起时退回应用详情页。 */
    fun openExactAlarmSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val packageUri = ("package:" + context.packageName).toUri()
        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { context.startActivity(intent) }.isSuccess) return true
        val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(fallback) }.isSuccess
    }

    // ---- PendingIntent 构造 ----

    private fun requestCode(key: String, action: String): Int {
        var code = key.hashCode()
        code = 31 * code + action.hashCode()
        val masked = code and 0x3fffffff
        return if (masked == 0) 1 else masked
    }

    private fun boundaryPendingIntent(
        context: Context,
        action: String,
        requestCode: Int,
        target: ClassLiveTarget? = null,
        forCancel: Boolean = false,
    ): PendingIntent? {
        val intent = Intent(context, ClassLiveAlarmReceiver::class.java).apply {
            this.action = action
            if (target != null) {
                putExtra(EXTRA_KEY, target.key)
                putExtra(EXTRA_NAME, target.name)
                putExtra(EXTRA_LOCATION, target.location)
                putExtra(EXTRA_SECTIONS, target.sectionsText)
                putExtra(EXTRA_START_TEXT, target.startText)
                putExtra(EXTRA_END_TEXT, target.endText)
                putExtra(EXTRA_START_AT, target.startAt)
                putExtra(EXTRA_END_AT, target.endAt)
                putExtra(EXTRA_TRIGGER_AT, target.triggerAt)
            }
        }
        val flags = if (forCancel) {
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        }
        return runCatching { PendingIntent.getBroadcast(context, requestCode, intent, flags) }
            .getOrNull()
    }

    private fun refreshPendingIntent(context: Context, forCancel: Boolean): PendingIntent {
        val intent = Intent(context, ClassLiveAlarmReceiver::class.java).apply {
            action = ACTION_REFRESH
        }
        val flags = if (forCancel) {
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        }
        return PendingIntent.getBroadcast(context, REFRESH_REQUEST_CODE, intent, flags)
    }

    private fun targetFromIntent(intent: Intent): ClassLiveTarget? {
        val key = intent.getStringExtra(EXTRA_KEY).orEmpty()
        val startAt = intent.getLongExtra(EXTRA_START_AT, 0L)
        if (key.isBlank() || startAt <= 0L) return null
        return ClassLiveTarget(
            key = key,
            name = intent.getStringExtra(EXTRA_NAME).orEmpty(),
            location = intent.getStringExtra(EXTRA_LOCATION).orEmpty(),
            sectionsText = intent.getStringExtra(EXTRA_SECTIONS).orEmpty(),
            startText = intent.getStringExtra(EXTRA_START_TEXT).orEmpty(),
            endText = intent.getStringExtra(EXTRA_END_TEXT).orEmpty(),
            startAt = startAt,
            endAt = intent.getLongExtra(EXTRA_END_AT, 0L),
            triggerAt = intent.getLongExtra(EXTRA_TRIGGER_AT, 0L),
        )
    }
}
