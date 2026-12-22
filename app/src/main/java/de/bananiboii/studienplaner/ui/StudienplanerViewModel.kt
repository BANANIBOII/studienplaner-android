package de.bananiboii.studienplaner.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.bananiboii.studienplaner.data.AuthException
import de.bananiboii.studienplaner.data.AuthFailure
import de.bananiboii.studienplaner.data.AuthRepository
import de.bananiboii.studienplaner.data.AuthSession
import de.bananiboii.studienplaner.data.EncryptedSessionStore
import de.bananiboii.studienplaner.data.SupabaseAuthApi
import de.bananiboii.studienplaner.data.SupabaseConfig
import de.bananiboii.studienplaner.data.UserDataLookup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UserDataUiState {
    data object Idle : UserDataUiState
    data object Loading : UserDataUiState
    data class Found(val updatedAt: String?) : UserDataUiState
    data object NotFound : UserDataUiState
    data class Error(val failure: AuthFailure) : UserDataUiState
}

data class AuthUiState(
    val restored: Boolean = false,
    val session: AuthSession? = null,
    val isSigningIn: Boolean = false,
    val authMessage: AuthFailure? = null,
    val dataState: UserDataUiState = UserDataUiState.Idle,
)

class StudienplanerViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AuthRepository(
        api = SupabaseAuthApi(
            baseUrl = SupabaseConfig.URL,
            anonKey = SupabaseConfig.ANON_KEY,
        ),
        sessionStore = EncryptedSessionStore(application),
    )

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val session = try {
                repository.restoreSession()
            } catch (_: Exception) {
                null
            }
            _uiState.update { it.copy(restored = true, session = session) }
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
                val session = repository.signIn(email, password)
                _uiState.update {
                    it.copy(
                        isSigningIn = false,
                        session = session,
                        authMessage = null,
                        dataState = UserDataUiState.Idle,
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
                dataState = UserDataUiState.Idle,
            )
        }
        viewModelScope.launch {
            repository.signOut(session)
        }
    }

    fun readUserData() {
        val session = _uiState.value.session ?: return
        if (_uiState.value.dataState == UserDataUiState.Loading) return
        _uiState.update { it.copy(dataState = UserDataUiState.Loading) }
        viewModelScope.launch {
            try {
                val outcome = repository.readUserData(session)
                val dataState = when (val lookup = outcome.lookup) {
                    is UserDataLookup.Found -> UserDataUiState.Found(lookup.updatedAt)
                    UserDataLookup.NotFound -> UserDataUiState.NotFound
                }
                _uiState.update {
                    it.copy(
                        session = outcome.session,
                        dataState = dataState,
                    )
                }
            } catch (e: AuthException) {
                if (e.failure == AuthFailure.SESSION_EXPIRED) {
                    _uiState.update {
                        it.copy(
                            session = null,
                            authMessage = AuthFailure.SESSION_EXPIRED,
                            dataState = UserDataUiState.Idle,
                        )
                    }
                } else {
                    _uiState.update { it.copy(dataState = UserDataUiState.Error(e.failure)) }
                }
            } catch (_: Exception) {
                _uiState.update { it.copy(dataState = UserDataUiState.Error(AuthFailure.UNKNOWN)) }
            }
        }
    }
}
