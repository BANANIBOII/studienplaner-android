package de.bananiboii.studienplaner.reminders

import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.Todo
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
 * Dazu kommen die Web-Einstellungen aus `settings.notify`: Modul-Erinnerungen (an/aus und
 * Vorwarnzeit je Modul) und Fristen am Morgen (offene Aufgaben der Woche).
 * Abgehakte Aufgaben, vergangene und abgesagte Termine erzeugen keine Erinnerung.
 */
object ReminderLogic {
    const val PLAN_ID_BASE = 1_000
    const val TEST_REMINDER_ID = 990_001
    const val TEST_DELAY_MS = 60_000L
    private const val MINUTES_PER_DAY = 24 * 60
    private const val ONE_MINUTE_MS = 60L * 1_000L
    private const val ONE_HOUR_MS = 60L * 60L * 1_000L
    private const val CUSTOM_HORIZON_DAYS = 30
    private const val BRIEFING_DAYS = 8
    const val MAX_PLANNED_REMINDERS = 80
    const val BRIEFING_TITLE = "Tagesbriefing"
    private val WEEKDAY_SHORT = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")
    private val WEEKDAY_LONG = listOf(
        "Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag",
    )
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
        val notify = NotifySettings.parse(data.settings.notify)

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

            // Modul-Erinnerung wie in der Web-App: vor dem Termin, wenn das Modul eingeschaltet ist.
            val moduleOn = notify.mods[event.name]?.on ?: NotifySettings.moduleDefaultOn(event.name, data)
            if (moduleOn) {
                val leadMin = notify.moduleEffectiveLead(event.name)
                val duplicateHour = settings.lead == ReminderLead.ONE_HOUR_BEFORE && leadMin == 60
                val moduleTrigger = startMillis - leadMin * ONE_MINUTE_MS
                if (!duplicateHour && moduleTrigger > nowMillis) {
                    val dozent = event.dozent?.trim()?.takeIf { it.isNotEmpty() }
                    val moduleText = buildString {
                        append("Beginnt um $startLabel Uhr")
                        if (room != null) append(", Raum $room")
                        if (dozent != null) append(", $dozent")
                    }
                    val moduleTitle = if (leadMin <= 0) "Jetzt: $name" else "In $leadMin Min: $name"
                    candidates.add(Candidate(moduleTrigger, moduleTitle, moduleText))
                }
            }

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

        if (notify.fristenOn) {
            addFristenCandidates(notify.fristenTimeMinutes, data, nowMillis, timeZone, candidates)
        }
        addEventReminderCandidates(data, nowMillis, timeZone, candidates)
        addCustomCandidates(notify.custom, nowMillis, timeZone, candidates)
        addBriefingCandidates(notify.briefing, data, nowMillis, timeZone, candidates)

