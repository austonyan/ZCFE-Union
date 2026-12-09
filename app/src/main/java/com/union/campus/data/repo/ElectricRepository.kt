package com.union.campus.data.repo

import com.union.campus.core.AccountCheck
import com.union.campus.core.AccountCheckState
import com.union.campus.core.AppError
import com.union.campus.core.toAccountCheck
import com.union.campus.data.remote.electric.ElectricClient
import com.union.campus.data.store.CacheTtl
import com.union.campus.data.store.CredentialStore
import com.union.campus.data.store.EntityStore
import com.union.campus.data.store.SettingsStore
import com.union.campus.domain.BindWizardNode
import com.union.campus.domain.ElectricBalance
import com.union.campus.domain.ElectricDayUse
import com.union.campus.domain.ElectricMonthUse
import com.union.campus.domain.ElectricRoom
import com.union.campus.domain.ElectricUsage
import com.union.campus.domain.ElectricUsageDay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 电费仓库：绑定房间（四级向导）、余额、用量、充值引导。
 */
class ElectricRepository constructor(
    private val client: ElectricClient,
    private val store: EntityStore,
    private val credentials: CredentialStore,
    private val settings: SettingsStore,
) {
    private val parse = Parse

    private val _sessionState = MutableStateFlow(SessionState.NOT_BOUND)
    val sessionState: StateFlow<SessionState> = _sessionState

    enum class SessionState { NOT_BOUND, VALID }

    fun restore() {
        val cred = credentials.load()
        if (cred.electricAccount.isNotBlank()) {
            client.account = cred.electricAccount
            client.customerCode = cred.electricCustomerCode
            client.command = cred.electricCommand
            _sessionState.value = SessionState.VALID
        } else {
            _sessionState.value = SessionState.NOT_BOUND
        }
    }

    fun isBound(): Boolean = credentials.load().electricAccount.isNotBlank()

    /** 绑定电费：学号固定当前用户（安全约束，power.md §4.3.2）。 */
    suspend fun bindAccount(account: String) {
        if (account.isBlank()) throw AppError.Validation("学号不能为空")
        val cred = credentials.load().copy(electricAccount = account)
        credentials.save(cred)
        client.account = account
        _sessionState.value = SessionState.VALID
    }

    suspend fun unbindAccount() {
        val cred = credentials.load().copy(electricAccount = "")
        credentials.save(cred)
        client.account = ""
        _sessionState.value = SessionState.NOT_BOUND
        store.removeByPrefix("electric.")
        settings.setLastElectricRoom("")
    }

    /** 电费体检：以已保存的学号为准，并区分未绑定、登录失效与网络/上游异常。 */
    suspend fun checkAccount(): AccountCheck {
        if (!isBound()) return AccountCheck(AccountCheckState.UNBOUND)
        // 进程恢复竞态时客户端可能还没拿到学号，按凭证补齐后再探测
        if (client.account.isBlank()) restore()
        return try {
            rooms()
            AccountCheck(AccountCheckState.OK)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            e.toAccountCheck()
        }
    }

    suspend fun probe(): Boolean = checkAccount().isOk

    // ---------------- 房间 ----------------

    /**
     * 已绑定房间。
     * existflag=1：单房间，房间信息在顶层（roomverify/roomfullname）；
     * existflag=2：多房间，房间在 roomlist[]；
     * existflag=0：未绑定。
     */
    suspend fun rooms(forceRefresh: Boolean = false): List<ElectricRoom> {
        val cacheKey = "electric.rooms.${client.account}"
        if (!forceRefresh) {
            store.read(cacheKey, ListSerializer(ElectricRoom.serializer()))?.let { return it.data }
        }
        val list = parseBoundRooms(client.getBindRooms())
        if (list.isNotEmpty()) {
            store.write(cacheKey, ListSerializer(ElectricRoom.serializer()), list)
        } else {
            store.remove(cacheKey)
        }
        return list
    }

    /**
     * 页面共享的选房入口：取房间列表并按 [pickElectricRoom] 解析出「当前房间」。
     *
     * 解析结果与设置里的 `lastElectricRoom` 不一致时（例如上次选中的房间已解绑，
     * 只能回退到剩下的第一间）立刻回写设置：电费首页指标、今天页速览、低电量待办
     * 和用量明细都靠这一条规则指向同一间房，不会出现「首页看 A、点进去是 B」。
     */
    suspend fun resolveRoom(forceRefresh: Boolean = false): ElectricRoom? {
        val list = rooms(forceRefresh)
        val last = settings.lastElectricRoom.first()
        val room = pickElectricRoom(list, last) ?: return null
        if (room.roomVerify != last) settings.setLastElectricRoom(room.roomVerify)
        return room
    }

    /** 绑定向导用：先按学号查询该账号已绑定的房间（不写入凭证/不改变客户端账号）。 */
    suspend fun boundRooms(account: String): List<ElectricRoom> {
        val a = account.trim()
        if (a.isBlank()) return emptyList()
        val list = parseBoundRooms(client.getBindRoomsFor(a))
        if (list.isNotEmpty()) {
            store.write("electric.rooms.$a", ListSerializer(ElectricRoom.serializer()), list)
        } else {
            store.remove("electric.rooms.$a")
        }
        return list
    }

    // ---------------- 余额 ----------------

    /**
     * 只读缓存：第一个已绑定房间（不打网络）。key 与 [rooms] 一致，凭 [client.account]
     * 拼出；进程冷启动时 Application 会先 restore()，学号已就位。没有缓存返回 null，
     * 供桌面小组件等「只渲染缓存」的场景使用。
     */
    fun cachedFirstRoom(): ElectricRoom? {
        val account = client.account
        if (account.isBlank()) return null
        return store.read(
            "electric.rooms.$account",
            ListSerializer(ElectricRoom.serializer()),
        )?.data?.firstOrNull()
    }

    /**
     * 只读缓存：房间最近一次余额（不打网络）。不看 TTL——小组件宁可展示带「更新时间」的
     * 旧值，也不每 10 分钟就翻脸成空态；完全没有缓存时返回 null，由调用方给「打开 App 同步」。
     */
    fun cachedBalance(roomVerify: String): ElectricBalance? {
        if (roomVerify.isBlank()) return null
        return store.read("electric.balance.$roomVerify", ElectricBalance.serializer())?.data
    }

    suspend fun balance(roomVerify: String, forceRefresh: Boolean = false): ElectricBalance? {
        val cacheKey = "electric.balance.$roomVerify"
        if (!forceRefresh) {
            store.read(cacheKey, ElectricBalance.serializer())?.let {
                if (fresh(it.updatedAt, CacheTtl.ELECTRIC_BALANCE)) return it.data
            }
        }
        val body = client.getIndexPage(roomVerify)
        val mod = selectElectricMod(body) ?: return null
        val weekList = parse.objects(mod["weekuselist"] as? kotlinx.serialization.json.JsonArray).map {
            ElectricDayUse(
                date = parse.str(it, "date", "daydate"),
                use = parse.str(it, "use", "dayuse"),
                weekday = parse.int(it, "weekday"),
            )
        }
        val monthList = parse.objects(mod["monthuselist"] as? kotlinx.serialization.json.JsonArray).map {
            ElectricMonthUse(
                yearMonth = parse.str(it, "yearmonth").replace('.', '-'),
                use = parse.str(it, "monthuse", "use"),
            )
        }
        val todayShort = SimpleDateFormat("MM-dd", Locale.CHINA).format(Date())
        val todayFull = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date())
        var todayUse = parse.str(mod, "todayuse", "todayUse").ifBlank {
            weekList.firstOrNull { it.date == todayShort || it.date == todayFull }?.use ?: ""
        }
        if (todayUse.isBlank()) {
            // 首页接口今天还没出数时，用本月明细补一次“今日用量”
            todayUse = runCatching {
                val monthBody = client.getUsageMonth(roomVerify, todayFull.take(7))
                parse.objects(monthBody["dayuselist"] as? kotlinx.serialization.json.JsonArray)
                    .firstOrNull { parse.str(it, "date") == todayFull }
                    ?.let { parse.str(it, "use", "dayuse") }
                    .orEmpty()
            }.getOrDefault("")
        }
        val data = ElectricBalance(
            roomVerify = roomVerify,
            fullName = parse.str(
                mod, "roomfullname", "room_full_name", "name",
            ).ifBlank { parse.str(body, "roomfullname", "room_full_name") }.ifBlank { roomVerify },
            kwh = parse.str(mod, "odd", "balance").ifBlank { parse.str(body, "odd", "balance") },
            price = parse.str(mod, "price"),
            todayUse = todayUse,
            weekUseList = weekList,
            monthUseList = monthList,
            lineStatus = parse.objects(mod["linestatus"] as? kotlinx.serialization.json.JsonArray)
                .map { parse.str(it, "desc", "status", "text") }
                .filter { it.isNotBlank() }
                .joinToString("；"),
            deviceName = parse.str(mod, "devicename", "device_name"),
            fetchedAt = System.currentTimeMillis(),
        )
        store.write(cacheKey, ElectricBalance.serializer(), data)
        return data
    }

    // ---------------- 用量 ----------------

    suspend fun usageRange(roomVerify: String, startDate: String, endDate: String): ElectricUsage {
        val body = client.getUsageRange(roomVerify, startDate, endDate)
        val days = parse.objects(body["dayuselist"] as? kotlinx.serialization.json.JsonArray).map {
            ElectricUsageDay(date = parse.str(it, "date"), use = parse.str(it, "use"))
        }.sortedBy { it.date }
        return ElectricUsage(
            roomVerify = roomVerify,
            total = parse.str(body, "sumuse", "sum"),
            days = days,
            kind = "range",
        )
    }

    suspend fun usageMonth(roomVerify: String, yearMonth: String): ElectricUsage {
        val body = client.getUsageMonth(roomVerify, yearMonth)
        val days = parse.objects(body["dayuselist"] as? kotlinx.serialization.json.JsonArray).map {
            ElectricUsageDay(date = parse.str(it, "date"), use = parse.str(it, "use"))
        }.sortedBy { it.date }
        return ElectricUsage(
            roomVerify = roomVerify,
            total = parse.str(body, "monthuse", "sum"),
            days = days,
            kind = "month",
        )
    }

    /** 每日余额曲线（近 N 天）。 */
    suspend fun dailyBalance(roomVerify: String, days: Int = 30): List<ElectricUsageDay> {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA)
        val end = fmt.format(Date())
        val start = fmt.format(Date(System.currentTimeMillis() - days.toLong() * 24 * 3600_000))
        val body = client.getStroomDay(roomVerify, start, end)
        val arr = body["datalist"] as? kotlinx.serialization.json.JsonArray ?: parse.array(body)
        return parse.objects(arr).map {
            ElectricUsageDay(
                date = parse.str(it, "statdate", "date"),
                use = parse.str(it, "dayuse", "use"),
                balance = parse.str(it, "odd", "balance"),
            )
        }.sortedBy { it.date }
    }

    // ---------------- 绑定向导 ----------------

    suspend fun zones(): List<BindWizardNode> {
        val body = client.getZoneList()
        return parse.objects(parse.array(body)).map {
            BindWizardNode(parse.str(it, "id", "zoneid"), parse.str(it, "name", "zone_name").ifBlank { "园区" })
        }
    }

    suspend fun builds(zoneId: String): List<BindWizardNode> {
        val body = client.getBuildList(zoneId)
        return parse.objects(parse.array(body)).map {
            BindWizardNode(parse.str(it, "id", "buildid"), parse.str(it, "name", "build_name").ifBlank { "楼栋" })
        }
    }

    suspend fun floors(buildId: String): List<BindWizardNode> {
        val body = client.getFloorList(buildId)
        return parse.objects(parse.array(body)).map {
            BindWizardNode(parse.str(it, "id", "floorid"), parse.str(it, "name", "floor_name").ifBlank { "楼层" })
        }
    }

    suspend fun roomNums(floorId: String): List<BindWizardNode> {
        val body = client.getRoomList(floorId)
        return parse.objects(parse.array(body)).map {
            BindWizardNode(
                parse.str(it, "id", "roomnum"),
                parse.str(it, "name", "roomnum_name", "roomnum").ifBlank { "房间" },
            )
        }
    }

    /** 绑定房间（写，不重试）。 */
    suspend fun bindRoom(zoneId: String, buildId: String, floorId: String, roomNum: String): ElectricRoom {
        val body = client.bindRoom(zoneId, buildId, floorId, roomNum)
        store.removeByPrefix("electric.rooms")
        return ElectricRoom(
            roomVerify = parse.str(body, "roomverify"),
            fullName = parse.str(body, "roomfullname").ifBlank { parse.str(body, "roomverify") },
            zoneId = zoneId,
            buildingId = buildId,
            floorId = floorId,
            roomNum = roomNum,
        )
    }

    /** 解绑房间（写，二次确认后调用）。 */
    suspend fun unbindRooms(roomVerifies: List<String>) {
        client.unbindRooms(roomVerifies)
        store.removeByPrefix("electric.rooms")
        // 选中的房间已经不存在：清掉 lastElectricRoom，下次按共享规则回退到剩余房间。
        settings.setLastElectricRoom("")
    }

    suspend fun clearModuleCache() {
        store.removeByPrefix("electric.")
    }

    private fun fresh(updatedAt: Long, ttl: Long) = System.currentTimeMillis() - updatedAt < ttl
}

