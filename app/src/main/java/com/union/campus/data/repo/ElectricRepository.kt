package com.union.campus.data.repo

import com.union.campus.core.AccountCheck
import com.union.campus.core.AccountCheckState
import com.union.campus.core.AppError
import com.union.campus.core.runAccountCheck
import com.union.campus.core.toAccountCheck
import com.union.campus.data.remote.electric.ElectricBindResult
import com.union.campus.data.remote.electric.ElectricBindSnapshot
import com.union.campus.data.remote.electric.ElectricGateway
import com.union.campus.data.remote.electric.ElectricRequestContext
import com.union.campus.data.store.CacheTtl
import com.union.campus.data.store.CredentialAccess
import com.union.campus.data.store.CredentialStore
import com.union.campus.data.store.EntityCache
import com.union.campus.data.store.ElectricRoomSettings
import com.union.campus.domain.BindWizardNode
import com.union.campus.domain.ElectricBalance
import com.union.campus.domain.ElectricDayUse
import com.union.campus.domain.ElectricMonthUse
import com.union.campus.domain.ElectricRoom
import com.union.campus.domain.ElectricUsage
import com.union.campus.domain.ElectricUsageDay
import com.union.campus.domain.ElectricDateRange
import com.union.campus.domain.ElectricDateProtocol
import com.union.campus.domain.ElectricDates
import com.union.campus.domain.ElectricNumbers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonObject
import java.time.Clock
import java.util.UUID

/**
 * 电费仓库：绑定房间（四级向导）、余额、用量、充值引导。
 */
