package de.bananiboii.studienplaner.data

interface AuthApi {
    suspend fun signInWithPassword(email: String, password: String): AuthSession
    suspend fun refreshSession(current: AuthSession): AuthSession
    suspend fun signOut(accessToken: String)
    suspend fun fetchUserDataUpdatedAt(accessToken: String, userId: String): UserDataLookup
}
