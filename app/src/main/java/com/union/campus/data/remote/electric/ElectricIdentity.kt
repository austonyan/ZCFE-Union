package com.union.campus.data.remote.electric

import com.union.campus.data.store.CredentialStore
import com.union.campus.domain.BindWizardNode
import com.union.campus.domain.ElectricRoom
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/** 沿用自由绑定前的带入顺序；已编辑的输入不被自动带入覆盖。 */
fun CredentialStore.Credentials.electricAccountPrefill(input: String = ""): String =
    input.ifBlank { jwStudentNo.ifBlank { electricAccount } }

fun CredentialStore.Credentials.hasConfirmedElectricRoom(): Boolean =
    electricAccount.isNotBlank() && electricSelectedRoom.isNotBlank()

fun CredentialStore.Credentials.electricSetupDescription(): String = when {
    electricPendingBindings.isNotEmpty() -> "绑定结果待核实，请只读核对"
    hasConfirmedElectricRoom() -> "房间已绑定"
    electricAccount.isNotBlank() -> "请选择绑定房间"
    else -> "未绑定"
}

/** 每次请求捕获电费账号与配置；与教务身份无关，客户端不持有可变 account。 */
@Serializable
data class ElectricRequestContext(
    val account: String,
    val customerCode: String = "7268",
    val command: String = "JBSWaterElecService",
    val generation: String = "",
    val configuredAccount: String = account,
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
