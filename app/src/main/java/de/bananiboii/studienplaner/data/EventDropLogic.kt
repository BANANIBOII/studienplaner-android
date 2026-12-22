package de.bananiboii.studienplaner.data

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

/** Art des Ablegens eines Termins im Stundenplan wie `evdrop` der Web-App. */
enum class DropMode { MOVE, SERIES, COPY }

/**
 * Reine Logik für „Termine verschieben oder kopieren“ (`planEdit` der Web-App):
 * Uhrzeit auf 15 Minuten runden, spätere Termine derselben Reihe finden und anwenden.
 */
object EventDropLogic {
    const val STEP_MIN = 15

    /** Runde Minuten aus der Höhe im Raster (`yPx` ab Rasteranfang, `hourHeightPx` pro Stunde). */
    fun dropMinute(yPx: Float, hourHeightPx: Float, startMin: Int, endMin: Int): Int {
        val maxStart = maxOf(startMin, endMin - STEP_MIN)
        if (hourHeightPx <= 0f) return startMin.coerceIn(startMin, maxStart)
        val raw = startMin + (yPx / hourHeightPx) * 60f
        val rounded = (raw / STEP_MIN).roundToInt() * STEP_MIN
        return rounded.coerceIn(startMin, maxStart)
    }

    /** Spätere Termine derselben Reihe wie `seriesOf`: gleicher Name, Start, Ende und Wochentag, späteres Datum. */
    fun seriesOf(events: List<Event>, event: Event): List<Event> {
        val weekday = weekdayOf(event.date) ?: return emptyList()
        return events.filter { other ->
            other !== event &&
                other.id != event.id &&
                other.name == event.name &&
                other.start == event.start &&
                other.end == event.end &&
                other.date > event.date &&
                weekdayOf(other.date) == weekday
        }
    }

    /**
     * Wendet das Ablegen an wie `evdrop` im Web: `move` ändert nur diesen Termin, `series` verschiebt
     * ihn und alle späteren Termine der Reihe um die Tagesdifferenz, `copy` legt eine Kopie mit neuer
     * `id`, neuem Datum und gleicher Dauer an. Gibt dieselbe Liste zurück, wenn nichts geändert wird.
     */
    fun apply(
        events: List<Event>,
        eventId: String,
        dateIso: String,
        startMin: Int,
        mode: DropMode,
        newId: String,
    ): List<Event> {
        val event = events.firstOrNull { it.id == eventId } ?: return events
        if (weekdayOf(dateIso) == null) return events
        val duration = event.end - event.start
        val end = startMin + duration
        return when (mode) {
            DropMode.COPY -> events + event.copy(id = newId, date = dateIso, start = startMin, end = end)
            DropMode.MOVE -> events.map { if (it.id == eventId) it.copy(date = dateIso, start = startMin, end = end) else it }
            DropMode.SERIES -> {
                val shift = daysBetween(event.date, dateIso) ?: 0
                val later = seriesOf(events, event).map { it.id }.toSet()
                events.map { other ->
                    when {
                        other.id == eventId -> other.copy(date = dateIso, start = startMin, end = end)
                        other.id in later -> {
                            val movedDate = addDays(other.date, shift) ?: other.date
                            other.copy(date = movedDate, start = startMin, end = end)
                        }
                        else -> other
                    }
                }
            }
        }
    }

    /** Text des Ziels wie im Dialog der Web-App: `22.12.2026 · 09:30 Uhr`. */
    fun targetLabel(dateIso: String, startMin: Int): String {
        val parts = dateIso.split("-")
        if (parts.size != 3) return "${formatTime(startMin)} Uhr"
        val year = parts[0].toIntOrNull() ?: return "${formatTime(startMin)} Uhr"
        val month = parts[1].toIntOrNull() ?: return "${formatTime(startMin)} Uhr"
        val day = parts[2].toIntOrNull() ?: return "${formatTime(startMin)} Uhr"
        return String.format(Locale.US, "%d.%d.%d · %s Uhr", day, month, year, formatTime(startMin))
    }

    fun formatTime(minutes: Int): String {
        val clamped = minutes.coerceIn(0, 24 * 60)
        return String.format(Locale.US, "%02d:%02d", clamped / 60, clamped % 60)
    }

    private fun weekdayOf(iso: String): Int? = parseUtc(iso)?.get(Calendar.DAY_OF_WEEK)

    private fun daysBetween(fromIso: String, toIso: String): Int? {
        val from = parseUtc(fromIso) ?: return null
        val to = parseUtc(toIso) ?: return null
        return ((to.timeInMillis - from.timeInMillis) / 86_400_000L).toInt()
    }

    private fun addDays(iso: String, days: Int): String? {
        val calendar = parseUtc(iso) ?: return null
        calendar.add(Calendar.DAY_OF_MONTH, days)
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.DAY_OF_MONTH),
        )
    }

    private fun parseUtc(iso: String): Calendar? {
        if (!Regex("""\d{4}-\d{2}-\d{2}""").matches(iso)) return null
        val format = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US)
        format.isLenient = false
        format.timeZone = TimeZone.getTimeZone("UTC")
        return try {
            val date = format.parse(iso) ?: return null
            Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US).apply { timeInMillis = date.time }
        } catch (_: Exception) {
            null
        }
    }
}
