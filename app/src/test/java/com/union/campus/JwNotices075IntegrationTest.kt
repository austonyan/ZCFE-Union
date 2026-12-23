package com.union.campus

import com.union.campus.core.AppError
import com.union.campus.data.remote.jw.JwClient
import com.union.campus.data.remote.jw.JwEndpoints
import com.union.campus.data.remote.jw.UnionCookieJar
import com.union.campus.data.repo.JwRepository
import com.union.campus.data.repo.JwRepositorySettings
import com.union.campus.data.store.CredentialAccess
import com.union.campus.data.store.CredentialStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Real repository/client parsing over loopback HTTP; no real account or remote writes. */
class JwNotices075IntegrationTest {
    @Test fun firstLoadFailureIsNotReportedAsEmptySuccess() = runBlocking {
        Fixture().use { f ->
            f.news = "<html>upstream unavailable</html>"
            assertTrue(runCatching { f.repo.notices() }.exceptionOrNull() is AppError.Upstream)
        }
    }

    @Test fun eitherEndpointFailurePreservesCompletePreviousCacheAndRetryRecovers() = runBlocking {
        Fixture().use { f ->
            val previous = f.repo.notices(forceRefresh = true)
            assertEquals(2, previous.size)
            for (failedNews in listOf(true, false)) {
                f.news = if (failedNews) UNAVAILABLE else EMPTY
                f.changes = if (failedNews) EMPTY else UNAVAILABLE
                assertTrue(runCatching { f.repo.notices(forceRefresh = true) }.exceptionOrNull() is AppError.Upstream)
                assertEquals("failed refresh must not replace the old complete cache", previous, f.repo.notices())
            }
            f.news = NEWS
            f.changes = CHANGES
            assertEquals(previous, f.repo.notices(forceRefresh = true))
        }
    }

    @Test fun sessionExpiryFromEitherEndpointReachesCallerAndKeepsCache() = runBlocking {
        Fixture().use { f ->
            val previous = f.repo.notices(forceRefresh = true)
            for (expiredNews in listOf(true, false)) {
                f.news = if (expiredNews) EXPIRED else EMPTY
                f.changes = if (expiredNews) EMPTY else EXPIRED
                assertTrue(runCatching { f.repo.notices(forceRefresh = true) }.exceptionOrNull() is AppError.AuthExpired)
                assertEquals(previous, f.repo.notices())
            }
        }
    }

    @Test fun successfulEmptyRefreshReplacesOldNoticeCache() = runBlocking {
        Fixture().use { f ->
            assertEquals(2, f.repo.notices(forceRefresh = true).size)
            f.news = EMPTY
            f.changes = EMPTY
            assertTrue(f.repo.notices(forceRefresh = true).isEmpty())
            f.news = UNAVAILABLE
            assertTrue("ordinary reads must see the authoritative empty cache", f.repo.notices().isEmpty())
        }
    }

    private class Fixture : AutoCloseable {
        @Volatile var news = NEWS
        @Volatile var changes = CHANGES
        private val server = LocalHttp075Fixture { request ->
            LocalHttp075Fixture.Response(when (request.path) {
                "/wap/edunews.action" -> news
                "/wap/MyTkXx.action" -> changes
                else -> error("unexpected local endpoint ${request.path}")
            })
        }
        private val credentials = object : CredentialAccess {
            private var value = CredentialStore.Credentials(jwStudentNo = "synthetic-notices")
            override fun load() = value
            override fun save(credentials: CredentialStore.Credentials) { value = credentials }
        }
        private val settings = object : JwRepositorySettings {
            override val currentSemesterDm = MutableStateFlow("20260")
            override suspend fun setCurrentSemesterDm(value: String) { currentSemesterDm.value = value }
            override suspend fun setFirstWeekStart(value: Long) = Unit
        }
        val repo = JwRepository(
            JwClient(UnionCookieJar(), JwEndpoints(jwUrl = server.root)),
            MemoryEntityCache(now = { System.currentTimeMillis() }), credentials, settings,
        )
        override fun close() = server.close()
    }

    companion object {
        private const val EMPTY = """{"resultSet":[]}"""
        private const val NEWS = """{"resultSet":[{"title":"fixture notice","time":"2026-12-22"}]}"""
        private const val CHANGES = """{"resultSet":[{"kc":"fixture course","tklx":"调课"}]}"""
        private const val EXPIRED = """{"type":"invalidSession"}"""
        private const val UNAVAILABLE = "<html>upstream unavailable</html>"
    }
}
