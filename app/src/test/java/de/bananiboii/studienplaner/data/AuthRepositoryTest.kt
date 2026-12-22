package de.bananiboii.studienplaner.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthRepositoryTest {

    private fun session(
        access: String = "access-1",
        refresh: String = "refresh-1",
        expiresAt: Long = 2_000L,
        userId: String = "user-1",
        email: String = "test@example.com",
    ) = AuthSession(
        accessToken = access,
        refreshToken = refresh,
        expiresAtEpochSeconds = expiresAt,
        userId = userId,
        email = email,
    )

    private class FakeAuthApi : AuthApi {
        val signInCalls = mutableListOf<Pair<String, String>>()
        val signOutCalls = mutableListOf<String>()
        val fetchCalls = mutableListOf<Pair<String, String>>()
        var refreshCalls = 0
        var signInHandler: (String, String) -> AuthSession = { _, _ ->
            throw AssertionError("signIn nicht erwartet")
        }
        var refreshHandler: (AuthSession) -> AuthSession = {
            throw AssertionError("refresh nicht erwartet")
        }
        var fetchHandler: (String, String) -> UserDataLookup = { _, _ -> UserDataLookup.NotFound }
        var signOutFailure: AuthException? = null

        override suspend fun signInWithPassword(email: String, password: String): AuthSession {
            signInCalls += email to password
            return signInHandler(email, password)
        }

        override suspend fun refreshSession(current: AuthSession): AuthSession {
            refreshCalls += 1
            return refreshHandler(current)
        }

        override suspend fun signOut(accessToken: String) {
            signOutCalls += accessToken
            signOutFailure?.let { throw it }
        }

        override suspend fun fetchUserDataUpdatedAt(accessToken: String, userId: String): UserDataLookup {
            fetchCalls += accessToken to userId
            return fetchHandler(accessToken, userId)
        }
    }

    private class InMemorySessionStore(initial: AuthSession? = null) : SessionStore {
        var stored: AuthSession? = initial
        override fun load(): AuthSession? = stored
        override fun save(session: AuthSession) {
            stored = session
        }

        override fun clear() {
            stored = null
        }
    }

    @Test
    fun sessionNeedsRefreshShortlyBeforeExpiry() {
        val current = session(expiresAt = 1_000L)
        assertTrue(current.needsRefresh(nowEpochSeconds = 940L))
        assertTrue(current.needsRefresh(nowEpochSeconds = 950L))
        assertFalse(current.needsRefresh(nowEpochSeconds = 900L))
    }

    @Test
    fun signInTrimsEmailAndStoresSession() = runBlocking {
        val signedIn = session(email = "test@example.com")
        val api = FakeAuthApi().apply { signInHandler = { _, _ -> signedIn } }
        val store = InMemorySessionStore()
        val repository = AuthRepository(api, store, clock = { 1_000L })

        val result = repository.signIn("  test@example.com  ", "geheim")

        assertEquals(signedIn, result)
        assertEquals(listOf("test@example.com" to "geheim"), api.signInCalls)
        assertEquals(signedIn, store.stored)
    }

    @Test
    fun restoreSessionKeepsValidStoredSessionWithoutNetwork() = runBlocking {
        val valid = session(expiresAt = 2_000L)
        val api = FakeAuthApi()
        val store = InMemorySessionStore(valid)
        val repository = AuthRepository(api, store, clock = { 1_000L })

        assertEquals(valid, repository.restoreSession())
        assertEquals(0, api.refreshCalls)
    }

    @Test
    fun restoreSessionReturnsNullWithoutStoredSession() = runBlocking {
        val api = FakeAuthApi()
        val repository = AuthRepository(api, InMemorySessionStore(), clock = { 1_000L })

        assertNull(repository.restoreSession())
        assertEquals(0, api.refreshCalls)
    }

    @Test
    fun restoreSessionRefreshesExpiredSessionAndStoresIt() = runBlocking {
        val old = session(access = "alt", refresh = "refresh-alt", expiresAt = 1_000L)
        val new = session(access = "neu", refresh = "refresh-neu", expiresAt = 3_000L)
        val api = FakeAuthApi().apply { refreshHandler = { new } }
        val store = InMemorySessionStore(old)
        val repository = AuthRepository(api, store, clock = { 1_000L })

        assertEquals(new, repository.restoreSession())
        assertEquals(1, api.refreshCalls)
        assertEquals(new, store.stored)
    }

    @Test
    fun restoreSessionClearsStoredSessionWhenRefreshIsRejected() = runBlocking {
        val old = session(expiresAt = 1_000L)
        val api = FakeAuthApi().apply {
            refreshHandler = { throw AuthException(AuthFailure.SESSION_EXPIRED) }
        }
        val store = InMemorySessionStore(old)
        val repository = AuthRepository(api, store, clock = { 1_000L })

        assertNull(repository.restoreSession())
        assertNull(store.stored)
    }

    @Test
    fun restoreSessionKeepsStoredSessionWhenOffline() = runBlocking {
        val old = session(expiresAt = 1_000L)
        val api = FakeAuthApi().apply {
            refreshHandler = { throw AuthException(AuthFailure.NO_NETWORK) }
        }
        val store = InMemorySessionStore(old)
        val repository = AuthRepository(api, store, clock = { 1_000L })

        assertEquals(old, repository.restoreSession())
        assertEquals(old, store.stored)
    }

    @Test
    fun readUserDataReturnsFoundDocument() = runBlocking {
        val stored = session(expiresAt = 2_000L)
        val api = FakeAuthApi().apply {
            fetchHandler = { _, _ -> UserDataLookup.Found("2026-12-22T00:00:00+00:00") }
        }
        val repository = AuthRepository(api, InMemorySessionStore(stored), clock = { 1_000L })

        val outcome = repository.readUserData(stored)

        assertEquals(UserDataLookup.Found("2026-12-22T00:00:00+00:00"), outcome.lookup)
        assertEquals(stored, outcome.session)
        assertEquals(listOf("access-1" to "user-1"), api.fetchCalls)
        assertEquals(0, api.refreshCalls)
    }

    @Test
    fun readUserDataRefreshesExpiredSessionBeforeFetch() = runBlocking {
        val old = session(access = "alt", expiresAt = 1_000L)
        val new = session(access = "neu", expiresAt = 3_000L)
        val api = FakeAuthApi().apply {
            refreshHandler = { new }
            fetchHandler = { _, _ -> UserDataLookup.NotFound }
        }
        val store = InMemorySessionStore(old)
        val repository = AuthRepository(api, store, clock = { 1_000L })

        val outcome = repository.readUserData(old)

        assertEquals(UserDataLookup.NotFound, outcome.lookup)
        assertEquals(new, outcome.session)
        assertEquals(1, api.refreshCalls)
        assertEquals(listOf("neu" to "user-1"), api.fetchCalls)
        assertEquals(new, store.stored)
    }

    @Test
    fun readUserDataRefreshesOnceWhenServerRejectsToken() = runBlocking {
        val old = session(access = "alt", expiresAt = 2_000L)
        val new = session(access = "neu", expiresAt = 3_000L)
        val api = FakeAuthApi()
        api.refreshHandler = { new }
        api.fetchHandler = { access, _ ->
            if (access == "alt") throw AuthException(AuthFailure.SESSION_EXPIRED)
            UserDataLookup.Found("2026-12-22T10:00:00Z")
        }
        val store = InMemorySessionStore(old)
        val repository = AuthRepository(api, store, clock = { 1_000L })

        val outcome = repository.readUserData(old)

        assertEquals(UserDataLookup.Found("2026-12-22T10:00:00Z"), outcome.lookup)
        assertEquals(new, outcome.session)
        assertEquals(1, api.refreshCalls)
        assertEquals(listOf("alt" to "user-1", "neu" to "user-1"), api.fetchCalls)
    }

    @Test
    fun signOutClearsLocalSessionAndCallsServerEvenWhenServerFails() = runBlocking {
        val stored = session()
        val api = FakeAuthApi().apply {
            signOutFailure = AuthException(AuthFailure.NO_NETWORK)
        }
        val store = InMemorySessionStore(stored)
        val repository = AuthRepository(api, store, clock = { 1_000L })

        repository.signOut(stored)

        assertNull(store.stored)
        assertEquals(listOf("access-1"), api.signOutCalls)
    }
}
