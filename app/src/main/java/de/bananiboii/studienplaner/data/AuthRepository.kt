package de.bananiboii.studienplaner.data

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class AuthorizedResult<T>(
    val session: AuthSession,
    val value: T,
)

class AuthRepository(
    private val api: AuthApi,
    private val sessionStore: SessionStore,
    private val clock: () -> Long = { System.currentTimeMillis() / 1000L },
) {
    private val refreshMutex = Mutex()

    suspend fun restoreSession(): AuthSession? {
        val stored = sessionStore.load() ?: return null
        if (!stored.needsRefresh(clock())) return stored
        return try {
            refreshLocked(stored)
        } catch (e: AuthException) {
            if (e.failure == AuthFailure.SESSION_EXPIRED) {
                sessionStore.clear()
                null
            } else {
                // Kein Netz oder Serverfehler: lokal angemeldet bleiben und später erneut versuchen.
                stored
            }
        }
    }

    suspend fun signIn(email: String, password: String): AuthSession {
        val session = api.signInWithPassword(email.trim(), password)
        sessionStore.save(session)
        return session
    }

    suspend fun signOut(session: AuthSession) {
        sessionStore.clear()
        try {
            api.signOut(session.accessToken)
        } catch (_: Exception) {
            // Lokal ist abgemeldet; die Server-Abmeldung ist best effort.
        }
    }

    suspend fun readUserData(session: AuthSession): UserDataOutcome {
        val authorized = runAuthorized(session) { active ->
            api.fetchUserDataUpdatedAt(active.accessToken, active.userId)
        }
        return UserDataOutcome(session = authorized.session, lookup = authorized.value)
    }

    /**
     * Führt einen Serveraufruf mit gültiger Sitzung aus: erst auffrischen, falls nötig;
     * lehnt der Server das Token ab (401), einmal auffrischen und erneut versuchen.
     */
    suspend fun <T> runAuthorized(session: AuthSession, block: suspend (AuthSession) -> T): AuthorizedResult<T> {
        var active = ensureFresh(session)
        val value = try {
            block(active)
        } catch (e: AuthException) {
            if (e.failure != AuthFailure.SESSION_EXPIRED) throw e
            active = refresh(active)
            block(active)
        }
        return AuthorizedResult(session = active, value = value)
    }

    private suspend fun ensureFresh(session: AuthSession): AuthSession =
        if (session.needsRefresh(clock())) refresh(session) else session

    private suspend fun refresh(session: AuthSession): AuthSession = try {
        refreshMutex.withLock { refreshLocked(session) }
    } catch (e: AuthException) {
        if (e.failure == AuthFailure.SESSION_EXPIRED) sessionStore.clear()
        throw e
    }

    private suspend fun refreshLocked(session: AuthSession): AuthSession {
        val refreshed = api.refreshSession(session)
        sessionStore.save(refreshed)
        return refreshed
    }
}
