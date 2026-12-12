package com.union.campus

import com.union.campus.core.AccountCheckState
import com.union.campus.core.AppError
import com.union.campus.data.remote.electric.ElectricBindResult
import com.union.campus.data.remote.electric.ElectricGateway
import com.union.campus.data.remote.electric.ElectricRequestContext
import com.union.campus.data.remote.electric.electricAccountPrefill
import com.union.campus.data.remote.electric.hasConfirmedElectricRoom
import com.union.campus.data.repo.ElectricRepository
import com.union.campus.data.store.CredentialAccess
import com.union.campus.data.store.CredentialStore
import com.union.campus.data.store.ElectricRoomSettings
import com.union.campus.data.store.EntityCache
import com.union.campus.data.store.EntityStore
import com.union.campus.domain.BindWizardNode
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
import java.io.IOException

/** 全部为纯 JVM + fake gateway，不使用真实账号、Android 设备或学校网络。 */
class ElectricIdentityRepositoryTest {
    private val zone = BindWizardNode("Z", "园区")
    private val build = BindWizardNode("B", "楼栋")
    private val floor = BindWizardNode("F", "楼层")
    private val room = BindWizardNode("R", "房间")

    @Test fun oldSavedElectricAccountRestoresWithoutTeachingIdentityEvidence() = runBlocking {
        val legacy = Json.decodeFromString<CredentialStore.Credentials>(
            """{"jwStudentNo":"fixture-A","jwCookie":"old-cookie","electricAccount":"fixture-A"}""",
        )
        assertEquals("", legacy.electricSelectedRoom)
        assertTrue(legacy.electricPendingBindings.isEmpty())
        val f = Fixture(legacy)
        val repo = f.repo
        repo.restore()
        assertFalse(repo.isBound())
        assertEquals(ElectricRepository.SessionState.VERIFIED_NO_ROOMS, repo.sessionState.value)
        repo.rooms(true)
        assertEquals("fixture-A", f.gateway.calls.single().context.account)
    }

    @Test fun prefillUsesTeachingThenElectricAccountButNeverOverridesEditedInput() {
        val credentials = verified().copy(jwStudentNo = "teaching-A", electricAccount = "electric-B")
        assertEquals("teaching-A", credentials.electricAccountPrefill())
        assertEquals("electric-B", credentials.copy(jwStudentNo = "").electricAccountPrefill())
        assertEquals("edited-C", credentials.electricAccountPrefill("edited-C"))
        assertEquals("", CredentialStore.Credentials().electricAccountPrefill())
        val migrated = Json { ignoreUnknownKeys = true }.decodeFromString<CredentialStore.Credentials>(
            """{"electricAccount":"arbitrary","electricSelectedRoom":"rv","electricIdentity":{"subject":"old"}}""",
        )
        assertTrue(migrated.hasConfirmedElectricRoom())
    }

    @Test fun missingElectricAccountStillBlocksSavedAccountReadsWithoutTouchingLegacyCache() = runBlocking {
        val f = Fixture(CredentialStore.Credentials(jwStudentNo = "fixture-A"))
        f.cache.values["electric.rooms.fixture-A"] = "[]"
        f.cache.values["electric.balance.legacy-R"] = "{}"
        val operations: List<suspend () -> Any?> = listOf(
            { f.repo.rooms() }, { f.repo.rooms(true) },
            { f.repo.resolveRoom() }, { f.repo.balance("legacy-R") },
            { f.repo.usageRange("legacy-R", "2026-01-01", "2026-01-02") },
            { f.repo.usageMonth("legacy-R", "2026-01") }, { f.repo.dailyBalance("legacy-R") },
            { f.repo.bindAccount(" ") },
            { f.repo.prepareBinding(zone, build, floor, room) }, { f.repo.selectBoundRoom("legacy-R") },
            { f.repo.unbindRooms(listOf("legacy-R")) }, { f.repo.recoverPendingBinding() },
        )
        operations.forEach { expectValidation(it) }
        assertNull(f.repo.cachedFirstRoom())
        assertNull(f.repo.cachedBalance("legacy-R"))
        assertFalse(f.repo.isBound())
        assertFalse(f.repo.checkAccount().identityVerified!!)
        assertFalse(f.repo.probe())
        assertEquals(0, f.gateway.calls.size)
        assertEquals(0, f.cache.reads)
        assertEquals(0, f.cache.writes)
        assertEquals(0, f.credentials.saves)
    }

