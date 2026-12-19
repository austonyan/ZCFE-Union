package com.union.campus.data.store

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.union.campus.core.AppJson
import com.union.campus.domain.ElectricLowState
import com.union.campus.domain.LowElectricMode
import com.union.campus.domain.LowElectricSettings
import com.union.campus.domain.ThemePreferences
import com.union.campus.domain.ShowerLastBooking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
private val Context.dataStore by preferencesDataStore(name = "union_settings")

@Serializable
data class RecentClassTimetable(
    val code: String,
    val name: String,
    val gradeYear: String,
)

/** 班级课表最近查询：以班级代码为唯一标识，最新查询置顶。 */
object ClassTimetableHistory {
    fun merge(
        existing: List<RecentClassTimetable>,
        entry: RecentClassTimetable,
        cap: Int = 10,
    ): List<RecentClassTimetable> =
        (listOf(entry) + existing).distinctBy { it.code }.take(cap.coerceAtLeast(0))
}

/**
 * 全局设置（DataStore）。所有开关/阈值/引导状态都持久化，重启保留。
 */
interface ElectricRoomSettings {
    val lastElectricRoom: Flow<String>
    suspend fun setLastElectricRoom(value: String)
}

class SettingsStore(private val context: Context) : ElectricRoomSettings {

    private val json = AppJson.instance
    private val recentClassesSerializer = ListSerializer(RecentClassTimetable.serializer())

    private object K {
        val onboardingDone = booleanPreferencesKey("onboarding_done")
        val boundDone = booleanPreferencesKey("bind_done")
        val remindEnabled = booleanPreferencesKey("remind_enabled")
        val remindClass = booleanPreferencesKey("remind_class")
        val remindClassLive = booleanPreferencesKey("remind_class_live")
        val remindClassLead = intPreferencesKey("remind_class_lead")
        val remindExam = booleanPreferencesKey("remind_exam")
        val remindAcademicProgress = booleanPreferencesKey("remind_academic_progress")
        val remindLowElectric = booleanPreferencesKey("remind_low_electric")
        val lowElectricThreshold = intPreferencesKey("low_electric_threshold")
        val lowElectricMode = stringPreferencesKey("low_electric_mode")
        val lowElectricDaysThreshold = intPreferencesKey("low_electric_days_threshold")
        val remindEvaluation = booleanPreferencesKey("remind_evaluation")
        val remindShowerQueue = booleanPreferencesKey("remind_shower_queue")
        val remindXxtHomework = booleanPreferencesKey("remind_xxt_homework")
        val remindXxtNotice = booleanPreferencesKey("remind_xxt_notice")
        val remindJwNotice = booleanPreferencesKey("remind_jw_notice")
        val remindGradeUpdate = booleanPreferencesKey("remind_grade_update")
        val biometricUnlock = booleanPreferencesKey("biometric_unlock")
        val autoLock = booleanPreferencesKey("auto_lock")
        val autoLockMinutes = intPreferencesKey("auto_lock_minutes")
        val screenshotBlock = booleanPreferencesKey("screenshot_block")
        val firstWeekStart = longPreferencesKey("first_week_start")
        val currentSemesterDm = stringPreferencesKey("current_semester_dm")
        val timetableJLate = booleanPreferencesKey("timetable_j_late") // true=J1–J6 10:40；false=10:20
        val timetableFallbackGroup = intPreferencesKey("timetable_fallback_group") // 1=J1–J6 2=S1–S6、J7
        val lastShowerArea = stringPreferencesKey("last_shower_area")
        val lastShowerBuilding = stringPreferencesKey("last_shower_building")
        val lastShowerOrgArea = stringPreferencesKey("last_shower_org_area")
        val lastShowerOrgId = stringPreferencesKey("last_shower_org_id")
        val lastShowerBuildingId = stringPreferencesKey("last_shower_building_id")
        val lastShowerAreaId = stringPreferencesKey("last_shower_area_id")
        val lastShowerDeviceUuid = stringPreferencesKey("last_shower_device_uuid")
        val lastShowerDeviceName = stringPreferencesKey("last_shower_device_name")
        val lastShowerDeviceOrgId = stringPreferencesKey("last_shower_device_org_id")
        val lastShowerDeviceOrgAreaId = stringPreferencesKey("last_shower_device_org_area_id")
        val lastShowerDeviceBuildingId = stringPreferencesKey("last_shower_device_building_id")
        val lastShowerDeviceBuildingName = stringPreferencesKey("last_shower_device_building_name")
        val lastShowerDeviceAreaId = stringPreferencesKey("last_shower_device_area_id")
        val lastShowerDeviceAreaName = stringPreferencesKey("last_shower_device_area_name")
        val lastShowerDeviceSavedAt = longPreferencesKey("last_shower_device_saved_at")
        val lastElectricRoom = stringPreferencesKey("last_electric_room")
        val keepScreenOn = booleanPreferencesKey("keep_screen_on")
        val themeMode = stringPreferencesKey("theme_mode") // system/light/dark
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val themeColorPreset = stringPreferencesKey("theme_color_preset") // teal/blue/...
        val timetableSemesterDm = stringPreferencesKey("timetable_semester_dm")
        val recentClasses = stringPreferencesKey("recent_classes")
        val autoUpdateCheckEnabled = booleanPreferencesKey("auto_update_check_enabled")
        val autoUpdateCheckIntervalHours = intPreferencesKey("auto_update_check_interval_hours")
        val lastUpdateCheckAt = longPreferencesKey("last_update_check_at")
        val lastNotifiedUpdateVersion = stringPreferencesKey("last_notified_update_version")
    }

