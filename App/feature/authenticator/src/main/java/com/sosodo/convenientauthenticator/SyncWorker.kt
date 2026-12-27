package com.sosodo.convenientauthenticator

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.*
import com.sosodo.convenientauthenticator.data.*
import com.sosodo.convenientauthenticator.domain.ALL_GROUP
import com.sosodo.convenientauthenticator.domain.NetworkError
import com.sosodo.convenientauthenticator.feature.R
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first

internal const val SYNC_NAME = "sync-server-entries"

internal fun WorkManager.syncEntries() = enqueueUniqueWork(
    SYNC_NAME, ExistingWorkPolicy.KEEP,
    OneTimeWorkRequestBuilder<SyncWorker>()
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
        .build(),
)

class SyncSchedule(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        WorkManager.getInstance(applicationContext).syncEntries().await()
        return Result.success()
    }
}

class SyncWorker internal constructor(
    context: Context,
    params: WorkerParameters,
    private val dao: EntryDao,
    private val remote: RemoteEntrySource,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val state = SyncState(status = "running", snapshot = dao.lastSync()?.snapshot)
        val rows = linkedMapOf<String, EntryEntity>()
        var pages = 0

        suspend fun failed(temporary: Boolean): Result {
            val retry = temporary && runAttemptCount < 2
            dao.setSync(state.copy(status = if (retry) "retry" else "failed", pages = pages))
            return if (retry) Result.retry() else Result.failure()
        }

        dao.setSync(state)
        do {
            val page = remote.load("", ALL_GROUP, pages + 1)
            if (page.error != null) {
                return failed(
                    when (page.error) {
                        NetworkError.Offline, NetworkError.Timeout, NetworkError.Server,
                        NetworkError.RateLimited -> true

                        else -> false
                    }
                )
            }
            if (page.hasMore && page.items.isEmpty()) return failed(false)
            val now = System.currentTimeMillis() / 1000
            for (entry in page.items) {
                val row = entry.remoteRow(now)
                if (rows.put(row.id, row) != null) return failed(true)
            }
            pages++
            dao.setSync(state.copy(pages = pages))
        } while (page.hasMore)

        currentCoroutineContext().ensureActive()
        val completed =
            SyncState(status = "done", pages = pages, snapshot = rows.keys.joinToString(","))
        try {
            dao.replaceRemote(rows.values.toList(), completed)
        } catch (_: IllegalArgumentException) {
            return failed(false)
        }
        val previous = state.snapshot?.split(',')?.filter { it.isNotBlank() }?.toSet()
        if (previous != null && previous != rows.keys &&
            applicationContext.settings.data.first()[NOTIFY_CHANGES] == true
        ) {
            notifyChanges((rows.keys - previous).size, (previous - rows.keys).size)
        }
        return Result.success()
    }

    private fun notifyChanges(added: Int, removed: Int) = with(applicationContext) {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return@with
        val manager = getSystemService(NotificationManager::class.java) ?: return@with
        val channel = "entry_changes"
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(
                    channel,
                    getString(R.string.sync_changes),
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
        manager.notify(
            10, NotificationCompat.Builder(this, channel)
                .setSmallIcon(R.drawable.ic_cloud)
                .setContentTitle(getString(R.string.sync_changes))
                .setContentText(getString(R.string.sync_counts, added, removed))
                .setAutoCancel(true)
                .build()
        )
    }
}