    @Test fun arbitraryAccountCanBeQueriedAndSavedWithoutChangingTeachingAccount() = runBlocking {
        val f = Fixture()
        f.repo.boundRooms(" fixture-B ")
        assertEquals("fixture-B", f.gateway.calls.single().context.account)
        assertEquals("fixture-A", f.credentials.value.electricAccount) // query does not save
        f.repo.bindAccount(" fixture-B ")
        assertEquals("fixture-B", f.credentials.value.electricAccount)
        assertEquals("fixture-A", f.credentials.value.jwStudentNo)
        f.repo.rooms(true)
        assertEquals("fixture-B", f.gateway.calls.last().context.account)
        assertFalse(f.repo.isBound())
    }

    @Test fun arbitraryAccountCanConfirmBindAndQueryAfterRestartWithoutAnyTeachingCredentials() = runBlocking {
        val f = Fixture(CredentialStore.Credentials())
        val snapshot = f.repo.prepareBinding(zone, build, floor, room, "any-student")
        assertEquals("", f.credentials.value.electricAccount) // confirmation stays read-only
        f.gateway.handler = { call -> if (call.write) obj("""{"result":"0","roomverify":"rv-any"}""") else defaultBody(call) }
        assertTrue(f.repo.submitBinding(snapshot) is ElectricBindResult.Complete)
        assertEquals("any-student", f.credentials.value.electricAccount)
        assertEquals("", f.credentials.value.jwStudentNo)
        val restored = ElectricRepository(f.gateway, f.cache, f.credentials, f.settings)
        restored.rooms(true)
        assertEquals("any-student", f.gateway.calls.last().context.account)
        assertEquals("any-student", f.gateway.calls.first { it.write }.context.account)
    }

    @Test fun checkAccountAlwaysForcesReadThroughAndSeparatesIdentityReachabilityAndRooms() = runBlocking {
        val f = Fixture()
        f.gateway.handler = { call -> if (call.cmd == "getbindroom") boundBody("rv-A") else defaultBody(call) }
        f.repo.rooms()
        val reads = f.cache.reads
        assertEquals(1, f.gateway.count("getbindroom"))
        val check = f.repo.checkAccount()
        assertEquals(AccountCheckState.OK, check.state)
        assertEquals(false, check.identityVerified)
        assertEquals(true, check.serviceReachable)
        assertEquals(true, check.hasBoundRooms)
        assertEquals("已有绑定房间", check.detail)
        assertEquals(2, f.gateway.count("getbindroom"))
        assertEquals(reads, f.cache.reads)
        f.gateway.handler = ::defaultBody
        val empty = f.repo.checkAccount()
        assertEquals(AccountCheckState.UNBOUND, empty.state)
        assertEquals(false, empty.identityVerified)
        assertEquals(true, empty.serviceReachable)
        assertEquals(false, empty.hasBoundRooms)
    }

    @Test fun preparingAndCancellingImmutableConfirmationDoesNotSendWriteOrChangeConfiguration() = runBlocking {
        val f = Fixture(verified().copy(electricAccount = "fixture-A", electricSelectedRoom = "old-R"))
        val snapshot = f.repo.prepareBinding(zone, build, floor, room)
        val changedUiRoom = room.copy(id = "different", name = "changed")
        assertNotEquals(changedUiRoom, snapshot.room)
        assertEquals("园区 / 楼栋 / 楼层 / 房间", snapshot.description)
        assertEquals("fixture-A", snapshot.context.account)
        // Cancel is deliberately no submitBinding(snapshot).
        assertEquals(0, f.gateway.writes)
        assertEquals(0, f.credentials.saves)
        assertEquals("old-R", f.credentials.value.electricSelectedRoom)
        assertNull(f.repo.pendingBinding())
    }