    companion object {
        /** 同一份偏好快照读取模式和两个阈值。旧版只有度数键，读取时无需写回。 */
        internal fun readLowElectricSettings(prefs: Preferences) = LowElectricSettings(
            mode = LowElectricMode.entries.firstOrNull { it.key == prefs[K.lowElectricMode] } ?: LowElectricMode.KWH,
            kwhThreshold = ElectricLowState.threshold(prefs[K.lowElectricThreshold] ?: ElectricLowState.DefaultThreshold),
            daysThreshold = LowElectricSettings.normalizeDays(prefs[K.lowElectricDaysThreshold]),
        )
    }

    val onboardingDone: Flow<Boolean> = context.dataStore.data.map { it[K.onboardingDone] ?: false }
    val boundDone: Flow<Boolean> = context.dataStore.data.map { it[K.boundDone] ?: false }
    val remindEnabled: Flow<Boolean> = context.dataStore.data.map { it[K.remindEnabled] ?: true }
    val remindClass: Flow<Boolean> = context.dataStore.data.map { it[K.remindClass] ?: true }
    val remindClassLive: Flow<Boolean> = context.dataStore.data.map { it[K.remindClassLive] ?: true }
    val remindClassLead: Flow<Int> = context.dataStore.data.map { it[K.remindClassLead] ?: 10 }
    val remindExam: Flow<Boolean> = context.dataStore.data.map { it[K.remindExam] ?: true }
    val remindAcademicProgress: Flow<Boolean> = context.dataStore.data.map { it[K.remindAcademicProgress] ?: true }
    val remindLowElectric: Flow<Boolean> = context.dataStore.data.map { it[K.remindLowElectric] ?: true }
    val lowElectricSettings: Flow<LowElectricSettings> = context.dataStore.data.map { readLowElectricSettings(it) }
    val lowElectricThreshold: Flow<Int> = lowElectricSettings.map { it.kwhThreshold }
    val remindEvaluation: Flow<Boolean> = context.dataStore.data.map { it[K.remindEvaluation] ?: true }
    val remindShowerQueue: Flow<Boolean> = context.dataStore.data.map { it[K.remindShowerQueue] ?: true }
    val remindXxtHomework: Flow<Boolean> = context.dataStore.data.map { it[K.remindXxtHomework] ?: true }
    val remindXxtNotice: Flow<Boolean> = context.dataStore.data.map { it[K.remindXxtNotice] ?: true }
    val remindJwNotice: Flow<Boolean> = context.dataStore.data.map { it[K.remindJwNotice] ?: true }
    val remindGradeUpdate: Flow<Boolean> = context.dataStore.data.map { it[K.remindGradeUpdate] ?: true }
    val biometricUnlock: Flow<Boolean> = context.dataStore.data.map { it[K.biometricUnlock] ?: false }
    val autoLock: Flow<Boolean> = context.dataStore.data.map { it[K.autoLock] ?: true }
    val autoLockMinutes: Flow<Int> = context.dataStore.data.map { it[K.autoLockMinutes] ?: 5 }
    val screenshotBlock: Flow<Boolean> = context.dataStore.data.map { it[K.screenshotBlock] ?: false }
    val firstWeekStart: Flow<Long> = context.dataStore.data.map { it[K.firstWeekStart] ?: 0L }
    val currentSemesterDm: Flow<String> = context.dataStore.data.map { it[K.currentSemesterDm] ?: "" }
    val timetableJLate: Flow<Boolean> = context.dataStore.data.map { it[K.timetableJLate] ?: true }
    val timetableFallbackGroup: Flow<Int> = context.dataStore.data.map { it[K.timetableFallbackGroup] ?: 1 }
    val lastShowerArea: Flow<String> = context.dataStore.data.map { it[K.lastShowerArea] ?: "" }
    val lastShowerBuilding: Flow<String> = context.dataStore.data.map { it[K.lastShowerBuilding] ?: "" }
    val lastShowerOrgArea: Flow<String> = context.dataStore.data.map { it[K.lastShowerOrgArea] ?: "" }
    val lastShowerOrgId: Flow<String> = context.dataStore.data.map { it[K.lastShowerOrgId] ?: "" }
    val lastShowerBuildingId: Flow<String> = context.dataStore.data.map { it[K.lastShowerBuildingId] ?: "" }
    val lastShowerAreaId: Flow<String> = context.dataStore.data.map { it[K.lastShowerAreaId] ?: "" }

