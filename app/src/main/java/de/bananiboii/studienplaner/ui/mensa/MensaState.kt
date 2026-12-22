package de.bananiboii.studienplaner.ui.mensa

import androidx.annotation.StringRes
import de.bananiboii.studienplaner.R

enum class MensaError {
    NO_NETWORK,
    UNAVAILABLE,
    INVALID_RESPONSE,
}

@StringRes
fun MensaError.messageRes(): Int = when (this) {
    MensaError.NO_NETWORK -> R.string.mensa_error_no_network
    MensaError.UNAVAILABLE -> R.string.mensa_error_unavailable
    MensaError.INVALID_RESPONSE -> R.string.mensa_error_invalid_response
}

@StringRes
fun MensaError.staleMessageRes(): Int = when (this) {
    MensaError.NO_NETWORK -> R.string.mensa_offline_cached
    MensaError.UNAVAILABLE, MensaError.INVALID_RESPONSE -> R.string.mensa_stale_cached
}

data class MensaUiState(
    val weekOffset: Int = 0,
    val weekStart: String = "",
    val rangeLabel: String = "",
    val days: List<MensaDayItem> = emptyList(),
    val isLoading: Boolean = false,
    val loadedOnce: Boolean = false,
    val fromCache: Boolean = false,
    val error: MensaError? = null,
) {
    val hasData: Boolean get() = days.any { it.data.loaded }
}
