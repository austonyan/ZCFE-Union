package com.union.campus

import com.union.campus.core.AppError
import com.union.campus.data.remote.electric.ElectricGateway
import com.union.campus.data.remote.electric.ElectricRequestContext
import com.union.campus.data.remote.electric.ElectricVerifiedIdentity
import com.union.campus.data.repo.ElectricRepository
import com.union.campus.data.store.*
import com.union.campus.domain.*
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.*
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.io.IOException

/** 当前房间的联网/纯缓存两条路径使用相同 fake，绝无真实网络。 */
class ElectricCurrentRoomTest {
    private val clock = Clock.fixed(Instant.parse("2026-01-03T16:05:00Z"), ZoneId.of("America/Los_Angeles"))

    @Test fun selectionBIsSharedByConnectedAndCachedSurfacesAndSurvivesRepositoryRestart() = runBlocking {
        val f = Fixture()
        f.repo.rooms(true)
        f.repo.balance("A", true)
        f.repo.balance("B", true)
        f.repo.selectCurrentRoom("B")
        val surfaces: Map<String, suspend () -> ElectricRoom?> = linkedMapOf(
            "生活页" to { f.repo.resolveRoom() }, "今天联网" to { f.repo.resolveRoom() },
            "电费首页" to { f.repo.resolveRoom() }, "电费明细" to { f.repo.resolveRoom() },
            "低电量后台" to { f.repo.resolveRoom() }, "今天缓存首帧" to { f.repo.cachedRoom() },
            "待办" to { f.repo.cachedRoom() }, "桌面组件" to { f.repo.cachedRoom() },
        )
        surfaces.forEach { (surface, resolver) ->
            val room = resolver()!!
            assertEquals(surface, "B", room.roomVerify)
            assertEquals(surface, "19.9", f.repo.cachedBalance(room.roomVerify)?.kwh)
        }
        assertEquals("B", f.settings.lastElectricRoom.value)
        assertEquals("B", f.credentials.value.electricSelectedRoom)
        val restored = ElectricRepository(f.gateway, f.cache, f.credentials, f.settings, clock)
        assertEquals("B", restored.cachedRoom()?.roomVerify)
        assertEquals("B", restored.resolveRoom()?.roomVerify)
    }

    @Test fun selectedBWithoutBalanceCacheNeverBorrowsAAndCacheOnlyPathMakesZeroNetworkCalls() = runBlocking {
        val f = Fixture()
        f.repo.rooms(true)
        f.repo.balance("A", true)
        f.repo.selectCurrentRoom("B")
        val before = f.gateway.calls.size
        repeat(4) {
            val room = f.repo.cachedRoom()!!
            assertEquals("B", room.roomVerify)
            assertNull(f.repo.cachedBalance(room.roomVerify))
            assertEquals(ElectricLowState.State.UNKNOWN, ElectricLowState.of(f.repo.cachedBalance(room.roomVerify)))
        }
        assertEquals(before, f.gateway.calls.size)
        assertEquals("100", f.repo.cachedBalance("A")?.kwh)
    }

    @Test fun staleSelectionFallsBackOnlyWhenGoneAndBothPathsRepairAuthoritativeSelection() = runBlocking {
        val f = Fixture()
        f.repo.rooms(true)
        f.repo.selectCurrentRoom("B")
        f.gateway.rooms = listOf("A")
        assertEquals("A", f.repo.resolveRoom(true)?.roomVerify)
        assertEquals("A", f.repo.cachedRoom()?.roomVerify)
        assertEquals("A", f.settings.lastElectricRoom.value)
        assertEquals("A", f.credentials.value.electricSelectedRoom)
        f.gateway.rooms = listOf("B", "A")
        assertEquals("A", f.repo.resolveRoom(true)?.roomVerify) // don't flash/reselect first room B
        f.gateway.rooms = emptyList()
        assertNull(f.repo.resolveRoom(true))
        assertNull(f.repo.cachedRoom())
    }

    @Test fun unbindingNonCurrentRoomKeepsSelectedBAndBindingState() = runBlocking {
        val f = Fixture()
        f.repo.rooms(true)
        f.repo.selectCurrentRoom("B")
        f.repo.unbindRooms(listOf("A"))
        assertTrue(f.repo.isBound())
        assertEquals("B", f.repo.cachedRoom()?.roomVerify)
        assertEquals("B", f.repo.resolveRoom()?.roomVerify)
        assertEquals("B", f.settings.lastElectricRoom.value)
        assertEquals("B", f.credentials.value.electricSelectedRoom)
    }

