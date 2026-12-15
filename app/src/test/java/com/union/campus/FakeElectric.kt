package com.union.campus

import com.union.campus.data.remote.electric.ElectricGateway
import com.union.campus.data.remote.electric.ElectricRequestContext
import com.union.campus.data.store.CredentialAccess
import com.union.campus.data.store.CredentialStore
import com.union.campus.data.store.ElectricRoomSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.json.JsonObject
import java.io.IOException
import java.time.LocalDate

/** 电费测试共享 fake：凭证 / 设置 / 网关与默认响应、房间 fixture。 */
class FakeElectricCredentials(var value: CredentialStore.Credentials) : CredentialAccess {
    var saves = 0
    var reject: (CredentialStore.Credentials) -> Boolean = { false }
    var rejectAfterSave: (CredentialStore.Credentials) -> Boolean = { false }

    override fun load() = value

    override fun save(credentials: CredentialStore.Credentials) {
        if (reject(credentials)) throw IOException("simulated local save failure")
        value = credentials
        saves++
        if (rejectAfterSave(credentials)) throw IOException("simulated write persisted but verification failed")
    }
}

class FakeElectricSettings : ElectricRoomSettings {
    override val lastElectricRoom = MutableStateFlow("")
    var fail = false

    override suspend fun setLastElectricRoom(value: String) {
        if (fail) throw IOException("settings disk unavailable")
        lastElectricRoom.value = value
    }
}

data class ElectricGatewayCall(
    val context: ElectricRequestContext,
    val cmd: String,
    val extra: Map<String, String>,
    val write: Boolean,
)

fun defaultElectricBody(call: ElectricGatewayCall): JsonObject = when (call.cmd) {
    "getzonelist" -> jsonObjectOf("""{"list":[{"id":"Z","name":"园区"}]}""")
    "getbuildlist" -> jsonObjectOf("""{"list":[{"id":"B","name":"楼栋"}]}""")
    "getfloorlist" -> jsonObjectOf("""{"list":[{"id":"F","name":"楼层"}]}""")
    "getroomnumlist" -> jsonObjectOf("""{"list":[{"id":"R","name":"房间"}]}""")
    "getbindroom" -> jsonObjectOf("""{"result":"0","existflag":"0"}""")
    else -> jsonObjectOf("{}")
}

fun electricBoundBody(verify: String, room: String = "R", name: String = "宿舍") = jsonObjectOf(
    """{"result":"0","existflag":"1","roomverify":"$verify","roomfullname":"$name","zoneid":"Z","buildid":"B","floorid":"F","roomnum":"$room"}""",
)

class FakeElectricGateway : ElectricGateway {
    val calls = mutableListOf<ElectricGatewayCall>()
    var handler: suspend (ElectricGatewayCall) -> JsonObject = ::defaultElectricBody
    var rooms = listOf("A", "B")
    var delay: suspend (ElectricRequestContext) -> Unit = { }
    var emptyBalance = false
    var failPrediction = false

    val writes get() = calls.count { it.write }

    fun count(cmd: String) = calls.count { it.cmd == cmd }

    /** 当前房间测试用的默认房间响应；rooms/emptyBalance/failPrediction 在 lambda 求值时读当前字段。 */
    fun roomFixtureHandler(): suspend (ElectricGatewayCall) -> JsonObject = { call ->
        when (call.cmd) {
            "getbindroom" -> jsonObjectOf(
                if (rooms.isEmpty()) {
                    """{"existflag":"0"}"""
                } else {
                    """{"existflag":"2","roomlist":[${rooms.joinToString(",") { """{"roomverify":"$it","roomfullname":"fixture $it"}""" }}]}"""
                },
            )
            "h5_getstuindexpage" -> if (emptyBalance) {
                jsonObjectOf("{}")
            } else {
                jsonObjectOf(
                    """{"modlist":[{"odd":"${if (call.extra["roomverify"] == "A") "100" else "19.9"}","price":"0.56","todayuse":"2"}]}""",
                )
            }
            "gettimeusedetail" -> {
                if (failPrediction) throw IOException("fake complete-day endpoint unavailable")
                val start = LocalDate.parse(call.extra.getValue("startdate"))
                val end = LocalDate.parse(call.extra.getValue("enddate"))
                val list = generateSequence(start) { it.plusDays(1) }
                    .takeWhile { it <= end }
                    .joinToString(",") { """{"date":"$it","use":"2"}""" }
                jsonObjectOf("""{"dayuselist":[$list],"sumuse":"14"}""")
            }
            else -> jsonObjectOf("{}")
        }
    }

    override suspend fun request(
        context: ElectricRequestContext,
        cmd: String,
        extra: Map<String, String>,
        write: Boolean,
    ): JsonObject {
        val call = ElectricGatewayCall(context.copy(), cmd, extra.toMap(), write)
        calls += call
        delay(context)
        return handler(call)
    }
}
