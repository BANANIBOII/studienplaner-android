package de.bananiboii.studienplaner.ui

import android.app.Application
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.bananiboii.studienplaner.BuildConfig
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.AppFont
import de.bananiboii.studienplaner.data.AuthException
import de.bananiboii.studienplaner.data.AuthFailure
import de.bananiboii.studienplaner.data.AuthRepository
import de.bananiboii.studienplaner.data.AuthSession
import de.bananiboii.studienplaner.data.BackupJson
import de.bananiboii.studienplaner.data.BackupParts
import de.bananiboii.studienplaner.data.CalendarSettings
import de.bananiboii.studienplaner.data.CancelRangeEdit
import de.bananiboii.studienplaner.data.DashCardLayout
import de.bananiboii.studienplaner.data.DaySlotSetting
import de.bananiboii.studienplaner.data.DayTimeDesign
import de.bananiboii.studienplaner.data.DeviceApiException
import de.bananiboii.studienplaner.data.DeviceStand
import de.bananiboii.studienplaner.data.DevicesApi
import de.bananiboii.studienplaner.data.DropMode
import de.bananiboii.studienplaner.data.EncryptedSessionStore
import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.FontScale
import de.bananiboii.studienplaner.data.IcsImport
import de.bananiboii.studienplaner.data.KI_CHAT_MAX_TEXT_LENGTH
import de.bananiboii.studienplaner.data.KI_CHAT_PAGE_SIZE
import de.bananiboii.studienplaner.data.KiChatApi
import de.bananiboii.studienplaner.data.KiChatException
import de.bananiboii.studienplaner.data.KiChatFailure
import de.bananiboii.studienplaner.data.Link
import de.bananiboii.studienplaner.data.LocalStand
import de.bananiboii.studienplaner.data.LocalStandStore
import de.bananiboii.studienplaner.data.MensaApi
import de.bananiboii.studienplaner.data.MensaCacheStore
import de.bananiboii.studienplaner.data.MensaCachedWeek
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.NoteGap
import de.bananiboii.studienplaner.data.PlanMark
import de.bananiboii.studienplaner.data.PlanSettings
import de.bananiboii.studienplaner.data.PlanZoom
import de.bananiboii.studienplaner.data.SemesterSwitchOptions
import de.bananiboii.studienplaner.data.SettingsEdits
import de.bananiboii.studienplaner.data.SharedPreferencesMensaCache
import de.bananiboii.studienplaner.data.SharedPreferencesUserDataStore
import de.bananiboii.studienplaner.data.SupabaseAuthApi
import de.bananiboii.studienplaner.data.SupabaseConfig
import de.bananiboii.studienplaner.data.SupabaseDevicesApi
import de.bananiboii.studienplaner.data.SupabaseKiChatApi
import de.bananiboii.studienplaner.data.SupabaseMensaApi
import de.bananiboii.studienplaner.data.SupabaseUserDataApi
import de.bananiboii.studienplaner.data.SupabaseUserSecretsApi
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.data.UpdateError
import de.bananiboii.studienplaner.data.UpdateFetchResult
import de.bananiboii.studienplaner.data.UpdateInstaller
import de.bananiboii.studienplaner.data.UpdateLogic
import de.bananiboii.studienplaner.data.UpdatePhase
import de.bananiboii.studienplaner.data.UpdatePreferenceStore
import de.bananiboii.studienplaner.data.UpdateRepository
import de.bananiboii.studienplaner.data.UpdateInfo
import de.bananiboii.studienplaner.data.UpdateUiState
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.data.UserDataEdits
import de.bananiboii.studienplaner.data.UserDataJson
import de.bananiboii.studienplaner.data.UserDataRepository
import de.bananiboii.studienplaner.data.UserSecretsApi
import de.bananiboii.studienplaner.reminders.NotifySettingsEdits
import de.bananiboii.studienplaner.reminders.ReminderLead
import de.bananiboii.studienplaner.reminders.ReminderNotifications
import de.bananiboii.studienplaner.reminders.ReminderPreferenceStore
import de.bananiboii.studienplaner.reminders.CustomReminder
import de.bananiboii.studienplaner.reminders.ReminderScheduler
import de.bananiboii.studienplaner.reminders.ReminderSettings
import de.bananiboii.studienplaner.ui.chat.AiChatError
import de.bananiboii.studienplaner.ui.chat.AiChatUiState
import de.bananiboii.studienplaner.ui.chat.KiProposalLogic
import de.bananiboii.studienplaner.ui.coach.CoachConfidence
import de.bananiboii.studienplaner.ui.coach.CoachLernstandEntry
import de.bananiboii.studienplaner.ui.coach.CoachLogic
import de.bananiboii.studienplaner.ui.coach.CoachWeekPlanItem
import de.bananiboii.studienplaner.ui.events.EventEditLogic
import de.bananiboii.studienplaner.ui.mensa.MensaLogic
import de.bananiboii.studienplaner.ui.mensa.MensaUiState
import de.bananiboii.studienplaner.ui.today.DashCardSpec
import de.bananiboii.studienplaner.ui.today.TodayLogic
import de.bananiboii.studienplaner.ui.todos.TodoEditLogic
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

data class DataUiState(
    val doc: UserData? = null,
    val isLoading: Boolean = false,
    val error: AuthFailure? = null,
    val remoteUpdatedAt: String? = null,
    val pendingUpload: Boolean = false,
    val uploadFailed: Boolean = false,
    val conflicts: Int = 0,
    val lastSyncAtMillis: Long? = null,
)

data class AuthUiState(
    val restored: Boolean = false,
    val session: AuthSession? = null,
    val isSigningIn: Boolean = false,
    val authMessage: AuthFailure? = null,
    val data: DataUiState = DataUiState(),
)

/** Zustand der Kopf-Knöpfe Rückgängig/Wiederholen wie `histStack`/`futStack` der Web-App. */
data class HistoryUiState(
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val messageLabel: String? = null,
    val messageTab: String? = null,
    val targetTab: String? = null,
    val eventId: Long = 0L,
)

class StudienplanerViewModel(application: Application) : AndroidViewModel(application) {
    private val app: Application get() = getApplication()


    private val authRepository = AuthRepository(
        api = SupabaseAuthApi(
            baseUrl = SupabaseConfig.URL,
            anonKey = SupabaseConfig.ANON_KEY,
        ),
        sessionStore = EncryptedSessionStore(application),
    )

    private val userDataRepository = UserDataRepository(
        api = SupabaseUserDataApi(
            baseUrl = SupabaseConfig.URL,
            anonKey = SupabaseConfig.ANON_KEY,
        ),
        authRepository = authRepository,
        localStore = SharedPreferencesUserDataStore(application),
    )

    private val kiChatApi: KiChatApi = SupabaseKiChatApi(
        baseUrl = SupabaseConfig.URL,
        anonKey = SupabaseConfig.ANON_KEY,
    )

    private val mensaApi: MensaApi = SupabaseMensaApi(
        baseUrl = SupabaseConfig.URL,
        anonKey = SupabaseConfig.ANON_KEY,
    )
    private val mensaCache: MensaCacheStore = SharedPreferencesMensaCache(application)

    private val userSecretsApi: UserSecretsApi = SupabaseUserSecretsApi(
        baseUrl = SupabaseConfig.URL,
        anonKey = SupabaseConfig.ANON_KEY,
    )
    private val devicesApi: DevicesApi = SupabaseDevicesApi(
        baseUrl = SupabaseConfig.URL,
        anonKey = SupabaseConfig.ANON_KEY,
    )
    private val localStandStore = LocalStandStore(application)

    private val updateRepository = UpdateRepository()
    private val updatePreferences = UpdatePreferenceStore(application)
    private val updateInstaller = UpdateInstaller(application)
    private val reminderPreferences = ReminderPreferenceStore(application)
    private val reminderScheduler = ReminderScheduler(application)

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val _updateState = MutableStateFlow(UpdateUiState())
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()

    private val _reminderSettings = MutableStateFlow(reminderPreferences.loadSettings())
    val reminderSettings: StateFlow<ReminderSettings> = _reminderSettings.asStateFlow()

    private val _chatState = MutableStateFlow(AiChatUiState())
    val chatState: StateFlow<AiChatUiState> = _chatState.asStateFlow()

    private val _mensaState = MutableStateFlow(MensaUiState())
    val mensaState: StateFlow<MensaUiState> = _mensaState.asStateFlow()
    private var mensaJob: Job? = null
    private var mensaLoadToken = 0

    private val _historyState = MutableStateFlow(HistoryUiState())
    val historyState: StateFlow<HistoryUiState> = _historyState.asStateFlow()

    private val _keyState = MutableStateFlow(KeyUiState())
    val keyState: StateFlow<KeyUiState> = _keyState.asStateFlow()

    private val _devicesState = MutableStateFlow(DevicesUiState())
    val devicesState: StateFlow<DevicesUiState> = _devicesState.asStateFlow()

    private val _localStandCount = MutableStateFlow(localStandStore.count())
    val localStandCount: StateFlow<Int> = _localStandCount.asStateFlow()

    private val _localStands = MutableStateFlow(localStandStore.all())
    val localStands: StateFlow<List<LocalStand>> = _localStands.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    private fun updateLocalStands() {
        val stands = localStandStore.all()
        _localStands.value = stands
        _localStandCount.value = stands.size
    }

    private data class HistEntry(val snapshot: String, val label: String, val tab: String, val ts: Long)
    private data class LayEntry(
        val prevOrder: List<String>,
        val prevLayouts: Map<String, DashCardLayout>,
        val label: String,
        val tab: String,
        val ts: Long,
    )
    private val histStack = ArrayDeque<HistEntry>()
    private val futStack = ArrayDeque<HistEntry>()
    private val layStack = ArrayDeque<LayEntry>()
    private var activeTab = "dashboard"
    private var historyEventId = 0L

