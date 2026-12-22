package de.bananiboii.studienplaner.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.BuildConfig
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.AppLook
import de.bananiboii.studienplaner.data.AuthSession
import de.bananiboii.studienplaner.data.BackupParts
import de.bananiboii.studienplaner.data.DesignColors
import de.bananiboii.studienplaner.data.DeviceDesign
import de.bananiboii.studienplaner.data.ThemeMode
import de.bananiboii.studienplaner.data.UpdateError
import de.bananiboii.studienplaner.data.UpdatePhase
import de.bananiboii.studienplaner.data.UpdateUiState
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.data.infoOrNull
import de.bananiboii.studienplaner.reminders.CustomReminder
import de.bananiboii.studienplaner.reminders.NotifyModuleOption
import de.bananiboii.studienplaner.reminders.NotifySettings
import de.bananiboii.studienplaner.reminders.ReminderLead
import de.bananiboii.studienplaner.reminders.ReminderSettings
import de.bananiboii.studienplaner.ui.components.AppCard
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.AppearanceCard
import de.bananiboii.studienplaner.ui.components.BackupCard
import de.bananiboii.studienplaner.ui.components.CoachGoalCard
import de.bananiboii.studienplaner.ui.components.ModuleReminderSettingsCard
import de.bananiboii.studienplaner.ui.components.NotifyExtrasCard
import de.bananiboii.studienplaner.ui.components.ReminderSettingsCard
import de.bananiboii.studienplaner.ui.components.SectionTitle
import de.bananiboii.studienplaner.ui.components.SubScreenHeader
import de.bananiboii.studienplaner.ui.components.ThemeCard
import de.bananiboii.studienplaner.ui.components.TopLevelHeader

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
    notifySettings: NotifySettings? = null,
    notifyModules: List<NotifyModuleOption> = emptyList(),
    onNotifyLeadChange: (Int) -> Unit = {},
    onModuleNotifyEnabledChange: (String, Boolean) -> Unit = { _, _ -> },
    onModuleNotifyLeadChange: (String, Int?) -> Unit = { _, _ -> },
    onFristenEnabledChange: (Boolean) -> Unit = {},
    onFristenTimeChange: (Int) -> Unit = {},
    onQuietEnabledChange: (Boolean) -> Unit = {},
    onQuietFromChange: (Int) -> Unit = {},
    onQuietToChange: (Int) -> Unit = {},
    onBriefingEnabledChange: (Boolean) -> Unit = {},
    onBriefingTimeChange: (Int) -> Unit = {},
    onCustomReminderSave: (CustomReminder) -> Unit = {},
    onCustomReminderEnabledChange: (String, Boolean) -> Unit = { _, _ -> },
    onCustomReminderDelete: (String) -> Unit = {},
    coachGoal: Int = 3,
    onCoachGoalChange: (Int) -> Unit = {},
    design: DeviceDesign = DeviceDesign(),
    onLookChange: (AppLook) -> Unit = {},
    onColorsChange: (DesignColors) -> Unit = {},
    onSaveDesignPreset: (String) -> Unit = {},
    onDeleteDesignPreset: (String) -> Unit = {},
    backupDoc: UserData? = null,
    onImportBackup: (BackupParts, Set<String>) -> Unit = { _, _ -> },
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }

    var query by remember { mutableStateOf("") }
    val darkMode = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val showAccount = session != null && SettingsLogic.matches(query, SettingsLogic.SECTION_ACCOUNT)
    val showAppearance = SettingsLogic.matches(query, SettingsLogic.SECTION_APPEARANCE)
    val showCoach = backupDoc != null && SettingsLogic.matches(query, SettingsLogic.SECTION_COACH)
    val showReminders = SettingsLogic.matches(query, SettingsLogic.SECTION_REMINDERS)
    val showBackup = backupDoc != null && SettingsLogic.matches(query, SettingsLogic.SECTION_BACKUP)
    val showUpdates = SettingsLogic.matches(query, SettingsLogic.SECTION_UPDATES)
    val anything = showAccount || showAppearance || showCoach || showReminders || showBackup || showUpdates

    Column(modifier = modifier.fillMaxSize()) {
        if (onBack != null) {
            SubScreenHeader(
                title = stringResource(R.string.settings_title),
                onBack = onBack,
            )
        } else {
            TopLevelHeader(
                kicker = stringResource(R.string.start_kicker),
                title = stringResource(R.string.settings_title),
                subtitle = stringResource(R.string.start_version, BuildConfig.VERSION_NAME),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppSpacing.screenHorizontal)
                .padding(top = AppSpacing.contentTop, bottom = AppSpacing.contentBottom),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.section),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.settings_search_placeholder)) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            )

            if (!anything) {
                Text(
                    text = stringResource(R.string.settings_search_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (showAppearance) {
                ThemeCard(
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                )
                AppearanceCard(
                    darkMode = darkMode,
                    look = design.look,
                    colors = design.colors,
                    customPresets = backupDoc?.settings?.presets.orEmpty(),
                    onLookChange = onLookChange,
                    onColorsChange = onColorsChange,
                    onSavePreset = onSaveDesignPreset,
                    onDeletePreset = onDeleteDesignPreset,
                )
            }

            if (showAccount) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle(text = stringResource(R.string.account_title))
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
                                text = session?.email.orEmpty(),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenAccount,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(AppSpacing.buttonHeight),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text(stringResource(R.string.settings_open_account))
                    }
                    OutlinedButton(
                        onClick = onOpenTrash,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(AppSpacing.buttonHeight),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Text(stringResource(R.string.settings_open_trash))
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
                }
            }

            if (showCoach) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle(text = stringResource(R.string.settings_section_coach))
                    CoachGoalCard(goal = coachGoal, onGoalChange = onCoachGoalChange)
                }
            }

            if (showReminders) {
                ReminderSettingsCard(
                    settings = reminderSettings,
                    onEnabledChange = onRemindersEnabledChange,
                    onTimeChange = onReminderTimeChange,
                    onLeadChange = onReminderLeadChange,
                    onTestReminder = onTestReminder,
                )
                if (notifySettings != null) {
                    ModuleReminderSettingsCard(
                        settings = notifySettings,
                        modules = notifyModules,
                        onGlobalLeadChange = onNotifyLeadChange,
                        onModuleEnabledChange = onModuleNotifyEnabledChange,
                        onModuleLeadChange = onModuleNotifyLeadChange,
                        onFristenEnabledChange = onFristenEnabledChange,
                        onFristenTimeChange = onFristenTimeChange,
                    )
                    NotifyExtrasCard(
                        settings = notifySettings,
                        onQuietEnabledChange = onQuietEnabledChange,
                        onQuietFromChange = onQuietFromChange,
                        onQuietToChange = onQuietToChange,
                        onBriefingEnabledChange = onBriefingEnabledChange,
                        onBriefingTimeChange = onBriefingTimeChange,
                        onCustomSave = onCustomReminderSave,
                        onCustomEnabledChange = onCustomReminderEnabledChange,
                        onCustomDelete = onCustomReminderDelete,
                    )
                }
            }

            if (showBackup && backupDoc != null) {
                BackupCard(
                    doc = backupDoc,
                    design = design,
                    darkTheme = darkMode,
                    onImport = onImportBackup,
                )
            }

            if (showUpdates) {
                UpdateSection(
                    updateState = updateState,
                    onCheckUpdate = onCheckUpdate,
                    onDownloadUpdate = onDownloadUpdate,
                    onInstallUpdate = onInstallUpdate,
                    onOpenInstallSettings = onOpenInstallSettings,
                )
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
        SectionTitle(text = stringResource(R.string.updates_title))
        AppCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(AppSpacing.cardPadding),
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
                                .height(AppSpacing.buttonHeight),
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
                                .height(AppSpacing.buttonHeight),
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
                                .height(AppSpacing.buttonHeight),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            Text(stringResource(R.string.updates_open_permission))
                        }
                        OutlinedButton(
                            onClick = onInstallUpdate,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(AppSpacing.buttonHeight),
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
                                    .height(AppSpacing.buttonHeight),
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
                        .height(AppSpacing.buttonHeight),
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
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