    /** 上次成功预约的设备与位置；未预约过时为 null。 */
    val lastShowerBooking: Flow<ShowerLastBooking?> = context.dataStore.data.map { p ->
        val uuid = p[K.lastShowerDeviceUuid].orEmpty()
        if (uuid.isBlank()) {
            null
        } else {
            ShowerLastBooking(
                deviceUuid = uuid,
                deviceName = p[K.lastShowerDeviceName].orEmpty(),
                orgId = p[K.lastShowerDeviceOrgId].orEmpty(),
                orgAreaId = p[K.lastShowerDeviceOrgAreaId].orEmpty(),
                buildingId = p[K.lastShowerDeviceBuildingId].orEmpty(),
                buildingName = p[K.lastShowerDeviceBuildingName].orEmpty(),
                areaId = p[K.lastShowerDeviceAreaId].orEmpty(),
                areaName = p[K.lastShowerDeviceAreaName].orEmpty(),
                savedAt = p[K.lastShowerDeviceSavedAt] ?: 0L,
            )
        }
    }
    override val lastElectricRoom: Flow<String> = context.dataStore.data.map { it[K.lastElectricRoom] ?: "" }
    val keepScreenOn: Flow<Boolean> = context.dataStore.data.map { it[K.keepScreenOn] ?: true }
    val themeMode: Flow<String> = context.dataStore.data.map { it[K.themeMode] ?: "system" }
    val dynamicColor: Flow<Boolean> = context.dataStore.data.map { it[K.dynamicColor] ?: false }
    val themeColorPreset: Flow<String> = context.dataStore.data.map { it[K.themeColorPreset] ?: "teal" }
    val timetableSemesterDm: Flow<String> = context.dataStore.data.map { it[K.timetableSemesterDm] ?: "" }
    val recentClasses: Flow<List<RecentClassTimetable>> = context.dataStore.data.map {
        decodeRecentClasses(it[K.recentClasses])
    }

    // 自动检查更新：默认开启、每 24 小时一次；间隔只允许 6/12/24/72，非法值在读取时归一为 24。
    val autoUpdateCheckEnabled: Flow<Boolean> = context.dataStore.data.map { it[K.autoUpdateCheckEnabled] ?: true }
    val autoUpdateCheckIntervalHours: Flow<Int> = context.dataStore.data.map {
        com.union.campus.data.remote.update.normalizeUpdateIntervalHours(it[K.autoUpdateCheckIntervalHours] ?: 24)
    }
    val lastUpdateCheckAt: Flow<Long> = context.dataStore.data.map { it[K.lastUpdateCheckAt] ?: 0L }
    val lastNotifiedUpdateVersion: Flow<String> = context.dataStore.data.map {
        it[K.lastNotifiedUpdateVersion] ?: ""
    }

