package de.bananiboii.studienplaner.ui.today

import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.PlanColors
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.week.WeekLogic
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class DueGroup { TODO, ABGABE, KLAUSUR }

data class TodayEvent(
    val id: String,
    val title: String,
    val timeLabel: String,
    val startMin: Int,
    val endMin: Int,
    val room: String?,
    val colorArgb: Long,
    val cancelled: Boolean,
    val isNext: Boolean,
    val isNow: Boolean,
    val isPast: Boolean,
)

data class DueTask(
    val id: String,
    val title: String,
    val group: DueGroup,
    val dueIso: String,
    val dueLabel: String,
    val time: String?,
    val module: String?,
    val moduleColorArgb: Long?,
    val done: Boolean,
)

data class DueTaskSection(
    val group: DueGroup,
    val colorArgb: Long,
    val tasks: List<DueTask>,
)

data class TodayOverview(
    val dateLabel: String,
    val events: List<TodayEvent>,
    val nextEvent: TodayEvent?,
    val taskSections: List<DueTaskSection>,
    val hasTasks: Boolean,
)

/**
 * Reine Rechenlogik für den Heute-Bildschirm: Termine des Tages in zeitlicher Reihenfolge,
 * nächster Termin, fällige Aufgaben der nächsten Tage (To-Do, Abgabe, Klausur).
 * Erledigte Aufgaben im Zeitraum bleiben sichtbar, damit sie in „Heute“ wieder geöffnet werden können.
 */
object TodayLogic {
    const val DUE_HORIZON_DAYS = 14
    const val SECTION_NOW = "now"
    const val SECTION_EVENTS = "events"
    const val SECTION_TASKS = "tasks"
    val DASH_SECTIONS = listOf(SECTION_NOW, SECTION_EVENTS, SECTION_TASKS)

    /** Reihenfolge der Dashboard-Abschnitte wie `dashOrder` der Web-App: bekannte zuerst, fehlende hinten. */
    fun dashSectionOrder(raw: List<String>): List<String> {
        val known = raw.filter { it in DASH_SECTIONS }.distinct()
        return known + DASH_SECTIONS.filter { it !in known }
    }

    private const val DEFAULT_TODO_COLOR = 0xFF60A5FAL
    private const val DEFAULT_ABGABE_COLOR = 0xFFF59E0BL
    private const val DEFAULT_KLAUSUR_COLOR = 0xFFF43F5EL

    fun overview(
        data: UserData,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
        horizonDays: Int = DUE_HORIZON_DAYS,
    ): TodayOverview {
        val todayIso = WeekLogic.isoDate(nowMillis, timeZone)
        val nowCalendar = Calendar.getInstance(timeZone, Locale.GERMANY)
        nowCalendar.timeInMillis = nowMillis
        val nowMinutes = nowCalendar.get(Calendar.HOUR_OF_DAY) * 60 + nowCalendar.get(Calendar.MINUTE)

        val sortedEvents = data.events
            .filter { it.date == todayIso && it.end > it.start }
            .sortedWith(compareBy<Event> { it.start }.thenBy { it.end }.thenBy { it.name })
        val nextIndex = sortedEvents.indexOfFirst { it.cancelled != true && it.end > nowMinutes }
        val events = sortedEvents.mapIndexed { index, event ->
            val isNext = index == nextIndex
            TodayEvent(
                id = event.id,
                title = event.name.trim().ifEmpty { "Ohne Titel" },
                timeLabel = "${WeekLogic.formatTime(event.start)}–${WeekLogic.formatTime(event.end)}",
                startMin = event.start,
                endMin = event.end,
                room = event.room?.trim()?.takeIf { it.isNotEmpty() },
                colorArgb = WeekLogic.moduleColorArgb(event.name, data.modules),
                cancelled = event.cancelled == true,
                isNext = isNext,
                isNow = isNext && event.start <= nowMinutes,
                isPast = event.end <= nowMinutes,
            )
        }
        val nextEvent = events.firstOrNull { it.isNext }

        val tomorrowIso = WeekLogic.isoDate(WeekLogic.addDays(nowMillis, 1, timeZone), timeZone)
        val endIso = WeekLogic.isoDate(WeekLogic.addDays(nowMillis, horizonDays, timeZone), timeZone)
        val tasks = data.todos.mapNotNull { todo ->
            dueTask(
                todo = todo,
                todayIso = todayIso,
                tomorrowIso = tomorrowIso,
                endIso = endIso,
                data = data,
            )
        }
        val byGroup = tasks.groupBy { it.group }
        val sections = DueGroup.entries.map { group ->
            DueTaskSection(
                group = group,
                colorArgb = groupColor(data.settings.plan, group),
                tasks = byGroup[group].orEmpty().sortedWith(
                    compareBy<DueTask> { it.dueIso }
                        .thenBy { it.time ?: "99:99" }
                        .thenBy { it.title.lowercase(Locale.GERMANY) },
                ),
            )
        }

        return TodayOverview(
            dateLabel = formatDateLabel(nowMillis, timeZone),
            events = events,
            nextEvent = nextEvent,
            taskSections = sections,
            hasTasks = sections.any { it.tasks.isNotEmpty() },
        )
    }

