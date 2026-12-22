package de.bananiboii.studienplaner.ui.calendar

import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.events.EventEditLogic
import de.bananiboii.studienplaner.ui.week.WeekLogic
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class CalendarEntryKind { EVENT, TODO, ABGABE, KLAUSUR }

data class CalendarEntry(
    val id: String,
    val kind: CalendarEntryKind,
    val title: String,
    val timeLabel: String?,
    val timeMinutes: Int?,
    val subtitle: String?,
    val done: Boolean = false,
    val cancelled: Boolean = false,
)

data class CalendarDay(
    val iso: String,
    val dayOfMonth: Int,
    val weekdayIndex: Int,
    val isToday: Boolean,
    val markers: List<CalendarEntryKind>,
    val entryCount: Int,
)

data class CalendarMonth(
    val year: Int,
    val month: Int,
    val label: String,
    val weeks: List<List<CalendarDay?>>,
    val days: List<CalendarDay>,
) {
    val hasEntries: Boolean get() = days.any { it.entryCount > 0 }
}

/**
 * Reine Rechenlogik für die Monatsansicht: Monatsraster (Montag zuerst), Einträge je Tag aus
 * Terminen und Aufgaben (To-Do, Abgabe, Klausur), Markierungen je Art und Sortierung.
 */
object CalendarLogic {

    private val ENTRY_ORDER = compareBy<CalendarEntry> { it.timeMinutes ?: Int.MAX_VALUE }
        .thenBy { it.kind.ordinal }
        .thenBy { it.title.lowercase(Locale.GERMANY) }

    fun monthForOffset(
        todayMillis: Long,
        monthOffset: Int,
        data: UserData,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): CalendarMonth = monthForOffset(todayMillis, monthOffset, entriesByDate(data), timeZone)

    fun monthForOffset(
        todayMillis: Long,
        monthOffset: Int,
        entriesByDate: Map<String, List<CalendarEntry>>,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): CalendarMonth {
        val todayIso = WeekLogic.isoDate(todayMillis, timeZone)
        val monthCal = Calendar.getInstance(timeZone, Locale.GERMANY).apply {
            timeInMillis = todayMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, monthOffset)
        }
        val year = monthCal.get(Calendar.YEAR)
        val month = monthCal.get(Calendar.MONTH) + 1
        val daysInMonth = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val firstWeekdayIndex = (monthCal.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
        val days = (1..daysInMonth).map { day ->
            val iso = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
            val entries = entriesByDate[iso].orEmpty()
            // Ausgefallene Termine zählen wie im Web nicht als Markierung oder Eintrag im Monat.
            val visible = entries.filterNot { it.cancelled }
            CalendarDay(
                iso = iso,
                dayOfMonth = day,
                weekdayIndex = (firstWeekdayIndex + day - 1) % 7,
                isToday = iso == todayIso,
                markers = CalendarEntryKind.entries.filter { kind -> visible.any { it.kind == kind } },
                entryCount = visible.size,
            )
        }
        val cells: List<CalendarDay?> = List(firstWeekdayIndex) { null } + days
        val weeks = cells.chunked(7).map { row ->
            if (row.size == 7) row else row + List(7 - row.size) { null }
        }
        val labelFormat = SimpleDateFormat("MMMM yyyy", Locale.GERMANY).apply {
            this.timeZone = timeZone
        }
        return CalendarMonth(
            year = year,
            month = month,
            label = labelFormat.format(Date(monthCal.timeInMillis)),
            weeks = weeks,
            days = days,
        )
    }

    fun entriesByDate(data: UserData): Map<String, List<CalendarEntry>> {
        val out = LinkedHashMap<String, MutableList<CalendarEntry>>()
        data.events.forEach { event ->
            val iso = EventEditLogic.parseDate(event.date) ?: return@forEach
            val hasTime = event.end > event.start
            out.getOrPut(iso) { mutableListOf() }.add(
                CalendarEntry(
                    id = event.id,
                    kind = CalendarEntryKind.EVENT,
                    title = event.name.trim().ifEmpty { "Ohne Titel" },
                    timeLabel = if (hasTime) {
                        "${WeekLogic.formatTime(event.start)}–${WeekLogic.formatTime(event.end)}"
                    } else {
                        null
                    },
                    timeMinutes = if (hasTime) event.start else null,
                    subtitle = event.room?.trim()?.takeIf { it.isNotEmpty() },
                    cancelled = event.cancelled == true,
                ),
            )
        }
        data.todos.forEach { todo ->
            val rawEnd = todo.endDate?.trim()?.takeIf { it.isNotEmpty() }
            val iso = rawEnd?.let { EventEditLogic.parseDate(it) }
                ?: EventEditLogic.parseDate(todo.date.orEmpty())
                ?: return@forEach
            val rawTime = todo.time?.trim()?.takeIf { it.isNotEmpty() }
            val parsedTime = rawTime?.let { EventEditLogic.parseTime(it) }
            val timeLabel = rawTime?.let { raw ->
                parsedTime?.let { EventEditLogic.formatTimeForInput(it) } ?: raw
            }
            out.getOrPut(iso) { mutableListOf() }.add(
                CalendarEntry(
                    id = todo.id,
                    kind = todoKind(todo.type),
                    title = todo.title.trim().ifEmpty { "Ohne Titel" },
                    timeLabel = timeLabel,
                    timeMinutes = parsedTime,
                    subtitle = todo.module?.trim()?.takeIf { it.isNotEmpty() },
                    done = todo.done,
                ),
            )
        }
        return out.mapValues { (_, entries) -> entries.sortedWith(ENTRY_ORDER) }
    }

    fun entriesForDay(data: UserData, iso: String): List<CalendarEntry> {
        val canonical = EventEditLogic.parseDate(iso) ?: return emptyList()
        return entriesByDate(data)[canonical].orEmpty()
    }

    fun dayLabel(iso: String): String {
        val canonical = EventEditLogic.parseDate(iso) ?: return iso
        val parts = canonical.split("-")
        val year = parts[0].toIntOrNull() ?: return iso
        val month = parts[1].toIntOrNull() ?: return iso
        val day = parts[2].toIntOrNull() ?: return iso
        val cal = Calendar.getInstance(Locale.GERMANY).apply {
            clear()
            set(year, month - 1, day, 12, 0, 0)
        }
        return SimpleDateFormat("EEEE, d. MMMM yyyy", Locale.GERMANY).format(cal.time)
    }

    private fun todoKind(type: String?): CalendarEntryKind = when (type?.trim()?.lowercase(Locale.ROOT)) {
        "abgabe" -> CalendarEntryKind.ABGABE
        "klausur" -> CalendarEntryKind.KLAUSUR
        else -> CalendarEntryKind.TODO
    }
}
