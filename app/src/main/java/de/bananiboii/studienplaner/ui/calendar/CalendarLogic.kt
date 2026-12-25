package de.bananiboii.studienplaner.ui.calendar

import de.bananiboii.studienplaner.data.BreakEntry
import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.PlanOptions
import de.bananiboii.studienplaner.data.PlanSettings
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.events.EventEditLogic
import de.bananiboii.studienplaner.ui.week.WeekLogic
import java.text.Collator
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

/**
 * Ein To-Do in einer Monatszelle wie `calCellDaten` der Web-App: Art, `calColor`
 * (erledigt → `done`-Farbe), mehrtägiger Zeitraum und Fortsetzung an Folgetagen.
 */
data class CalendarTodoMark(
    val id: String,
    val title: String,
    val kind: CalendarEntryKind,
    val type: String,
    val done: Boolean,
    val colorArgb: Long,
    val hasSpan: Boolean,
    val isContinuation: Boolean,
    /** Bei `bar`: nur am letzten Tag eines Zeitraums (oder bei eintägigen Einträgen). */
    val showInBar: Boolean,
)

/**
 * Rahmen eines mehrtägigen Eintrags in einer Tageszelle wie `.sp` der Web-App: `index` ist die
 * Reihenfolge für `inset`/Radius, `left/right/top/bottom` sind die sichtbaren Rahmenkanten.
 */
