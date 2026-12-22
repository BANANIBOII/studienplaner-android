package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.JsonObject

sealed interface RemoteStamp {
    data class Found(val updatedAt: String?) : RemoteStamp
    data object NotFound : RemoteStamp
}

sealed interface RemoteDocument {
    data class Found(val updatedAt: String?, val data: JsonObject?) : RemoteDocument
    data object NotFound : RemoteDocument
}

sealed interface RemoteWrite {
    data class Written(val updatedAt: String?) : RemoteWrite
    data object Conflict : RemoteWrite
}

/**
 * Zugriff auf die Zeile `user_data` (Spalten `user_id`, `data`, `updated_at`).
 * Schreiben ist immer an den erwarteten `updated_at`-Stand gebunden.
 */
interface UserDataApi {
    suspend fun fetchUserDataStamp(accessToken: String, userId: String): RemoteStamp

    suspend fun fetchUserDataDocument(accessToken: String, userId: String): RemoteDocument

    suspend fun insertUserData(
        accessToken: String,
        userId: String,
        data: JsonObject,
        newUpdatedAt: String,
    ): RemoteWrite

    /**
     * Ändert `data` nur, wenn `updated_at` noch [expectedUpdatedAt] entspricht
     * (oder `NULL` ist, wenn [expectedUpdatedAt] `null` ist).
     */
    suspend fun updateUserData(
        accessToken: String,
        userId: String,
        expectedUpdatedAt: String?,
        data: JsonObject,
        newUpdatedAt: String,
    ): RemoteWrite
}
