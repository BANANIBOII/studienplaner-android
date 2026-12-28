package de.bananiboii.studienplaner.ui

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalPointerSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.AppFont
import de.bananiboii.studienplaner.data.AppLook
import de.bananiboii.studienplaner.data.AuthFailure
import de.bananiboii.studienplaner.data.BackupJson
import de.bananiboii.studienplaner.data.BackupParts
import de.bananiboii.studienplaner.data.CancelRangeEdit
import de.bananiboii.studienplaner.data.DeviceStand
import de.bananiboii.studienplaner.data.DaySlotSetting
import de.bananiboii.studienplaner.data.DayTimeDesign
import de.bananiboii.studienplaner.data.DesignColors
import de.bananiboii.studienplaner.data.DesignPreferenceStore
import de.bananiboii.studienplaner.data.DeviceSettingsStore
import de.bananiboii.studienplaner.data.DropMode
import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.FontScale
import de.bananiboii.studienplaner.data.FontScalePreferenceStore
import de.bananiboii.studienplaner.data.IcsExport
import de.bananiboii.studienplaner.data.Link
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.NoteGap
import de.bananiboii.studienplaner.data.PlanMark
import de.bananiboii.studienplaner.data.PlanZoom
import de.bananiboii.studienplaner.data.PlanZoomPreferenceStore
import de.bananiboii.studienplaner.data.ThemeMode
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.reminders.NotifySettings
import de.bananiboii.studienplaner.ui.calendar.CalendarScreen
import kotlinx.serialization.json.JsonElement
import de.bananiboii.studienplaner.ui.chat.AiChatScreen
import de.bananiboii.studienplaner.ui.chat.AiChatUiState
import de.bananiboii.studienplaner.ui.chat.KiProposalLogic
import de.bananiboii.studienplaner.ui.coach.CoachActions
import de.bananiboii.studienplaner.ui.coach.CoachConfidence
import de.bananiboii.studienplaner.ui.coach.CoachLernstandEntry
import de.bananiboii.studienplaner.ui.coach.CoachLogic
import de.bananiboii.studienplaner.ui.coach.CoachWeekPlanItem
import de.bananiboii.studienplaner.ui.coach.LearningCoachScreen
import de.bananiboii.studienplaner.ui.components.AppIcon
import de.bananiboii.studienplaner.ui.components.AppIconView
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.AppSideBar
import de.bananiboii.studienplaner.ui.components.AppTopBar
import de.bananiboii.studienplaner.ui.components.DashCardDialog
import de.bananiboii.studienplaner.ui.components.LayoutBar
import de.bananiboii.studienplaner.ui.components.LayoutCardDialog
import de.bananiboii.studienplaner.ui.components.LayoutOrderDialog
import de.bananiboii.studienplaner.ui.components.cardLabel
import de.bananiboii.studienplaner.ui.components.PendingUploadBanner
import de.bananiboii.studienplaner.ui.components.ProfileMenuDialog
import de.bananiboii.studienplaner.ui.components.ProfileSync
import de.bananiboii.studienplaner.ui.components.QuickMenuDialog
import de.bananiboii.studienplaner.ui.components.QuickReminderDialog
import de.bananiboii.studienplaner.ui.components.SearchDialog
import de.bananiboii.studienplaner.ui.events.EventEditScreen
import de.bananiboii.studienplaner.ui.mensa.MensaScreen
import de.bananiboii.studienplaner.ui.mensa.MensaUiState
import de.bananiboii.studienplaner.ui.modules.ModuleDetailScreen
import de.bananiboii.studienplaner.ui.modules.ModuleEditScreen
import de.bananiboii.studienplaner.ui.modules.ModulesScreen
import de.bananiboii.studienplaner.ui.theme.LocalCheckRight
import de.bananiboii.studienplaner.ui.theme.StudienplanerTheme
import de.bananiboii.studienplaner.ui.today.DashCardSpec
import de.bananiboii.studienplaner.ui.today.TodayLogic
import de.bananiboii.studienplaner.ui.today.TodayScreen
import de.bananiboii.studienplaner.ui.todos.TodoActionsDialog
import de.bananiboii.studienplaner.ui.todos.TodoEditScreen
import de.bananiboii.studienplaner.ui.trash.TrashScreen
import de.bananiboii.studienplaner.ui.week.WeekLogic
import de.bananiboii.studienplaner.ui.week.WeekScreen
import java.util.Calendar
import java.util.TimeZone

/** Untere Leiste wie in der Web-App: dieselben Wörter und dieselbe Reihenfolge. */
private enum class AppTab(@StringRes val labelRes: Int, val icon: AppIcon, val key: String) {
    DASHBOARD(R.string.tab_dashboard, AppIcon.DASHBOARD, "dashboard"),
    STUNDENPLAN(R.string.tab_stundenplan, AppIcon.STUNDENPLAN, "stundenplan"),
    KALENDER(R.string.tab_kalender, AppIcon.CALENDAR, "kalender"),
    LERNCOACH(R.string.tab_lerncoach, AppIcon.SPARK, "lerncoach");

    companion object {
        fun fromKey(key: String?): AppTab? = entries.firstOrNull { it.key == key }
    }
}

private fun tabForStart(value: String?): AppTab = when (value) {
    DeviceStand.START_STUNDENPLAN -> AppTab.STUNDENPLAN
    DeviceStand.START_KALENDER -> AppTab.KALENDER
    DeviceStand.START_PROTOKOLLE, "lerncoach" -> AppTab.LERNCOACH
    else -> AppTab.DASHBOARD
}

private fun displayNameFor(context: android.content.Context, uri: android.net.Uri): String? {
    var name: String? = null
    runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (index >= 0) name = cursor.getString(index)
            }
        }
    }
    return name?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment?.substringAfterLast('/')
}

private fun tabTitleRes(tab: AppTab?): Int = when (tab) {
    AppTab.DASHBOARD -> R.string.tab_dashboard
    AppTab.STUNDENPLAN -> R.string.tab_stundenplan
    AppTab.KALENDER -> R.string.tab_kalender
    AppTab.LERNCOACH -> R.string.tab_lerncoach
    null -> R.string.tab_dashboard
}

