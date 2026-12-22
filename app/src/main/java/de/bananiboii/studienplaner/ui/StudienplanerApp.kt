package de.bananiboii.studienplaner.ui

import android.app.Activity
import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.AppLook
import de.bananiboii.studienplaner.data.AuthFailure
import de.bananiboii.studienplaner.data.BackupJson
import de.bananiboii.studienplaner.data.BackupParts
import de.bananiboii.studienplaner.data.CancelRangeEdit
import de.bananiboii.studienplaner.data.DesignColors
import de.bananiboii.studienplaner.data.DesignPreferenceStore
import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.Link
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.ThemeMode
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.reminders.NotifySettings
import de.bananiboii.studienplaner.ui.calendar.CalendarScreen
import de.bananiboii.studienplaner.ui.chat.AiChatScreen
import de.bananiboii.studienplaner.ui.chat.AiChatUiState
import de.bananiboii.studienplaner.ui.coach.LearningCoachScreen
import de.bananiboii.studienplaner.ui.components.AppIcon
import de.bananiboii.studienplaner.ui.components.AppIconView
import de.bananiboii.studienplaner.ui.components.AppSpacing
import de.bananiboii.studienplaner.ui.components.PendingUploadBanner
import de.bananiboii.studienplaner.ui.events.EventEditScreen
import de.bananiboii.studienplaner.ui.mensa.MensaScreen
import de.bananiboii.studienplaner.ui.mensa.MensaUiState
import de.bananiboii.studienplaner.ui.modules.ModuleDetailScreen
import de.bananiboii.studienplaner.ui.modules.ModuleEditScreen
import de.bananiboii.studienplaner.ui.modules.ModulesScreen
import de.bananiboii.studienplaner.ui.theme.StudienplanerTheme
import de.bananiboii.studienplaner.ui.today.TodayScreen
import de.bananiboii.studienplaner.ui.todos.TodoEditScreen
import de.bananiboii.studienplaner.ui.trash.TrashScreen
import de.bananiboii.studienplaner.ui.week.WeekScreen

private enum class AppTab(@StringRes val labelRes: Int, val icon: AppIcon) {
    TODAY(R.string.tab_today, AppIcon.TODAY),
    WEEK(R.string.tab_week, AppIcon.WEEK),
    MODULES(R.string.tab_modules, AppIcon.MODULES),
    SETTINGS(R.string.tab_settings, AppIcon.SETTINGS),
}

