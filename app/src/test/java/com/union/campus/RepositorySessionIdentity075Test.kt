package com.union.campus

import com.union.campus.data.repo.RepositorySessionIdentity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RepositorySessionIdentity075Test {
    @Test fun transitionMakesTokenUnavailableAndSeparatesSameAccountReLogin() {
        val identity = RepositorySessionIdentity()
        val subject = "account-a"

        val first = identity.snapshot { subject }
        identity.begin()
        assertNull("过渡期不得给 Todo 使用身份", identity.snapshot { subject })
        identity.end()

        val second = identity.snapshot { subject }
        assertNotEquals("同账号重新登录也必须是新代次", first, second)
    }

    @Test fun transitionAlwaysEndsAfterFailureAndCancellation() = runBlocking {
        val identity = RepositorySessionIdentity()
        val subject = "account-a"
        val original = identity.snapshot { subject }
        assertNotNull(original)

        val failure = runCatching {
            identity.transition<Unit> {
                assertNull(identity.snapshot { subject })
                throw IllegalStateException("fixture")
            }
        }.exceptionOrNull()
        assertTrue(failure is IllegalStateException)
        val afterFailure = identity.snapshot { subject }
        assertNotNull(afterFailure)
        assertNotEquals(original, afterFailure)

        val cancellation = runCatching {
            identity.transition<Unit> {
                assertNull(identity.snapshot { subject })
                throw CancellationException("fixture")
            }
        }.exceptionOrNull()
        assertTrue(cancellation is CancellationException)
        val afterCancellation = identity.snapshot { subject }
        assertNotNull(afterCancellation)
        assertNotEquals(original, afterCancellation)
        assertNotEquals(afterFailure, afterCancellation)
        assertNotEquals("旧token之后也不能重新有效", original, identity.snapshot { subject })
    }
}
