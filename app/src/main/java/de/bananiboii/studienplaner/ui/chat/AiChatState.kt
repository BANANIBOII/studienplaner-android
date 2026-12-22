package de.bananiboii.studienplaner.ui.chat

import androidx.annotation.StringRes
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.KiChatMessage

enum class AiChatError {
    NOT_SIGNED_IN,
    NO_KEY,
    EMPTY,
    UNAVAILABLE,
    NO_NETWORK,
    SESSION_EXPIRED,
    INVALID_RESPONSE,
    LOAD_FAILED,
    CLEAR_FAILED,
}

@StringRes
fun AiChatError.messageRes(): Int = when (this) {
    AiChatError.NOT_SIGNED_IN -> R.string.chat_error_not_signed_in
    AiChatError.NO_KEY -> R.string.chat_error_no_key
    AiChatError.EMPTY -> R.string.chat_error_empty
    AiChatError.UNAVAILABLE -> R.string.chat_error_unavailable
    AiChatError.NO_NETWORK -> R.string.error_no_network
    AiChatError.SESSION_EXPIRED -> R.string.error_session_expired
    AiChatError.INVALID_RESPONSE -> R.string.chat_error_invalid_response
    AiChatError.LOAD_FAILED -> R.string.chat_error_load_failed
    AiChatError.CLEAR_FAILED -> R.string.chat_error_clear_failed
}

data class AiChatUiState(
    val messages: List<KiChatMessage> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingOlder: Boolean = false,
    val hasMore: Boolean = false,
    val loadedOnce: Boolean = false,
    val isSending: Boolean = false,
    val pendingText: String? = null,
    val isClearing: Boolean = false,
    /** Ein Vorschlag wird gerade gespeichert/übernommen (wie `kiAnlegenBusy` der Web-App). */
    val isApplyingProposal: Boolean = false,
    val error: AiChatError? = null,
    val failedText: String? = null,
)
