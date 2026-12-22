package de.bananiboii.studienplaner.ui.chat

/**
 * Bedingungen für die Antwortmöglichkeiten im KI-Chat, abgeglichen mit `kiChatUI` der Web-App:
 * nur an der letzten Antwort (nicht an Nutzer-Nachrichten), nur wenn nicht gesendet oder geleert
 * wird und nur mit vorhandenen Optionen. Die Funktion `ki-chat` liefert höchstens 4 Optionen.
 * Ohne Schlüssel oder ohne Verbindung werden die Karten ausgeblendet.
 */
object AiChatLogic {
    const val MAX_OPTIONS = 4

    data class Suggestions(
        val messageId: String? = null,
        val options: List<String> = emptyList(),
    )

    fun suggestions(state: AiChatUiState): Suggestions {
        if (state.isSending || state.isClearing) return Suggestions()
        if (state.error.hidesSuggestions()) return Suggestions()
        val lastAssistant = state.messages.lastOrNull { !it.isUser } ?: return Suggestions()
        val options = lastAssistant.optionen
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(MAX_OPTIONS)
        if (options.isEmpty()) return Suggestions()
        return Suggestions(messageId = lastAssistant.id, options = options)
    }

    private fun AiChatError?.hidesSuggestions(): Boolean = when (this) {
        AiChatError.NOT_SIGNED_IN,
        AiChatError.NO_KEY,
        AiChatError.NO_NETWORK,
        AiChatError.SESSION_EXPIRED,
        -> true
        else -> false
    }
}
