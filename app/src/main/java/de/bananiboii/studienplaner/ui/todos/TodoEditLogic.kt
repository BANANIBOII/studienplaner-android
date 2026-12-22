package de.bananiboii.studienplaner.ui.todos

import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.ui.events.EventEditLogic
import java.util.Locale
import java.util.UUID

enum class TodoCategory(val value: String) {
    TODO("todo"),
    ABGABE("abgabe"),
    KLAUSUR("klausur"),
}

data class TodoDraft(
    val title: String,
    val category: TodoCategory,
    val dateIso: String,
    val module: String?,
)

data class TodoFormErrors(
    val title: Boolean = false,
    val date: Boolean = false,
    val module: Boolean = false,
) {
    val hasErrors: Boolean get() = title || date || module
}

data class TodoValidation(
    val draft: TodoDraft?,
    val errors: TodoFormErrors,
)

/**
 * Reine Formular- und Aufgabenlogik: Titel, Art (To-Do, Abgabe, Klausur), Datum und optionales Fach.
 * Ein To-Do nutzt die Felder der Web-App: `title`, `type`, `date`, `module`; weitere Felder
 * (z. B. `done`, `doneAt`, `priority`, `subs`, `extras`) bleiben beim Ändern erhalten.
 */
object TodoEditLogic {

    fun todayIso(): String = EventEditLogic.todayIso()

    /** Fächer für die Auswahl: aktive Module alphabetisch, danach archivierte. */
    fun moduleOptions(modules: Map<String, Module>, existingModule: String? = null): List<String> =
        EventEditLogic.moduleOptions(modules, existingModule)

    fun categoryOf(type: String?): TodoCategory = when (type?.trim()?.lowercase(Locale.ROOT)) {
        "abgabe" -> TodoCategory.ABGABE
        "klausur" -> TodoCategory.KLAUSUR
        else -> TodoCategory.TODO
    }

    /** Das im Formular angezeigte Datum: `endDate`, falls gesetzt, sonst `date`. */
    fun formatDateForInput(todo: Todo?): String {
        if (todo == null) return EventEditLogic.formatDateForInput(todayIso())
        val raw = todo.endDate?.trim()?.takeIf { it.isNotEmpty() }
            ?: todo.date?.trim().orEmpty()
        return EventEditLogic.formatDateForInput(raw)
    }

    fun validate(
        titleText: String,
        category: TodoCategory,
        dateText: String,
        module: String,
        moduleOptions: List<String>,
    ): TodoValidation {
        val title = titleText.trim()
        val dateIso = EventEditLogic.parseDate(dateText)
        val chosen = module.trim().takeIf { it.isNotEmpty() }
        val errors = TodoFormErrors(
            title = title.isEmpty(),
            date = dateIso == null,
            module = chosen != null && chosen !in moduleOptions,
        )
        val draft = if (!errors.hasErrors) {
            TodoDraft(
                title = title,
                category = category,
                dateIso = dateIso!!,
                module = chosen,
            )
        } else {
            null
        }
        return TodoValidation(draft = draft, errors = errors)
    }

    /** Baut das To-Do; beim Ändern bleiben `id`, `done`, `doneAt`, `subs`, `priority` und `extras` erhalten. */
    fun buildTodo(existing: Todo?, draft: TodoDraft, newId: String = newTodoId()): Todo {
        if (existing != null) {
            return existing.copy(
                title = draft.title,
                type = draft.category.value,
                date = draft.dateIso,
                endDate = if (existing.endDate.isNullOrBlank()) existing.endDate else draft.dateIso,
                module = draft.module,
            )
        }
        return Todo(
            id = newId,
            title = draft.title,
            type = draft.category.value,
            date = draft.dateIso,
            module = draft.module,
            done = false,
        )
    }

    fun newTodoId(): String = "todo-${UUID.randomUUID()}"
}
