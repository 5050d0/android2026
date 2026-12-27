package com.sosodo.convenientauthenticator.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sosodo.convenientauthenticator.feature.R
import com.sosodo.convenientauthenticator.ui.theme.ConvenientAuthenticatorTheme

@Composable
fun TotpBlock(
    entry: EntryUiState,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    nowMillis: () -> Long = { System.currentTimeMillis() },
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 96.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(86.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    progress = {
                        if (entry.expiresAt == 0L) 1f
                        else ((entry.expiresAt * 1000 - nowMillis()) / (entry.period * 1000f))
                            .coerceIn(0f, 1f)
                    },
                    modifier = Modifier.matchParentSize(),
                    color = if (entry.remaining <= 5) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.primary,
                    strokeWidth = 3.dp,
                )
                Text(
                    text = entry.issuer.take(1).uppercase(),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.displaySmall,
                )
            }

            Spacer(Modifier.width(20.dp))

            Column(
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = entry.issuer,
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                        )
                        Text(
                            text = entry.username,
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Icon(
                        painter = painterResource(if (entry.remote) R.drawable.ic_cloud else R.drawable.ic_device),
                        contentDescription = stringResource(if (entry.remote) R.string.remote_entry else R.string.local_entry),
                        modifier = Modifier.padding(end = 6.dp).size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Text(
                    text = entry.code,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.displayMedium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}


@Preview(name = "TOTP - Light", showBackground = true)
@Preview(
    name = "TOTP - Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
fun TotpBlockPreview() {
    ConvenientAuthenticatorTheme(dynamicColor = false) {
        TotpBlock(
            EntryUiState(
                id = "preview",
                issuer = "issuer",
                username = "user",
                code = "555 444"
            )
        )
    }
}