    @Test fun unbindingCurrentRoomFallsBackAndDoesNotLeaveNoBindingWhenAnotherRoomRemains() = runBlocking {
        val f = Fixture()
        f.repo.rooms(true)
        f.repo.selectCurrentRoom("B")
        f.repo.unbindRooms(listOf("B"))
        assertEquals("A", f.repo.cachedRoom()?.roomVerify)
        assertEquals("A", f.repo.resolveRoom()?.roomVerify)
        assertTrue(f.repo.isBound())
    }

    @Test fun globalLastRoomAndAnotherSubjectsChoiceCannotInfluenceVerifiedSubject() = runBlocking {
        val f = Fixture()
        f.repo.rooms(true)
        f.repo.selectCurrentRoom("B")
        f.credentials.value = verified("fixture-other", "generation-other").copy(electricAccount = "fixture-A", electricSelectedRoom = "B")
        assertNull(f.repo.cachedRoom()) // another generation's rooms and balances are inaccessible
        assertEquals("B", f.settings.lastElectricRoom.value) // global mirror is unowned, ignored
        assertEquals("A", f.repo.resolveRoom()?.roomVerify)
        assertNull(f.repo.cachedBalance("B"))
    }

    @Test fun sameVerifiedSubjectMayRetainItsChoiceAfterFreshAuthenticationButNeverOldBalanceCache() = runBlocking {
        val f = Fixture()
        f.repo.rooms(true)
        f.repo.balance("B", true)
        f.repo.selectCurrentRoom("B")
        f.credentials.value = f.credentials.value.copy(electricIdentity = verified("fixture-A", "new-generation").electricIdentity)
        assertEquals("B", f.repo.cachedRoom()?.roomVerify)
        assertNull(f.repo.cachedBalance("B"))
        assertEquals("B", f.repo.resolveRoom()?.roomVerify)
        assertNull(f.repo.cachedBalance("B"))
    }

    @Test fun missingRoomListIsNotEvidenceSelectionBIsInvalidAndCannotFallBackToCachedA() = runBlocking {
        val f = Fixture()
        f.repo.rooms(true)
        f.repo.balance("A", true)
        f.repo.selectCurrentRoom("B")
        f.cache.values.keys.removeAll { it.startsWith("electric.rooms.") }
        val calls = f.gateway.calls.size
        assertEquals("B", f.repo.cachedRoom()?.roomVerify)
        assertNull(f.repo.cachedBalance(f.repo.cachedRoom()!!.roomVerify))
        assertEquals(calls, f.gateway.calls.size)
    }

    @Test fun unverifiedCacheAndSelectionPathsDoNotReadCacheOrNetwork() = runBlocking {
        val f = Fixture()
        f.credentials.value = CredentialStore.Credentials(electricAccount = "fixture-A", electricSelectedRoom = "B")
        assertNull(f.repo.cachedRoom())
        assertNull(f.repo.cachedBalance("B"))
        try { f.repo.selectCurrentRoom("B"); fail("Expected identity guard") } catch (_: AppError.Validation) { }
        assertEquals(0, f.cache.reads)
        assertEquals(0, f.gateway.calls.size)
    }

    @Test fun staleSubjectResponseCannotPersistChoiceForNewSubject() = runBlocking {
        val f = Fixture()
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        f.gateway.delay = { context -> if (context.account == "fixture-A") { started.complete(Unit); release.await() } }
        val old = async { runCatching { f.repo.resolveRoom(true) } }
        started.await()
        f.credentials.value = verified("fixture-other", "generation-other")
        release.complete(Unit)
        assertTrue(old.await().isFailure)
        assertTrue(f.cache.values.isEmpty())
    }

    @Test fun fakeGatewaySeesExactNaturalDateProtocolForRangeDailyBalanceAndPrediction() = runBlocking {
        val f = Fixture()
        listOf(7, 30, 84).forEach { days ->
            val range = ElectricDates.recent(days, clock)
            val usage = f.repo.usageRange("B", range)
            val call = f.gateway.calls.last()
            assertEquals(range.start.toString(), call.extra["startdate"])
            assertEquals("2026-01-04", call.extra["enddate"])
            assertEquals(range.start.toString(), usage.startDate)
            assertEquals(range.end.toString(), usage.endDate)
            f.repo.dailyBalance("B", days)
            val balanceCall = f.gateway.calls.last()
            assertEquals(range.start.toString(), balanceCall.extra["starttime"])
            assertEquals(range.end.toString(), balanceCall.extra["endtime"])
            assertEquals(days.toString(), balanceCall.extra["pagesize"])
        }
        val before = f.gateway.calls.size
        assertTrue(runCatching { f.repo.dailyBalance("B", 85) }.isFailure)
        assertTrue(runCatching { f.repo.usageRange("B", "2026-01-01", "2026-03-26") }.isFailure)
        assertEquals(before, f.gateway.calls.size)
        val b = f.repo.balance("B", true)!!
        val predictionCall = f.gateway.calls.first { it.cmd == "gettimeusedetail" && it.extra["enddate"] == "2026-01-03" }
        assertEquals("2025-12-28", predictionCall.extra["startdate"])
        assertEquals(7, b.recentCompleteDays.size)
        assertNotNull(ElectricStats.prediction(b, clock))
    }

