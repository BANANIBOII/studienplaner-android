package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

const val KI_CHAT_PAGE_SIZE = 15
const val KI_CHAT_MAX_TEXT_LENGTH = 500

data class KiChatMessage(
    val id: String,
    val rolle: String,
    val text: String,
    val optionen: List<String> = emptyList(),
    val vorschlag: JsonElement? = null,
    val erstellt: String = "",
) {
    val isUser: Boolean get() = rolle == "user"
}

data class KiChatReply(
    val id: String?,
    val antwort: String,
    val optionen: List<String> = emptyList(),
)

enum class KiChatFailure {
    NO_KEY,
    EMPTY,
    UNAVAILABLE,
    NOT_SIGNED_IN,
    INVALID_RESPONSE,
}

class KiChatException(val failure: KiChatFailure, cause: Throwable? = null) : Exception(failure.name, cause)

interface KiChatApi {
    suspend fun fetchLatest(
        accessToken: String,
        userId: String,
        limit: Int = KI_CHAT_PAGE_SIZE,
    ): List<KiChatMessage>

    suspend fun fetchOlder(
        accessToken: String,
        userId: String,
        beforeErstellt: String,
        limit: Int = KI_CHAT_PAGE_SIZE,
    ): List<KiChatMessage>

    suspend fun sendMessage(accessToken: String, text: String): KiChatReply

    suspend fun clearHistory(accessToken: String, userId: String)

    /** Aktualisiert `vorschlag` einer eigenen Chat-Nachricht (Bearbeiten, Erledigt-Markierung). */
    suspend fun updateVorschlag(
        accessToken: String,
        userId: String,
        messageId: String,
        vorschlag: JsonObject,
    )
}