    @Test fun invalidParentPathFailsBeforeConfirmationAndWrite() = runBlocking {
        val f = Fixture()
        f.gateway.handler = { call -> if (call.cmd == "getfloorlist") obj("""{"list":[]}""") else defaultBody(call) }
        expectValidation { f.repo.prepareBinding(zone, build, floor, room) }
        assertEquals(0, f.gateway.writes)
        assertNull(f.repo.pendingBinding())
    }

    @Test fun concurrentAndRepeatedSubmissionsOnlySendOneWriteAndKeepOldConfigUntilSuccess() = runBlocking {
        val f = Fixture(verified().copy(electricAccount = "fixture-A", electricSelectedRoom = "old-R"))
        val firstSnapshot = f.repo.prepareBinding(zone, build, floor, room)
        val secondSnapshot = f.repo.prepareBinding(zone, build, floor, room)
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        f.gateway.handler = { call ->
            if (call.write) {
                assertEquals("old-R", f.credentials.value.electricSelectedRoom)
                assertNotNull(f.repo.pendingBinding()) // recovery journal existed before the upstream write
                started.complete(Unit)
                release.await()
                obj("""{"result":"0","roomverify":"new-R"}""")
            } else defaultBody(call)
        }
        val first = async { f.repo.submitBinding(firstSnapshot) }
        started.await()
        assertEquals(ElectricBindResult.InProgress, f.repo.submitBinding(firstSnapshot))
        assertEquals(ElectricBindResult.InProgress, f.repo.submitBinding(secondSnapshot))
        release.complete(Unit)
        val result = first.await()
        assertTrue(result is ElectricBindResult.Complete)
        assertEquals(result, f.repo.submitBinding(firstSnapshot))
        assertEquals(1, f.gateway.writes)
        assertEquals("new-R", f.credentials.value.electricSelectedRoom)
        assertEquals("new-R", f.settings.lastElectricRoom.value)
        assertNull(f.repo.pendingBinding())
        assertTrue(f.repo.isBound())
    }

    @Test fun missingRoomverifyIsPendingAndRecoveryNeverUsesNameOrSubstring() = runBlocking {
        val f = Fixture()
        val snapshot = f.repo.prepareBinding(zone, build, floor, room)
        f.gateway.handler = { call -> if (call.write) obj("""{"result":"0"}""") else defaultBody(call) }
        assertTrue(f.repo.submitBinding(snapshot) is ElectricBindResult.Pending)
        assertTrue(f.repo.submitBinding(snapshot) is ElectricBindResult.Pending)
        assertFalse(f.repo.isBound())
        assertEquals(ElectricRepository.SessionState.PENDING, f.repo.sessionState.value)
        expectValidation { f.repo.prepareBinding(zone, build, floor, room) }
        expectValidation { f.repo.unbindRooms(listOf("contains-R")) }
        f.gateway.handler = { call -> if (call.cmd == "getbindroom") boundBody("contains-R", "R2", "房间") else defaultBody(call) }
        assertTrue(f.repo.recoverPendingBinding() is ElectricBindResult.Pending)
        f.gateway.handler = { call -> if (call.cmd == "getbindroom") boundBody("exact-R") else defaultBody(call) }
        assertTrue(f.repo.recoverPendingBinding() is ElectricBindResult.Complete)
        assertEquals("exact-R", f.credentials.value.electricSelectedRoom)
        assertEquals(1, f.gateway.writes)
        assertEquals(0, f.gateway.count("unbindroom"))
    }

