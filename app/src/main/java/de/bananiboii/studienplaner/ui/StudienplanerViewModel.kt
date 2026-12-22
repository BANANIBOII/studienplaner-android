package de.bananiboii.studienplaner.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.bananiboii.studienplaner.data.AuthException
import de.bananiboii.studienplaner.data.AuthFailure
import de.bananiboii.studienplaner.data.AuthRepository
import de.bananiboii.studienplaner.data.AuthSession
import de.bananiboii.studienplaner.data.EncryptedSessionStore
import de.bananiboii.studienplaner.data.MergeConflict
import de.bananiboii.studienplaner.data.SharedPreferencesUserDataStore
import de.bananiboii.studienplaner.data.SupabaseAuthApi
import de.bananiboii.studienplaner.data.SupabaseConfig
import de.bananiboii.studienplaner.data.SupabaseUserDataApi
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.data.UserDataRepository
import de.bananiboii.studienplaner.data.UserDataSyncResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface DataTestStatus {
    data object Idle : DataTestStatus
    data object Working : DataTestStatus
    data class Synced(
        val uploaded: Boolean,
        val loadedFromServer: Boolean,
        val remoteUpdatedAt: String?,
    ) : DataTestStatus

    data class LocalChangeSet(val atMillis: Long) : DataTestStatus
    data class Uploaded(val remoteUpdatedAt: String?) : DataTestStatus
    data class Reloaded(
        val remoteUpdatedAt: String?,
        val testTodoFound: Boolean,
        val testTodoDone: Boolean?,
    ) : DataTestStatus

    data class Error(val failure: AuthFailure) : DataTestStatus
}

data class TestTodoUi(
    val id: String,
    val title: String,
    val done: Boolean,
)

data class DataUiState(
    val status: DataTestStatus = DataTestStatus.Idle,
    val busy: Boolean = false,
    val eventCount: Int = 0,
    val moduleCount: Int = 0,
    val todoCount: Int = 0,
    val cardCount: Int = 0,
    val trashCount: Int = 0,
    val updatedAt: Long = 0L,
    val pendingUpload: Boolean = false,
    val remoteUpdatedAt: String? = null,
    val testTodo: TestTodoUi? = null,
    val conflicts: List<MergeConflict> = emptyList(),
    val fromCache: Boolean = false,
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
                    data = session?.let { active -> cachedUi(active.userId) } ?: DataUiState(),
                )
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
                        data = cachedUi(session.userId),
                    )
                }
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

    /** Lädt das Dokument (Server + lokaler Zwischenspeicher), führt zusammen und lädt Ausstehendes hoch. */
    fun loadDocument() {
        runSync(SyncAction.LOAD)
    }

    /** Setzt die Änderung am Test-To-Do nur lokal; sie bleibt als ausstehende Änderung gespeichert. */
    fun setLocalTestTodoChange() {
        val session = _uiState.value.session ?: return
        if (_uiState.value.data.busy) return
        val local = try {
            userDataRepository.setTestTodoChange(session.userId)
        } catch (_: Exception) {
            return
        }
        val status = DataTestStatus.LocalChangeSet(local.doc.updatedAt)
        _uiState.update { current ->
            current.copy(
                data = dataUiFrom(
                    doc = local.doc,
                    pending = local.pendingUpload,
                    remoteStamp = local.remoteStamp,
                    conflicts = current.data.conflicts,
                    status = status,
                    fromCache = true,
                ),
            )
        }
    }

    /** Gleicht ab und lädt die lokale Änderung hoch. */
    fun uploadDocument() {
        runSync(SyncAction.UPLOAD)
    }

    /** Lädt das Dokument neu vom Server (ohne Zeitstempel-Abkürzung). */
    fun reloadDocument() {
        runSync(SyncAction.RELOAD)
    }

    private enum class SyncAction { LOAD, UPLOAD, RELOAD }

    private fun runSync(action: SyncAction) {
        val session = _uiState.value.session ?: return
        if (_uiState.value.data.busy) return
        _uiState.update { it.copy(data = it.data.copy(busy = true, status = DataTestStatus.Working)) }
        viewModelScope.launch {
            try {
                val result = when (action) {
                    SyncAction.RELOAD -> userDataRepository.reloadFromServer(session)
                    SyncAction.LOAD, SyncAction.UPLOAD -> userDataRepository.sync(session)
                }
                val status = when (action) {
                    SyncAction.LOAD -> DataTestStatus.Synced(
                        uploaded = result.uploaded,
                        loadedFromServer = result.loadedFromServer,
                        remoteUpdatedAt = result.remoteUpdatedAt,
                    )
                    SyncAction.UPLOAD -> if (result.uploaded) {
                        DataTestStatus.Uploaded(result.remoteUpdatedAt)
                    } else {
                        DataTestStatus.Synced(
                            uploaded = false,
                            loadedFromServer = result.loadedFromServer,
                            remoteUpdatedAt = result.remoteUpdatedAt,
                        )
                    }
                    SyncAction.RELOAD -> {
                        val testTodo = result.doc.testTodo()
                        DataTestStatus.Reloaded(
                            remoteUpdatedAt = result.remoteUpdatedAt,
                            testTodoFound = testTodo != null,
                            testTodoDone = testTodo?.done,
                        )
                    }
                }
                _uiState.update { current ->
                    current.copy(
                        session = result.session,
                        data = resultUi(result, status),
                    )
                }
            } catch (e: AuthException) {
                handleDataError(e)
            } catch (_: Exception) {
                handleDataError(AuthException(AuthFailure.UNKNOWN))
            }
        }
    }

    private fun handleDataError(e: AuthException) {
        if (e.failure == AuthFailure.SESSION_EXPIRED) {
            _uiState.update {
                it.copy(
                    session = null,
                    authMessage = AuthFailure.SESSION_EXPIRED,
                    data = DataUiState(),
                )
            }
        } else {
            _uiState.update { current ->
                current.copy(
                    data = current.data.copy(busy = false, status = DataTestStatus.Error(e.failure)),
                )
            }
        }
    }

    private fun cachedUi(userId: String): DataUiState {
        val local = userDataRepository.loadCached(userId) ?: return DataUiState()
        return dataUiFrom(
            doc = local.doc,
            pending = local.pendingUpload,
            remoteStamp = local.remoteStamp,
            conflicts = emptyList(),
            status = DataTestStatus.Idle,
            fromCache = true,
        )
    }

    private fun resultUi(result: UserDataSyncResult, status: DataTestStatus): DataUiState = dataUiFrom(
        doc = result.doc,
        pending = result.pendingUpload,
        remoteStamp = result.remoteUpdatedAt,
        conflicts = result.conflicts,
        status = status,
        fromCache = !result.loadedFromServer,
    )

    private fun dataUiFrom(
        doc: UserData,
        pending: Boolean,
        remoteStamp: String?,
        conflicts: List<MergeConflict>,
        status: DataTestStatus,
        fromCache: Boolean,
    ): DataUiState {
        val testTodo = doc.testTodo()
        return DataUiState(
            status = status,
            busy = false,
            eventCount = doc.events.size,
            moduleCount = doc.modules.size,
            todoCount = doc.todos.size,
            cardCount = doc.cards.size,
            trashCount = doc.trash.size,
            updatedAt = doc.updatedAt,
            pendingUpload = pending,
            remoteUpdatedAt = remoteStamp,
            testTodo = testTodo?.let { TestTodoUi(it.id, it.title, it.done) },
            conflicts = conflicts,
            fromCache = fromCache,
        )
    }
}