    init {
        ReminderNotifications.ensureChannel(application)
        viewModelScope.launch {
            val session = try {
                authRepository.restoreSession()
            } catch (_: Exception) {
                null
            }
            _uiState.update {
                it.copy(
                    restored = true,
                    session = session,
                    data = session?.let { active -> cachedState(active.userId) } ?: DataUiState(),
                )
            }
            _keyState.value = if (session == null) {
                KeyUiState(status = KeyStatus.SignInRequired, loaded = true)
            } else {
                KeyUiState(userId = session.userId)
            }
            _devicesState.value = DevicesUiState(userId = session?.userId)
            scheduleRemindersFromState()
            if (session != null) {
                loadData(session, force = false)
            }
        }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            if (_updateState.value.phase == UpdatePhase.Idle &&
                UpdateLogic.isCheckDue(updatePreferences.lastCheckMillis(), now)
            ) {
                checkForUpdatesInternal()
            }
        }
    }

    fun signIn(email: String, password: String) {
        if (_uiState.value.isSigningIn) return
        if (email.isBlank() || password.isEmpty()) {
            _uiState.update { it.copy(authMessage = AuthFailure.EMPTY_INPUT) }
            return
        }
        _uiState.update { it.copy(isSigningIn = true, authMessage = null) }
        viewModelScope.launch {
            try {
                val session = authRepository.signIn(email, password)
                _chatState.value = AiChatUiState()
                resetHistory()
                resetMensa()
                _keyState.value = KeyUiState(userId = session.userId)
                _devicesState.value = DevicesUiState(userId = session.userId)
                _uiState.update {
                    it.copy(
                        isSigningIn = false,
                        session = session,
                        authMessage = null,
                        data = cachedState(session.userId),
                    )
                }
                scheduleRemindersFromState()
                loadData(session, force = false)
            } catch (e: AuthException) {
                _uiState.update { it.copy(isSigningIn = false, authMessage = e.failure) }
            } catch (_: Exception) {
                _uiState.update { it.copy(isSigningIn = false, authMessage = AuthFailure.UNKNOWN) }
            }
        }
    }

    fun signOut() {
        val session = _uiState.value.session ?: return
        _uiState.update {
            it.copy(
                session = null,
                authMessage = null,
                isSigningIn = false,
                data = DataUiState(),
            )
        }
        _chatState.value = AiChatUiState()
        _keyState.value = KeyUiState(status = KeyStatus.SignInRequired, loaded = true)
        _devicesState.value = DevicesUiState()
        resetHistory()
        resetMensa()
        reminderScheduler.cancelAll()
        viewModelScope.launch {
            authRepository.signOut(session)
        }
    }

    /**
     * Lädt das Dokument neu vom Server. Ist keine Verbindung da, bleibt ein vorhandener
     * Zwischenspeicher sichtbar; ohne Zwischenspeicher erscheint die Fehlermeldung mit „Erneut versuchen“.
     */
    fun refreshData() {
        val session = _uiState.value.session ?: return
        viewModelScope.launch {
            loadData(session, force = true)
        }
    }

    /** Sendet eine lokal gespeicherte Änderung erneut (Abgleich mit Merge und `updated_at`). */
    fun retryUpload() {
        val session = _uiState.value.session ?: return
        if (_uiState.value.data.isLoading) return
        viewModelScope.launch {
            loadData(session, force = false)
        }
    }

    /** Hakt ein To-Do ab oder öffnet es wieder; die Änderung steht sofort lokal und wird dann hochgeladen. */
    fun toggleTodoDone(todoId: String) {
        val current = _uiState.value.data.doc ?: return
        if (current.todos.none { it.id == todoId }) return
        applyLocalEdit { doc, now -> UserDataEdits.toggleTodoDone(doc, todoId, now) }
    }

    /** Legt einen Termin an oder ändert ihn; die Änderung steht sofort lokal und wird dann hochgeladen. */
    fun saveEvent(event: Event) {
        applyLocalEdit { doc, now -> UserDataEdits.upsertEvent(doc, event, now) }
    }

    /** Verschiebt oder kopiert einen Termin per Ziehen im Stundenplan wie `evdrop` der Web-App. */
    fun dropEvent(eventId: String, dateIso: String, startMin: Int, mode: DropMode) {
        applyLocalEdit { doc, now -> UserDataEdits.applyEventDrop(doc, eventId, dateIso, startMin, mode, now) }
    }

    /** Trägt einen Ausfall-Zeitraum für eine Vorlesung ein oder nimmt ihn zurück (wie im Web). */
    fun applyCancelRange(eventId: String, edit: CancelRangeEdit) {
        applyLocalEdit { doc, now -> UserDataEdits.applyCancelRange(doc, eventId, edit, now) }
    }

    /** Legt eine Aufgabe an oder ändert sie; die Änderung steht sofort lokal und wird dann hochgeladen. */
    fun saveTodo(todo: Todo) {
        applyLocalEdit { doc, now -> UserDataEdits.upsertTodo(doc, todo, now) }
    }

    /** Schnell-Anlegen in der Dashboard-Karte „Anstehende To-Dos · diese Woche“ wie `quicktodo` im Web. */
    fun addQuickTodo(title: String, dateIso: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val todo = TodayLogic.quickTodo(clean, dateIso, TodoEditLogic.newTodoId())
        applyLocalEdit { doc, now -> UserDataEdits.upsertTodo(doc, todo, now) }
    }

    /** Verschiebt ein To-Do per Ziehen auf einen Kalendertag wie im Web (nur `date`, sonst unverändert). */
    fun dropTodoOnDate(todoId: String, dateIso: String) {
        applyLocalEdit { doc, now -> UserDataEdits.applyTodoDateDrop(doc, todoId, dateIso, now) }
    }

    /** Verschiebt einen Termin in den Papierkorb; sofort lokal, dann Upload mit Merge und `updated_at`. */
    fun deleteEvent(eventId: String) {
        applyLocalEdit { doc, now -> UserDataEdits.deleteEvent(doc, eventId, now) }
    }

    /** Verschiebt eine Aufgabe in den Papierkorb; sofort lokal, dann Upload mit Merge und `updated_at`. */
    fun deleteTodo(todoId: String) {
        applyLocalEdit { doc, now -> UserDataEdits.deleteTodo(doc, todoId, now) }
    }

    /** Stellt einen Termin oder eine Aufgabe aus dem Papierkorb wieder her. */
    fun restoreTrash(trashId: String) {
        applyLocalEdit { doc, now -> UserDataEdits.restoreTrash(doc, trashId, now) }
    }

    /** Entfernt einen Eintrag endgültig aus dem Papierkorb. */
    fun deleteTrashPermanently(trashId: String) {
        applyLocalEdit { doc, now -> UserDataEdits.deleteTrashItem(doc, trashId, now) }
    }

    /** Legt ein Modul an oder ändert es; sofort lokal, dann Upload mit Merge und `updated_at`. */
    fun saveModule(moduleName: String, module: Module, existingName: String?) {
        applyLocalEdit { doc, now ->
            UserDataEdits.upsertModule(doc, moduleName, module, existingName, now)
        }
    }

    /** Verschiebt ein Modul in den Papierkorb; sofort lokal, dann Upload mit Merge und `updated_at`. */
    fun deleteModule(moduleName: String) {
        applyLocalEdit { doc, now -> UserDataEdits.deleteModule(doc, moduleName, now) }
    }

    fun addTopic(moduleName: String, title: String) {
        applyLocalEdit { doc, now -> UserDataEdits.addTopic(doc, moduleName, title, now) }
    }

    fun toggleTopicDone(moduleName: String, topicId: String) {
        applyLocalEdit { doc, now -> UserDataEdits.toggleTopicDone(doc, moduleName, topicId, now) }
    }

    fun deleteTopic(moduleName: String, topicId: String) {
        applyLocalEdit { doc, now -> UserDataEdits.deleteTopic(doc, moduleName, topicId, now) }
    }

    /** Benennt ein Thema um (Themen-Detailansicht). */
    fun renameTopic(moduleName: String, topicId: String, title: String) {
        applyLocalEdit { doc, now -> UserDataEdits.renameTopic(doc, moduleName, topicId, title, now) }
    }

    /** Fügt eine Wissenslücke direkt am Thema hinzu (Themen-Detailansicht). */
    fun addTopicGap(moduleName: String, topicId: String, text: String) {
        val current = _uiState.value.data.doc ?: return
        val clean = text.trim()
        val topic = current.modules[moduleName]?.topics?.firstOrNull { it.id == topicId }
        if (clean.isEmpty() || topic == null) return
        Toast.makeText(app, "✓ Lücke notiert", Toast.LENGTH_SHORT).show()
        applyLocalEdit { doc, now -> UserDataEdits.addTopicGap(doc, moduleName, topicId, clean, now) }
    }

    fun addModuleGap(moduleName: String, text: String) {
        applyLocalEdit { doc, now -> UserDataEdits.addModuleGap(doc, moduleName, text, now) }
    }

    fun toggleModuleGap(moduleName: String, gapKey: String) {
        applyLocalEdit { doc, now -> UserDataEdits.toggleGap(doc, moduleName, gapKey, now) }
    }

    fun deleteModuleGap(moduleName: String, gapKey: String) {
        applyLocalEdit { doc, now -> UserDataEdits.deleteGap(doc, moduleName, gapKey, now) }
    }

    fun addModuleNote(moduleName: String, text: String) {
        applyLocalEdit { doc, now ->
            UserDataEdits.addModuleNote(doc, moduleName, text, EventEditLogic.todayIso(now), now)
        }
    }

    /** „+ Eintrag“ in der Themen-Detailansicht: neue Notiz mit `topicId`. */
    fun addTopicNote(moduleName: String, topicId: String, text: String) {
        applyLocalEdit { doc, now ->
            UserDataEdits.addModuleNote(doc, moduleName, text, EventEditLogic.todayIso(now), now, topicId)
        }
    }

    fun updateModuleNote(moduleName: String, noteId: String, text: String) {
        applyLocalEdit { doc, now -> UserDataEdits.updateModuleNote(doc, moduleName, noteId, text, now) }
    }

    /** Speichert eine Notiz aus dem Notizfenster im Stundenplan (Datum, Thema, Unklar-Punkte, neues Thema). */
    fun saveWeekNote(
        moduleName: String,
        noteId: String?,
        dateIso: String,
        text: String,
        topicId: String?,
        gaps: List<NoteGap>,
        newTopicTitle: String?,
    ) {
        applyLocalEdit { doc, now ->
            UserDataEdits.saveModuleNote(
                doc,
                moduleName,
                noteId,
                dateIso,
                text,
                topicId,
                gaps,
                now,
                newTopicTitle = newTopicTitle.orEmpty(),
            )
        }
    }

    /** Verschiebt eine Notiz in den Papierkorb („Eintrag löschen“ im Notizfenster und in der Themen-Detailansicht). */
    fun deleteModuleNote(moduleName: String, noteId: String) {
        applyLocalEdit { doc, now -> UserDataEdits.deleteModuleNote(doc, moduleName, noteId, now) }
    }

    fun saveModuleLink(moduleName: String, link: Link) {
        applyLocalEdit { doc, now -> UserDataEdits.upsertModuleLink(doc, moduleName, link, now) }
    }

    fun deleteModuleLink(moduleName: String, linkId: String) {
        applyLocalEdit { doc, now -> UserDataEdits.deleteModuleLink(doc, moduleName, linkId, now) }
    }

    /** Tagesziel des Lerncoachs wie in der Web-App (`settings.coachGoal`, „gilt auf allen Geräten“). */
    fun setCoachGoal(goal: Int) {
        applyLocalEdit { doc, now -> UserDataEdits.updateCoachGoal(doc, goal, now) }
    }

    /** Speichert das Notenziel wie die Web-App in `settings.gradeGoal` (Schnitt, ECTS, Szenario-Note). */
    fun setGradeGoal(avg: Double, ects: Int, scenario: Double) {
        applyLocalEdit { doc, now -> UserDataEdits.updateGradeGoal(doc, avg, ects, scenario, now) }
    }

    /** „Sicher“/„Wackelig“/„Üben“ an einem Thema wie `setzeGelernt` der Web-App. */
    fun setTopicConfidence(moduleName: String, topicId: String, confidence: CoachConfidence) {
        val current = _uiState.value.data.doc ?: return
        val topic = current.modules[moduleName]?.topics?.firstOrNull { it.id == topicId }
        if (topic == null) {
            Toast.makeText(app, "Das Thema gibt es nicht mehr", Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(app, CoachLogic.confidenceToast(confidence, topic.sicher), Toast.LENGTH_SHORT).show()
        applyLocalEdit { doc, now ->
            CoachLogic.setTopicConfidence(doc, moduleName, topicId, confidence, EventEditLogic.todayIso(now), now)
        }
    }

    /** „Später“/„Heute nicht“ für ein Thema (`setzeSpaeter`). */
    fun snoozeTopic(moduleName: String, topicId: String) {
        val current = _uiState.value.data.doc ?: return
        val topic = current.modules[moduleName]?.topics?.firstOrNull { it.id == topicId }
        if (topic == null) {
            Toast.makeText(app, "Das Thema gibt es nicht mehr", Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(app, "Kommt in den nächsten Tagen öfter, bis du es gemacht hast", Toast.LENGTH_SHORT).show()
        applyLocalEdit { doc, now ->
            CoachLogic.snoozeTopic(doc, moduleName, topicId, EventEditLogic.todayIso(now), now)
        }
    }

    /** „Heute nicht“ an einem Lernblock (`lernblockSpaeter`). */
    fun snoozeLernblock(eventId: String) {
        Toast.makeText(app, "Kommt in den nächsten Tagen öfter, bis du es gemacht hast", Toast.LENGTH_SHORT).show()
        applyLocalEdit { doc, now ->
            CoachLogic.snoozeLernblock(doc, eventId, EventEditLogic.todayIso(now), now)
        }
    }

    /** „Gelernt“ an einem Lernblock: Thema bewerten und Termin markieren (`lernblockSetzen`). */
    fun markLernblockLearned(eventId: String, confidence: CoachConfidence) {
        val current = _uiState.value.data.doc
        val event = current?.events?.firstOrNull { it.id == eventId }
        val module = event?.let { current.modules[it.name] }
        val title = event?.desc?.removePrefix("Lernblock · ")?.trim().orEmpty()
        val topic = event?.topicId?.let { id -> module?.topics?.firstOrNull { it.id == id } }
            ?: module?.topics?.firstOrNull { it.title.trim().equals(title, ignoreCase = true) }
        if (event == null || topic == null) {
            Toast.makeText(app, "Das Thema zu diesem Termin gibt es nicht mehr", Toast.LENGTH_SHORT).show()
            return
        }
        val label = when (confidence) {
            CoachConfidence.SECURE -> "gut gelernt"
            CoachConfidence.WOBBLY -> "geht so"
            CoachConfidence.PRACTICE -> "noch nicht"
        }
        Toast.makeText(app, "✓ $label · ${topic.title.trim()}", Toast.LENGTH_SHORT).show()
        applyLocalEdit { doc, now ->
            CoachLogic.markLernblockLearned(doc, eventId, confidence, EventEditLogic.todayIso(now), now)
        }
    }

    /** Hakt eine offene Wissenslücke im Coach ab. */
    fun completeCoachGap(moduleName: String, gapKey: String) {
        val current = _uiState.value.data.doc ?: return
        val now = System.currentTimeMillis()
        val updated = CoachLogic.completeGap(current, moduleName, gapKey, EventEditLogic.todayIso(now), now)
        if (updated == current) return
        Toast.makeText(app, "✓ Abgehakt", Toast.LENGTH_SHORT).show()
        applyLocalEdit { doc, nowMillis ->
            CoachLogic.completeGap(doc, moduleName, gapKey, EventEditLogic.todayIso(nowMillis), nowMillis)
        }
    }

    /** Legt den Lernplan eines Moduls als Lernblöcke im Kalender an. */
    fun planLernblocks(moduleName: String, time: String, length: Int) {
        val current = _uiState.value.data.doc ?: return
        val now = System.currentTimeMillis()
        val today = EventEditLogic.todayIso(now)
        val result = CoachLogic.planLernblocks(current, moduleName, time, length, today, now)
        Toast.makeText(app, result.message, Toast.LENGTH_SHORT).show()
        if (result.created.isEmpty()) return
        applyLocalEdit { doc, nowMillis ->
            CoachLogic.planLernblocks(doc, moduleName, time, length, EventEditLogic.todayIso(nowMillis), nowMillis).data
        }
    }

    /** Legt die Lernblöcke aus „Woche planen“ (Dashboard) als Termine an. */
    fun applyWeekPlan(items: List<CoachWeekPlanItem>) {
        val current = _uiState.value.data.doc ?: return
        if (items.isEmpty()) return
        val now = System.currentTimeMillis()
        val result = CoachLogic.applyWeekPlan(current, items, now)
        Toast.makeText(app, result.message, Toast.LENGTH_SHORT).show()
        if (result.created.isEmpty()) return
        applyLocalEdit { doc, nowMillis -> CoachLogic.applyWeekPlan(doc, items, nowMillis).data }
    }

    /** Plant eine freie Lücke von heute als Lernblock ein (`planGap`). */
    fun planGap(fromMin: Int, toMin: Int, moduleName: String?) {
        val current = _uiState.value.data.doc ?: return
        val now = System.currentTimeMillis()
        val today = EventEditLogic.todayIso(now)
        val nowMin = CoachLogic.minutesOfDay(now)
        val result = CoachLogic.planGap(current, fromMin, toMin, moduleName, today, nowMin, now)
        Toast.makeText(app, result.message, Toast.LENGTH_SHORT).show()
        if (result.event == null) return
        applyLocalEdit { doc, nowMillis ->
            CoachLogic.planGap(
                doc,
                fromMin,
                toMin,
                moduleName,
                EventEditLogic.todayIso(nowMillis),
                CoachLogic.minutesOfDay(nowMillis),
                nowMillis,
            ).data
        }
    }

    /** „Themen einfügen“ aus einer KI-Liste (`data-form="themen"`). */
    fun addTopicsFromText(moduleName: String, text: String) {
        val current = _uiState.value.data.doc ?: return
        val now = System.currentTimeMillis()
        val (_, count) = CoachLogic.addTopicsFromText(current, moduleName, text, now)
        val message = if (count > 0) {
            "✓ $count ${if (count == 1) "Thema" else "Themen"} angelegt"
        } else {
            "Keine neuen Themen gefunden"
        }
        Toast.makeText(app, message, Toast.LENGTH_SHORT).show()
        if (count == 0) return
        applyLocalEdit { doc, nowMillis -> CoachLogic.addTopicsFromText(doc, moduleName, text, nowMillis).first }
    }

    /** Übernimmt angehakte Lernstand-Zeilen aus KI/Notizen (`uebernehmeLernstand`). */
    fun applyLernstand(moduleName: String, entries: List<CoachLernstandEntry>) {
        if (entries.isEmpty()) {
            Toast.makeText(app, "Nichts ausgewählt", Toast.LENGTH_SHORT).show()
            return
        }
        val message = "✓ Lernstand bei ${entries.size} ${if (entries.size == 1) "Thema" else "Themen"} übernommen"
        Toast.makeText(app, message, Toast.LENGTH_SHORT).show()
        applyLocalEdit { doc, now ->
            CoachLogic.applyLernstand(doc, moduleName, entries, EventEditLogic.todayIso(now), now)
        }
    }

    /** Speichert den NotebookLM-Link eines Moduls (leer entfernt ihn). */
    fun saveNotebookUrl(moduleName: String, url: String?) {
        applyLocalEdit { doc, now ->
            val module = doc.modules[moduleName] ?: return@applyLocalEdit doc
            val updated = module.copy(notebookUrl = url?.trim()?.takeIf { it.isNotEmpty() })
            doc.copy(modules = doc.modules.mapValues { (name, value) -> if (name == moduleName) updated else value }, updatedAt = now)
        }
    }

    /** Merkt sich den aktiven Reiter (für „Rückgängig: … · Zu: …“ wie in der Web-App). */
    fun setActiveTab(key: String) {
        activeTab = key
    }

    /** Rückgängig wie im Web: zuerst eine neuere Layout-Änderung, sonst die letzte Datenänderung. */
    fun undo() {
        val session = _uiState.value.session ?: return
        val current = _uiState.value.data.doc ?: return
        val lastLay = layStack.lastOrNull()
        val lastData = histStack.lastOrNull()
        if (lastLay != null && (lastData == null || lastLay.ts >= lastData.ts)) {
            layStack.removeLast()
            publishHistory(message = lastLay.label, targetTab = lastLay.tab)
            runLocalEdit(session, current, record = false) { doc, _ ->
                DeviceStand.withDashLayout(doc, lastLay.prevOrder, lastLay.prevLayouts)
            }
            return
        }
        val entry = histStack.removeLastOrNull() ?: return
        futStack.addLast(HistEntry(HistoryLogic.snapshot(current), entry.label, entry.tab, System.currentTimeMillis()))
        if (futStack.size > HistoryLogic.HISTORY_MAX) futStack.removeFirst()
        val restored = HistoryLogic.restore(entry.snapshot, current)
        publishHistory(message = entry.label, tab = entry.tab, targetTab = entry.tab)
        runLocalEdit(session, current, record = false) { _, nowMillis -> restored.copy(updatedAt = nowMillis) }
    }

    /** Wiederholen wie im Web: stellt die zuletzt zurückgenommene Datenänderung wieder her. */
    fun redo() {
        val session = _uiState.value.session ?: return
        val current = _uiState.value.data.doc ?: return
        val entry = futStack.removeLastOrNull() ?: return
        histStack.addLast(HistEntry(HistoryLogic.snapshot(current), entry.label, entry.tab, System.currentTimeMillis()))
        if (histStack.size > HistoryLogic.HISTORY_MAX) histStack.removeFirst()
        val restored = HistoryLogic.restore(entry.snapshot, current)
        publishHistory()
        runLocalEdit(session, current, record = false) { _, nowMillis -> restored.copy(updatedAt = nowMillis) }
    }

    /** Zoom des Stundenplans wie die Web-App im Gerätestand `geraetStand.zoomY` ablegen. */
    fun setPlanZoom(zoom: Float) {
        applyLocalEdit { doc, _ ->
            DeviceStand.withField(doc, DeviceStand.FIELD_ZOOM_Y, JsonPrimitive(PlanZoom.normalize(zoom)))
        }
    }

    /** Schriftgröße wie die Web-App im Gerätestand `geraetStand.fontScale` ablegen (80–150 %). */
    fun setFontScale(scale: Int) {
        applyLocalEdit { doc, _ ->
            DeviceStand.withField(doc, DeviceStand.FIELD_FONT_SCALE, JsonPrimitive(FontScale.normalize(scale)))
        }
    }

    /** Schriftart wie `settings.font`: Inter, System, Serif oder Rund (nur auf diesem Gerät). */
    fun setFont(font: AppFont) {
        applyLocalEdit { doc, _ ->
            DeviceStand.withField(doc, DeviceStand.FIELD_FONT, JsonPrimitive(font.storageKey))
        }
    }

    /** Automatisch nach Tageszeit wie `settings.dynDay`. */
    fun setDynDay(enabled: Boolean) {
        applyLocalEdit { doc, _ ->
            DeviceStand.withField(doc, DeviceStand.FIELD_DYN_DAY, JsonPrimitive(enabled))
        }
    }

    /** Tageszeit-Abschnitte wie `settings.daySlots` (4 Einträge mit Design-ID und Hell/Dunkel). */
    fun setDaySlots(slots: List<DaySlotSetting?>) {
        applyLocalEdit { doc, _ ->
            DeviceStand.withField(doc, DeviceStand.FIELD_DAY_SLOTS, DayTimeDesign.toJson(slots))
        }
    }

    /** Startseite wie `settings.startTab` (Werte der Web-App). */
    fun setStartTab(value: String) {
        applyLocalEdit { doc, _ ->
            DeviceStand.withField(doc, DeviceStand.FIELD_START_TAB, JsonPrimitive(DeviceStand.normalizeStartTab(value)))
        }
    }

    /** Reiterleiste wie `settings.navSide`: "", "left" oder "bottom". */
    fun setNavSide(value: String) {
        val normalized = when (value) {
            DeviceStand.NAV_LEFT -> DeviceStand.NAV_LEFT
            DeviceStand.NAV_BOTTOM -> DeviceStand.NAV_BOTTOM
            else -> ""
        }
        applyLocalEdit { doc, _ ->
            DeviceStand.withField(doc, DeviceStand.FIELD_NAV_SIDE, JsonPrimitive(normalized))
        }
    }

    /** Haken bei Listen wie `settings.checkSide`: "left" oder "right". */
    fun setCheckSide(value: String) {
        val normalized = if (value == DeviceStand.CHECK_RIGHT) DeviceStand.CHECK_RIGHT else DeviceStand.CHECK_LEFT
        applyLocalEdit { doc, _ ->
            DeviceStand.withField(doc, DeviceStand.FIELD_CHECK_SIDE, JsonPrimitive(normalized))
        }
    }

    /** Semester-Bezeichnung wie `settings.semester` speichern. */
    fun setSemester(value: String) {
        applyLocalEdit { doc, now -> SettingsEdits.setSemester(doc, value, now) }
    }

    /** Vorlesungsfreie Zeit hinzufügen; Fehler wie im Web als Meldung. */
    fun addBreak(name: String, from: String, to: String) {
        val doc = _uiState.value.data.doc ?: return
        val id = "b${System.currentTimeMillis().toString(36)}"
        val (_, error) = SettingsEdits.addBreak(doc, name, from, to, id, System.currentTimeMillis())
        if (error != null) {
            _message.value = error
            return
        }
        applyLocalEdit { d, now -> SettingsEdits.addBreak(d, name, from, to, id, now).first }
    }

    fun removeBreak(id: String) {
        applyLocalEdit { doc, now -> SettingsEdits.removeBreak(doc, id, now) }
    }

    fun renameKind(id: String, label: String) {
        applyLocalEdit { doc, now -> SettingsEdits.renameKind(doc, id, label, now) }
    }

    fun addKind(label: String) {
        val doc = _uiState.value.data.doc ?: return
        val id = "k${System.currentTimeMillis().toString(36)}"
        val (_, error) = SettingsEdits.addKind(doc, label, id, System.currentTimeMillis())
        if (error != null) {
            _message.value = error
            return
        }
        applyLocalEdit { d, now -> SettingsEdits.addKind(d, label, id, now).first }
    }

    fun deleteKind(id: String) {
        val doc = _uiState.value.data.doc ?: return
        val (_, error) = SettingsEdits.deleteKind(doc, id, System.currentTimeMillis())
        if (error != null) {
            _message.value = error
            return
        }
        applyLocalEdit { d, now -> SettingsEdits.deleteKind(d, id, now).first }
    }

    /** Semesterwechsel wie im Web: vorher lokaler Stand, Änderung mit Undo-Verlauf. */
    fun applySemesterSwitch(options: SemesterSwitchOptions) {
        val session = _uiState.value.session ?: return
        val current = _uiState.value.data.doc ?: return
        val stand = SettingsEdits.semesterStand(current, options.ab)
        localStandStore.saveDoc(current, "Vor Semesterwechsel", force = true)
        updateLocalStands()
        runLocalEdit(session, current) { doc, now ->
            SettingsEdits.applySemesterSwitch(doc, options, now).first
        }
        val weg = stand.erledigt + if (options.offen) stand.offen else 0
        _message.value = buildString {
            append("Semesterwechsel: ").append(stand.termine).append(" Termine, ").append(weg).append(" To-Dos entfernt")
            if (stand.module.isNotEmpty()) append(", ").append(stand.module.size).append(" Module archiviert")
        }
    }

    /** ICS-Datei ersetzt die Termine wie `change === "ics"` der Web-App. */
    fun importIcsReplace(text: String) {
        val now = System.currentTimeMillis()
        val events = IcsImport.parseEvents(text) { "evt-${java.util.UUID.randomUUID()}" }
        if (events.isEmpty()) {
            _message.value = "In dieser Datei wurden keine Termine gefunden."
            return
        }
        applyLocalEdit { doc, stamp -> doc.copy(events = events, updatedAt = stamp) }
        _message.value = "${events.size} Termine wurden geladen."
    }

    /** ICS-Abgleich wie `change === "icssync"` der Web-App; merkt sich `settings.icsSync`. */
    fun syncIcs(text: String, fileName: String) {
        val parsed = IcsImport.parseCalendar(text)
        if (parsed.events.isEmpty()) {
            _message.value = "In dieser Datei wurden keine Termine gefunden."
            return
        }
        val doc = _uiState.value.data.doc ?: return
        val (_, preview) = IcsImport.sync(doc.events, parsed) { "evt-${java.util.UUID.randomUUID()}" }
        applyLocalEdit { d, now ->
            val (events, result) = IcsImport.sync(d.events, parsed) { "evt-${java.util.UUID.randomUUID()}" }
            d.copy(
                events = events,
                settings = d.settings.copy(
                    icsSync = IcsImport.syncInfo(now, parsed.calName.ifEmpty { fileName }, result),
                ),
                updatedAt = now,
            )
        }
        _message.value = "Abgleich: ${preview.added} neu · ${preview.updated} aktualisiert · ${preview.removed} entfernt. " +
            "Von Hand angelegte Termine bleiben unverändert."
    }

    /** Einen lokalen Stand wiederherstellen wie `restoreLocalStand`; jetziger Stand bleibt per Undo erhalten. */
    fun restoreLocalStand(t: Long) {
        val session = _uiState.value.session ?: return
        val current = _uiState.value.data.doc ?: return
        val stand = localStandStore.all().firstOrNull { it.t == t }
        if (stand == null) {
            _message.value = "Dieser Stand ist nicht mehr vorhanden."
            return
        }
        val restored = try {
            UserDataJson.parse(stand.data)
        } catch (_: Exception) {
            _message.value = "Dieser Stand ist beschädigt und lässt sich nicht laden."
            return
        }
        runLocalEdit(
            session = session,
            current = current,
            record = true,
            standReason = "Wiederhergestellt",
            forceStand = true,
        ) { _, now -> restored.copy(updatedAt = now) }
        _message.value = "Lokaler Stand wiederhergestellt"
    }

    /** Kompakte Kopfzeile wie `headset` der Web-App in `settings.planHead` speichern. */
    fun setPlanHead(value: String) {
        applyLocalEdit { doc, now -> UserDataEdits.updatePlanHead(doc, value, now) }
    }

    /** Kategorie-Farbe wie `catcolor` der Web-App in `settings.plan[key]` speichern. */
    fun setCategoryColor(key: String, hex: String) {
        applyLocalEdit { doc, now ->
            val updated = PlanSettings.withCategoryColor(doc, key, hex)
            if (updated.settings.plan == doc.settings.plan) doc else updated.copy(updatedAt = now)
        }
    }

    /** „Alle Daten zurücksetzen“ wie `resetall` der Web-App; Undo bleibt über den Verlauf möglich. */
    fun resetAllData() {
        applyLocalEdit { doc, now -> UserDataEdits.resetAll(doc, now) }
    }

    /** „Stand sichern“ in der Diagnose; gleiche Regeln wie `storeStand("Manuell", true)` im Web. */
    fun saveLocalStand() {
        val doc = _uiState.value.data.doc ?: return
        val added = localStandStore.saveDoc(doc, "Manuell", force = true)
        updateLocalStands()
        Toast.makeText(
            app,
            if (added) R.string.settings_diagnose_stand_saved else R.string.settings_diagnose_stand_unchanged,
            Toast.LENGTH_SHORT,
        ).show()
    }

    /** Liest den Key-Status aus `user_secrets` (nur `updated_at`, nie den Key selbst). */
    fun loadKeyStatus(force: Boolean = false) {
        val session = _uiState.value.session
        if (session == null) {
            _keyState.value = KeyUiState(status = KeyStatus.SignInRequired, loaded = true)
            return
        }
        val current = _keyState.value
        if (current.busy) return
        if (!force && current.userId == session.userId && current.loaded) return
        val initial = current.userId != session.userId || !current.loaded
        _keyState.value = KeyUiState(
            userId = session.userId,
            status = if (initial) KeyStatus.Loading else current.status,
            loaded = false,
            busy = true,
        )
        viewModelScope.launch {
            val status = fetchKeyStatus(session)
            if (_uiState.value.session?.userId != session.userId) return@launch
            _keyState.value = KeyUiState(userId = session.userId, status = status, loaded = true, busy = false)
        }
    }

    /** Speichert den Gemini-Key wie `saveGeminiKey` der Web-App (Insert, bei 23505 Update). */
    fun saveGeminiKey(key: String) {
        val session = _uiState.value.session
        if (session == null) {
            Toast.makeText(app, R.string.settings_ki_sign_in_toast, Toast.LENGTH_SHORT).show()
            return
        }
        val clean = key.trim()
        if (clean.isEmpty() || _keyState.value.busy) return
        _keyState.update { it.copy(userId = session.userId, busy = true) }
        viewModelScope.launch {
            val saved = try {
                val result = authRepository.runAuthorized(session) { active ->
                    userSecretsApi.saveKey(active.accessToken, active.userId, clean)
                }
                updateSessionIfSame(session.userId, result.session)
                true
            } catch (_: Exception) {
                false
            }
            if (_uiState.value.session?.userId != session.userId) return@launch
            if (!saved) {
                _keyState.update { it.copy(busy = false) }
                Toast.makeText(app, R.string.settings_ki_save_failed, Toast.LENGTH_SHORT).show()
                return@launch
            }
            Toast.makeText(app, R.string.settings_ki_saved_toast, Toast.LENGTH_SHORT).show()
            val status = fetchKeyStatus(session)
            if (_uiState.value.session?.userId != session.userId) return@launch
            _keyState.value = KeyUiState(userId = session.userId, status = status, loaded = true, busy = false)
        }
    }

    /** Entfernt den Gemini-Key wie `deleteGeminiKey` der Web-App. */
    fun deleteGeminiKey() {
        val session = _uiState.value.session ?: return
        if (_keyState.value.busy) return
        _keyState.update { it.copy(userId = session.userId, busy = true) }
        viewModelScope.launch {
            val removed = try {
                val result = authRepository.runAuthorized(session) { active ->
                    userSecretsApi.deleteKey(active.accessToken, active.userId)
                }
                updateSessionIfSame(session.userId, result.session)
                true
            } catch (_: Exception) {
                false
            }
            if (_uiState.value.session?.userId != session.userId) return@launch
            if (!removed) {
                _keyState.update { it.copy(busy = false) }
                Toast.makeText(app, R.string.settings_ki_remove_failed, Toast.LENGTH_SHORT).show()
                return@launch
            }
            Toast.makeText(app, R.string.settings_ki_removed_toast, Toast.LENGTH_SHORT).show()
            val status = fetchKeyStatus(session)
            if (_uiState.value.session?.userId != session.userId) return@launch
            _keyState.value = KeyUiState(userId = session.userId, status = status, loaded = true, busy = false)
        }
    }

    /** Lädt die angemeldeten Geräte wie `loadGeraete` der Web-App (Edge Function `geraete`). */
    fun loadDevices(force: Boolean = false) {
        val session = _uiState.value.session
        if (session == null) {
            _devicesState.value = DevicesUiState()
            return
        }
        val current = _devicesState.value
        if (current.loading) return
        if (!force && current.userId == session.userId && (current.devices != null || current.error != null)) return
        _devicesState.value = DevicesUiState(userId = session.userId, devices = null, loading = true, error = null)
        viewModelScope.launch {
            var devices: List<de.bananiboii.studienplaner.data.AccountDevice>? = null
            var failureRes: Int? = null
            try {
                val result = authRepository.runAuthorized(session) { active ->
                    devicesApi.listDevices(active.accessToken)
                }
                updateSessionIfSame(session.userId, result.session)
                devices = result.value
                failureRes = null
            } catch (e: DeviceApiException) {
                failureRes = if (e.sessionExpired) R.string.settings_devices_error_sign_in else R.string.settings_devices_error_load
            } catch (e: AuthException) {
                failureRes = if (e.failure == AuthFailure.SESSION_EXPIRED) {
                    R.string.settings_devices_error_sign_in
                } else {
                    R.string.settings_devices_error_load
                }
            } catch (_: Exception) {
                failureRes = R.string.settings_devices_error_load
            }
            if (_uiState.value.session?.userId != session.userId) return@launch
            _devicesState.value = DevicesUiState(
                userId = session.userId,
                devices = devices,
                loading = false,
                error = failureRes?.let { app.getString(it) },
            )
        }
    }

    /** Meldet ein anderes Gerät ab wie `geraetAbmelden` der Web-App und lädt die Liste neu. */
    fun signOutDevice(deviceId: String) {
        val session = _uiState.value.session ?: return
        viewModelScope.launch {
            var toastRes: Int = R.string.settings_devices_signed_out_toast
            try {
                val result = authRepository.runAuthorized(session) { active ->
                    devicesApi.signOutDevice(active.accessToken, deviceId)
                }
                updateSessionIfSame(session.userId, result.session)
            } catch (e: DeviceApiException) {
                toastRes = if (e.messageText.contains("kann hier nicht")) {
                    R.string.settings_devices_error_cannot
                } else {
                    R.string.settings_devices_error_sign_out
                }
            } catch (_: Exception) {
                toastRes = R.string.settings_devices_error_sign_out
            }
            if (_uiState.value.session?.userId != session.userId) return@launch
            Toast.makeText(app, toastRes, Toast.LENGTH_SHORT).show()
            _devicesState.value = DevicesUiState(userId = session.userId)
            loadDevices(force = true)
        }
    }

    private suspend fun fetchKeyStatus(session: AuthSession): KeyStatus = try {
        val result = authRepository.runAuthorized(session) { active ->
            userSecretsApi.fetchUpdatedAt(active.accessToken, active.userId)
        }
        updateSessionIfSame(session.userId, result.session)
        result.value?.let { KeyStatus.Saved(it) } ?: KeyStatus.None
    } catch (_: Exception) {
        KeyStatus.Error
    }

    private fun updateSessionIfSame(userId: String, refreshed: AuthSession) {
        _uiState.update { state ->
            if (state.session?.userId == userId) state.copy(session = refreshed) else state
        }
    }

    /** Schreibt eine Stundenplan-Option wie die Web-App in den Gerätestand (`geraetStand`). */
    fun setPlanField(field: String, value: JsonElement) {
        applyLocalEdit { doc, _ -> DeviceStand.withField(doc, field, value) }
    }

    /** Setzt `geraetStand.planLook.grid` oder `.now` wie die Web-App (Farben im Stundenplan-Menü). */
    fun setPlanLook(key: String, value: String) {
        applyLocalEdit { doc, _ ->
            PlanSettings.withLook(
                doc,
                grid = if (key == "grid") value else null,
                now = if (key == "now") value else null,
            )
        }
    }

    /** „Standard“ im Stundenplan-Menü: Hintergrund und Jetzt-Linie zurücksetzen. */
    fun resetPlanLook() {
        applyLocalEdit { doc, _ -> PlanSettings.resetLook(doc) }
    }

    /** Schreibt die Leisten & Pausen in `settings.planMarks` (wie im Web). */
    fun setPlanMarks(marks: List<PlanMark>) {
        applyLocalEdit { doc, _ -> PlanSettings.withMarks(doc, marks) }
    }

    /** Klappt den Kalender wie `calfold` der Web-App auf eine Woche ein oder wieder aus (`geraetStand.cal.fold`). */
    fun toggleCalendarFold() {
        applyLocalEdit { doc, _ ->
            CalendarSettings.withFold(doc, !CalendarSettings.readFold(doc))
        }
    }

    /** Kalender-Stil wie `calstyle` der Web-App (`geraetStand.cal.style`: `pill`, `bar`, `ring`). */
    fun setCalendarStyle(style: String) {
        applyLocalEdit { doc, _ -> CalendarSettings.withStyle(doc, style) }
    }

    /** Breite des Kalenders wie der Regler der Web-App (`geraetStand.cal.w`, 60–120 %). */
    fun setCalendarWidth(width: Int) {
        applyLocalEdit { doc, _ -> CalendarSettings.withWidth(doc, width) }
    }

    /** Höhe der Tage wie der Regler der Web-App (`geraetStand.cal.h`, 60–200 %). */
    fun setCalendarHeight(height: Int) {
        applyLocalEdit { doc, _ -> CalendarSettings.withHeight(doc, height) }
    }

    /** „Standard“ der Kalender-Darstellung wie `calreset` der Web-App. */
    fun resetCalendarSettings() {
        applyLocalEdit { doc, _ -> CalendarSettings.reset(doc) }
    }

    /** „Leiste wechseln“ wie `toggleNavSide` der Web-App: untere Leiste oder linke Seitenleiste. */
    fun toggleNavSide() {
        val current = _uiState.value.data.doc ?: return
        val next = DeviceStand.toggledNavSide(DeviceStand.navSide(current))
        applyLocalEdit { doc, _ ->
            DeviceStand.withField(doc, DeviceStand.FIELD_NAV_SIDE, JsonPrimitive(next))
        }
    }

    private fun currentDashCards(doc: UserData): List<DashCardSpec> =
        TodayLogic.dashLayout(doc, DeviceStand.dashOrder(doc), DeviceStand.dashLayouts(doc))

    private fun dashLayoutMap(cards: List<DashCardSpec>): Map<String, DashCardLayout> =
        cards.associate { it.id to DashCardLayout(c = it.c, r = it.r, w = it.w, h = it.h) }

    /**
     * Speichert Reihenfolge (`dashOrder`) und Raster (`layouts.dash`) wie „Layout bearbeiten“ im Web
     * und legt vorher einen Layout-Schritt für „Rückgängig“ an.
     */
    private fun saveDashLayout(label: String, transform: (List<DashCardSpec>) -> List<DashCardSpec>) {
        val session = _uiState.value.session ?: return
        val current = _uiState.value.data.doc ?: return
        val before = currentDashCards(current)
        val after = TodayLogic.placeDashCards(transform(before))
        val order = after.map { it.id }
        val layouts = dashLayoutMap(after)
        val prevOrder = DeviceStand.dashOrder(current)
        val prevLayouts = DeviceStand.dashLayouts(current)
        if (order == prevOrder && layouts == prevLayouts) return
        layStack.addLast(LayEntry(prevOrder, prevLayouts, label, activeTab, System.currentTimeMillis()))
        if (layStack.size > HistoryLogic.HISTORY_MAX) layStack.removeFirst()
        publishHistory()
        runLocalEdit(session, current, record = false) { doc, _ ->
            DeviceStand.withDashLayout(doc, order, layouts)
        }
    }

    /** Speichert die Reihenfolge der Dashboard-Karten wie „Übernehmen“ im Web (`dashOrder` + Raster). */
    fun setDashOrder(order: List<String>) {
        saveDashLayout("Karten sortiert") { cards ->
            val byId = cards.associateBy { it.id }
            val ordered = order.mapNotNull { byId[it] }.distinctBy { it.id }
            val missing = cards.filter { card -> ordered.none { it.id == card.id } }
            ordered + missing
        }
    }

    /** Ändert die Breite einer Dashboard-Karte in Spalten (1–12) wie das Ziehen am Rand im Web. */
    fun setDashCardWidth(cardId: String, width: Int) {
        val clamped = TodayLogic.clampDashWidth(width)
        saveDashLayout("Layout verschoben") { cards ->
            cards.map { card -> if (card.id == cardId) card.copy(w = clamped) else card }
        }
    }

    /** „+ Karte“: fügt einen weiteren Dashboard-Abschnitt der Web-App als Karte hinzu. */
    fun addDashSection(sectionId: String) {
        if (sectionId !in TodayLogic.DASH_ADDABLE_SECTIONS) return
        saveDashLayout("Layout verschoben") { cards ->
            if (cards.any { it.id == sectionId }) cards else cards + TodayLogic.newDashCard(sectionId)
        }
    }

    /** „+ Karte“ wie im Web: legt eine eigene Karte (Link/Notiz) an und hängt sie ans Raster an. */
    fun addCustomCard(title: String, url: String, note: String, color: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        applyLocalEdit { doc, now ->
            val (withCard, _) = UserDataEdits.addCard(
                data = doc,
                title = cleanTitle,
                url = UserDataEdits.cardUrl(url),
                note = note.trim(),
                color = color,
                nowMillis = now,
            )
            val cards = TodayLogic.placeDashCards(currentDashCards(withCard))
            DeviceStand.withDashLayout(withCard, cards.map { it.id }, dashLayoutMap(cards))
        }
    }

    /** „Karte bearbeiten“ wie im Web: Titel, Link, Notiz und Farbe einer eigenen Karte ändern. */
    fun saveCustomCard(cardId: String, title: String, url: String, note: String, color: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        applyLocalEdit { doc, now ->
            UserDataEdits.updateCard(
                data = doc,
                cardId = cardId,
                title = cleanTitle,
                url = UserDataEdits.cardUrl(url),
                note = note.trim(),
                color = color,
                nowMillis = now,
            )
        }
    }

    /** „Löschen“ bei einer eigenen Karte wie im Web: in den Papierkorb und aus dem Raster nehmen. */
    fun deleteCustomCard(cardId: String) {
        applyLocalEdit { doc, now ->
            val withTrash = UserDataEdits.deleteCard(doc, cardId, now)
            if (withTrash === doc) return@applyLocalEdit doc
            val cards = TodayLogic.placeDashCards(currentDashCards(withTrash))
            DeviceStand.withDashLayout(withTrash, cards.map { it.id }, dashLayoutMap(cards))
        }
    }

    /** „Zurücksetzen“ im Layout-Modus wie `layreset` der Web-App: Reihenfolge und Raster leeren. */
    fun resetDashOrder() {
        val session = _uiState.value.session ?: return
        val current = _uiState.value.data.doc ?: return
        val previousOrder = DeviceStand.dashOrder(current)
        val previousLayouts = DeviceStand.dashLayouts(current)
        layStack.addLast(LayEntry(previousOrder, previousLayouts, "Layout zurückgesetzt", activeTab, System.currentTimeMillis()))
        if (layStack.size > HistoryLogic.HISTORY_MAX) layStack.removeFirst()
        publishHistory()
        runLocalEdit(session, current, record = false) { doc, _ ->
            DeviceStand.clearDashLayout(doc)
        }
    }

    /** Plant eine Schnell-Erinnerung (einmalig oder wöchentlich) als lokalen Alarm. */
    fun addQuickReminder(title: String, triggerAtMillis: Long) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        val app = getApplication<Application>()
        val saved = reminderScheduler.addQuickReminder(
            title = trimmed,
            triggerAtMillis = triggerAtMillis,
            text = app.getString(R.string.quick_reminder_title),
        )
        if (saved) Toast.makeText(app, R.string.quick_reminder_done, Toast.LENGTH_SHORT).show()
    }

    /** Schaltet die lokalen Erinnerungen ein oder aus und plant die Alarme neu. */
    fun setRemindersEnabled(enabled: Boolean) {
        val current = _reminderSettings.value
        if (current.enabled == enabled) return
        updateReminderSettings(current.copy(enabled = enabled))
    }

    /** Ändert die feste Uhrzeit der Erinnerungen (Minuten seit Mitternacht). */
    fun setReminderTime(minutes: Int) {
        val normalized = minutes.coerceIn(0, 23 * 60 + 59)
        val current = _reminderSettings.value
        if (current.timeMinutes == normalized) return
        updateReminderSettings(current.copy(timeMinutes = normalized))
    }

    /** Ändert die zusätzliche Vorlaufzeit (aus, am Vortag oder 1 Stunde vorher). */
    fun setReminderLead(lead: ReminderLead) {
        val current = _reminderSettings.value
        if (current.lead == lead) return
        updateReminderSettings(current.copy(lead = lead))
    }

    /** Ändert die globale Vorwarnzeit der Modul-Erinnerungen in `settings.notify` (Web-kompatibel). */
    fun setNotifyLead(minutes: Int) {
        applyLocalEdit { doc, now ->
            UserDataEdits.updateNotify(doc, now) { NotifySettingsEdits.setGlobalLead(it, minutes) }
        }
    }

    /** Schaltet die Modul-Erinnerungen eines Moduls in `settings.notify.mods` ein oder aus. */
    fun setModuleNotifyEnabled(moduleName: String, enabled: Boolean) {
        applyLocalEdit { doc, now ->
            UserDataEdits.updateNotify(doc, now) { NotifySettingsEdits.setModuleOn(it, moduleName, enabled) }
        }
    }

    /** Setzt die eigene Vorwarnzeit eines Moduls in Minuten; `null` gilt für die allgemeine Zeit. */
    fun setModuleNotifyLead(moduleName: String, minutes: Int?) {
        applyLocalEdit { doc, now ->
            UserDataEdits.updateNotify(doc, now) { NotifySettingsEdits.setModuleLead(it, moduleName, minutes) }
        }
    }

    /** Schaltet die Fristen am Morgen in `settings.notify.fristen` ein oder aus. */
    fun setFristenEnabled(enabled: Boolean) {
        applyLocalEdit { doc, now ->
            UserDataEdits.updateNotify(doc, now) { NotifySettingsEdits.setFristenOn(it, enabled) }
        }
    }

    /** Setzt die Uhrzeit der Fristen am Morgen in `settings.notify.fristen` (Minuten seit Mitternacht). */
    fun setFristenTime(minutes: Int) {
        applyLocalEdit { doc, now ->
            UserDataEdits.updateNotify(doc, now) { NotifySettingsEdits.setFristenTime(it, minutes) }
        }
    }

    /** Schaltet die Ruhezeit in `settings.notify.quiet` ein oder aus. */
    fun setQuietEnabled(enabled: Boolean) {
        applyLocalEdit { doc, now ->
            UserDataEdits.updateNotify(doc, now) { NotifySettingsEdits.setQuietOn(it, enabled) }
        }
    }

    /** Setzt den Beginn der Ruhezeit in `settings.notify.quiet` (Minuten seit Mitternacht). */
    fun setQuietFrom(minutes: Int) {
        applyLocalEdit { doc, now ->
            UserDataEdits.updateNotify(doc, now) { NotifySettingsEdits.setQuietFrom(it, minutes) }
        }
    }

    /** Setzt das Ende der Ruhezeit in `settings.notify.quiet` (Minuten seit Mitternacht). */
    fun setQuietTo(minutes: Int) {
        applyLocalEdit { doc, now ->
            UserDataEdits.updateNotify(doc, now) { NotifySettingsEdits.setQuietTo(it, minutes) }
        }
    }

    /** Schaltet das tägliche Briefing in `settings.notify.briefing` ein oder aus. */
    fun setBriefingEnabled(enabled: Boolean) {
        applyLocalEdit { doc, now ->
            UserDataEdits.updateNotify(doc, now) { NotifySettingsEdits.setBriefingOn(it, enabled) }
        }
    }

    /** Setzt die Uhrzeit des täglichen Briefings in `settings.notify.briefing`. */
    fun setBriefingTime(minutes: Int) {
        applyLocalEdit { doc, now ->
            UserDataEdits.updateNotify(doc, now) { NotifySettingsEdits.setBriefingTime(it, minutes) }
        }
    }

    /** Legt eine feste Erinnerung in `settings.notify.custom` an oder ändert sie. */
    fun saveCustomReminder(reminder: CustomReminder) {
        applyLocalEdit { doc, now ->
            UserDataEdits.updateNotify(doc, now) { NotifySettingsEdits.upsertCustom(it, reminder) }
        }
    }

    /** Schaltet eine feste Erinnerung in `settings.notify.custom` ein oder aus. */
    fun setCustomReminderEnabled(id: String, enabled: Boolean) {
        applyLocalEdit { doc, now ->
            UserDataEdits.updateNotify(doc, now) { NotifySettingsEdits.setCustomOn(it, id, enabled) }
        }
    }

    /** Löscht eine feste Erinnerung aus `settings.notify.custom`. */
    fun deleteCustomReminder(id: String) {
        applyLocalEdit { doc, now ->
            UserDataEdits.updateNotify(doc, now) { NotifySettingsEdits.deleteCustom(it, id) }
        }
    }

    /** Speichert das aktuelle Design als eigene Vorlage (wie „Aktuelles Design speichern“ im Web). */
    fun saveDesignPreset(name: String, colors: JsonObject) {
        applyLocalEdit { doc, now -> UserDataEdits.saveDesignPreset(doc, name, colors, now) }
    }

    /** Löscht eine eigene Design-Vorlage (wie im Web). */
    fun deleteDesignPreset(presetId: String) {
        applyLocalEdit { doc, now -> UserDataEdits.deleteDesignPreset(doc, presetId, now) }
    }

    /** Spielt gewählte Teile eines Backups ein; danach wird wie gewohnt mit der Cloud abgeglichen. */
    fun importBackup(parts: BackupParts, chosen: Set<String>) {
        applyLocalEdit { doc, now -> BackupJson.applyToDoc(doc, parts, chosen, now) }
    }

    /** Bereitet das Tagesbriefing sofort für den nächsten Versand vor („Jetzt vorbereiten“). */
    fun prepareBriefing() {
        scheduleRemindersFromState()
        Toast.makeText(app, R.string.notify_briefing_prepared, Toast.LENGTH_SHORT).show()
    }

    /** Plant eine Test-Erinnerung in etwa einer Minute. */
    fun scheduleTestReminder() {
        val app = getApplication<Application>()
        reminderScheduler.scheduleTestReminder(
            title = app.getString(R.string.reminder_test_title),
            text = app.getString(R.string.reminder_test_text),
        )
    }

    private fun updateReminderSettings(settings: ReminderSettings) {
        val normalized = settings.normalized()
        _reminderSettings.value = normalized
        reminderPreferences.saveSettings(normalized)
        scheduleRemindersFromState()
    }

    private fun scheduleRemindersFromState() {
        val state = _uiState.value
        val doc = state.data.doc
        if (state.session == null || doc == null) {
            reminderScheduler.cancelAll()
        } else {
            reminderScheduler.reschedule(doc, _reminderSettings.value)
        }
    }

    /** Manuelle Update-Suche aus den Einstellungen. */
    fun checkForUpdates() {
        val phase = _updateState.value.phase
        if (phase is UpdatePhase.Checking || phase is UpdatePhase.Downloading) return
        viewModelScope.launch {
            checkForUpdatesInternal()
        }
    }

    /** Lädt die angebotene APK herunter, prüft die SHA-256-Summe und öffnet danach die Installation. */
    fun downloadUpdate() {
        val info = when (val phase = _updateState.value.phase) {
            is UpdatePhase.Available -> phase.info
            is UpdatePhase.Failed -> phase.info
            else -> null
        } ?: return
        if (_updateState.value.phase is UpdatePhase.Downloading) return
        viewModelScope.launch {
            _updateState.update { current ->
                if (current.phase is UpdatePhase.Available || current.phase is UpdatePhase.Failed) {
                    current.copy(phase = UpdatePhase.Downloading(info, 0f))
                } else {
                    current
                }
            }
            val error = updateRepository.downloadAndVerify(info, updateFile()) { progress ->
                _updateState.update { current ->
                    val downloading = current.phase as? UpdatePhase.Downloading
                    if (downloading != null && downloading.info == info) {
                        current.copy(phase = UpdatePhase.Downloading(info, progress))
                    } else {
                        current
                    }
                }
            }
            if (error != null) {
                _updateState.update { current ->
                    val downloading = current.phase as? UpdatePhase.Downloading
                    if (downloading != null && downloading.info == info) {
                        current.copy(phase = UpdatePhase.Failed(error, info))
                    } else {
                        current
                    }
                }
                return@launch
            }
            openInstaller(info, alreadyVerified = true)
        }
    }

    /** Öffnet die Installation einer bereits geprüften APK erneut (z. B. nach Erteilung der Erlaubnis). */
    fun installUpdate() {
        val info = when (val phase = _updateState.value.phase) {
            is UpdatePhase.ReadyToInstall -> phase.info
            is UpdatePhase.PermissionRequired -> phase.info
            else -> null
        } ?: return
        openInstaller(info, alreadyVerified = false)
    }

    /** Öffnet die Android-Einstellungen für „Unbekannte Apps installieren“. */
    fun openInstallPermissionSettings() {
        updateInstaller.openUnknownSourcesSettings()
    }

    private suspend fun checkForUpdatesInternal() {
        _updateState.update { it.copy(phase = UpdatePhase.Checking) }
        val result = updateRepository.fetchLatest()
        updatePreferences.markChecked(System.currentTimeMillis())
        val phase = when (result) {
            is UpdateFetchResult.Found -> {
                if (UpdateLogic.isUpdateAvailable(BuildConfig.VERSION_CODE, result.info)) {
                    UpdatePhase.Available(result.info)
                } else {
                    UpdatePhase.UpToDate(result.info)
                }
            }
            is UpdateFetchResult.Failed -> UpdatePhase.Failed(result.error)
        }
        _updateState.update { it.copy(phase = phase) }
    }

    private fun openInstaller(info: UpdateInfo, alreadyVerified: Boolean) {
        viewModelScope.launch {
            val file = updateFile()
            if (!alreadyVerified) {
                val verified = withContext(Dispatchers.IO) {
                    file.isFile && runCatching {
                        file.inputStream().use { UpdateLogic.sha256Hex(it) }
                    }.getOrNull()?.let { UpdateLogic.checksumMatches(info.sha256, it) } == true
                }
                if (!verified) {
                    val existed = file.exists()
                    withContext(Dispatchers.IO) { file.delete() }
                    _updateState.update {
                        it.copy(
                            phase = if (existed) {
                                UpdatePhase.Failed(UpdateError.CHECKSUM_MISMATCH, info)
                            } else {
                                UpdatePhase.Available(info)
                            },
                        )
                    }
                    return@launch
                }
            }
            if (!updateInstaller.canInstallPackages()) {
                _updateState.update { it.copy(phase = UpdatePhase.PermissionRequired(info)) }
                return@launch
            }
            if (updateInstaller.install(file)) {
                _updateState.update { it.copy(phase = UpdatePhase.ReadyToInstall(info)) }
            } else {
                _updateState.update { it.copy(phase = UpdatePhase.Failed(UpdateError.INSTALL_FAILED, info)) }
            }
        }
    }

    private fun updateFile() = java.io.File(
        java.io.File(getApplication<Application>().cacheDir, "updates"),
        "studienplaner-update.apk",
    )

    /** Lädt den KI-Chat-Verlauf (letzte Nachrichten) vom Server; wie in der Web-App. */
    fun loadChat() {
        val session = _uiState.value.session
        if (session == null) {
            _chatState.update { it.copy(isLoading = false, isLoadingOlder = false, error = AiChatError.NOT_SIGNED_IN) }
            return
        }
        val state = _chatState.value
        if (state.isLoading || state.isLoadingOlder || state.isSending || state.isClearing || state.isApplyingProposal) return
        viewModelScope.launch {
            loadChatInternal(session)
        }
    }

    /** Lädt ältere Nachrichten seitenweise nach (15er-Seiten wie in der Web-App). */
    fun loadOlderChat() {
        val session = _uiState.value.session
        if (session == null) {
            _chatState.update { it.copy(error = AiChatError.NOT_SIGNED_IN) }
            return
        }
        val state = _chatState.value
        if (state.isLoading || state.isLoadingOlder || state.isSending || state.isClearing || state.isApplyingProposal || !state.hasMore) return
        val oldest = state.messages.firstOrNull() ?: return
        if (oldest.erstellt.isBlank()) {
            _chatState.update { it.copy(hasMore = false) }
            return
        }
        _chatState.update { it.copy(isLoadingOlder = true, error = null) }
        viewModelScope.launch {
            try {
                val result = authRepository.runAuthorized(session) { active ->
                    kiChatApi.fetchOlder(active.accessToken, active.userId, oldest.erstellt)
                }
                updateSessionIfSame(session, result.session)
                if (_uiState.value.session?.userId != session.userId) return@launch
                _chatState.update { current ->
                    val known = current.messages.map { it.id }.toSet()
                    val added = result.value.filter { it.id !in known }
                    current.copy(
                        messages = added + current.messages,
                        isLoadingOlder = false,
                        hasMore = added.isNotEmpty() && result.value.size >= KI_CHAT_PAGE_SIZE,
                    )
                }
            } catch (e: AuthException) {
                finishChatError(
                    session = session,
                    error = mapChatAuthFailure(e.failure, forSend = false),
                    resetOlder = true,
                )
            } catch (_: Exception) {
                finishChatError(session = session, error = AiChatError.LOAD_FAILED, resetOlder = true)
            }
        }
    }

    /**
     * Sendet eine Nachricht an die Funktion `ki-chat`. Der Server speichert beide Zeilen in `ki_chat`;
     * danach wird der Verlauf neu geladen, damit der Stand mit der Web-App übereinstimmt.
     */
    fun sendChatMessage(rawText: String) {
        val text = rawText.trim().take(KI_CHAT_MAX_TEXT_LENGTH)
        if (text.isEmpty()) {
            _chatState.update { it.copy(error = AiChatError.EMPTY) }
            return
        }
        val session = _uiState.value.session
        if (session == null) {
            _chatState.update { it.copy(error = AiChatError.NOT_SIGNED_IN) }
            return
        }
        val state = _chatState.value
        if (state.isSending || state.isClearing || state.isApplyingProposal) return
        _chatState.update {
            it.copy(
                isSending = true,
                pendingText = text,
                error = null,
                failedText = null,
            )
        }
        viewModelScope.launch {
            try {
                val result = authRepository.runAuthorized(session) { active ->
                    kiChatApi.sendMessage(active.accessToken, text)
                }
                updateSessionIfSame(session, result.session)
                if (_uiState.value.session?.userId != session.userId) return@launch
                loadChatInternal(result.session, afterSend = true)
            } catch (e: KiChatException) {
                finishChatError(
                    session = session,
                    error = mapKiChatFailure(e.failure),
                    resetSending = true,
                    failedText = text,
                )
            } catch (e: AuthException) {
                finishChatError(
                    session = session,
                    error = mapChatAuthFailure(e.failure, forSend = true),
                    resetSending = true,
                    failedText = text,
                )
            } catch (_: Exception) {
                finishChatError(
                    session = session,
                    error = AiChatError.UNAVAILABLE,
                    resetSending = true,
                    failedText = text,
                )
            }
        }
    }

    /** Löscht den ganzen Chatverlauf des angemeldeten Kontos (wie in der Web-App, nur eigene Zeilen). */
    fun clearChat() {
        val session = _uiState.value.session
        if (session == null) {
            _chatState.update { it.copy(error = AiChatError.NOT_SIGNED_IN) }
            return
        }
        val state = _chatState.value
        if (state.isLoading || state.isLoadingOlder || state.isSending || state.isClearing || state.isApplyingProposal) return
        _chatState.update { it.copy(isClearing = true, error = null) }
        viewModelScope.launch {
            try {
                val result = authRepository.runAuthorized(session) { active ->
                    kiChatApi.clearHistory(active.accessToken, active.userId)
                }
                updateSessionIfSame(session, result.session)
                if (_uiState.value.session?.userId != session.userId) return@launch
                _chatState.value = AiChatUiState()
            } catch (e: AuthException) {
                val error = when (e.failure) {
                    AuthFailure.NO_NETWORK -> AiChatError.NO_NETWORK
                    AuthFailure.SESSION_EXPIRED -> AiChatError.SESSION_EXPIRED
                    else -> AiChatError.CLEAR_FAILED
                }
                finishChatError(session = session, error = error, resetClearing = true)
            } catch (_: Exception) {
                finishChatError(session = session, error = AiChatError.CLEAR_FAILED, resetClearing = true)
            }
        }
    }

    /**
     * Übernimmt einen Vorschlag nach Bestätigung wie `kiChatAnlegen` der Web-App:
     * 1. `ki_chat.vorschlag` mit `erledigt: true` und Ziel-Feldern speichern,
     * 2. lokal in den Gerätestand schreiben (Aufgabe, Termin, Notiz, Erinnerung),
     * 3. bei lokalem Fehler die Markierung zurücknehmen, sonst Verlauf/Upload und Chat neu laden.
     */
    fun applyChatProposal(messageId: String) {
        val session = _uiState.value.session
        if (session == null) {
            _chatState.update { it.copy(error = AiChatError.NOT_SIGNED_IN) }
            return
        }
        val chat = _chatState.value
        if (chat.isApplyingProposal) return
        val message = chat.messages.firstOrNull { it.id == messageId } ?: return
        val v = message.vorschlag as? JsonObject ?: return
        if ((v["erledigt"] as? JsonPrimitive)?.booleanOrNull == true) return
        val doc = _uiState.value.data.doc ?: return
        val problem = KiProposalLogic.problem(v, doc)
        if (problem.isNotEmpty()) {
            Toast.makeText(app, problem, Toast.LENGTH_LONG).show()
            return
        }
        _chatState.update { it.copy(isApplyingProposal = true, error = null) }
        viewModelScope.launch {
            var marked = false
            var activeSession = session
            try {
                val now = System.currentTimeMillis()
                val today = EventEditLogic.todayIso(now)
                val todoId = KiProposalLogic.newId("todo")
                val ziel = KiProposalLogic.zielFields(v, todoId, today)
                val markedProposal = KiProposalLogic.markedDone(v, ziel)
                val markResult = authRepository.runAuthorized(session) { active ->
                    kiChatApi.updateVorschlag(active.accessToken, active.userId, messageId, markedProposal)
                }
                activeSession = markResult.session
                updateSessionIfSame(session, activeSession)
                if (_uiState.value.session?.userId != session.userId) return@launch
                marked = true

                var beforeSnap: String? = null
                var applyProblem: String? = null
                val saved = userDataRepository.saveLocalEdit(
                    session.userId,
                    fallbackDoc = _uiState.value.data.doc,
                ) { current, editNow ->
                    if (beforeSnap == null) beforeSnap = HistoryLogic.snapshot(current)
                    val applied = KiProposalLogic.apply(
                        data = current,
                        v = v,
                        nowMillis = editNow,
                        todayIso = EventEditLogic.todayIso(editNow),
                        todoId = todoId,
                    )
                    if (!applied.ok) {
                        applyProblem = applied.problem
                        current
                    } else {
                        applied.data
                    }
                }
                if (saved == null) {
                    runCatching {
                        authRepository.runAuthorized(activeSession) { active ->
                            kiChatApi.updateVorschlag(active.accessToken, active.userId, messageId, v)
                        }
                    }
                    marked = false
                    Toast.makeText(
                        app,
                        applyProblem ?: "Konnte nicht gespeichert werden – bitte nochmal versuchen",
                        Toast.LENGTH_SHORT,
                    ).show()
                    if (_uiState.value.session?.userId == session.userId) {
                        loadChatInternal(activeSession, afterSend = true)
                    }
                    return@launch
                }
                recordHistory(beforeSnap, saved)
                if (!showLocalChange(session, saved)) return@launch
                loadData(session, force = false)
                val typ = (v["typ"] as? JsonPrimitive)?.contentOrNull.orEmpty()
                Toast.makeText(
                    app,
                    if (typ == "erledigt" || typ == "verschieben") "✓ Geändert" else "✓ Angelegt",
                    Toast.LENGTH_SHORT,
                ).show()
                loadChatInternal(activeSession, afterSend = true)
            } catch (e: AuthException) {
                if (marked) revertProposalMark(activeSession, messageId, v)
                if (e.failure == AuthFailure.SESSION_EXPIRED) {
                    finishChatError(session = session, error = AiChatError.SESSION_EXPIRED, resetProposal = true)
                } else {
                    Toast.makeText(app, "Konnte nicht gespeichert werden – bitte nochmal versuchen", Toast.LENGTH_SHORT).show()
                }
            } catch (_: Exception) {
                if (marked) revertProposalMark(activeSession, messageId, v)
                Toast.makeText(app, "Konnte nicht gespeichert werden – bitte nochmal versuchen", Toast.LENGTH_SHORT).show()
            } finally {
                _chatState.update { state ->
                    if (state.isApplyingProposal) state.copy(isApplyingProposal = false) else state
                }
            }
        }
    }

    /** Speichert einen bearbeiteten Vorschlag (`kichatedit` der Web-App) und lädt den Chat neu. */
    fun updateChatProposal(messageId: String, edit: KiProposalLogic.ProposalEdit) {
        val session = _uiState.value.session
        if (session == null) {
            _chatState.update { it.copy(error = AiChatError.NOT_SIGNED_IN) }
            return
        }
        val chat = _chatState.value
        if (chat.isApplyingProposal) return
        val message = chat.messages.firstOrNull { it.id == messageId } ?: return
        val v = message.vorschlag as? JsonObject ?: return
        if (!KiProposalLogic.isEditable(v)) return
        if (edit.titel.trim().isEmpty()) return
        val neu = KiProposalLogic.edited(v, edit)
        _chatState.update { it.copy(isApplyingProposal = true, error = null) }
        viewModelScope.launch {
            try {
                val result = authRepository.runAuthorized(session) { active ->
                    kiChatApi.updateVorschlag(active.accessToken, active.userId, messageId, neu)
                }
                updateSessionIfSame(session, result.session)
                if (_uiState.value.session?.userId != session.userId) return@launch
                loadChatInternal(result.session, afterSend = false)
            } catch (e: AuthException) {
                if (e.failure == AuthFailure.SESSION_EXPIRED) {
                    finishChatError(session = session, error = AiChatError.SESSION_EXPIRED, resetProposal = true)
                } else {
                    Toast.makeText(app, "Konnte nicht gespeichert werden – bitte nochmal versuchen", Toast.LENGTH_SHORT).show()
                }
            } catch (_: Exception) {
                Toast.makeText(app, "Konnte nicht gespeichert werden – bitte nochmal versuchen", Toast.LENGTH_SHORT).show()
            } finally {
                _chatState.update { state ->
                    if (state.isApplyingProposal) state.copy(isApplyingProposal = false) else state
                }
            }
        }
    }

    private suspend fun revertProposalMark(session: AuthSession, messageId: String, original: JsonObject) {
        runCatching {
            authRepository.runAuthorized(session) { active ->
                kiChatApi.updateVorschlag(active.accessToken, active.userId, messageId, original)
            }
        }
        if (_uiState.value.session?.userId == session.userId) {
            runCatching { loadChatInternal(session, afterSend = true) }
        }
    }

    /** Nach einer fehlgeschlagenen Sendung wurde der Text wieder ins Eingabefeld gesetzt. */
    fun consumeFailedChatText() {
        _chatState.update { state ->
            if (state.failedText == null) state else state.copy(failedText = null)
        }
    }

    /** Lädt die aktuelle Mensa-Woche (Montag bis Freitag) über die Supabase-Funktion `mensa`. */
    fun loadMensa() {
        loadMensaWeek(0)
    }

    /** Blättert eine Woche zurück. */
    fun previousMensaWeek() {
        loadMensaWeek(_mensaState.value.weekOffset - 1)
    }

    /** Blättert eine Woche vor. */
    fun nextMensaWeek() {
        loadMensaWeek(_mensaState.value.weekOffset + 1)
    }

    /** Lädt die angezeigte Woche erneut; bei Fehler und vorhandenem Cache bleibt der Cache sichtbar. */
    fun retryMensa() {
        loadMensaWeek(_mensaState.value.weekOffset)
    }

    private fun resetMensa() {
        mensaLoadToken += 1
        mensaJob?.cancel()
        mensaJob = null
        _mensaState.value = MensaUiState()
    }

    private fun loadMensaWeek(offset: Int) {
        val token = ++mensaLoadToken
        mensaJob?.cancel()
        val now = System.currentTimeMillis()
        val timeZone = TimeZone.getDefault()
        mensaJob = viewModelScope.launch {
            val infos = MensaLogic.weekDays(now, offset, timeZone)
            val weekStart = infos.firstOrNull()?.iso.orEmpty()
            val rangeLabel = MensaLogic.rangeLabel(infos)
            val cached = withContext(Dispatchers.IO) {
                runCatching { mensaCache.loadWeek(weekStart) }.getOrNull()
            }
            if (token != mensaLoadToken) return@launch
            val cachedDays = cached?.days?.filter { day -> infos.any { it.iso == day.date } }.orEmpty()
            val hasCache = cachedDays.isNotEmpty()
            _mensaState.value = MensaUiState(
                weekOffset = offset,
                weekStart = weekStart,
                rangeLabel = rangeLabel,
                days = MensaLogic.buildDayItems(infos, cachedDays),
                isLoading = true,
                loadedOnce = hasCache,
                fromCache = hasCache,
                error = null,
            )
            val results = coroutineScope {
                infos.map { info ->
                    async {
                        runCatching { mensaApi.fetchDay(info.iso) }
                    }
                }.awaitAll()
            }
            if (token != mensaLoadToken) return@launch
            val failure = results.firstNotNullOfOrNull { it.exceptionOrNull() }
            if (failure == null) {
                val freshDays = results.mapNotNull { it.getOrNull() }
                withContext(Dispatchers.IO) {
                    runCatching {
                        mensaCache.saveWeek(
                            MensaCachedWeek(
                                weekStart = weekStart,
                                days = freshDays,
                                savedAt = System.currentTimeMillis(),
                            ),
                        )
                    }
                }
                if (token != mensaLoadToken) return@launch
                _mensaState.value = MensaUiState(
                    weekOffset = offset,
                    weekStart = weekStart,
                    rangeLabel = rangeLabel,
                    days = MensaLogic.buildDayItems(infos, freshDays),
                    isLoading = false,
                    loadedOnce = true,
                    fromCache = false,
                    error = null,
                )
            } else {
                _mensaState.value = MensaUiState(
                    weekOffset = offset,
                    weekStart = weekStart,
                    rangeLabel = rangeLabel,
                    days = MensaLogic.buildDayItems(infos, cachedDays),
                    isLoading = false,
                    loadedOnce = true,
                    fromCache = hasCache,
                    error = MensaLogic.errorFor(failure),
                )
            }
        }
    }

    private suspend fun loadChatInternal(session: AuthSession, afterSend: Boolean = false) {
        if (_uiState.value.session?.userId != session.userId) return
        _chatState.update { it.copy(isLoading = true, error = null) }
        try {
            val result = authRepository.runAuthorized(session) { active ->
                kiChatApi.fetchLatest(active.accessToken, active.userId)
            }
            updateSessionIfSame(session, result.session)
            if (_uiState.value.session?.userId != session.userId) return
            _chatState.update { current ->
                val latest = result.value
                val known = latest.map { it.id }.toSet()
                val currentIds = current.messages.map { it.id }.toSet()
                val overlap = latest.any { it.id in currentIds }
                val older = if (current.loadedOnce && overlap) {
                    current.messages.filter { it.id !in known }
                } else {
                    emptyList()
                }
                val hasMore = if (!current.loadedOnce || !overlap) {
                    latest.size >= KI_CHAT_PAGE_SIZE
                } else {
                    current.hasMore
                }
                current.copy(
                    messages = older + latest,
                    isLoading = false,
                    hasMore = hasMore,
                    loadedOnce = true,
                    error = null,
                    isSending = if (afterSend) false else current.isSending,
                    pendingText = if (afterSend) null else current.pendingText,
                )
            }
        } catch (e: AuthException) {
            finishChatError(
                session = session,
                error = mapChatAuthFailure(e.failure, forSend = false),
                resetLoading = true,
                resetSending = afterSend,
            )
        } catch (_: Exception) {
            finishChatError(
                session = session,
                error = AiChatError.LOAD_FAILED,
                resetLoading = true,
                resetSending = afterSend,
            )
        }
    }

    private fun updateSessionIfSame(previous: AuthSession, refreshed: AuthSession) {
        if (_uiState.value.session?.userId != previous.userId) return
        _uiState.update { state ->
            if (state.session?.userId == previous.userId) state.copy(session = refreshed) else state
        }
    }

    private fun finishChatError(
        session: AuthSession,
        error: AiChatError,
        resetLoading: Boolean = false,
        resetOlder: Boolean = false,
        resetSending: Boolean = false,
        resetClearing: Boolean = false,
        resetProposal: Boolean = false,
        failedText: String? = null,
    ) {
        if (error == AiChatError.SESSION_EXPIRED) {
            if (_uiState.value.session?.userId != session.userId) return
            _chatState.value = AiChatUiState()
            _keyState.value = KeyUiState(status = KeyStatus.SignInRequired, loaded = true)
            _devicesState.value = DevicesUiState()
            resetHistory()
            resetMensa()
            _uiState.update {
                it.copy(
                    session = null,
                    authMessage = AuthFailure.SESSION_EXPIRED,
                    data = DataUiState(),
                )
            }
            reminderScheduler.cancelAll()
            return
        }
        if (_uiState.value.session?.userId != session.userId) return
        _chatState.update { current ->
            current.copy(
                isLoading = if (resetLoading) false else current.isLoading,
                isLoadingOlder = if (resetOlder) false else current.isLoadingOlder,
                isSending = if (resetSending) false else current.isSending,
                pendingText = if (resetSending) null else current.pendingText,
                isClearing = if (resetClearing) false else current.isClearing,
                isApplyingProposal = if (resetProposal) false else current.isApplyingProposal,
                error = error,
                failedText = failedText ?: current.failedText,
            )
        }
    }

    private fun mapChatAuthFailure(failure: AuthFailure, forSend: Boolean): AiChatError = when (failure) {
        AuthFailure.NO_NETWORK -> AiChatError.NO_NETWORK
        AuthFailure.SESSION_EXPIRED -> AiChatError.SESSION_EXPIRED
        else -> if (forSend) AiChatError.UNAVAILABLE else AiChatError.LOAD_FAILED
    }

    private fun mapKiChatFailure(failure: KiChatFailure): AiChatError = when (failure) {
        KiChatFailure.NO_KEY -> AiChatError.NO_KEY
        KiChatFailure.EMPTY -> AiChatError.EMPTY
        KiChatFailure.UNAVAILABLE -> AiChatError.UNAVAILABLE
        KiChatFailure.NOT_SIGNED_IN -> AiChatError.NOT_SIGNED_IN
        KiChatFailure.INVALID_RESPONSE -> AiChatError.INVALID_RESPONSE
    }

    private fun applyLocalEdit(transform: (UserData, Long) -> UserData) {
        val session = _uiState.value.session ?: return
        val current = _uiState.value.data.doc ?: return
        runLocalEdit(session, current, transform = transform)
    }

    /** Wie `commit` der Web-App: Änderung speichern, Verlauf fortschreiben und hochladen. */
    private fun runLocalEdit(
        session: AuthSession,
        current: UserData,
        record: Boolean = true,
        standReason: String = "Änderung",
        forceStand: Boolean = false,
        transform: (UserData, Long) -> UserData,
    ) {
        viewModelScope.launch {
            var beforeSnap: String? = null
            val saved = userDataRepository.saveLocalEdit(session.userId, fallbackDoc = current) { doc, now ->
                if (beforeSnap == null) beforeSnap = HistoryLogic.snapshot(doc)
                transform(doc, now)
            } ?: return@launch
            if (record) recordHistory(beforeSnap, saved)
            localStandStore.saveDoc(saved, standReason, force = forceStand)
            updateLocalStands()
            if (!showLocalChange(session, saved)) return@launch
            loadData(session, force = false)
        }
    }

    private fun recordHistory(beforeSnap: String?, saved: UserData) {
        if (beforeSnap == null) return
        val after = HistoryLogic.snapshot(saved)
        if (after == beforeSnap) return
        val label = HistoryLogic.diffLabel(beforeSnap, after)
        histStack.addLast(HistEntry(beforeSnap, label, activeTab, System.currentTimeMillis()))
        if (histStack.size > HistoryLogic.HISTORY_MAX) histStack.removeFirst()
        futStack.clear()
        publishHistory()
    }

    private fun publishHistory(message: String? = null, tab: String? = null, targetTab: String? = null) {
        historyEventId += 1
        _historyState.value = HistoryUiState(
            canUndo = histStack.isNotEmpty() || layStack.isNotEmpty(),
            canRedo = futStack.isNotEmpty(),
            messageLabel = message,
            messageTab = tab,
            targetTab = targetTab,
            eventId = historyEventId,
        )
    }

    private fun resetHistory() {
        histStack.clear()
        futStack.clear()
        layStack.clear()
        _historyState.value = HistoryUiState()
    }

    private fun showLocalChange(session: AuthSession, saved: UserData): Boolean {
        if (_uiState.value.session?.userId != session.userId) return false
        _uiState.update { state ->
            if (state.session?.userId != session.userId) {
                state
            } else {
                state.copy(
                    data = state.data.copy(
                        doc = saved,
                        pendingUpload = true,
                        uploadFailed = false,
                    ),
                )
            }
        }
        scheduleRemindersFromState()
        return true
    }

    private suspend fun loadData(session: AuthSession, force: Boolean) {
        if (_uiState.value.data.isLoading) return
        if (_uiState.value.session?.userId != session.userId) return
        _uiState.update { it.copy(data = it.data.copy(isLoading = true)) }
        try {
            val result = if (force) {
                userDataRepository.reloadFromServer(session)
            } else {
                userDataRepository.sync(session)
            }
            _uiState.update { current ->
                if (current.session?.userId != session.userId) {
                    current
                } else {
                    current.copy(
                        session = result.session,
                        data = DataUiState(
                            doc = result.doc,
                            isLoading = false,
                            error = null,
                            remoteUpdatedAt = result.remoteUpdatedAt,
                            pendingUpload = result.pendingUpload,
                            uploadFailed = false,
                            conflicts = result.conflicts.size,
                            lastSyncAtMillis = System.currentTimeMillis(),
                        ),
                    )
                }
            }
            scheduleRemindersFromState()
        } catch (e: AuthException) {
            handleDataError(session, e.failure)
        } catch (_: Exception) {
            handleDataError(session, AuthFailure.UNKNOWN)
        }
    }

    private fun handleDataError(session: AuthSession, failure: AuthFailure) {
        if (_uiState.value.session?.userId != session.userId) return
        if (failure == AuthFailure.SESSION_EXPIRED) {
            _chatState.value = AiChatUiState()
            _keyState.value = KeyUiState(status = KeyStatus.SignInRequired, loaded = true)
            _devicesState.value = DevicesUiState()
            resetHistory()
            resetMensa()
            _uiState.update {
                it.copy(
                    session = null,
                    authMessage = AuthFailure.SESSION_EXPIRED,
                    data = DataUiState(),
                )
            }
            reminderScheduler.cancelAll()
        } else {
            _uiState.update { state ->
                val pending = state.data.pendingUpload
                state.copy(
                    data = state.data.copy(
                        isLoading = false,
                        error = failure,
                        uploadFailed = pending,
                    ),
                )
            }
        }
    }

    private fun cachedState(userId: String): DataUiState {
        val local = userDataRepository.loadCached(userId) ?: return DataUiState()
        return DataUiState(
            doc = local.doc,
            isLoading = false,
            error = null,
            remoteUpdatedAt = local.remoteStamp,
            pendingUpload = local.pendingUpload,
            uploadFailed = local.pendingUpload,
            conflicts = 0,
            lastSyncAtMillis = local.lastSyncAtMillis,
        )
    }
}