    @Test fun successfulUpstreamButDisconnectedResponseStaysPendingAcrossRepositoryRestart() = runBlocking {
        val f = Fixture(verified().copy(electricAccount = "fixture-A", electricSelectedRoom = "old-R"))
        val snapshot = f.repo.prepareBinding(zone, build, floor, room)
        f.gateway.handler = { call -> if (call.write) throw IOException("response disconnected after upstream accepted") else defaultBody(call) }
        assertTrue(f.repo.submitBinding(snapshot) is ElectricBindResult.Pending)
        assertEquals("old-R", f.credentials.value.electricSelectedRoom)
        val restored = ElectricRepository(f.gateway, f.cache, f.credentials, f.settings)
        restored.restore()
        assertEquals(ElectricRepository.SessionState.PENDING, restored.sessionState.value)
        // Teaching login/logout is irrelevant to electric recovery and must not trigger replay.
        f.credentials.value = f.credentials.value.copy(jwStudentNo = "different-teaching-account")
        f.gateway.handler = { call -> if (call.cmd == "getbindroom") boundBody("accepted-R") else defaultBody(call) }
        assertTrue(restored.recoverPendingBinding() is ElectricBindResult.Complete)
        assertEquals("accepted-R", f.credentials.value.electricSelectedRoom)
        assertEquals(1, f.gateway.writes)
    }

    @Test fun localCredentialSaveFailureAfterUpstreamSuccessRetainsOldConfigAndConfirmedVerifyForRecovery() = runBlocking {
        val f = Fixture(verified().copy(electricAccount = "fixture-A", electricSelectedRoom = "old-R"))
        val snapshot = f.repo.prepareBinding(zone, build, floor, room)
        f.credentials.reject = { it.electricSelectedRoom == "new-R" }
        f.gateway.handler = { call -> if (call.write) obj("""{"result":"0","roomverify":"new-R"}""") else defaultBody(call) }
        assertTrue(f.repo.submitBinding(snapshot) is ElectricBindResult.Pending)
        assertEquals("old-R", f.credentials.value.electricSelectedRoom)
        assertEquals("new-R", f.repo.pendingBinding()!!.confirmedRoom!!.roomVerify)
        f.credentials.reject = { false }
        // Upstream does not expose four-level IDs, so only exact previously-confirmed verify may match.
        f.gateway.handler = { call -> if (call.cmd == "getbindroom") obj("""{"existflag":"1","roomverify":"new-R"}""") else defaultBody(call) }
        assertTrue(f.repo.recoverPendingBinding() is ElectricBindResult.Complete)
        assertEquals(1, f.gateway.writes)
        assertNull(f.repo.pendingBinding())
    }

    @Test fun journalSaveFailurePreventsAnyWrite() = runBlocking {
        val f = Fixture()
        val snapshot = f.repo.prepareBinding(zone, build, floor, room)
        f.credentials.reject = { it.electricPendingBindings.isNotEmpty() }
        try {
            f.repo.submitBinding(snapshot)
            fail("Expected local save failure")
        } catch (_: IOException) { }
        assertEquals(0, f.gateway.writes)
        assertFalse(f.repo.isBound())
    }

    @Test fun settingsSaveFailureStaysPendingWithoutASecondUpstreamWrite() = runBlocking {
        val f = Fixture()
        val snapshot = f.repo.prepareBinding(zone, build, floor, room)
        f.settings.fail = true
        f.gateway.handler = { call -> if (call.write) obj("""{"result":"0","roomverify":"new-R"}""") else defaultBody(call) }
        assertTrue(f.repo.submitBinding(snapshot) is ElectricBindResult.Pending)
        assertFalse(f.repo.isBound())
        assertNotNull(f.repo.pendingBinding())
        assertEquals(1, f.gateway.writes)
    }

    @Test fun interleavedSubjectsCannotWriteOldRoomResponseIntoNewCache() = runBlocking {
        val f = Fixture()
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        f.gateway.handler = { call ->
            if (call.context.account == "fixture-A") {
                started.complete(Unit)
                release.await()
                boundBody("rv-A")
            } else boundBody("rv-B")
        }
        val old = async { runCatching { f.repo.rooms(true) } }
        started.await()
        f.credentials.value = verified("fixture-B", "generation-B")
        assertEquals("rv-B", f.repo.rooms(true).single().roomVerify)
        release.complete(Unit)
        assertTrue(old.await().isFailure)
        assertEquals(1, f.cache.writes)
        assertTrue(f.cache.values.keys.single().contains("fixture-B.generation-B"))
        assertFalse(f.cache.values.values.single().contains("rv-A"))
        assertEquals(listOf("fixture-A", "fixture-B"), f.gateway.calls.map { it.context.account })
    }