    suspend fun setOnboardingDone() = context.dataStore.edit { it[K.onboardingDone] = true }
    suspend fun setBoundDone(done: Boolean) = context.dataStore.edit { it[K.boundDone] = done }
    suspend fun setRemindEnabled(v: Boolean) = context.dataStore.edit { it[K.remindEnabled] = v }
    suspend fun setRemindClass(v: Boolean) = context.dataStore.edit { it[K.remindClass] = v }
    suspend fun setRemindClassLive(v: Boolean) = context.dataStore.edit { it[K.remindClassLive] = v }
    suspend fun setRemindClassLead(v: Int) = context.dataStore.edit { it[K.remindClassLead] = v }
    suspend fun setRemindExam(v: Boolean) = context.dataStore.edit { it[K.remindExam] = v }
    suspend fun setRemindAcademicProgress(v: Boolean) = context.dataStore.edit { it[K.remindAcademicProgress] = v }
    suspend fun setRemindLowElectric(v: Boolean) = context.dataStore.edit { it[K.remindLowElectric] = v }
    suspend fun setLowElectricThreshold(v: Int) = context.dataStore.edit { it[K.lowElectricThreshold] = ElectricLowState.threshold(v) }
    suspend fun setLowElectricMode(mode: LowElectricMode) = context.dataStore.edit { it[K.lowElectricMode] = mode.key }
    suspend fun setLowElectricDaysThreshold(v: Int) = context.dataStore.edit {
        it[K.lowElectricDaysThreshold] = LowElectricSettings.normalizeDays(v)
    }
    suspend fun setRemindEvaluation(v: Boolean) = context.dataStore.edit { it[K.remindEvaluation] = v }
    suspend fun setRemindShowerQueue(v: Boolean) = context.dataStore.edit { it[K.remindShowerQueue] = v }
    suspend fun setRemindXxtHomework(v: Boolean) = context.dataStore.edit { it[K.remindXxtHomework] = v }
    suspend fun setRemindXxtNotice(v: Boolean) = context.dataStore.edit { it[K.remindXxtNotice] = v }
    suspend fun setRemindJwNotice(v: Boolean) = context.dataStore.edit { it[K.remindJwNotice] = v }
    suspend fun setRemindGradeUpdate(v: Boolean) = context.dataStore.edit { it[K.remindGradeUpdate] = v }

    /** 恢复提醒默认值：一次性写入，成功后界面才提示，避免逐项异步写造成半恢复状态。 */
    suspend fun restoreReminderDefaults() = context.dataStore.edit {
        it[K.remindEnabled] = true
        it[K.remindClass] = true
        it[K.remindClassLive] = true
        it[K.remindClassLead] = 10
        it[K.remindExam] = true
        it[K.remindAcademicProgress] = true
        it[K.remindLowElectric] = true
        it[K.lowElectricThreshold] = ElectricLowState.DefaultThreshold
        it[K.lowElectricMode] = LowElectricMode.KWH.key
        it[K.lowElectricDaysThreshold] = LowElectricSettings.DefaultDays
        it[K.remindEvaluation] = true
        it[K.remindXxtHomework] = true
        it[K.remindXxtNotice] = true
        it[K.remindJwNotice] = true
        it[K.remindGradeUpdate] = true
        it[K.remindShowerQueue] = true
    }
    suspend fun setBiometricUnlock(v: Boolean) = context.dataStore.edit { it[K.biometricUnlock] = v }
    suspend fun setAutoLock(v: Boolean) = context.dataStore.edit { it[K.autoLock] = v }
    suspend fun setAutoLockMinutes(v: Int) = context.dataStore.edit { it[K.autoLockMinutes] = v }
    suspend fun setScreenshotBlock(v: Boolean) = context.dataStore.edit { it[K.screenshotBlock] = v }
    suspend fun setFirstWeekStart(ms: Long) = context.dataStore.edit { it[K.firstWeekStart] = ms }
    suspend fun setCurrentSemesterDm(v: String) = context.dataStore.edit { it[K.currentSemesterDm] = v }
    suspend fun setTimetableJLate(v: Boolean) = context.dataStore.edit { it[K.timetableJLate] = v }
    suspend fun setTimetableFallbackGroup(v: Int) = context.dataStore.edit { it[K.timetableFallbackGroup] = v }

