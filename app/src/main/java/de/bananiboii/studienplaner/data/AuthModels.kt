package de.bananiboii.studienplaner.data

import kotlinx.serialization.Serializable

@Serializable
data class AuthSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochSeconds: Long,
    val userId: String,
    val email: String,
) {
    fun needsRefresh(nowEpochSeconds: Long, leewaySeconds: Long = REFRESH_LEEWAY_SECONDS): Boolean =
        expiresAtEpochSeconds <= nowEpochSeconds + leewaySeconds

    companion object {
        private const val REFRESH_LEEWAY_SECONDS = 60L
    }
}

enum class AuthFailure {
    EMPTY_INPUT,
    INVALID_CREDENTIALS,
    EMAIL_NOT_CONFIRMED,
    TOO_MANY_REQUESTS,
    NO_NETWORK,
    SESSION_EXPIRED,
    SERVER,
    SYNC_CONFLICT,
    UNKNOWN,
}

class AuthException(val failure: AuthFailure, cause: Throwable? = null) : Exception(failure.name, cause)

sealed interface UserDataLookup {
    data class Found(val updatedAt: String?) : UserDataLookup
    data object NotFound : UserDataLookup
}

data class UserDataOutcome(
    val session: AuthSession,
    val lookup: UserDataLookup,
)