    @Test fun failedCompleteDayFetchKeepsBalanceButNeverFallsBackToTodayOrWeekValues() = runBlocking {
        val f = Fixture()
        f.gateway.failPrediction = true
        val b = f.repo.balance("B", true)!!
        assertEquals("19.9", b.kwh)
        assertEquals("2", b.todayUse)
        assertTrue(b.recentCompleteDays.isEmpty())
        assertNull(ElectricStats.prediction(b, clock))
        assertNull(ElectricStats.projectedMonthlyCost(b, clock))
        assertEquals(b, f.repo.cachedBalance("B"))
    }

    private inner class Fixture {
        val credentials = FakeCredentials(verified().copy(electricAccount = "fixture-A", electricSelectedRoom = "A"))
        val cache = FakeCache()
        val settings = FakeSettings()
        val gateway = FakeGateway()
        val repo = ElectricRepository(gateway, cache, credentials, settings, clock)
    }
    private class FakeCredentials(var value: CredentialStore.Credentials) : CredentialAccess {
        override fun load() = value
        override fun save(credentials: CredentialStore.Credentials) { value = credentials }
    }
    private class FakeCache : EntityCache {
        val values = linkedMapOf<String, String>()
        var reads = 0
        override fun <T> read(key: String, serializer: KSerializer<T>): EntityStore.Entry<T>? {
            reads++
            return values[key]?.let { EntityStore.Entry(Json.decodeFromString(serializer, it), System.currentTimeMillis()) }
        }
        override fun <T> write(key: String, serializer: KSerializer<T>, data: T) { values[key] = Json.encodeToString(serializer, data) }
        override fun remove(key: String) { values.remove(key) }
        override fun removeByPrefix(prefix: String) { values.keys.removeAll { it.startsWith(prefix) } }
    }
    private class FakeSettings : ElectricRoomSettings {
        override val lastElectricRoom = MutableStateFlow("")
        override suspend fun setLastElectricRoom(value: String) { lastElectricRoom.value = value }
    }
    private data class Call(val cmd: String, val extra: Map<String, String>)
    private class FakeGateway : ElectricGateway {
        val calls = mutableListOf<Call>()
        var rooms = listOf("A", "B")
        var delay: suspend (ElectricRequestContext) -> Unit = { }
        var failPrediction = false
        override suspend fun request(context: ElectricRequestContext, cmd: String, extra: Map<String, String>, write: Boolean): JsonObject {
            calls += Call(cmd, extra.toMap())
            delay(context)
            return when (cmd) {
                "getbindroom" -> obj(if (rooms.isEmpty()) """{"existflag":"0"}""" else
                    """{"existflag":"2","roomlist":[${rooms.joinToString(",") { """{"roomverify":"$it","roomfullname":"fixture $it"}""" }}]}""")
                "h5_getstuindexpage" -> obj("""{"modlist":[{"odd":"${if (extra["roomverify"] == "A") "100" else "19.9"}","price":"0.56","todayuse":"2"}]}""")
                "gettimeusedetail" -> {
                    if (failPrediction) throw IOException("fake complete-day endpoint unavailable")
                    val start = LocalDate.parse(extra.getValue("startdate"))
                    val end = LocalDate.parse(extra.getValue("enddate"))
                    val list = generateSequence(start) { it.plusDays(1) }.takeWhile { it <= end }.joinToString(",") { """{"date":"$it","use":"2"}""" }
                    obj("""{"dayuselist":[$list],"sumuse":"14"}""")
                }
                else -> obj("{}")
            }
        }
    }
    companion object {
        private fun obj(raw: String) = Json.parseToJsonElement(raw).jsonObject
        private fun verified(account: String = "fixture-A", generation: String = "generation-A") = CredentialStore.Credentials(
            jwStudentNo = account, electricIdentity = ElectricVerifiedIdentity(account, ElectricVerifiedIdentity.SOURCE, 1L, ElectricVerifiedIdentity.RULE_VERSION, generation),
        )
    }
}