    /** 保存完整的洗浴选择：学校 / 校区 / 楼栋 / 区域。 */
    suspend fun setShowerSelection(
        orgId: String,
        orgAreaId: String,
        buildingId: String,
        buildingName: String,
        areaId: String,
        areaName: String,
    ) = context.dataStore.edit {
        it[K.lastShowerOrgId] = orgId
        it[K.lastShowerOrgArea] = orgAreaId
        it[K.lastShowerBuildingId] = buildingId
        it[K.lastShowerBuilding] = buildingName
        it[K.lastShowerAreaId] = areaId
        it[K.lastShowerArea] = areaName
    }

    /** 记录上次成功预约的设备与位置，供「再来一次」快捷入口复用。 */
    suspend fun setLastShowerBooking(booking: ShowerLastBooking) = context.dataStore.edit {
        it[K.lastShowerDeviceUuid] = booking.deviceUuid
        it[K.lastShowerDeviceName] = booking.deviceName
        it[K.lastShowerDeviceOrgId] = booking.orgId
        it[K.lastShowerDeviceOrgAreaId] = booking.orgAreaId
        it[K.lastShowerDeviceBuildingId] = booking.buildingId
        it[K.lastShowerDeviceBuildingName] = booking.buildingName
        it[K.lastShowerDeviceAreaId] = booking.areaId
        it[K.lastShowerDeviceAreaName] = booking.areaName
        it[K.lastShowerDeviceSavedAt] = booking.savedAt
    }
    override suspend fun setLastElectricRoom(value: String) {
        context.dataStore.edit { it[K.lastElectricRoom] = value }
    }
    suspend fun setKeepScreenOn(v: Boolean) = context.dataStore.edit { it[K.keepScreenOn] = v }
    suspend fun setThemeMode(v: String) = context.dataStore.edit {
        it[K.themeMode] = ThemePreferences.resolveMode(v)
    }
    suspend fun setDynamicColor(v: Boolean) = context.dataStore.edit { it[K.dynamicColor] = v }
    suspend fun setThemeColorPreset(v: String) = context.dataStore.edit {
        // 读取原始旧值不回写；只有主动选择的新写入才在这里按白名单归一。
        it[K.themeColorPreset] = ThemePreferences.normalizePresetWrite(v)
    }
    suspend fun setTimetableSemesterDm(v: String) = context.dataStore.edit { it[K.timetableSemesterDm] = v }

    suspend fun setAutoUpdateCheckEnabled(v: Boolean) = context.dataStore.edit { it[K.autoUpdateCheckEnabled] = v }

    /** 写前按白名单归一：界面/调用点传非法值时也只会落成 24 小时。 */
    suspend fun setAutoUpdateCheckIntervalHours(v: Int) = context.dataStore.edit {
        it[K.autoUpdateCheckIntervalHours] = com.union.campus.data.remote.update.normalizeUpdateIntervalHours(v)
    }
    suspend fun setLastUpdateCheckAt(ms: Long) = context.dataStore.edit { it[K.lastUpdateCheckAt] = ms }
    suspend fun setLastNotifiedUpdateVersion(version: String) = context.dataStore.edit {
        it[K.lastNotifiedUpdateVersion] = version
    }

    /** 读取、合并和写回在同一次事务内完成，避免并发查询覆盖历史。 */
    suspend fun addRecentClass(entry: RecentClassTimetable) {
        context.dataStore.edit {
            val existing = decodeRecentClasses(it[K.recentClasses])
            it[K.recentClasses] = json.encodeToString(
                recentClassesSerializer,
                ClassTimetableHistory.merge(existing, entry),
            )
        }
    }

    private fun decodeRecentClasses(raw: String?): List<RecentClassTimetable> = try {
        raw?.let { json.decodeFromString(recentClassesSerializer, it) } ?: emptyList()
    } catch (_: Exception) {
        emptyList()
    }

    /** 清除全部设置（含引导与绑定标记），用于“清除全部数据”。 */
    suspend fun clearAll() = context.dataStore.edit { it.clear() }

    /** 一次性读取快照（引导流程用）。 */
    suspend fun snapshot(): Snapshot = Snapshot(
        onboardingDone = onboardingDone.first(),
        boundDone = boundDone.first(),
        biometricUnlock = biometricUnlock.first(),
        remindEnabled = remindEnabled.first(),
    )

    data class Snapshot(
        val onboardingDone: Boolean,
        val boundDone: Boolean,
        val biometricUnlock: Boolean,
        val remindEnabled: Boolean,
    )
}