data class CalendarSpan(
    val id: String,
    val colorArgb: Long,
    val done: Boolean,
    val index: Int,
    val left: Boolean,
    val right: Boolean,
    val top: Boolean,
    val bottom: Boolean,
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
    /** To-Dos des Tages in Web-Reihenfolge (`todosOn`, erledigte zuletzt). */
    val todoMarks: List<CalendarTodoMark> = emptyList(),
    /** Farbe der höchsten offenen Art (Klausur > Abgabe > To-Do) wie `catColor(topType)`. */
    val topOpenColorArgb: Long? = null,
    /** Mindestens ein mehrtägiger Eintrag berührt den Tag (`spans0.length` im Web). */
    val hasSpan: Boolean = false,
    /** Überlagerungsrahmen je mehrtägigem Eintrag wie `.sp` der Web-App. */
    val spans: List<CalendarSpan> = emptyList(),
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

/** Ein To-Do-Treffer der Kalendersuche wie `calSucheUI` der Web-App. */
data class CalendarTodoHit(
    val id: String,
    val title: String,
    val subtitle: String,
    val colorArgb: Long,
)

/** Ein Vorlesungs-/Termintreffer der Kalendersuche; Tippen springt zum Tag (`calgo`). */
data class CalendarEventHit(
    val id: String,
    val dateIso: String,
    val title: String,
    val subtitle: String,
    val colorArgb: Long,
)

data class CalendarSearchResult(
    val todoHits: List<CalendarTodoHit>,
    val eventHits: List<CalendarEventHit>,
) {
    val total: Int get() = todoHits.size + eventHits.size
}

/** Inhalt des Tagesfensters wie `dayPanelDaten`/`dayPanelUI` der Web-App. */
data class CalendarDayPanel(
    val events: List<CalendarEntry>,
    val openTodos: List<CalendarOverviewItem>,
    val doneTodos: List<CalendarOverviewItem>,
    val isEmpty: Boolean,
)

/** Eine Zeile in „Alle Einträge“ wie `todoRow` der Web-App. */
data class CalendarOverviewItem(
    val todo: Todo,
    val kind: CalendarEntryKind,
    /** `catColor(t.type)` für Symbol und Art-Text (nicht die `done`-Farbe). */
    val colorArgb: Long,
    /** `colorOf(module)` für das Modul-Tag; `null` ohne Modul. */
    val moduleColorArgb: Long?,
    val typeLabel: String,
    val priorityLabel: String,
    val canCheck: Boolean,
)

/**
 * Reine Rechenlogik für Monats- und Wochenansicht: Monatsraster (Montag zuerst), Einträge je Tag
 * aus Terminen und Aufgaben (To-Do, Abgabe, Klausur), Markierungen je Art, Farben wie in der
 * Web-App, Suche/Filter und Sortierung. Der eingeklappte Zustand zeigt die Woche des gewählten Tages.
 */
object CalendarLogic {

    const val EVENT_FALLBACK_ARGB = 0xFF64748BL

    /** Zeitfenster für das Doppeltippen einer Zeile in „Alle Einträge“ wie im Web. */
    const val DOUBLE_TAP_MS = 450L
    private val SHORT_MONTHS = arrayOf(
        "Jan", "Feb", "Mär", "Apr", "Mai", "Jun", "Jul", "Aug", "Sep", "Okt", "Nov", "Dez",
    )
    private val TYPE_LABELS = mapOf("todo" to "To-Do", "abgabe" to "Abgabe", "klausur" to "Klausur")
    private val PRIORITY_ORDER = mapOf("hoch" to 0, "mittel" to 1, "niedrig" to 2)
    private val TOP_KINDS = listOf(
        CalendarEntryKind.KLAUSUR,
        CalendarEntryKind.ABGABE,
        CalendarEntryKind.TODO,
    )

    private val ENTRY_ORDER = compareBy<CalendarEntry> { it.timeMinutes ?: Int.MAX_VALUE }
        .thenBy { it.kind.ordinal }
        .thenBy { it.title.lowercase(Locale.ROOT) }

    private val TODO_SORT = Comparator<Todo> { a, b ->
        val da = a.date?.takeIf { it.isNotEmpty() } ?: "9999-99-99"
        val db = b.date?.takeIf { it.isNotEmpty() } ?: "9999-99-99"
        val byDate = da.compareTo(db)
        if (byDate != 0) {
            byDate
        } else {
            priorityOrder(a.priority).compareTo(priorityOrder(b.priority))
        }
    }

    private fun priorityOrder(priority: String?): Int = PRIORITY_ORDER[priority] ?: 1

    fun monthForOffset(
        todayMillis: Long,
        monthOffset: Int,
        data: UserData,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): CalendarMonth {
        val options = PlanSettings.read(data)
        return monthForOffset(
            todayMillis,
            monthOffset,
            entriesByDate(data),
            options,
            timeZone,
            data.settings.breaks.orEmpty(),
            todoMarksByDate(data, options),
            todoSpansByDate(data, options),
        )
    }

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
        emptyMap(),
        emptyMap(),
    )

    private fun monthForOffset(
        todayMillis: Long,
        monthOffset: Int,
        entriesByDate: Map<String, List<CalendarEntry>>,
        options: PlanOptions,
        timeZone: TimeZone,
        breaks: List<BreakEntry>,
        marksByDate: Map<String, List<CalendarTodoMark>>,
        spansByDate: Map<String, List<CalendarSpan>>,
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
                todoMarks = marksByDate[iso].orEmpty(),
                spans = spansByDate[iso].orEmpty(),
                options = options,
                inMonth = true,
                breaks = breaks,
            )
        }
        // Wie im Web: immer 42 Zellen (6 Wochen) einschließlich der Tage der Nachbarmonate (`other`).
        val gridStart = (monthCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_MONTH, -firstWeekdayIndex)
        }
        val gridDays: List<CalendarDay?> = (0 until 42).map { index ->
            val cal = (gridStart.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, index) }
            val cellYear = cal.get(Calendar.YEAR)
            val cellMonth = cal.get(Calendar.MONTH) + 1
            val cellDay = cal.get(Calendar.DAY_OF_MONTH)
            val iso = formatIso(cellYear, cellMonth, cellDay)
            buildDay(
                iso = iso,
                dayOfMonth = cellDay,
                weekdayIndex = index % 7,
                todayIso = todayIso,
                entries = entriesByDate[iso].orEmpty(),
                todoMarks = marksByDate[iso].orEmpty(),
                spans = spansByDate[iso].orEmpty(),
                options = options,
                inMonth = cellYear == year && cellMonth == month,
                breaks = breaks,
            )
        }
        val weeks = gridDays.chunked(7)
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
    ): CalendarWeek {
        val options = PlanSettings.read(data)
        return weekForDate(
            anchorIso,
            todayMillis,
            entriesByDate(data),
            options,
            timeZone,
            data.settings.breaks.orEmpty(),
            todoMarksByDate(data, options),
            todoSpansByDate(data, options),
        )
    }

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
        emptyMap(),
        emptyMap(),
    )

    private fun weekForDate(
        anchorIso: String,
        todayMillis: Long,
        entriesByDate: Map<String, List<CalendarEntry>>,
        options: PlanOptions,
        timeZone: TimeZone,
        breaks: List<BreakEntry>,
        marksByDate: Map<String, List<CalendarTodoMark>>,
        spansByDate: Map<String, List<CalendarSpan>>,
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
                todoMarks = marksByDate[iso].orEmpty(),
                spans = spansByDate[iso].orEmpty(),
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
        todoMarks: List<CalendarTodoMark>,
        spans: List<CalendarSpan>,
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
        val topOpenKind = TOP_KINDS.firstOrNull { kind ->
            todoMarks.any { it.kind == kind && !it.done }
        }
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
            todoMarks = todoMarks,
            topOpenColorArgb = topOpenKind?.let { options.categoryColor(categoryKey(it)) },
            hasSpan = spans.isNotEmpty(),
            spans = spans,
        )
    }

    /**
     * To-Dos eines Kalendertags wie `todosOn(k)` der Web-App: eintägig `date === k`, mehrtägig
     * `date <= k <= endDate`; erledigte stehen zuletzt.
     */
    fun todosOn(data: UserData, iso: String): List<Todo> {
        val k = EventEditLogic.parseDate(iso) ?: return emptyList()
        return data.todos.filter { todo ->
            val start = todo.date?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { EventEditLogic.parseDate(it) } ?: return@filter false
            val end = todo.endDate?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { EventEditLogic.parseDate(it) }
            if (end != null && end > start) k >= start && k <= end else k == start
        }.sortedWith(compareBy<Todo> { it.done })
    }

    private fun todoMarksByDate(data: UserData, options: PlanOptions): Map<String, List<CalendarTodoMark>> {
        val out = LinkedHashMap<String, MutableList<CalendarTodoMark>>()
        data.todos.forEach { todo ->
            val startIso = todo.date?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { EventEditLogic.parseDate(it) } ?: return@forEach
            val endIso = todo.endDate?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { EventEditLogic.parseDate(it) }
            val hasSpan = endIso != null && endIso > startIso
            val dates = if (hasSpan) dateRange(startIso, endIso) else listOf(startIso)
            val kind = todoKind(todo.type)
            val type = todo.type.trim().ifEmpty { "todo" }
            val color = if (todo.done) options.doneColor else options.categoryColor(categoryKey(kind))
            dates.forEach { dayIso ->
                out.getOrPut(dayIso) { mutableListOf() }.add(
                    CalendarTodoMark(
                        id = todo.id,
                        title = todo.title,
                        kind = kind,
                        type = type,
                        done = todo.done,
                        colorArgb = color,
                        hasSpan = hasSpan,
                        isContinuation = hasSpan && dayIso != startIso,
                        showInBar = !hasSpan || dayIso == endIso,
                    ),
                )
            }
        }
        return out.mapValues { (_, list) -> list.sortedWith(compareBy<CalendarTodoMark> { it.done }) }
    }

    /**
     * Überlagerungsrahmen je Tag wie `calAnsichtUI` der Web-App: jeder mehrtägige Eintrag bekommt
     * einen gestrichelten Rahmen; `L/R/T/B` entsprechen `d.getDay()===1/0` bzw. `same(d±1/d±7)`.
     */
    private fun todoSpansByDate(data: UserData, options: PlanOptions): Map<String, List<CalendarSpan>> {
        val out = LinkedHashMap<String, MutableList<CalendarSpan>>()
        data.todos.forEach { todo ->
            val startIso = todo.date?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { EventEditLogic.parseDate(it) } ?: return@forEach
            val endIso = todo.endDate?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { EventEditLogic.parseDate(it) } ?: return@forEach
            if (endIso <= startIso) return@forEach
            val dates = dateRange(startIso, endIso).toSet()
            val kind = todoKind(todo.type)
            val color = if (todo.done) options.doneColor else options.categoryColor(categoryKey(kind))
            dates.forEach { dayIso ->
                val cal = parseIsoCalendar(dayIso) ?: return@forEach
                fun same(iso: String?): Boolean = iso != null && iso in dates
                val left = cal.get(Calendar.DAY_OF_WEEK) == Calendar.MONDAY ||
                    !same(addDaysIso(dayIso, -1))
                val right = cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY ||
                    !same(addDaysIso(dayIso, 1))
                val top = !same(addDaysIso(dayIso, -7))
                val bottom = !same(addDaysIso(dayIso, 7))
                val list = out.getOrPut(dayIso) { mutableListOf() }
                list.add(
                    CalendarSpan(
                        id = todo.id,
                        colorArgb = color,
                        done = todo.done,
                        index = list.size,
                        left = left,
                        right = right,
                        top = top,
                        bottom = bottom,
                    ),
                )
            }
        }
        return out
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
            val startIso = todo.date?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { EventEditLogic.parseDate(it) } ?: return@forEach
            val endIso = todo.endDate?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { EventEditLogic.parseDate(it) }
            val hasSpan = endIso != null && endIso > startIso
            val rawTime = todo.time?.trim()?.takeIf { it.isNotEmpty() }
            val parsedTime = rawTime?.let { EventEditLogic.parseTime(it) }
            val timeLabel = rawTime?.let { raw ->
                parsedTime?.let { EventEditLogic.formatTimeForInput(it) } ?: raw
            }
            val kind = todoKind(todo.type)
            val module = todo.module?.trim()?.takeIf { it.isNotEmpty() }
            val entry = CalendarEntry(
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
            )
            val dates = if (hasSpan) dateRange(startIso, endIso) else listOf(startIso)
            dates.forEach { iso ->
                out.getOrPut(iso) { mutableListOf() }.add(entry)
            }
        }
        return out.mapValues { (_, entries) -> entries.sortedWith(ENTRY_ORDER) }
    }

    fun entriesForDay(data: UserData, iso: String): List<CalendarEntry> {
        val canonical = EventEditLogic.parseDate(iso) ?: return emptyList()
        return entriesByDate(data)[canonical].orEmpty()
    }

    /**
     * Sucht und filtert wie `calSucheDaten` der Web-App. Dieselben Bedingungen für Art, Modul und
     * Datumsbereich; die Oberfläche zeigt das Ergebnis nur bei aktiver Suche oder Filter.
     */
    fun search(
        data: UserData,
        query: String,
        fromIso: String,
        toIso: String,
        type: String,
        module: String,
    ): CalendarSearchResult {
        val cq = query.trim().lowercase(Locale.ROOT)
        val options = PlanSettings.read(data)
        fun inRange(date: String?): Boolean {
            val d = date?.takeIf { it.isNotEmpty() }
            if (fromIso.isNotEmpty() && (d == null || d < fromIso)) return false
            if (toIso.isNotEmpty() && (d == null || d > toIso)) return false
            return true
        }
        fun tOk(todo: Todo): Boolean {
            val typeOk = type.isEmpty() || (type != "vorlesung" && todo.type == type)
            val moduleOk = module.isEmpty() || todo.module == module
            return typeOk && moduleOk
        }
        fun eOk(event: Event): Boolean {
            val typeOk = type.isEmpty() || type == "vorlesung"
            val moduleOk = module.isEmpty() || event.name == module
            return typeOk && moduleOk
        }
        val todoHits = data.todos
            .filter { todo ->
                tOk(todo) && inRange(todo.date) &&
                    (cq.isEmpty() || "${todo.title} ${TYPE_LABELS[todo.type].orEmpty()}".lowercase(Locale.ROOT).contains(cq))
            }
            .sortedWith(TODO_SORT)
            .map { todo ->
                val label = TYPE_LABELS[todo.type] ?: "To-Do"
                val dateLabel = todo.date?.takeIf { it.isNotEmpty() }?.let { formatDotDate(it) } ?: "ohne Datum"
                val time = todo.time?.takeIf { it.isNotEmpty() }
                CalendarTodoHit(
                    id = todo.id,
                    title = todo.title,
                    subtitle = "$label · $dateLabel" + (time?.let { " · $it" } ?: ""),
                    colorArgb = options.categoryColor(categoryKey(todoKind(todo.type))),
                )
            }
        val eventHits = data.events
            .filter { event ->
                eOk(event) && inRange(event.date) &&
                    (cq.isEmpty() || "${event.name} ${event.room.orEmpty()}".lowercase(Locale.ROOT).contains(cq))
            }
            .sortedWith(compareBy<Event> { it.date }.thenBy { it.start })
            .map { event ->
                val room = event.room?.takeIf { it.isNotEmpty() }
                CalendarEventHit(
                    id = event.id,
                    dateIso = event.date,
                    title = event.name,
                    subtitle = "Vorlesung · ${formatDotDate(event.date)} · ${formatMinOfDay(event.start)}" +
                        (room?.let { " · $it" } ?: ""),
                    colorArgb = PlanSettings.parseHexArgb(data.modules[event.name]?.color) ?: EVENT_FALLBACK_ARGB,
                )
            }
        return CalendarSearchResult(todoHits = todoHits, eventHits = eventHits)
    }

    /** Zeilen für „Alle Einträge“ wie `calAnsichtDaten` und `todoRow` der Web-App. */
    fun overviewItems(
        data: UserData,
        filterType: String,
        showDone: Boolean,
        todayIso: String,
    ): List<CalendarOverviewItem> {
        val options = PlanSettings.read(data)
        return data.todos
            .filter { todo ->
                (filterType == "alle" || todo.type == filterType) && (showDone || !todo.done)
            }
            .sortedWith(TODO_SORT)
            .map { todo -> overviewItem(todo, options, data, todayIso) }
    }

    private fun overviewItem(
        todo: Todo,
        options: PlanOptions,
        data: UserData,
        todayIso: String,
    ): CalendarOverviewItem {
        val kind = todoKind(todo.type)
        val module = todo.module?.takeIf { it.isNotBlank() }
        return CalendarOverviewItem(
            todo = todo,
            kind = kind,
            colorArgb = options.categoryColor(categoryKey(kind)),
            moduleColorArgb = module?.let {
                PlanSettings.parseHexArgb(data.modules[it]?.color) ?: EVENT_FALLBACK_ARGB
            },
            typeLabel = TYPE_LABELS[todo.type] ?: "To-Do",
            priorityLabel = todo.priority?.takeIf { it.isNotBlank() } ?: "mittel",
            canCheck = todo.type != "klausur" || (!todo.date.isNullOrEmpty() && todo.date <= todayIso),
        )
    }

    /**
     * Inhalt des Tagesfensters wie `dayPanelDaten` der Web-App: Termine des Tages, offene Aufgaben
     * (nach Uhrzeit, ohne Uhrzeit zuerst) und erledigte Aufgaben am Ende.
     */
    fun dayPanel(data: UserData, todayIso: String, iso: String): CalendarDayPanel {
        val canonical = EventEditLogic.parseDate(iso)
            ?: return CalendarDayPanel(emptyList(), emptyList(), emptyList(), isEmpty = true)
        val options = PlanSettings.read(data)
        val events = entriesByDate(data)[canonical].orEmpty().filter { it.kind == CalendarEntryKind.EVENT }
        val allTodos = todosOn(data, canonical).sortedBy { it.time?.trim().orEmpty() }
        val open = allTodos.filter { !it.done }.map { overviewItem(it, options, data, todayIso) }
        val done = allTodos.filter { it.done }.map { overviewItem(it, options, data, todayIso) }
        return CalendarDayPanel(
            events = events,
            openTodos = open,
            doneTodos = done,
            isEmpty = events.isEmpty() && open.isEmpty() && done.isEmpty(),
        )
    }

    /** Doppeltipp-Regel für Zeilen in „Alle Einträge“ wie im Web: gleiche Zeile innerhalb von 450 ms. */
    fun isRowDoubleTap(lastId: String?, lastAt: Long, id: String, now: Long): Boolean =
        lastId == id && now - lastAt in 0..DOUBLE_TAP_MS

    /** Anzahl offener Aufgaben wie `openCount` im Web. */
    fun openTodoCount(data: UserData): Int = data.todos.count { !it.done }

    /** Modulnamen deutsch sortiert wie `allModuleNames` (`localeCompare(…, "de")`). */
    fun sortedModuleNames(names: Collection<String>): List<String> {
        val collator = Collator.getInstance(Locale.GERMAN)
        return names.sortedWith { a, b -> collator.compare(a, b) }
    }

    /** ISO-Datum als UTC-Mitternacht für den Material-Date-Picker (Web: `<input type="date">`). */
    fun isoToUtcMillis(iso: String): Long? {
        val canonical = EventEditLogic.parseDate(iso) ?: return null
        val parts = isoParts(canonical) ?: return null
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US).apply {
            clear()
            set(parts.first, parts.second - 1, parts.third, 0, 0, 0)
        }
        return cal.timeInMillis
    }

    /** UTC-Millisekunden des Date-Pickers als ISO-Datum (`JJJJ-MM-TT`) für `calFrom`/`calTo`. */
    fun utcMillisToIso(millis: Long): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US).apply {
            timeInMillis = millis
        }
        return formatIso(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    /** Datum wie `fmtD` der Web-App: `22.12.2026`; Ungültiges bleibt unverändert. */
    fun formatDotDate(iso: String): String {
        val canonical = EventEditLogic.parseDate(iso) ?: return iso
        val parts = canonical.split("-")
        val year = parts[0].toIntOrNull() ?: return iso
        val month = parts[1].toIntOrNull() ?: return iso
        val day = parts[2].toIntOrNull() ?: return iso
        return String.format(Locale.US, "%02d.%02d.%04d", day, month, year)
    }

    /** Uhrzeit wie `fmtMin` der Web-App: `08:00`. */
    private fun formatMinOfDay(minutes: Int): String =
        String.format(Locale.US, "%02d:%02d", minutes / 60, minutes % 60)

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

    /** Tage von `startIso` bis `endIso` einschließlich (mit Schutz gegen riesige Zeiträume). */
    private fun dateRange(startIso: String, endIso: String): List<String> {
        val out = mutableListOf<String>()
        var current = startIso
        var guard = 0
        while (current <= endIso && guard < 3660) {
            out.add(current)
            current = addDaysIso(current, 1) ?: break
            guard++
        }
        return out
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
