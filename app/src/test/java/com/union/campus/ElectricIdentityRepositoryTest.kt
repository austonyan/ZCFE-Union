package com.union.campus

import com.union.campus.core.AccountCheckState
import com.union.campus.core.AppError
import com.union.campus.data.remote.electric.ElectricBindResult
import com.union.campus.data.remote.electric.electricAccountPrefill
import com.union.campus.data.remote.electric.hasConfirmedElectricRoom
import com.union.campus.data.repo.ElectricRepository
import com.union.campus.data.store.CredentialStore
import com.union.campus.domain.BindWizardNode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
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
            { f.repo.unbindRooms(listOf("legacy-R")) },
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
        // 实测 bindroom 成功响应只有 result=0，不带 roomverify；仍应直接完成绑定。
        f.gateway.handler = { call -> if (call.write) jsonObjectOf("""{"result":"0","existflag":"0","message":"操作成功"}""") else defaultElectricBody(call) }
        assertTrue(f.repo.submitBinding(snapshot) is ElectricBindResult.Complete)
        assertEquals("any-student", f.credentials.value.electricAccount)
        assertEquals("", f.credentials.value.jwStudentNo)
        assertEquals("Z-B--F-R", f.credentials.value.electricSelectedRoom)
        val restored = ElectricRepository(f.gateway, f.cache, f.credentials, f.settings)
        restored.rooms(true)
        assertEquals("any-student", f.gateway.calls.last().context.account)
        assertEquals("any-student", f.gateway.calls.first { it.write }.context.account)
    }

    @Test fun checkAccountAlwaysForcesReadThroughAndSeparatesIdentityReachabilityAndRooms() = runBlocking {
        val f = Fixture()
        f.gateway.handler = { call -> if (call.cmd == "getbindroom") electricBoundBody("rv-A") else defaultElectricBody(call) }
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
        f.gateway.handler = ::defaultElectricBody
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
    }

    @Test fun invalidParentPathFailsBeforeConfirmationAndWrite() = runBlocking {
        val f = Fixture()
        f.gateway.handler = { call -> if (call.cmd == "getfloorlist") jsonObjectOf("""{"list":[]}""") else defaultElectricBody(call) }
        expectValidation { f.repo.prepareBinding(zone, build, floor, room) }
        assertEquals(0, f.gateway.writes)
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
                started.complete(Unit)
                release.await()
                jsonObjectOf("""{"result":"0","roomverify":"new-R"}""")
            } else defaultElectricBody(call)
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
        assertTrue(f.repo.isBound())
    }

    @Test fun bindroomSuccessWithoutRoomverifyCompletesWithDerivedVerify() = runBlocking {
        val f = Fixture()
        val snapshot = f.repo.prepareBinding(zone, build, floor, room)
        f.gateway.handler = { call -> if (call.write) jsonObjectOf("""{"result":"0","existflag":"0","message":"操作成功"}""") else defaultElectricBody(call) }
        val result = f.repo.submitBinding(snapshot)
        assertTrue(result is ElectricBindResult.Complete)
        assertEquals("Z-B--F-R", (result as ElectricBindResult.Complete).room.roomVerify)
        assertTrue(f.repo.isBound())
        assertEquals("Z-B--F-R", f.credentials.value.electricSelectedRoom)
        assertEquals("Z-B--F-R", f.settings.lastElectricRoom.value)
        assertEquals(1, f.gateway.writes)
    }

    @Test fun failedBindPropagatesWithoutBlockingLaterSubmissions() = runBlocking {
        val f = Fixture(verified().copy(electricAccount = "fixture-A", electricSelectedRoom = "old-R"))
        val snapshot = f.repo.prepareBinding(zone, build, floor, room)
        f.gateway.handler = { call -> if (call.write) throw IOException("offline") else defaultElectricBody(call) }
        try {
            f.repo.submitBinding(snapshot)
            fail("Expected write failure")
        } catch (_: IOException) { }
        assertEquals("old-R", f.credentials.value.electricSelectedRoom)
        assertTrue(f.repo.isBound())
        val next = f.repo.prepareBinding(zone, build, floor, room)
        f.gateway.handler = { call -> if (call.write) jsonObjectOf("""{"result":"0","existflag":"0"}""") else defaultElectricBody(call) }
        assertTrue(f.repo.submitBinding(next) is ElectricBindResult.Complete)
        assertEquals("Z-B--F-R", f.credentials.value.electricSelectedRoom)
        assertTrue(f.repo.isBound())
    }

    @Test fun failedBindResponseDoesNotCommitLocalConfiguration() = runBlocking {
        val f = Fixture(verified().copy(electricAccount = "fixture-A", electricSelectedRoom = "old-R"))
        val snapshot = f.repo.prepareBinding(zone, build, floor, room)
        f.gateway.handler = { call ->
            if (call.write) jsonObjectOf("""{"result":"-1","message":"绑定失败"}""")
            else defaultElectricBody(call)
        }

        try {
            f.repo.submitBinding(snapshot)
            fail("Expected business write failure")
        } catch (_: AppError.Upstream) { }

        assertEquals("fixture-A", f.credentials.value.electricAccount)
        assertEquals("old-R", f.credentials.value.electricSelectedRoom)
        assertTrue(f.repo.isBound())
        assertEquals(1, f.gateway.writes)
    }

    @Test fun localCredentialSaveFailureAfterUpstreamSuccessKeepsOldConfigAndAllowsSelectionFromRooms() = runBlocking {
        val f = Fixture(verified().copy(electricAccount = "fixture-A", electricSelectedRoom = "old-R"))
        val snapshot = f.repo.prepareBinding(zone, build, floor, room)
        f.credentials.reject = { it.electricSelectedRoom == "new-R" }
        f.gateway.handler = { call -> if (call.write) jsonObjectOf("""{"result":"0","roomverify":"new-R"}""") else defaultElectricBody(call) }
        try {
            f.repo.submitBinding(snapshot)
            fail("Expected local save failure")
        } catch (_: IOException) { }
        assertEquals("old-R", f.credentials.value.electricSelectedRoom)
        f.credentials.reject = { false }
        f.gateway.handler = { call -> if (call.cmd == "getbindroom") electricBoundBody("new-R") else defaultElectricBody(call) }
        f.repo.selectBoundRoom("new-R")
        assertEquals("new-R", f.credentials.value.electricSelectedRoom)
        assertEquals(1, f.gateway.writes)
    }

    @Test fun settingsMirrorFailureDoesNotFailConfirmedBindingOrRepeatWrite() = runBlocking {
        val f = Fixture()
        val snapshot = f.repo.prepareBinding(zone, build, floor, room)
        f.settings.fail = true
        f.gateway.handler = { call -> if (call.write) jsonObjectOf("""{"result":"0","existflag":"0"}""") else defaultElectricBody(call) }
        assertTrue(f.repo.submitBinding(snapshot) is ElectricBindResult.Complete)
        assertTrue(f.repo.isBound())
        assertEquals("Z-B--F-R", f.credentials.value.electricSelectedRoom)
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
                electricBoundBody("rv-A")
            } else electricBoundBody("rv-B")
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
        assertEquals("fixture-B", f.credentials.value.electricAccount)
    }

    @Test fun teachingLogoutAfterConfirmationDoesNotBlockElectricSubmit() = runBlocking {
        val f = Fixture()
        val snapshot = f.repo.prepareBinding(zone, build, floor, room)
        f.credentials.value = f.credentials.value.copy(jwStudentNo = "", jwCookie = "")
        f.gateway.handler = { call -> if (call.write) jsonObjectOf("""{"result":"0","roomverify":"new-R"}""") else defaultElectricBody(call) }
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
            jsonObjectOf("""{"modlist":[{"odd":"12","todayuse":"1","price":"0.5"}]}""")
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

    @Test fun statesDistinguishNoRoomsNoBalanceReadyAndReadFailureWithRetainedData() = runBlocking {
        val f = Fixture()
        f.repo.restore()
        assertEquals(ElectricRepository.SessionState.VERIFIED_NO_ROOMS, f.repo.sessionState.value)
        f.repo.rooms(true)
        assertEquals(ElectricRepository.SessionState.VERIFIED_NO_ROOMS, f.repo.sessionState.value)
        f.gateway.handler = { call -> when (call.cmd) {
            "getbindroom" -> electricBoundBody("rv-A")
            "h5_getstuindexpage" -> jsonObjectOf("""{"modlist":[]}""")
            else -> defaultElectricBody(call)
        } }
        f.repo.rooms(true)
        assertNull(f.repo.balance("rv-A", true))
        assertEquals(ElectricRepository.SessionState.ROOM_NO_BALANCE, f.repo.sessionState.value)
        f.gateway.handler = { jsonObjectOf("""{"modlist":[{"todayuse":"1"}]}""") }
        assertEquals("", f.repo.balance("rv-A", true)!!.kwh)
        assertEquals(ElectricRepository.SessionState.ROOM_NO_BALANCE, f.repo.sessionState.value)
        f.gateway.handler = { jsonObjectOf("""{"modlist":[{"odd":"12","todayuse":"1","price":"0.5"}]}""") }
        val balance = f.repo.balance("rv-A", true)
        assertEquals(ElectricRepository.SessionState.READY, f.repo.sessionState.value)
        f.gateway.handler = { throw IOException("offline") }
        try { f.repo.balance("rv-A", true); fail("Expected read failure") } catch (_: IOException) { }
        assertEquals(ElectricRepository.SessionState.READ_FAILED_RETAINED, f.repo.sessionState.value)
        assertEquals(balance, f.repo.cachedBalance("rv-A"))
    }

    @Test fun existingRoomSelectionIsExactReadOnlyAndCannotBeForged() = runBlocking {
        val f = Fixture()
        f.gateway.handler = { call -> if (call.cmd == "getbindroom") electricBoundBody("rv-owned") else defaultElectricBody(call) }
        expectValidation { f.repo.selectBoundRoom("owned") }
        assertFalse(f.repo.isBound())
        f.repo.selectBoundRoom("rv-owned")
        assertTrue(f.repo.isBound())
        assertEquals(0, f.gateway.writes)
        assertEquals("rv-owned", f.credentials.value.electricSelectedRoom)
    }

    @Test fun explicitNoRoomsInvalidatesStaleLocalBindingButMalformedResponseRetainsIt() = runBlocking {
        val f = Fixture(verified().copy(electricAccount = "fixture-A", electricSelectedRoom = "old-R"))
        f.gateway.handler = { electricBoundBody("old-R") }
        f.repo.rooms(true)
        assertTrue(f.repo.isBound())
        val oldCache = f.cache.values.toMap()
        f.gateway.handler = { jsonObjectOf("{}") }
        try { f.repo.rooms(true); fail("Malformed response must be a read failure") } catch (_: AppError.Upstream) { }
        assertEquals(oldCache, f.cache.values)
        assertTrue(f.repo.isBound())
        assertEquals(ElectricRepository.SessionState.READ_FAILED_RETAINED, f.repo.sessionState.value)
        f.gateway.handler = ::defaultElectricBody
        f.repo.rooms(true)
        assertFalse(f.repo.isBound())
        assertEquals(ElectricRepository.SessionState.VERIFIED_NO_ROOMS, f.repo.sessionState.value)
    }

    @Test fun cachedBalanceAlsoAdvancesStateToReady() = runBlocking {
        val f = Fixture()
        f.gateway.handler = { call -> if (call.cmd == "getbindroom") electricBoundBody("rv-A")
            else jsonObjectOf("""{"modlist":[{"odd":"12","todayuse":"1","price":"0.5"}]}""") }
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
            jsonObjectOf("""{"result":"0","roomverify":"rv-old-A"}""")
        } else defaultElectricBody(call) }
        val pendingWrite = async { runCatching { f.repo.submitBinding(snapshot) } }
        started.await()
        f.credentials.value = verified("fixture-B", "generation-B").copy(
            electricAccount = "fixture-B", electricSelectedRoom = "rv-B",
        )
        release.complete(Unit)
        val failure = pendingWrite.await().exceptionOrNull()
        assertTrue(failure is AppError.Validation)
        assertEquals("fixture-B", f.credentials.value.electricAccount)
        assertEquals("rv-B", f.credentials.value.electricSelectedRoom)
        assertEquals(1, f.gateway.writes)
        assertEquals(0, f.cache.writes)
    }

    @Test fun saveThatPersistsThenReportsFailurePropagatesWithoutPendingState() = runBlocking {
        val f = Fixture()
        val snapshot = f.repo.prepareBinding(zone, build, floor, room)
        f.credentials.rejectAfterSave = { it.electricSelectedRoom == "new-R" }
        f.gateway.handler = { call -> if (call.write) jsonObjectOf("""{"result":"0","roomverify":"new-R"}""") else defaultElectricBody(call) }
        try {
            f.repo.submitBinding(snapshot)
            fail("Expected local save verification failure")
        } catch (_: IOException) { }
        assertEquals("new-R", f.credentials.value.electricSelectedRoom)
        val restored = ElectricRepository(f.gateway, f.cache, f.credentials, f.settings)
        restored.restore()
        assertEquals(ElectricRepository.SessionState.ROOM_NO_BALANCE, restored.sessionState.value)
        assertTrue(restored.isBound())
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
        val credentials = FakeElectricCredentials(initial)
        val cache = MemoryEntityCache(now = { System.currentTimeMillis() })
        val settings = FakeElectricSettings()
        val gateway = FakeElectricGateway()
        val repo = ElectricRepository(gateway, cache, credentials, settings)
    }
}
