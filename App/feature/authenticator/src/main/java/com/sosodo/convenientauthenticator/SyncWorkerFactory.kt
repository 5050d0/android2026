package com.sosodo.convenientauthenticator

import android.content.Context
import androidx.work.*
import com.sosodo.convenientauthenticator.data.EntryDao
import com.sosodo.convenientauthenticator.data.RemoteEntrySource
import java.util.concurrent.TimeUnit
import javax.inject.Inject

class SyncWorkerFactory @Inject internal constructor(
    private val dao: EntryDao,
    private val remote: RemoteEntrySource,
) : WorkerFactory() {
    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters,
    ): ListenableWorker? {
        if (workerClassName != SyncWorker::class.java.name) return null
        return SyncWorker(appContext, workerParameters, dao, remote)
    }
}

fun scheduleSync(context: Context) {
    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        "schedule-$SYNC_NAME", ExistingPeriodicWorkPolicy.KEEP,
        PeriodicWorkRequestBuilder<SyncSchedule>(15, TimeUnit.MINUTES).build(),
    )
}