    @Test fun identityChangedBetweenConfirmationAndSubmitRejectsWrite() = runBlocking {
        val f = Fixture()
        val snapshot = f.repo.prepareBinding(zone, build, floor, room)
        f.credentials.value = verified("fixture-B", "generation-B")
        expectValidation { f.repo.submitBinding(snapshot) }
        assertEquals(0, f.gateway.writes)
        assertTrue(f.credentials.value.electricPendingBindings.isEmpty())
    }

    @Test fun teachingLogoutAfterConfirmationDoesNotBlockElectricSubmit() = runBlocking {
        val f = Fixture()
        val snapshot = f.repo.prepareBinding(zone, build, floor, room)
        f.credentials.value = f.credentials.value.copy(jwStudentNo = "", jwCookie = "")
        f.gateway.handler = { call -> if (call.write) obj("""{"result":"0","roomverify":"new-R"}""") else defaultBody(call) }
        assertTrue(f.repo.submitBinding(snapshot) is ElectricBindResult.Complete)
        assertEquals(1, f.gateway.writes)
        assertTrue(f.repo.isBound())
    }

    @Test fun interleavedBalanceResponsesAreScopedByIdentityAndGeneration() = runBlocking {
        val f = Fixture()
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        f.gateway.handler = { call ->
            if (call.context.account == "fixture-A") { started.complete(Unit); release.await() }
            obj("""{"modlist":[{"odd":"12","todayuse":"1","price":"0.5"}]}""")
        }
        val old = async { runCatching { f.repo.balance("same-R", true) } }
        started.await()
        f.credentials.value = verified("fixture-B", "generation-B")
        f.repo.balance("same-R", true)
        release.complete(Unit)
        assertTrue(old.await().isFailure)
        assertEquals(1, f.cache.writes)
        assertTrue(f.cache.values.keys.single().startsWith("electric.balance.fixture-B.generation-B"))
    }

    @Test fun statesDistinguishNoRoomsNoBalanceReadyPendingAndReadFailureWithRetainedData() = runBlocking {
        val f = Fixture()
        f.repo.restore()
        assertEquals(ElectricRepository.SessionState.VERIFIED_NO_ROOMS, f.repo.sessionState.value)
        f.repo.rooms(true)
        assertEquals(ElectricRepository.SessionState.VERIFIED_NO_ROOMS, f.repo.sessionState.value)
        f.gateway.handler = { call -> when (call.cmd) {
            "getbindroom" -> boundBody("rv-A")
            "h5_getstuindexpage" -> obj("""{"modlist":[]}""")
            else -> defaultBody(call)
        } }
        f.repo.rooms(true)
        assertNull(f.repo.balance("rv-A", true))
        assertEquals(ElectricRepository.SessionState.ROOM_NO_BALANCE, f.repo.sessionState.value)
        f.gateway.handler = { obj("""{"modlist":[{"todayuse":"1"}]}""") }
        assertEquals("", f.repo.balance("rv-A", true)!!.kwh)
        assertEquals(ElectricRepository.SessionState.ROOM_NO_BALANCE, f.repo.sessionState.value)
        f.gateway.handler = { obj("""{"modlist":[{"odd":"12","todayuse":"1","price":"0.5"}]}""") }
        val balance = f.repo.balance("rv-A", true)
        assertEquals(ElectricRepository.SessionState.READY, f.repo.sessionState.value)
        f.gateway.handler = { throw IOException("offline") }
        try { f.repo.balance("rv-A", true); fail("Expected read failure") } catch (_: IOException) { }
        assertEquals(ElectricRepository.SessionState.READ_FAILED_RETAINED, f.repo.sessionState.value)
        assertEquals(balance, f.repo.cachedBalance("rv-A"))
    }