/**
 * 共享选房规则（纯函数，便于单测）：优先仍然有效的 [lastVerify]（上次选中的房间），
 * 失效（解绑、换账号、空值）才回退到第一间；一间都没有时返回 null。
 *
 * 电费首页、今天页生活速览、低电量聚合与用量明细都调用它，保证同一次浏览里
 * 「看到的余额」和「点进去查的用量」属于同一间房。
 */
internal fun pickElectricRoom(rooms: List<ElectricRoom>, lastVerify: String?): ElectricRoom? {
    val wanted = lastVerify?.takeIf { it.isNotBlank() }
    if (wanted != null) {
        rooms.firstOrNull { it.roomVerify == wanted }?.let { return it }
    }
    return rooms.firstOrNull()
}

/**
 * 从 `h5_getstuindexpage` 的 `modlist` 里选电费模块。
 * 上游拼写不稳定：`businesstype` / `bussnesstype` 都出现过；没有类型字段时取第一条。
 */
internal fun selectElectricMod(body: JsonObject): JsonObject? {
    val mods = Parse.objects(
        body["modlist"] as? kotlinx.serialization.json.JsonArray ?: Parse.array(body),
    )
    return mods.firstOrNull {
        Parse.str(it, "businesstype", "bussnesstype", "businessType") in listOf("", "0")
    } ?: mods.firstOrNull()
}

