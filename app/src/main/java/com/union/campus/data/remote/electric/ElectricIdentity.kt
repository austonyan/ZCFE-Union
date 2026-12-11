package com.union.campus.data.remote.electric

import com.union.campus.data.store.CredentialStore
import com.union.campus.domain.BindWizardNode
import com.union.campus.domain.ElectricRoom
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** 本地可信主体证据；只能由教务 CAS 登录成功的落盘分支建立，不是电费上游鉴权。 */
@Serializable
data class ElectricVerifiedIdentity(
    val subject: String = "",
    val source: String = "",
    val verifiedAt: Long = 0L,
    val ruleVersion: Int = 0,
    val generation: String = "",
) {
    companion object {
        const val SOURCE = "jw_cas_login"
        const val RULE_VERSION = 1
    }
}

fun CredentialStore.Credentials.verifiedElectricIdentity(): ElectricVerifiedIdentity? =
    electricIdentity?.takeIf {
        it.subject.isNotBlank() && it.subject == jwStudentNo &&
            it.source == ElectricVerifiedIdentity.SOURCE && it.verifiedAt > 0 &&
            it.ruleVersion == ElectricVerifiedIdentity.RULE_VERSION && it.generation.isNotBlank()
    }

fun CredentialStore.Credentials.hasConfirmedElectricRoom(): Boolean = verifiedElectricIdentity()?.let {
    electricAccount == it.subject && electricSelectedRoom.isNotBlank()
} == true

fun CredentialStore.Credentials.electricSetupDescription(): String = when {
    verifiedElectricIdentity() == null -> "本人身份需校验，请重新登录教务"
    electricPendingBindings.any { it.snapshot.context.account == electricIdentity?.subject } -> "绑定结果待核实，请只读核对"
    hasConfirmedElectricRoom() -> "本人房间已确认"
    else -> "本人身份已校验，请选择绑定房间"
}

/** 每次请求捕获完整身份，客户端不再拥有可变 account。 */
@Serializable
data class ElectricRequestContext(
    val account: String,
    val customerCode: String = "7268",
    val command: String = "JBSWaterElecService",
    val generation: String = "",
)

@Serializable
data class ElectricBindSnapshot internal constructor(
    val requestId: String,
    val context: ElectricRequestContext,
    val zone: BindWizardNode,
    val build: BindWizardNode,
    val floor: BindWizardNode,
    val room: BindWizardNode,
) {
    val description: String get() = listOf(zone.name, build.name, floor.name, room.name).joinToString(" / ")

    /** 只允许完整路径 ID 精确匹配，绝不使用显示名称或子串推断写成功。 */
    fun matches(candidate: ElectricRoom): Boolean = candidate.zoneId == zone.id &&
        candidate.buildingId == build.id && candidate.floorId == floor.id && candidate.roomNum == room.id
}

/** 发写请求前先持久化；进程退出、响应丢失或本地保存失败后只能只读核对。 */
@Serializable
data class ElectricPendingBinding(
    val snapshot: ElectricBindSnapshot,
    val confirmedRoom: ElectricRoom? = null,
)

sealed interface ElectricBindResult {
    data class Complete(val room: ElectricRoom) : ElectricBindResult
    data class Pending(val description: String) : ElectricBindResult
    data object InProgress : ElectricBindResult
}

interface ElectricGateway {
    suspend fun request(
        context: ElectricRequestContext,
        cmd: String,
        extra: Map<String, String> = emptyMap(),
        write: Boolean = false,
    ): JsonObject
}
