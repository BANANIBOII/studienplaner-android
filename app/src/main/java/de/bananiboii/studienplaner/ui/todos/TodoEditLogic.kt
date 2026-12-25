package de.bananiboii.studienplaner.ui.todos

import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Subtask
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.ui.events.EventEditLogic
import java.util.Locale
import java.util.UUID

enum class TodoCategory(val value: String) {
    TODO("todo"),
    KLAUSUR("klausur"),
    ABGABE("abgabe"),
}

data class TodoDraft(
    val title: String,
    val category: TodoCategory,
    /** ISO-Datum (`JJJJ-MM-TT`) oder `""`, wenn kein Datum gesetzt ist (im Web optional). */
    val dateIso: String,
    val module: String?,
    val priority: String = TodoEditLogic.DEFAULT_PRIORITY,
    /** ISO-Datum von „Bis (optional)“; nur gesetzt, wenn es nach `dateIso` liegt. */
    val endDateIso: String = "",
    val time: String = "",
    val duration: Int = TodoEditLogic.DEFAULT_DURATION,
)

data class TodoFormErrors(
    val title: Boolean = false,
    val date: Boolean = false,
    val module: Boolean = false,
    val endDate: Boolean = false,
    val time: Boolean = false,
) {
    val hasErrors: Boolean get() = title || date || module || endDate || time
}

data class TodoValidation(
    val draft: TodoDraft?,
    val errors: TodoFormErrors,
)

/**
 * Reine Formular- und Aufgabenlogik wie `todoFormUI`/`todo`-Handler der Web-App: Titel, Modul
 * (optional), Art (To-Do, Klausur, Abgabe), Priorität (hoch, mittel, niedrig), Datum, Bis
 * (optional), Uhrzeit, Dauer in Minuten und Unteraufgaben. Ein To-Do nutzt die Felder der
 * Web-App: `title`, `type`, `module`, `priority`, `date`, `endDate`, `time`, `duration`, `subs`;
 * weitere Felder (z. B. `done`, `doneAt`, `extras`) bleiben beim Ändern erhalten.
 */
object TodoEditLogic {

    /** Prioritäten in Web-Reihenfolge (`todoFormUI`). */
    val PRIORITIES = listOf("hoch", "mittel", "niedrig")
    const val DEFAULT_PRIORITY = "mittel"
    const val DEFAULT_DURATION = 60
    const val MIN_DURATION = 15
    const val MAX_SUBTASK_TITLE = 120

    fun todayIso(): String = EventEditLogic.todayIso()

    /** Modulnamen für die Auswahl: aktive Module alphabetisch, danach archivierte. */
    fun moduleOptions(modules: Map<String, Module>, existingModule: String? = null): List<String> =
        EventEditLogic.moduleOptions(modules, existingModule)

    fun categoryOf(type: String?): TodoCategory = when (type?.trim()?.lowercase(Locale.ROOT)) {
        "abgabe" -> TodoCategory.ABGABE
        "klausur" -> TodoCategory.KLAUSUR
        else -> TodoCategory.TODO
    }

    /** Art-Text wie `CAT_LABEL[t.type] || "To-Do"` der Web-App; Aktionen nutzen `"Aufgabe"` als Ersatz. */
    fun typeLabel(type: String?, fallback: String = "To-Do"): String =
        when (type?.trim()?.lowercase(Locale.ROOT)) {
            "todo" -> "To-Do"
            "abgabe" -> "Abgabe"
            "klausur" -> "Klausur"
            else -> fallback
        }

    /** Priorität wie im Web: nur `hoch`, `mittel`, `niedrig`; alles andere wird `mittel`. */
    fun normalizePriority(raw: String?): String {
        val value = raw?.trim()?.lowercase(Locale.ROOT)
        return if (value != null && value in PRIORITIES) value else DEFAULT_PRIORITY
    }

    /** Das im Formular angezeigte Datum: `date` (Beginn), nicht `endDate`. */
    fun formatDateForInput(todo: Todo?): String {
        if (todo == null) return EventEditLogic.formatDateForInput(todayIso())
        return EventEditLogic.formatDateForInput(todo.date.orEmpty())
    }

    /** Das im Formular angezeigte „Bis“-Datum wie `t.endDate` der Web-App. */
    fun formatEndDateForInput(todo: Todo?): String =
        EventEditLogic.formatDateForInput(todo?.endDate?.trim().orEmpty())

    /** Die im Formular angezeigte Uhrzeit wie `t.time` der Web-App (`HH:MM`). */
    fun formatTimeForInput(todo: Todo?): String {
        val raw = todo?.time?.trim()?.takeIf { it.isNotEmpty() } ?: return ""
        val parsed = EventEditLogic.parseTime(raw)
        return if (parsed != null) EventEditLogic.formatTimeForInput(parsed) else raw
    }

    /** Dauer wie `t && t.duration ? t.duration : DEFAULT_DURATION` der Web-App. */
    fun formatDurationForInput(todo: Todo?): String {
        val duration = todo?.duration
        return if (duration != null && duration != 0) duration.toString() else DEFAULT_DURATION.toString()
    }

