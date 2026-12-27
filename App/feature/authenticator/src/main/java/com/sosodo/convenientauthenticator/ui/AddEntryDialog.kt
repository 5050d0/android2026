package com.sosodo.convenientauthenticator.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import com.sosodo.convenientauthenticator.feature.R
import com.sosodo.convenientauthenticator.ui.theme.ConvenientAuthenticatorTheme

@Composable
fun AddEntryDialog(
    state: AddEntryUiState,
    onLinkChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onAdd: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_account_title)) },
        text = {
            OutlinedTextField(
                value = state.link,
                onValueChange = onLinkChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                label = { Text(stringResource(R.string.authenticator_link)) },
                placeholder = { Text("otpauth://totp/…") },
                singleLine = true,
                isError = state.error != null,
                supportingText = if (state.error != null) {
                    { Text(stringResource(state.error)) }
                } else null,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { onAdd() }),
            )

            LaunchedEffect(Unit) {
                focusRequester.requestFocus()
            }
        },
        confirmButton = {
            TextButton(onClick = onAdd, enabled = state.link.isNotBlank()) {
                Text(stringResource(R.string.add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Preview(name = "Add account", showBackground = true)
@Composable
private fun AddEntryDialogPreview() {
    ConvenientAuthenticatorTheme(dynamicColor = false) {
        AddEntryDialog(state = AddEntryUiState(), onLinkChange = {}, onDismiss = {}, onAdd = {})
    }
}
