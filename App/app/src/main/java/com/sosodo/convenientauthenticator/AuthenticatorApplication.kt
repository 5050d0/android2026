package com.sosodo.convenientauthenticator

import android.app.Application
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class AuthenticatorApplication : Application(), Configuration.Provider {
    @Inject lateinit var workers: SyncWorkerFactory

    override val workManagerConfiguration
        get() = Configuration.Builder().setWorkerFactory(workers).build()

    override fun onCreate() {
        super.onCreate()
        scheduleSync(this)
    }
}