    fun formatPriorityForInput(todo: Todo?): String = normalizePriority(todo?.priority)

    fun validate(
        titleText: String,
        category: TodoCategory,
        dateText: String,
        module: String,
        moduleOptions: List<String>,
        priority: String = DEFAULT_PRIORITY,
        endDateText: String = "",
        timeText: String = "",
        durationText: String = "",
    ): TodoValidation {
        val title = titleText.trim()
        val rawDate = dateText.trim()
        val parsedDate = if (rawDate.isEmpty()) "" else EventEditLogic.parseDate(rawDate)
        val rawEndDate = endDateText.trim()
        val parsedEndDate = if (rawEndDate.isEmpty()) "" else EventEditLogic.parseDate(rawEndDate)
        val rawTime = timeText.trim()
        val parsedTime = if (rawTime.isEmpty()) null else EventEditLogic.parseTime(rawTime)
        val chosen = module.trim().takeIf { it.isNotEmpty() }
        val errors = TodoFormErrors(
            title = title.isEmpty(),
            date = rawDate.isNotEmpty() && parsedDate == null,
            module = chosen != null && chosen !in moduleOptions,
            endDate = rawEndDate.isNotEmpty() && parsedEndDate == null,
            time = rawTime.isNotEmpty() && parsedTime == null,
        )
        val draft = if (!errors.hasErrors && parsedDate != null && parsedEndDate != null) {
            // Web: duration = Math.max(15, Number(data.duration) || DEFAULT_DURATION).
            val durationNumber = durationText.trim().toIntOrNull()
            val duration = if (durationNumber == null || durationNumber == 0) {
                DEFAULT_DURATION
            } else {
                maxOf(MIN_DURATION, durationNumber)
            }
            // Web: endDate nur speichern, wenn es nach date liegt, sonst "".
            val endDate = if (parsedDate.isNotEmpty() && parsedEndDate.isNotEmpty() && parsedEndDate > parsedDate) {
                parsedEndDate
            } else {
                ""
            }
            TodoDraft(
                title = title,
                category = category,
                dateIso = parsedDate,
                module = chosen,
                priority = normalizePriority(priority),
                endDateIso = endDate,
                time = parsedTime?.let { EventEditLogic.formatTimeForInput(it) }.orEmpty(),
                duration = duration,
            )
        } else {
            null
        }
        return TodoValidation(draft = draft, errors = errors)
    }

    /** Baut das To-Do; beim Ändern bleiben `id`, `done`, `doneAt`, `subs` und `extras` erhalten. */
    fun buildTodo(existing: Todo?, draft: TodoDraft, newId: String = newTodoId()): Todo {
        if (existing != null) {
            return existing.copy(
                title = draft.title,
                type = draft.category.value,
                module = draft.module,
                priority = draft.priority,
                date = draft.dateIso,
                endDate = draft.endDateIso,
                time = draft.time,
                duration = draft.duration,
            )
        }
        return Todo(
            id = newId,
            title = draft.title,
            type = draft.category.value,
            module = draft.module,
            priority = draft.priority,
            date = draft.dateIso,
            endDate = draft.endDateIso,
            time = draft.time,
            duration = draft.duration,
            done = false,
        )
    }

    /**
     * Text unter dem Titel im Aktionsfenster wie `todoActionsDaten` der Web-App:
     * Art · Datum (`TT.MM.JJJJ`) · Uhrzeit, jeweils nur wenn gesetzt.
     */
    fun actionSubtitle(todo: Todo): String {
        val parts = mutableListOf(typeLabel(todo.type, fallback = "Aufgabe"))
        val rawDate = todo.date?.trim().orEmpty()
        if (rawDate.isNotEmpty()) {
            val iso = EventEditLogic.parseDate(rawDate)
            parts.add(if (iso != null) dotDate(iso) else rawDate)
        }
        val time = todo.time?.trim().orEmpty()
        if (time.isNotEmpty()) parts.add(time)
        return parts.joinToString(" · ")
    }

    /** Abhak-Erlaubnis wie `canCheck` der Web-App: Klausuren erst ab dem Prüfungstag. */
    fun canCheck(todo: Todo, todayIso: String): Boolean {
        if (categoryOf(todo.type) != TodoCategory.KLAUSUR) return true
        val date = EventEditLogic.parseDate(todo.date.orEmpty()) ?: return false
        val today = EventEditLogic.parseDate(todayIso) ?: todayIso
        return date <= today
    }

    fun newTodoId(): String = "todo-${UUID.randomUUID()}"

    fun newSubtaskId(): String = "sub-${UUID.randomUUID()}"

    /** Legt eine neue Unteraufgabe an wie `subadd` der Web-App (`{ id, title, done: false }`). */
    fun newSubtask(title: String, id: String = newSubtaskId()): Subtask? {
        val clean = title.trim().take(MAX_SUBTASK_TITLE)
        if (clean.isEmpty()) return null
        return Subtask(id = id, title = clean, done = false)
    }

    private fun dotDate(iso: String): String {
        val parts = iso.split("-")
        if (parts.size != 3) return iso
        return "${parts[2]}.${parts[1]}.${parts[0]}"
    }
}
