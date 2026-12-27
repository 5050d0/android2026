package com.sosodo.convenientauthenticator

import android.content.Intent
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.sosodo.convenientauthenticator.ui.theme.ConvenientAuthenticatorTheme

class MainActivity : ComponentActivity() {
    val tag = "MainActivityLifecycle"

    private val authenticatorViewModel: AuthenticatorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.i(tag, "onCreate: restoringState=${savedInstanceState != null}")
        enableEdgeToEdge()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "schedule-$SYNC_NAME", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<SyncSchedule>(15, TimeUnit.MINUTES).build(),
        )

        if (savedInstanceState == null) handleLink(intent)

        setContent {
            ConvenientAuthenticatorTheme {
                AuthenticatorScreenContainer(authenticatorViewModel)
            }
        }
    }


    override fun onStart() {
        super.onStart()
        Log.i(tag, "onStart")
    }

    override fun onResume() {
        super.onResume()
        Log.i(tag, "onResume")
    }

    override fun onPause() {
        super.onPause()
        Log.i(tag, "onPause")
    }

    override fun onStop() {
        super.onStop()
        Log.i(tag, "onStop")
    }

    override fun onRestart() {
        super.onRestart()
        Log.i(tag, "onRestart")
    }

    override fun onDestroy() {
        Log.i(tag, "onDestroy")
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        Log.i(tag, "onNewIntent")
        setIntent(intent)
        handleLink(intent)
    }

    private fun handleLink(intent: Intent) {
        if (intent.action != Intent.ACTION_VIEW) return

        val uri = intent.data ?: return
        val action = when {
            uri.scheme == "otpauth" && uri.authority == "totp" ->
                AuthenticatorAction.ImportLinkReceived(uri.toString())
            uri.scheme == "convenientauthenticator" ->
                entryIdFromLink(uri.toString())?.let { AuthenticatorAction.OpenEntryLink(it) }
                    ?: AuthenticatorAction.InvalidEntryLink
            else -> return
        }
        authenticatorViewModel.onAction(action)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        Log.i(tag, "onSaveInstanceState")
        super.onSaveInstanceState(outState)
    }
}
