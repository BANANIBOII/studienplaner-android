package de.bananiboii.studienplaner.ui.events

import de.bananiboii.studienplaner.data.CancelRangeEdit
import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.ui.week.WeekLogic
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

data class EventDraft(
    val subject: String,
    val dateIso: String,
    val startMin: Int,
    val endMin: Int,
    val room: String?,
    val note: String?,
    val cancelled: Boolean = false,
)

data class EventFormErrors(
    val subject: Boolean = false,
    val date: Boolean = false,
    val start: Boolean = false,
    val end: Boolean = false,
    val endBeforeStart: Boolean = false,
) {
    val hasErrors: Boolean get() = subject || date || start || end || endBeforeStart
}

data class EventValidation(
    val draft: EventDraft?,
    val errors: EventFormErrors,
)

data class CancelRangeErrors(
    val von: Boolean = false,
    val bis: Boolean = false,
    val ersatzDatum: Boolean = false,
    val ersatzUhrzeit: Boolean = false,
) {
    val hasErrors: Boolean get() = von || bis || ersatzDatum || ersatzUhrzeit
}

data class CancelRangeValidation(
    val draft: CancelRangeEdit?,
    val errors: CancelRangeErrors,
)

/**
 * Reine Formular- und Terminlogik für Schritt 7: Datum, Uhrzeit, Fachauswahl und Bau des Termins.
 * Ein Termin nutzt die Felder der Web-App: `name` (Fach), `date` (ISO), `start`/`end` (Minuten),
 * `room` und `desc` (kurze Notiz).
 */
object EventEditLogic {

    private val DATE_GERMAN = Regex("""\d{1,2}\.\d{1,2}\.\d{4}""")
    private val DATE_ISO = Regex("""\d{4}-\d{2}-\d{2}""")
    private val TIME_PATTERN = Regex("""^(\d{1,2})[:.](\d{2})$""")

    fun todayIso(nowMillis: Long = System.currentTimeMillis(), timeZone: TimeZone = TimeZone.getDefault()): String =
        WeekLogic.isoDate(nowMillis, timeZone)

