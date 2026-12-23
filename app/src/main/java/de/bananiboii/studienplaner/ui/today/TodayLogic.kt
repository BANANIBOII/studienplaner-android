package de.bananiboii.studienplaner.ui.today

import de.bananiboii.studienplaner.data.DashCardLayout
import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Note
import de.bananiboii.studienplaner.data.NoteGap
import de.bananiboii.studienplaner.data.PlanColors
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.data.Topic
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.week.WeekLogic
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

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

/** Eine Karte im Dashboard-Raster: id, Spalte/Zeile und Breite/Höhe in Rasterzellen (12 Spalten). */
data class DashCardSpec(
    val id: String,
    val c: Int = 1,
    val r: Int = 1,
    val w: Int = 12,
    val h: Int = 6,
)

/** Nächste Frist (Klausur oder Abgabe) für die gleichnamige Dashboard-Karte der Web-App. */
data class DashDeadline(
    val id: String,
    val title: String,
    val group: DueGroup,
    val days: Int,
    val big: String,
    val dateLabel: String,
    val time: String?,
)

/** Ein offener Eintrag in der Countdown-Karte der Web-App. */
data class DashCountdownItem(
    val id: String,
    val title: String,
    val days: Int?,
    val hasDate: Boolean,
)

data class DashCountdownGroup(
    val group: DueGroup,
    val items: List<DashCountdownItem>,
)

/** Eine Zeile der Klausur-Bereitschaft wie `pruefungsreife` der Web-App. */
data class DashReadyItem(
    val name: String,
    val colorArgb: Long,
    val status: String,
    val statusColorArgb: Long,
    val days: Int,
    val score: Int,
    val next: String,
)

/** Last eines Tages der nächsten sieben Tage wie `weekLast` der Web-App. */
data class DashLoadDay(
    val dateIso: String,
    val weekdayShort: String,
    val weekdayLong: String,
    val hours: Float,
    val due: Int,
    val exams: Int,
    val warn: Boolean,
)

/** „Klausur-Bereitschaft“ mit Wochenlast wie `cockpitDaten` der Web-App. */
data class DashCockpit(
    val ready: List<DashReadyItem>,
    val avg: Int?,
    val load: List<DashLoadDay>,
) {
    val warn: List<DashLoadDay> get() = load.filter { it.warn }
}

/** Eine erledigte Aufgabe der Rückblick-Karte. */
data class DashWeekDone(
    val id: String,
    val title: String,
    val colorArgb: Long,
)