@Composable
fun StudienplanerApp(appViewModel: StudienplanerViewModel = viewModel()) {
    val context = LocalContext.current
    val designStore = remember { DesignPreferenceStore(context) }
    var themeMode by remember { mutableStateOf(designStore.loadThemeMode()) }
    var design by remember { mutableStateOf(designStore.loadDesign()) }
    var selectedTabName by rememberSaveable { mutableStateOf(AppTab.WEEK.name) }
    var showAccount by rememberSaveable { mutableStateOf(false) }
    var showLoginSettings by rememberSaveable { mutableStateOf(false) }
    var selectedModuleName by rememberSaveable { mutableStateOf<String?>(null) }
    var eventEditorOpen by rememberSaveable { mutableStateOf(false) }
    var editingEventId by rememberSaveable { mutableStateOf<String?>(null) }
    var todoEditorOpen by rememberSaveable { mutableStateOf(false) }
    var editingTodoId by rememberSaveable { mutableStateOf<String?>(null) }
    var showTrash by rememberSaveable { mutableStateOf(false) }
    var calendarOpen by rememberSaveable { mutableStateOf(false) }
    var coachOpen by rememberSaveable { mutableStateOf(false) }
    var chatOpen by rememberSaveable { mutableStateOf(false) }
    var mensaOpen by rememberSaveable { mutableStateOf(false) }
    var moduleEditorOpen by rememberSaveable { mutableStateOf(false) }
    var editingModuleName by rememberSaveable { mutableStateOf<String?>(null) }
    val uiState by appViewModel.uiState.collectAsState()
    val updateState by appViewModel.updateState.collectAsState()
    val reminderSettings by appViewModel.reminderSettings.collectAsState()
    val chatState by appViewModel.chatState.collectAsState()
    val mensaState by appViewModel.mensaState.collectAsState()
    val selectedTab = AppTab.valueOf(selectedTabName)

    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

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

    StudienplanerTheme(darkTheme = darkTheme, design = design) {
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
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                            AppTab.entries.forEach { tab ->
                                NavigationBarItem(
                                    selected = selectedTab == tab && !(tab == AppTab.SETTINGS && (showAccount || showTrash)),
                                    onClick = {
                                        showAccount = false
                                        showTrash = false
                                        calendarOpen = false
                                        coachOpen = false
                                        chatOpen = false
                                        mensaOpen = false
                                        moduleEditorOpen = false
                                        editingModuleName = null
                                        selectedModuleName = null
                                        eventEditorOpen = false
                                        editingEventId = null
                                        todoEditorOpen = false
                                        editingTodoId = null
                                        selectedTabName = tab.name
                                    },
                                    icon = { AppIconView(tab.icon) },
                                    label = {
                                        Text(
                                            text = stringResource(tab.labelRes),
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                )
                            }
                        }
                    },
                ) { innerPadding ->
                    val pendingFailed = state.data.doc != null && state.data.pendingUpload && state.data.uploadFailed
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        if (pendingFailed) {
                            PendingUploadBanner(
                                isRetrying = state.data.isLoading,
                                onRetry = appViewModel::retryUpload,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        ) {
                            when (selectedTab) {
                                AppTab.SETTINGS -> when {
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
                                        onSignOut = {
                                            showAccount = false
                                            showTrash = false
                                            calendarOpen = false
                                            coachOpen = false
                                            chatOpen = false
                                            mensaOpen = false
                                            moduleEditorOpen = false
                                            editingModuleName = null
                                            selectedModuleName = null
                                            eventEditorOpen = false
                                            editingEventId = null
                                            todoEditorOpen = false
                                            editingTodoId = null
                                            appViewModel.signOut()
                                        },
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
                                        onSignOut = {
                                            showAccount = false
                                            showTrash = false
                                            calendarOpen = false
                                            coachOpen = false
                                            chatOpen = false
                                            mensaOpen = false
                                            moduleEditorOpen = false
                                            editingModuleName = null
                                            selectedModuleName = null
                                            eventEditorOpen = false
                                            editingEventId = null
                                            todoEditorOpen = false
                                            editingTodoId = null
                                            appViewModel.signOut()
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }

                                else -> DataContent(
                                    tab = selectedTab,
                                    data = state.data,
                                    selectedModule = selectedModuleName,
                                    onOpenModule = { selectedModuleName = it },
                                    onBackFromModule = { selectedModuleName = null },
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
                                    onToggleTopicDone = appViewModel::toggleTopicDone,
                                    onDeleteTopic = appViewModel::deleteTopic,
                                    onAddModuleGap = appViewModel::addModuleGap,
                                    onToggleModuleGap = appViewModel::toggleModuleGap,
                                    onDeleteModuleGap = appViewModel::deleteModuleGap,
                                    onAddModuleNote = appViewModel::addModuleNote,
                                    onUpdateModuleNote = appViewModel::updateModuleNote,
                                    onSaveModuleLink = appViewModel::saveModuleLink,
                                    onDeleteModuleLink = appViewModel::deleteModuleLink,
                                    onSaveGradeGoal = appViewModel::setGradeGoal,
                                    onRetry = appViewModel::refreshData,
                                    onToggleTodo = appViewModel::toggleTodoDone,
                                    onOpenTodo = { todoId ->
                                        editingTodoId = todoId
                                        todoEditorOpen = true
                                    },
                                    onNewTodo = {
                                        editingTodoId = null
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
                                    onSaveTodo = { todo ->
                                        appViewModel.saveTodo(todo)
                                        todoEditorOpen = false
                                        editingTodoId = null
                                    },
                                    onDeleteTodo = { todoId ->
                                        appViewModel.deleteTodo(todoId)
                                        todoEditorOpen = false
                                        editingTodoId = null
                                    },
                                    calendarOpen = calendarOpen,
                                    onOpenCalendar = {
                                        calendarOpen = true
                                        coachOpen = false
                                        chatOpen = false
                                        mensaOpen = false
                                    },
                                    onCloseCalendar = { calendarOpen = false },
                                    coachOpen = coachOpen,
                                    onOpenCoach = {
                                        coachOpen = true
                                        calendarOpen = false
                                        chatOpen = false
                                        mensaOpen = false
                                    },
                                    onCloseCoach = { coachOpen = false },
                                    chatOpen = chatOpen,
                                    onOpenChat = {
                                        chatOpen = true
                                        coachOpen = false
                                        calendarOpen = false
                                        mensaOpen = false
                                    },
                                    onCloseChat = { chatOpen = false },
                                    mensaOpen = mensaOpen,
                                    onOpenMensa = {
                                        mensaOpen = true
                                        chatOpen = false
                                        coachOpen = false
                                        calendarOpen = false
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
                                    onReviewCard = appViewModel::reviewCard,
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
                                    },
                                )
                            }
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
    moduleEditorOpen: Boolean,
    editingModuleName: String?,
    onOpenNewModule: () -> Unit,
    onOpenModuleEditor: () -> Unit,
    onCloseModuleEditor: () -> Unit,
    onSaveModule: (String, Module, String?) -> Unit,
    onDeleteModule: (String) -> Unit,
    onAddTopic: (String, String) -> Unit,
    onToggleTopicDone: (String, String) -> Unit,
    onDeleteTopic: (String, String) -> Unit,
    onAddModuleGap: (String, String) -> Unit,
    onToggleModuleGap: (String, String) -> Unit,
    onDeleteModuleGap: (String, String) -> Unit,
    onAddModuleNote: (String, String) -> Unit,
    onUpdateModuleNote: (String, String, String) -> Unit,
    onSaveModuleLink: (String, Link) -> Unit,
    onDeleteModuleLink: (String, String) -> Unit,
    onSaveGradeGoal: (Double, Int, Double) -> Unit,
    onRetry: () -> Unit,
    onToggleTodo: (String) -> Unit,
    onOpenTodo: (String) -> Unit,
    onNewTodo: () -> Unit,
    onSaveEvent: (Event) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onApplyCancelRange: (String, CancelRangeEdit) -> Unit,
    onSaveTodo: (Todo) -> Unit,
    onDeleteTodo: (String) -> Unit,
    calendarOpen: Boolean,
    onOpenCalendar: () -> Unit,
    onCloseCalendar: () -> Unit,
    coachOpen: Boolean,
    onOpenCoach: () -> Unit,
    onCloseCoach: () -> Unit,
    chatOpen: Boolean,
    onOpenChat: () -> Unit,
    onCloseChat: () -> Unit,
    chatState: AiChatUiState,
    onLoadChat: () -> Unit,
    onLoadOlderChat: () -> Unit,
    onSendChat: (String) -> Unit,
    onClearChat: () -> Unit,
    onConsumeFailedChatText: () -> Unit,
    mensaOpen: Boolean,
    onOpenMensa: () -> Unit,
    onCloseMensa: () -> Unit,
    mensaState: MensaUiState,
    onLoadMensa: () -> Unit,
    onPreviousMensaWeek: () -> Unit,
    onNextMensaWeek: () -> Unit,
    onRetryMensa: () -> Unit,
    onReviewCard: (String, Boolean) -> Unit,
    eventEditorOpen: Boolean,
    editingEventId: String?,
    onOpenNewEvent: () -> Unit,
    onOpenEvent: (String) -> Unit,
    onCloseEventEditor: () -> Unit,
    todoEditorOpen: Boolean,
    editingTodoId: String?,
    onCloseTodoEditor: () -> Unit,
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
                    modifier = Modifier.fillMaxSize(),
                )
            } else if (moduleEditorOpen) {
                val editingModule = editingModuleName?.let { name -> doc.modules[name] }
                ModuleEditScreen(
                    existingName = editingModuleName,
                    existing = editingModule,
                    isNew = editingModuleName == null,
                    modules = doc.modules,
                    onSave = onSaveModule,
                    onDelete = onDeleteModule,
                    onBack = onCloseModuleEditor,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                when (tab) {
                    AppTab.WEEK -> WeekScreen(
                        data = doc,
                        isRefreshing = data.isLoading,
                        staleMessage = staleMessage,
                        onRefresh = onRetry,
                        onOpenEvent = onOpenEvent,
                        onNewEvent = onOpenNewEvent,
                        modifier = Modifier.fillMaxSize(),
                    )

                    AppTab.TODAY -> if (mensaOpen) {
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
                            onLoad = onLoadChat,
                            onLoadOlder = onLoadOlderChat,
                            onSend = onSendChat,
                            onClear = onClearChat,
                            onFailedTextConsumed = onConsumeFailedChatText,
                            onBack = onCloseChat,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else if (coachOpen) {
                        LearningCoachScreen(
                            data = doc,
                            isRefreshing = data.isLoading,
                            staleMessage = staleMessage,
                            onRefresh = onRetry,
                            onReviewCard = onReviewCard,
                            onBack = onCloseCoach,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else if (calendarOpen) {
                        CalendarScreen(
                            data = doc,
                            isRefreshing = data.isLoading,
                            staleMessage = staleMessage,
                            onRefresh = onRetry,
                            onOpenEvent = onOpenEvent,
                            onOpenTodo = onOpenTodo,
                            onBack = onCloseCalendar,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        TodayScreen(
                            data = doc,
                            isRefreshing = data.isLoading,
                            staleMessage = staleMessage,
                            onRefresh = onRetry,
                            onToggleTodo = onToggleTodo,
                            onOpenTodo = onOpenTodo,
                            onNewTodo = onNewTodo,
                            onOpenEvent = onOpenEvent,
                            onNewEvent = onOpenNewEvent,
                            onOpenCalendar = onOpenCalendar,
                            onOpenCoach = onOpenCoach,
                            onOpenChat = onOpenChat,
                            onOpenMensa = onOpenMensa,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    AppTab.MODULES -> if (selectedModule != null) {
                        ModuleDetailScreen(
                            moduleName = selectedModule,
                            data = doc,
                            isRefreshing = data.isLoading,
                            staleMessage = staleMessage,
                            onRefresh = onRetry,
                            onEditModule = onOpenModuleEditor,
                            onSaveNote = onUpdateModuleNote,
                            onAddNote = onAddModuleNote,
                            onAddTopic = onAddTopic,
                            onToggleTopicDone = onToggleTopicDone,
                            onDeleteTopic = onDeleteTopic,
                            onAddGap = onAddModuleGap,
                            onToggleGap = onToggleModuleGap,
                            onDeleteGap = onDeleteModuleGap,
                            onSaveLink = onSaveModuleLink,
                            onDeleteLink = onDeleteModuleLink,
                            onBack = onBackFromModule,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        ModulesScreen(
                            data = doc,
                            isRefreshing = data.isLoading,
                            staleMessage = staleMessage,
                            onRefresh = onRetry,
                            onOpenModule = onOpenModule,
                            onAddModule = onOpenNewModule,
                            onSaveGradeGoal = onSaveGradeGoal,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    AppTab.SETTINGS -> Unit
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
