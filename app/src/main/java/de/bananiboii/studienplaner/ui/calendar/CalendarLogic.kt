package de.bananiboii.studienplaner.ui.calendar

import de.bananiboii.studienplaner.data.BreakEntry
import de.bananiboii.studienplaner.data.PlanOptions
import de.bananiboii.studienplaner.data.PlanSettings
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
    /** Farbe wie `colorOf`/`catColor` der Web-App: Modulfarbe oder `#64748b` beim Termin ohne Modul. */
    val colorArgb: Long = CalendarLogic.EVENT_FALLBACK_ARGB,
    /** Farbe des Modul-Tags bei Aufgaben (`colorOf(module)` der Web-App); `null` ohne Modul. */
    val subtitleColorArgb: Long? = null,
    /** Rohe Modulfarbe für die Termin-Punkte im Monat (`null` = Akzentfarbe wie `var(--accent)`). */
    val moduleColorArgb: Long? = null,
)

data class CalendarDay(
    val iso: String,
    val dayOfMonth: Int,
    val weekdayIndex: Int,
    val isToday: Boolean,
    val markers: List<CalendarEntryKind>,
    val entryCount: Int,
    /** Farbe je Markierung wie `calColor` der Web-App (erledigt → `done`-Farbe). */
    val markerColors: List<Long> = emptyList(),
    /** Bis zu drei Termin-Punkte wie `.mdots` der Web-App; `null` steht für `var(--accent)`. */
    val eventDotColors: List<Long?> = emptyList(),
    val inMonth: Boolean = true,
    /** Name der vorlesungsfreien Zeit aus `settings.breaks` (Web: `.mday.is-break`). */
    val breakName: String? = null,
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

/** Eine Kalenderwoche (Montag bis Sonntag) für den eingeklappten Kalender wie `cal.fold` im Web. */
data class CalendarWeek(
    val days: List<CalendarDay>,
    val label: String,
)

/**
 * Reine Rechenlogik für Monats- und Wochenansicht: Monatsraster (Montag zuerst), Einträge je Tag
 * aus Terminen und Aufgaben (To-Do, Abgabe, Klausur), Markierungen je Art, Farben wie in der
 * Web-App und Sortierung. Der eingeklappte Zustand zeigt die Woche des gewählten Tages.
 */
object CalendarLogic {

    const val EVENT_FALLBACK_ARGB = 0xFF64748BL
    private val SHORT_MONTHS = arrayOf(
        "Jan", "Feb", "Mär", "Apr", "Mai", "Jun", "Jul", "Aug", "Sep", "Okt", "Nov", "Dez",
    )

    private val ENTRY_ORDER = compareBy<CalendarEntry> { it.timeMinutes ?: Int.MAX_VALUE }
        .thenBy { it.kind.ordinal }
        .thenBy { it.title.lowercase(Locale.GERMANY) }

    fun monthForOffset(
        todayMillis: Long,
        monthOffset: Int,
        data: UserData,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): CalendarMonth = monthForOffset(
        todayMillis,
        monthOffset,
        entriesByDate(data),
        PlanSettings.read(data),
        timeZone,
        data.settings.breaks.orEmpty(),
    )

    fun monthForOffset(
        todayMillis: Long,
        monthOffset: Int,
        entriesByDate: Map<String, List<CalendarEntry>>,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): CalendarMonth = monthForOffset(
        todayMillis,
        monthOffset,
        entriesByDate,
        PlanOptions(),
        timeZone,
        emptyList(),
    )

    private fun monthForOffset(
        todayMillis: Long,
        monthOffset: Int,
        entriesByDate: Map<String, List<CalendarEntry>>,
        options: PlanOptions,
        timeZone: TimeZone,
        breaks: List<BreakEntry>,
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
            buildDay(
                iso = iso,
                dayOfMonth = day,
                weekdayIndex = (firstWeekdayIndex + day - 1) % 7,
                todayIso = todayIso,
                entries = entriesByDate[iso].orEmpty(),
                options = options,
                inMonth = true,
                breaks = breaks,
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

    /** Woche (Montag bis Sonntag) um `anchorIso` wie `calPageStart` der Web-App im eingeklappten Zustand. */
    fun weekForDate(
        anchorIso: String,
        todayMillis: Long,
        data: UserData,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): CalendarWeek = weekForDate(
        anchorIso,
        todayMillis,
        entriesByDate(data),
        PlanSettings.read(data),
        timeZone,
        data.settings.breaks.orEmpty(),
    )

    fun weekForDate(
        anchorIso: String,
        todayMillis: Long,
        entriesByDate: Map<String, List<CalendarEntry>>,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): CalendarWeek = weekForDate(
        anchorIso,
        todayMillis,
        entriesByDate,
        PlanOptions(),
        timeZone,
        emptyList(),
    )

    private fun weekForDate(
        anchorIso: String,
        todayMillis: Long,
        entriesByDate: Map<String, List<CalendarEntry>>,
        options: PlanOptions,
        timeZone: TimeZone,
        breaks: List<BreakEntry>,
    ): CalendarWeek {
        val todayIso = WeekLogic.isoDate(todayMillis, timeZone)
        val todayCal = parseIsoCalendar(todayIso)
        val anchorCal = parseIsoCalendar(anchorIso) ?: todayCal
        if (anchorCal == null) return CalendarWeek(emptyList(), "")
        val anchorYear = anchorCal.get(Calendar.YEAR)
        val anchorMonth = anchorCal.get(Calendar.MONTH)
        val monday = (anchorCal.clone() as Calendar).apply {
            val shift = (get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
            add(Calendar.DAY_OF_MONTH, -shift)
        }
        val days = (0 until 7).map { index ->
            val cal = (monday.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, index) }
            val year = cal.get(Calendar.YEAR)
            val month = cal.get(Calendar.MONTH) + 1
            val day = cal.get(Calendar.DAY_OF_MONTH)
            val iso = formatIso(year, month, day)
            buildDay(
                iso = iso,
                dayOfMonth = day,
                weekdayIndex = index,
                todayIso = todayIso,
                entries = entriesByDate[iso].orEmpty(),
                options = options,
                inMonth = year == anchorYear && month - 1 == anchorMonth,
                breaks = breaks,
            )
        }
        return CalendarWeek(days = days, label = weekLabel(days))
    }

    private fun buildDay(
        iso: String,
        dayOfMonth: Int,
        weekdayIndex: Int,
        todayIso: String,
        entries: List<CalendarEntry>,
        options: PlanOptions,
        inMonth: Boolean,
        breaks: List<BreakEntry>,
    ): CalendarDay {
        val breakName = breaks.firstOrNull { b ->
            val from = b.from.orEmpty()
            val to = b.to?.takeIf { it.isNotEmpty() } ?: from
            from.isNotEmpty() && from <= iso && iso <= to
        }?.name?.takeIf { it.isNotBlank() }
        // Ausgefallene Termine zählen wie im Web nicht als Markierung, Punkt oder Eintrag im Monat.
        val visible = entries.filterNot { it.cancelled }
        val markers = CalendarEntryKind.entries.filter { kind -> visible.any { it.kind == kind } }
        val markerColors = markers.map { kind ->
            when (kind) {
                CalendarEntryKind.EVENT -> visible.firstOrNull { it.kind == CalendarEntryKind.EVENT }?.colorArgb
                    ?: EVENT_FALLBACK_ARGB
                else -> {
                    val sameKind = visible.filter { it.kind == kind }
                    if (sameKind.isNotEmpty() && sameKind.all { it.done }) {
                        options.doneColor
                    } else {
                        options.categoryColor(categoryKey(kind))
                    }
                }
            }
        }
        val eventDotColors = visible
            .filter { it.kind == CalendarEntryKind.EVENT }
            .take(3)
            .map { it.moduleColorArgb }
        return CalendarDay(
            iso = iso,
            dayOfMonth = dayOfMonth,
            weekdayIndex = weekdayIndex,
            isToday = iso == todayIso,
            markers = markers,
            entryCount = visible.size,
            markerColors = markerColors,
            eventDotColors = eventDotColors,
            inMonth = inMonth,
            breakName = breakName,
        )
    }

    fun entriesByDate(data: UserData): Map<String, List<CalendarEntry>> {
        val options = PlanSettings.read(data)
        val out = LinkedHashMap<String, MutableList<CalendarEntry>>()
        data.events.forEach { event ->
            val iso = EventEditLogic.parseDate(event.date) ?: return@forEach
            val hasTime = event.end > event.start
            // Web: Modulfarbe aus `state.modules[ev.name].color`, ohne Modul `colorOf` → #64748b.
            val moduleColor = PlanSettings.parseHexArgb(data.modules[event.name]?.color)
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
                    colorArgb = moduleColor ?: EVENT_FALLBACK_ARGB,
                    moduleColorArgb = moduleColor,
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
            val kind = todoKind(todo.type)
            val module = todo.module?.trim()?.takeIf { it.isNotEmpty() }
            out.getOrPut(iso) { mutableListOf() }.add(
                CalendarEntry(
                    id = todo.id,
                    kind = kind,
                    title = todo.title.trim().ifEmpty { "Ohne Titel" },
                    timeLabel = timeLabel,
                    timeMinutes = parsedTime,
                    subtitle = module,
                    done = todo.done,
                    colorArgb = options.categoryColor(categoryKey(kind)),
                    subtitleColorArgb = module?.let { WeekLogic.moduleColorArgb(it, data.modules) },
                    moduleColorArgb = module?.let { PlanSettings.parseHexArgb(data.modules[it]?.color) },
                ),
            )
        }
        return out.mapValues { (_, entries) -> entries.sortedWith(ENTRY_ORDER) }
    }

    fun entriesForDay(data: UserData, iso: String): List<CalendarEntry> {
        val canonical = EventEditLogic.parseDate(iso) ?: return emptyList()
        return entriesByDate(data)[canonical].orEmpty()
    }

    /** Beschriftung der eingeklappten Woche wie `calTitleAt` im Web: `21. Dez – 27. Dez 2026`. */
    fun weekLabel(days: List<CalendarDay>): String {
        if (days.isEmpty()) return ""
        val first = days.first()
        val last = days.last()
        val firstParts = isoParts(first.iso) ?: return ""
        val lastParts = isoParts(last.iso) ?: return ""
        return "${first.dayOfMonth}. ${SHORT_MONTHS[firstParts.second - 1]} – " +
            "${last.dayOfMonth}. ${SHORT_MONTHS[lastParts.second - 1]} ${lastParts.first}"
    }

    /** Montag der Woche eines ISO-Datums wie `mondayOf` der Web-App. */
    fun mondayIso(iso: String): String {
        val cal = parseIsoCalendar(iso) ?: return iso
        val shift = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
        cal.add(Calendar.DAY_OF_MONTH, -shift)
        return formatIso(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }

    /** Addiert Tage auf ein ISO-Datum; ungültige Angaben ergeben `null`. */
    fun addDaysIso(iso: String, days: Int): String? {
        val cal = parseIsoCalendar(iso) ?: return null
        cal.add(Calendar.DAY_OF_MONTH, days)
        return formatIso(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }

    /** Monatsabstand von `todayMillis` zu einem ISO-Datum (für den Wechsel zurück in die Monatsansicht). */
    fun monthOffsetForIso(
        todayMillis: Long,
        iso: String,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Int {
        val todayCal = Calendar.getInstance(timeZone, Locale.GERMANY).apply { timeInMillis = todayMillis }
        val target = parseIsoCalendar(iso) ?: return 0
        val todayMonths = todayCal.get(Calendar.YEAR) * 12 + todayCal.get(Calendar.MONTH)
        val targetMonths = target.get(Calendar.YEAR) * 12 + target.get(Calendar.MONTH)
        return targetMonths - todayMonths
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

    private fun categoryKey(kind: CalendarEntryKind): String = when (kind) {
        CalendarEntryKind.ABGABE -> "abgabe"
        CalendarEntryKind.KLAUSUR -> "klausur"
        else -> "todo"
    }

    private fun todoKind(type: String?): CalendarEntryKind = when (type?.trim()?.lowercase(Locale.ROOT)) {
        "abgabe" -> CalendarEntryKind.ABGABE
        "klausur" -> CalendarEntryKind.KLAUSUR
        else -> CalendarEntryKind.TODO
    }

    private fun parseIsoCalendar(iso: String): Calendar? {
        val canonical = EventEditLogic.parseDate(iso) ?: return null
        val parts = canonical.split("-")
        val year = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val day = parts[2].toIntOrNull() ?: return null
        return Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.GERMANY).apply {
            clear()
            set(year, month - 1, day, 12, 0, 0)
        }
    }

    private fun isoParts(iso: String): Triple<Int, Int, Int>? {
        val parts = iso.split("-")
        if (parts.size != 3) return null
        val year = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val day = parts[2].toIntOrNull() ?: return null
        return Triple(year, month, day)
    }

    private fun formatIso(year: Int, month: Int, day: Int): String =
        String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
}
