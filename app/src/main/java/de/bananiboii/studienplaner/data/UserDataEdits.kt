package de.bananiboii.studienplaner.data

import java.util.UUID
import kotlinx.serialization.json.JsonObject

/**
 * Reine Änderungen am Dokument: To-Dos abhaken/anlegen/ändern, Termine anlegen/ändern,
 * Löschen in den Papierkorb, Wiederherstellen und endgültig löschen.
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

    /** Legt ein To-Do an oder ersetzt das To-Do mit derselben `id`. */
    fun upsertTodo(data: UserData, todo: Todo, nowMillis: Long): UserData {
        val exists = data.todos.any { it.id == todo.id }
        val todos = if (exists) {
            data.todos.map { if (it.id == todo.id) todo else it }
        } else {
            data.todos + todo
        }
        return data.copy(todos = todos, updatedAt = nowMillis)
    }

    /** Verschiebt einen Termin in den Papierkorb (`type = "event"`, `data` = Termin-JSON). */
    fun deleteEvent(data: UserData, eventId: String, nowMillis: Long): UserData {
        val event = data.events.firstOrNull { it.id == eventId } ?: return data
        val item = TrashItem(
            id = newTrashId(),
            type = "event",
            data = UserDataJson.eventToJson(event),
            extra = null,
            deletedAt = nowMillis,
        )
        return data.copy(
            events = data.events.filterNot { it.id == eventId },
            trash = data.trash + item,
            updatedAt = nowMillis,
        )
    }

    /** Verschiebt ein To-Do in den Papierkorb (`type = "todo"`, `data` = To-Do-JSON). */
    fun deleteTodo(data: UserData, todoId: String, nowMillis: Long): UserData {
        val todo = data.todos.firstOrNull { it.id == todoId } ?: return data
        val item = TrashItem(
            id = newTrashId(),
            type = "todo",
            data = UserDataJson.todoToJson(todo),
            extra = null,
            deletedAt = nowMillis,
        )
        return data.copy(
            todos = data.todos.filterNot { it.id == todoId },
            trash = data.trash + item,
            updatedAt = nowMillis,
        )
    }

    /**
     * Stellt einen Termin oder ein To-Do aus dem Papierkorb wieder her und entfernt den
     * Papierkorb-Eintrag. Andere Typen (z. B. Karten, Themen, Notizen) bleiben unverändert.
     */
    fun restoreTrash(data: UserData, trashId: String, nowMillis: Long): UserData {
        val item = data.trash.firstOrNull { it.id == trashId } ?: return data
        val obj = item.data as? JsonObject ?: return data
        return when (item.type) {
            "event" -> {
                val event = UserDataJson.parseEvent(obj)
                if (event.id.isBlank()) return data
                val exists = data.events.any { it.id == event.id }
                data.copy(
                    events = if (exists) data.events else data.events + event,
                    trash = data.trash.filterNot { it.id == trashId },
                    updatedAt = nowMillis,
                )
            }
            "todo" -> {
                val todo = UserDataJson.parseTodo(obj)
                if (todo.id.isBlank()) return data
                val exists = data.todos.any { it.id == todo.id }
                data.copy(
                    todos = if (exists) data.todos else data.todos + todo,
                    trash = data.trash.filterNot { it.id == trashId },
                    updatedAt = nowMillis,
                )
            }
            else -> data
        }
    }

    /** Entfernt einen Eintrag endgültig aus dem Papierkorb. */
    fun deleteTrashItem(data: UserData, trashId: String, nowMillis: Long): UserData {
        if (data.trash.none { it.id == trashId }) return data
        return data.copy(
            trash = data.trash.filterNot { it.id == trashId },
            updatedAt = nowMillis,
        )
    }

    private fun newTrashId(): String = "trash-${UUID.randomUUID()}"
}
