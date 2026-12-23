package com.union.campus.data.repo

import com.union.campus.domain.FreeClassroom
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** 仅合并在途请求；最后一位调用者离开时立即移除并取消底层查询。 */
internal class ClassroomQueries(private val fetch: suspend (String, String) -> List<FreeClassroom>) {
    private data class Key(val session: RepositorySessionToken, val date: String, val building: String)
    private class Flight(val task: Deferred<List<FreeClassroom>>, var readers: Int = 0)
    private val flights = mutableMapOf<Key, Flight>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun query(session: RepositorySessionToken, date: String, building: String): List<FreeClassroom> {
        currentCoroutineContext().ensureActive()
        val key = Key(session, date, building)
        val flight = synchronized(flights) {
            val current = flights[key]?.takeUnless { it.task.isCompleted }
                ?: Flight(scope.async(start = CoroutineStart.LAZY) { fetch(date, building) })
                    .also { flights[key] = it }
            current.readers++
            current
        }
        try {
            return flight.task.await()
        } finally {
            val last = synchronized(flights) {
                flight.readers--
                if (flight.readers == 0) flights.remove(key, flight)
                flight.readers == 0
            }
            if (last) flight.task.cancel()
        }
    }
}