    /** Akzeptiert `TT.MM.JJJJ` und `JJJJ-MM-TT`, gibt ISO (`JJJJ-MM-TT`) zurück oder `null`. */
    fun parseDate(text: String): String? {
        val raw = text.trim()
        val year: Int?
        val month: Int?
        val day: Int?
        when {
            DATE_GERMAN.matches(raw) -> {
                val parts = raw.split(".")
                day = parts[0].toIntOrNull()
                month = parts[1].toIntOrNull()
                year = parts[2].toIntOrNull()
            }
            DATE_ISO.matches(raw) -> {
                val parts = raw.split("-")
                year = parts[0].toIntOrNull()
                month = parts[1].toIntOrNull()
                day = parts[2].toIntOrNull()
            }
            else -> return null
        }
        val y = year ?: return null
        val m = month ?: return null
        val d = day ?: return null
        if (y !in 1..9999 || m !in 1..12) return null
        val leap = (y % 4 == 0 && y % 100 != 0) || y % 400 == 0
        val maxDay = when (m) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            else -> if (leap) 29 else 28
        }
        if (d !in 1..maxDay) return null
        return String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
    }

    /** Formatiert eine ISO-Datumangabe als `TT.MM.JJJJ`; ungültige Werte werden zu einem leeren Text. */
    fun formatDateForInput(iso: String?): String {
        val canonical = parseDate(iso ?: return "") ?: return ""
        val parts = canonical.split("-")
        return "${parts[2]}.${parts[1]}.${parts[0]}"
    }

    /** Liest `HH:MM` (auch einstellige Stunde) als Minuten seit Mitternacht. */
    fun parseTime(text: String): Int? {
        val match = TIME_PATTERN.matchEntire(text.trim()) ?: return null
        val hours = match.groupValues[1].toIntOrNull() ?: return null
        val minutes = match.groupValues[2].toIntOrNull() ?: return null
        if (hours !in 0..23 || minutes !in 0..59) return null
        return hours * 60 + minutes
    }

    fun formatTimeForInput(minutes: Int): String {
        val clamped = minutes.coerceIn(0, 23 * 60 + 59)
        return String.format(Locale.US, "%02d:%02d", clamped / 60, clamped % 60)
    }

    /**
     * Fächer für die Auswahl: aktive Module alphabetisch, danach archivierte.
     * Ein bereits eingetragenes Fach, das nicht (mehr) in `modules` steht, bleibt wählbar.
     */
    fun moduleOptions(modules: Map<String, Module>, existingSubject: String? = null): List<String> {
        val order = compareBy<String> { it.lowercase(Locale.GERMANY) }
        val active = modules.filterValues { it.archived != true }.keys.sortedWith(order)
        val archived = modules.filterValues { it.archived == true }.keys.sortedWith(order)
        val out = ArrayList<String>()
        val existing = existingSubject?.trim()?.takeIf { it.isNotEmpty() }
        if (existing != null && !modules.containsKey(existing)) out.add(existing)
        out.addAll(active)
        out.addAll(archived)
        return out
    }

    fun validate(
        subject: String?,
        moduleOptions: List<String>,
        dateText: String,
        startText: String,
        endText: String,
        roomText: String,
        noteText: String,
        cancelled: Boolean = false,
    ): EventValidation {
        val chosen = subject?.trim()?.takeIf { it.isNotEmpty() }
        val subjectError = chosen == null || chosen !in moduleOptions
        val dateIso = parseDate(dateText)
        val startMin = parseTime(startText)
        val endMin = parseTime(endText)
        val startError = startMin == null
        val endError = endMin == null
        val endBeforeStart = startMin != null && endMin != null && endMin <= startMin
        val errors = EventFormErrors(
            subject = subjectError,
            date = dateIso == null,
            start = startError,
            end = endError,
            endBeforeStart = endBeforeStart,
        )
        val draft = if (!errors.hasErrors) {
            EventDraft(
                subject = chosen!!,
                dateIso = dateIso!!,
                startMin = startMin!!,
                endMin = endMin!!,
                room = roomText.trim().takeIf { it.isNotEmpty() },
                note = noteText.trim().takeIf { it.isNotEmpty() },
                cancelled = cancelled,
            )
        } else {
            null
        }
        return EventValidation(draft = draft, errors = errors)
    }

    /**
     * Baut den Termin. Beim Ändern bleiben alle übrigen Felder (z. B. `topicId`, `reminders`, `extras`)
     * des bestehenden Termins erhalten; `cancelled` kommt wie im Web aus dem Formular (true/false).
     * Beim Anlegen wird nur `id` neu vergeben; ohne Ausfall bleibt `cancelled` leer.
     */
    fun buildEvent(existing: Event?, draft: EventDraft, newId: String = newEventId()): Event {
        if (existing != null) {
            return existing.copy(
                name = draft.subject,
                date = draft.dateIso,
                start = draft.startMin,
                end = draft.endMin,
                room = draft.room,
                desc = draft.note,
                cancelled = if (draft.cancelled) true else false,
            )
        }
        return Event(
            id = newId,
            name = draft.subject,
            date = draft.dateIso,
            start = draft.startMin,
            end = draft.endMin,
            room = draft.room,
            desc = draft.note,
            cancelled = if (draft.cancelled) true else null,
        )
    }

    fun newEventId(): String = "evt-${UUID.randomUUID()}"

    /**
     * Prüft die Eingaben für „Ausfall eintragen“ wie im Dialog der Web-App: Von/Bis (leer = Tag des
     * Termins), umgekehrte Reihenfolge wird getauscht, Ersatztermin nur bei „Fällt aus“ und optional.
     */
    fun validateCancelRange(
        event: Event,
        cancel: Boolean,
        vonText: String,
        bisText: String,
        ersatzDatumText: String,
        ersatzUhrzeitText: String,
    ): CancelRangeValidation {
        val vonRaw = vonText.trim().ifEmpty { event.date }
        val bisRaw = bisText.trim().ifEmpty { vonRaw }
        val vonIso = parseDate(vonRaw)
        val bisIso = parseDate(bisRaw)
        var ersatzDatum: String? = null
        var ersatzUhrzeit: Int? = null
        val ersatzDatumError = cancel && ersatzDatumText.isNotBlank() &&
            parseDate(ersatzDatumText).also { ersatzDatum = it } == null
        val ersatzUhrzeitError = cancel && ersatzUhrzeitText.isNotBlank() &&
            parseTime(ersatzUhrzeitText).also { ersatzUhrzeit = it } == null
        val errors = CancelRangeErrors(
            von = vonIso == null,
            bis = bisIso == null,
            ersatzDatum = ersatzDatumError,
            ersatzUhrzeit = ersatzUhrzeitError,
        )
        if (errors.hasErrors) return CancelRangeValidation(draft = null, errors = errors)
        val first = vonIso!!
        val last = bisIso!!
        val (von, bis) = if (last < first) last to first else first to last
        return CancelRangeValidation(
            draft = CancelRangeEdit(
                cancel = cancel,
                vonIso = von,
                bisIso = bis,
                ersatzDatumIso = ersatzDatum,
                ersatzUhrzeitMin = ersatzUhrzeit,
            ),
            errors = errors,
        )
    }
}
