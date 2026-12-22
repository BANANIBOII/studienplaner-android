package de.bananiboii.studienplaner.data

/**
 * Reine Änderungen am Dokument für Schritt 7: To-Do abhaken/wieder öffnen und Termine anlegen/ändern.
 * Unbekannte Felder und nicht bearbeitete Felder bleiben erhalten.
 */
object UserDataEdits {

    /** Schaltet `done` eines To-Dos um; `doneAt` wird gesetzt bzw. beim Wiederöffnen entfernt. */
    fun toggleTodoDone(data: UserData, todoId: String, nowMillis: Long): UserData {
        val todo = data.todos.firstOrNull { it.id == todoId } ?: return data
        val newDone = !todo.done
        val updated = todo.copy(
            done = newDone,
            doneAt = if (newDone) isoUtcTimestamp(nowMillis) else null,
        )
        return data.copy(
            todos = data.todos.map { if (it.id == todoId) updated else it },
            updatedAt = nowMillis,
        )
    }

    /** Legt einen Termin an oder ersetzt den Termin mit derselben `id`. */
    fun upsertEvent(data: UserData, event: Event, nowMillis: Long): UserData {
        val exists = data.events.any { it.id == event.id }
        val events = if (exists) {
            data.events.map { if (it.id == event.id) event else it }
        } else {
            data.events + event
        }
        return data.copy(events = events, updatedAt = nowMillis)
    }
}
