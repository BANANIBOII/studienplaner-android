package de.bananiboii.studienplaner.ui.week

import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.UserData
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.round

data class GridRange(val startMin: Int, val endMin: Int)

/** Beschriftung der Zeitachse: volle Stunden fett, halbe Stunden klein und blasser (wie im Web). */
data class AxisLabel(val minute: Int, val label: String, val half: Boolean)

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
)

data class DaySchedule(
    val info: WeekDayInfo,
    val events: List<PositionedEvent>,
)

data class WeekSchedule(
    val info: WeekInfo,
    val days: List<DaySchedule>,
    val range: GridRange,
    val hasEvents: Boolean,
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

    /** Kleinste Höhe eines Termins in dp wie im Web (`max(26px, Dauer) - 2px`). */
    const val MIN_EVENT_HEIGHT_DP = 26f
    val WEEKDAY_SHORT = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")
    val WEEKDAY_LONG = listOf("Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag")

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

    /** Untertitel der Kopfzeile in der Wochenansicht: `KW 52 · 21.12. – 27.12.` (wie `topbarSub` im Web). */
    fun weekTopbarSub(info: WeekInfo): String =
        "KW ${info.weekNumber} · ${formatShortDate(info.days.first())} – ${formatShortDate(info.days.last())}"

    /** Untertitel der Kopfzeile in der Tagesansicht: `KW 52 · 22.12.` (wie `topbarSub` im Web). */
    fun dayTopbarSub(info: DayInfo): String =
        "KW ${info.weekNumber} · ${formatShortDate(info.day)}"

    /**
     * Tagesversatz (relativ zu heute) für den Tipp auf den Wochentag [weekdayIndex] in der Woche
     * [weekOffset], z. B. Mittwoch in der aktuellen Woche bei heute = Dienstag → 1.
     */
    fun dayOffsetForWeekTap(weekOffset: Int, weekdayIndex: Int, todayWeekdayIndex: Int): Int =
        weekOffset * 7 + weekdayIndex - todayWeekdayIndex

    /** Wochenversatz für den umgekehrten Weg: Tipp auf den Tageskopf führt zur Woche dieses Tages. */
    fun weekOffsetForDayOffset(dayOffset: Int, todayWeekdayIndex: Int): Int =
        Math.floorDiv(dayOffset + todayWeekdayIndex, 7)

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

    /**Beschriftungen der Zeitachse im Takt von 30 Minuten (wie im Web), inklusive Randzeilen. */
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
        val clipped = events.mapNotNull { event ->
            if (event.end <= event.start) return@mapNotNull null
            val start = maxOf(event.start, range.startMin)
            val end = minOf(event.end, range.endMin)
            if (end <= start) null else ClippedEvent(event, start, end)
        }.sortedWith(compareBy<ClippedEvent> { it.start }.thenByDescending { it.end })

        val result = ArrayList<PositionedEvent>(clipped.size)
        var index = 0
        while (index < clipped.size) {
            val group = ArrayList<ClippedEvent>()
            var groupEnd = -1
            while (index < clipped.size) {
                val item = clipped[index]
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
                val event = item.event
                result.add(
                    PositionedEvent(
                        id = event.id,
                        title = event.name,
                        startMin = item.start,
                        endMin = item.end,
                        timeLabel = "${formatTime(item.start)}–${formatTime(item.end)}",
                        room = event.room?.trim()?.takeIf { it.isNotEmpty() },
                        colorArgb = moduleColorArgb(event.name, modules),
                        lane = lanesFor[idx],
                        lanes = laneCount,
                        cancelled = event.cancelled == true,
                        dozent = eventDozent(event),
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
    ): WeekSchedule {
        val info = weekInfo(todayMillis, weekOffset, timeZone)
        val range = gridRange(data.events)
        val eventsByDate = data.events.filter { it.date.isNotBlank() }.groupBy { it.date }
        val days = info.days.map { day ->
            val dayEvents = eventsByDate[day.iso].orEmpty()
            DaySchedule(info = day, events = layoutDay(dayEvents, data.modules, range))
        }
        return WeekSchedule(
            info = info,
            days = days,
            range = range,
            hasEvents = days.any { it.events.isNotEmpty() },
        )
    }

    /** Termine eines einzelnen Tages relativ zu heute (für die Tagesansicht). */
    fun scheduleForDay(
        data: UserData,
        todayMillis: Long,
        dayOffset: Int,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): DaySchedule {
        val info = dayInfo(todayMillis, dayOffset, timeZone).day
        val range = gridRange(data.events)
        val dayEvents = data.events.filter { it.date == info.iso }
        return DaySchedule(info = info, events = layoutDay(dayEvents, data.modules, range))
    }

    private data class ClippedEvent(val event: Event, val start: Int, val end: Int)
}
