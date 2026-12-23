package com.union.campus.data.repo

import com.union.campus.core.AppError
import com.union.campus.domain.ShowerReservation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.JsonObject

/** 账号变更和网络操作由仓库写锁串行化。倒计时不等待网络，只能释放它开始时的预约。 */
internal class ShowerReservations {
    private val confirmed = MutableStateFlow<ShowerReservation?>(null)
    private val message = MutableStateFlow<String?>(null)
    val current = confirmed.asStateFlow()
    val notice = message.asStateFlow()

    fun reset() {
        confirmed.value = null
        message.value = null
    }

    fun expire(expected: ShowerReservation, now: Long = System.currentTimeMillis()) {
        if (expected.expiresAt <= now && confirmed.compareAndSet(expected, null)) {
            message.value = "预约已到期，可核验后重新预约"
        }
    }

    suspend fun query(
        requested: String? = null,
        areaName: String = "",
        fetch: suspend () -> JsonObject?,
    ): ShowerReservation? {
        val state = try {
            fetch()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        val latest = parseShowerReservation(state)?.let {
            if (it.deviceUuid == requested && it.areaName.isBlank()) it.copy(areaName = areaName) else it
        }
        message.value = when {
            latest != null -> null
            requested != null -> "预约已提交，结果待确认，请勿重复预约"
            state == null -> "预约查询失败，请检查网络后重试"
            Parse.str(state, "userState").equals("normal", true) -> null
            Parse.str(state, "userState").equals("using", true) -> "设备使用中，请核对洗浴状态"
            Parse.str(state, "remainTime").toLongOrNull()?.let { it <= 0 } == true -> "预约已到期，可重新预约"
            else -> "预约状态待确认，请重试"
        }
        confirmed.value = latest
        return latest?.takeIf { requested == null || it.deviceUuid == requested }
    }

    suspend fun verifyStart(uuid: String, fetch: suspend () -> JsonObject?) {
        if (!canStartReservedShower(current.value, uuid)) {
            current.value?.let { expire(it) }
            throw AppError.Validation("请先核验当前设备的预约")
        }
        if (!canStartReservedShower(query(fetch = fetch), uuid)) {
            throw AppError.Validation(notice.value ?: "预约已失效或设备已变化，请重新核验")
        }
    }
}