/**
 * 解析 `getbindroom` 的已绑定房间。
 * existflag=1：单房间，房间信息在顶层（roomverify/roomfullname）；
 * existflag=2：多房间，房间在 roomlist[]；
 * existflag=0：未绑定。
 */
internal fun parseBoundRooms(body: JsonObject): List<ElectricRoom> {
    return when (Parse.str(body, "existflag")) {
        "1" -> listOfNotNull(parseBoundRoom(body))
        "2" -> Parse.objects(
            body["roomlist"] as? kotlinx.serialization.json.JsonArray ?: Parse.array(body),
        ).mapNotNull { parseBoundRoom(it) }
        else -> emptyList()
    }
}

private fun parseBoundRoom(r: JsonObject): ElectricRoom? {
    val verify = Parse.str(r, "roomverify", "roomVerify")
    if (verify.isBlank()) return null
    return ElectricRoom(
        roomVerify = verify,
        fullName = Parse.str(r, "roomfullname", "room_fullname", "name").ifBlank { verify },
        zoneId = Parse.str(r, "zoneid", "zone_id"),
        buildingId = Parse.str(r, "buildid", "build_id"),
        floorId = Parse.str(r, "floorid", "floor_id"),
        roomNum = Parse.str(r, "roomnum", "room_num"),
    )
}
