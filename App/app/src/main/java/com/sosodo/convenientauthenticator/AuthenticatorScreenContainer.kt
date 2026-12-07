package com.sosodo.convenientauthenticator

import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle

@Composable
internal fun AuthenticatorScreenContainer(viewModel: AuthenticatorViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val message = state.messages.firstOrNull()
    if (message != null) {
        val text = stringResource(message.text)
        LaunchedEffect(lifecycle, message.id, text) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                snackbarHostState.showSnackbar(text)
                viewModel.onAction(AuthenticatorAction.MessageShown(message.id))
            }
        }
    }

    AuthenticatorScreen(
        state = state,
        onAction = viewModel::onAction,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    )
}