    fun formatDateLabel(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val format = SimpleDateFormat("EEEE, d. MMMM yyyy", Locale.GERMANY)
        format.timeZone = timeZone
        return format.format(Date(millis))
    }

    fun groupColor(plan: PlanColors?, group: DueGroup): Long {
        val hex = when (group) {
            DueGroup.TODO -> plan?.todo ?: "#60a5fa"
            DueGroup.ABGABE -> plan?.abgabe ?: "#f59e0b"
            DueGroup.KLAUSUR -> plan?.klausur ?: "#f43f5e"
        }
        val fallback = when (group) {
            DueGroup.TODO -> DEFAULT_TODO_COLOR
            DueGroup.ABGABE -> DEFAULT_ABGABE_COLOR
            DueGroup.KLAUSUR -> DEFAULT_KLAUSUR_COLOR
        }
        return WeekLogic.parseColorArgb(hex) ?: fallback
    }

    private fun dueTask(
        todo: Todo,
        todayIso: String,
        tomorrowIso: String,
        endIso: String,
        data: UserData,
    ): DueTask? {
        val rawDue = todo.endDate?.trim()?.takeIf { it.isNotEmpty() }
            ?: todo.date?.trim()?.takeIf { it.isNotEmpty() }
            ?: return null
        val dueIso = normalizeIsoDate(rawDue) ?: return null
        if (dueIso < todayIso || dueIso > endIso) return null
        val module = todo.module?.trim()?.takeIf { it.isNotEmpty() }
        return DueTask(
            id = todo.id,
            title = todo.title.trim().ifEmpty { "Ohne Titel" },
            group = groupOf(todo.type),
            dueIso = dueIso,
            dueLabel = dueDateLabel(dueIso, todayIso, tomorrowIso),
            time = todo.time?.trim()?.takeIf { it.isNotEmpty() },
            module = module,
            moduleColorArgb = module?.let { WeekLogic.moduleColorArgb(it, data.modules) },
            done = todo.done,
        )
    }

    private fun groupOf(type: String?): DueGroup = when (type?.trim()?.lowercase(Locale.ROOT)) {
        "abgabe" -> DueGroup.ABGABE
        "klausur" -> DueGroup.KLAUSUR
        else -> DueGroup.TODO
    }

    private fun normalizeIsoDate(raw: String): String? {
        if (!Regex("\\d{4}-\\d{2}-\\d{2}").matches(raw)) return null
        parseIsoToCalendar(raw) ?: return null
        return raw
    }

    private fun parseIsoToCalendar(iso: String): Calendar? {
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        format.isLenient = false
        format.timeZone = TimeZone.getTimeZone("UTC")
        return try {
            val date = format.parse(iso) ?: return null
            Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.GERMANY).apply {
                timeInMillis = date.time
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun dueDateLabel(dueIso: String, todayIso: String, tomorrowIso: String): String {
        if (dueIso == todayIso) return "Heute"
        if (dueIso == tomorrowIso) return "Morgen"
        val calendar = parseIsoToCalendar(dueIso) ?: return dueIso
        val weekdayIndex = (calendar.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
        return String.format(
            Locale.US,
            "%s, %02d.%02d.",
            WeekLogic.WEEKDAY_SHORT[weekdayIndex],
            calendar.get(Calendar.DAY_OF_MONTH),
            calendar.get(Calendar.MONTH) + 1,
        )
    }
}