        return candidates
            .map { candidate ->
                candidate.copy(
                    triggerAtMillis = adjustForQuiet(candidate.triggerAtMillis, notify.quiet, timeZone),
                )
            }
            .filter { it.triggerAtMillis > nowMillis }
            .sortedWith(
                compareBy<Candidate> { it.triggerAtMillis }
                    .thenBy { it.title }
                    .thenBy { it.text },
            )
            .take(MAX_PLANNED_REMINDERS)
            .mapIndexed { index, candidate ->
                PlannedReminder(
                    id = PLAN_ID_BASE + index,
                    triggerAtMillis = candidate.triggerAtMillis,
                    title = candidate.title,
                    text = candidate.text,
                )
            }
    }

    /**
     * Verschiebt einen Zeitpunkt aus der Ruhezeit (`settings.notify.quiet`) an deren Ende.
     * Die Ruhezeit darf über Mitternacht gehen (z. B. 22:00 bis 07:00).
     */
    fun adjustForQuiet(triggerAtMillis: Long, quiet: QuietSettings, timeZone: TimeZone): Long {
        if (!quiet.on) return triggerAtMillis
        val from = quiet.fromMinutes.coerceIn(0, MINUTES_PER_DAY - 1)
        val to = quiet.toMinutes.coerceIn(0, MINUTES_PER_DAY - 1)
        if (from == to) return triggerAtMillis
        val cal = Calendar.getInstance(timeZone, Locale.GERMANY).apply { timeInMillis = triggerAtMillis }
        val minute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val inQuiet = if (from < to) {
            minute in from until to
        } else {
            minute >= from || minute < to
        }
        if (!inQuiet) return triggerAtMillis
        val target = (cal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, to / 60)
            set(Calendar.MINUTE, to % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (from > to && minute >= from) target.add(Calendar.DAY_OF_MONTH, 1)
        return target.timeInMillis
    }

    /** Eigene Erinnerungen vor Terminen (`ev.reminders`) mit den Regeln der Web-App. */
    private fun addEventReminderCandidates(
        data: UserData,
        nowMillis: Long,
        timeZone: TimeZone,
        candidates: MutableList<Candidate>,
    ) {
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
            val dozent = event.dozent?.trim()?.takeIf { it.isNotEmpty() }
            val fallbackText = buildString {
                append("Beginnt um $startLabel Uhr")
                if (room != null) append(", Raum $room")
                if (dozent != null) append(", $dozent")
            }
            EventReminderLogic.effectiveRules(data.events, event).forEach { effective ->
                val rule = effective.reminder
                if (rule.on == false) return@forEach
                if (effective.source.cancelled == true) return@forEach
                val before = (rule.before ?: EventReminderLogic.DEFAULT_BEFORE_MINUTES)
                    .coerceIn(0, EventReminderLogic.MAX_BEFORE_MINUTES)
                val trigger = startMillis - before * ONE_MINUTE_MS
                if (trigger <= nowMillis) return@forEach
                val title = rule.title?.trim()?.takeIf { it.isNotEmpty() } ?: name
                val text = rule.body?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackText
                candidates.add(Candidate(trigger, title, text))
            }
        }
    }

    /** Feste Erinnerungen aus `settings.notify.custom` (einmalig oder wöchentlich). */
    private fun addCustomCandidates(
        custom: List<CustomReminder>,
        nowMillis: Long,
        timeZone: TimeZone,
        candidates: MutableList<Candidate>,
    ) {
        val base = startOfDay(nowMillis, timeZone)
        custom.forEach { reminder ->
            if (!reminder.on || reminder.briefing) return@forEach
            val time = reminder.timeMinutes.coerceIn(0, MINUTES_PER_DAY - 1)
            val title = reminder.title.trim().ifEmpty { "Erinnerung" }
            val text = reminder.body.trim().ifEmpty { "Erinnerung um ${formatClock(time)} Uhr" }
            val kw = reminder.kw?.trim()?.lowercase(Locale.ROOT)
            val dateIso = reminder.date?.let { normalizeIsoDate(it) }
            if (!reminder.date.isNullOrBlank()) {
                val dueIso = dateIso ?: return@forEach
                if (!kwMatchesWeek(kw, dueIso)) return@forEach
                val trigger = localMillis(dueIso, time, 0, timeZone) ?: return@forEach
                if (trigger > nowMillis) candidates.add(Candidate(trigger, title, text))
                return@forEach
            }
            if (reminder.days.isEmpty()) return@forEach
            for (offset in 0..CUSTOM_HORIZON_DAYS) {
                val day = (base.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, offset) }
                val dayIso = isoOf(day)
                val jsDay = day.get(Calendar.DAY_OF_WEEK) - 1
                if (jsDay !in reminder.days) continue
                if (!kwMatchesWeek(kw, dayIso)) continue
                val trigger = localMillis(dayIso, time, 0, timeZone) ?: continue
                if (trigger > nowMillis) candidates.add(Candidate(trigger, title, text))
            }
        }
    }

    private fun kwMatchesWeek(kw: String?, dateIso: String): Boolean {
        if (kw != "even" && kw != "odd") return true
        val parity = EventReminderLogic.isoWeekParity(dateIso) ?: return false
        return if (kw == "even") parity == 0 else parity == 1
    }

    /** Tägliches Briefing (`settings.notify.briefing`): Termine, Aufgaben, Überfälliges, nächste Klausur. */
    private fun addBriefingCandidates(
        briefing: BriefingSettings,
        data: UserData,
        nowMillis: Long,
        timeZone: TimeZone,
        candidates: MutableList<Candidate>,
    ) {
        if (!briefing.on) return
        val time = briefing.timeMinutes.coerceIn(0, MINUTES_PER_DAY - 1)
        val base = startOfDay(nowMillis, timeZone)
        for (offset in 0..BRIEFING_DAYS) {
            val day = (base.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, offset) }
            val dayIso = isoOf(day)
            val trigger = localMillis(dayIso, time, 0, timeZone) ?: continue
            if (trigger <= nowMillis) continue
            candidates.add(Candidate(trigger, BRIEFING_TITLE, briefingBody(data, dayIso)))
        }
    }

    /** Text des Tagesbriefings wie `briefingBody` der Web-App (Termine, Aufgaben, Überfälliges, Klausur). */
    fun briefingBody(data: UserData, dayIso: String): String {
        val normalized = normalizeIsoDate(dayIso) ?: return ""
        val cal = isoCalendar(normalized) ?: return ""
        val weekdayIndex = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
        val parts = ArrayList<String>()
        parts.add("${WEEKDAY_LONG[weekdayIndex]}, ${germanDate(normalized)}")

        val events = data.events
            .filter { it.date == normalized && it.cancelled != true }
            .sortedWith(compareBy<Event> { it.start }.thenBy { it.name })
        if (events.isEmpty()) {
            parts.add("Keine Termine")
        } else {
            val first = events.first()
            val firstText = if (first.start in 0 until MINUTES_PER_DAY) {
                " ab ${formatClock(first.start)} ${first.name.trim()}"
            } else {
                ""
            }
            parts.add("${events.size} ${if (events.size == 1) "Termin" else "Termine"}$firstText")
        }

        val open = data.todos.filter { !it.done }.mapNotNull { todo ->
            val rawDue = todo.endDate?.trim()?.takeIf { it.isNotEmpty() }
                ?: todo.date?.trim()?.takeIf { it.isNotEmpty() }
                ?: return@mapNotNull null
            val due = normalizeIsoDate(rawDue) ?: return@mapNotNull null
            todo to due
        }
        val todayTasks = open.filter { it.second == normalized }
        parts.add(
            if (todayTasks.isEmpty()) {
                "Keine Aufgaben"
            } else {
                "${todayTasks.size} ${if (todayTasks.size == 1) "Aufgabe" else "Aufgaben"} offen"
            },
        )
        val overdue = open.count { it.second < normalized }
        if (overdue > 0) parts.add("$overdue überfällig")

        val exam = open
            .filter { it.first.type?.trim()?.lowercase(Locale.ROOT) == "klausur" && it.second >= normalized }
            .sortedWith(compareBy<Pair<Todo, String>> { it.second }.thenBy { it.first.title })
            .firstOrNull()
        if (exam != null) {
            val days = daysBetween(normalized, exam.second)
            val label = when (days) {
                0 -> "heute"
                1 -> "morgen"
                else -> "in $days Tagen"
            }
            val examTitle = exam.first.title.trim().ifEmpty { "Klausur" }
            parts.add("$examTitle: $label")
        }
        return parts.joinToString(" · ").take(300)
    }

    private fun germanDate(iso: String): String {
        val parts = iso.split("-")
        return "${parts[2]}.${parts[1]}.${parts[0]}"
    }

    private fun daysBetween(fromIso: String, toIso: String): Int {
        val from = isoCalendar(fromIso) ?: return 0
        val to = isoCalendar(toIso) ?: return 0
        val diff = to.timeInMillis - from.timeInMillis
        return Math.round(diff / (24.0 * 60.0 * 60.0 * 1000.0)).toInt().coerceAtLeast(0)
    }

    private fun startOfDay(nowMillis: Long, timeZone: TimeZone): Calendar =
        Calendar.getInstance(timeZone, Locale.GERMANY).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

    private data class FristenItem(val dueIso: String, val title: String)

    /** Fristen am Morgen: jeden Tag die offenen Aufgaben bis zum Ende der jeweiligen Woche. */
    private fun addFristenCandidates(
        fristenMinutes: Int,
        data: UserData,
        nowMillis: Long,
        timeZone: TimeZone,
        candidates: MutableList<Candidate>,
    ) {
        val open = data.todos.mapNotNull { todo ->
            if (todo.done) return@mapNotNull null
            val rawDue = todo.endDate?.trim()?.takeIf { it.isNotEmpty() }
                ?: todo.date?.trim()?.takeIf { it.isNotEmpty() }
                ?: return@mapNotNull null
            val dueIso = normalizeIsoDate(rawDue) ?: return@mapNotNull null
            FristenItem(dueIso, todo.title.trim().ifEmpty { "Ohne Titel" })
        }.sortedWith(compareBy<FristenItem> { it.dueIso }.thenBy { it.title })
        if (open.isEmpty()) return

        val time = fristenMinutes.coerceIn(0, MINUTES_PER_DAY - 1)
        val base = startOfDay(nowMillis, timeZone)
        for (offset in 0..7) {
            val day = (base.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, offset) }
            val dayIso = isoOf(day)
            val trigger = localMillis(dayIso, time, 0, timeZone) ?: continue
            if (trigger <= nowMillis) continue
            val weekday = (day.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
            val sunday = (day.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 6 - weekday) }
            val sundayIso = isoOf(sunday)
            val due = open.filter { it.dueIso >= dayIso && it.dueIso <= sundayIso }
            if (due.isEmpty()) continue
            val shown = due.take(4).joinToString(" · ") { item ->
                "${item.title} (${shortDueLabel(item.dueIso, dayIso)})"
            }
            val text = if (due.size > 4) "$shown · +${due.size - 4} weitere" else shown
            candidates.add(Candidate(trigger, "Fristen diese Woche", text))
        }
    }

    private fun isoOf(calendar: Calendar): String = String.format(
        Locale.US,
        "%04d-%02d-%02d",
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH) + 1,
        calendar.get(Calendar.DAY_OF_MONTH),
    )

    private fun shortDueLabel(dueIso: String, dayIso: String): String {
        if (dueIso == dayIso) return "heute"
        val dayCal = isoCalendar(dayIso) ?: return dueIso
        val tomorrow = (dayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }
        if (dueIso == isoOf(tomorrow)) return "morgen"
        val dueCal = isoCalendar(dueIso) ?: return dueIso
        val weekday = (dueCal.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
        val parts = dueIso.split("-")
        return "${WEEKDAY_SHORT[weekday]} ${parts[2]}.${parts[1]}."
    }

    private fun isoCalendar(iso: String): Calendar? {
        val parts = iso.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val month = parts.getOrNull(1)?.toIntOrNull() ?: return null
        val day = parts.getOrNull(2)?.toIntOrNull() ?: return null
        return Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.GERMANY).apply {
            clear()
            set(year, month - 1, day, 12, 0, 0)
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
