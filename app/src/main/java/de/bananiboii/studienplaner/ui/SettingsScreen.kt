package de.bananiboii.studienplaner.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.BuildConfig
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.AuthSession
import de.bananiboii.studienplaner.data.ThemeMode
import de.bananiboii.studienplaner.data.UpdateError
import de.bananiboii.studienplaner.data.UpdatePhase
import de.bananiboii.studienplaner.data.UpdateUiState
import de.bananiboii.studienplaner.data.infoOrNull
import de.bananiboii.studienplaner.reminders.ReminderLead
import de.bananiboii.studienplaner.reminders.ReminderSettings
import de.bananiboii.studienplaner.ui.components.ReminderSettingsCard
import de.bananiboii.studienplaner.ui.components.ThemeCard

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    session: AuthSession?,
    onOpenAccount: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onOpenTrash: () -> Unit = {},
    updateState: UpdateUiState = UpdateUiState(),
    onCheckUpdate: () -> Unit = {},
    onDownloadUpdate: () -> Unit = {},
    onInstallUpdate: () -> Unit = {},
    onOpenInstallSettings: () -> Unit = {},
    reminderSettings: ReminderSettings = ReminderSettings(),
    onRemindersEnabledChange: (Boolean) -> Unit = {},
    onReminderTimeChange: (Int) -> Unit = {},
    onReminderLeadChange: (ReminderLead) -> Unit = {},
    onTestReminder: () -> Unit = {},
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
    ) {
        if (onBack != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onBack) {
                    Text(stringResource(R.string.settings_back))
                }
            }
        } else {
            Column(modifier = Modifier.padding(top = 24.dp)) {
                Text(
                    text = stringResource(R.string.start_kicker),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    text = stringResource(R.string.start_version),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        if (session != null) {
            Column(
                modifier = Modifier.padding(top = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.account_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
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
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                OutlinedButton(
                    onClick = onOpenAccount,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.settings_open_account))
                }
                OutlinedButton(
                    onClick = onOpenTrash,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.settings_open_trash))
                }
            }
        }

        Column(
            modifier = Modifier.padding(top = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ThemeCard(
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
            )
            ReminderSettingsCard(
                settings = reminderSettings,
                onEnabledChange = onRemindersEnabledChange,
                onTimeChange = onReminderTimeChange,
                onLeadChange = onReminderLeadChange,
                onTestReminder = onTestReminder,
            )
            UpdateSection(
                updateState = updateState,
                onCheckUpdate = onCheckUpdate,
                onDownloadUpdate = onDownloadUpdate,
                onInstallUpdate = onInstallUpdate,
                onOpenInstallSettings = onOpenInstallSettings,
            )
            if (session != null) {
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
            if (onBack == null) {
                Text(
                    text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun UpdateSection(
    updateState: UpdateUiState,
    onCheckUpdate: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onOpenInstallSettings: () -> Unit,
) {
    val phase = updateState.phase
    val info = phase.infoOrNull()
    val foundVersion = when {
        info != null -> stringResource(R.string.settings_version, info.versionName, info.versionCode)
        phase is UpdatePhase.Checking -> stringResource(R.string.updates_checking)
        else -> stringResource(R.string.updates_none_found)
    }
    val busy = phase is UpdatePhase.Checking || phase is UpdatePhase.Downloading

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.updates_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                UpdateVersionRow(
                    label = stringResource(R.string.updates_current_version),
                    value = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                )
                UpdateVersionRow(
                    label = stringResource(R.string.updates_found_version),
                    value = foundVersion,
                )

                when (phase) {
                    UpdatePhase.Idle -> UpdateStatusText(stringResource(R.string.updates_idle))
                    UpdatePhase.Checking -> {
                        UpdateStatusText(stringResource(R.string.updates_checking))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    is UpdatePhase.UpToDate -> UpdateStatusText(stringResource(R.string.updates_up_to_date))
                    is UpdatePhase.Available -> {
                        UpdateStatusText(stringResource(R.string.updates_available))
                        Button(
                            onClick = onDownloadUpdate,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Text(stringResource(R.string.updates_download))
                        }
                    }
                    is UpdatePhase.Downloading -> {
                        UpdateStatusText(stringResource(R.string.updates_downloading))
                        val progress = phase.progress
                        if (progress != null) {
                            val clamped = progress.coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { clamped },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = stringResource(R.string.updates_download_progress, (clamped * 100).toInt()),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                    is UpdatePhase.ReadyToInstall -> {
                        UpdateStatusText(stringResource(R.string.updates_ready))
                        OutlinedButton(
                            onClick = onInstallUpdate,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Text(stringResource(R.string.updates_install))
                        }
                    }
                    is UpdatePhase.PermissionRequired -> {
                        Text(
                            text = stringResource(R.string.updates_permission_needed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = onOpenInstallSettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Text(stringResource(R.string.updates_open_permission))
                        }
                        OutlinedButton(
                            onClick = onInstallUpdate,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Text(stringResource(R.string.updates_install))
                        }
                    }
                    is UpdatePhase.Failed -> {
                        Text(
                            text = updateErrorText(phase.error),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                        if (phase.info != null) {
                            Button(
                                onClick = onDownloadUpdate,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                shape = MaterialTheme.shapes.medium,
                            ) {
                                Text(stringResource(R.string.updates_download_again))
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onCheckUpdate,
                    enabled = !busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.updates_check))
                }
            }
        }
    }
}

@Composable
private fun UpdateVersionRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun UpdateStatusText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun updateErrorText(error: UpdateError): String = stringResource(
    when (error) {
        UpdateError.NO_NETWORK -> R.string.updates_error_no_network
        UpdateError.NOT_FOUND -> R.string.updates_error_not_found
        UpdateError.SERVER_ERROR -> R.string.updates_error_server
        UpdateError.INVALID_DATA -> R.string.updates_error_invalid
        UpdateError.DOWNLOAD_FAILED -> R.string.updates_error_download
        UpdateError.CHECKSUM_MISMATCH -> R.string.updates_error_checksum
        UpdateError.INSTALL_FAILED -> R.string.updates_error_install
    },
)
