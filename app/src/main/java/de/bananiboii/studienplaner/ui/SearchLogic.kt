package de.bananiboii.studienplaner.ui

import de.bananiboii.studienplaner.data.Note
import de.bananiboii.studienplaner.data.UserData

enum class SearchKind { MODULE, NOTE, TOPIC, TODO, EVENT, CARD, SETTINGS }

data class SearchResult(
    val kind: SearchKind,
    val title: String,
    val context: String,
    val id: String,
    val moduleName: String? = null,
)

data class SearchGroup(val title: String, val results: List<SearchResult>)

/**
 * Volltextsuche wie in der Web-App (`searchResultsHTML`): Module, Mitschriften, Themen, To-Dos,
 * Termine, Karten und Einstellungen; je Gruppe höchstens 12 Treffer.
 */
object SearchLogic {
    const val MAX_PER_GROUP = 12

    private val SETTINGS_TITLES = listOf(
        SettingsLogic.SECTION_ACCOUNT to "Konto & Papierkorb",
        SettingsLogic.SECTION_APPEARANCE to "Darstellung",
        SettingsLogic.SECTION_REMINDERS to "Erinnerungen",
        SettingsLogic.SECTION_BACKUP to "Sicherung",
        SettingsLogic.SECTION_UPDATES to "Updates",
    )

    fun search(data: UserData, rawQuery: String): List<SearchGroup> {
        val q = rawQuery.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        fun hit(vararg parts: String?): Boolean = parts.any { it?.lowercase()?.contains(q) == true }
        fun flat(text: String?): String = text.orEmpty().replace(Regex("\\s+"), " ").trim()

        val modules = data.modules.entries.mapNotNull { (name, module) ->
            val topicHit = module.topics.firstOrNull { hit(it.title, it.kiNotiz) }
            val noteHit = module.notes.firstOrNull { note -> noteTexts(note).any { hit(it) } }
            val context = when {
                hit(name) -> "Modul"
                topicHit != null -> "Thema: ${flat(topicHit.title)}"
                noteHit != null -> "Mitschrift: ${flat(noteSummary(noteHit))}"
                else -> null
            }
            context?.let { SearchResult(SearchKind.MODULE, name, it, name, name) }
        }

        val notes = data.modules.entries.flatMap { (name, module) ->
            module.notes.mapNotNull { note ->
                if (noteTexts(note).any { hit(it) }) {
                    SearchResult(
                        kind = SearchKind.NOTE,
                        title = flat(noteSummary(note)).ifEmpty { "Mitschrift" },
                        context = name,
                        id = note.id,
                        moduleName = name,
                    )
                } else {
                    null
                }
            }
        }

        val topics = data.modules.entries.flatMap { (name, module) ->
            module.topics.mapNotNull { topic ->
                if (hit(topic.title, topic.kiNotiz)) {
                    SearchResult(
                        kind = SearchKind.TOPIC,
                        title = topic.title.trim().ifEmpty { "Ohne Titel" },
                        context = name,
                        id = topic.id,
                        moduleName = name,
                    )
                } else {
                    null
                }
            }
        }

        val todos = data.todos.mapNotNull { todo ->
            val subs = todo.subs?.joinToString(" ") { it.title }
            if (hit(todo.title, todo.module, subs)) {
                val context = listOfNotNull(todo.module?.takeIf { it.isNotBlank() }, todoTypeLabel(todo.type))
                    .joinToString(" · ")
                SearchResult(SearchKind.TODO, todo.title.trim().ifEmpty { "Ohne Titel" }, context, todo.id)
            } else {
                null
            }
        }

        val events = data.events.mapNotNull { event ->
            if (hit(event.name, event.room, event.desc)) {
                val context = listOfNotNull(
                    event.date.takeIf { it.isNotBlank() },
                    event.room?.trim()?.takeIf { it.isNotEmpty() },
                ).joinToString(" · ")
                SearchResult(SearchKind.EVENT, event.name.trim().ifEmpty { "Ohne Titel" }, context, event.id)
            } else {
                null
            }
        }

        val cards = data.cards.mapNotNull { card ->
            if (hit(card.title, card.note, card.url, card.module)) {
                val context = card.module?.trim()?.takeIf { it.isNotEmpty() } ?: "Karte"
                SearchResult(SearchKind.CARD, card.title.trim().ifEmpty { "Karte" }, context, card.id)
            } else {
                null
            }
        }

        val settings = SETTINGS_TITLES.mapNotNull { (key, title) ->
            val section = SettingsLogic.SECTIONS.firstOrNull { it.key == key } ?: return@mapNotNull null
            if (hit(title, section.keywords)) {
                SearchResult(SearchKind.SETTINGS, title, "Einstellungen", key)
            } else {
                null
            }
        }

        return listOf(
            "Module" to modules,
            "Mitschriften" to notes,
            "Themen" to topics,
            "To-Dos" to todos,
            "Termine" to events,
            "Karten" to cards,
            "Einstellungen" to settings,
        ).mapNotNull { (title, results) ->
            if (results.isEmpty()) null else SearchGroup(title, results.take(MAX_PER_GROUP))
        }
    }

    private fun noteTexts(note: Note): List<String> = buildList {
        note.done?.let { add(it) }
        note.unklar?.let { add(it) }
        note.todo?.let { add(it) }
        note.unklarList?.forEach { add(it.text) }
    }

    private fun noteSummary(note: Note): String =
        noteTexts(note).firstOrNull { it.isNotBlank() }.orEmpty()

    private fun todoTypeLabel(type: String?): String = when (type?.trim()?.lowercase()) {
        "abgabe" -> "Abgabe"
        "klausur" -> "Klausur"
        else -> "To-Do"
    }
}
