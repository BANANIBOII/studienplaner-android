package de.bananiboii.studienplaner.ui.chat

import de.bananiboii.studienplaner.data.KiChatMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiChatLogicTest {

    private fun message(
        id: String,
        rolle: String = "assistant",
        optionen: List<String> = emptyList(),
    ) = KiChatMessage(
        id = id,
        rolle = rolle,
        text = "Text $id",
        optionen = optionen,
        erstellt = "2026-12-22T10:00:00Z",
    )

    @Test
    fun suggestionsUseOptionsOfLastAssistantMessageInServerOrder() {
        val state = AiChatUiState(
            messages = listOf(
                message("a1", optionen = listOf("alte Option")),
                message("u1", rolle = "user"),
                message("a2", optionen = listOf("Mo 8 Uhr", "jede Woche")),
                message("u2", rolle = "user"),
            ),
        )

        val suggestions = AiChatLogic.suggestions(state)

        assertEquals("a2", suggestions.messageId)
        assertEquals(listOf("Mo 8 Uhr", "jede Woche"), suggestions.options)
    }

    @Test
    fun suggestionsAreEmptyWhenLastAssistantMessageHasNoOptions() {
        val state = AiChatUiState(
            messages = listOf(
                message("a1", optionen = listOf("alte Option")),
                message("a2"),
            ),
        )

        assertTrue(AiChatLogic.suggestions(state).options.isEmpty())
    }

    @Test
    fun suggestionsDoNotInventFixedFollowUps() {
        val state = AiChatUiState(messages = listOf(message("a1")))

        assertTrue(AiChatLogic.suggestions(state).options.isEmpty())
    }

    @Test
    fun suggestionsAreHiddenWhileSendingOrClearing() {
        val messages = listOf(message("a1", optionen = listOf("Mo 8 Uhr")))

        assertTrue(AiChatLogic.suggestions(AiChatUiState(messages = messages, isSending = true)).options.isEmpty())
        assertTrue(AiChatLogic.suggestions(AiChatUiState(messages = messages, isClearing = true)).options.isEmpty())
    }

    @Test
    fun suggestionsAreHiddenOfflineWithoutKeyOrSession() {
        val messages = listOf(message("a1", optionen = listOf("Mo 8 Uhr")))

        listOf(
            AiChatError.NOT_SIGNED_IN,
            AiChatError.NO_KEY,
            AiChatError.NO_NETWORK,
            AiChatError.SESSION_EXPIRED,
        ).forEach { error ->
            val suggestions = AiChatLogic.suggestions(AiChatUiState(messages = messages, error = error))
            assertTrue("Optionen müssen bei $error ausgeblendet sein", suggestions.options.isEmpty())
        }
    }

    @Test
    fun suggestionsStayVisibleForOtherErrors() {
        val state = AiChatUiState(
            messages = listOf(message("a1", optionen = listOf("Mo 8 Uhr"))),
            error = AiChatError.EMPTY,
        )

        assertEquals(listOf("Mo 8 Uhr"), AiChatLogic.suggestions(state).options)
    }

    @Test
    fun suggestionsTrimBlankEntriesAndKeepAtMostFour() {
        val state = AiChatUiState(
            messages = listOf(
                message(
                    "a1",
                    optionen = listOf("  Mo 8 Uhr ", "", "   ", "jede Woche", "gerade KW", "ungerade KW", "fünfte"),
                ),
            ),
        )

        assertEquals(
            listOf("Mo 8 Uhr", "jede Woche", "gerade KW", "ungerade KW"),
            AiChatLogic.suggestions(state).options,
        )
    }
}