    @Test fun existingRoomSelectionIsExactReadOnlyAndCannotBeForged() = runBlocking {
        val f = Fixture()
        f.gateway.handler = { call -> if (call.cmd == "getbindroom") boundBody("rv-owned") else defaultBody(call) }
        expectValidation { f.repo.selectBoundRoom("owned") }
        assertFalse(f.repo.isBound())
        f.repo.selectBoundRoom("rv-owned")
        assertTrue(f.repo.isBound())
        assertEquals(0, f.gateway.writes)
        assertEquals("rv-owned", f.credentials.value.electricSelectedRoom)
    }

    @Test fun explicitNoRoomsInvalidatesStaleLocalBindingButMalformedResponseRetainsIt() = runBlocking {
        val f = Fixture(verified().copy(electricAccount = "fixture-A", electricSelectedRoom = "old-R"))
        f.gateway.handler = { boundBody("old-R") }
        f.repo.rooms(true)
        assertTrue(f.repo.isBound())
        val oldCache = f.cache.values.toMap()
        f.gateway.handler = { obj("{}") }
        try { f.repo.rooms(true); fail("Malformed response must be a read failure") } catch (_: AppError.Upstream) { }
        assertEquals(oldCache, f.cache.values)
        assertTrue(f.repo.isBound())
        assertEquals(ElectricRepository.SessionState.READ_FAILED_RETAINED, f.repo.sessionState.value)
        f.gateway.handler = ::defaultBody
        f.repo.rooms(true)
        assertFalse(f.repo.isBound())
        assertEquals(ElectricRepository.SessionState.VERIFIED_NO_ROOMS, f.repo.sessionState.value)
    }

    @Test fun cachedBalanceAlsoAdvancesStateToReady() = runBlocking {
        val f = Fixture()
        f.gateway.handler = { call -> if (call.cmd == "getbindroom") boundBody("rv-A")
            else obj("""{"modlist":[{"odd":"12","todayuse":"1","price":"0.5"}]}""") }
        f.repo.balance("rv-A", true)
        f.repo.rooms(true)
        assertEquals(ElectricRepository.SessionState.ROOM_NO_BALANCE, f.repo.sessionState.value)
        f.repo.balance("rv-A")
        assertEquals(ElectricRepository.SessionState.READY, f.repo.sessionState.value)
        assertEquals(1, f.gateway.count("h5_getstuindexpage"))
    }

    @Test fun oldBindResponseCannotOverwriteAnotherSubjectsLocalConfiguration() = runBlocking {
        val f = Fixture()
        val snapshot = f.repo.prepareBinding(zone, build, floor, room)
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        f.gateway.handler = { call -> if (call.write) {
            started.complete(Unit)
            release.await()
            obj("""{"result":"0","roomverify":"rv-old-A"}""")
        } else defaultBody(call) }
        val pendingWrite = async { f.repo.submitBinding(snapshot) }
        started.await()
        f.credentials.value = verified("fixture-B", "generation-B").copy(
            electricAccount = "fixture-B", electricSelectedRoom = "rv-B",
            electricPendingBindings = f.credentials.value.electricPendingBindings,
        )
        release.complete(Unit)
        assertTrue(pendingWrite.await() is ElectricBindResult.Pending)
        assertEquals("fixture-B", f.credentials.value.electricAccount)
        assertEquals("rv-B", f.credentials.value.electricSelectedRoom)
        assertEquals("fixture-A", f.credentials.value.electricPendingBindings.single().snapshot.context.account)
        assertEquals(1, f.gateway.writes)
        assertEquals(0, f.cache.writes)
    }

