package de.bananiboii.studienplaner.ui

import androidx.annotation.StringRes
import de.bananiboii.studienplaner.R
import de.bananiboii.studienplaner.data.AuthFailure

@StringRes
fun AuthFailure.messageRes(): Int = when (this) {
    AuthFailure.EMPTY_INPUT -> R.string.error_empty_input
    AuthFailure.INVALID_CREDENTIALS -> R.string.error_invalid_credentials
    AuthFailure.EMAIL_NOT_CONFIRMED -> R.string.error_email_not_confirmed
    AuthFailure.TOO_MANY_REQUESTS -> R.string.error_too_many_requests
    AuthFailure.NO_NETWORK -> R.string.error_no_network
    AuthFailure.SESSION_EXPIRED -> R.string.error_session_expired
    AuthFailure.SERVER -> R.string.error_server
    AuthFailure.SYNC_CONFLICT -> R.string.error_sync_conflict
    AuthFailure.UNKNOWN -> R.string.error_unknown
}
