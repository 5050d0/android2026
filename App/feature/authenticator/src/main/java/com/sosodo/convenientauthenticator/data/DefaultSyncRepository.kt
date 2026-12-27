package com.sosodo.convenientauthenticator.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.await
import com.sosodo.convenientauthenticator.SYNC_NAME
import com.sosodo.convenientauthenticator.domain.ALL_GROUP
import com.sosodo.convenientauthenticator.domain.SyncProgress
import com.sosodo.convenientauthenticator.domain.SyncRepository
import com.sosodo.convenientauthenticator.domain.SyncStatus
import com.sosodo.convenientauthenticator.syncEntries
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.*

internal val Context.settings by preferencesDataStore("settings")
private val GROUP_KEY = stringPreferencesKey("authenticator.group")
internal val NOTIFY_CHANGES = booleanPreferencesKey("notify_entry_changes")

internal class DefaultSyncRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val dao: EntryDao,
    private val manager: WorkManager,
) : SyncRepository {
    private val settings = context.settings
    override val group = settings.data.map { it[GROUP_KEY] ?: ALL_GROUP }
    override val notifyChanges = settings.data.map { it[NOTIFY_CHANGES] ?: false }
    override val completed = dao.syncState().drop(1).filter { it?.status == "done" }.map { Unit }
    private val work = manager.getWorkInfosForUniqueWorkFlow(SYNC_NAME)
        .map { jobs -> jobs.firstOrNull { !it.state.isFinished }?.state }
        .distinctUntilChanged()

    override val progress = combine(dao.syncState(), work) { sync, job ->
        val status = when {
            job == WorkInfo.State.RUNNING -> SyncStatus.Running
            job != null && sync?.status == "retry" -> SyncStatus.Retry
            job != null -> SyncStatus.Waiting
            sync?.status == "failed" -> SyncStatus.Failed
            else -> SyncStatus.Idle
        }
        SyncProgress(status, sync?.pages ?: 0)
    }

    override suspend fun selectGroup(group: String) {
        settings.edit { it[GROUP_KEY] = group }
    }

    override suspend fun notifyChanges(enabled: Boolean) {
        settings.edit { it[NOTIFY_CHANGES] = enabled }
    }

    override fun sync() {
        manager.syncEntries()
    }

    override suspend fun cancel() {
        manager.cancelUniqueWork(SYNC_NAME).await()
        dao.lastSync()?.let { dao.setSync(it.copy(status = "cancelled")) }
    }
}
