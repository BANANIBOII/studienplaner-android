package de.bananiboii.studienplaner.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.bananiboii.studienplaner.data.AuthException
import de.bananiboii.studienplaner.data.AuthFailure
import de.bananiboii.studienplaner.data.AuthRepository
import de.bananiboii.studienplaner.data.AuthSession
import de.bananiboii.studienplaner.data.EncryptedSessionStore
import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.Link
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.SharedPreferencesUserDataStore
import de.bananiboii.studienplaner.data.SupabaseAuthApi
import de.bananiboii.studienplaner.data.SupabaseConfig
import de.bananiboii.studienplaner.data.SupabaseUserDataApi
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.data.UserDataEdits
import de.bananiboii.studienplaner.data.UserDataRepository
import de.bananiboii.studienplaner.ui.events.EventEditLogic
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DataUiState(
    val doc: UserData? = null,
    val isLoading: Boolean = false,
    val error: AuthFailure? = null,
    val remoteUpdatedAt: String? = null,
    val pendingUpload: Boolean = false,
    val uploadFailed: Boolean = false,
)

data class AuthUiState(
    val restored: Boolean = false,
    val session: AuthSession? = null,
    val isSigningIn: Boolean = false,
    val authMessage: AuthFailure? = null,
    val data: DataUiState = DataUiState(),
)

class StudienplanerViewModel(application: Application) : AndroidViewModel(application) {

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

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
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
            if (session != null) {
                loadData(session, force = false)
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
                _uiState.update {
                    it.copy(
                        isSigningIn = false,
                        session = session,
                        authMessage = null,
                        data = cachedState(session.userId),
                    )
                }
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
        val session = _uiState.value.session ?: return
        val current = _uiState.value.data.doc ?: return
        if (current.todos.none { it.id == todoId }) return
        viewModelScope.launch {
            val saved = userDataRepository.saveLocalEdit(session.userId, fallbackDoc = current) { doc, now ->
                UserDataEdits.toggleTodoDone(doc, todoId, now)
            } ?: return@launch
            if (!showLocalChange(session, saved)) return@launch
            loadData(session, force = false)
        }
    }

    /** Legt einen Termin an oder ändert ihn; die Änderung steht sofort lokal und wird dann hochgeladen. */
    fun saveEvent(event: Event) {
        val session = _uiState.value.session ?: return
        val current = _uiState.value.data.doc ?: return
        viewModelScope.launch {
            val saved = userDataRepository.saveLocalEdit(session.userId, fallbackDoc = current) { doc, now ->
                UserDataEdits.upsertEvent(doc, event, now)
            } ?: return@launch
            if (!showLocalChange(session, saved)) return@launch
            loadData(session, force = false)
        }
    }

    /** Legt eine Aufgabe an oder ändert sie; die Änderung steht sofort lokal und wird dann hochgeladen. */
    fun saveTodo(todo: Todo) {
        val session = _uiState.value.session ?: return
        val current = _uiState.value.data.doc ?: return
        viewModelScope.launch {
            val saved = userDataRepository.saveLocalEdit(session.userId, fallbackDoc = current) { doc, now ->
                UserDataEdits.upsertTodo(doc, todo, now)
            } ?: return@launch
            if (!showLocalChange(session, saved)) return@launch
            loadData(session, force = false)
        }
    }

    /** Verschiebt einen Termin in den Papierkorb; sofort lokal, dann Upload mit Merge und `updated_at`. */
    fun deleteEvent(eventId: String) {
        val session = _uiState.value.session ?: return
        val current = _uiState.value.data.doc ?: return
        viewModelScope.launch {
            val saved = userDataRepository.saveLocalEdit(session.userId, fallbackDoc = current) { doc, now ->
                UserDataEdits.deleteEvent(doc, eventId, now)
            } ?: return@launch
            if (!showLocalChange(session, saved)) return@launch
            loadData(session, force = false)
        }
    }

    /** Verschiebt eine Aufgabe in den Papierkorb; sofort lokal, dann Upload mit Merge und `updated_at`. */
    fun deleteTodo(todoId: String) {
        val session = _uiState.value.session ?: return
        val current = _uiState.value.data.doc ?: return
        viewModelScope.launch {
            val saved = userDataRepository.saveLocalEdit(session.userId, fallbackDoc = current) { doc, now ->
                UserDataEdits.deleteTodo(doc, todoId, now)
            } ?: return@launch
            if (!showLocalChange(session, saved)) return@launch
            loadData(session, force = false)
        }
    }

    /** Stellt einen Termin oder eine Aufgabe aus dem Papierkorb wieder her. */
    fun restoreTrash(trashId: String) {
        val session = _uiState.value.session ?: return
        val current = _uiState.value.data.doc ?: return
        viewModelScope.launch {
            val saved = userDataRepository.saveLocalEdit(session.userId, fallbackDoc = current) { doc, now ->
                UserDataEdits.restoreTrash(doc, trashId, now)
            } ?: return@launch
            if (!showLocalChange(session, saved)) return@launch
            loadData(session, force = false)
        }
    }

    /** Entfernt einen Eintrag endgültig aus dem Papierkorb. */
    fun deleteTrashPermanently(trashId: String) {
        val session = _uiState.value.session ?: return
        val current = _uiState.value.data.doc ?: return
        viewModelScope.launch {
            val saved = userDataRepository.saveLocalEdit(session.userId, fallbackDoc = current) { doc, now ->
                UserDataEdits.deleteTrashItem(doc, trashId, now)
            } ?: return@launch
            if (!showLocalChange(session, saved)) return@launch
            loadData(session, force = false)
        }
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

    fun updateModuleNote(moduleName: String, noteId: String, text: String) {
        applyLocalEdit { doc, now -> UserDataEdits.updateModuleNote(doc, moduleName, noteId, text, now) }
    }

    fun saveModuleLink(moduleName: String, link: Link) {
        applyLocalEdit { doc, now -> UserDataEdits.upsertModuleLink(doc, moduleName, link, now) }
    }

    fun deleteModuleLink(moduleName: String, linkId: String) {
        applyLocalEdit { doc, now -> UserDataEdits.deleteModuleLink(doc, moduleName, linkId, now) }
    }

    private fun applyLocalEdit(transform: (UserData, Long) -> UserData) {
        val session = _uiState.value.session ?: return
        val current = _uiState.value.data.doc ?: return
        viewModelScope.launch {
            val saved = userDataRepository.saveLocalEdit(session.userId, fallbackDoc = current, transform = transform)
                ?: return@launch
            if (!showLocalChange(session, saved)) return@launch
            loadData(session, force = false)
        }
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
                        ),
                    )
                }
            }
        } catch (e: AuthException) {
            handleDataError(session, e.failure)
        } catch (_: Exception) {
            handleDataError(session, AuthFailure.UNKNOWN)
        }
    }

    private fun handleDataError(session: AuthSession, failure: AuthFailure) {
        if (_uiState.value.session?.userId != session.userId) return
        if (failure == AuthFailure.SESSION_EXPIRED) {
            _uiState.update {
                it.copy(
                    session = null,
                    authMessage = AuthFailure.SESSION_EXPIRED,
                    data = DataUiState(),
                )
            }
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
        )
    }
}
