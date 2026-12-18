package com.union.campus.work

import android.content.Context
import androidx.core.content.edit
import com.union.campus.domain.ClassLiveTarget

/** 常驻所处阶段：课前倒计时 → 已上课 → 课中进度。 */
enum class ClassLiveStage { COUNTDOWN, STARTED, IN_CLASS }

/**
 * 常驻通知的状态快照：落盘保存当前课次与阶段。
 * 边界闹钟可能丢失/滞后，分钟对账链靠这份快照判断该切换、该收起还是该按原课次继续，
 * 不依赖进程存活。另存已排闹钟的请求码集合，供重排前按原 PendingIntent 身份逐个取消。
 */
object ClassLiveState {

    private const val PREFS = "union_class_live_state"

    private const val K_ACTIVE = "active"
    private const val K_KEY = "key"
    private const val K_NAME = "name"
    private const val K_LOCATION = "location"
    private const val K_SECTIONS = "sections"
    private const val K_START_TEXT = "start_text"
    private const val K_END_TEXT = "end_text"
    private const val K_START_AT = "start_at"
    private const val K_END_AT = "end_at"
    private const val K_TRIGGER_AT = "trigger_at"
    private const val K_STAGE = "stage"

    data class Snapshot(
        val target: ClassLiveTarget,
        val stage: ClassLiveStage,
    )

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun save(context: Context, target: ClassLiveTarget, stage: ClassLiveStage) {
        prefs(context).edit {
            putBoolean(K_ACTIVE, true)
            putString(K_KEY, target.key)
            putString(K_NAME, target.name)
            putString(K_LOCATION, target.location)
            putString(K_SECTIONS, target.sectionsText)
            putString(K_START_TEXT, target.startText)
            putString(K_END_TEXT, target.endText)
            putLong(K_START_AT, target.startAt)
            putLong(K_END_AT, target.endAt)
            putLong(K_TRIGGER_AT, target.triggerAt)
            putString(K_STAGE, stage.name)
        }
    }

    fun snapshot(context: Context): Snapshot? {
        val p = prefs(context)
        if (!p.getBoolean(K_ACTIVE, false)) return null
        val startAt = p.getLong(K_START_AT, 0L)
        if (startAt <= 0L) return null
        val stage = ClassLiveStage.entries.firstOrNull { it.name == p.getString(K_STAGE, "") }
            ?: ClassLiveStage.COUNTDOWN
        return Snapshot(
            target = ClassLiveTarget(
                key = p.getString(K_KEY, "").orEmpty(),
                name = p.getString(K_NAME, "").orEmpty(),
                location = p.getString(K_LOCATION, "").orEmpty(),
                sectionsText = p.getString(K_SECTIONS, "").orEmpty(),
                startText = p.getString(K_START_TEXT, "").orEmpty(),
                endText = p.getString(K_END_TEXT, "").orEmpty(),
                startAt = startAt,
                endAt = p.getLong(K_END_AT, 0L),
                triggerAt = p.getLong(K_TRIGGER_AT, 0L),
            ),
            stage = stage,
        )
    }

    fun updateStage(context: Context, stage: ClassLiveStage) {
        prefs(context).edit { putString(K_STAGE, stage.name) }
    }

    fun clear(context: Context) {
        // 只清课次状态，已排闹钟的请求码记录保留到下一次 cancelAll 时统一取消。
        prefs(context).edit {
            remove(K_ACTIVE)
            remove(K_KEY)
            remove(K_NAME)
            remove(K_LOCATION)
            remove(K_SECTIONS)
            remove(K_START_TEXT)
            remove(K_END_TEXT)
            remove(K_START_AT)
            remove(K_END_AT)
            remove(K_TRIGGER_AT)
            remove(K_STAGE)
        }
    }

    // ---- 已排边界闹钟请求码：重排前按「动作 + 请求码」重建同一 PendingIntent 取消 ----

    private fun scheduledKey(action: String) = "scheduled_codes_$action"

    fun saveScheduledCodes(context: Context, codesByAction: Map<String, Set<Int>>) {
        val p = prefs(context)
        p.edit {
            codesByAction.forEach { (action, codes) ->
                putStringSet(scheduledKey(action), codes.map { it.toString() }.toSet())
            }
        }
    }

    fun scheduledCodes(context: Context, action: String): Set<Int> =
        prefs(context).getStringSet(scheduledKey(action), emptySet()).orEmpty()
            .mapNotNull { it.toIntOrNull() }
            .toSet()

    fun clearScheduledCodes(context: Context) {
        val p = prefs(context)
        // 只删 scheduled_codes_* 前缀的键，不动上面的课次状态键。
        val staleKeys = p.all.keys.filter { it.startsWith("scheduled_codes_") }
        p.edit { staleKeys.forEach { remove(it) } }
    }
}
