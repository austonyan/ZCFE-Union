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

    /** 上游 roomverify 固定为 `<zoneid>-<buildid>--<floorid>-<roomid>`；bindroom 成功响应可能不带该字段。 */
    val derivedRoomVerify: String get() = "${zone.id}-${build.id}--${floor.id}-${room.id}"

    /** 只允许完整路径 ID 或同格式 roomverify 精确匹配，绝不使用显示名称或子串推断写成功。 */
    fun matches(candidate: ElectricRoom): Boolean = candidate.roomVerify == derivedRoomVerify ||
        (candidate.zoneId == zone.id && candidate.buildingId == build.id &&
            candidate.floorId == floor.id && candidate.roomNum == room.id)
}

sealed interface ElectricBindResult {
    data class Complete(val room: ElectricRoom) : ElectricBindResult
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
