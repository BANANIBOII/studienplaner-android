package de.bananiboii.studienplaner.reminders

import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.EventReminder
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlinx.serialization.json.JsonObject

/** Wiederholung einer Erinnerung am Termin wie in der Web-App (`repeat`). */
enum class ReminderRepeat(val value: String) {
    ONCE("once"),
    WEEKLY("weekly"),
    EVEN("even"),
    ODD("odd"),
    ;

    companion object {
        fun of(raw: String?): ReminderRepeat =
            entries.firstOrNull { it.value == raw?.trim()?.lowercase(Locale.ROOT) } ?: ONCE
    }
}

/** Eine Erinnerung, die für einen Termin gilt, mit ihrem Ursprungstermin. */
data class EffectiveEventReminder(
    val source: Event,
    val reminder: EventReminder,
    val own: Boolean,
)

/**
 * Regeln der Erinnerungen vor Terminen wie in der Web-App (`ruleApplies`/`effectiveRules`):
 * `once` gilt nur für den Termin selbst, `weekly` für alle späteren Termine derselben Reihe
 * (gleicher Name, gleiche Startzeit, gleicher Wochentag), `even`/`odd` zusätzlich nur in
 * geraden bzw. ungeraden Kalenderwochen (ISO).
 */
object EventReminderLogic {
    const val DEFAULT_BEFORE_MINUTES = 25
    const val MAX_BEFORE_MINUTES = 1440
    private val ISO_DATE = Regex("""\d{4}-\d{2}-\d{2}""")

    fun buildReminder(
        existing: EventReminder?,
        beforeMinutes: Int,
        title: String,
        body: String,
        repeat: ReminderRepeat,
        newId: String = newReminderId(),
    ): EventReminder = EventReminder(
        id = existing?.id?.takeIf { it.isNotBlank() } ?: newId,
        before = beforeMinutes.coerceIn(0, MAX_BEFORE_MINUTES),
        title = title.trim(),
        body = body.trim(),
        repeat = repeat.value,
        on = existing?.on ?: true,
        extras = existing?.extras ?: JsonObject(emptyMap()),
    )

    fun newReminderId(): String = "rem-${UUID.randomUUID()}"

    /** Gilt die Erinnerung von `src` (Regel `rule`) auch für den Termin `event`? */
    fun ruleApplies(src: Event, rule: EventReminder, event: Event): Boolean {
        if (event.name != src.name || event.start !in 0 until 24 * 60) return false
        val repeat = ReminderRepeat.of(rule.repeat)
        if (repeat == ReminderRepeat.ONCE) return event.id == src.id
        if (event.start != src.start || event.date < src.date) return false
        val srcDay = jsWeekday(src.date) ?: return false
        val evDay = jsWeekday(event.date) ?: return false
        if (evDay != srcDay) return false
        if (repeat == ReminderRepeat.WEEKLY) return true
        val parity = isoWeekParity(event.date) ?: return false
        return if (repeat == ReminderRepeat.EVEN) parity == 0 else parity == 1
    }

    /** Eigene und geerbte Erinnerungen eines Termins (wie `effectiveRules` im Web). */
    fun effectiveRules(events: List<Event>, event: Event): List<EffectiveEventReminder> {
        val out = ArrayList<EffectiveEventReminder>()
        events.forEach { src ->
            src.reminders.orEmpty().forEach { rule ->
                if (ruleApplies(src, rule, event)) {
                    out.add(EffectiveEventReminder(source = src, reminder = rule, own = src.id == event.id))
                }
            }
        }
        return out
    }

    /** Ersetzt oder ergänzt eine Erinnerung in der Liste anhand der `id`. */
    fun upsert(list: List<EventReminder>, reminder: EventReminder): List<EventReminder> {
        val exists = list.any { it.id == reminder.id }
        return if (exists) list.map { if (it.id == reminder.id) reminder else it } else list + reminder
    }

    fun remove(list: List<EventReminder>, reminderId: String): List<EventReminder> =
        list.filterNot { it.id == reminderId }

    fun setEnabled(list: List<EventReminder>, reminderId: String, on: Boolean): List<EventReminder> =
        list.map { if (it.id == reminderId) it.copy(on = on) else it }

    /** Wochentag wie in JavaScript: 0 = Sonntag … 6 = Samstag. */
    fun jsWeekday(dateIso: String): Int? = calendarOf(dateIso)?.let { it.get(Calendar.DAY_OF_WEEK) - 1 }

    /** Kalenderwoche (ISO) modulo 2: 0 = gerade, 1 = ungerade; `null` bei ungültigem Datum. */
    fun isoWeekParity(dateIso: String): Int? {
        val base = calendarOf(dateIso) ?: return null
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.GERMANY).apply {
            clear()
            set(
                base.get(Calendar.YEAR),
                base.get(Calendar.MONTH),
                base.get(Calendar.DAY_OF_MONTH),
                12,
                0,
                0,
            )
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
        }
        return cal.get(Calendar.WEEK_OF_YEAR) % 2
    }

    /** Normalisiert ein ISO-Datum (`JJJJ-MM-TT`); `null`, wenn es nicht gültig ist. */
    fun normalizeIsoDate(raw: String?): String? {
        val text = raw?.trim().orEmpty()
        if (!ISO_DATE.matches(text)) return null
        return if (calendarOf(text) != null) text else null
    }

    private fun calendarOf(dateIso: String): Calendar? {
        val text = dateIso.trim()
        if (!ISO_DATE.matches(text)) return null
        val parts = text.split("-")
        val year = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val day = parts[2].toIntOrNull() ?: return null
        if (month !in 1..12 || day !in 1..31) return null
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.GERMANY).apply {
            isLenient = false
            clear()
            set(year, month - 1, day, 12, 0, 0)
        }
        return try {
            cal.timeInMillis
            cal
        } catch (_: Exception) {
            null
        }
    }
}
