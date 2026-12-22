package de.bananiboii.studienplaner.reminders

import de.bananiboii.studienplaner.data.UserData
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/**
 * Reine Planung der lokalen Erinnerungen (ohne Android-Klassen).
 *
 * Standard: Erinnerung am Tag davor und am Tag selbst, jeweils zur gewählten Uhrzeit (Standard 08:00).
 * Die Vorlaufzeit ist zusätzlich: aus, am Vortag oder eine Stunde vor Beginn.
 * Abgehakte Aufgaben, vergangene und abgesagte Termine erzeugen keine Erinnerung.
 */
object ReminderLogic {
    const val PLAN_ID_BASE = 1_000
    const val TEST_REMINDER_ID = 990_001
    const val TEST_DELAY_MS = 60_000L
    private const val MINUTES_PER_DAY = 24 * 60
    private const val ONE_HOUR_MS = 60L * 60L * 1_000L
    private val ISO_DATE = Regex("""\d{4}-\d{2}-\d{2}""")
    private val CLOCK = Regex("""^(\d{1,2})[:.](\d{2})$""")

    private data class Candidate(
        val triggerAtMillis: Long,
        val title: String,
        val text: String,
    )

    fun buildPlan(
        data: UserData,
        settings: ReminderSettings,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): List<PlannedReminder> {
        if (!settings.enabled) return emptyList()
        val clockMinutes = settings.timeMinutes.coerceIn(0, MINUTES_PER_DAY - 1)
        val candidates = ArrayList<Candidate>()

        data.events.forEach { event ->
            if (event.cancelled == true) return@forEach
            val dateIso = normalizeIsoDate(event.date) ?: return@forEach
            if (event.start !in 0 until MINUTES_PER_DAY) return@forEach
            if (event.end !in 1..MINUTES_PER_DAY || event.end <= event.start) return@forEach
            val startMillis = localMillis(dateIso, event.start, 0, timeZone) ?: return@forEach
            val endMillis = localMillis(dateIso, event.end, 0, timeZone) ?: return@forEach
            if (endMillis <= nowMillis) return@forEach

            val name = event.name.trim().ifEmpty { "Termin" }
            val startLabel = formatClock(event.start)
            val room = event.room?.trim()?.takeIf { it.isNotEmpty() }
            val roomSuffix = if (room != null) ", Raum $room" else ""
            val text = "Termin um $startLabel Uhr$roomSuffix"

            val dayOf = localMillis(dateIso, clockMinutes, 0, timeZone)
            if (dayOf != null && dayOf > nowMillis && dayOf < endMillis) {
                candidates.add(Candidate(dayOf, "Heute: $name", text))
            }

            when (settings.lead) {
                ReminderLead.OFF -> Unit
                ReminderLead.DAY_BEFORE -> {
                    val dayBefore = localMillis(dateIso, clockMinutes, -1, timeZone)
                    if (dayBefore != null && dayBefore > nowMillis) {
                        candidates.add(Candidate(dayBefore, "Morgen: $name", text))
                    }
                }
                ReminderLead.ONE_HOUR_BEFORE -> {
                    val oneHourBefore = startMillis - ONE_HOUR_MS
                    if (oneHourBefore > nowMillis) {
                        candidates.add(Candidate(oneHourBefore, "Gleich: $name", "Beginnt um $startLabel Uhr$roomSuffix"))
                    }
                }
            }
        }

        data.todos.forEach { todo ->
            if (todo.done) return@forEach
            val rawDue = todo.endDate?.trim()?.takeIf { it.isNotEmpty() }
                ?: todo.date?.trim()?.takeIf { it.isNotEmpty() }
                ?: return@forEach
            val dueIso = normalizeIsoDate(rawDue) ?: return@forEach
            val title = todo.title.trim().ifEmpty { "Ohne Titel" }
            val typeLabel = taskTypeLabel(todo.type)
            val dueTime = parseClock(todo.time)
            val timeLabel = dueTime?.let { formatClock(it) }
            val text = if (timeLabel != null) "$typeLabel um $timeLabel Uhr" else typeLabel
            val dueMillis = dueTime?.let { localMillis(dueIso, it, 0, timeZone) }
            if (dueMillis != null && dueMillis <= nowMillis) return@forEach

            val dayOf = localMillis(dueIso, clockMinutes, 0, timeZone)
            if (dayOf != null && dayOf > nowMillis && (dueMillis == null || dayOf <= dueMillis)) {
                candidates.add(Candidate(dayOf, "Heute fällig: $title", text))
            }

            when (settings.lead) {
                ReminderLead.OFF -> Unit
                ReminderLead.DAY_BEFORE -> {
                    val dayBefore = localMillis(dueIso, clockMinutes, -1, timeZone)
                    if (dayBefore != null && dayBefore > nowMillis) {
                        candidates.add(Candidate(dayBefore, "Morgen fällig: $title", text))
                    }
                }
                ReminderLead.ONE_HOUR_BEFORE -> {
                    if (dueMillis != null) {
                        val oneHourBefore = dueMillis - ONE_HOUR_MS
                        if (oneHourBefore > nowMillis) {
                            candidates.add(Candidate(oneHourBefore, "Gleich fällig: $title", text))
                        }
                    }
                }
            }
        }

        return candidates
            .filter { it.triggerAtMillis > nowMillis }
            .sortedWith(
                compareBy<Candidate> { it.triggerAtMillis }
                    .thenBy { it.title }
                    .thenBy { it.text },
            )
            .mapIndexed { index, candidate ->
                PlannedReminder(
                    id = PLAN_ID_BASE + index,
                    triggerAtMillis = candidate.triggerAtMillis,
                    title = candidate.title,
                    text = candidate.text,
                )
            }
    }

