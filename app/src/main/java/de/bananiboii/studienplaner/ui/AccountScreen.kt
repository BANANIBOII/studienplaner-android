package de.bananiboii.studienplaner.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.BuildConfig
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.AuthSession
import de.bananiboii.studienplaner.ui.components.AppCard
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.SubScreenHeader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AccountScreen(
    session: AuthSession,
    dataState: DataUiState,
    onBack: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val dataError = dataState.error

    Column(modifier = modifier.fillMaxSize()) {
        SubScreenHeader(
            title = stringResource(R.string.account_title),
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = AppSpacing.wideContent)
                .fillMaxWidth()
                .align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppSpacing.screenHorizontal)
                .padding(top = AppSpacing.contentTop, bottom = AppSpacing.contentBottom),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.section),
        ) {
            AppCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(AppSpacing.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.account_signed_in_as),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = session.email,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            AppCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(AppSpacing.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.account_data_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val doc = dataState.doc
                    if (doc != null) {
                        Text(
                            text = stringResource(
                                R.string.account_data_counts,
                                doc.events.size,
                                doc.modules.size,
                                doc.todos.size,
                                doc.cards.size,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(
                                R.string.account_updated_at,
                                formatTimestamp(doc.updatedAt),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val status = when {
                            dataState.isLoading -> stringResource(R.string.account_sync_loading)
                            dataError != null -> stringResource(R.string.account_sync_stale)
                            else -> stringResource(R.string.account_sync_ok)
                        }
                        Text(
                            text = status,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (dataError != null) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    } else {
                        Text(
                            text = if (dataState.isLoading) {
                                stringResource(R.string.account_sync_loading)
                            } else {
                                stringResource(R.string.account_data_none)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (dataError != null) {
                        Text(
                            text = stringResource(dataError.messageRes()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppSpacing.buttonHeight),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.action_sign_out))
            }
            Text(
                text = stringResource(
                    R.string.settings_version,
                    BuildConfig.VERSION_NAME,
                    BuildConfig.VERSION_CODE,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun formatTimestamp(millis: Long): String {
    if (millis <= 0L) return "–"
    return SimpleDateFormat("dd.MM.yyyy, HH:mm", Locale.GERMANY).format(Date(millis))
}
