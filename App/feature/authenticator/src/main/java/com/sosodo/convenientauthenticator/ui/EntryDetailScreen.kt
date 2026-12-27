package com.sosodo.convenientauthenticator.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.sosodo.convenientauthenticator.feature.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EntryDetailScreen(
    entry: EntryUiState?,
    draft: EntryEditDraft?,
    onBack: () -> Unit,
    onChange: (EntryEditDraft) -> Unit,
    onSave: () -> Unit,
    snackbarHost: @Composable () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.entry_detail)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.navigate_back),
                        )
                    }
                },
            )
        },
        snackbarHost = snackbarHost,
    ) { insets ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .consumeWindowInsets(insets)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (entry == null) {
                Text(stringResource(R.string.entry_not_found))
            } else {
                Text(
                    text = entry.code,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (entry.remote) {
                    Text(entry.issuer, style = MaterialTheme.typography.titleLarge)
                    Text(entry.username)
                    Text(entry.group)
                    Text(stringResource(R.string.remote_entry))
                    return@Column
                }
                val savedFields = entry.toEditDraft()
                val fields = draft ?: savedFields
                EntryEditFields(
                    draft = fields,
                    onChange = onChange,
                    onSave = onSave,
                    canSave = fields.canSave && fields != savedFields,
                )
            }
        }
    }
}

@Composable
private fun EntryEditFields(
    draft: EntryEditDraft,
    onChange: (EntryEditDraft) -> Unit,
    onSave: () -> Unit,
    canSave: Boolean,
) {
    OutlinedTextField(
        value = draft.issuer,
        onValueChange = { onChange(draft.copy(issuer = it)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.entry_issuer)) },
        singleLine = true,
    )
    OutlinedTextField(
        value = draft.username,
        onValueChange = { onChange(draft.copy(username = it)) },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.entry_username)) },
        singleLine = true,
    )
    Text(stringResource(R.string.entry_group))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ENTRY_GROUPS.forEach { group ->
            FilterChip(
                selected = draft.group == group,
                onClick = { onChange(draft.copy(group = group)) },
                label = { Text(group) },
            )
        }
    }
    Button(onClick = onSave, enabled = canSave) {
        Text(stringResource(R.string.save_entry))
    }
}

@Composable
internal fun EntryDetailPlaceholder() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(R.string.select_entry), textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.error
        )
    }
}