@Composable
fun StudienplanerApp(appViewModel: StudienplanerViewModel = viewModel()) {
    val context = LocalContext.current
    val designStore = remember { DesignPreferenceStore(context) }
    val zoomStore = remember { PlanZoomPreferenceStore(context) }
    val fontStore = remember { FontScalePreferenceStore(context) }
    val settingsStore = remember { DeviceSettingsStore(context) }
    val initialStartTab = remember { settingsStore.loadStartTab() }
    var localZoom by remember { mutableStateOf(zoomStore.load()) }
    var localFontScale by remember { mutableStateOf(fontStore.load()) }
    var localFont by remember { mutableStateOf(settingsStore.loadFont()) }
    var localDynDay by remember { mutableStateOf(settingsStore.loadDynDay()) }
    var localDaySlots by remember { mutableStateOf(settingsStore.loadDaySlots()) }
    var localStartTab by remember { mutableStateOf(initialStartTab) }
    var localCheckSide by remember { mutableStateOf(settingsStore.loadCheckSide()) }
    var startTabApplied by remember { mutableStateOf(false) }
    var themeMode by remember { mutableStateOf(designStore.loadThemeMode()) }
    var design by remember { mutableStateOf(designStore.loadDesign()) }
    var selectedTabName by rememberSaveable { mutableStateOf(tabForStart(initialStartTab).name) }
    var planSubtitle by rememberSaveable { mutableStateOf("") }
    var calendarSubtitle by rememberSaveable { mutableStateOf("") }
    var showProfileMenu by rememberSaveable { mutableStateOf(false) }
    var signOutConfirm by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(initialStartTab == DeviceStand.START_EINSTELLUNGEN) }
    var showAccount by rememberSaveable { mutableStateOf(false) }
    var showLoginSettings by rememberSaveable { mutableStateOf(false) }
    var modulesOpen by rememberSaveable { mutableStateOf(false) }
    var selectedModuleName by rememberSaveable { mutableStateOf<String?>(null) }
    var eventEditorOpen by rememberSaveable { mutableStateOf(false) }
    var editingEventId by rememberSaveable { mutableStateOf<String?>(null) }
    var todoEditorOpen by rememberSaveable { mutableStateOf(false) }
    var editingTodoId by rememberSaveable { mutableStateOf<String?>(null) }
    var todoActionsId by rememberSaveable { mutableStateOf<String?>(null) }
    var showTrash by rememberSaveable { mutableStateOf(false) }
    var chatOpen by rememberSaveable { mutableStateOf(false) }
    var calendarTargetIso by rememberSaveable { mutableStateOf<String?>(null) }
    var calendarTargetEvent by rememberSaveable { mutableStateOf(0) }
    var newTodoDateIso by rememberSaveable { mutableStateOf<String?>(null) }
    var weekTargetIso by rememberSaveable { mutableStateOf<String?>(null) }
    var weekTargetEvent by rememberSaveable { mutableStateOf(0) }
    var calCollapsedTodoIds by rememberSaveable { mutableStateOf(listOf<String>()) }
    var mensaOpen by rememberSaveable { mutableStateOf(false) }
    var moduleEditorOpen by rememberSaveable { mutableStateOf(false) }
    var editingModuleName by rememberSaveable { mutableStateOf<String?>(null) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var quickMenuOpen by rememberSaveable { mutableStateOf(false) }
    var quickReminderOpen by rememberSaveable { mutableStateOf(false) }
    var layoutEdit by rememberSaveable { mutableStateOf(false) }
    var layoutOrderOpen by rememberSaveable { mutableStateOf(false) }
    var layoutCardId by rememberSaveable { mutableStateOf<String?>(null) }
    var layoutCardWidth by rememberSaveable { mutableStateOf(TodayLogic.DASH_COLS) }
    var cardEditorOpen by rememberSaveable { mutableStateOf(false) }
    var editingCardId by rememberSaveable { mutableStateOf<String?>(null) }
    var activeTapCount by rememberSaveable { mutableStateOf(0) }
    var lastRootBack by remember { mutableStateOf(0L) }
    val uiState by appViewModel.uiState.collectAsState()
    val updateState by appViewModel.updateState.collectAsState()
    val reminderSettings by appViewModel.reminderSettings.collectAsState()
    val chatState by appViewModel.chatState.collectAsState()
    val mensaState by appViewModel.mensaState.collectAsState()
    val historyState by appViewModel.historyState.collectAsState()
    val keyState by appViewModel.keyState.collectAsState()
    val devicesState by appViewModel.devicesState.collectAsState()
    val localStandCount by appViewModel.localStandCount.collectAsState()
    val localStands by appViewModel.localStands.collectAsState()
    val appMessage by appViewModel.message.collectAsState()
    val selectedTab = runCatching { AppTab.valueOf(selectedTabName) }.getOrDefault(AppTab.DASHBOARD)
    LaunchedEffect(appMessage) {
        val msg = appMessage ?: return@LaunchedEffect
        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        appViewModel.clearMessage()
    }
    LaunchedEffect(uiState.session?.userId) {
        if (uiState.session != null) showLoginSettings = false
    }

    // Zoom wie in der Web-App: Wert aus `geraetStand.zoomY`, lokaler Zwischenspeicher als Rückfall.
    val docZoom = uiState.data.doc?.let { DeviceStand.zoomY(it) }
    LaunchedEffect(docZoom) {
        if (docZoom != null && docZoom != localZoom) {
            localZoom = docZoom
            zoomStore.save(docZoom)
        }
    }
    val planZoomValue = docZoom ?: localZoom
    val onPlanZoomCommit: (Float) -> Unit = { zoom ->
        val normalized = PlanZoom.normalize(zoom)
        localZoom = normalized
        zoomStore.save(normalized)
        appViewModel.setPlanZoom(normalized)
    }

    // Schriftgröße wie im Web: `geraetStand.fontScale` im Dokument, lokaler Zwischenspeicher als Rückfall.
    val docFontScale = uiState.data.doc?.let { DeviceStand.fontScale(it) }
    LaunchedEffect(docFontScale) {
        if (docFontScale != null && docFontScale != localFontScale) {
            localFontScale = docFontScale
            fontStore.save(docFontScale)
        }
    }
    val fontScale = docFontScale ?: localFontScale
    val onFontScaleChange: (Int) -> Unit = { scale ->
        val normalized = FontScale.normalize(scale)
        localFontScale = normalized
        fontStore.save(normalized)
        appViewModel.setFontScale(normalized)
    }
    val planHeadValue = if (uiState.data.doc?.settings?.planHead == "kompakt") "kompakt" else "normal"

    // Geräteeinstellungen wie im Web: `geraetStand.*` im Dokument, lokaler Zwischenspeicher als Rückfall.
    val currentDoc = uiState.data.doc
    val docFont = currentDoc?.takeIf { DeviceStand.has(it, DeviceStand.FIELD_FONT) }
        ?.let { AppFont.fromKey(DeviceStand.font(it)) }
    LaunchedEffect(docFont) {
        if (docFont != null && docFont != localFont) {
            localFont = docFont
            settingsStore.saveFont(docFont)
        }
    }
    val font = docFont ?: localFont
    val onFontChange: (AppFont) -> Unit = { next ->
        localFont = next
        settingsStore.saveFont(next)
        appViewModel.setFont(next)
    }

    val docDynDay = currentDoc?.takeIf { DeviceStand.has(it, DeviceStand.FIELD_DYN_DAY) }
        ?.let { DeviceStand.dynDay(it) }
    LaunchedEffect(docDynDay) {
        if (docDynDay != null && docDynDay != localDynDay) {
            localDynDay = docDynDay
            settingsStore.saveDynDay(docDynDay)
        }
    }
    val dynDay = docDynDay ?: localDynDay
    val onDynDayChange: (Boolean) -> Unit = { enabled ->
        localDynDay = enabled
        settingsStore.saveDynDay(enabled)
        appViewModel.setDynDay(enabled)
    }

    val docDaySlots = currentDoc?.takeIf { DeviceStand.has(it, DeviceStand.FIELD_DAY_SLOTS) }
        ?.let { DeviceStand.daySlots(it) }
    LaunchedEffect(docDaySlots) {
        if (docDaySlots != null && docDaySlots != localDaySlots) {
            localDaySlots = docDaySlots
            settingsStore.saveDaySlots(docDaySlots)
        }
    }
    val daySlots = docDaySlots ?: localDaySlots
    val onDaySlotsChange: (List<DaySlotSetting?>) -> Unit = { slots ->
        localDaySlots = slots
        settingsStore.saveDaySlots(slots)
        appViewModel.setDaySlots(slots)
    }
    val onPresetApplied: () -> Unit = {
        if (dynDay) {
            localDynDay = false
            settingsStore.saveDynDay(false)
            appViewModel.setDynDay(false)
        }
    }

    val docStartTab = currentDoc?.takeIf { DeviceStand.has(it, DeviceStand.FIELD_START_TAB) }
        ?.let { DeviceStand.startTab(it) }
    LaunchedEffect(currentDoc != null, docStartTab) {
        if (currentDoc == null) return@LaunchedEffect
        if (docStartTab != null && docStartTab != localStartTab) {
            localStartTab = docStartTab
            settingsStore.saveStartTab(docStartTab)
        }
        if (!startTabApplied) {
            startTabApplied = true
            val effective = docStartTab ?: localStartTab
            if (effective == DeviceStand.START_EINSTELLUNGEN) {
                showSettings = true
            } else {
                selectedTabName = tabForStart(effective).name
            }
        }
    }
    val onStartTabChange: (String) -> Unit = { value ->
        val normalized = DeviceStand.normalizeStartTab(value)
        localStartTab = normalized
        settingsStore.saveStartTab(normalized)
        appViewModel.setStartTab(normalized)
    }

    val docCheckSide = currentDoc?.takeIf { DeviceStand.has(it, DeviceStand.FIELD_CHECK_SIDE) }
        ?.let { DeviceStand.checkSide(it) }
    LaunchedEffect(docCheckSide) {
        if (docCheckSide != null && docCheckSide != localCheckSide) {
            localCheckSide = docCheckSide
            settingsStore.saveCheckSide(docCheckSide)
        }
    }
    val checkSide = docCheckSide ?: localCheckSide
    val checkRight = checkSide == DeviceStand.CHECK_RIGHT
    val onCheckSideChange: (String) -> Unit = { value ->
        val normalized = if (value == DeviceStand.CHECK_RIGHT) DeviceStand.CHECK_RIGHT else DeviceStand.CHECK_LEFT
        localCheckSide = normalized
        settingsStore.saveCheckSide(normalized)
        appViewModel.setCheckSide(normalized)
    }
    val navSideValue = currentDoc?.let { DeviceStand.navSide(it) }.orEmpty()

    val customPresets = currentDoc?.settings?.presets.orEmpty()
    var hourNow by remember { mutableStateOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) }
    LaunchedEffect(dynDay) {
        hourNow = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        while (dynDay) {
            kotlinx.coroutines.delay(5 * 60 * 1000L)
            hourNow = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        }
    }
    val activeDaySlot = DayTimeDesign.slotAt(hourNow, daySlots).second
    val dynColors = if (dynDay) DayTimeDesign.presetColors(activeDaySlot.preset, customPresets) else null
    val effectiveDesign = if (dynColors != null) design.copy(colors = dynColors) else design
    val baseDarkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val darkTheme = if (dynDay) activeDaySlot.dark else baseDarkTheme

    val onThemeModeChange: (ThemeMode) -> Unit = { mode ->
        themeMode = mode
        designStore.saveThemeMode(mode)
    }

    val onLookChange: (AppLook) -> Unit = { look ->
        design = design.copy(look = look)
        designStore.saveLook(look)
    }

    val onColorsChange: (DesignColors) -> Unit = { colors ->
        design = design.copy(colors = colors)
        designStore.saveColors(colors)
    }

    val onImportBackup: (BackupParts, Set<String>) -> Unit = { parts, chosen ->
        val (newDesign, newMode) = BackupJson.applyDesignToDevice(design, themeMode, parts, chosen)
        if (newDesign != design) {
            design = newDesign
            designStore.saveColors(newDesign.colors)
        }
        if (newMode != themeMode) {
            themeMode = newMode
            designStore.saveThemeMode(newMode)
        }
        appViewModel.importBackup(parts, chosen)
    }

    var pendingIcsText by remember { mutableStateOf<String?>(null) }
    var pendingIcsToast by remember { mutableStateOf<String?>(null) }
    val icsCreateLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/calendar"),
    ) { uri ->
        val text = pendingIcsText
        val message = pendingIcsToast
        pendingIcsText = null
        pendingIcsToast = null
        if (uri == null || text == null) return@rememberLauncherForActivityResult
        val ok = try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(text.toByteArray(Charsets.UTF_8))
                out.flush()
            } != null
        } catch (_: Exception) {
            false
        }
        Toast.makeText(
            context,
            if (ok) {
                message ?: context.getString(R.string.settings_ics_export_saved, 0, 0)
            } else {
                context.getString(R.string.settings_ics_export_failed)
            },
            Toast.LENGTH_SHORT,
        ).show()
    }
    val onExportIcs: () -> Unit = {
        val doc = uiState.data.doc
        if (doc != null) {
            pendingIcsText = IcsExport.buildICS(doc)
            pendingIcsToast = context.getString(
                R.string.settings_ics_export_saved,
                IcsExport.eventCount(doc),
                IcsExport.deadlineCount(doc),
            )
            icsCreateLauncher.launch(IcsExport.fileName(System.currentTimeMillis()))
        }
    }
    val icsImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (text == null) {
                Toast.makeText(context, R.string.backup_read_failed, Toast.LENGTH_SHORT).show()
            } else {
                appViewModel.importIcsReplace(text)
            }
        }
    }
    val icsSyncLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (text == null) {
                Toast.makeText(context, R.string.backup_read_failed, Toast.LENGTH_SHORT).show()
            } else {
                appViewModel.syncIcs(text, displayNameFor(context, uri) ?: "Kalender")
            }
        }
    }
    val icsMimeTypes = arrayOf("text/calendar", "text/*", "application/ics", "application/octet-stream")
    val onImportIcsReplace: () -> Unit = { icsImportLauncher.launch(icsMimeTypes) }
    val onSyncIcs: () -> Unit = { icsSyncLauncher.launch(icsMimeTypes) }
    val onReloadApp: () -> Unit = { (context as? Activity)?.recreate() }

    // Status- und Navigationsleiste passend zum gewählten Theme einfärben (helle/dunkle Symbole).
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    val baseDensity = LocalDensity.current
    val densityScale = fontScale / 100f
    val scaledDensity = Density(
        density = baseDensity.density * densityScale,
        fontScale = baseDensity.fontScale * densityScale,
    )

    StudienplanerTheme(darkTheme = darkTheme, design = effectiveDesign, font = font) {
      CompositionLocalProvider(LocalDensity provides scaledDensity, LocalCheckRight provides checkRight) {
        val state = uiState
        val session = state.session
        when {
            !state.restored -> LoadingScreen()

            session == null -> {
                if (showLoginSettings) {
                    SettingsScreen(
                        themeMode = themeMode,
                        onThemeModeChange = onThemeModeChange,
                        session = null,
                        onOpenAccount = {},
                        onSignOut = {},
                        updateState = updateState,
                        onCheckUpdate = appViewModel::checkForUpdates,
                        onDownloadUpdate = appViewModel::downloadUpdate,
                        onInstallUpdate = appViewModel::installUpdate,
                        onOpenInstallSettings = appViewModel::openInstallPermissionSettings,
                        reminderSettings = reminderSettings,
                        onRemindersEnabledChange = appViewModel::setRemindersEnabled,
                        onReminderTimeChange = appViewModel::setReminderTime,
                        onReminderLeadChange = appViewModel::setReminderLead,
                        onTestReminder = appViewModel::scheduleTestReminder,
                        design = design,
                        onLookChange = onLookChange,
                        onColorsChange = onColorsChange,
                        fontScale = fontScale,
                        onFontScaleChange = onFontScaleChange,
                        font = font,
                        onFontChange = onFontChange,
                        dynDay = dynDay,
                        daySlots = daySlots,
                        onDynDayChange = onDynDayChange,
                        onDaySlotsChange = onDaySlotsChange,
                        onPresetApplied = onPresetApplied,
                        onSemesterChange = appViewModel::setSemester,
                        onAddBreak = appViewModel::addBreak,
                        onRemoveBreak = appViewModel::removeBreak,
                        onRenameKind = appViewModel::renameKind,
                        onDeleteKind = appViewModel::deleteKind,
                        onAddKind = appViewModel::addKind,
                        onApplySemesterSwitch = appViewModel::applySemesterSwitch,
                        startTab = localStartTab,
                        navSide = navSideValue,
                        checkSide = checkSide,
                        onStartTabChange = onStartTabChange,
                        onNavSideChange = appViewModel::setNavSide,
                        onCheckSideChange = onCheckSideChange,
                        localStands = localStands,
                        onRestoreLocalStand = appViewModel::restoreLocalStand,
                        onImportIcsReplace = onImportIcsReplace,
                        onSyncIcs = onSyncIcs,
                        onCategoryColorChange = appViewModel::setCategoryColor,
                        planHead = planHeadValue,
                        onPlanHeadChange = appViewModel::setPlanHead,
                        zoomValue = planZoomValue,
                        onZoomCommit = onPlanZoomCommit,
                        onExportIcs = onExportIcs,
                        isSigningIn = state.isSigningIn,
                        authMessage = state.authMessage,
                        onSignIn = appViewModel::signIn,
                        onSyncNow = appViewModel::refreshData,
                        onReloadApp = onReloadApp,
                        onSaveLocalStand = appViewModel::saveLocalStand,
                        syncError = state.data.error,
                        conflicts = state.data.conflicts,
                        lastSyncAtMillis = state.data.lastSyncAtMillis,
                        localStandCount = localStandCount,
                        keyState = keyState,
                        onLoadKeyStatus = { appViewModel.loadKeyStatus() },
                        onSaveKey = appViewModel::saveGeminiKey,
                        onDeleteKey = appViewModel::deleteGeminiKey,
                        devicesState = devicesState,
                        onLoadDevices = { appViewModel.loadDevices() },
                        onRefreshDevices = { appViewModel.loadDevices(force = true) },
                        onSignOutDevice = appViewModel::signOutDevice,
                        onResetAll = appViewModel::resetAllData,
                        onPrepareBriefing = appViewModel::prepareBriefing,
                        onBack = { showLoginSettings = false },
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding(),
                    )
                } else {
                    LoginScreen(
                        isSigningIn = state.isSigningIn,
                        authMessage = state.authMessage,
                        onSignIn = appViewModel::signIn,
                        onOpenSettings = { showLoginSettings = true },
                    )
                }
            }

            else -> {
                val overlayOpen = showSettings || chatOpen || mensaOpen || modulesOpen ||
                    selectedModuleName != null || eventEditorOpen || todoEditorOpen || moduleEditorOpen ||
                    searchOpen || quickMenuOpen || quickReminderOpen || layoutOrderOpen ||
                    todoActionsId != null || layoutCardId != null || cardEditorOpen
                val profileSync = when {
                    state.data.uploadFailed || state.data.error != null -> ProfileSync.ERROR
                    state.data.isLoading || state.data.pendingUpload -> ProfileSync.BUSY
                    else -> ProfileSync.OK
                }
                val profileSyncText = stringResource(
                    when (profileSync) {
                        ProfileSync.OK -> R.string.profile_sync_ok
                        ProfileSync.BUSY -> R.string.profile_sync_busy
                        ProfileSync.ERROR -> R.string.profile_sync_err
                    },
                )
                val timeZone = remember { TimeZone.getDefault() }
                val dashboardSubtitle = remember {
                    WeekLogic.dashboardTopbarSub(System.currentTimeMillis(), timeZone)
                }
                val navLeft = state.data.doc?.let { DeviceStand.isNavLeft(it) } == true
                val dashCards = remember(state.data.doc) {
                    state.data.doc?.let { doc ->
                        TodayLogic.dashLayout(doc, DeviceStand.dashOrder(doc), DeviceStand.dashLayouts(doc))
                    } ?: emptyList()
                }
                val cardTitles = remember(state.data.doc) {
                    state.data.doc?.cards?.associate { it.id to it.title }.orEmpty()
                }

                val signOut: () -> Unit = {
                    showAccount = false
                    showTrash = false
                    showSettings = false
                    showProfileMenu = false
                    signOutConfirm = false
                    chatOpen = false
                    mensaOpen = false
                    modulesOpen = false
                    moduleEditorOpen = false
                    editingModuleName = null
                    selectedModuleName = null
                    eventEditorOpen = false
                    editingEventId = null
                    todoEditorOpen = false
                    editingTodoId = null
                    newTodoDateIso = null
                    weekTargetIso = null
                    todoActionsId = null
                    searchOpen = false
                    quickMenuOpen = false
                    quickReminderOpen = false
                    layoutOrderOpen = false
                    layoutCardId = null
                    cardEditorOpen = false
                    editingCardId = null
                    layoutEdit = false
                    appViewModel.signOut()
                }

                val closeOverlays: () -> Unit = {
                    showSettings = false
                    showAccount = false
                    showTrash = false
                    showProfileMenu = false
                    chatOpen = false
                    mensaOpen = false
                    modulesOpen = false
                    selectedModuleName = null
                    moduleEditorOpen = false
                    editingModuleName = null
                    eventEditorOpen = false
                    editingEventId = null
                    todoEditorOpen = false
                    editingTodoId = null
                    newTodoDateIso = null
                    weekTargetIso = null
                    todoActionsId = null
                    searchOpen = false
                    quickMenuOpen = false
                    layoutOrderOpen = false
                    layoutCardId = null
                    cardEditorOpen = false
                    editingCardId = null
                }
                val selectTab: (AppTab) -> Unit = { tab ->
                    selectedTabName = tab.name
                    closeOverlays()
                }
                val onTabClick: (AppTab) -> Unit = { tab ->
                    if (tab == selectedTab && !overlayOpen) activeTapCount += 1 else selectTab(tab)
                }

                LaunchedEffect(session.userId, selectedTab.key) {
                    appViewModel.setActiveTab(selectedTab.key)
                }
                LaunchedEffect(historyState.eventId) {
                    val label = historyState.messageLabel
                    if (label != null) {
                        val tabKey = historyState.messageTab
                        val text = if (tabKey != null) {
                            val tabName = context.getString(tabTitleRes(AppTab.fromKey(tabKey)))
                            context.getString(R.string.undo_message_tab, label, tabName)
                        } else {
                            context.getString(R.string.undo_message, label)
                        }
                        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
                    }
                    historyState.targetTab?.let { key ->
                        AppTab.fromKey(key)?.let { tab ->
                            selectedTabName = tab.name
                            closeOverlays()
                        }
                    }
                }

                // Zurück-Geste/-Taste: an der Wurzel wie im Web – erst Hinweis, zweites Zurück beendet die App.
                // Innere Bildschirme (Dialoge, Editoren, Einstellungen, Tagesansicht) haben eigene BackHandler.
                BackHandler(enabled = !overlayOpen && !showProfileMenu && !signOutConfirm) {
                    val now = System.currentTimeMillis()
                    if (now - lastRootBack <= 2000L) {
                        (context as? Activity)?.finish()
                    } else {
                        lastRootBack = now
                        Toast.makeText(context, R.string.back_exit_hint, Toast.LENGTH_SHORT).show()
                    }
                }

                val scaffoldBody: @Composable (PaddingValues) -> Unit = { innerPadding ->
                    val pendingFailed = state.data.doc != null && state.data.pendingUpload && state.data.uploadFailed
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        if (!overlayOpen && !navLeft) {
                            AppTopBar(
                                title = stringResource(
                                    when (selectedTab) {
                                        AppTab.DASHBOARD -> R.string.tab_dashboard
                                        AppTab.STUNDENPLAN -> R.string.tab_stundenplan
                                        AppTab.KALENDER -> R.string.topbar_kalender
                                        AppTab.LERNCOACH -> R.string.tab_lerncoach
                                    },
                                ),
                                subtitle = when (selectedTab) {
                                    AppTab.DASHBOARD -> dashboardSubtitle
                                    AppTab.STUNDENPLAN -> planSubtitle
                                    AppTab.KALENDER -> calendarSubtitle
                                    AppTab.LERNCOACH -> ""
                                },
                                email = session.email,
                                sync = profileSync,
                                onProfileClick = { showProfileMenu = true },
                                onSearch = { searchOpen = true },
                                canUndo = historyState.canUndo,
                                canRedo = historyState.canRedo,
                                onUndo = appViewModel::undo,
                                onRedo = appViewModel::redo,
                                tabIndex = selectedTab.ordinal,
                                tabCount = AppTab.entries.size,
                                swipeEnabled = !overlayOpen && !layoutEdit,
                                onSwipeTab = { index ->
                                    AppTab.entries.getOrNull(index)?.let(selectTab)
                                },
                            )
                        }
                        if (pendingFailed) {
                            PendingUploadBanner(
                                isRetrying = state.data.isLoading,
                                onRetry = appViewModel::retryUpload,
                            )
                        }
                        if (layoutEdit && !overlayOpen) {
                            LayoutBar(
                                showOrderButton = selectedTab == AppTab.DASHBOARD,
                                onOrder = { layoutOrderOpen = true },
                                onReset = appViewModel::resetDashOrder,
                                onDone = { layoutEdit = false },
                                onAddCard = if (selectedTab == AppTab.DASHBOARD) {
                                    {
                                        editingCardId = null
                                        cardEditorOpen = true
                                    }
                                } else {
                                    null
                                },
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        ) {
                            if (showSettings) {
                                when {
                                    showTrash -> {
                                        val doc = state.data.doc
                                        if (doc != null) {
                                            TrashScreen(
                                                data = doc,
                                                isRefreshing = state.data.isLoading,
                                                staleMessage = staleMessageFor(state.data),
                                                onRefresh = appViewModel::refreshData,
                                                onRestore = appViewModel::restoreTrash,
                                                onDeleteForever = appViewModel::deleteTrashPermanently,
                                                onBack = { showTrash = false },
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            val failure = state.data.error
                                            if (failure != null) {
                                                DataErrorScreen(failure = failure, onRetry = appViewModel::refreshData)
                                            } else {
                                                DataLoadingScreen()
                                            }
                                        }
                                    }
                                    showAccount -> AccountScreen(
                                        session = session,
                                        dataState = state.data,
                                        onBack = { showAccount = false },
                                        onSignOut = signOut,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    else -> {
                                        val notifyDoc = state.data.doc
                                        val notifySettings = notifyDoc?.let { NotifySettings.parse(it.settings.notify) }
                                        SettingsScreen(
                                            themeMode = themeMode,
                                            onThemeModeChange = onThemeModeChange,
                                            session = session,
                                            onOpenAccount = {
                                                showTrash = false
                                                showAccount = true
                                            },
                                            onOpenTrash = {
                                                showAccount = false
                                                showTrash = true
                                            },
                                            updateState = updateState,
                                            onCheckUpdate = appViewModel::checkForUpdates,
                                            onDownloadUpdate = appViewModel::downloadUpdate,
                                            onInstallUpdate = appViewModel::installUpdate,
                                            onOpenInstallSettings = appViewModel::openInstallPermissionSettings,
                                            reminderSettings = reminderSettings,
                                            onRemindersEnabledChange = appViewModel::setRemindersEnabled,
                                            onReminderTimeChange = appViewModel::setReminderTime,
                                            onReminderLeadChange = appViewModel::setReminderLead,
                                            onTestReminder = appViewModel::scheduleTestReminder,
                                            notifySettings = notifySettings,
                                            notifyModules = if (notifyDoc != null && notifySettings != null) {
                                                NotifySettings.moduleOptions(notifyDoc, notifySettings)
                                            } else {
                                                emptyList()
                                            },
                                            onNotifyLeadChange = appViewModel::setNotifyLead,
                                            onModuleNotifyEnabledChange = appViewModel::setModuleNotifyEnabled,
                                            onModuleNotifyLeadChange = appViewModel::setModuleNotifyLead,
                                            onFristenEnabledChange = appViewModel::setFristenEnabled,
                                            onFristenTimeChange = appViewModel::setFristenTime,
                                            onQuietEnabledChange = appViewModel::setQuietEnabled,
                                            onQuietFromChange = appViewModel::setQuietFrom,
                                            onQuietToChange = appViewModel::setQuietTo,
                                            onBriefingEnabledChange = appViewModel::setBriefingEnabled,
                                            onBriefingTimeChange = appViewModel::setBriefingTime,
                                            onCustomReminderSave = appViewModel::saveCustomReminder,
                                            onCustomReminderEnabledChange = appViewModel::setCustomReminderEnabled,
                                            onCustomReminderDelete = appViewModel::deleteCustomReminder,
                                            coachGoal = notifyDoc?.let { CoachLogic.coachGoal(it) } ?: 3,
                                            onCoachGoalChange = appViewModel::setCoachGoal,
                                            design = design,
                                            onLookChange = onLookChange,
                                            onColorsChange = onColorsChange,
                                            onSaveDesignPreset = { name ->
                                                appViewModel.saveDesignPreset(
                                                    name,
                                                    DesignColors(
                                                        dark = design.colors.dark.mergedWithDefaults(true),
                                                        light = design.colors.light.mergedWithDefaults(false),
                                                    ).toJson(),
                                                )
                                            },
                                            onDeleteDesignPreset = appViewModel::deleteDesignPreset,
                                            backupDoc = state.data.doc,
                                            onImportBackup = onImportBackup,
                                            fontScale = fontScale,
                                            onFontScaleChange = onFontScaleChange,
                        font = font,
                        onFontChange = onFontChange,
                        dynDay = dynDay,
                        daySlots = daySlots,
                        onDynDayChange = onDynDayChange,
                        onDaySlotsChange = onDaySlotsChange,
                        onPresetApplied = onPresetApplied,
                        onSemesterChange = appViewModel::setSemester,
                        onAddBreak = appViewModel::addBreak,
                        onRemoveBreak = appViewModel::removeBreak,
                        onRenameKind = appViewModel::renameKind,
                        onDeleteKind = appViewModel::deleteKind,
                        onAddKind = appViewModel::addKind,
                        onApplySemesterSwitch = appViewModel::applySemesterSwitch,
                        startTab = localStartTab,
                        navSide = navSideValue,
                        checkSide = checkSide,
                        onStartTabChange = onStartTabChange,
                        onNavSideChange = appViewModel::setNavSide,
                        onCheckSideChange = onCheckSideChange,
                        localStands = localStands,
                        onRestoreLocalStand = appViewModel::restoreLocalStand,
                        onImportIcsReplace = onImportIcsReplace,
                        onSyncIcs = onSyncIcs,
                                            onCategoryColorChange = appViewModel::setCategoryColor,
                                            planHead = planHeadValue,
                                            onPlanHeadChange = appViewModel::setPlanHead,
                                            zoomValue = planZoomValue,
                                            onZoomCommit = onPlanZoomCommit,
                                            onExportIcs = onExportIcs,
                                            isSigningIn = state.isSigningIn,
                                            authMessage = state.authMessage,
                                            onSignIn = appViewModel::signIn,
                                            onSyncNow = appViewModel::refreshData,
                                            onReloadApp = onReloadApp,
                                            onSaveLocalStand = appViewModel::saveLocalStand,
                                            syncError = state.data.error,
                                            conflicts = state.data.conflicts,
                                            lastSyncAtMillis = state.data.lastSyncAtMillis,
                                            localStandCount = localStandCount,
                                            keyState = keyState,
                                            onLoadKeyStatus = { appViewModel.loadKeyStatus() },
                                            onSaveKey = appViewModel::saveGeminiKey,
                                            onDeleteKey = appViewModel::deleteGeminiKey,
                                            devicesState = devicesState,
                                            onLoadDevices = { appViewModel.loadDevices() },
                                            onRefreshDevices = { appViewModel.loadDevices(force = true) },
                                            onSignOutDevice = appViewModel::signOutDevice,
                                            onResetAll = appViewModel::resetAllData,
                                            onSignOut = signOut,
                                            onEditLayout = {
                                                showSettings = false
                                                layoutEdit = !layoutEdit
                                            },
                                            onSwitchBar = { appViewModel.toggleNavSide() },
                                            onPrepareBriefing = appViewModel::prepareBriefing,
                                            onBack = { showSettings = false },
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                            } else {
                                DataContent(
                                    tab = selectedTab,
                                    data = state.data,
                                    selectedModule = selectedModuleName,
                                    onOpenModule = { selectedModuleName = it },
                                    onBackFromModule = { selectedModuleName = null },
                                    modulesOpen = modulesOpen,
                                    onOpenModules = { modulesOpen = true },
                                    onCloseModules = {
                                        selectedModuleName = null
                                        modulesOpen = false
                                    },
                                    moduleEditorOpen = moduleEditorOpen,
                                    editingModuleName = editingModuleName,
                                    onOpenNewModule = {
                                        editingModuleName = null
                                        moduleEditorOpen = true
                                    },
                                    onOpenModuleEditor = {
                                        editingModuleName = selectedModuleName
                                        moduleEditorOpen = true
                                    },
                                    onCloseModuleEditor = {
                                        moduleEditorOpen = false
                                        editingModuleName = null
                                    },
                                    onSaveModule = { moduleName, module, existingName ->
                                        appViewModel.saveModule(moduleName, module, existingName)
                                        moduleEditorOpen = false
                                        editingModuleName = null
                                        if (existingName != null) selectedModuleName = moduleName
                                    },
                                    onDeleteModule = { moduleName ->
                                        appViewModel.deleteModule(moduleName)
                                        moduleEditorOpen = false
                                        editingModuleName = null
                                        selectedModuleName = null
                                    },
                                    onAddTopic = appViewModel::addTopic,
                                    onRenameTopic = appViewModel::renameTopic,
                                    onAddTopicGap = appViewModel::addTopicGap,
                                    onAddTopicNote = appViewModel::addTopicNote,
                                    onDeleteModuleNote = appViewModel::deleteModuleNote,
                                    onToggleTopicDone = appViewModel::toggleTopicDone,
                                    onDeleteTopic = appViewModel::deleteTopic,
                                    onAddModuleGap = appViewModel::addModuleGap,
                                    onToggleModuleGap = appViewModel::toggleModuleGap,
                                    onDeleteModuleGap = appViewModel::deleteModuleGap,
                                    onAddModuleNote = appViewModel::addModuleNote,
                                    onUpdateModuleNote = appViewModel::updateModuleNote,
                                    onSaveWeekNote = appViewModel::saveWeekNote,
                                    onOpenModuleProtocol = { name ->
                                        selectTab(AppTab.LERNCOACH)
                                        modulesOpen = true
                                        selectedModuleName = name
                                    },
                                    onSaveModuleLink = appViewModel::saveModuleLink,
                                    onDeleteModuleLink = appViewModel::deleteModuleLink,
                                    onSaveGradeGoal = appViewModel::setGradeGoal,
                                    onRetry = appViewModel::refreshData,
                                    onToggleTodo = appViewModel::toggleTodoDone,
                                    onOpenTodo = { todoId ->
                                        editingTodoId = todoId
                                        newTodoDateIso = null
                                        todoEditorOpen = true
                                    },
                                    onOpenTodoActions = { todoId -> todoActionsId = todoId },
                                    onUpdateTodoInPlace = appViewModel::saveTodo,
                                    onNewTodo = {
                                        editingTodoId = null
                                        newTodoDateIso = null
                                        todoEditorOpen = true
                                    },
                                    onSaveEvent = { event ->
                                        appViewModel.saveEvent(event)
                                        eventEditorOpen = false
                                        editingEventId = null
                                    },
                                    onDeleteEvent = { eventId ->
                                        appViewModel.deleteEvent(eventId)
                                        eventEditorOpen = false
                                        editingEventId = null
                                    },
                                    onApplyCancelRange = { eventId, edit ->
                                        appViewModel.applyCancelRange(eventId, edit)
                                        eventEditorOpen = false
                                        editingEventId = null
                                    },
                                    onDropEvent = appViewModel::dropEvent,
                                    onDropTodoOnDate = appViewModel::dropTodoOnDate,
                                    onSaveTodo = { todo ->
                                        appViewModel.saveTodo(todo)
                                        todoEditorOpen = false
                                        editingTodoId = null
                                        newTodoDateIso = null
                                    },
                                    onQuickAddTodo = appViewModel::addQuickTodo,
                                    onDeleteTodo = { todoId ->
                                        appViewModel.deleteTodo(todoId)
                                        todoEditorOpen = false
                                        editingTodoId = null
                                        newTodoDateIso = null
                                    },
                                    onPlanSubtitle = { planSubtitle = it },
                                    onCalendarSubtitle = { calendarSubtitle = it },
                                    onToggleCalendarFold = appViewModel::toggleCalendarFold,
                                    onSetCalendarStyle = appViewModel::setCalendarStyle,
                                    onSetCalendarWidth = appViewModel::setCalendarWidth,
                                    onSetCalendarHeight = appViewModel::setCalendarHeight,
                                    onResetCalendarSettings = appViewModel::resetCalendarSettings,
                                    onCalendarNewTodo = { dateIso ->
                                        editingTodoId = null
                                        newTodoDateIso = dateIso
                                        todoEditorOpen = true
                                    },
                                    newTodoDateIso = newTodoDateIso,
                                    onOpenWeekDay = { dateIso ->
                                        weekTargetIso = dateIso
                                        weekTargetEvent += 1
                                        selectTab(AppTab.STUNDENPLAN)
                                    },
                                    weekTargetIso = weekTargetIso,
                                    weekTargetEvent = weekTargetEvent,
                                    onWeekTargetConsumed = { weekTargetIso = null },
                                    collapsedTodoIds = calCollapsedTodoIds,
                                    onToggleTodoCollapsed = { id ->
                                        calCollapsedTodoIds = if (calCollapsedTodoIds.contains(id)) {
                                            calCollapsedTodoIds - id
                                        } else {
                                            calCollapsedTodoIds + id
                                        }
                                    },
                                    chatOpen = chatOpen,
                                    onOpenChat = {
                                        chatOpen = true
                                        mensaOpen = false
                                    },
                                    onCloseChat = { chatOpen = false },
                                    mensaOpen = mensaOpen,
                                    onOpenMensa = {
                                        mensaOpen = true
                                        chatOpen = false
                                    },
                                    onCloseMensa = { mensaOpen = false },
                                    mensaState = mensaState,
                                    onLoadMensa = appViewModel::loadMensa,
                                    onPreviousMensaWeek = appViewModel::previousMensaWeek,
                                    onNextMensaWeek = appViewModel::nextMensaWeek,
                                    onRetryMensa = appViewModel::retryMensa,
                                    chatState = chatState,
                                    onLoadChat = appViewModel::loadChat,
                                    onLoadOlderChat = appViewModel::loadOlderChat,
                                    onSendChat = appViewModel::sendChatMessage,
                                    onClearChat = appViewModel::clearChat,
                                    onConsumeFailedChatText = appViewModel::consumeFailedChatText,
                                    onApplyChatProposal = appViewModel::applyChatProposal,
                                    onUpdateChatProposal = appViewModel::updateChatProposal,
                                    onOpenCalendarDate = { dateIso ->
                                        calendarTargetIso = dateIso
                                        calendarTargetEvent += 1
                                        selectTab(AppTab.KALENDER)
                                    },
                                    calendarTargetIso = calendarTargetIso,
                                    calendarTargetEvent = calendarTargetEvent,
                                    onCalendarTargetConsumed = { calendarTargetIso = null },
                                    onSetTopicConfidence = appViewModel::setTopicConfidence,
                                    onSnoozeTopic = appViewModel::snoozeTopic,
                                    onSnoozeLernblock = appViewModel::snoozeLernblock,
                                    onMarkLernblockLearned = appViewModel::markLernblockLearned,
                                    onCompleteCoachGap = appViewModel::completeCoachGap,
                                    onPlanLernblocks = appViewModel::planLernblocks,
                                    onApplyWeekPlan = appViewModel::applyWeekPlan,
                                    onPlanGap = appViewModel::planGap,
                                    onAddTopicsFromText = appViewModel::addTopicsFromText,
                                    onApplyLernstand = appViewModel::applyLernstand,
                                    onSaveNotebookUrl = appViewModel::saveNotebookUrl,
                                    eventEditorOpen = eventEditorOpen,
                                    editingEventId = editingEventId,
                                    onOpenNewEvent = {
                                        editingEventId = null
                                        eventEditorOpen = true
                                    },
                                    onOpenEvent = { eventId ->
                                        editingEventId = eventId
                                        eventEditorOpen = true
                                    },
                                    onCloseEventEditor = {
                                        eventEditorOpen = false
                                        editingEventId = null
                                    },
                                    todoEditorOpen = todoEditorOpen,
                                    editingTodoId = editingTodoId,
                                    onCloseTodoEditor = {
                                        todoEditorOpen = false
                                        editingTodoId = null
                                        newTodoDateIso = null
                                    },
                                    dashCards = dashCards,
                                    layoutEdit = layoutEdit,
                                    onOpenCoach = { selectTab(AppTab.LERNCOACH) },
                                    onOpenLayoutCard = { cardId, width ->
                                        layoutCardId = cardId
                                        layoutCardWidth = width
                                    },
                                    onEditCustomCard = { cardId ->
                                        editingCardId = cardId
                                        cardEditorOpen = true
                                    },
                                    activeTapCount = activeTapCount,
                                    zoomValue = planZoomValue,
                                    onZoomCommit = onPlanZoomCommit,
                                    onPlanField = appViewModel::setPlanField,
                                    onPlanLook = appViewModel::setPlanLook,
                                    onPlanReset = appViewModel::resetPlanLook,
                                    onPlanMarks = appViewModel::setPlanMarks,
                                )
                            }
                        }
                    }
                }

                if (navLeft) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                            .statusBarsPadding()
                            .navigationBarsPadding(),
                    ) {
                        AppSideBar(
                            selectedKey = selectedTab.key,
                            email = session.email,
                            sync = profileSync,
                            syncText = profileSyncText,
                            canUndo = historyState.canUndo,
                            canRedo = historyState.canRedo,
                            onTabClick = { key -> AppTab.fromKey(key)?.let(onTabClick) },
                            onSearch = { searchOpen = true },
                            onUndo = appViewModel::undo,
                            onRedo = appViewModel::redo,
                            onOpenChat = {
                                if (selectedTab != AppTab.DASHBOARD) {
                                    selectTab(AppTab.DASHBOARD)
                                } else {
                                    closeOverlays()
                                }
                                chatOpen = true
                                mensaOpen = false
                            },
                            onProfileClick = { showProfileMenu = true },
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                        ) {
                            scaffoldBody(PaddingValues(0.dp))
                        }
                    }
                } else {
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = MaterialTheme.colorScheme.background,
                        bottomBar = {
                            AppTabBar(
                                selected = selectedTab,
                                onSelect = selectTab,
                                onActiveTap = { if (overlayOpen) selectTab(selectedTab) else activeTapCount += 1 },
                                onQuickMenu = { quickMenuOpen = true },
                            )
                        },
                    ) { innerPadding ->
                        scaffoldBody(innerPadding)
                    }
                }

                if (showProfileMenu) {
                    ProfileMenuDialog(
                        email = session.email,
                        syncText = profileSyncText,
                        layoutEditActive = layoutEdit,
                        onDismiss = { showProfileMenu = false },
                        onOpenSettings = {
                            showProfileMenu = false
                            showAccount = false
                            showTrash = false
                            modulesOpen = false
                            selectedModuleName = null
                            moduleEditorOpen = false
                            editingModuleName = null
                            eventEditorOpen = false
                            editingEventId = null
                            todoEditorOpen = false
                            editingTodoId = null
                            chatOpen = false
                            mensaOpen = false
                            showSettings = true
                        },
                        onEditLayout = {
                            showProfileMenu = false
                            layoutEdit = !layoutEdit
                        },
                        onSwitchBar = {
                            showProfileMenu = false
                            appViewModel.toggleNavSide()
                        },
                        onQuickMenu = {
                            showProfileMenu = false
                            quickMenuOpen = true
                        },
                        onSignOut = {
                            showProfileMenu = false
                            signOutConfirm = true
                        },
                    )
                }

                if (signOutConfirm) {
                    AlertDialog(
                        onDismissRequest = { signOutConfirm = false },
                        title = { Text(stringResource(R.string.confirm_title)) },
                        text = { Text(stringResource(R.string.profile_sign_out_confirm)) },
                        confirmButton = {
                            TextButton(onClick = signOut) {
                                Text(
                                    text = stringResource(R.string.action_sign_out),
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { signOutConfirm = false }) {
                                Text(stringResource(R.string.event_cancel))
                            }
                        },
                    )
                }

                val searchDoc = state.data.doc
                if (searchOpen && searchDoc != null) {
                    SearchDialog(
                        data = searchDoc,
                        onDismiss = { searchOpen = false },
                        onOpenModule = { name ->
                            searchOpen = false
                            selectTab(AppTab.LERNCOACH)
                            modulesOpen = true
                            selectedModuleName = name
                        },
                        onOpenTodo = { todoId ->
                            searchOpen = false
                            closeOverlays()
                            editingTodoId = todoId
                            todoEditorOpen = true
                        },
                        onOpenEvent = { eventId ->
                            searchOpen = false
                            closeOverlays()
                            editingEventId = eventId
                            eventEditorOpen = true
                        },
                        onOpenCard = { cardId ->
                            searchOpen = false
                            editingCardId = cardId
                            cardEditorOpen = true
                        },
                        onOpenSettings = {
                            searchOpen = false
                            closeOverlays()
                            showSettings = true
                        },
                    )
                }

                if (quickMenuOpen) {
                    QuickMenuDialog(
                        onDismiss = { quickMenuOpen = false },
                        onNewEvent = {
                            closeOverlays()
                            editingEventId = null
                            eventEditorOpen = true
                        },
                        onNewTodo = {
                            closeOverlays()
                            editingTodoId = null
                            todoEditorOpen = true
                        },
                        onQuickReminder = {
                            quickMenuOpen = false
                            quickReminderOpen = true
                        },
                        onSearch = {
                            quickMenuOpen = false
                            searchOpen = true
                        },
                    )
                }

                val actionsTodo = todoActionsId?.let { id -> state.data.doc?.todos?.firstOrNull { it.id == id } }
                if (actionsTodo != null) {
                    TodoActionsDialog(
                        todo = actionsTodo,
                        todayIso = WeekLogic.isoDate(System.currentTimeMillis(), TimeZone.getDefault()),
                        onDismiss = { todoActionsId = null },
                        onOpenCalendar = { dateIso ->
                            todoActionsId = null
                            calendarTargetIso = dateIso
                            calendarTargetEvent += 1
                            selectTab(AppTab.KALENDER)
                        },
                        onEdit = {
                            todoActionsId = null
                            editingTodoId = actionsTodo.id
                            newTodoDateIso = null
                            todoEditorOpen = true
                        },
                        onToggleDone = {
                            appViewModel.toggleTodoDone(actionsTodo.id)
                            todoActionsId = null
                        },
                        onDelete = {
                            appViewModel.deleteTodo(actionsTodo.id)
                            todoActionsId = null
                        },
                    )
                }

                if (quickReminderOpen) {
                    QuickReminderDialog(
                        onDismiss = { quickReminderOpen = false },
                        onSave = { title, triggerAtMillis ->
                            appViewModel.addQuickReminder(title, triggerAtMillis)
                            quickReminderOpen = false
                        },
                    )
                }

                if (layoutOrderOpen) {
                    LayoutOrderDialog(
                        order = dashCards.map { it.id },
                        cardTitles = cardTitles,
                        onDismiss = { layoutOrderOpen = false },
                        onApply = { order ->
                            layoutOrderOpen = false
                            appViewModel.setDashOrder(order)
                        },
                    )
                }

                val openLayoutCard = layoutCardId?.let { id -> dashCards.firstOrNull { it.id == id } }
                if (openLayoutCard != null) {
                    LayoutCardDialog(
                        cardLabel = cardLabel(openLayoutCard.id, cardTitles),
                        width = layoutCardWidth,
                        onDismiss = { layoutCardId = null },
                        onApply = { width ->
                            layoutCardId = null
                            appViewModel.setDashCardWidth(openLayoutCard.id, width)
                        },
                    )
                }

                if (cardEditorOpen) {
                    val editorDoc = state.data.doc
                    val editingId = editingCardId
                    val editingCard = editingId?.let { id -> editorDoc?.cards?.firstOrNull { it.id == id } }
                    if (editingId == null || editingCard != null) {
                        val addedIds = dashCards.map { it.id }.toSet()
                        DashCardDialog(
                            editingCardId = editingId,
                            initialTitle = editingCard?.title.orEmpty(),
                            initialUrl = editingCard?.url,
                            initialNote = editingCard?.note,
                            initialColor = editingCard?.color,
                            availableSections = if (editingId == null) {
                                TodayLogic.DASH_ADDABLE_SECTIONS.filter { it !in addedIds }
                            } else {
                                emptyList()
                            },
                            onAddSection = { sectionId ->
                                cardEditorOpen = false
                                editingCardId = null
                                appViewModel.addDashSection(sectionId)
                            },
                            onDismiss = {
                                cardEditorOpen = false
                                editingCardId = null
                            },
                            onSave = { title, url, note, color ->
                                if (editingId == null) {
                                    appViewModel.addCustomCard(title, url, note, color)
                                } else {
                                    appViewModel.saveCustomCard(editingId, title, url, note, color)
                                }
                                cardEditorOpen = false
                                editingCardId = null
                            },
                            onDelete = if (editingId != null) {
                                {
                                    appViewModel.deleteCustomCard(editingId)
                                    cardEditorOpen = false
                                    editingCardId = null
                                }
                            } else {
                                null
                            },
                        )
                    }
                }
            }
        }
      }
    }
}

/** Untere Leiste wie `.tabbar` der Web-App: schwebende Pille, gleitende Markierung, 22-dp-Symbole. */
@Composable
private fun AppTabBar(
    selected: AppTab,
    onSelect: (AppTab) -> Unit,
    onActiveTap: () -> Unit,
    onQuickMenu: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    val line = MaterialTheme.colorScheme.outlineVariant
    val accentSoft = lerp(card, accent, 0.22f)
    val tabs = AppTab.entries
    // Wischen über die Leiste wie `tabScrub`: Reiter unter dem Finger nur hervorheben, beim Loslassen öffnen.
    var scrubTarget by remember { mutableStateOf<AppTab?>(null) }
    var longPressFired by remember { mutableStateOf(false) }
    // Aktuellen Reiter und Rückruf auch in der laufenden Gestenerkennung verwenden (keine alten Closures).
    val currentSelected by rememberUpdatedState(selected)
    val currentOnSelect by rememberUpdatedState(onSelect)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            color = card.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, line),
            shadowElevation = 14.dp,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(6.dp),
            ) {
                val tabWidth = maxWidth / tabs.size
                val highlighted = scrubTarget ?: selected
                val pillOffset by animateDpAsState(
                    targetValue = tabWidth * highlighted.ordinal,
                    animationSpec = tween(durationMillis = 280),
                    label = "tabPill",
                )
                Box(
                    modifier = Modifier
                        .offset(x = pillOffset)
                        .width(tabWidth)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(20.dp))
                        .background(accentSoft),
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        // Nur noch ein Wisch-Handler auf der ganzen Leiste; Tippen und Halten liegen
                        // pro Reiter auf der Schaltfläche und können den Klick nicht mehr schlucken.
                        .pointerInput(tabs.size) {
                            val count = tabs.size
                            fun indexAt(x: Float): Int? =
                                TabSwipeLogic.tabIndexAt(x, size.width.toFloat(), count)
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                longPressFired = false
                                val drag = awaitHorizontalPointerSlopOrCancellation(down.id, down.type) { change, _ ->
                                    change.consume()
                                }
                                if (drag != null) {
                                    if (!longPressFired) {
                                        scrubTarget = indexAt(drag.position.x)?.let { tabs[it] }
                                    }
                                    val ended = horizontalDrag(drag.id) { change ->
                                        if (!longPressFired) {
                                            scrubTarget = indexAt(change.position.x)?.let { tabs[it] }
                                        }
                                        change.consume()
                                    }
                                    val target = scrubTarget
                                    scrubTarget = null
                                    if (ended && target != null && !longPressFired && target != currentSelected) {
                                        currentOnSelect(target)
                                    }
                                }
                            }
                        },
                ) {
                    tabs.forEach { tab ->
                        val active = tab == highlighted
                        val iconScale by animateFloatAsState(
                            targetValue = if (active) 1.12f else 1f,
                            label = "tabScale",
                        )
                        val iconLift by animateDpAsState(
                            targetValue = if (active) 2.dp else 0.dp,
                            label = "tabLift",
                        )
                        val tint = if (active) accent else muted.copy(alpha = 0.8f)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(20.dp))
                                .combinedClickable(
                                    role = Role.Tab,
                                    onClick = {
                                        if (tab == currentSelected) onActiveTap() else currentOnSelect(tab)
                                    },
                                    onLongClick = {
                                        longPressFired = true
                                        scrubTarget = null
                                        onQuickMenu()
                                    },
                                )
                                .semantics(mergeDescendants = true) { this.selected = tab == currentSelected }
                                .padding(top = 8.dp, bottom = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            CompositionLocalProvider(LocalContentColor provides tint) {
                                AppIconView(
                                    icon = tab.icon,
                                    size = 22.dp,
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                        translationY = -iconLift.toPx()
                                    },
                                )
                            }
                            Text(
                                text = stringResource(tab.labelRes),
                                color = tint,
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun staleMessageFor(data: DataUiState): String? {
    if (data.pendingUpload && data.uploadFailed) return null
    val failure = data.error ?: return null
    return if (failure == AuthFailure.NO_NETWORK) {
        stringResource(R.string.week_offline_cached)
    } else {
        stringResource(failure.messageRes())
    }
}

@Composable
private fun DataContent(
    tab: AppTab,
    data: DataUiState,
    selectedModule: String?,
    onOpenModule: (String) -> Unit,
    onBackFromModule: () -> Unit,
    modulesOpen: Boolean,
    onOpenModules: () -> Unit,
    onCloseModules: () -> Unit,
    moduleEditorOpen: Boolean,
    editingModuleName: String?,
    onOpenNewModule: () -> Unit,
    onOpenModuleEditor: () -> Unit,
    onCloseModuleEditor: () -> Unit,
    onSaveModule: (String, Module, String?) -> Unit,
    onDeleteModule: (String) -> Unit,
    onAddTopic: (String, String) -> Unit,
    onRenameTopic: (String, String, String) -> Unit,
    onAddTopicGap: (String, String, String) -> Unit,
    onAddTopicNote: (String, String, String) -> Unit,
    onDeleteModuleNote: (String, String) -> Unit,
    onToggleTopicDone: (String, String) -> Unit,
    onDeleteTopic: (String, String) -> Unit,
    onAddModuleGap: (String, String) -> Unit,
    onToggleModuleGap: (String, String) -> Unit,
    onDeleteModuleGap: (String, String) -> Unit,
    onAddModuleNote: (String, String) -> Unit,
    onUpdateModuleNote: (String, String, String) -> Unit,
    onSaveWeekNote: (String, String?, String, String, String?, List<NoteGap>, String?) -> Unit,
    onOpenModuleProtocol: (String) -> Unit,
    onSaveModuleLink: (String, Link) -> Unit,
    onDeleteModuleLink: (String, String) -> Unit,
    onSaveGradeGoal: (Double, Int, Double) -> Unit,
    onRetry: () -> Unit,
    onToggleTodo: (String) -> Unit,
    onOpenTodo: (String) -> Unit,
    onOpenTodoActions: (String) -> Unit,
    onUpdateTodoInPlace: (Todo) -> Unit,
    onNewTodo: () -> Unit,
    onSaveEvent: (Event) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onApplyCancelRange: (String, CancelRangeEdit) -> Unit,
    onDropEvent: (String, String, Int, DropMode) -> Unit,
    onDropTodoOnDate: (String, String) -> Unit,
    onSaveTodo: (Todo) -> Unit,
    onQuickAddTodo: (String, String) -> Unit,
    onDeleteTodo: (String) -> Unit,
    onPlanSubtitle: (String) -> Unit,
    onCalendarSubtitle: (String) -> Unit,
    onToggleCalendarFold: () -> Unit,
    onSetCalendarStyle: (String) -> Unit,
    onSetCalendarWidth: (Int) -> Unit,
    onSetCalendarHeight: (Int) -> Unit,
    onResetCalendarSettings: () -> Unit,
    onCalendarNewTodo: (String) -> Unit,
    newTodoDateIso: String?,
    onOpenWeekDay: (String) -> Unit,
    weekTargetIso: String?,
    weekTargetEvent: Int,
    onWeekTargetConsumed: () -> Unit,
    collapsedTodoIds: List<String>,
    onToggleTodoCollapsed: (String) -> Unit,
    chatOpen: Boolean,
    onOpenChat: () -> Unit,
    onCloseChat: () -> Unit,
    chatState: AiChatUiState,
    onLoadChat: () -> Unit,
    onLoadOlderChat: () -> Unit,
    onSendChat: (String) -> Unit,
    onClearChat: () -> Unit,
    onConsumeFailedChatText: () -> Unit,
    onApplyChatProposal: (String) -> Unit,
    onUpdateChatProposal: (String, KiProposalLogic.ProposalEdit) -> Unit,
    onOpenCalendarDate: (String) -> Unit,
    calendarTargetIso: String?,
    calendarTargetEvent: Int,
    onCalendarTargetConsumed: () -> Unit,
    mensaOpen: Boolean,
    onOpenMensa: () -> Unit,
    onCloseMensa: () -> Unit,
    mensaState: MensaUiState,
    onLoadMensa: () -> Unit,
    onPreviousMensaWeek: () -> Unit,
    onNextMensaWeek: () -> Unit,
    onRetryMensa: () -> Unit,
    onSetTopicConfidence: (String, String, CoachConfidence) -> Unit,
    onSnoozeTopic: (String, String) -> Unit,
    onSnoozeLernblock: (String) -> Unit,
    onMarkLernblockLearned: (String, CoachConfidence) -> Unit,
    onCompleteCoachGap: (String, String) -> Unit,
    onPlanLernblocks: (String, String, Int) -> Unit,
    onApplyWeekPlan: (List<CoachWeekPlanItem>) -> Unit,
    onPlanGap: (Int, Int, String?) -> Unit,
    onAddTopicsFromText: (String, String) -> Unit,
    onApplyLernstand: (String, List<CoachLernstandEntry>) -> Unit,
    onSaveNotebookUrl: (String, String?) -> Unit,
    eventEditorOpen: Boolean,
    editingEventId: String?,
    onOpenNewEvent: () -> Unit,
    onOpenEvent: (String) -> Unit,
    onCloseEventEditor: () -> Unit,
    todoEditorOpen: Boolean,
    editingTodoId: String?,
    onCloseTodoEditor: () -> Unit,
    dashCards: List<DashCardSpec>,
    layoutEdit: Boolean,
    onOpenCoach: () -> Unit,
    onOpenLayoutCard: (String, Int) -> Unit,
    onEditCustomCard: (String) -> Unit,
    activeTapCount: Int,
    zoomValue: Float,
    onZoomCommit: (Float) -> Unit,
    onPlanField: (String, JsonElement) -> Unit,
    onPlanLook: (String, String) -> Unit,
    onPlanReset: () -> Unit,
    onPlanMarks: (List<PlanMark>) -> Unit,
) {
    val doc = data.doc
    val error = data.error
    when {
        doc != null -> {
            val staleMessage = staleMessageFor(data)
            if (eventEditorOpen) {
                val editingEvent = editingEventId?.let { id ->
                    doc.events.firstOrNull { it.id == id }
                }
                EventEditScreen(
                    existing = editingEvent,
                    isNew = editingEventId == null,
                    modules = doc.modules,
                    allEvents = doc.events,
                    onSave = onSaveEvent,
                    onDelete = onDeleteEvent,
                    onApplyCancelRange = onApplyCancelRange,
                    onBack = onCloseEventEditor,
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (todoEditorOpen) {
                val editingTodo = editingTodoId?.let { id ->
                    doc.todos.firstOrNull { it.id == id }
                }
                TodoEditScreen(
                    existing = editingTodo,
                    isNew = editingTodoId == null,
                    modules = doc.modules,
                    onSave = onSaveTodo,
                    onDelete = onDeleteTodo,
                    onBack = onCloseTodoEditor,
                    onUpdateSubs = onUpdateTodoInPlace,
                    initialDateIso = if (editingTodoId == null) newTodoDateIso else null,
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (moduleEditorOpen) {
                val editingModule = editingModuleName?.let { name -> doc.modules[name] }
                ModuleEditScreen(
                    existingName = editingModuleName,
                    existing = editingModule,
                    isNew = editingModuleName == null,
                    modules = doc.modules,
                    settings = doc.settings,
                    events = doc.events,
                    onSave = onSaveModule,
                    onDelete = onDeleteModule,
                    onBack = onCloseModuleEditor,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                when (tab) {
                    AppTab.STUNDENPLAN -> WeekScreen(
                        data = doc,
                        isRefreshing = data.isLoading,
                        staleMessage = staleMessage,
                        onRefresh = onRetry,
                        onOpenEvent = onOpenEvent,
                        onSubtitleChange = onPlanSubtitle,
                        zoomValue = zoomValue,
                        onZoomCommit = onZoomCommit,
                        compactHeader = doc.settings.planHead == "kompakt",
                        activeTapCount = activeTapCount,
                        openDayIso = weekTargetIso,
                        openDayEvent = weekTargetEvent,
                        onOpenDayConsumed = onWeekTargetConsumed,
                        onOpenTodo = onOpenTodoActions,
                        onToggleTodo = onToggleTodo,
                        onPlanField = onPlanField,
                        onPlanLook = onPlanLook,
                        onPlanReset = onPlanReset,
                        onPlanMarks = onPlanMarks,
                        onDropEvent = onDropEvent,
                        onSaveWeekNote = onSaveWeekNote,
                        onDeleteModuleNote = onDeleteModuleNote,
                        onOpenModule = onOpenModuleProtocol,
                        modifier = Modifier.fillMaxSize(),
                    )

                    AppTab.DASHBOARD -> if (mensaOpen) {
                        MensaScreen(
                            state = mensaState,
                            onLoad = onLoadMensa,
                            onToday = onLoadMensa,
                            onPreviousWeek = onPreviousMensaWeek,
                            onNextWeek = onNextMensaWeek,
                            onRetry = onRetryMensa,
                            onBack = onCloseMensa,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else if (chatOpen) {
                        AiChatScreen(
                            state = chatState,
                            doc = doc,
                            onLoad = onLoadChat,
                            onLoadOlder = onLoadOlderChat,
                            onSend = onSendChat,
                            onClear = onClearChat,
                            onFailedTextConsumed = onConsumeFailedChatText,
                            onApplyProposal = onApplyChatProposal,
                            onUpdateProposal = onUpdateChatProposal,
                            onOpenCalendarDate = onOpenCalendarDate,
                            onBack = onCloseChat,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        TodayScreen(
                            data = doc,
                            isRefreshing = data.isLoading,
                            staleMessage = staleMessage,
                            onRefresh = onRetry,
                            onToggleTodo = onToggleTodo,
                            onOpenTodo = onOpenTodoActions,
                            onNewTodo = onNewTodo,
                            onOpenEvent = onOpenEvent,
                            onNewEvent = onOpenNewEvent,
                            onOpenChat = onOpenChat,
                            onOpenMensa = onOpenMensa,
                            onOpenCoach = onOpenCoach,
                            onPlanLernblocks = onPlanLernblocks,
                            onSnoozeTopic = onSnoozeTopic,
                            onApplyLernstand = onApplyLernstand,
                            onWeekPlanApply = onApplyWeekPlan,
                            onQuickAddTodo = onQuickAddTodo,
                            onSaveWeekNote = onSaveWeekNote,
                            onDeleteModuleNote = onDeleteModuleNote,
                            onOpenModuleProtocol = onOpenModuleProtocol,
                            dashCards = dashCards,
                            mensaState = mensaState,
                            onLoadMensa = onLoadMensa,
                            layoutEdit = layoutEdit,
                            onLayoutCard = onOpenLayoutCard,
                            onEditCustomCard = onEditCustomCard,
                            activeTapCount = activeTapCount,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    AppTab.KALENDER -> CalendarScreen(
                        data = doc,
                        isRefreshing = data.isLoading,
                        staleMessage = staleMessage,
                        onRefresh = onRetry,
                        onOpenEvent = onOpenEvent,
                        onOpenTodo = onOpenTodo,
                        onToggleTodo = onToggleTodo,
                        onOpenModule = onOpenModuleProtocol,
                        onNewTodoForDate = onCalendarNewTodo,
                        onOpenWeekDay = onOpenWeekDay,
                        onToggleFold = onToggleCalendarFold,
                        onDropTodoOnDate = onDropTodoOnDate,
                        onSetCalendarStyle = onSetCalendarStyle,
                        onSetCalendarWidth = onSetCalendarWidth,
                        onSetCalendarHeight = onSetCalendarHeight,
                        onResetCalendarSettings = onResetCalendarSettings,
                        onMonthLabelChange = onCalendarSubtitle,
                        activeTapCount = activeTapCount,
                        openDateIso = calendarTargetIso,
                        openDateEvent = calendarTargetEvent,
                        onOpenDateConsumed = onCalendarTargetConsumed,
                        collapsedTodoIds = collapsedTodoIds,
                        onToggleTodoCollapsed = onToggleTodoCollapsed,
                        modifier = Modifier.fillMaxSize(),
                    )

                    AppTab.LERNCOACH -> {
                        val coachActions = CoachActions(
                            onOpenModule = onOpenModule,
                            onSetConfidence = onSetTopicConfidence,
                            onSnoozeTopic = onSnoozeTopic,
                            onSnoozeBlock = onSnoozeLernblock,
                            onLearnBlock = onMarkLernblockLearned,
                            onCompleteGap = onCompleteCoachGap,
                            onPlanLernblocks = onPlanLernblocks,
                            onPlanGap = onPlanGap,
                        )
                        when {
                        selectedModule != null -> ModuleDetailScreen(
                            moduleName = selectedModule,
                            data = doc,
                            isRefreshing = data.isLoading,
                            staleMessage = staleMessage,
                            onRefresh = onRetry,
                            onEditModule = onOpenModuleEditor,
                            onSaveNote = onUpdateModuleNote,
                            onAddNote = onAddModuleNote,
                            onRenameTopic = onRenameTopic,
                            onAddTopicGap = onAddTopicGap,
                            onAddTopicNote = onAddTopicNote,
                            onDeleteNote = onDeleteModuleNote,
                            onAddTopic = onAddTopic,
                            onToggleTopicDone = onToggleTopicDone,
                            onDeleteTopic = onDeleteTopic,
                            onAddGap = onAddModuleGap,
                            onToggleGap = onToggleModuleGap,
                            onDeleteGap = onDeleteModuleGap,
                            onSaveLink = onSaveModuleLink,
                            onDeleteLink = onDeleteModuleLink,
                            actions = coachActions,
                            onSaveNotebookUrl = onSaveNotebookUrl,
                            onAddTopicsFromText = onAddTopicsFromText,
                            onApplyLernstand = onApplyLernstand,
                            onBack = onBackFromModule,
                            modifier = Modifier.fillMaxSize(),
                        )

                        modulesOpen -> ModulesScreen(
                            data = doc,
                            isRefreshing = data.isLoading,
                            staleMessage = staleMessage,
                            onRefresh = onRetry,
                            onOpenModule = onOpenModule,
                            onAddModule = onOpenNewModule,
                            onSaveGradeGoal = onSaveGradeGoal,
                            onBack = onCloseModules,
                            modifier = Modifier.fillMaxSize(),
                        )

                        else -> LearningCoachScreen(
                            data = doc,
                            isRefreshing = data.isLoading,
                            staleMessage = staleMessage,
                            onRefresh = onRetry,
                            onOpenModules = onOpenModules,
                            actions = coachActions,
                            activeTapCount = activeTapCount,
                            modifier = Modifier.fillMaxSize(),
                        )
                        }
                    }
                }
            }
        }

        error != null -> DataErrorScreen(failure = error, onRetry = onRetry)
        else -> DataLoadingScreen()
    }
}

@Composable
private fun DataLoadingScreen() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            CircularProgressIndicator()
            Text(
                text = stringResource(R.string.data_loading),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DataErrorScreen(
    failure: AuthFailure,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AppSpacing.screenHorizontal),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            modifier = Modifier.size(64.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.errorContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "!",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = if (failure == AuthFailure.NO_NETWORK) {
                stringResource(R.string.load_error_offline_title)
            } else {
                stringResource(R.string.load_error_title)
            },
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (failure == AuthFailure.NO_NETWORK) {
                stringResource(R.string.load_error_offline_text)
            } else {
                stringResource(failure.messageRes())
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onRetry,
            modifier = Modifier.height(AppSpacing.buttonHeight),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(stringResource(R.string.action_retry))
        }
    }
}

@Composable
private fun LoadingScreen() {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = stringResource(R.string.start_kicker),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                CircularProgressIndicator()
            }
        }
    }
}
