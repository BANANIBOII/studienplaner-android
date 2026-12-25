package de.bananiboii.studienplaner.ui.week

import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.PlanMark
import de.bananiboii.studienplaner.data.PlanOptions
import de.bananiboii.studienplaner.data.PlanSettings
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.data.UserData
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

data class GridRange(val startMin: Int, val endMin: Int)

/** Beschriftung der Zeitachse: volle Stunden fett, halbe Stunden klein und blasser (wie im Web). */
data class AxisLabel(val minute: Int, val label: String, val half: Boolean)

/** Modulgrenze an der Zeitachse: Farbe `null` bedeutet neutral (mehr als ein Modul). */
data class AxisBoundary(val minute: Int, val colorArgb: Long?)

/** Eigene Leiste/Pause im Raster: Linie (eine Uhrzeit) oder Band (von–bis). */
data class PlanMarkBand(val band: Boolean, val fromMin: Int, val toMin: Int, val label: String)

/** Tageskopf-Tönung aus offenen Aufgaben wie `dayTintDaten` der Web-App. */
data class DayTint(
    val open: Boolean,
    val colors: List<Long>,
    val firstOpenColor: Long?,
    val doneColor: Long,
)

/** Aufgabe ohne Uhrzeit als Chip (Tagesansicht). */
data class PlanChip(
    val id: String,
    val title: String,
    val colorArgb: Long,
    val done: Boolean,
    val checkable: Boolean,
)

/** Balken im Aufgaben-Streifen über der Woche (ganztägig oder Zeitraum). */
data class AllDayBar(
    val id: String,
    val title: String,
    val startIndex: Int,
    val endIndex: Int,
    val row: Int,
    val colorArgb: Long,
    val dateLabel: String,
    val done: Boolean,
    val type: String,
)

data class WeekDayInfo(
    val iso: String,
    val weekdayIndex: Int,
    val dayOfMonth: Int,
    val month: Int,
    val year: Int,
    val isToday: Boolean,
)

data class WeekInfo(
    val mondayMillis: Long,
    val weekNumber: Int,
    val days: List<WeekDayInfo>,
    val rangeLabel: String,
    val weekLabel: String,
)

data class PositionedEvent(
    val id: String,
    val title: String,
    val startMin: Int,
    val endMin: Int,
    val timeLabel: String,
    val room: String?,
    val colorArgb: Long,
    val lane: Int,
    val lanes: Int,
    val cancelled: Boolean,
    val dozent: String? = null,
    val kind: String = WeekLogic.KIND_EVENT,
    val done: Boolean = false,
)

data class DaySchedule(
    val info: WeekDayInfo,
    val events: List<PositionedEvent>,
    val tint: DayTint? = null,
    val chips: List<PlanChip> = emptyList(),
)

data class WeekSchedule(
    val info: WeekInfo,
    val days: List<DaySchedule>,
    val range: GridRange,
    val hasEvents: Boolean,
    val bars: List<AllDayBar> = emptyList(),
    val visibleDayCount: Int = 7,
)

/** Angaben für die Tagesansicht: gewählter Tag, zugehörige Woche und Umschlag zur Wochenansicht. */
data class DayInfo(
    val day: WeekDayInfo,
    val weekNumber: Int,
    val weekOffset: Int,
    val title: String,
    val dateLabel: String,
) {
    val weekLabel: String get() = "KW $weekNumber"
}

/**
 * Reine Rechenlogik für die Wochenansicht (ohne Compose und ohne Android-Klassen).
 * Termine sind wie in der Web-App Minuten seit Mitternacht; `name` ist der Modulname,
 * die Farbe kommt aus `modules[name].color` (Standard wie in der Web-App #64748b).
 */
object WeekLogic {
    const val DEFAULT_START_MIN = 7 * 60
    const val DEFAULT_END_MIN = 20 * 60
    const val FALLBACK_COLOR = 0xFF64748BL
    const val DEFAULT_DURATION = 60

    const val KIND_EVENT = "event"
    const val KIND_TODO = "todo"
    const val KIND_ABGABE = "abgabe"
    const val KIND_KLAUSUR = "klausur"
    const val KIND_ERINNERUNG = "erinnerung"

    /** Kleinste Höhe eines Termins in dp wie im Web (`max(26px, Dauer) - 2px`). */
    const val MIN_EVENT_HEIGHT_DP = 26f
    val WEEKDAY_SHORT = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")
    val WEEKDAY_LONG = listOf("Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag")

    private val CLOCK_REGEX = Regex("""^(\d{1,2}):(\d{1,2})$""")
    private val CLOCK_SAFE_REGEX = Regex("""^(\d{1,2}):(\d{2})$""")

    private fun calendarAtNoon(millis: Long, timeZone: TimeZone): Calendar {
        val cal = Calendar.getInstance(timeZone, Locale.GERMANY)
        cal.timeInMillis = millis
        cal.set(Calendar.HOUR_OF_DAY, 12)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal
    }