/** Werte für „Diese Woche“ wie `rueckblickCardDaten` der Web-App. */
data class DashWeekReview(
    val done: List<DashWeekDone>,
    val doneCount: Int,
    val notesCount: Int,
    val eventsCount: Int,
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
    const val SECTION_PLAN = "plan"
    const val SECTION_COUNT = "count"
    const val SECTION_NEXT = "next"
    const val SECTION_COACH = "coach"
    const val SECTION_READY = "ready"
    const val SECTION_MENSA = "mensa"
    const val SECTION_RUECK = "rueck"
    const val SECTION_LINKS = "links"
    const val SECTION_MORE = "more"
    const val DASH_COLS = 12
    const val CARD_PREFIX = "card-"

    /**
     * Vorhandene Dashboard-Abschnitte der App; sie bleiben immer im Raster. Der Countdown
     * (`count`) steht wie in der Web-App am Handy standardmäßig mit im Dashboard.
     */
    val DASH_SECTIONS = listOf(SECTION_NOW, SECTION_EVENTS, SECTION_TASKS, SECTION_COUNT)

    /** Weitere Dashboard-Abschnitte der Web-App, die über „+ Karte“ hinzugefügt werden können. */
    val DASH_ADDABLE_SECTIONS = listOf(
        SECTION_PLAN,
        SECTION_NEXT,
        SECTION_COACH,
        SECTION_READY,
        SECTION_MENSA,
        SECTION_RUECK,
        SECTION_LINKS,
        SECTION_MORE,
    )

    /** Reihenfolge der Dashboard-Abschnitte wie `dashOrder` der Web-App: bekannte zuerst, fehlende hinten. */
    fun dashSectionOrder(raw: List<String>): List<String> {
        val known = raw.filter { it in DASH_SECTIONS }.distinct()
        return known + DASH_SECTIONS.filter { it !in known }
    }

    fun customCardId(cardId: String): String = CARD_PREFIX + cardId

    fun isCustomCardId(id: String): Boolean = id.startsWith(CARD_PREFIX)

    fun clampDashWidth(width: Int): Int = width.coerceIn(1, DASH_COLS)

    fun defaultDashWidth(id: String): Int = DASH_COLS

    /** Standardhöhe in Rasterzeilen (40 px) wie die Karten der Web-App. */
    fun defaultDashHeight(id: String): Int = when (id) {
        SECTION_NOW -> 4
        SECTION_EVENTS -> 8
        SECTION_TASKS -> 10
        SECTION_PLAN -> 20
        SECTION_COUNT -> 8
        SECTION_NEXT -> 4
        SECTION_COACH -> 10
        SECTION_READY -> 12
        SECTION_MENSA -> 8
        SECTION_RUECK -> 8
        SECTION_LINKS -> 6
        SECTION_MORE -> 10
        else -> if (isCustomCardId(id)) 3 else 6
    }

    fun newDashCard(id: String): DashCardSpec =
        DashCardSpec(id = id, w = defaultDashWidth(id), h = defaultDashHeight(id))

    /**
     * Sichtbare Dashboard-Karten: die vorhandenen Abschnitte (inklusive Countdown), hinzugefügte
     * Web-Abschnitte (sobald sie in `dashOrder` oder `layouts.dash` stehen) und alle eigenen Karten.
     */
    fun dashVisibleCards(
        data: UserData,
        savedOrder: List<String>,
        savedLayouts: Map<String, DashCardLayout>,
    ): List<String> {
        val optional = DASH_ADDABLE_SECTIONS.filter { it in savedOrder || savedLayouts.containsKey(it) }
        val custom = data.cards
            .map { customCardId(it.id) }
            .filter { it.length > CARD_PREFIX.length }
            .distinct()
        return DASH_SECTIONS + optional + custom
    }

    /**
     * Karten in gespeicherter Reihenfolge mit Breite aus `layouts.dash` (oder Standardbreite 12).
     * Alte `dashOrder`-Listen ohne Breiten funktionieren weiter; fehlende Karten kommen hinten dazu.
     * Karten aus dem Web-Raster ohne Eintrag in `dashOrder` werden nach Zeile/Spalte einsortiert.
     */
    fun dashLayout(
        data: UserData,
        savedOrder: List<String>,
        savedLayouts: Map<String, DashCardLayout>,
    ): List<DashCardSpec> {
        val visible = dashVisibleCards(data, savedOrder, savedLayouts)
        val known = visible.toSet()
        val ordered = savedOrder.filter { it in known }.distinct()
        val remaining = visible.filter { it !in ordered }
        val positioned = remaining
            .filter { savedLayouts.containsKey(it) }
            .sortedWith(compareBy({ savedLayouts[it]?.r ?: 1 }, { savedLayouts[it]?.c ?: 1 }))
        val rest = remaining.filter { !savedLayouts.containsKey(it) }
        val items = (ordered + positioned + rest).map { id ->
            val saved = savedLayouts[id]
            DashCardSpec(
                id = id,
                c = 1,
                r = 1,
                w = clampDashWidth(saved?.w ?: defaultDashWidth(id)),
                h = (saved?.h ?: defaultDashHeight(id)).coerceAtLeast(1),
            )
        }
        return placeDashCards(items)
    }

    /** Ordnet Karten im 12-Spalten-Raster von oben links an (wie `placeLayout` der Web-App). */
    fun placeDashCards(items: List<DashCardSpec>): List<DashCardSpec> {
        val occupied = HashSet<Long>()
        fun cell(c: Int, r: Int): Long = (r.toLong() shl 8) or c.toLong()
        fun free(c: Int, r: Int, w: Int, h: Int): Boolean {
            for (rr in r until r + h) {
                for (cc in c until c + w) {
                    if (occupied.contains(cell(cc, rr))) return false
                }
            }
            return true
        }
        return items.map { item ->
            val w = clampDashWidth(item.w)
            val h = item.h.coerceAtLeast(1)
            var r = 1
            var c = 1
            var placed = false
            while (!placed) {
                var cc = 1
                while (cc <= DASH_COLS - w + 1) {
                    if (free(cc, r, w, h)) {
                        c = cc
                        placed = true
                        break
                    }
                    cc += 1
                }
                if (!placed) r += 1
            }
            for (rr in r until r + h) {
                for (cc in c until c + w) occupied.add(cell(cc, rr))
            }
            item.copy(c = c, r = r, w = w, h = h)
        }
    }

    /** „Nächste Frist“ wie im Web: offene Klausuren und Abgaben ab heute, nach Datum sortiert. */
    fun nextDeadlines(data: UserData, todayIso: String, limit: Int = 3): List<DashDeadline> {
        val today = normalizeIsoDate(todayIso) ?: todayIso
        return data.todos.mapNotNull { todo ->
            if (todo.done) return@mapNotNull null
            val group = groupOf(todo.type)
            if (group != DueGroup.ABGABE && group != DueGroup.KLAUSUR) return@mapNotNull null
            val rawDate = todo.date?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val due = normalizeIsoDate(rawDate) ?: return@mapNotNull null
            if (due < today) return@mapNotNull null
            val days = daysBetweenIso(today, due) ?: return@mapNotNull null
            DashDeadline(
                id = todo.id,
                title = todo.title.trim().ifEmpty { "Ohne Titel" },
                group = group,
                days = days,
                big = when (days) {
                    0 -> "Heute"
                    1 -> "Morgen"
                    else -> days.toString()
                },
                dateLabel = formatDotDate(due),
                time = todo.time?.trim()?.takeIf { it.isNotEmpty() },
            )
        }
            .sortedWith(
                compareBy<DashDeadline> { it.days }
                    .thenBy { it.time ?: "99:99" }
                    .thenBy { it.title.lowercase(Locale.GERMANY) },
            )
            .take(limit.coerceAtLeast(0))
    }

    /** „Countdown“ wie im Web: je Art die nächsten drei offenen Einträge, nach Frist sortiert. */
    fun countdownGroups(data: UserData, todayIso: String, perGroup: Int = 3): List<DashCountdownGroup> {
        val today = normalizeIsoDate(todayIso) ?: todayIso
        return listOf(DueGroup.TODO, DueGroup.ABGABE, DueGroup.KLAUSUR).map { group ->
            val items = data.todos.mapNotNull { todo ->
                if (todo.done || groupOf(todo.type) != group) return@mapNotNull null
                val rawDate = todo.date?.trim()?.takeIf { it.isNotEmpty() }
                val due = rawDate?.let { normalizeIsoDate(it) ?: return@mapNotNull null }
                if (due != null && due < today) return@mapNotNull null
                DashCountdownItem(
                    id = todo.id,
                    title = todo.title.trim().ifEmpty { "Ohne Titel" },
                    days = due?.let { daysBetweenIso(today, it) },
                    hasDate = due != null,
                )
            }
                .sortedWith(
                    compareBy<DashCountdownItem> { if (it.hasDate) 0 else 1 }
                        .thenBy { it.days ?: Int.MAX_VALUE }
                        .thenBy { it.title.lowercase(Locale.GERMANY) },
                )
                .take(perGroup.coerceAtLeast(0))
            DashCountdownGroup(group = group, items = items)
        }
    }

    private val WEEKDAY_LONG = listOf(
        "Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag",
    )
    private val WDH_TAGE = intArrayOf(3, 7, 21)
    private const val WDH_MAX = 120
    private const val WOCHE_STUNDEN_MAX = 7f
    private const val DEFAULT_DURATION_MIN = 60

    /**
     * „Klausur-Bereitschaft & Wochenlast“ wie `cockpitDaten`/`pruefungsreife`/`weekLast` der Web-App.
     * Ohne Module gibt es die Karte im Web nicht (`null`).
     */
    fun cockpit(data: UserData, todayIso: String): DashCockpit? {
        if (data.modules.isEmpty()) return null
        val today = normalizeIsoDate(todayIso) ?: todayIso
        val ready = data.modules.entries
            .filter { (_, module) -> module.archived != true }
            .mapNotNull { (name, module) -> readyItem(data, name, module, today) }
            .sortedWith(compareBy<DashReadyItem> { it.days }.thenBy { it.score })
        val avg = if (ready.isEmpty()) null else Math.round(ready.sumOf { it.score }.toDouble() / ready.size).toInt()
        return DashCockpit(ready = ready, avg = avg, load = weekLoad(data, today))
    }

    private fun readyItem(data: UserData, name: String, module: Module, todayIso: String): DashReadyItem? {
        val examDate = data.todos
            .filter { todo ->
                !todo.done && todo.module == name && todo.type.trim().lowercase(Locale.ROOT) == "klausur"
            }
            .mapNotNull { todo -> todo.date?.trim()?.let { normalizeIsoDate(it) } }
            .filter { it >= todayIso }
            .minOrNull() ?: return null
        val total = module.topics.size
        val done = module.topics.count { topicComplete(it) }
        val offen = maxOf(0, total - done)
        val topicPct = if (total > 0) done.toDouble() / total else 0.0
        val coverage = minOf(1.0, module.notes.size.toDouble() / maxOf(4, total * 2))
        val gaps = module.notes.sumOf { note ->
            noteGaps(note).count { !it.done && it.text.trim().isNotEmpty() }
        } + module.topics.sumOf { topic ->
            topic.luecken.orEmpty().count { !it.done && it.text.trim().isNotEmpty() }
        }
        val due = repeatDueCount(module, todayIso)
        val tage = maxOf(0, daysBetweenIso(todayIso, examDate) ?: 0)
        val raw = topicPct * 0.55 + coverage * 0.2 + 0.17 -
            minOf(0.22, gaps * 0.035) - minOf(0.12, due * 0.025)
        val score = Math.round(raw * 100).toInt().coerceIn(0, 100)
        val status = when {
            score >= 75 -> "bereit"
            score >= 45 -> "auf Kurs"
            tage <= 14 -> "kritisch"
            else -> "im Aufbau"
        }
        val statusColor = when (status) {
            "bereit" -> 0xFF22C55EL
            "kritisch" -> 0xFFF43F5EL
            "auf Kurs" -> 0xFFF59E0BL
            else -> 0xFF60A5FAL
        }
        val next = when {
            total == 0 -> "Themen im Protokoll anlegen"
            topicPct < 0.7 -> "$offen ${if (offen == 1) "Thema" else "Themen"} durchgehen"
            gaps > 0 -> "$gaps ${if (gaps == 1) "Wissenslücke" else "Wissenslücken"} klären"
            else -> "Probeklausur schreiben"
        }
        return DashReadyItem(
            name = name,
            colorArgb = WeekLogic.moduleColorArgb(name, data.modules),
            status = status,
            statusColorArgb = statusColor,
            days = tage,
            score = score,
            next = next,
        )
    }

    private fun topicComplete(topic: Topic): Boolean {
        val stand = topic.stand?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (stand.isNotEmpty()) return stand == "fertig"
        return (topic.extras["done"] as? JsonPrimitive)?.booleanOrNull == true
    }

    /** Wissenslücken einer Notiz wie `noteUnklar` der Web-App (neue Liste, älteres Textfeld). */
    private fun noteGaps(note: Note): List<NoteGap> {
        note.unklarList?.let { return it }
        val legacyDone = (note.extras["unklarErledigt"] as? JsonPrimitive)?.booleanOrNull == true
        return (note.unklar ?: "").split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapIndexed { index, text -> NoteGap(id = note.id + "-u" + index, text = text, done = legacyDone) }
    }

    /** Fällige Auffrischungen eines Moduls wie `wiederholungen` der Web-App. */
    private fun repeatDueCount(module: Module, todayIso: String): Int = module.notes.count { note ->
        val legacy = note.unklar?.trim().orEmpty()
        if (note.done.isNullOrBlank() && legacy.isEmpty() && noteGaps(note).isEmpty()) return@count false
        val repeats = note.extras["wiederholt"] as? JsonArray
        val lastRepeat = repeats?.lastOrNull()
            ?.let { (it as? JsonPrimitive)?.contentOrNull?.trim() }
            ?.takeIf { it.isNotEmpty() }
        val createdIso = note.created?.let { millis ->
            val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            format.format(Date(millis))
        }
        val base = lastRepeat
            ?: createdIso
            ?: note.date?.trim()?.takeIf { it.isNotEmpty() }
            ?: return@count false
        val iv = (note.extras["wdhIv"] as? JsonPrimitive)?.intOrNull
        val stufe = if (iv != null && iv >= 1) {
            minOf(WDH_MAX, Math.round(iv.toDouble()).toInt())
        } else {
            WDH_TAGE[minOf(repeats?.size ?: 0, WDH_TAGE.size - 1)]
        }
        val tage = daysBetweenIso(base, todayIso) ?: return@count false
        tage >= stufe
    }

    /** Last der nächsten sieben Tage wie `weekLast` der Web-App (Termine plus offene Aufgaben mit Zeit). */
    fun weekLoad(data: UserData, todayIso: String): List<DashLoadDay> {
        val today = normalizeIsoDate(todayIso) ?: todayIso
        return (0 until 7).map { offset ->
            val dateIso = addDaysIso(today, offset) ?: today
            val events = data.events.filter { it.date == dateIso && it.cancelled != true }
            val eventMinutes = events.sumOf { maxOf(0, it.end - it.start) }
            val open = data.todos.filter { !it.done && it.date?.trim() == dateIso }
            val taskMinutes = open.sumOf { todo ->
                if (!todo.time.isNullOrBlank()) todo.duration?.takeIf { it > 0 } ?: DEFAULT_DURATION_MIN else 0
            }
            val exams = open.count { it.type.trim().lowercase(Locale.ROOT) == "klausur" }
            val hours = (eventMinutes + taskMinutes) / 60f
            val warn = hours > WOCHE_STUNDEN_MAX || open.size >= 4 || exams > 0
            val calendar = parseIsoToCalendar(dateIso)
            val weekdayIndex = if (calendar != null) {
                (calendar.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
            } else {
                offset % 7
            }
            DashLoadDay(
                dateIso = dateIso,
                weekdayShort = WeekLogic.WEEKDAY_SHORT[weekdayIndex],
                weekdayLong = WEEKDAY_LONG[weekdayIndex],
                hours = hours,
                due = open.size,
                exams = exams,
                warn = warn,
            )
        }
    }

    /** „Diese Woche“ wie `rueckblickCardDaten` der Web-App: seit Montag erledigte Aufgaben, Protokolle, Termine. */
    fun weekReview(data: UserData, todayIso: String): DashWeekReview {
        val today = normalizeIsoDate(todayIso) ?: todayIso
        val calendar = parseIsoToCalendar(today) ?: return DashWeekReview(emptyList(), 0, 0, 0)
        val monday = calendar.clone() as Calendar
        monday.add(Calendar.DAY_OF_MONTH, -((monday.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7))
        val from = formatIso(monday)
        fun inRange(raw: String?): Boolean {
            val value = raw?.trim().orEmpty()
            return value.isNotEmpty() && value >= from && value <= today
        }
        fun doneDay(todo: Todo): String =
            todo.doneAt?.trim()?.takeIf { it.isNotEmpty() } ?: todo.date?.trim().orEmpty()

        val done = data.todos
            .filter { it.done && inRange(doneDay(it)) }
            .sortedByDescending { doneDay(it) }
        val rows = done.take(4).map { todo ->
            DashWeekDone(
                id = todo.id,
                title = todo.title.trim().ifEmpty { "Ohne Titel" },
                colorArgb = groupColor(data.settings.plan, groupOf(todo.type)),
            )
        }
        val notesCount = data.modules.values.sumOf { module -> module.notes.count { inRange(it.date) } }
        val eventsCount = data.events.count { inRange(it.date) }
        return DashWeekReview(
            done = rows,
            doneCount = done.size,
            notesCount = notesCount,
            eventsCount = eventsCount,
        )
    }

    private fun formatIso(calendar: Calendar): String = String.format(
        Locale.US,
        "%04d-%02d-%02d",
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH) + 1,
        calendar.get(Calendar.DAY_OF_MONTH),
    )

    private fun addDaysIso(isoDate: String, days: Int): String? {
        val calendar = parseIsoToCalendar(isoDate) ?: return null
        calendar.add(Calendar.DAY_OF_MONTH, days)
        return formatIso(calendar)
    }

    private fun daysBetweenIso(fromIso: String, toIso: String): Int? {
        val from = parseIsoToCalendar(fromIso) ?: return null
        val to = parseIsoToCalendar(toIso) ?: return null
        return ((to.timeInMillis - from.timeInMillis) / 86_400_000L).toInt()
    }

    private fun formatDotDate(isoDate: String): String {
        val calendar = parseIsoToCalendar(isoDate)
        return if (calendar == null) {
            isoDate
        } else {
            String.format(
                Locale.US,
                "%02d.%02d.%04d",
                calendar.get(Calendar.DAY_OF_MONTH),
                calendar.get(Calendar.MONTH) + 1,
                calendar.get(Calendar.YEAR),
            )
        }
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
