package de.bananiboii.studienplaner.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.R

/** Gemeinsame Bausteine für die Bildschirme: Aktionen, Hinweise, Abschnittstitel, Hinweiskarte. */
@Composable
fun AddIconButton(
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    description: String = stringResource(R.string.event_add),
) {
    IconButton(
        onClick = onAdd,
        modifier = modifier.semantics { contentDescription = description },
    ) {
        AppIconView(AppIcon.PLUS)
    }
}

@Composable
fun RefreshIconButton(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    description: String = stringResource(R.string.week_refresh),
) {
    IconButton(
        onClick = onRefresh,
        enabled = !isRefreshing,
        modifier = modifier.semantics { this.contentDescription = description },
    ) {
        if (isRefreshing) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
        } else {
            AppIconView(AppIcon.REFRESH)
        }
    }
}

@Composable
private fun BannerSurface(
    message: String,
    actionLabel: String,
    actionEnabled: Boolean,
    onAction: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.screenHorizontal, vertical = 4.dp),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 10.dp),
            )
            TextButton(
                onClick = onAction,
                enabled = actionEnabled,
                modifier = Modifier.height(AppSpacing.buttonHeight),
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun StaleDataBanner(
    staleMessage: String?,
    isRefreshing: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (staleMessage == null) return
    BannerSurface(
        message = staleMessage,
        actionLabel = stringResource(R.string.action_retry),
        actionEnabled = !isRefreshing,
        onAction = onRetry,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = modifier,
    )
}

/** Sichtbarer Hinweis, wenn eine lokale Änderung nicht hochgeladen werden konnte. */
@Composable
fun PendingUploadBanner(
    isRetrying: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BannerSurface(
        message = stringResource(R.string.pending_upload_message),
        actionLabel = stringResource(R.string.pending_upload_retry),
        actionEnabled = !isRetrying,
        onAction = onRetry,
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = modifier,
    )
}

@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        if (count != null) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Einheitlicher Leerzustand und Hinweis auf allen Bildschirmen. */
@Composable
fun HintCard(
    text: String,
    modifier: Modifier = Modifier,
) {
    AppCard(modifier = modifier) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(AppSpacing.cardPadding),
        )
    }
}
