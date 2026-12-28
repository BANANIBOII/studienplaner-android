package de.bananiboii.studienplaner.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.bananiboii.studienplaner.BuildConfig
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.AppFont
import de.bananiboii.studienplaner.data.AppLook
import de.bananiboii.studienplaner.data.AuthFailure
import de.bananiboii.studienplaner.data.AuthSession
import de.bananiboii.studienplaner.data.BackupParts
import de.bananiboii.studienplaner.data.DaySlotSetting
import de.bananiboii.studienplaner.data.DesignColors
import de.bananiboii.studienplaner.data.DeviceDesign
import de.bananiboii.studienplaner.data.FontScale
import de.bananiboii.studienplaner.data.LocalStand
import de.bananiboii.studienplaner.data.PlanZoom
import de.bananiboii.studienplaner.data.SemesterSwitchOptions
import de.bananiboii.studienplaner.data.SettingsEdits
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
import de.bananiboii.studienplaner.ui.components.AppIcon
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.AppearanceCard
import de.bananiboii.studienplaner.ui.components.BackupCard
import de.bananiboii.studienplaner.ui.components.BreaksCard
import de.bananiboii.studienplaner.ui.components.BriefingBody
import de.bananiboii.studienplaner.ui.components.CategoryColorsCard
import de.bananiboii.studienplaner.ui.components.CloudCard
import de.bananiboii.studienplaner.ui.components.CoachGoalCard
import de.bananiboii.studienplaner.ui.components.CustomRemindersBody
import de.bananiboii.studienplaner.ui.components.DayTimeCard
import de.bananiboii.studienplaner.ui.components.DevicesCard
import de.bananiboii.studienplaner.ui.components.DiagnoseCard
import de.bananiboii.studienplaner.ui.components.FontDisplayCard
import de.bananiboii.studienplaner.ui.components.FristenBody
import de.bananiboii.studienplaner.ui.components.IcsExportCard
import de.bananiboii.studienplaner.ui.components.KiKeyCard
import de.bananiboii.studienplaner.ui.components.KindsCard
import de.bananiboii.studienplaner.ui.components.KontoCard
import de.bananiboii.studienplaner.ui.components.LocalStandsCard
import de.bananiboii.studienplaner.ui.components.ModuleRemindersBody
import de.bananiboii.studienplaner.ui.components.NavigationCard
import de.bananiboii.studienplaner.ui.components.NotifyListRow
import de.bananiboii.studienplaner.ui.components.PlanDisplayCard
import de.bananiboii.studienplaner.ui.components.QuietBody
import de.bananiboii.studienplaner.ui.components.ReminderSettingsCard
import de.bananiboii.studienplaner.ui.components.ResetAllCard
import de.bananiboii.studienplaner.ui.components.SectionTitle
import de.bananiboii.studienplaner.ui.components.SemesterCard
import de.bananiboii.studienplaner.ui.components.SemesterSwitchCard
import de.bananiboii.studienplaner.ui.components.SettingsListDivider
import de.bananiboii.studienplaner.ui.components.SettingsListRow
import de.bananiboii.studienplaner.ui.components.SettingsPageHeader
import de.bananiboii.studienplaner.ui.components.SubScreenHeader
import de.bananiboii.studienplaner.ui.components.TestNotifyCard
import de.bananiboii.studienplaner.ui.components.ThemeCard
import de.bananiboii.studienplaner.ui.components.ThemeColorsCard
import de.bananiboii.studienplaner.ui.components.ToolsCard
import de.bananiboii.studienplaner.ui.components.TopLevelHeader
import de.bananiboii.studienplaner.ui.components.TrashCard
import de.bananiboii.studienplaner.ui.components.settingsSectionIcon
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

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
    fontScale: Int = FontScale.DEFAULT,
    onFontScaleChange: (Int) -> Unit = {},
    font: AppFont = AppFont.INTER,
    onFontChange: (AppFont) -> Unit = {},
    dynDay: Boolean = false,
    daySlots: List<DaySlotSetting?> = emptyList(),
    onDynDayChange: (Boolean) -> Unit = {},
    onDaySlotsChange: (List<DaySlotSetting?>) -> Unit = {},
    onPresetApplied: () -> Unit = {},
    onSemesterChange: (String) -> Unit = {},
    onAddBreak: (String, String, String) -> Unit = { _, _, _ -> },
    onRemoveBreak: (String) -> Unit = {},
    onRenameKind: (String, String) -> Unit = { _, _ -> },
    onDeleteKind: (String) -> Unit = {},
    onAddKind: (String) -> Unit = {},
    onApplySemesterSwitch: (SemesterSwitchOptions) -> Unit = {},
    startTab: String = "dashboard",
    navSide: String = "",
    checkSide: String = "left",
    onStartTabChange: (String) -> Unit = {},
    onNavSideChange: (String) -> Unit = {},
    onCheckSideChange: (String) -> Unit = {},
    localStands: List<LocalStand> = emptyList(),
    onRestoreLocalStand: (Long) -> Unit = {},
    onImportIcsReplace: (() -> Unit)? = null,
    onSyncIcs: (() -> Unit)? = null,
    onCategoryColorChange: (String, String) -> Unit = { _, _ -> },
    planHead: String = "normal",
    onPlanHeadChange: (String) -> Unit = {},
    zoomValue: Float = PlanZoom.DEFAULT,
    onZoomCommit: (Float) -> Unit = {},
    onExportIcs: () -> Unit = {},
    isSigningIn: Boolean = false,
    authMessage: AuthFailure? = null,
    onSignIn: (String, String) -> Unit = { _, _ -> },
    onSyncNow: () -> Unit = {},
    onReloadApp: () -> Unit = {},
    onSaveLocalStand: () -> Unit = {},
    syncError: AuthFailure? = null,
    conflicts: Int = 0,
    lastSyncAtMillis: Long? = null,
    localStandCount: Int = 0,
    keyState: KeyUiState = KeyUiState(),
    onLoadKeyStatus: () -> Unit = {},
    onSaveKey: (String) -> Unit = {},
    onDeleteKey: () -> Unit = {},
    devicesState: DevicesUiState = DevicesUiState(),
    onLoadDevices: () -> Unit = {},
    onRefreshDevices: () -> Unit = {},
    onSignOutDevice: (String) -> Unit = {},
    onResetAll: () -> Unit = {},
    onEditLayout: (() -> Unit)? = null,
    onSwitchBar: (() -> Unit)? = null,
    onPrepareBriefing: () -> Unit = {},
) {
    val context = LocalContext.current
    var page by rememberSaveable { mutableStateOf<String?>(null) }
    var notifyPage by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }

    fun sectionAvailable(key: String): Boolean = when (key) {
        SettingsLogic.SECTION_SWITCH, SettingsLogic.SECTION_KINDS, SettingsLogic.SECTION_COACH -> backupDoc != null
        SettingsLogic.SECTION_BACKUP -> backupDoc != null || session == null
        else -> true
    }

    val currentPage = page?.takeIf { sectionAvailable(it) }
    val notifyPages = SettingsLogic.notifyPages(notifySettings != null)
    val currentNotifyPage = notifyPage?.takeIf { key -> notifyPages.any { it.key == key } }

    fun goBack() {
        when {
            currentPage == SettingsLogic.SECTION_REMINDERS && currentNotifyPage != null -> notifyPage = null
            currentPage != null -> {
                page = null
                notifyPage = null
            }
            else -> onBack?.invoke()
        }
    }

    BackHandler(enabled = currentPage != null || onBack != null, onBack = ::goBack)

    LaunchedEffect(currentPage, session?.userId) {
        if (currentPage == SettingsLogic.SECTION_KI) onLoadKeyStatus()
        if (currentPage == SettingsLogic.SECTION_DEVICES) onLoadDevices()
    }

    val darkMode = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (onBack != null) {
            SubScreenHeader(
                title = stringResource(R.string.settings_title),
                onBack = ::goBack,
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
                .weight(1f)
                .widthIn(max = AppSpacing.wideContent)
                .fillMaxWidth()
                .align(Alignment.CenterHorizontally)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppSpacing.screenHorizontal)
                .padding(top = AppSpacing.contentTop, bottom = AppSpacing.contentBottom),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.section),
        ) {
            val section = SettingsLogic.SECTIONS.firstOrNull { it.key == currentPage }
            if (section == null) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.settings_search_placeholder)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                )
                val visible = SettingsLogic.visibleSections(query).filter { sectionAvailable(it) }
                if (visible.isEmpty()) {
                    Text(
                        text = stringResource(R.string.settings_search_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    AppCard {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            visible.forEachIndexed { index, key ->
                                if (index > 0) SettingsListDivider()
                                val row = SettingsLogic.SECTIONS.first { it.key == key }
                                SettingsListRow(
                                    section = row,
                                    onClick = {
                                        page = key
                                        notifyPage = null
                                    },
                                )
                            }
                        }
                    }
                }
                if (onBack == null) {
                    Text(
                        text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else if (section.key == SettingsLogic.SECTION_REMINDERS && currentNotifyPage != null) {
                val np = notifyPages.first { it.key == currentNotifyPage }
                SettingsPageHeader(
                    title = np.title,
                    colorArgb = section.colorArgb,
                    icon = AppIcon.BELL,
                    onBack = ::goBack,
                )
                when (np.key) {
                    SettingsLogic.NOTIFY_DEVICE -> ReminderSettingsCard(
                        settings = reminderSettings,
                        onEnabledChange = onRemindersEnabledChange,
                        onTimeChange = onReminderTimeChange,
                        onLeadChange = onReminderLeadChange,
                        showTitle = false,
                    )
                    SettingsLogic.NOTIFY_TEST -> TestNotifyCard(onTestReminder = onTestReminder)
                    SettingsLogic.NOTIFY_MODULES -> if (notifySettings != null) {
                        ModuleRemindersBody(
                            settings = notifySettings,
                            modules = notifyModules,
                            onGlobalLeadChange = onNotifyLeadChange,
                            onModuleEnabledChange = onModuleNotifyEnabledChange,
                            onModuleLeadChange = onModuleNotifyLeadChange,
                        )
                    }
                    SettingsLogic.NOTIFY_CUSTOM -> if (notifySettings != null) {
                        CustomRemindersBody(
                            settings = notifySettings,
                            onCustomSave = onCustomReminderSave,
                            onCustomEnabledChange = onCustomReminderEnabledChange,
                            onCustomDelete = onCustomReminderDelete,
                        )
                    }
                    SettingsLogic.NOTIFY_FRISTEN -> if (notifySettings != null) {
                        FristenBody(
                            settings = notifySettings,
                            onFristenEnabledChange = onFristenEnabledChange,
                            onFristenTimeChange = onFristenTimeChange,
                        )
                    }
                    SettingsLogic.NOTIFY_BRIEFING -> if (notifySettings != null) {
                        val now = Calendar.getInstance()
                        val nowMinutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
                        val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                        val todayIso = dayFormat.format(now.time)
                        val tomorrow = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
                        val tomorrowIso = dayFormat.format(tomorrow.time)
                        val preview = backupDoc?.let { doc ->
                            SettingsLogic.briefingPreview(
                                data = doc,
                                timeMinutes = notifySettings.briefing.normalized().timeMinutes,
                                nowMinutes = nowMinutes,
                                todayIso = todayIso,
                                tomorrowIso = tomorrowIso,
                            ).takeIf { it.isNotBlank() }
                        }
                        BriefingBody(
                            settings = notifySettings,
                            preview = preview,
                            onBriefingEnabledChange = onBriefingEnabledChange,
                            onBriefingTimeChange = onBriefingTimeChange,
                            onPrepareBriefing = onPrepareBriefing,
                        )
                    }
                    SettingsLogic.NOTIFY_QUIET -> if (notifySettings != null) {
                        QuietBody(
                            settings = notifySettings,
                            onQuietEnabledChange = onQuietEnabledChange,
                            onQuietFromChange = onQuietFromChange,
                            onQuietToChange = onQuietToChange,
                        )
                    }
                }
            } else {
                SettingsPageHeader(
                    title = section.title,
                    colorArgb = section.colorArgb,
                    icon = settingsSectionIcon(section.key),
                    onBack = ::goBack,
                )
                when (section.key) {
                    SettingsLogic.SECTION_APPEARANCE -> {
                        ThemeCard(
                            themeMode = themeMode,
                            onThemeModeChange = onThemeModeChange,
                        )
                        AppearanceCard(
                            darkMode = darkMode,
                            look = design.look,
                            colors = design.colors,
                            customPresets = backupDoc?.settings?.presets.orEmpty(),
                            dynDay = dynDay,
                            onLookChange = onLookChange,
                            onColorsChange = onColorsChange,
                            onSavePreset = onSaveDesignPreset,
                            onDeletePreset = onDeleteDesignPreset,
                            onPresetApplied = onPresetApplied,
                        )
                        DayTimeCard(
                            dynDay = dynDay,
                            daySlots = daySlots,
                            customPresets = backupDoc?.settings?.presets.orEmpty(),
                            onDynDayChange = onDynDayChange,
                            onSlotsChange = onDaySlotsChange,
                        )
                        FontDisplayCard(
                            fontScale = fontScale,
                            onFontScaleChange = onFontScaleChange,
                            font = font,
                            onFontChange = onFontChange,
                        )
                        ThemeColorsCard(
                            darkMode = darkMode,
                            colors = design.colors,
                            onColorsChange = onColorsChange,
                        )
                        CategoryColorsCard(
                            doc = backupDoc ?: UserData(),
                            onCategoryColorChange = onCategoryColorChange,
                        )
                    }

                    SettingsLogic.SECTION_SCHEDULE -> {
                        if (backupDoc != null) {
                            SemesterCard(
                                semester = backupDoc.settings.semester.orEmpty(),
                                onSemesterChange = onSemesterChange,
                            )
                            BreaksCard(
                                breaks = backupDoc.settings.breaks.orEmpty(),
                                onAddBreak = onAddBreak,
                                onRemoveBreak = onRemoveBreak,
                            )
                        }
                        IcsExportCard(
                            doc = backupDoc,
                            onExport = onExportIcs,
                            onImportReplace = onImportIcsReplace,
                            onSyncIcs = onSyncIcs,
                        )
                        PlanDisplayCard(
                            planHead = planHead,
                            zoomValue = zoomValue,
                            onPlanHeadChange = onPlanHeadChange,
                            onZoomCommit = onZoomCommit,
                        )
                    }

                    SettingsLogic.SECTION_SWITCH -> if (backupDoc != null) {
                        SemesterSwitchCard(doc = backupDoc, onApply = onApplySemesterSwitch)
                    }

                    SettingsLogic.SECTION_KINDS -> if (backupDoc != null) {
                        KindsCard(
                            kinds = SettingsEdits.kindList(backupDoc.settings),
                            onRenameKind = onRenameKind,
                            onDeleteKind = onDeleteKind,
                            onAddKind = onAddKind,
                        )
                    }

                    SettingsLogic.SECTION_COACH -> CoachGoalCard(goal = coachGoal, onGoalChange = onCoachGoalChange)

                    SettingsLogic.SECTION_REMINDERS -> {
                        AppCard {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                notifyPages.forEachIndexed { index, np ->
                                    if (index > 0) SettingsListDivider()
                                    NotifyListRow(page = np, onClick = { notifyPage = np.key })
                                }
                            }
                        }
                    }

                    SettingsLogic.SECTION_NAVIGATION -> {
                        NavigationCard(
                            startTab = startTab,
                            navSide = navSide,
                            checkSide = checkSide,
                            onStartTabChange = onStartTabChange,
                            onNavSideChange = onNavSideChange,
                            onCheckSideChange = onCheckSideChange,
                        )
                        ToolsCard(
                            onEditLayout = onEditLayout,
                            onSwitchBar = onSwitchBar,
                        )
                    }

                    SettingsLogic.SECTION_KI -> {
                        KiKeyCard(
                            signedIn = session != null,
                            keyState = keyState,
                            onSaveKey = onSaveKey,
                            onDeleteKey = onDeleteKey,
                        )
                    }

                    SettingsLogic.SECTION_DEVICES -> {
                        DevicesCard(
                            signedIn = session != null,
                            devicesState = devicesState,
                            onRefresh = onRefreshDevices,
                            onSignOutDevice = onSignOutDevice,
                        )
                    }

                    SettingsLogic.SECTION_DIAGNOSE -> {
                        val snapshot = DiagnosticsLogic.snapshot(
                            doc = backupDoc,
                            signedIn = session != null,
                            lastSyncAtMillis = lastSyncAtMillis,
                            conflicts = conflicts,
                            online = DeviceNetwork.isOnline(context),
                            localKb = LocalStorageUsage.localKb(context),
                            stands = localStandCount,
                        )
                        DiagnoseCard(
                            snapshot = snapshot,
                            syncError = syncError,
                            onSyncNow = onSyncNow,
                            onSaveStand = onSaveLocalStand,
                            onReloadApp = onReloadApp,
                        )
                        UpdateSection(
                            updateState = updateState,
                            onCheckUpdate = onCheckUpdate,
                            onDownloadUpdate = onDownloadUpdate,
                            onInstallUpdate = onInstallUpdate,
                            onOpenInstallSettings = onOpenInstallSettings,
                        )
                    }

                    SettingsLogic.SECTION_BACKUP -> {
                        if (session != null) {
                            KontoCard(
                                email = session.email,
                                onOpenAccount = onOpenAccount,
                                onSignOut = onSignOut,
                            )
                        }
                        if (backupDoc != null) {
                            BackupCard(
                                doc = backupDoc,
                                design = design,
                                darkTheme = darkMode,
                                onImport = onImportBackup,
                            )
                        }
                        CloudCard(
                            email = session?.email,
                            isSigningIn = isSigningIn,
                            authMessage = authMessage,
                            onSignIn = onSignIn,
                            onSyncNow = onSyncNow,
                            onSignOut = onSignOut,
                        )
                        if (backupDoc != null) {
                            LocalStandsCard(stands = localStands, onRestore = onRestoreLocalStand)
                            TrashCard(
                                trashCount = backupDoc.trash.size,
                                onOpenTrash = onOpenTrash,
                            )
                            ResetAllCard(onResetAll = onResetAll)
                        }
                    }
                }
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