    fun addDays(millis: Long, days: Int, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val cal = calendarAtNoon(millis, timeZone)
        cal.add(Calendar.DAY_OF_MONTH, days)
        return cal.timeInMillis
    }

    /** Bezugszeitpunkt der Woche: Montag, 12:00 Ortszeit (vermeidet Probleme mit Sommer-/Winterzeit). */
    fun mondayOf(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val cal = calendarAtNoon(millis, timeZone)
        val shift = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
        cal.add(Calendar.DAY_OF_MONTH, -shift)
        return cal.timeInMillis
    }

    fun isoDate(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val cal = calendarAtNoon(millis, timeZone)
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun startOfWeekForOffset(todayMillis: Long, weekOffset: Int, timeZone: TimeZone = TimeZone.getDefault()): Long =
        addDays(mondayOf(todayMillis, timeZone), weekOffset * 7, timeZone)

    fun weekInfo(todayMillis: Long, weekOffset: Int, timeZone: TimeZone = TimeZone.getDefault()): WeekInfo {
        val monday = startOfWeekForOffset(todayMillis, weekOffset, timeZone)
        val todayIso = isoDate(todayMillis, timeZone)
        val cal = calendarAtNoon(monday, timeZone)
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.minimalDaysInFirstWeek = 4
        val weekNumber = cal.get(Calendar.WEEK_OF_YEAR)
        val days = (0..6).map { offset ->
            val dayMillis = addDays(monday, offset, timeZone)
            val dayCal = calendarAtNoon(dayMillis, timeZone)
            val iso = isoDate(dayMillis, timeZone)
            WeekDayInfo(
                iso = iso,
                weekdayIndex = offset,
                dayOfMonth = dayCal.get(Calendar.DAY_OF_MONTH),
                month = dayCal.get(Calendar.MONTH) + 1,
                year = dayCal.get(Calendar.YEAR),
                isToday = iso == todayIso,
            )
        }
        return WeekInfo(
            mondayMillis = monday,
            weekNumber = weekNumber,
            days = days,
            rangeLabel = formatRange(days.first(), days.last()),
            weekLabel = "KW $weekNumber",
        )
    }

    fun formatRange(first: WeekDayInfo, last: WeekDayInfo): String {
        val start = if (first.month == last.month && first.year == last.year) {
            String.format(Locale.US, "%02d.%02d.", first.dayOfMonth, first.month)
        } else {
            String.format(Locale.US, "%02d.%02d.%04d", first.dayOfMonth, first.month, first.year)
        }
        val end = String.format(Locale.US, "%02d.%02d.%04d", last.dayOfMonth, last.month, last.year)
        return "$start – $end"
    }

    fun formatTime(minutes: Int): String {
        val clamped = minutes.coerceIn(0, 24 * 60)
        return String.format(Locale.US, "%02d:%02d", clamped / 60, clamped % 60)
    }

    /** Datum eines Tages als `TT.MM.JJJJ`. */
    fun formatDayDate(day: WeekDayInfo): String =
        String.format(Locale.US, "%02d.%02d.%04d", day.dayOfMonth, day.month, day.year)

    /** Kurzes Datum `TT.MM.` wie `fmtD` der Web-App. */
    fun formatShortDate(day: WeekDayInfo): String =
        String.format(Locale.US, "%02d.%02d.", day.dayOfMonth, day.month)

    /** ISO-Datum `JJJJ-MM-TT` als `TT.MM.JJJJ` wie `fmtD` der Web-App. */
    fun formatIsoDate(iso: String): String {
        val parts = iso.split("-")
        if (parts.size != 3) return iso
        val year = parts[0].toIntOrNull() ?: return iso
        val month = parts[1].toIntOrNull() ?: return iso
        val day = parts[2].toIntOrNull() ?: return iso
        return String.format(Locale.US, "%02d.%02d.%04d", day, month, year)
    }

    /** Untertitel der Kopfzeile in der Wochenansicht: `KW 52 · 21.12. – 27.12.` (wie `topbarSub` im Web). */
    fun weekTopbarSub(info: WeekInfo): String =
        "KW ${info.weekNumber} · ${formatShortDate(info.days.first())} – ${formatShortDate(info.days.last())}"

    /** Untertitel der Kopfzeile in der Tagesansicht: `KW 52 · 22.12.` (wie `topbarSub` im Web). */
    fun dayTopbarSub(info: DayInfo): String =
        "KW ${info.weekNumber} · ${formatShortDate(info.day)}"

    /** Untertitel der Kopfzeile im Dashboard: `Freitag, 25.12.2026` (wie `topbarSub` im Web). */
    fun dashboardTopbarSub(nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val info = dayInfo(nowMillis, 0, timeZone)
        return "${WEEKDAY_LONG[info.day.weekdayIndex]}, ${formatDayDate(info.day)}"
    }

    /**
     * Tagesversatz (relativ zu heute) für den Tipp auf den Wochentag [weekdayIndex] in der Woche
     * [weekOffset], z. B. Mittwoch in der aktuellen Woche bei heute = Dienstag → 1.
     */
    fun dayOffsetForWeekTap(weekOffset: Int, weekdayIndex: Int, todayWeekdayIndex: Int): Int =
        weekOffset * 7 + weekdayIndex - todayWeekdayIndex

    /** Wochenversatz für den umgekehrten Weg: Tipp auf den Tageskopf führt zur Woche dieses Tages. */
    fun weekOffsetForDayOffset(dayOffset: Int, todayWeekdayIndex: Int): Int =
        Math.floorDiv(dayOffset + todayWeekdayIndex, 7)

    /** Tagesversatz von heute zu einem ISO-Datum, z. B. für „Im Stundenplan“ aus dem Kalender. */
    fun dayOffsetForIso(todayMillis: Long, iso: String, timeZone: TimeZone = TimeZone.getDefault()): Int {
        val parts = iso.trim().split("-")
        if (parts.size != 3) return 0
        val year = parts[0].toIntOrNull() ?: return 0
        val month = parts[1].toIntOrNull() ?: return 0
        val day = parts[2].toIntOrNull() ?: return 0
        if (month !in 1..12 || day !in 1..31) return 0
        val cal = Calendar.getInstance(timeZone).apply {
            clear()
            set(year, month - 1, day, 12, 0, 0)
        }
        val valid = cal.get(Calendar.YEAR) == year &&
            cal.get(Calendar.MONTH) == month - 1 &&
            cal.get(Calendar.DAY_OF_MONTH) == day
        if (!valid) return 0
        val todayCal = calendarAtNoon(todayMillis, timeZone)
        return Math.round((cal.timeInMillis - todayCal.timeInMillis) / 86_400_000.0).toInt()
    }

    /** Überschrift der Tagesansicht, z. B. `Dienstag, 22.12.`. */
    fun formatDayTitle(day: WeekDayInfo): String =
        String.format(
            Locale.US,
            "%s, %02d.%02d.",
            WEEKDAY_LONG[day.weekdayIndex.coerceIn(0, WEEKDAY_LONG.size - 1)],
            day.dayOfMonth,
            day.month,
        )

    /** Tagesansicht: Tag relativ zu heute (`dayOffset`), KW und Wochen-Abstand für den Umschlag. */
    fun dayInfo(todayMillis: Long, dayOffset: Int, timeZone: TimeZone = TimeZone.getDefault()): DayInfo {
        val dayMillis = addDays(todayMillis, dayOffset, timeZone)
        val monday = mondayOf(dayMillis, timeZone)
        val todayMonday = mondayOf(todayMillis, timeZone)
        val weekOffset = Math.round((monday - todayMonday) / (7.0 * 86_400_000.0)).toInt()
        val cal = calendarAtNoon(dayMillis, timeZone)
        val iso = isoDate(dayMillis, timeZone)
        val weekdayIndex = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
        val weekCal = calendarAtNoon(monday, timeZone)
        weekCal.firstDayOfWeek = Calendar.MONDAY
        weekCal.minimalDaysInFirstWeek = 4
        val day = WeekDayInfo(
            iso = iso,
            weekdayIndex = weekdayIndex,
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
            month = cal.get(Calendar.MONTH) + 1,
            year = cal.get(Calendar.YEAR),
            isToday = iso == isoDate(todayMillis, timeZone),
        )
        return DayInfo(
            day = day,
            weekNumber = weekCal.get(Calendar.WEEK_OF_YEAR),
            weekOffset = weekOffset,
            title = formatDayTitle(day),
            dateLabel = formatDayDate(day),
        )
    }

    /** Uhrzeit als Minuten seit Mitternacht in der angegebenen Zeitzone. */
    fun minutesOfDay(nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Int {
        val cal = Calendar.getInstance(timeZone, Locale.GERMANY)
        cal.timeInMillis = nowMillis
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    /** Beschriftungen der Zeitachse im Takt von 30 Minuten (wie im Web), inklusive Randzeilen. */
    fun axisLabels(range: GridRange, stepMin: Int = 30): List<AxisLabel> {
        val step = stepMin.coerceAtLeast(5)
        val first = ((range.startMin + step - 1) / step) * step
        val out = ArrayList<AxisLabel>()
        var minute = first
        while (minute <= range.endMin) {
            out.add(AxisLabel(minute = minute, label = formatTime(minute), half = minute % 60 != 0))
            minute += step
        }
        return out
    }

    /**
     * Beschriftungen der Zeitachse wie `axisDaten` der Web-App: im eingestellten Abstand,
     * nur so oft, dass etwa 14 dp Abstand bleiben; Modulgrenzen übernehmen ihre Beschriftung.
     */
    fun axisTicks(
        range: GridRange,
        hourHeightDp: Float,
        stepMin: Int = PlanOptions.DEFAULT_STEP,
        bounds: List<AxisBoundary> = emptyList(),
    ): List<AxisLabel> {
        val step = if (stepMin in PlanOptions.PLAN_STEPS) stepMin else PlanOptions.DEFAULT_STEP
        val pxPerMin = hourHeightDp / 60f
        val every = max(1, ceil(14f / (step * pxPerMin).coerceAtLeast(0.001f)).toInt())
        val first = ((range.startMin + step - 1) / step) * step
        val out = ArrayList<AxisLabel>()
        var minute = first
        var index = 0
        while (minute <= range.endMin) {
            if (index % every == 0) {
                val nearBound = bounds.any { abs(it.minute - minute) * pxPerMin < 12f }
                if (!nearBound) out.add(AxisLabel(minute = minute, label = formatTime(minute), half = minute % 60 != 0))
            }
            minute += step
            index += 1
        }
        return out
    }

    /** Höhe der roten Jetzt-Linie in Minuten ab Rasterbeginn; nur heute und nur im Zeitraum. */
    fun nowLineOffset(range: GridRange, nowMinutes: Int, isToday: Boolean = true): Int? {
        if (!isToday) return null
        if (nowMinutes < range.startMin || nowMinutes > range.endMin) return null
        return nowMinutes - range.startMin
    }

    /** Zeitraum des Rasters: Standard 7–20 Uhr wie im Web, erweitert sich auf ganze Stunden um alle Termine. */
    fun gridRange(events: List<Event>): GridRange {
        var start = DEFAULT_START_MIN
        var end = DEFAULT_END_MIN
        events.forEach { event ->
            if (event.end > event.start) {
                val s = event.start.coerceIn(0, 24 * 60)
                val e = event.end.coerceIn(0, 24 * 60)
                if (e > s) {
                    start = minOf(start, (s / 60) * 60)
                    end = maxOf(end, ((e + 59) / 60) * 60)
                }
            }
        }
        start = start.coerceIn(0, 23 * 60)
        end = end.coerceIn(start + 60, 24 * 60)
        return GridRange(startMin = start, endMin = end)
    }

    /**
     * Sichtbarer Zeitbereich wie `rangeFor`/`applyDayRange` der Web-App: `dayStart`/`dayEnd`
     * aus dem Gerätestand; mit „Zeitachse an Vorlesungen anpassen“ um Termine und Aufgaben
     * mit Uhrzeit der sichtbaren Tage erweitert (früheste Zeit −30 Min, späteste +30 Min).
     */
    fun rangeFor(data: UserData, options: PlanOptions, dates: List<String>): GridRange {
        val startDefault = options.dayStartMin.coerceIn(0, 24 * 60)
        val endDefault = options.dayEndMin.coerceIn(0, 24 * 60)
        val fallback = if (endDefault > startDefault) {
            GridRange(startDefault, endDefault)
        } else {
            GridRange(DEFAULT_START_MIN, DEFAULT_END_MIN)
        }
        if (!options.autoRange) return fallback
        val dateSet = dates.toHashSet()
        val starts = ArrayList<Int>()
        val ends = ArrayList<Int>()
        data.events.forEach { event ->
            if (event.date in dateSet) {
                starts.add(event.start)
                ends.add(event.end)
            }
        }
        data.todos.forEach { todo ->
            val time = todo.time
            val dayHit = todo.date?.let { it in dateSet } == true
            val endHit = todo.endDate?.let { it in dateSet } == true
            if (!time.isNullOrBlank() && (dayHit || endHit)) {
                val start = parseClockMinutes(time) ?: return@forEach
                starts.add(start)
                ends.add(start + todoDuration(todo))
            }
        }
        if (starts.isEmpty() || ends.isEmpty()) return fallback
        val start = (starts.min() - 30).coerceIn(0, 24 * 60)
        val end = (ends.max() + 30).coerceIn(0, 24 * 60)
        if (end <= start) return fallback
        return GridRange(startMin = start, endMin = end)
    }

    fun parseColorArgb(hex: String?): Long? {
        val raw = hex?.trim()?.removePrefix("#") ?: return null
        if (raw.length != 3 && raw.length != 6 && raw.length != 8) return null
        if (!raw.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) return null
        val expanded = if (raw.length == 3) raw.map { "$it$it" }.joinToString("") else raw
        val value = expanded.toLongOrNull(16) ?: return null
        return if (raw.length == 8) value else 0xFF000000L or value
    }

    fun moduleColorArgb(moduleName: String, modules: Map<String, Module>): Long =
        parseColorArgb(modules[moduleName]?.color) ?: FALLBACK_COLOR

    /**
     * Ordnet die Termine eines Tages in Spalten an (gleich wie `layout` der Web-App):
     * überlappende Termine stehen nebeneinander, sonst volle Breite.
     */
    fun layoutDay(
        events: List<Event>,
        modules: Map<String, Module>,
        range: GridRange,
    ): List<PositionedEvent> {
        val inputs = events.mapNotNull { event ->
            if (event.end <= event.start) return@mapNotNull null
            val start = maxOf(event.start, range.startMin)
            val end = minOf(event.end, range.endMin)
            if (end <= start) null else BlockInput(
                id = event.id,
                kind = KIND_EVENT,
                title = event.name,
                start = start,
                end = end,
                room = event.room,
                cancelled = event.cancelled == true,
                dozent = eventDozent(event),
                moduleName = event.name,
            )
        }
        return layoutBlocks(inputs, modules, range)
    }

    /**
     * Ordnet Termine, Aufgaben mit Uhrzeit und Erinnerungen eines Tages gemeinsam in Spalten
     * an (wie `layout([...evs, ...timedTodoItems, ...erinnerungenItems])` der Web-App).
     */
    private fun layoutBlocks(
        inputs: List<BlockInput>,
        modules: Map<String, Module>,
        @Suppress("UNUSED_PARAMETER") range: GridRange,
    ): List<PositionedEvent> {
        val sorted = inputs.sortedWith(compareBy<BlockInput> { it.start }.thenByDescending { it.end })
        val result = ArrayList<PositionedEvent>(sorted.size)
        var index = 0
        while (index < sorted.size) {
            val group = ArrayList<BlockInput>()
            var groupEnd = -1
            while (index < sorted.size) {
                val item = sorted[index]
                if (group.isNotEmpty() && item.start >= groupEnd) break
                group.add(item)
                groupEnd = maxOf(groupEnd, item.end)
                index += 1
            }
            val laneEnds = ArrayList<Int>()
            val lanesFor = IntArray(group.size)
            group.forEachIndexed { idx, item ->
                var placed = -1
                for (lane in laneEnds.indices) {
                    if (laneEnds[lane] <= item.start) {
                        laneEnds[lane] = item.end
                        placed = lane
                        break
                    }
                }
                if (placed == -1) {
                    laneEnds.add(item.end)
                    placed = laneEnds.size - 1
                }
                lanesFor[idx] = placed
            }
            val laneCount = laneEnds.size
            group.forEachIndexed { idx, item ->
                val isEvent = item.kind == KIND_EVENT
                result.add(
                    PositionedEvent(
                        id = item.id,
                        title = item.title,
                        startMin = item.start,
                        endMin = item.end,
                        timeLabel = "${formatTime(item.start)}–${formatTime(item.end)}",
                        room = if (isEvent) item.room?.trim()?.takeIf { it.isNotEmpty() } else null,
                        colorArgb = if (isEvent) moduleColorArgb(item.moduleName.orEmpty(), modules) else item.colorArgb,
                        lane = lanesFor[idx],
                        lanes = laneCount,
                        cancelled = isEvent && item.cancelled,
                        dozent = if (isEvent) item.dozent else null,
                        kind = item.kind,
                        done = item.done,
                    ),
                )
            }
        }
        return result
    }

    /** Dozent eines Termins wie `dozentOf` der Web-App: eigene Eingabe, sonst aus der Beschreibung. */
    private fun eventDozent(event: Event): String? {
        val own = event.dozent
        if (own != null) return own.trim().takeIf { it.isNotEmpty() }
        val desc = event.desc ?: return null
        desc.split(Regex("\\r?\\n|\\\\n")).forEach { line ->
            val index = line.indexOf(':')
            if (index > 0 && line.substring(0, index).trim().equals("Dozent", ignoreCase = true)) {
                return line.substring(index + 1).trim().takeIf { it.isNotEmpty() }
            }
        }
        return null
    }

    private fun parseClockMinutes(raw: String?, strictSeconds: Boolean = false): Int? {
        val text = raw?.trim().orEmpty()
        val match = (if (strictSeconds) CLOCK_SAFE_REGEX else CLOCK_REGEX).matchEntire(text) ?: return null
        val hours = match.groupValues[1].toIntOrNull() ?: return null
        val minutes = match.groupValues[2].toIntOrNull() ?: return null
        return hours * 60 + minutes
    }

    private fun todoDuration(todo: Todo): Int {
        val duration = todo.duration
        return if (duration == null || duration == 0) DEFAULT_DURATION else duration
    }

    private fun normalizeTodoKind(type: String?): String = when (type) {
        KIND_ABGABE, KIND_KLAUSUR, KIND_TODO -> type
        else -> KIND_TODO
    }

    private fun priorityOrder(priority: String?): Int = when (priority) {
        "hoch" -> 0
        "mittel" -> 1
        "niedrig" -> 2
        else -> 1
    }

    /** `todosOn(k)` der Web-App: Aufgabe am Tag, bei Zeitraum alle Tage von `date` bis `endDate`. */
    private fun todosOn(todos: List<Todo>, iso: String): List<Todo> = todos.filter { todo ->
        val date = todo.date ?: return@filter false
        val endDate = todo.endDate
        if (endDate != null && endDate > date) date <= iso && iso <= endDate else date == iso
    }

    /** Aufgaben mit Uhrzeit: am Starttag und am letzten Tag eines Zeitraums wie `timedTodoItems`. */
    private fun timedTodoInputs(
        data: UserData,
        iso: String,
        range: GridRange,
        options: PlanOptions,
    ): List<BlockInput> {
        val out = ArrayList<BlockInput>()
        data.todos.forEach { todo ->
            val time = todo.time
            if (time.isNullOrBlank()) return@forEach
            val date = todo.date
            val endDate = todo.endDate
            val startDayHit = date != null && date == iso
            val endDayHit = date != null && endDate != null && endDate > date && endDate == iso
            if (!startDayHit && !endDayHit) return@forEach
            val start = parseClockMinutes(time) ?: return@forEach
            if (start < range.startMin || start >= range.endMin) return@forEach
            val end = min(start + todoDuration(todo), range.endMin)
            if (end <= start) return@forEach
            val kind = normalizeTodoKind(todo.type)
            out.add(
                BlockInput(
                    id = todo.id,
                    kind = kind,
                    title = todo.title,
                    start = start,
                    end = end,
                    done = todo.done,
                    colorArgb = if (todo.done) options.doneColor else options.categoryColor(kind),
                ),
            )
        }
        return out
    }

    /** Eigene Erinnerungen mit Uhrzeit aus `settings.notify.custom` wie `erinnerungenItems`. */
    private fun reminderInputs(
        data: UserData,
        iso: String,
        weekdayIndex: Int,
        weekNumber: Int,
        range: GridRange,
    ): List<BlockInput> {
        val custom = data.settings.notify?.get("custom") as? JsonArray ?: return emptyList()
        val jsWeekday = (weekdayIndex + 1) % 7
        val evenWeek = weekNumber % 2 == 0
        val out = ArrayList<BlockInput>()
        custom.forEach { element ->
            val obj = element as? JsonObject ?: return@forEach
            if ((obj["on"] as? JsonPrimitive)?.booleanOrNull != true) return@forEach
            val time = (obj["time"] as? JsonPrimitive)?.contentOrNull ?: return@forEach
            if (!CLOCK_SAFE_REGEX.matches(time)) return@forEach
            val start = parseClockMinutes(time, strictSeconds = true) ?: return@forEach
            val date = (obj["date"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotEmpty() }
            val matches = if (date != null) {
                date == iso
            } else {
                val days = (obj["days"] as? JsonArray)
                    ?.mapNotNull { (it as? JsonPrimitive)?.let { p -> p.intOrNull ?: p.doubleOrNull?.toInt() } }
                    .orEmpty()
                val kw = (obj["kw"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotEmpty() }
                days.contains(jsWeekday) && (kw == null || (kw == "even") == evenWeek)
            }
            if (!matches) return@forEach
            val end = start + 30
            if (end <= range.startMin || start >= range.endMin) return@forEach
            val clippedStart = max(start, range.startMin)
            val clippedEnd = min(end, range.endMin)
            if (clippedEnd <= clippedStart) return@forEach
            val title = (obj["title"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotEmpty() } ?: "Erinnerung"
            val id = "erin-" + ((obj["id"] as? JsonPrimitive)?.contentOrNull ?: "")
            out.add(
                BlockInput(
                    id = id,
                    kind = KIND_ERINNERUNG,
                    title = title,
                    start = clippedStart,
                    end = clippedEnd,
                ),
            )
        }
        return out
    }

    /** Tageskopf-Tönung wie `dayTintDaten`: einzelne Tage (keine Zeiträume), offene zuerst. */
    private fun dayTint(todos: List<Todo>, iso: String, options: PlanOptions): DayTint? {
        val all = todosOn(todos, iso).filter { todo ->
            val date = todo.date
            val endDate = todo.endDate
            !(date != null && endDate != null && endDate > date)
        }
        if (all.isEmpty()) return null
        val open = all.filter { !it.done }
        val source = if (open.isNotEmpty()) open else all
        val colors = source.map { todo ->
            if (open.isNotEmpty()) options.categoryColor(normalizeTodoKind(todo.type)) else options.doneColor
        }
        val firstOpen = if (open.isNotEmpty()) options.categoryColor(normalizeTodoKind(open.first().type)) else null
        return DayTint(
            open = open.isNotEmpty(),
            colors = colors,
            firstOpenColor = firstOpen,
            doneColor = options.doneColor,
        )
    }

    /** Aufgaben ohne Uhrzeit als Chips (erledigte zuletzt, dann Priorität) wie `dayTodoChipsDaten`. */
    private fun dayChips(todos: List<Todo>, iso: String, options: PlanOptions, todayIso: String): List<PlanChip> =
        todosOn(todos, iso)
            .filter { it.time.isNullOrBlank() }
            .sortedWith(compareBy<Todo> { if (it.done) 1 else 0 }.thenBy { priorityOrder(it.priority) })
            .map { todo ->
                val kind = normalizeTodoKind(todo.type)
                val checkable = todo.type != KIND_KLAUSUR ||
                    (!todo.date.isNullOrEmpty() && todo.date <= todayIso)
                PlanChip(
                    id = todo.id,
                    title = todo.title,
                    colorArgb = if (todo.done) options.doneColor else options.categoryColor(kind),
                    done = todo.done,
                    checkable = checkable,
                )
            }

    private fun buildDay(
        data: UserData,
        day: WeekDayInfo,
        weekNumber: Int,
        range: GridRange,
        options: PlanOptions,
        todayIso: String,
    ): DaySchedule {
        val inputs = ArrayList<BlockInput>()
        data.events.forEach { event ->
            if (event.date != day.iso || event.end <= event.start) return@forEach
            val start = max(event.start, range.startMin)
            val end = min(event.end, range.endMin)
            if (end <= start) return@forEach
            inputs.add(
                BlockInput(
                    id = event.id,
                    kind = KIND_EVENT,
                    title = event.name,
                    start = start,
                    end = end,
                    room = event.room,
                    cancelled = event.cancelled == true,
                    dozent = eventDozent(event),
                    moduleName = event.name,
                ),
            )
        }
        inputs.addAll(timedTodoInputs(data, day.iso, range, options))
        inputs.addAll(reminderInputs(data, day.iso, day.weekdayIndex, weekNumber, range))
        return DaySchedule(
            info = day,
            events = layoutBlocks(inputs, data.modules, range),
            tint = dayTint(data.todos, day.iso, options),
            chips = dayChips(data.todos, day.iso, options, todayIso),
        )
    }

    private fun isoToUtcMillis(iso: String): Long? {
        val parts = iso.split("-")
        if (parts.size != 3) return null
        val year = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val day = parts[2].toIntOrNull() ?: return null
        if (month !in 1..12 || day !in 1..31) return null
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US)
        cal.clear()
        cal.set(year, month - 1, day, 12, 0, 0)
        return cal.timeInMillis
    }

    private fun daysBetweenIso(fromIso: String, toIso: String): Int? {
        val from = isoToUtcMillis(fromIso) ?: return null
        val to = isoToUtcMillis(toIso) ?: return null
        return Math.round((to - from) / 86_400_000.0).toInt()
    }

    /** Balken des Aufgaben-Streifens wie `alldayStripDaten`: Zeiträume und Aufgaben ohne Uhrzeit. */
    private fun allDayBars(data: UserData, info: WeekInfo, dayCount: Int, options: PlanOptions): List<AllDayBar> {
        val monIso = info.days.first().iso
        val sunIso = info.days.last().iso
        val indexByIso = info.days.associate { it.iso to it.weekdayIndex }
        fun indexOf(iso: String?): Int? {
            if (iso == null) return null
            indexByIso[iso]?.let { return it }
            return daysBetweenIso(monIso, iso)
        }
        data class RawBar(val todo: Todo, val start: Int, val end: Int)
        val raws = ArrayList<RawBar>()
        data.todos.forEach { todo ->
            val date = todo.date ?: return@forEach
            if (date > sunIso) return@forEach
            val endDate = todo.endDate
            val multiDay = endDate != null && endDate > date
            val keep = if (multiDay) {
                endDate!! >= monIso
            } else {
                todo.time.isNullOrBlank() && date >= monIso
            }
            if (!keep) return@forEach
            val start = max(0, indexOf(date) ?: return@forEach)
            val end = min(dayCount - 1, indexOf(if (multiDay) endDate else date) ?: return@forEach)
            if (start > end) return@forEach
            raws.add(RawBar(todo, start, end))
        }
        raws.sortWith(compareBy<RawBar> { it.start }.thenByDescending { it.end })
        val rowEnds = ArrayList<Int>()
        val out = ArrayList<AllDayBar>(raws.size)
        raws.forEach { raw ->
            var row = rowEnds.indexOfFirst { it < raw.start }
            if (row < 0) {
                row = rowEnds.size
                rowEnds.add(raw.end)
            } else {
                rowEnds[row] = raw.end
            }
            val todo = raw.todo
            val kind = normalizeTodoKind(todo.type)
            val date = todo.date!!
            val endDate = todo.endDate
            val multiDay = endDate != null && endDate > date
            val dateLabel = if (multiDay) "${formatIsoDate(date)} – ${formatIsoDate(endDate!!)}" else formatIsoDate(date)
            out.add(
                AllDayBar(
                    id = todo.id,
                    title = todo.title,
                    startIndex = raw.start,
                    endIndex = raw.end,
                    row = row,
                    colorArgb = if (todo.done) options.doneColor else options.categoryColor(kind),
                    dateLabel = dateLabel,
                    done = todo.done,
                    type = kind,
                ),
            )
        }
        return out
    }

    /**
     * Modulgrenzen an der Zeitachse wie `axisBoundaryMins`: Beginn und Ende aller Termine der
     * sichtbaren Tage; Farbe nur bei genau einem Modul, sonst neutral (`null`).
     */
    fun axisBoundaryMins(
        events: List<Event>,
        modules: Map<String, Module>,
        range: GridRange,
        dates: List<String>,
    ): List<AxisBoundary> {
        if (dates.isEmpty()) return emptyList()
        val dateSet = dates.toHashSet()
        val byMinute = HashMap<Int, MutableSet<String>>()
        events.forEach { event ->
            if (event.date !in dateSet) return@forEach
            for (minute in listOf(event.start, event.end)) {
                if (minute < range.startMin || minute > range.endMin) continue
                byMinute.getOrPut(minute) { LinkedHashSet() }.add(event.name)
            }
        }
        return byMinute.entries.sortedBy { it.key }.map { (minute, names) ->
            AxisBoundary(
                minute = minute,
                colorArgb = if (names.size == 1) moduleColorArgb(names.first(), modules) else null,
            )
        }
    }

    /** Eigene Leisten/Pausen im Zeitraum wie `marksDaten`: Linie oder Band. */
    fun planMarkBands(marks: List<PlanMark>, range: GridRange): List<PlanMarkBand> {
        val out = ArrayList<PlanMarkBand>()
        marks.forEach { mark ->
            val start = parseClockMinutes(mark.time, strictSeconds = true) ?: return@forEach
            val end = parseClockMinutes(mark.end, strictSeconds = true)
            val band = end != null && end > start
            val from = max(start, range.startMin)
            val to = min(if (band) end!! else start, range.endMin)
            if (to < range.startMin || from > range.endMin || (band && to <= from)) return@forEach
            out.add(PlanMarkBand(band = band, fromMin = from, toMin = to, label = mark.label))
        }
        return out
    }

    /** Zoom des Rasters wie `zoomY` der Web-App: 1.0 bis 2.0, gerundet auf 0.01. */
    fun clampZoom(z: Float): Float {
        if (!z.isFinite()) return 1f
        return round(minOf(2f, maxOf(1f, z)) * 100f) / 100f
    }

    /** Grund-Stundenhöhe in dp: sichtbare Höhe auf die Stunden verteilt, mindestens 20 dp (wie `planHourPx` im Web). */
    fun baseHourHeightDp(availableDp: Float, range: GridRange): Float {
        val hours = (range.endMin - range.startMin) / 60f
        val base = floor(availableDp.coerceAtLeast(0f) / max(1f, hours))
        return max(20f, base)
    }

    /** Stundenhöhe in dp bei Zoom [zoom] (1.0–2.0): Grundhöhe mal Zoom, wie `planHourPx(z)` im Web. */
    fun hourHeightDp(availableDp: Float, range: GridRange, zoom: Float): Float =
        baseHourHeightDp(availableDp, range) * clampZoom(zoom)

    /** Höhe des Rasters in dp bei der gewählten Stundenhöhe. */
    fun gridHeightDp(range: GridRange, hourHeightDp: Float): Float =
        (range.endMin - range.startMin).coerceAtLeast(0) / 60f * hourHeightDp

    /** Senkrechte Position in dp ab Rasterbeginn für eine Uhrzeit in Minuten seit Mitternacht. */
    fun yDp(minute: Int, range: GridRange, hourHeightDp: Float): Float =
        (minute - range.startMin) / 60f * hourHeightDp

    /** Höhe eines Termins in dp: Dauer, mindestens 26 dp, minus 2 dp Abstand (wie `.ev` im Web). */
    fun eventHeightDp(startMin: Int, endMin: Int, range: GridRange, hourHeightDp: Float): Float =
        maxOf(MIN_EVENT_HEIGHT_DP, yDp(endMin, range, hourHeightDp) - yDp(startMin, range, hourHeightDp)) - 2f

    fun scheduleForWeek(
        data: UserData,
        todayMillis: Long,
        weekOffset: Int,
        timeZone: TimeZone = TimeZone.getDefault(),
        rangeOverride: GridRange? = null,
    ): WeekSchedule {
        val info = weekInfo(todayMillis, weekOffset, timeZone)
        val options = PlanSettings.read(data)
        val dayCount = if (options.weekend) 7 else 5
        val todayIso = isoDate(todayMillis, timeZone)
        val range = rangeOverride ?: rangeFor(data, options, info.days.take(dayCount).map { it.iso })
        val days = info.days.map { day -> buildDay(data, day, info.weekNumber, range, options, todayIso) }
        val bars = allDayBars(data, info, dayCount, options)
        val visible = days.take(dayCount)
        val hasVisible = visible.any { it.events.isNotEmpty() || it.chips.isNotEmpty() } || bars.isNotEmpty()
        return WeekSchedule(
            info = info,
            days = days,
            range = range,
            hasEvents = hasVisible,
            bars = bars,
            visibleDayCount = dayCount,
        )
    }

    /** Termine eines einzelnen Tages relativ zu heute (für die Tagesansicht). */
    fun scheduleForDay(
        data: UserData,
        todayMillis: Long,
        dayOffset: Int,
        timeZone: TimeZone = TimeZone.getDefault(),
        rangeOverride: GridRange? = null,
    ): DaySchedule {
        val info = dayInfo(todayMillis, dayOffset, timeZone)
        val options = PlanSettings.read(data)
        val todayIso = isoDate(todayMillis, timeZone)
        val range = rangeOverride ?: rangeFor(data, options, listOf(info.day.iso))
        return buildDay(data, info.day, info.weekNumber, range, options, todayIso)
    }

    private data class BlockInput(
        val id: String,
        val kind: String,
        val title: String,
        val start: Int,
        val end: Int,
        val room: String? = null,
        val cancelled: Boolean = false,
        val dozent: String? = null,
        val moduleName: String? = null,
        val done: Boolean = false,
        val colorArgb: Long = 0L,
    )
}
