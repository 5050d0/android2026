package com.sosodo.convenientauthenticator.domain

import kotlinx.coroutines.flow.Flow

internal enum class SyncStatus { Idle, Waiting, Running, Retry, Failed }

internal data class SyncProgress(val status: SyncStatus, val pages: Int)

internal interface SyncRepository {
    val group: Flow<String>
    val notifyChanges: Flow<Boolean>
    val progress: Flow<SyncProgress>
    val completed: Flow<Unit>
    suspend fun selectGroup(group: String)
    suspend fun notifyChanges(enabled: Boolean)
    fun sync()
    suspend fun cancel()
}
