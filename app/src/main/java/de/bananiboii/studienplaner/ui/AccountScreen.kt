package de.bananiboii.studienplaner.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.BuildConfig
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.AuthSession
import de.bananiboii.studienplaner.ui.components.ErrorBanner
import de.bananiboii.studienplaner.ui.theme.StudienplanerTheme

@Composable
fun AccountScreen(
    session: AuthSession,
    dataState: DataUiState,
    onLoadDocument: () -> Unit,
    onLocalChange: () -> Unit,
    onUpload: () -> Unit,
    onReload: () -> Unit,
    onSignOut: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.start_kicker),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onOpenSettings) {
                    Text(stringResource(R.string.settings_title))
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.account_headline),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = stringResource(R.string.account_text),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.account_email_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = session.email,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.account_data_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.account_data_text),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = stringResource(
                                R.string.data_summary_counts,
                                dataState.eventCount,
                                dataState.moduleCount,
                                dataState.todoCount,
                                dataState.cardCount,
                                dataState.trashCount,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.data_updated_at, dataState.updatedAt),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val remoteStamp = dataState.remoteUpdatedAt
                        Text(
                            text = if (remoteStamp != null) {
                                stringResource(R.string.data_remote_stamp, remoteStamp)
                            } else {
                                stringResource(R.string.data_remote_stamp_none)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = if (dataState.pendingUpload) {
                                stringResource(R.string.data_pending)
                            } else {
                                stringResource(R.string.data_up_to_date)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (dataState.pendingUpload) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                        Text(
                            text = dataState.testTodo?.let { todo ->
                                stringResource(
                                    R.string.data_test_todo,
                                    todo.title,
                                    stringResource(if (todo.done) R.string.data_todo_done else R.string.data_todo_open),
                                    todo.id,
                                )
                            } ?: stringResource(R.string.data_test_todo_none),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )

                        Button(
                            onClick = onLoadDocument,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            enabled = !dataState.busy,
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Text(stringResource(R.string.data_action_load))
                        }
                        OutlinedButton(
                            onClick = onLocalChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            enabled = !dataState.busy,
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Text(stringResource(R.string.data_action_local_change))
                        }
                        OutlinedButton(
                            onClick = onUpload,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            enabled = !dataState.busy,
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Text(stringResource(R.string.data_action_upload))
                        }
                        OutlinedButton(
                            onClick = onReload,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            enabled = !dataState.busy,
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Text(stringResource(R.string.data_action_reload))
                        }

                        DataStatusText(dataState.status)

                        if (dataState.conflicts.isEmpty()) {
                            Text(
                                text = stringResource(R.string.data_conflicts_none),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.data_conflicts_title),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                            dataState.conflicts.forEach { conflict ->
                                Text(
                                    text = stringResource(
                                        R.string.data_conflict_line,
                                        conflict.kindLabel(),
                                        conflict.localTitle(),
                                        conflict.id,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.action_sign_out))
                }
            }

            Text(
                text = stringResource(R.string.start_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 20.dp),
            )
        }
    }
}

@Composable
private fun DataStatusText(status: DataTestStatus) {
    when (status) {
        DataTestStatus.Idle -> Text(
            text = stringResource(R.string.data_status_idle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DataTestStatus.Working -> Text(
            text = stringResource(R.string.data_status_working),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        is DataTestStatus.Synced -> Text(
            text = when {
                status.uploaded -> stringResource(R.string.data_status_synced_and_uploaded)
                status.loadedFromServer -> stringResource(R.string.data_status_synced_from_server)
                else -> stringResource(R.string.data_status_synced_from_cache)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        is DataTestStatus.LocalChangeSet -> Text(
            text = stringResource(R.string.data_status_local_change),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        is DataTestStatus.Uploaded -> Text(
            text = stringResource(R.string.data_status_uploaded, status.remoteUpdatedAt ?: "–"),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        is DataTestStatus.Reloaded -> if (status.testTodoFound) {
            val stateText = stringResource(
                if (status.testTodoDone == true) R.string.data_todo_done else R.string.data_todo_open,
            )
            Text(
                text = stringResource(R.string.data_status_reloaded_found, stateText),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        } else {
            Text(
                text = stringResource(R.string.data_status_reloaded_missing),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        is DataTestStatus.Error -> ErrorBanner(
            message = stringResource(status.failure.messageRes()),
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 760)
@Composable
private fun AccountScreenPreview() {
    StudienplanerTheme(darkTheme = false, dynamicColor = false) {
        AccountScreen(
            session = AuthSession(
                accessToken = "preview",
                refreshToken = "preview",
                expiresAtEpochSeconds = 0L,
                userId = "preview",
                email = "name@beispiel.de",
            ),
            dataState = DataUiState(
                status = DataTestStatus.Idle,
                todoCount = 4,
                testTodo = TestTodoUi(id = "abc123", title = "Android-Test", done = false),
            ),
            onLoadDocument = {},
            onLocalChange = {},
            onUpload = {},
            onReload = {},
            onSignOut = {},
            onOpenSettings = {},
        )
    }
}