class ElectricRepository constructor(
    private val client: ElectricGateway,
    private val store: EntityCache,
    private val credentials: CredentialAccess,
    private val settings: ElectricRoomSettings,
    private val clock: Clock = Clock.system(ElectricDates.Zone),
) {
    private val parse = Parse

    private val _sessionState = MutableStateFlow(SessionState.UNVERIFIED)
    val sessionState: StateFlow<SessionState> = _sessionState
    private var activeContext: ElectricRequestContext? = null
    private val submissionLock = Any()
    // 电费写操作（解绑/切换房间等）共用一把写互斥，避免与刷新/换房并发时对 roomsKey/selectionKey
    // 缓存的读改写相互覆盖。（绑定 submitBinding 另有 submissionLock+issued 幂等串行，见其实现。）
    private val writeMutex = Mutex()
    private val issued = mutableSetOf<String>()
    private val inFlightSubjects = mutableSetOf<String>()
    private val results = mutableMapOf<String, ElectricBindResult>()

    enum class SessionState { UNVERIFIED, VERIFIED_NO_ROOMS, ROOM_NO_BALANCE, READY, READ_FAILED_RETAINED }

    fun restore() {
        currentContext()
    }

    fun account(): String? = currentContext()?.account
    fun verifiedIdentityKey(): String? = currentContext()?.let {
        "${it.account}.${it.generation}.${it.customerCode}.${it.command}"
    }

    /** 已绑定表示该电费账号有一间已确认并已保存的房间。 */
    fun isBound(): Boolean {
        val context = currentContext() ?: return false
        return withCurrent(context) { cred ->
            cred.electricAccount == context.account && cred.electricSelectedRoom.isNotBlank()
        }
    }

    /** 保存用户输入的电费学号，不要求教务认证；单独保存账号不冒充已确认房间。 */
    suspend fun bindAccount(account: String) {
        val entered = account.trim()
        if (entered.isBlank()) throw AppError.Validation("学号不能为空")
        credentials.update { cred -> if (cred.electricAccount == entered) cred else cred.copy(
            electricAccount = entered, electricSelectedRoom = "", electricGeneration = UUID.randomUUID().toString(),
        ) }
        restore()
    }

    /** 纯本机退出/清除数据，不是上游解绑；即使教务已退出也不能阻塞其余模块退出。 */
    suspend fun clearLocalAccount() {
        credentials.update { it.copy(electricAccount = "", electricSelectedRoom = "",
            electricGeneration = UUID.randomUUID().toString()) }
        store.removeByPrefix("electric.")
        settings.setLastElectricRoom("")
        activeContext = null
        restore()
    }

    /** 强制只读回源；getbindroom 无鉴权，成功只说明接口可达，不证明服务端核验了本人。 */
    suspend fun checkAccount(): AccountCheck = runAccountCheck(
        bound = currentContext() != null,
        unboundResult = {
            AccountCheck(AccountCheckState.UNBOUND, "未绑定电费", identityVerified = false)
        },
        onError = { it.toAccountCheck().copy(identityVerified = false, serviceReachable = false) },
    ) {
        val list = rooms(forceRefresh = true)
        AccountCheck(
            if (list.isEmpty()) AccountCheckState.UNBOUND else AccountCheckState.OK,
            if (list.isEmpty()) "尚无绑定房间" else "已有绑定房间",
            identityVerified = false, serviceReachable = true, hasBoundRooms = list.isNotEmpty(),
        )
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
        return roomsFor(requireContext(), forceRefresh)
    }

    private suspend fun roomsFor(context: ElectricRequestContext, forceRefresh: Boolean): List<ElectricRoom> {
        val cacheKey = roomsKey(context)
        if (!forceRefresh) {
            withCurrent(context) { store.read(cacheKey, ListSerializer(ElectricRoom.serializer())) }?.let {
                setState(context, if (it.data.isEmpty()) SessionState.VERIFIED_NO_ROOMS else SessionState.ROOM_NO_BALANCE)
                return it.data
            }
        }
        val list = try {
            val body = read(context, "getbindroom")
            val flag = parse.str(body, "existflag")
            if (flag !in setOf("0", "1", "2")) throw AppError.Upstream("getbindroom 缺少明确的房间状态")
            parseBoundRooms(body).also {
                if (flag != "0" && it.isEmpty()) throw AppError.Upstream("getbindroom 未返回绑定房间标识")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            setState(context, SessionState.READ_FAILED_RETAINED)
            throw e
        }
        withCurrent(context) { cred ->
            store.write(cacheKey, ListSerializer(ElectricRoom.serializer()), list)
            if (cred.electricAccount == context.account && cred.electricSelectedRoom.isNotBlank() &&
                list.none { it.roomVerify == cred.electricSelectedRoom }) {
                // 明确读到已解绑，不再把残留的本地房间标识算作“已绑定”；失败响应不会走到这里。
                val saved = store.read(selectionKey(context), String.serializer())?.data
                credentials.save(cred.copy(electricSelectedRoom = pickElectricRoom(list, saved)?.roomVerify.orEmpty()))
            }
        }
        setState(context, if (list.isEmpty()) SessionState.VERIFIED_NO_ROOMS else SessionState.ROOM_NO_BALANCE)
        return list
    }

    /**
     * 所有联网表面的当前房间入口，与 [cachedRoom] 共用主体绑定选择。
     * 全局 lastElectricRoom 没有主体证据，只作兼容镜像，绝不直接读它来决定房间。
     */
    suspend fun resolveRoom(forceRefresh: Boolean = false): ElectricRoom? {
        val context = requireContext()
        val list = roomsFor(context, forceRefresh)
        val room = chooseCurrentRoom(context, list)
        settings.setLastElectricRoom(room?.roomVerify.orEmpty())
        withCurrent(context) { }
        return room
    }

    /** 切换已有房间不是上游绑定写操作；验证仍在该账号的绑定列表内再保存隔离选择。 */
    suspend fun selectCurrentRoom(roomVerify: String) = writeMutex.withLock {
        val context = requireContext()
        val room = roomsFor(context, false).firstOrNull { it.roomVerify == roomVerify }
            ?: throw AppError.Validation("房间已变化，请重新选择")
        withCurrent(context) { cred ->
            store.write(selectionKey(context), String.serializer(), room.roomVerify)
            if (cred.electricAccount == context.account && cred.electricSelectedRoom.isNotBlank()) {
                credentials.save(cred.copy(electricSelectedRoom = room.roomVerify))
            }
        }
        settings.setLastElectricRoom(room.roomVerify)
        withCurrent(context) { }
    }

    private fun chooseCurrentRoom(context: ElectricRequestContext, rooms: List<ElectricRoom>): ElectricRoom? =
        withCurrent(context) { cred ->
            // 选择按主体/服务隔离（同一主体重新认证仍沿用），房间/余额缓存仍按身份代数隔离。
            val saved = store.read(selectionKey(context), String.serializer())?.data
                ?: cred.electricSelectedRoom.takeIf { cred.electricAccount == context.account }
            val selected = pickElectricRoom(rooms, saved)
            if (selected?.roomVerify != saved) {
                store.write(selectionKey(context), String.serializer(), selected?.roomVerify.orEmpty())
                if (cred.electricAccount == context.account && cred.electricSelectedRoom.isNotBlank()) {
                    credentials.save(cred.copy(electricSelectedRoom = selected?.roomVerify.orEmpty()))
                }
            }
            selected
        }

    /** 绑定向导用：先按学号查询该账号已绑定的房间（不写入凭证/不改变客户端账号）。 */
    suspend fun boundRooms(account: String): List<ElectricRoom> {
        if (account.isBlank()) return emptyList()
        val context = requestContext(account.trim())
        return roomsFor(context, forceRefresh = true)
    }

    // ---------------- 余额 ----------------

    /**
     * 纯缓存当前房间：与联网路径同一选择规则，不打网络。key 隔离可信主体与身份代数。
     * 未验证时在任何 EntityStore 读取之前返回 null。没有缓存返回 null，
     * 供桌面小组件等「只渲染缓存」的场景使用。
     */
    fun cachedRoom(): ElectricRoom? {
        val context = currentContext() ?: return null
        val rooms = withCurrent(context) { store.read(
            roomsKey(context),
            ListSerializer(ElectricRoom.serializer()),
        )?.data }
        if (rooms == null) return withCurrent(context) { cred ->
            // 房间列表尚未同步不等于选中失效；仍展示已确认的当前房间待同步，不能借第一间余额。
            val selected = store.read(selectionKey(context), String.serializer())?.data
                ?: cred.electricSelectedRoom.takeIf { cred.electricAccount == context.account }
            selected?.takeIf { it.isNotBlank() }?.let { verify ->
                val name = store.read(balanceKey(context, verify), ElectricBalance.serializer())?.data?.fullName
                ElectricRoom(verify, name?.takeIf { it.isNotBlank() } ?: "当前房间（待同步）")
            }
        }
        return chooseCurrentRoom(context, rooms)
    }

    /** 旧调用兼容：语义已是当前房间，不再取第一间。 */
    fun cachedFirstRoom(): ElectricRoom? = cachedRoom()

    /**
     * 只读缓存：房间最近一次余额（不打网络）。不看 TTL——小组件宁可展示带「更新时间」的
     * 旧值，也不每 10 分钟就翻脸成空态；完全没有缓存时返回 null，由调用方给「打开 App 同步」。
     */
    fun cachedBalance(roomVerify: String): ElectricBalance? {
        val context = currentContext() ?: return null
        if (roomVerify.isBlank()) return null
        return withCurrent(context) {
            store.read(balanceKey(context, roomVerify), ElectricBalance.serializer())?.data
        }
    }

    suspend fun balance(roomVerify: String, forceRefresh: Boolean = false): ElectricBalance? {
        val context = requireContext()
        val cacheKey = balanceKey(context, roomVerify)
        if (!forceRefresh) {
            withCurrent(context) { store.read(cacheKey, ElectricBalance.serializer()) }?.let {
                if (fresh(it.updatedAt, CacheTtl.ELECTRIC_BALANCE)) {
                    setState(context, if (ElectricNumbers.value(it.data.kwh) == null) SessionState.ROOM_NO_BALANCE else SessionState.READY)
                    return it.data
                }
            }
        }
        val body = try {
            read(context, "h5_getstuindexpage", mapOf("roomverify" to roomVerify))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            setState(context, SessionState.READ_FAILED_RETAINED)
            throw e
        }
        val mod = selectElectricMod(body) ?: run {
            setState(context, SessionState.ROOM_NO_BALANCE)
            return null
        }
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
        val today = ElectricDates.today(clock)
        val todayFull = today.toString()
        var todayUse = parse.str(mod, "todayuse", "todayUse").ifBlank {
            weekList.firstOrNull { ElectricDates.date(it.date, today) == today }?.use ?: ""
        }
        if (todayUse.isBlank()) {
            // 首页接口今天还没出数时，用本月明细补一次“今日用量”
            todayUse = try {
                val monthBody = read(context, "getusedetail", mapOf("roomverify" to roomVerify, "businesstype" to "0", "yearmonth" to todayFull.take(7)))
                parse.objects(monthBody["dayuselist"] as? kotlinx.serialization.json.JsonArray)
                    .firstOrNull { ElectricDates.date(parse.str(it, "date")) == today }
                    ?.let { parse.str(it, "use", "dayuse") }
                    .orEmpty()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ""
            }
        }
        // 本周图不是滚动完整七日。独立读取截至昨日的七个自然日；失败隐藏预测而非兜底。
        val recentCompleteDays = try {
            usageRangeFor(context, roomVerify, ElectricDates.completedWeek(clock)).days
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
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
            recentCompleteDays = recentCompleteDays,
        )
        withCurrent(context) { store.write(cacheKey, ElectricBalance.serializer(), data) }
        setState(context, if (ElectricNumbers.value(data.kwh) == null) SessionState.ROOM_NO_BALANCE else SessionState.READY)
        return data
    }

    // ---------------- 用量 ----------------

    suspend fun usageRange(roomVerify: String, startDate: String, endDate: String): ElectricUsage {
        val context = requireContext()
        val start = ElectricDates.date(startDate) ?: throw AppError.Validation("开始日期无效")
        val end = ElectricDates.date(endDate) ?: throw AppError.Validation("结束日期无效")
        return usageRangeFor(context, roomVerify, ElectricDateRange(start, end))
    }

    suspend fun usageRange(roomVerify: String, range: ElectricDateRange): ElectricUsage =
        usageRangeFor(requireContext(), roomVerify, range)

    private suspend fun usageRangeFor(context: ElectricRequestContext, roomVerify: String, range: ElectricDateRange): ElectricUsage {
        val body = read(context, "gettimeusedetail", mapOf("roomverify" to roomVerify, "businesstype" to "0") + ElectricDateProtocol.usage(range))
        val days = parse.objects(body["dayuselist"] as? kotlinx.serialization.json.JsonArray).map {
            ElectricUsageDay(date = parse.str(it, "date"), use = parse.str(it, "use"))
        }.sortedBy { ElectricDates.date(it.date) }
        return ElectricUsage(
            roomVerify = roomVerify,
            total = parse.str(body, "sumuse", "sum"),
            days = days,
            kind = "range",
            startDate = range.start.toString(),
            endDate = range.end.toString(),
        )
    }

    suspend fun usageMonth(roomVerify: String, yearMonth: String): ElectricUsage {
        val context = requireContext()
        val month = ElectricDates.month(yearMonth) ?: throw AppError.Validation("月份无效")
        val body = read(context, "getusedetail", mapOf("roomverify" to roomVerify, "businesstype" to "0", "yearmonth" to month.toString()))
        val days = parse.objects(body["dayuselist"] as? kotlinx.serialization.json.JsonArray).map {
            ElectricUsageDay(date = parse.str(it, "date"), use = parse.str(it, "use"))
        }.sortedBy { ElectricDates.date(it.date) }
        return ElectricUsage(
            roomVerify = roomVerify,
            total = parse.str(body, "monthuse", "sum"),
            days = days,
            kind = "month",
            startDate = month.atDay(1).toString(),
            endDate = month.atEndOfMonth().toString(),
        )
    }

    /** 每日余额曲线（近 N 天）。 */
    suspend fun dailyBalance(roomVerify: String, days: Int = 30): List<ElectricUsageDay> {
        val context = requireContext()
        val range = ElectricDates.recent(days, clock)
        val body = read(context, "getstroomday", mapOf("roomverify" to roomVerify, "businesstype" to "0", "page" to "1", "pagesize" to days.toString()) + ElectricDateProtocol.dailyBalance(range))
        val arr = body["datalist"] as? kotlinx.serialization.json.JsonArray ?: parse.array(body)
        return parse.objects(arr).map {
            ElectricUsageDay(
                date = parse.str(it, "statdate", "date"),
                use = parse.str(it, "dayuse", "use"),
                balance = parse.str(it, "odd", "balance"),
            )
        }.sortedBy { ElectricDates.date(it.date) }
    }

    // ---------------- 绑定向导 ----------------

    suspend fun zones(account: String? = null): List<BindWizardNode> {
        val body = read(requestContext(account), "getzonelist")
        return parse.objects(parse.array(body)).map {
            BindWizardNode(parse.str(it, "id", "zoneid"), parse.str(it, "name", "zone_name").ifBlank { "园区" })
        }
    }

    suspend fun builds(zoneId: String, account: String? = null): List<BindWizardNode> {
        val body = read(requestContext(account), "getbuildlist", mapOf("zoneid" to zoneId))
        return parse.objects(parse.array(body)).map {
            BindWizardNode(parse.str(it, "id", "buildid"), parse.str(it, "name", "build_name").ifBlank { "楼栋" })
        }
    }

    suspend fun floors(buildId: String, account: String? = null): List<BindWizardNode> {
        val body = read(requestContext(account), "getfloorlist", mapOf("buildid" to buildId))
        return parse.objects(parse.array(body)).map {
            BindWizardNode(parse.str(it, "id", "floorid"), parse.str(it, "name", "floor_name").ifBlank { "楼层" })
        }
    }

    suspend fun roomNums(floorId: String, account: String? = null): List<BindWizardNode> {
        val body = read(requestContext(account), "getroomnumlist", mapOf("floorid" to floorId))
        return parse.objects(parse.array(body)).map {
            BindWizardNode(
                parse.str(it, "id", "roomnum"),
                parse.str(it, "name", "roomnum_name", "roomnum").ifBlank { "房间" },
            )
        }
    }

    /** 创建确认用不可变快照。取消确认只丢弃它，不落盘、不发写请求。 */
    suspend fun prepareBinding(zone: BindWizardNode, build: BindWizardNode, floor: BindWizardNode, room: BindWizardNode, account: String? = null): ElectricBindSnapshot {
        val context = requestContext(account)
        if (context.account.isBlank()) throw AppError.Validation("学号不能为空")
        if (listOf(zone, build, floor, room).any { it.id.isBlank() }) throw AppError.Validation("请完整选择园区、楼栋、楼层和房间")
        // 四级父子路径在同一上下文内回源验证，恢复的旧选择不能抢在选项加载完之前提交。
        suspend fun checked(cmd: String, extra: Map<String, String>, wanted: BindWizardNode, idKeys: Array<String>, nameKeys: Array<String>): BindWizardNode {
            val body = read(context, cmd, extra)
            val item = parse.objects(parse.array(body)).firstOrNull { parse.str(it, *idKeys) == wanted.id }
                ?: throw AppError.Validation("房间路径已变化，请重新选择${wanted.name}")
            return BindWizardNode(wanted.id, parse.str(item, *nameKeys).ifBlank { wanted.name })
        }
        val z = checked("getzonelist", emptyMap(), zone, arrayOf("id", "zoneid"), arrayOf("name", "zone_name"))
        val b = checked("getbuildlist", mapOf("zoneid" to z.id), build, arrayOf("id", "buildid"), arrayOf("name", "build_name"))
        val f = checked("getfloorlist", mapOf("buildid" to b.id), floor, arrayOf("id", "floorid"), arrayOf("name", "floor_name"))
        val r = checked("getroomnumlist", mapOf("floorid" to f.id), room, arrayOf("id", "roomnum"), arrayOf("name", "roomnum_name", "roomnum"))
        return ElectricBindSnapshot(UUID.randomUUID().toString(), context, z, b, f, r)
    }

    /** 只接受确认快照；同一快照/同一主体重复调用至多一次 bindroom。 */
    suspend fun submitBinding(snapshot: ElectricBindSnapshot): ElectricBindResult {
        val subjectKey = "${snapshot.context.customerCode}:${snapshot.context.command}:${snapshot.context.account}"
        synchronized(submissionLock) {
            results[snapshot.requestId]?.let { return it }
            if (snapshot.requestId in issued || subjectKey in inFlightSubjects) return ElectricBindResult.InProgress
            issued += snapshot.requestId
            inFlightSubjects += subjectKey
        }
        return try {
            withCurrent(snapshot.context) { }
            // 页面离开不取消一次性写入后的收尾；写请求本身不重放。
            val result = withContext(NonCancellable) {
                val body = client.request(snapshot.context, "bindroom", mapOf(
                    "zoneid" to snapshot.zone.id, "buildid" to snapshot.build.id,
                    "floorid" to snapshot.floor.id, "roomnum" to snapshot.room.id,
                ), write = true)
                // ElectricClient normally maps business failures before returning. Keep this
                // guard here as well so an alternate gateway cannot turn a failed bind into a
                // locally confirmed room.
                val result = parse.str(body, "result")
                if (result.isNotBlank() && result != "0") {
                    throw AppError.Upstream("bindroom: ${parse.str(body, "message", "_message").ifBlank { "绑定失败" }}")
                }
                // 实测 bindroom 成功响应通常只有 result=0，不保证带 roomverify/roomfullname；
                // 用已确认的完整路径拼出上游固定格式 roomverify，避免把成功误判成待核实。
                val verify = parse.str(body, "roomverify").ifBlank { snapshot.derivedRoomVerify }
                val room = ElectricRoom(
                    verify,
                    parse.str(body, "roomfullname").ifBlank { snapshot.description },
                    snapshot.zone.id, snapshot.build.id, snapshot.floor.id, snapshot.room.id,
                )
                commitBinding(snapshot.context, room)
                ElectricBindResult.Complete(room)
            }
            synchronized(submissionLock) { results[snapshot.requestId] = result }
            result
        } catch (e: Exception) {
            synchronized(submissionLock) { issued.remove(snapshot.requestId) }
            throw e
        } finally {
            synchronized(submissionLock) { inFlightSubjects.remove(subjectKey) }
        }
    }

    /** 使用已有房间前只读回源验证精确 verify，不调用 bindroom。 */
    suspend fun selectBoundRoom(roomVerify: String, account: String? = null) {
        val context = requestContext(account)
        if (context.account.isBlank()) throw AppError.Validation("学号不能为空")
        val room = roomsFor(context, true).firstOrNull { it.roomVerify == roomVerify }
            ?: throw AppError.Validation("房间已变化，请重新选择")
        commitBinding(context, room)
    }

    private suspend fun commitBinding(context: ElectricRequestContext, room: ElectricRoom) {
        withCurrent(context) { cred ->
            credentials.save(cred.copy(
                electricAccount = context.account,
                electricGeneration = if (cred.electricAccount == context.account) cred.electricGeneration else UUID.randomUUID().toString(),
                electricSelectedRoom = room.roomVerify,
            ))
            store.write(selectionKey(context), String.serializer(), room.roomVerify)
            store.remove(roomsKey(context))
        }
        // 全局镜像只作兼容，写失败不影响已确认的主配置。
        runCatching { settings.setLastElectricRoom(room.roomVerify) }
        currentContext()?.let { setState(it, SessionState.ROOM_NO_BALANCE) }
    }

    /** 解绑房间（写，二次确认后调用）。重复解绑已不在已绑定列表的房间按幂等成功处理。 */
    suspend fun unbindRooms(roomVerifies: List<String>) = writeMutex.withLock {
        val context = requireContext()
        if (roomVerifies.isEmpty()) throw AppError.Validation("请选择已绑定的房间")
        val owned = roomsFor(context, false).map { it.roomVerify }.toSet()
        val toUnbind = roomVerifies.filter { it in owned }
        // 重复解绑：待解绑房间均已不在已绑定列表，视为已完成（幂等），不再报错。
        if (toUnbind.isEmpty()) return@withLock
        withCurrent(context) { }
        client.request(context, "unbindroom", mapOf("roomverifylist" to toUnbind.joinToString(",")), write = true)
        val remaining = withCurrent(context) { cred ->
            val list = store.read(roomsKey(context), ListSerializer(ElectricRoom.serializer()))?.data.orEmpty()
                .filterNot { it.roomVerify in toUnbind }
            store.write(roomsKey(context), ListSerializer(ElectricRoom.serializer()), list)
            if (cred.electricSelectedRoom in toUnbind) {
                val saved = store.read(selectionKey(context), String.serializer())?.data
                credentials.save(cred.copy(electricSelectedRoom = pickElectricRoom(list, saved)?.roomVerify.orEmpty()))
            }
            list
        }
        // 仅失效的选择回退；解绑非当前房间不得清空仍有效的当前选择。
        val selected = chooseCurrentRoom(context, remaining)
        settings.setLastElectricRoom(selected?.roomVerify.orEmpty())
    }

    suspend fun clearModuleCache() {
        store.removeByPrefix("electric.")
    }

    private fun fresh(updatedAt: Long, ttl: Long) = System.currentTimeMillis() - updatedAt < ttl

    private fun requestContext(account: String? = null): ElectricRequestContext = credentials.withSnapshot { cred ->
        ElectricRequestContext(
            account = account?.trim() ?: cred.electricAccount,
            customerCode = cred.electricCustomerCode, command = cred.electricCommand,
            generation = cred.electricGeneration, configuredAccount = cred.electricAccount,
        )
    }

    private fun currentContext(): ElectricRequestContext? = credentials.withSnapshot { cred ->
        val context = requestContext().takeIf { it.account.isNotBlank() }
        if (context == null) _sessionState.value = SessionState.UNVERIFIED
        else if (context != activeContext) _sessionState.value =
            if (cred.electricAccount == context.account && cred.electricSelectedRoom.isNotBlank()) SessionState.ROOM_NO_BALANCE
            else SessionState.VERIFIED_NO_ROOMS
        activeContext = context
        context
    }

    private fun requireContext(): ElectricRequestContext = currentContext()
        ?: throw AppError.Validation("请先绑定电费学号")

    private fun <T> withCurrent(context: ElectricRequestContext, block: (CredentialStore.Credentials) -> T): T =
        credentials.withSnapshot { cred ->
            if (cred.electricAccount != context.configuredAccount || cred.electricGeneration != context.generation ||
                cred.electricCustomerCode != context.customerCode || cred.electricCommand != context.command) {
                throw AppError.Validation("电费账号已变化，请重新读取")
            }
            block(cred)
        }

    private suspend fun read(context: ElectricRequestContext, cmd: String, extra: Map<String, String> = emptyMap()): JsonObject {
        withCurrent(context) { }
        val body = client.request(context, cmd, extra)
        withCurrent(context) { }
        return body
    }

    private fun setState(context: ElectricRequestContext, state: SessionState) {
        // 状态写回也必须按代数丢弃；不让旧请求的错误处理覆盖新主体状态。
        runCatching { withCurrent(context) { _sessionState.value = state } }
    }

    private fun roomsKey(context: ElectricRequestContext) = "electric.rooms.${context.account}.${context.generation}.${context.customerCode}.${context.command}"
    private fun balanceKey(context: ElectricRequestContext, room: String) = "electric.balance.${context.account}.${context.generation}.${context.customerCode}.${context.command}.$room"
    private fun selectionKey(context: ElectricRequestContext) = "electric.selection.${context.account}.${context.customerCode}.${context.command}"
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
 * 上游拼写不稳定：`businesstype` / `bussnesstype` 都出现过；没有类型字段视为电费（空串命中）。
 * 无 `businesstype` 为 0/空 的模块时返回 null，**不能**回退到首条：首条可能是
 * `businesstype=1`（冷水）/`2`（热水），当作电费会读到错误的余额与用量。
 */
internal fun selectElectricMod(body: JsonObject): JsonObject? {
    val mods = Parse.objects(
        body["modlist"] as? kotlinx.serialization.json.JsonArray ?: Parse.array(body),
    )
    return mods.firstOrNull {
        Parse.str(it, "businesstype", "bussnesstype", "businessType") in listOf("", "0")
    }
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
