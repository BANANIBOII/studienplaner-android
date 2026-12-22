package de.bananiboii.studienplaner.ui

import de.bananiboii.studienplaner.data.AccountDevice

/** Status des Gemini-Keys in der Tabelle `user_secrets` (der Key selbst wird nie gelesen). */
sealed interface KeyStatus {
    data object Loading : KeyStatus
    data object SignInRequired : KeyStatus
    data object None : KeyStatus
    data class Saved(val updatedAt: String?) : KeyStatus
    data object Error : KeyStatus
}

data class KeyUiState(
    val userId: String? = null,
    val status: KeyStatus = KeyStatus.Loading,
    val loaded: Boolean = false,
    val busy: Boolean = false,
)

/** Geräte-Liste aus der Edge Function `geraete`; `devices == null` heißt noch nicht geladen. */
data class DevicesUiState(
    val userId: String? = null,
    val devices: List<AccountDevice>? = null,
    val loading: Boolean = false,
    val error: String? = null,
)