    fun formatClock(minutes: Int): String {
        val clamped = minutes.coerceIn(0, MINUTES_PER_DAY - 1)
        return String.format(Locale.US, "%02d:%02d", clamped / 60, clamped % 60)
    }

    private fun normalizeIsoDate(raw: String?): String? {
        val text = raw?.trim().orEmpty()
        if (!ISO_DATE.matches(text)) return null
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            isLenient = false
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return try {
            format.parse(text)
            text
        } catch (_: Exception) {
            null
        }
    }

    private fun localMillis(
        dateIso: String,
        minutesOfDay: Int,
        dayOffset: Int,
        timeZone: TimeZone,
    ): Long? {
        val normalized = normalizeIsoDate(dateIso) ?: return null
        val parts = normalized.split("-")
        val year = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val day = parts[2].toIntOrNull() ?: return null
        val minutes = minutesOfDay.coerceIn(0, MINUTES_PER_DAY)
        val calendar = Calendar.getInstance(timeZone, Locale.GERMANY).apply {
            clear()
            set(year, month - 1, day, 0, 0, 0)
            add(Calendar.DAY_OF_MONTH, dayOffset + minutes / MINUTES_PER_DAY)
            set(Calendar.HOUR_OF_DAY, (minutes % MINUTES_PER_DAY) / 60)
            set(Calendar.MINUTE, minutes % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return calendar.timeInMillis
    }

    private fun parseClock(raw: String?): Int? {
        val match = CLOCK.matchEntire(raw?.trim().orEmpty()) ?: return null
        val hours = match.groupValues[1].toIntOrNull() ?: return null
        val minutes = match.groupValues[2].toIntOrNull() ?: return null
        if (hours !in 0..23 || minutes !in 0..59) return null
        return hours * 60 + minutes
    }

    private fun taskTypeLabel(type: String?): String = when (type?.trim()?.lowercase(Locale.ROOT)) {
        "abgabe" -> "Abgabe"
        "klausur" -> "Klausur"
        else -> "Aufgabe"
    }
}

/** Kleine JSON-Ablage für die geplanten Erinnerungen, damit sie einen Neustart überstehen. */
object ReminderPlanCodec {
    fun encode(plan: List<PlannedReminder>): String {
        val array = JsonArray(
            plan.map { reminder ->
                JsonObject(
                    mapOf(
                        "id" to JsonPrimitive(reminder.id),
                        "triggerAtMillis" to JsonPrimitive(reminder.triggerAtMillis),
                        "title" to JsonPrimitive(reminder.title),
                        "text" to JsonPrimitive(reminder.text),
                    ),
                )
            },
        )
        return array.toString()
    }

    fun decode(raw: String?): List<PlannedReminder> {
        if (raw.isNullOrBlank()) return emptyList()
        val array = try {
            Json.parseToJsonElement(raw) as? JsonArray
        } catch (_: Exception) {
            null
        } ?: return emptyList()
        return array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val id = (obj["id"] as? JsonPrimitive)?.intOrNull ?: return@mapNotNull null
            val triggerAtMillis = (obj["triggerAtMillis"] as? JsonPrimitive)?.longOrNull ?: return@mapNotNull null
            val title = (obj["title"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
            val text = (obj["text"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
            if (id == 0) return@mapNotNull null
            PlannedReminder(
                id = id,
                triggerAtMillis = triggerAtMillis,
                title = title,
                text = text,
            )
        }
    }
}
