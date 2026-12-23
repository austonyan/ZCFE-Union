package com.union.campus.data.repo

import com.union.campus.data.store.SettingsStore
import kotlinx.coroutines.flow.Flow

/** Existing semester/anchor settings only; no alternate repository behavior. */
internal interface JwRepositorySettings {
    val currentSemesterDm: Flow<String>
    suspend fun setCurrentSemesterDm(value: String)
    suspend fun setFirstWeekStart(value: Long)
}

internal class JwSettingsStoreAccess(private val settings: SettingsStore) : JwRepositorySettings {
    override val currentSemesterDm get() = settings.currentSemesterDm
    override suspend fun setCurrentSemesterDm(value: String) { settings.setCurrentSemesterDm(value) }
    override suspend fun setFirstWeekStart(value: Long) { settings.setFirstWeekStart(value) }
}