    @Test fun saveThatPersistsThenReportsFailureStillHasPendingRecoveryAndDoesNotReplay() = runBlocking {
        val f = Fixture()
        val snapshot = f.repo.prepareBinding(zone, build, floor, room)
        f.credentials.rejectAfterSave = { it.electricSelectedRoom == "new-R" && it.electricPendingBindings.isEmpty() }
        f.gateway.handler = { call -> if (call.write) obj("""{"result":"0","roomverify":"new-R"}""") else defaultBody(call) }
        assertTrue(f.repo.submitBinding(snapshot) is ElectricBindResult.Pending)
        assertNotNull(f.repo.pendingBinding())
        assertEquals(ElectricRepository.SessionState.PENDING, f.repo.sessionState.value)
        assertTrue(f.repo.submitBinding(snapshot) is ElectricBindResult.Pending)
        f.credentials.rejectAfterSave = { false }
        f.gateway.handler = { call -> if (call.cmd == "getbindroom") boundBody("new-R") else defaultBody(call) }
        assertTrue(f.repo.recoverPendingBinding() is ElectricBindResult.Complete)
        assertNull(f.repo.pendingBinding())
        assertEquals(1, f.gateway.writes)
    }

    private suspend fun expectValidation(block: suspend () -> Any?) {
        try { block(); fail("Expected repository identity/path guard") } catch (_: AppError.Validation) { }
    }

    private fun verified(account: String = "fixture-A", generation: String = "generation-A") = CredentialStore.Credentials(
        jwStudentNo = account,
        electricAccount = account, electricGeneration = generation,
    )

    private inner class Fixture(initial: CredentialStore.Credentials = verified()) {
        val credentials = FakeCredentials(initial)
        val cache = FakeCache()
        val settings = FakeSettings()
        val gateway = FakeGateway()
        val repo = ElectricRepository(gateway, cache, credentials, settings)
    }

    private class FakeCredentials(var value: CredentialStore.Credentials) : CredentialAccess {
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

    private class FakeCache : EntityCache {
        val values = linkedMapOf<String, String>()
        var reads = 0
        var writes = 0
        override fun <T> read(key: String, serializer: KSerializer<T>): EntityStore.Entry<T>? {
            reads++
            return values[key]?.let { EntityStore.Entry(Json.decodeFromString(serializer, it), System.currentTimeMillis()) }
        }
        override fun <T> write(key: String, serializer: KSerializer<T>, data: T) {
            writes++
            values[key] = Json.encodeToString(serializer, data)
        }
        override fun remove(key: String) { values.remove(key) }
        override fun removeByPrefix(prefix: String) { values.keys.removeAll { it.startsWith(prefix) } }
    }

    private class FakeSettings : ElectricRoomSettings {
        override val lastElectricRoom = MutableStateFlow("")
        var fail = false
        override suspend fun setLastElectricRoom(value: String) {
            if (fail) throw IOException("settings disk unavailable")
            lastElectricRoom.value = value
        }
    }

    private data class Call(val context: ElectricRequestContext, val cmd: String, val extra: Map<String, String>, val write: Boolean)
    private class FakeGateway : ElectricGateway {
        val calls = mutableListOf<Call>()
        var handler: suspend (Call) -> JsonObject = ::defaultBody
        val writes get() = calls.count { it.write }
        fun count(cmd: String) = calls.count { it.cmd == cmd }
        override suspend fun request(context: ElectricRequestContext, cmd: String, extra: Map<String, String>, write: Boolean): JsonObject {
            val call = Call(context.copy(), cmd, extra.toMap(), write)
            calls += call
            return handler(call)
        }
    }

    companion object {
        private fun obj(raw: String) = Json.parseToJsonElement(raw).jsonObject
        private fun defaultBody(call: Call): JsonObject = when (call.cmd) {
            "getzonelist" -> obj("""{"list":[{"id":"Z","name":"园区"}]}""")
            "getbuildlist" -> obj("""{"list":[{"id":"B","name":"楼栋"}]}""")
            "getfloorlist" -> obj("""{"list":[{"id":"F","name":"楼层"}]}""")
            "getroomnumlist" -> obj("""{"list":[{"id":"R","name":"房间"}]}""")
            "getbindroom" -> obj("""{"result":"0","existflag":"0"}""")
            else -> obj("{}")
        }
        private fun boundBody(verify: String, room: String = "R", name: String = "宿舍") = obj(
            """{"result":"0","existflag":"1","roomverify":"$verify","roomfullname":"$name","zoneid":"Z","buildid":"B","floorid":"F","roomnum":"$room"}""",
        )
    }
}
