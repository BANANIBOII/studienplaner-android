package de.bananiboii.studienplaner.ui.coach

import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Note
import de.bananiboii.studienplaner.data.NoteGap
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.data.Topic
import de.bananiboii.studienplaner.data.TopicGap
import de.bananiboii.studienplaner.data.TopicQuote
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.data.UserDataEdits
import de.bananiboii.studienplaner.ui.modules.GapSource
import de.bananiboii.studienplaner.ui.modules.ModuleLogic
import de.bananiboii.studienplaner.ui.today.DashLoadDay
import de.bananiboii.studienplaner.ui.today.DashReadyItem
import de.bananiboii.studienplaner.ui.today.TodayLogic
import de.bananiboii.studienplaner.ui.week.WeekLogic
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

enum class CardReviewResult { KNOWN, AGAIN }

data class CoachCardItem(
    val id: String,
    val title: String,
    val note: String?,
    val colorArgb: Long,
)

data class CoachCardGroup(
    val module: String?,
    val colorArgb: Long,
    val cards: List<CoachCardItem>,
)

data class CoachGapItem(
    val id: String,
    val text: String,
    val sourceType: GapSource,
    val sourceTitle: String,
    val module: String = "",
    val gapKey: String = "",
    val displayTitle: String = "",
)

data class CoachGapGroup(
    val module: String,
    val colorArgb: Long,
    val gaps: List<CoachGapItem>,
)

data class CoachOverview(
    val cardGroups: List<CoachCardGroup>,
    val gapGroups: List<CoachGapGroup>,
) {
    val dueCardCount: Int get() = cardGroups.sumOf { it.cards.size }
    val gapCount: Int get() = gapGroups.sumOf { it.gaps.size }
    val isEmpty: Boolean get() = dueCardCount == 0 && gapCount == 0
}

/** Eine Karte für die Üben-Abfrage: Frage (Titel), Antwort (Notiz) und Fach. */
data class CoachPracticeCard(
    val id: String,
    val question: String,
    val answer: String?,
    val url: String?,
    val module: String?,
    val colorArgb: Long,
)

enum class CoachTopicState { OPEN, IN_PROGRESS, DONE }

enum class CoachConfidence { SECURE, WOBBLY, PRACTICE }

/** Ein Thema mit Stand, Sicherheit, nächster Wiederholung und Trefferquote. */
data class CoachTopicItem(
    val id: String,
    val title: String,
    val state: CoachTopicState,
    val confidence: CoachConfidence?,
    val dueInDays: Int?,
    val quoteRight: Int?,
    val quoteTotal: Int?,
    val openGapCount: Int,
)

/** Themen eines Moduls mit Fortschritt (fertige Themen von allen Themen). */
data class CoachTopicModule(
    val module: String,
    val colorArgb: Long,
    val topics: List<CoachTopicItem>,
    val doneCount: Int,
    val totalCount: Int,
    val secureCount: Int,
    val wobblyCount: Int,
    val practiceCount: Int,
) {
    val progress: Float get() = if (totalCount == 0) 0f else doneCount.toFloat() / totalCount
}

/** Ein Tag im Verlauf, wie ihn die Web-App aus `lernLog`, `wiederholt` und `checkedAt` bildet. */
data class CoachHistoryDay(
    val isoDate: String,
    val weekdayIndex: Int,
    val checked: Int,
    val reviewed: Int,
    val learned: Int,
) {
    val total: Int get() = checked + reviewed + learned
}

/** Statistik des Lerncoachs: Tagesziel, Verlauf, Serie, fällige Karten, Wiederholungen und Trefferquote. */
data class CoachStats(
    val goal: Int,
    val todayTotal: Int,
    val weekTotal: Int,
    val streak: Int,
    val maxTotal: Int,
    val history: List<CoachHistoryDay>,
    val dueCards: Int,
    val reviewUnits: Int,
    val quoteRight: Int,
    val quoteTotal: Int,
    val quoteTopics: Int,
) {
    val quotePercent: Int? get() = if (quoteTotal > 0) Math.round(quoteRight * 100.0 / quoteTotal).toInt() else null
}

/** Fokus heute wie `lernScores`/`focus` der Web-App: nächste Klausur, offene Themen, Tempo. */
data class CoachFocus(
    val name: String,
    val colorArgb: Long,
    val examIso: String,
    val days: Int,
    val openTopics: Int,
    val blocksPerDay: Int,
)

/** Freie Lernzeit heute von/bis in Minuten seit Mitternacht. */
data class CoachTimeGap(val fromMin: Int, val toMin: Int) {
    val fromLabel: String get() = CoachLogic.formatMinutes(fromMin)
    val toLabel: String get() = CoachLogic.formatMinutes(toMin)
}

/** Heute geplanter Lernblock aus `events` (room = "Lernblock"). */
data class CoachBlock(
    val eventId: String,
    val module: String,
    val title: String,
    val topicId: String?,
    val dateIso: String,
    val startMin: Int,
    val endMin: Int,
    val learned: Boolean,
    val postponedToday: Boolean,
) {
    val timeLabel: String get() = "${CoachLogic.formatMinutes(startMin)}–${CoachLogic.formatMinutes(endMin)}"
}

/** Antwort auf „Was mache ich heute?“ wie `heuteFrageUI` der Web-App. */
sealed interface CoachTodayQuestion {
    data class Block(val block: CoachBlock) : CoachTodayQuestion
    data class Topic(val item: CoachPracticeItem) : CoachTodayQuestion
    data object None : CoachTodayQuestion
}

/** Eine Zeile in „Heute üben“ wie `uebenZeileUI` der Web-App. */
data class CoachPracticeItem(
    val topicId: String,
    val module: String,
    val colorArgb: Long,
    val title: String,
    val confidence: CoachConfidence?,
    val priority: String,
    val dueInDays: Int?,
    val hasGap: Boolean,
    val zuletztLabel: String,
    val score: Double,
)

/** Ein Fach mit offenen „dran“-Themen, sortiert nach Dringlichkeit wie `uebenNachFach`. */
data class CoachPracticeGroup(
    val module: String,
    val colorArgb: Long,
    val count: Int,
    val items: List<CoachPracticeItem>,
    val bestScore: Double,
)

/** Untermodul-Zeile auf einer Modulkarte (`kinderUI` der Web-App). */
data class CoachSubmodule(
    val name: String,
    val colorArgb: Long,
    val kindLabel: String,
    val noteCount: Int,
)

/** Modulkarte im Lerncoach-Reiter wie `lcModulGridHTML` der Web-App. */
data class CoachModuleCard(
    val name: String,
    val colorArgb: Long,
    val kindId: String,
    val doneCount: Int,
    val totalCount: Int,
    val dueCount: Int,
    val examDays: Int?,
    val readiness: DashReadyItem?,
    val submodules: List<CoachSubmodule>,
) {
    val progress: Float get() = if (totalCount == 0) 0f else doneCount.toFloat() / totalCount
    val percent: Int get() = Math.round(progress * 100).toInt()
    val readyToPractice: Boolean get() = dueCount > 0
}

data class CoachModuleGroup(
    val kindId: String,
    val title: String,
    val modules: List<CoachModuleCard>,
)

/** Ein Thema mit Stand, Sicherheit, Trefferquote und offener Lücke aus einem Lernstand-Block. */
data class CoachLernstandEntry(
    val topicId: String,
    val topicTitle: String,
    val oldStand: String,
    val oldConfidence: String,
    val stand: String?,
    val confidence: String?,
    val quoteRight: Int?,
    val quoteTotal: Int?,
    val note: String,
    val gap: String,
)

data class CoachParseError(
    val raw: String,
    val reason: String,
)

data class CoachLernstandParseResult(
    val entries: List<CoachLernstandEntry>,
    val errors: List<CoachParseError>,
)

/** Ergebnis eines Lernplans: angelegte Blöcke, Anzahl offener Themen und Meldung wie im Web. */
data class CoachPlanResult(
    val data: UserData,
    val created: List<Event>,
    val openTopics: Int,
    val message: String,
)

/** Ergebnis einer freien Lernzeit-Lücke. */
data class CoachGapPlanResult(
    val data: UserData,
    val event: Event?,
    val message: String,
)

/** Ein Vorschlag der Wochenplanung (`weekPlanProposal`): offenes Thema als 60-Minuten-Lernblock. */
data class CoachWeekPlanItem(
    val module: String,
    val topicId: String,
    val topic: String,
    val dateIso: String,
    val weekdayLong: String,
    val startMin: Int,
    val endMin: Int,
)

/** Last eines Tages inklusive der geplanten Lernblöcke (`wochePlanDaten`). */
data class CoachWeekPlanDay(
    val load: DashLoadDay,
    val addedMinutes: Int,
    val totalHours: Float,
    val warn: Boolean,
) {
    val dateIso: String get() = load.dateIso
}

/** Werte für den Dialog „Woche planen“ (`wochePlanDaten`). */
data class CoachWeekPlan(
    val proposal: List<CoachWeekPlanItem>,
    val days: List<CoachWeekPlanDay>,
) {
    val warnDays: List<CoachWeekPlanDay> get() = days.filter { it.warn }
}

/** Ergebnis der Wochenplanung: angelegte Lernblöcke und Meldung wie im Web. */
data class CoachWeekPlanApplyResult(
    val data: UserData,
    val created: List<Event>,
    val message: String,
)

/** Das dringendste Thema für „Jetzt dran“ (`jetztDranDaten`). */
data class CoachNowTopic(
    val module: String,
    val topicId: String,
    val title: String,
    val examDays: Int?,
    val gapText: String?,
)

/** Eine Notiz in der Themen-Detailansicht (`noteBlock`): Datum, Text und offene Fragen. */
data class CoachTopicNote(
    val id: String,
    val dateLabel: String?,
    val text: String,
    val openGaps: List<String>,
)

/** Werte der Themen-Detailansicht (`topicDetailDaten`). */
data class CoachTopicDetail(
    val module: String,
    val topicId: String,
    val title: String,
    val colorArgb: Long,
    val complete: Boolean,
    val confidence: CoachConfidence?,
    val zuletztLabel: String,
    val notes: List<CoachTopicNote>,
)

/**
 * Reine Logik für den Lerncoach: fällige Karten (Üben mit Warteschlange), offene Wissenslücken,
 * Themen je Modul mit Fortschritt und Statistik, dazu die Bereiche der Web-App:
 * Klausur-Bereitschaft, Fokus, freie Lernzeit, Heute üben, Lernblöcke/Lernplan, „Später“,
 * Lernstand-Übernahme aus KI/Notizen und Lernbalken.
 * Die Wiederholungsstufen entsprechen der Web-App: 3, 7, 21 Tage; „Nochmal“ setzt auf 1 Tag.
 * Gespeichert werden dieselben Felder wie in der Web-App: `nextReview`, `wdhIv`, `lernLog`, `nichtHeute`, `aufschub`, `zuletzt`.
 */
object CoachLogic {
    val STAGES: List<Int> = listOf(3, 7, 21)
    const val AGAIN_DAYS: Int = 1
    const val HISTORY_DAYS: Int = 14
    const val APPOINTMENT_MINUTES: Int = 45
    val LERNPLAN_LENGTHS: List<Int> = listOf(30, 45, 60, 90)
    private const val DEFAULT_GOAL: Int = 3
    private const val LERN_LOG_DAYS: Int = 60
    private const val DAY_MILLIS: Long = 86_400_000L
    private const val WDH_MAX: Int = 120
    private const val DEFAULT_DURATION_MIN: Int = 60
    private const val LERNPLAN_BEGIN: Int = 17 * 60
    private const val WEEK_HOURS_MAX: Float = 7f
    private val WEEKDAY_NAMES = listOf(
        "Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag",
    )

    fun overview(data: UserData, todayIso: String): CoachOverview {
        val cardBuckets = LinkedHashMap<String?, MutableList<CoachCardItem>>()
        data.cards.forEach { card ->
            if (!isDue(card.nextReview, todayIso)) return@forEach
            val module = card.module?.trim()?.takeIf { it.isNotEmpty() }
            val color = WeekLogic.parseColorArgb(card.color)
                ?: if (module != null) WeekLogic.moduleColorArgb(module, data.modules) else WeekLogic.FALLBACK_COLOR
            cardBuckets.getOrPut(module) { ArrayList() }.add(
                CoachCardItem(
                    id = card.id,
                    title = card.title.trim(),
                    note = card.note?.trim()?.takeIf { it.isNotEmpty() },
                    colorArgb = color,
                ),
            )
        }
        val cardGroups = cardBuckets.map { (module, cards) ->
            CoachCardGroup(
                module = module,
                colorArgb = if (module != null) WeekLogic.moduleColorArgb(module, data.modules) else WeekLogic.FALLBACK_COLOR,
                cards = cards.sortedWith(
                    compareBy<CoachCardItem> { it.title.lowercase(Locale.GERMANY) }.thenBy { it.id },
                ),
            )
        }.sortedWith(
            compareBy<CoachCardGroup> { it.module == null }
                .thenBy { it.module?.lowercase(Locale.GERMANY) ?: "" },
        )

        val gapGroups = data.modules.entries
            .sortedBy { it.key.lowercase(Locale.GERMANY) }
            .mapNotNull { (name, module) ->
                val gaps = ModuleLogic.detail(name, module).gaps
                    .filter { !it.done }
                    .map { gap ->
                        val displayTitle = when (gap.sourceType) {
                            GapSource.MODULE -> "$name · offene Lücke"
                            GapSource.TOPIC -> "$name · ${gap.sourceTitle} · offene Lücke"
                            GapSource.NOTE -> if (DATE_LABEL.matches(gap.sourceTitle)) {
                                "$name · ${gap.sourceTitle}"
                            } else {
                                "$name · ${gap.sourceTitle} · offene Lücke"
                            }
                        }
                        CoachGapItem(
                            id = "$name:${gap.id}",
                            text = gap.text,
                            sourceType = gap.sourceType,
                            sourceTitle = gap.sourceTitle,
                            module = name,
                            gapKey = gap.id,
                            displayTitle = displayTitle,
                        )
                    }
                if (gaps.isEmpty()) {
                    null
                } else {
                    CoachGapGroup(
                        module = name,
                        colorArgb = WeekLogic.moduleColorArgb(name, data.modules),
                        gaps = gaps,
                    )
                }
            }

        return CoachOverview(cardGroups = cardGroups, gapGroups = gapGroups)
    }

    /** Fällig ohne Termin, bei ungültigem Termin oder wenn der Termin heute oder früher liegt. */
    fun isDue(nextReview: String?, todayIso: String): Boolean {
        val due = normalizeIsoDate(nextReview) ?: return true
        val today = normalizeIsoDate(todayIso) ?: return true
        return due <= today
    }

    fun nextIntervalDays(previousIntervalDays: Int?, result: CardReviewResult): Int = when (result) {
        CardReviewResult.AGAIN -> AGAIN_DAYS
        CardReviewResult.KNOWN -> when {
            previousIntervalDays == null || previousIntervalDays < STAGES[0] -> STAGES[0]
            previousIntervalDays < STAGES[1] -> STAGES[1]
            else -> STAGES[2]
        }
    }

    /**
     * Setzt `nextReview` und `wdhIv` der Karte; alle übrigen Felder bleiben erhalten.
     * Zusätzlich zählt jede bewertete Wiederholung als eine Einheit im `lernLog` des Kartenfachs
     * (dasselbe Feld und dieselbe 60-Tage-Grenze wie in der Web-App). Ohne Fach bleibt sie ungezählt.
     */
    fun reviewCard(
        data: UserData,
        cardId: String,
        result: CardReviewResult,
        todayIso: String,
        nowMillis: Long,
    ): UserData {
        val card = data.cards.firstOrNull { it.id == cardId } ?: return data
        val interval = nextIntervalDays(card.wdhIv, result)
        val today = normalizeIsoDate(todayIso) ?: return data
        val nextReview = addDaysIso(today, interval) ?: return data
        val updated = card.copy(nextReview = nextReview, wdhIv = interval)
        val moduleName = card.module?.trim()?.takeIf { it.isNotEmpty() }
        val modules = if (moduleName != null && data.modules.containsKey(moduleName)) {
            data.modules.mapValues { (name, module) ->
                if (name == moduleName) module.copy(lernLog = addLernUnits(module.lernLog, today, 1)) else module
            }
        } else {
            data.modules
        }
        return data.copy(
            cards = data.cards.map { if (it.id == cardId) updated else it },
            modules = modules,
            updatedAt = nowMillis,
        )
    }

    /** Warteschlange fürs Üben: alle heute fälligen Karten in derselben Reihenfolge wie die Gruppen. */
    fun practiceQueue(data: UserData, todayIso: String): List<CoachPracticeCard> =
        overview(data, todayIso).cardGroups.flatMap { group ->
            group.cards.mapNotNull { item -> practiceCard(data, item.id) }
        }

    /** Eine Karte für die Abfrage, unabhängig vom Termin (auch für „Nochmal“ in der Warteschlange). */
    fun practiceCard(data: UserData, cardId: String): CoachPracticeCard? {
        val card = data.cards.firstOrNull { it.id == cardId } ?: return null
        val module = card.module?.trim()?.takeIf { it.isNotEmpty() }
        return CoachPracticeCard(
            id = card.id,
            question = card.title.trim(),
            answer = card.note?.trim()?.takeIf { it.isNotEmpty() },
            url = card.url?.trim()?.takeIf { it.isNotEmpty() },
            module = module,
            colorArgb = if (module != null) WeekLogic.moduleColorArgb(module, data.modules) else WeekLogic.FALLBACK_COLOR,
        )
    }

    /** Themen aller nicht archivierten Module, die Themen haben, nach Modulname sortiert. */
    fun topicModules(data: UserData, todayIso: String): List<CoachTopicModule> =
        data.modules.entries
            .filter { it.value.archived != true && it.value.topics.isNotEmpty() }
            .sortedBy { it.key.lowercase(Locale.GERMANY) }
            .map { (name, module) ->
                val topics = module.topics.map { topic -> topicItem(topic, todayIso) }
                CoachTopicModule(
                    module = name,
                    colorArgb = WeekLogic.moduleColorArgb(name, data.modules),
                    topics = topics,
                    doneCount = topics.count { it.state == CoachTopicState.DONE },
                    totalCount = topics.size,
                    secureCount = topics.count { it.confidence == CoachConfidence.SECURE },
                    wobblyCount = topics.count { it.confidence == CoachConfidence.WOBBLY },
                    practiceCount = topics.count { it.confidence == CoachConfidence.PRACTICE },
                )
            }

    private fun topicItem(topic: Topic, todayIso: String): CoachTopicItem {
        val state = when (topic.stand?.trim()?.lowercase(Locale.GERMANY)) {
            "fertig" -> CoachTopicState.DONE
            "dran" -> CoachTopicState.IN_PROGRESS
            else -> CoachTopicState.OPEN
        }
        val confidence = confidenceOf(topic.sicher)
        val due = topic.nextReview?.let { normalizeIsoDate(it) }?.let { daysBetween(todayIso, it) }
        val right = topic.quote?.r
        val total = topic.quote?.g
        val hasQuote = right != null && total != null && right >= 0 && total > 0
        return CoachTopicItem(
            id = topic.id,
            title = topic.title.trim(),
            state = state,
            confidence = confidence,
            dueInDays = due,
            quoteRight = if (hasQuote) right else null,
            quoteTotal = if (hasQuote) total else null,
            openGapCount = topic.luecken.orEmpty().count { !it.done && it.text.isNotBlank() },
        )
    }

    // ---------- Klausur-Bereitschaft, Fokus und freie Lernzeit (wie 07-lerncoach.js) ----------

    /** Nächste offene Klausur eines Moduls (`klausurOf` der Web-App). */
    fun examDateIso(data: UserData, moduleName: String, todayIso: String): String? {
        val today = normalizeIsoDate(todayIso) ?: todayIso
        return data.todos
            .filter { todo ->
                !todo.done &&
                    todo.type.trim().lowercase(Locale.GERMANY) == "klausur" &&
                    todo.module == moduleName
            }
            .mapNotNull { todo -> normalizeIsoDate(todo.date?.trim()) }
            .filter { it >= today }
            .minOrNull()
    }

    /** „Klausur-Bereitschaft“ wie `pruefungsreife`: dieselbe Rechnung wie das Dashboard-Cockpit. */
    fun readiness(data: UserData, todayIso: String): List<DashReadyItem> =
        TodayLogic.cockpit(data, todayIso)?.ready.orEmpty()

    /**
     * Fokus heute wie `lernScores`: offene Themen geteilt durch Tage bis zur Klausur,
     * absteigend sortiert. Nur Module mit offener Klausur.
     */
    fun focus(data: UserData, todayIso: String, only: String? = null): CoachFocus? {
        val today = normalizeIsoDate(todayIso) ?: todayIso
        val scored = data.modules.entries
            .filter { (name, module) -> module.archived != true && (only == null || name == only) }
            .mapNotNull { (name, module) ->
                val exam = examDateIso(data, name, today) ?: return@mapNotNull null
                val open = module.topics.count { !topicComplete(it) }
                val days = max(1, daysBetween(today, exam) ?: 1)
                val score = open.toDouble() / days
                CoachFocus(
                    name = name,
                    colorArgb = WeekLogic.moduleColorArgb(name, data.modules),
                    examIso = exam,
                    days = days,
                    openTopics = open,
                    blocksPerDay = ceil(score).toInt(),
                ) to score
            }
            .sortedByDescending { it.second }
        return scored.firstOrNull()?.first
    }

    /**
     * Freie Lücken von mindestens 45 Minuten zwischen den Vorlesungen von heute.
     * Aufgaben mit Uhrzeit blockieren die Zeit genauso wie Termine (`freieLuecken`).
     */
    fun freeGaps(data: UserData, todayIso: String, nowMinutes: Int): List<CoachTimeGap> {
        val today = normalizeIsoDate(todayIso) ?: todayIso
        data class Busy(val start: Int, val end: Int)
        val busy = ArrayList<Busy>()
        data.events.filter { it.date == today && it.cancelled != true && it.end > it.start }
            .forEach { busy.add(Busy(it.start, it.end)) }
        data.todos.filter { it.date?.trim() == today && !it.done }
            .forEach { todo ->
                val start = parseMinutes(todo.time) ?: return@forEach
                val duration = todo.duration?.takeIf { it > 0 } ?: DEFAULT_DURATION_MIN
                busy.add(Busy(start, start + duration))
            }
        busy.sortBy { it.start }
        val out = ArrayList<CoachTimeGap>()
        for (index in 0 until busy.size - 1) {
            val from = max(busy[index].end, nowMinutes)
            val to = busy[index + 1].start
            if (to - from >= APPOINTMENT_MINUTES) out.add(CoachTimeGap(from, to))
        }
        return out
    }

    /** Heute geplante Lernblöcke, die nicht auf heute verschoben wurden (`heuteLernblockDaten`). */
    fun todayBlocks(data: UserData, todayIso: String, only: String? = null): List<CoachBlock> {
        val today = normalizeIsoDate(todayIso) ?: todayIso
        return data.events
            .filter { event ->
                event.room == "Lernblock" &&
                    event.date == today &&
                    event.extras.string("spaeter") != today &&
                    (only == null || event.name == only)
            }
            .sortedBy { it.start }
            .map { event ->
                CoachBlock(
                    eventId = event.id,
                    module = event.name,
                    title = event.desc.orEmpty().removePrefix("Lernblock · ").trim().ifEmpty { event.name },
                    topicId = event.topicId,
                    dateIso = event.date,
                    startMin = event.start,
                    endMin = event.end,
                    learned = event.extras.boolean("gelernt") == true,
                    postponedToday = event.extras.string("spaeter") == today,
                )
            }
    }

    /** „Was mache ich heute?“: erster unerledigter Lernblock heute, sonst dringendstes Thema. */
    fun todayQuestion(data: UserData, todayIso: String, only: String? = null): CoachTodayQuestion {
        val block = todayBlocks(data, todayIso, only).firstOrNull { !it.learned }
        if (block != null) return CoachTodayQuestion.Block(block)
        val top = practiceItems(data, todayIso, only).firstOrNull()
        return if (top != null) CoachTodayQuestion.Topic(top) else CoachTodayQuestion.None
    }

    // ---------- Heute üben (Themen nach Dringlichkeit, „Später“, Gelernt) ----------

    /** Alle übbaren „dran“-Themen nach Dringlichkeit (`uebenListe` der Web-App). */
    fun practiceItems(data: UserData, todayIso: String, only: String? = null): List<CoachPracticeItem> {
        val today = normalizeIsoDate(todayIso) ?: todayIso
        data class Scored(val item: CoachPracticeItem)

        val scored = ArrayList<Scored>()
        data.modules.forEach { (name, module) ->
            if (module.archived == true || (only != null && name != only)) return@forEach
            val exam = examDateIso(data, name, today)
            val urgency = if (exam != null) 1.0 + 14.0 / max(1, daysBetween(today, exam) ?: 1) else 1.0
            val ects = module.ects?.takeIf { it != 0.0 } ?: 3.0
            val ectsWeight = max(1.0, ects) / 3.0
            module.topics.forEach { topic ->
                if ((topic.stand?.trim()?.lowercase(Locale.GERMANY) ?: "offen") != "dran") return@forEach
                if (topic.nichtHeute?.trim() == today) return@forEach
                val overdue = topic.nextReview?.let { normalizeIsoDate(it) }
                    ?.let { max(0, daysBetween(it, today) ?: 0) } ?: 0
                val postpone = 1.0 + 0.6 * min(5, topic.aufschub ?: 0) + 0.25 * min(7, overdue)
                val priorityWeight = when (topic.prio?.trim()?.lowercase(Locale.GERMANY)) {
                    "hoch" -> 3.0
                    "niedrig" -> 1.0
                    else -> 2.0
                }
                val confidenceWeight = when (confidenceOf(topic.sicher)) {
                    CoachConfidence.SECURE -> 1.0
                    CoachConfidence.WOBBLY -> 2.0
                    CoachConfidence.PRACTICE -> 3.0
                    null -> 2.0
                }
                val score = priorityWeight * confidenceWeight * urgency * postpone * ectsWeight
                val due = topicDueDays(name, module, topic, today)
                val gapText = openGapForTopic(module, topic)
                scored.add(
                    Scored(
                        CoachPracticeItem(
                            topicId = topic.id,
                            module = name,
                            colorArgb = WeekLogic.moduleColorArgb(name, data.modules),
                            title = topic.title.trim(),
                            confidence = confidenceOf(topic.sicher),
                            priority = topic.prio?.trim()?.lowercase(Locale.GERMANY) ?: "mittel",
                            dueInDays = due,
                            hasGap = gapText != null,
                            zuletztLabel = zuletztText(module, topic, today),
                            score = score,
                        ),
                    ),
                )
            }
        }
        return scored.map { it.item }.sortedByDescending { it.score }
    }

    /** „Heute üben“ nach Fach gruppiert; Fach mit dringendstem Thema zuerst (`uebenNachFach`). */
    fun practiceGroups(data: UserData, todayIso: String, only: String? = null): List<CoachPracticeGroup> {
        val grouped = LinkedHashMap<String, MutableList<CoachPracticeItem>>()
        practiceItems(data, todayIso, only).forEach { item ->
            grouped.getOrPut(item.module) { ArrayList() }.add(item)
        }
        return grouped.map { (module, items) ->
            CoachPracticeGroup(
                module = module,
                colorArgb = WeekLogic.moduleColorArgb(module, data.modules),
                count = items.size,
                items = items,
                bestScore = items.maxOfOrNull { it.score } ?: 0.0,
            )
        }.sortedByDescending { it.bestScore }
    }

    /** Setzt Sicherheit und Stand eines Themas wie `setzeGelernt`/`themaGelernt` der Web-App. */
    fun setTopicConfidence(
        data: UserData,
        moduleName: String,
        topicId: String,
        confidence: CoachConfidence,
        todayIso: String,
        nowMillis: Long,
    ): UserData {
        val today = normalizeIsoDate(todayIso) ?: return data
        val module = data.modules[moduleName] ?: return data
        val topic = module.topics.firstOrNull { it.id == topicId } ?: return data
        val interval = intervalForConfidence(confidence, topic.sicher)
        val nextReview = addDaysIso(today, interval) ?: return data
        val stand = topic.stand?.trim()?.lowercase(Locale.GERMANY).orEmpty()
        val updated = topic.copy(
            sicher = confidenceValue(confidence),
            stand = if (stand.isEmpty() || stand == "offen") "dran" else topic.stand,
            wdhIv = interval,
            nextReview = nextReview,
            nichtHeute = null,
            aufschub = 0,
            zuletzt = today,
        )
        val updatedModule = module.copy(
            topics = module.topics.map { if (it.id == topicId) updated else it },
            lernLog = addLernUnits(module.lernLog, today, 1),
        )
        return data.copy(
            modules = data.modules.mapValues { (name, value) -> if (name == moduleName) updatedModule else value },
            updatedAt = nowMillis,
        )
    }

    /** „Später“/„Heute nicht“ für ein Thema (`themaSpaeter`): heute ausblenden, Aufschub zählen. */
    fun snoozeTopic(data: UserData, moduleName: String, topicId: String, todayIso: String, nowMillis: Long): UserData {
        val today = normalizeIsoDate(todayIso) ?: return data
        val module = data.modules[moduleName] ?: return data
        val topic = module.topics.firstOrNull { it.id == topicId } ?: return data
        val updated = topic.copy(nichtHeute = today, aufschub = (topic.aufschub ?: 0) + 1)
        return data.copy(
            modules = data.modules.mapValues { (name, value) ->
                if (name == moduleName) {
                    value.copy(topics = value.topics.map { if (it.id == topicId) updated else it })
                } else {
                    value
                }
            },
            updatedAt = nowMillis,
        )
    }

    /** „Heute nicht“ für einen Lernblock (`lernblockSpaeter`): Termin und Thema verschieben. */
    fun snoozeLernblock(data: UserData, eventId: String, todayIso: String, nowMillis: Long): UserData {
        val today = normalizeIsoDate(todayIso) ?: return data
        val event = data.events.firstOrNull { it.id == eventId } ?: return data
        val updatedExtras = event.extras.with("spaeter", JsonPrimitive(today))
        val updatedEvent = event.copy(extras = updatedExtras)
        var result = data.copy(
            events = data.events.map { if (it.id == eventId) updatedEvent else it },
            updatedAt = nowMillis,
        )
        val topicId = event.topicId
        if (topicId != null) {
            result = snoozeTopic(result, event.name, topicId, today, nowMillis)
        } else {
            // Thema eventuell über den Titel finden, falls alte Blöcke keine topicId haben.
            val module = data.modules[event.name]
            val title = event.desc.orEmpty().removePrefix("Lernblock · ").trim()
            val topic = module?.topics?.firstOrNull { it.title.trim().equals(title, ignoreCase = true) }
            if (topic != null) result = snoozeTopic(result, event.name, topic.id, today, nowMillis)
        }
        return result
    }

    /** „Gelernt“ an einem Lernblock (`lernblockSetzen`): Thema bewerten und Termin markieren. */
    fun markLernblockLearned(
        data: UserData,
        eventId: String,
        confidence: CoachConfidence,
        todayIso: String,
        nowMillis: Long,
    ): UserData {
        val event = data.events.firstOrNull { it.id == eventId } ?: return data
        val module = data.modules[event.name] ?: return data
        val topic = event.topicId?.let { id -> module.topics.firstOrNull { it.id == id } }
            ?: event.desc.orEmpty().removePrefix("Lernblock · ").trim().let { title ->
                module.topics.firstOrNull { it.title.trim().equals(title, ignoreCase = true) }
            }
            ?: return data
        val withTopic = setTopicConfidence(data, event.name, topic.id, confidence, todayIso, nowMillis)
        val withEvent = withTopic.copy(
            events = withTopic.events.map { current ->
                if (current.id == eventId) {
                    current.copy(extras = current.extras.with("gelernt", JsonPrimitive(true)))
                } else {
                    current
                }
            },
            updatedAt = nowMillis,
        )
        return withEvent
    }

    /** Hakt eine offene Wissenslücke ab (`unklarok`, Schlüssel wie in `UserDataEdits.toggleGap`). */
    fun completeGap(
        data: UserData,
        moduleName: String,
        gapKey: String,
        todayIso: String,
        nowMillis: Long,
    ): UserData {
        val module = data.modules[moduleName] ?: return data
        val isDone = when {
            gapKey.startsWith("module:") ->
                module.luecken.orEmpty().firstOrNull { it.id == gapKey.removePrefix("module:") }?.done == true
            gapKey.startsWith("topic:") -> {
                val parts = gapKey.split(":", limit = 3)
                if (parts.size < 3) return data
                module.topics.firstOrNull { it.id == parts[1] }?.luecken.orEmpty()
                    .firstOrNull { it.id == parts[2] }?.done == true
            }
            gapKey.startsWith("note:") -> {
                val parts = gapKey.split(":", limit = 3)
                if (parts.size < 3) return data
                module.notes.firstOrNull { it.id == parts[1] }?.unklarList.orEmpty()
                    .firstOrNull { it.id == parts[2] }?.done == true
            }
            gapKey.startsWith("note-text:") -> false
            else -> true
        }
        if (isDone) return data
        return UserDataEdits.toggleGap(data, moduleName, gapKey, nowMillis)
    }

    // ---------- Lernplan und freie Lücke als Lernblöcke ----------

    /** Verteilt offene Themen als Lernblöcke vor die Klausur (`lernplanSlots`). */
    fun lernplanSlots(data: UserData, moduleName: String, time: String, len: Int, todayIso: String): List<CoachLernplanSlot> {
        val module = data.modules[moduleName] ?: return emptyList()
        val open = module.topics.filter { !topicComplete(it) }
        if (open.isEmpty()) return emptyList()
        val today = normalizeIsoDate(todayIso) ?: todayIso
        val exam = examDateIso(data, moduleName, today)
        val days = if (exam != null) {
            max(0, (daysBetween(today, exam) ?: 1) - 1)
        } else {
            21
        }
        val span = max(0, min(days, 3 * open.size))
        val last = exam?.let { addDaysIso(it, -1) }.orEmpty()
        val startMin = parseMinutes(time) ?: parseMinutes("17:00") ?: LERNPLAN_BEGIN
        val planned = ArrayList<CoachLernplanSlot>()
        open.forEachIndexed { index, topic ->
            val offset = if (open.size == 1) 0 else Math.round((index * span).toDouble() / (open.size - 1)).toInt()
            val date = addDaysIso(today, offset) ?: today
            val slot = placeLernBlock(data, date, startMin, len, last, planned)
            if (slot != null) {
                planned.add(slot.copy(topic = topic.title, topicId = topic.id))
            }
        }
        return planned
    }

    private fun placeLernBlock(
        data: UserData,
        date: String,
        startMin: Int,
        len: Int,
        lastDate: String,
        planned: List<CoachLernplanSlot>,
    ): CoachLernplanSlot? {
        var day = date
        var start = startMin
        repeat(80) {
            if (lastDate.isNotEmpty() && day > lastDate) return null
            if (start + len > 22 * 60) {
                day = addDaysIso(day, 1) ?: return null
                start = startMin
                return@repeat
            }
            val taken = planned.any { p -> p.dateIso == day && p.startMin < start + len && start < p.endMin }
            if (!taken && !learningSlotBusy(data, day, start, start + len)) {
                return CoachLernplanSlot(day, start, start + len, "", "")
            }
            start += 30
        }
        return null
    }

    private fun learningSlotBusy(data: UserData, dateIso: String, start: Int, end: Int): Boolean {
        if (data.events.any { event ->
                event.date == dateIso && event.cancelled != true && event.end > event.start &&
                    event.start < end && start < event.end
            }
        ) {
            return true
        }
        return data.todos.any { todo ->
            val todoStart = parseMinutes(todo.time) ?: return@any false
            val duration = todo.duration?.takeIf { it > 0 } ?: DEFAULT_DURATION_MIN
            todo.date?.trim() == dateIso && !todo.done &&
                todoStart < end && start < todoStart + duration
        }
    }

    /** Legt den Lernplan als Termine an (`data-form="lernplan"` der Web-App). */
    fun planLernblocks(
        data: UserData,
        moduleName: String,
        time: String,
        length: Int,
        todayIso: String,
        nowMillis: Long,
    ): CoachPlanResult {
        val module = data.modules[moduleName]
            ?: return CoachPlanResult(data, emptyList(), 0, "Keine freien Lernzeiten gefunden")
        val len = min(180, max(15, length.takeIf { it > 0 } ?: 60))
        val cleanTime = if (TIME_RE.matches(time.trim())) time.trim() else "17:00"
        val open = module.topics.filter { !topicComplete(it) }
        if (open.isEmpty()) {
            return CoachPlanResult(data, emptyList(), 0, "Alle Themen sind erledigt – nichts zu planen.")
        }
        val slots = lernplanSlots(data, moduleName, cleanTime, len, todayIso)
        if (slots.isEmpty()) {
            return CoachPlanResult(data, emptyList(), open.size, "Keine freien Lernzeiten gefunden")
        }
        val existingIds = data.events.map { it.id }.toMutableSet()
        val created = slots.mapIndexed { index, slot ->
            var id = "lernblock-$nowMillis-$index"
            var suffix = 0
            while (!existingIds.add(id)) {
                suffix += 1
                id = "lernblock-$nowMillis-$index-$suffix"
            }
            Event(
                id = id,
                name = moduleName,
                date = slot.dateIso,
                start = slot.startMin,
                end = slot.endMin,
                room = "Lernblock",
                desc = "Lernblock · ${slot.topic}",
                topicId = slot.topicId,
            )
        }
        val message = if (slots.size < open.size) {
            "${slots.size} Lernblöcke angelegt – für ${open.size - slots.size} Themen war vor der Klausur kein Platz mehr"
        } else {
            "${slots.size} Lernblöcke angelegt"
        }
        return CoachPlanResult(
            data = data.copy(events = data.events + created, updatedAt = nowMillis),
            created = created,
            openTopics = open.size,
            message = message,
        )
    }

    /** Plant eine freie Lücke heute als Lernblock ein (`planGap` der Web-App). */
    fun planGap(
        data: UserData,
        fromMin: Int,
        toMin: Int,
        moduleName: String?,
        todayIso: String,
        nowMinutes: Int,
        nowMillis: Long,
    ): CoachGapPlanResult {
        val today = normalizeIsoDate(todayIso) ?: todayIso
        var start = ceil(max(fromMin, nowMinutes) / 15.0).toInt() * 15
        val len = min(60, floor((toMin - start) / 15.0).toInt() * 15)
        if (len < 30) {
            return CoachGapPlanResult(data, null, "Die Lücke ist zu kurz für einen Lernblock.")
        }
        repeat(8) {
            if (!learningSlotBusy(data, today, start, start + len)) return@repeat
            start += 15
        }
        if (start + len > toMin) {
            return CoachGapPlanResult(data, null, "Die Lücke ist inzwischen belegt.")
        }
        val module = moduleName?.takeIf { data.modules.containsKey(it) }
        val event = Event(
            id = "lernblock-$nowMillis-gap",
            name = module ?: "Lernzeit",
            date = today,
            start = start,
            end = start + len,
            room = "Lernblock",
            desc = "Lernblock" + if (module != null) " · $module" else "",
        )
        val message = "Lernblock ${formatMinutes(start)}–${formatMinutes(start + len)} eingeplant"
        return CoachGapPlanResult(
            data = data.copy(events = data.events + event, updatedAt = nowMillis),
            event = event,
            message = message,
        )
    }

    // ---------- Wochenplanung, „Jetzt dran“ und Themen-Detail (wie 07-lerncoach.js) ----------

    /**
     * Vorschlag für die nächsten 7 Tage (`weekPlanProposal`): offene Themen der dringendsten
     * Module mit Klausur, höchstens ein 60-Minuten-Block pro Tag, nur in freien Zeiten und vor
     * dem letzten Tag vor der Prüfung.
     */
    fun weekPlanProposal(data: UserData, todayIso: String): List<CoachWeekPlanItem> {
        val today = normalizeIsoDate(todayIso) ?: todayIso
        data class Urgent(val name: String, val module: Module, val exam: String, val days: Int, val score: Double)
        val scores = data.modules.entries
            .filter { (_, module) -> module.archived != true }
            .mapNotNull { (name, module) ->
                val exam = examDateIso(data, name, today) ?: return@mapNotNull null
                val open = module.topics.count { !topicComplete(it) }
                val days = max(1, daysBetween(today, exam) ?: 1)
                Urgent(name, module, exam, days, open.toDouble() / days)
            }
            .sortedByDescending { it.score }
        data class Planned(val name: String, val topicId: String, val topic: String, val exam: String, val days: Int)
        val topics = ArrayList<Planned>()
        scores.forEach { score ->
            score.module.topics.filter { !topicComplete(it) }.forEach { topic ->
                topics.add(Planned(score.name, topic.id, topic.title.trim(), score.exam, score.days))
            }
        }
        if (topics.isEmpty()) return emptyList()
        topics.sortWith(
            compareBy<Planned> { it.exam }
                .thenBy { it.name.lowercase(Locale.GERMANY) },
        )
        val out = ArrayList<CoachWeekPlanItem>()
        val planned = ArrayList<CoachLernplanSlot>()
        val usedDays = HashSet<Int>()
        topics.take(12).forEachIndexed { index, item ->
            val maxOffset = max(0, min(6, item.days - 1))
            val last = addDaysIso(item.exam, -1).orEmpty()
            var placed: CoachWeekPlanItem? = null
            for (k in 0..maxOffset) {
                if (placed != null) break
                val offset = (index + k) % (maxOffset + 1)
                if (usedDays.contains(offset)) continue
                val date = addDaysIso(today, offset) ?: continue
                val slot = placeLernBlock(data, date, LERNPLAN_BEGIN, 60, last, planned) ?: continue
                val dayOffset = daysBetween(today, slot.dateIso) ?: continue
                if (dayOffset < 0 || dayOffset > 6 || usedDays.contains(dayOffset)) continue
                placed = CoachWeekPlanItem(
                    module = item.name,
                    topicId = item.topicId,
                    topic = item.topic,
                    dateIso = slot.dateIso,
                    weekdayLong = WEEKDAY_NAMES.getOrElse(weekdayIndex(slot.dateIso) ?: 0) { "" },
                    startMin = slot.startMin,
                    endMin = slot.endMin,
                )
                usedDays.add(dayOffset)
                planned.add(slot.copy(topic = item.topic, topicId = item.topicId))
            }
            if (placed != null) out.add(placed)
        }
        return out.sortedWith(compareBy<CoachWeekPlanItem> { it.dateIso }.thenBy { it.startMin })
    }

    /** Werte für den Dialog „Woche planen“ (`wochePlanDaten`): Vorschlag und Tageslast. */
    fun weekPlan(data: UserData, todayIso: String): CoachWeekPlan {
        val today = normalizeIsoDate(todayIso) ?: todayIso
        val proposal = weekPlanProposal(data, today)
        val load = TodayLogic.cockpit(data, today)?.load.orEmpty()
        val days = load.map { day ->
            val added = proposal.filter { it.dateIso == day.dateIso }.sumOf { it.endMin - it.startMin }
            val total = day.hours + added / 60f
            CoachWeekPlanDay(
                load = day,
                addedMinutes = added,
                totalHours = total,
                warn = total > WEEK_HOURS_MAX || day.due >= 4 || day.exams > 0,
            )
        }
        return CoachWeekPlan(proposal = proposal, days = days)
    }

    /** Legt die Lernblöcke der Wochenplanung als Termine an (`applyWeekPlan`). */
    fun applyWeekPlan(
        data: UserData,
        proposal: List<CoachWeekPlanItem>,
        nowMillis: Long,
    ): CoachWeekPlanApplyResult {
        if (proposal.isEmpty()) return CoachWeekPlanApplyResult(data, emptyList(), "")
        val existingIds = data.events.map { it.id }.toMutableSet()
        val created = proposal.mapIndexed { index, item ->
            var id = "lernblock-$nowMillis-$index"
            var suffix = 0
            while (!existingIds.add(id)) {
                suffix += 1
                id = "lernblock-$nowMillis-$index-$suffix"
            }
            Event(
                id = id,
                name = item.module,
                date = item.dateIso,
                start = item.startMin,
                end = item.endMin,
                room = "Lernblock",
                desc = "Lernblock · ${item.topic}",
                topicId = item.topicId,
            )
        }
        val message = "${created.size} ${if (created.size == 1) "Lernblock" else "Lernblöcke"} in den Kalender gelegt"
        return CoachWeekPlanApplyResult(
            data = data.copy(events = data.events + created, updatedAt = nowMillis),
            created = created,
            message = message,
        )
    }

    /** Dringendstes „dran“-Thema mit Klausur-Abstand und offener Lücke (`jetztDranDaten`). */
    fun nowTopic(data: UserData, todayIso: String): CoachNowTopic? {
        val today = normalizeIsoDate(todayIso) ?: todayIso
        val top = practiceItems(data, today).firstOrNull() ?: return null
        val module = data.modules[top.module] ?: return null
        val topic = module.topics.firstOrNull { it.id == top.topicId } ?: return null
        val exam = examDateIso(data, top.module, today)?.let { daysBetween(today, it) }
        return CoachNowTopic(
            module = top.module,
            topicId = top.topicId,
            title = topic.title.trim(),
            examDays = exam,
            gapText = openGapForTopic(module, topic),
        )
    }

    /** Werte der Themen-Detailansicht (`topicDetailDaten`): Notizen neueste zuerst, Lücke, Zuletzt gelernt. */
    fun topicDetail(data: UserData, moduleName: String, topicId: String, todayIso: String): CoachTopicDetail? {
        val module = data.modules[moduleName] ?: return null
        val topic = module.topics.firstOrNull { it.id == topicId } ?: return null
        val today = normalizeIsoDate(todayIso) ?: todayIso
        val notes = module.notes
            .filter { it.topicId == topicId }
            .sortedWith(compareByDescending<Note> { it.date.orEmpty() })
            .map { note ->
                CoachTopicNote(
                    id = note.id,
                    dateLabel = normalizeIsoDate(note.date)?.let { formatDisplayDate(it) },
                    text = note.done.orEmpty(),
                    openGaps = noteGaps(note).filter { !it.done && it.text.isNotBlank() }.map { it.text.trim() },
                )
            }
        return CoachTopicDetail(
            module = moduleName,
            topicId = topicId,
            title = topic.title.trim(),
            colorArgb = WeekLogic.moduleColorArgb(moduleName, data.modules),
            complete = topicComplete(topic),
            confidence = confidenceOf(topic.sicher),
            zuletztLabel = zuletztText(module, topic, today),
            notes = notes,
        )
    }

    /** Dateiname für „Notizen als Markdown“ wie `exportModuleNotes` der Web-App. */
    fun moduleMarkdownFileName(moduleName: String): String {
        val slug = moduleName.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9äöüß]+"), "-")
            .trim('-')
            .ifEmpty { "modul" }
        return "studienplaner-$slug-notizen.md"
    }

    // ---------- Lernstand aus KI/Notizen übernehmen ----------

    /** Liest einen Lernstand-Block „Nummer | Thema | Stand | Sicherheit | …“ (`lernstandParsen`). */
    fun parseLernstand(data: UserData, moduleName: String, text: String): CoachLernstandParseResult {
        val module = data.modules[moduleName] ?: return CoachLernstandParseResult(emptyList(), emptyList())
        val entries = ArrayList<CoachLernstandEntry>()
        val errors = ArrayList<CoachParseError>()
        text.split("\n").forEach { rawLine ->
            if (!rawLine.contains("|")) return@forEach
            val raw = rawLine.trim()
            var parts = rawLine.split("|").map { it.trim() }
            if (parts.firstOrNull()?.let { HEADER_RE.containsMatchIn(it) } == true) return@forEach
            val firstNumber = parts.firstOrNull()?.removePrefix("#")?.toIntOrNull()
            if (parts.size == 3 && firstNumber == null) {
                parts = listOf("-", parts[0], "-", parts[1], parts[2])
            }
            val neu = parts.size >= 5
            val number = parts.firstOrNull()?.removePrefix("#")?.toIntOrNull()
            val title = if (neu) parts[1] else ""
            val rest = if (neu) parts.drop(2) else parts.drop(1)
            var topic: Topic? = null
            var reason = ""
            if (neu && title.isNotBlank()) {
                topic = module.topics.firstOrNull { it.title.trim().equals(title, ignoreCase = true) }
                if (topic == null) reason = "Thema „$title“ nicht gefunden"
            } else if (number != null) {
                topic = module.topics.getOrNull(number - 1)
                if (topic == null) reason = "Nummer ${parts.firstOrNull().orEmpty()} gibt es nicht"
            } else {
                reason = "Nummer fehlt"
            }
            if (topic == null) {
                errors.add(CoachParseError(raw, reason))
                return@forEach
            }
            val st = rest.getOrNull(0).orEmpty().lowercase(Locale.GERMANY)
            val si = rest.getOrNull(1).orEmpty().lowercase(Locale.GERMANY)
            val stand = if (st.isEmpty() || st == "-") null else mapStand(st)
            val confidence = if (si.isEmpty() || si == "-") null else mapConfidence(si)
            if (st.isNotEmpty() && st != "-" && stand == null) {
                errors.add(CoachParseError(raw, "Stand „${rest.getOrNull(0).orEmpty()}“ unbekannt"))
                return@forEach
            }
            if (si.isNotEmpty() && si != "-" && confidence == null) {
                errors.add(CoachParseError(raw, "Sicherheit „${rest.getOrNull(1).orEmpty()}“ unbekannt"))
                return@forEach
            }
            var r = 2
            var quoteRight: Int? = null
            var quoteTotal: Int? = null
            val q = rest.getOrNull(2).orEmpty().trim()
            if (neu && QUOTE_RE.matches(q)) {
                val (a, b) = q.split("/").map { it.trim().toInt() }
                if (b > 0 && a <= b) {
                    quoteRight = a
                    quoteTotal = b
                }
                r = 3
            }
            val hasGap = neu && parts.size >= 6 + (r - 2)
            val gapRaw = if (hasGap) rest.lastOrNull().orEmpty().trim() else ""
            val noteParts = if (hasGap) rest.subList(r, rest.size - 1) else rest.drop(r)
            val note = noteParts.joinToString(" | ").trim()
            entries.add(
                CoachLernstandEntry(
                    topicId = topic.id,
                    topicTitle = topic.title,
                    oldStand = topic.stand.orEmpty().ifBlank { "offen" },
                    oldConfidence = topic.sicher.orEmpty(),
                    stand = stand,
                    confidence = confidence,
                    quoteRight = quoteRight,
                    quoteTotal = quoteTotal,
                    note = if (note == "-") "" else note,
                    gap = if (gapRaw == "-") "" else gapRaw,
                ),
            )
        }
        return CoachLernstandParseResult(entries, errors)
    }

    /** Übernimmt ausgewählte Lernstand-Zeilen am Thema (`uebernehmeLernstand`). */
    fun applyLernstand(
        data: UserData,
        moduleName: String,
        selected: List<CoachLernstandEntry>,
        todayIso: String,
        nowMillis: Long,
    ): UserData {
        val today = normalizeIsoDate(todayIso) ?: return data
        val module = data.modules[moduleName] ?: return data
        if (selected.isEmpty()) return data
        var applied = 0
        val updatedTopics = module.topics.map { topic ->
            val entry = selected.firstOrNull { it.topicId == topic.id } ?: return@map topic
            var updated = topic
            entry.stand?.let { updated = updated.copy(stand = it) }
            entry.confidence?.let { value ->
                val previous = topic.sicher
                val interval = intervalForConfidence(confidenceOf(value) ?: CoachConfidence.PRACTICE, previous)
                updated = updated.copy(
                    sicher = value,
                    wdhIv = interval,
                    nextReview = addDaysIso(today, interval),
                )
            }
            if (entry.quoteRight != null && entry.quoteTotal != null) {
                val previousQuote = topic.quote
                updated = updated.copy(
                    quote = previousQuote?.copy(
                        r = entry.quoteRight,
                        g = entry.quoteTotal,
                        datum = today,
                    ) ?: TopicQuote(r = entry.quoteRight, g = entry.quoteTotal, datum = today),
                )
            }
            if (entry.stand != null || entry.confidence != null) {
                updated = updated.copy(zuletzt = today)
            }
            if (entry.note.isNotBlank()) {
                updated = updated.copy(kiNotiz = entry.note.trim())
            }
            if (entry.gap.isNotBlank()) {
                val newGap = TopicGap(
                    id = "gap-$nowMillis-$applied-${updated.luecken.orEmpty().size}",
                    text = entry.gap.trim(),
                    done = false,
                )
                updated = updated.copy(luecken = updated.luecken.orEmpty() + newGap)
            }
            applied += 1
            updated
        }
        if (applied == 0) return data
        val updatedModule = module.copy(
            topics = updatedTopics,
            lernLog = addLernUnits(module.lernLog, today, applied),
        )
        return data.copy(
            modules = data.modules.mapValues { (name, value) -> if (name == moduleName) updatedModule else value },
            updatedAt = nowMillis,
        )
    }

    /** Legt neue Themen aus einer KI-Liste an, doppelte werden übersprungen (`data-form="themen"`). */
    fun addTopicsFromText(
        data: UserData,
        moduleName: String,
        text: String,
        nowMillis: Long,
    ): Pair<UserData, Int> {
        val module = data.modules[moduleName] ?: return data to 0
        val seen = module.topics.map { it.title.trim().lowercase(Locale.GERMANY) }.toMutableSet()
        val added = ArrayList<Topic>()
        text.split("\n").forEachIndexed { index, raw ->
            val clean = cleanTopicLine(raw).take(200)
            if (clean.isEmpty() || !seen.add(clean.lowercase(Locale.GERMANY))) return@forEachIndexed
            added.add(
                Topic(
                    id = "topic-$nowMillis-${added.size}-$index",
                    title = clean,
                    stand = "offen",
                    sicher = "",
                    prio = "mittel",
                ),
            )
        }
        if (added.isEmpty()) return data to 0
        val updated = module.copy(topics = module.topics + added)
        return data.copy(
            modules = data.modules.mapValues { (name, value) -> if (name == moduleName) updated else value },
            updatedAt = nowMillis,
        ) to added.size
    }

    private fun cleanTopicLine(line: String): String =
        line.trim().replace(Regex("^(?:[-*•]|\\d+[.)])\\s+"), "").trim()

    /** Fester Grundprompt für NotebookLM (`lernGrundprompt`). */
    fun lernGrundprompt(): String = listOf(
        "Du bist mein Lerntutor für dieses Modul, wie ein guter Tutor in einer Präsenzübung. Grundlage sind die Skripte in diesem Notebook.",
        "Ich schreibe so wenig wie möglich. Meist schicke ich eine Aufgabe mit meiner Lösung (Foto oder Text).",
        "",
        "Wenn ich eine Lösung schicke, antworte so:",
        "- Erst ein klares Urteil: ✅ richtig, ❌ falsch, oder 🔶 richtig mit kleinem Fehler bzw. es fehlt etwas.",
        "- Bei ❌ oder 🔶: Nenne den Schritt, an dem es hängt, und erkläre, wie man es richtig macht. Gib dafür die Fundstelle im Skript an (Kapitel, Seite, Thema). Keine komplette Lösung, außer ich verlange sie.",
        "- Sag dazu, welches Thema bzw. Unterthema die Aufgabe prüft und ob ich es kann, wackelig bin oder üben muss. Stütze das auf die konkrete Aufgabe.",
        "- Bei ✅: Gib einen Punkt und schick mir danach eine ähnliche, etwas schwierigere Aufgabe.",
        "",
        "Wenn ich nur die Aufgabenstellung ohne meine Lösung schicke: Gib mir Tipps zum Ansatz und die Skriptstelle (Kapitel, Seite, Thema), aber löse die Aufgabe nicht, außer ich verlange es.",
        "Wenn ich sage, dass ich aufgebe, zeig die Lösung Schritt für Schritt mit der Skriptstelle.",
        "Wenn unklar ist, ob ich es selbst gelöst habe oder ob noch kleine Fehler drin sind, frag mich am Ende kurz danach.",
        "",
        "„MEIN STAND“ in meiner Nachricht zeigt meinen bisherigen Stand. Berücksichtige ihn. Wenn Notizen und Skripte sich widersprechen oder etwas fehlt, sag es mir kurz.",
        "Die Notizen zeigen nur, wie weit die Vorlesung inhaltlich gekommen ist. Mein Lernstand bewertet sich nur über die Themen aus dem Skript (sicher, wackelig, üben). Bewerte mich nicht anhand der Notizen.",
        "Wenn ich nichts Konkretes schreibe, wähle das nächste sinnvolle Thema aus meinem Stand und sag mir kurz, welches.",
        "",
        "Wenn ich am Ende „Lernstand“ schreibe, antworte nur mit diesem Block, ohne weiteren Text. Eine Zeile pro Thema, nur für Themen, die sich geändert haben. In der Notiz steht, wo der Stand an einfachen Aufgaben belegt ist und wo er bei schweren nur geschätzt ist. Format:",
        "===LERNSTAND===",
        "Nummer | Thema | offen/dran/fertig | sicher/wackelig/ueben | Notiz (z. B. „einfach sicher, schwer geschätzt“) | offene Lücke (oder -)",
        "===ENDE===",
    ).joinToString("\n")

    /** Notizen eines Moduls als Markdown (`moduleMarkdown` der Web-App). */
    fun moduleMarkdown(data: UserData, moduleName: String, todayIso: String): String {
        val module = data.modules[moduleName] ?: return ""
        val today = normalizeIsoDate(todayIso) ?: todayIso
        val lines = ArrayList<String>()
        lines.add("# $moduleName")
        lines.add("")
        examDateIso(data, moduleName, today)?.let {
            lines.add("**Klausur:** ${formatDisplayDate(it)}")
            lines.add("")
        }
        lines.add("**Stand:** ${formatDisplayDate(today)}")
        lines.add("")
        if (module.topics.isNotEmpty()) {
            lines.add("## Themen")
            lines.add("")
            module.topics.forEach { topic ->
                lines.add("- [${if (topicComplete(topic)) "x" else " "}] ${topic.title}")
            }
            lines.add("")
        }
        val notes = module.notes.sortedWith(
            compareBy<Note> { it.date.orEmpty() }.thenBy { it.created ?: 0L },
        )
        lines.add("## Notizen")
        lines.add("")
        notes.forEach { note ->
            val topic = note.topicId?.let { id -> module.topics.firstOrNull { it.id == id }?.title?.trim() }
            val date = normalizeIsoDate(note.date)?.let { formatDisplayDate(it) } ?: note.date.orEmpty()
            lines.add("### $date" + if (!topic.isNullOrEmpty()) " · $topic" else "")
            lines.add("")
            note.done.orEmpty().split("\n").forEach { raw ->
                val line = raw.trim()
                if (line.isEmpty()) return@forEach
                lines.add(
                    if (line.startsWith("•") || line.startsWith("-")) {
                        "- " + line.replace(Regex("^[•\\-]\\s*"), "")
                    } else {
                        line
                    },
                )
            }
            val open = noteGaps(note).filter { !it.done && it.text.isNotBlank() }
            if (open.isNotEmpty()) {
                lines.add("")
                lines.add("**Unklar:**")
                open.forEach { lines.add("- ${it.text.trim()}") }
            }
            lines.add("")
        }
        return lines.joinToString("\n").replace(Regex("\\n{3,}"), "\n\n").trim() + "\n"
    }

    /** Themenliste zum Kopieren für die KI (`themenKopieText`). */
    fun topicsCopyText(data: UserData, moduleName: String): String {
        val module = data.modules[moduleName] ?: return ""
        return module.topics.mapIndexed { index, topic ->
            "${index + 1} | ${topic.title} | ${topic.stand?.trim()?.takeIf { it.isNotEmpty() } ?: "offen"}"
        }.joinToString("\n")
    }

    /** Prompt für „Ergebnis aus NotebookLM“ (`lernstandDialogUI`). */
    fun lernstandPromptText(moduleName: String): String =
        "1. Deine aktuellen Themen kopieren und in den Chat schicken, damit die Nummern stimmen.\n" +
            "2. Den Block aus der Antwort (zwischen ===LERNSTAND=== und ===ENDE===) hier einfügen. Vorher siehst du eine Vorschau."

    /** Prompt für die Themenliste (`themenPromptText`). */
    fun themenPromptText(moduleName: String): String =
        "Liste die Themen auf, die in den Vorlesungsskripten dieses Notebooks für die Klausur $moduleName vorkommen, in zwei Ebenen: Hauptthemen sind die großen Kapitel der Vorlesung, Unterthemen die Teilbereiche darunter. Schreibe jede Zeile im Format „Hauptthema: Unterthema“. Ein Hauptthema ohne Unterthemen steht allein auf seiner Zeile, ohne Doppelpunkt. Nur Themen aus den Skripten, keine Lernziele, keine Aufgaben. Antworte nur mit der Liste, ohne Nummerierung, ohne Erklärungen und ohne Überschriften."

    /** Abschluss-Prompt für NotebookLM (`abschlussPromptText`). */
    fun abschlussPromptText(moduleName: String): String = listOf(
        "Wir sind mit der Lernsession im Modul $moduleName fertig. Antworte nur mit diesem Block, ohne weiteren Text. Eine Zeile pro Thema, das wir behandelt haben:",
        "===LERNSTAND===",
        "Nummer | Thema | offen/dran/fertig | sicher/wackelig/ueben | richtig (z. B. 4/5, sonst -) | Notiz | offene Lücke (oder -)",
        "===ENDE===",
    ).joinToString("\n")

    /** Lern-Prompt aus dem aktuellen Modulstand (`lernPromptText`). */
    fun lernPromptText(data: UserData, moduleName: String, todayIso: String): String {
        val module = data.modules[moduleName] ?: return ""
        val today = normalizeIsoDate(todayIso) ?: todayIso
        val exam = examDateIso(data, moduleName, today)
        fun short(value: String, max: Int): String =
            if (value.length > max) value.take(max - 1) + "…" else value
        val done = module.topics.filter { topicComplete(it) }.map { it.title }
        val open = module.topics.filter { !topicComplete(it) }.map { it.title }
        val gaps = ArrayList<String>()
        module.topics.forEach { topic ->
            topic.luecken.orEmpty().filter { !it.done }.forEach { gaps.add(it.text.trim()) }
        }
        module.notes.forEach { note ->
            noteGaps(note).filter { !it.done && it.text.isNotBlank() }.forEach { gaps.add(it.text.trim()) }
        }
        val unclear = gaps.takeLast(10)
        val dueNotes = repeatDueNotes(module, today).take(8).map { note ->
            noteTitle(moduleName, module, note)
        }
        val lastNotes = module.notes
            .sortedWith(
                compareByDescending<Note> { it.date.orEmpty() }.thenByDescending { it.created ?: 0L },
            )
            .take(3)
            .map { note ->
                val text = note.done.orEmpty().split("\n")
                    .map { it.trim().replace(Regex("^[•\\-]\\s*"), "") }
                    .filter { it.isNotEmpty() }
                    .joinToString(" · ")
                    .ifEmpty { "(keine Einträge)" }
                "${noteTitle(moduleName, module, note)}: ${short(text, 400)}"
            }
        val topics = module.topics.mapIndexed { index, topic ->
            val stand = when (topic.stand?.trim()?.lowercase(Locale.GERMANY)) {
                "dran" -> "Dran"
                "fertig" -> "Abgeschlossen"
                else -> "Offen"
            }
            val sicher = when (confidenceOf(topic.sicher)) {
                CoachConfidence.SECURE -> "sicher"
                CoachConfidence.WOBBLY -> "wackelig"
                CoachConfidence.PRACTICE -> "muss üben"
                null -> "nicht bewertet"
            }
            val prio = when (topic.prio?.trim()?.lowercase(Locale.GERMANY)) {
                "hoch" -> "Hoch"
                "niedrig" -> "Niedrig"
                else -> "Mittel"
            }
            "  #${index + 1} ${topic.title} – Stand $stand, $sicher, Priorität $prio"
        }
        val examText = exam?.let {
            "${formatDisplayDate(it)} (in ${daysBetween(today, it) ?: 0} Tagen)"
        } ?: "noch nicht eingetragen"
        val lines = ArrayList<String>()
        lines.add("MEIN STAND – $moduleName (Stand: ${formatDisplayDate(today)})")
        lines.add("Klausur: $examText")
        lines.add("")
        lines.add("- Abgeschlossen: ${done.joinToString("; ").ifEmpty { "keine" }}")
        lines.add("- Noch offen: ${open.joinToString("; ").ifEmpty { "keine" }}")
        lines.add("- Unklar: ${unclear.joinToString("; ").ifEmpty { "keine" }}")
        lines.add("- Zur Wiederholung fällig: ${dueNotes.joinToString("; ").ifEmpty { "keine" }}")
        lines.add("- Vorlesungsfortschritt (nur Info, keine Bewertung):")
        if (lastNotes.isEmpty()) lines.add("  keine") else lastNotes.forEach { lines.add("  • $it") }
        lines.add("")
        lines.add("Meine Themen (die Nummer brauche ich für die Rückmeldung):")
        if (topics.isEmpty()) lines.add("  keine Themen angelegt") else lines.addAll(topics)
        lines.add("")
        lines.add(
            if (module.topics.any { (it.aufschub ?: 0) >= 2 }) {
                "Was ich jetzt brauche: Starte bitte mit einer leichten Einstiegsfrage, damit ich schnell reinkomme."
            } else {
                "Was ich jetzt brauche: (leer lassen = du wählst das nächste Thema)"
            },
        )
        return lines.joinToString("\n")
    }

    // ---------- Statistik und Lernbalken (wie coachBarsUI) ----------

    /**
     * Statistik wie die Lernbalken der Web-App: Tagesziel aus `settings.coachGoal`, Verlauf der
     * letzten 14 Tage aus `lernLog` (gelernt), `wiederholt` der Notizen (aufgefrischt) und
     * abgehakten Notizen (Haken an `checkedAt` oder `date`). Dazu die Trefferquote aus `quote`
     * der Themen und die heute fälligen Karten.
     */
    fun stats(data: UserData, todayIso: String): CoachStats = statsFor(data, todayIso, null)

    /** Lernbalken eines einzelnen Moduls wie `coachBarsHTML(name)` der Web-App. */
    fun statsForModule(data: UserData, moduleName: String, todayIso: String): CoachStats =
        statsFor(data, todayIso, moduleName)

    private fun statsFor(data: UserData, todayIso: String, only: String?): CoachStats {
        val today = normalizeIsoDate(todayIso) ?: todayIso
        val selectedModules = data.modules.filterKeys { only == null || it == only }
        val checkedByDay = HashMap<String, Int>()
        val reviewedByDay = HashMap<String, Int>()
        val learnedByDay = HashMap<String, Int>()
        selectedModules.values.forEach { module ->
            module.lernLog.orEmpty().forEach { (day, count) ->
                if (count > 0) learnedByDay[day] = (learnedByDay[day] ?: 0) + count
            }
            module.notes.forEach { note ->
                if (note.checked == true) {
                    val day = note.checkedAt?.trim()?.takeIf { it.isNotEmpty() }
                        ?: note.date?.trim()?.takeIf { it.isNotEmpty() }
                    if (day != null) checkedByDay[day] = (checkedByDay[day] ?: 0) + 1
                }
                val repeat = note.extras["wiederholt"] as? JsonArray
                if (repeat != null) {
                    repeat.forEach { entry ->
                        val day = (entry as? JsonPrimitive)?.contentOrNull?.trim()
                        if (!day.isNullOrEmpty()) reviewedByDay[day] = (reviewedByDay[day] ?: 0) + 1
                    }
                }
            }
        }
        val history = (HISTORY_DAYS - 1 downTo 0).map { offset ->
            val day = addDaysIso(today, -offset) ?: today
            CoachHistoryDay(
                isoDate = day,
                weekdayIndex = weekdayIndex(day) ?: 0,
                checked = checkedByDay[day] ?: 0,
                reviewed = reviewedByDay[day] ?: 0,
                learned = learnedByDay[day] ?: 0,
            )
        }
        val goal = coachGoal(data)
        var index = history.lastIndex
        if (index >= 0 && history[index].total == 0) index -= 1
        var streak = 0
        while (index >= 0 && history[index].total > 0) {
            streak += 1
            index -= 1
        }
        var quoteRight = 0
        var quoteTotal = 0
        var quoteTopics = 0
        selectedModules.values.filter { it.archived != true }.forEach { module ->
            module.topics.forEach { topic ->
                val right = topic.quote?.r
                val total = topic.quote?.g
                if (right != null && total != null && right >= 0 && total > 0) {
                    quoteRight += right
                    quoteTotal += total
                    quoteTopics += 1
                }
            }
        }
        val dueCards = if (only == null) {
            overview(data, today).dueCardCount
        } else {
            data.cards.count { card ->
                card.module?.trim() == only && isDue(card.nextReview, today)
            }
        }
        return CoachStats(
            goal = goal,
            todayTotal = history.lastOrNull()?.total ?: 0,
            weekTotal = history.takeLast(7).sumOf { it.total },
            streak = streak,
            maxTotal = maxOf(goal, history.maxOfOrNull { it.total } ?: 0),
            history = history,
            dueCards = dueCards,
            reviewUnits = history.sumOf { it.reviewed + it.learned },
            quoteRight = quoteRight,
            quoteTotal = quoteTotal,
            quoteTopics = quoteTopics,
        )
    }

    // ---------- Modulkarten für den Lerncoach-Reiter (lcModulGridHTML) ----------

    /** Modulkarten nach Art gruppiert, innerhalb nach nächster Klausur und Name (`lcModulGridHTML`). */
    fun moduleGroups(data: UserData, todayIso: String): List<CoachModuleGroup> {
        val today = normalizeIsoDate(todayIso) ?: todayIso
        val ready = readiness(data, today).associateBy { it.name }
        val names = data.modules.keys.filter { name ->
            val module = data.modules.getValue(name)
            if (module.archived == true) return@filter false
            val parent = module.zu?.trim()?.takeIf { it.isNotEmpty() }
            val parentModule = parent?.let { data.modules[it] }
            !(parentModule != null && parentModule.archived != true)
        }
        if (names.isEmpty()) return emptyList()
        val kindIds = LinkedHashSet<String>()
        ModuleLogic.kindList(data.settings).forEach { kindIds.add(it.id) }
        names.forEach { name ->
            kindIds.add(ModuleLogic.moduleKindOf(name, data.modules[name], data.events))
        }
        fun examDays(name: String): Int? =
            examDateIso(data, name, today)?.let { daysBetween(today, it) }
        return kindIds.mapNotNull { kindId ->
            val list = names.filter { ModuleLogic.moduleKindOf(it, data.modules[it], data.events) == kindId }
                .sortedWith(
                    compareBy<String> { examDays(it) ?: Int.MAX_VALUE }
                        .thenBy { it.lowercase(Locale.GERMANY) },
                )
            if (list.isEmpty()) return@mapNotNull null
            val cards = list.map { name ->
                val module = data.modules.getValue(name)
                val total = module.topics.size
                val done = module.topics.count { topicComplete(it) }
                val dueCount = practiceItems(data, today, name).size
                val kids = data.modules.entries
                    .filter { (_, child) -> child.zu?.trim() == name && child.archived != true }
                    .sortedBy { it.key.lowercase(Locale.GERMANY) }
                    .map { (childName, child) ->
                        CoachSubmodule(
                            name = childName,
                            colorArgb = WeekLogic.moduleColorArgb(childName, data.modules),
                            kindLabel = ModuleLogic.kindLabel(
                                ModuleLogic.moduleKindOf(childName, child, data.events),
                                data.settings,
                            ),
                            noteCount = child.notes.size,
                        )
                    }
                CoachModuleCard(
                    name = name,
                    colorArgb = WeekLogic.moduleColorArgb(name, data.modules),
                    kindId = kindId,
                    doneCount = done,
                    totalCount = total,
                    dueCount = dueCount,
                    examDays = examDays(name),
                    readiness = ready[name],
                    submodules = kids,
                )
            }
            CoachModuleGroup(kindId = kindId, title = kindTitle(kindId, data), modules = cards)
        }
    }

    private fun kindTitle(kindId: String, data: UserData): String = when (kindId) {
        "vl" -> "Vorlesungen"
        "ueb" -> "Übungen"
        "tut" -> "Tutorien"
        "sonst" -> "Sonstiges"
        else -> ModuleLogic.kindLabel(kindId, data.settings)
    }

    /** Tagesziel aus den Einstellungen: wie im Web mindestens 1, ohne Angabe oder 0 gilt 3. */
    fun coachGoal(data: UserData): Int {
        val raw = data.settings.coachGoal
        val value = if (raw == null || raw == 0) DEFAULT_GOAL else raw
        return value.coerceAtLeast(1)
    }

    // ---------- Themen-Helfer ----------

    /** Ein Thema ist fertig, wenn `stand` „fertig“ ist (alter Haken `done` nur als Rückfall). */
    fun topicComplete(topic: Topic): Boolean {
        val stand = topic.stand?.trim()?.lowercase(Locale.GERMANY)
        if (!stand.isNullOrEmpty()) return stand == "fertig"
        return topic.extras.boolean("done") == true
    }

    private fun confidenceOf(raw: String?): CoachConfidence? = when (raw?.trim()?.lowercase(Locale.GERMANY)) {
        "sicher" -> CoachConfidence.SECURE
        "wackelig" -> CoachConfidence.WOBBLY
        "ueben", "üben" -> CoachConfidence.PRACTICE
        else -> null
    }

    private fun confidenceValue(value: CoachConfidence): String = when (value) {
        CoachConfidence.SECURE -> "sicher"
        CoachConfidence.WOBBLY -> "wackelig"
        CoachConfidence.PRACTICE -> "ueben"
    }

    private fun intervalForConfidence(confidence: CoachConfidence, previousRaw: String?): Int = when (confidence) {
        CoachConfidence.PRACTICE -> 1
        CoachConfidence.WOBBLY -> 3
        CoachConfidence.SECURE -> if (confidenceOf(previousRaw) == CoachConfidence.SECURE) 21 else 7
    }

    private fun mapStand(value: String): String? = when (value) {
        "offen" -> "offen"
        "dran" -> "dran"
        "fertig" -> "fertig"
        else -> null
    }

    private fun mapConfidence(value: String): String? = when (value) {
        "sicher", "grün", "gruen" -> "sicher"
        "wackelig", "gelb" -> "wackelig"
        "ueben", "üben", "rot" -> "ueben"
        else -> null
    }

    private fun noteGaps(note: Note): List<NoteGap> {
        note.unklarList?.let { return it }
        val legacyDone = note.extras.boolean("unklarErledigt") == true
        return (note.unklar ?: "").split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapIndexed { index, text -> NoteGap(id = note.id + "-u" + index, text = text, done = legacyDone) }
    }

    private fun openGapForTopic(module: Module, topic: Topic): String? {
        topic.luecken.orEmpty().firstOrNull { !it.done && it.text.isNotBlank() }?.let { return it.text.trim() }
        val note = module.notes.firstOrNull { it.topicId == topic.id }
        note?.let { value ->
            noteGaps(value).firstOrNull { !it.done && it.text.isNotBlank() }?.let { return it.text.trim() }
        }
        return module.notes.filter { it.topicId == topic.id }
            .flatMap { noteGaps(it) }
            .firstOrNull { !it.done && it.text.isNotBlank() }
            ?.text
            ?.trim()
    }

    private fun topicDueDays(moduleName: String, module: Module, topic: Topic, todayIso: String): Int? {
        normalizeIsoDate(topic.nextReview)?.let { return daysBetween(todayIso, it) }
        var minDays: Int? = null
        module.notes.filter { it.topicId == topic.id }.forEach { note ->
            val base = noteBaseIso(note) ?: return@forEach
            val interval = noteIntervalDays(note)
            val due = addDaysIso(base, interval) ?: return@forEach
            val days = daysBetween(todayIso, due)
            if (days != null) minDays = if (minDays == null) days else min(minDays!!, days)
        }
        return minDays
    }

    private fun noteBaseIso(note: Note): String? {
        val repeats = note.extras["wiederholt"] as? JsonArray
        val lastRepeat = repeats?.lastOrNull()?.let { (it as? JsonPrimitive)?.contentOrNull?.trim() }
            ?.takeIf { it.isNotEmpty() }
        if (lastRepeat != null) return normalizeIsoDate(lastRepeat)
        if (note.created != null) {
            val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            return normalizeIsoDate(format.format(Date(note.created)))
        }
        return normalizeIsoDate(note.date)
    }

    private fun noteIntervalDays(note: Note): Int {
        val raw = (note.extras["wdhIv"] as? JsonPrimitive)?.intOrNull
        if (raw != null && raw >= 1) return min(WDH_MAX, Math.round(raw.toDouble()).toInt())
        val count = (note.extras["wiederholt"] as? JsonArray)?.size ?: 0
        return STAGES[min(count, STAGES.size - 1)]
    }

    private fun zuletztText(module: Module, topic: Topic, todayIso: String): String {
        val dates = ArrayList<String>()
        normalizeIsoDate(topic.zuletzt)?.let { dates.add(it) }
        module.notes.filter { it.topicId == topic.id }.forEach { note ->
            normalizeIsoDate(note.date)?.let { dates.add(it) }
            val repeats = note.extras["wiederholt"] as? JsonArray
            repeats?.forEach { entry ->
                normalizeIsoDate((entry as? JsonPrimitive)?.contentOrNull)?.let { dates.add(it) }
            }
        }
        val latest = dates.maxOrNull() ?: return "noch nicht gelernt"
        val days = daysBetween(latest, todayIso) ?: 0
        val whenText = when {
            days <= 0 -> "heute"
            days == 1 -> "gestern"
            else -> "vor $days Tagen"
        }
        return "zuletzt gelernt: $whenText (${formatDisplayDate(latest)})"
    }

    private fun noteTitle(moduleName: String, module: Module, note: Note): String {
        val topic = note.topicId?.let { id -> module.topics.firstOrNull { it.id == id }?.title?.trim() }
        val date = normalizeIsoDate(note.date)
        val topicPart = if (!topic.isNullOrEmpty()) " · $topic" else ""
        return if (date == null) {
            "${moduleName}${topicPart} · offene Lücke"
        } else {
            "${moduleName}${topicPart} · ${formatDisplayDate(date)}"
        }
    }

    /** Fällige Notizen (`wiederholungen`) für den Lern-Prompt. */
    private fun repeatDueNotes(module: Module, todayIso: String): List<Note> {
        data class Due(val note: Note, val over: Int)
        val list = ArrayList<Due>()
        module.notes.forEach { note ->
            if (note.done.orEmpty().isBlank() && note.unklar.orEmpty().isBlank() && noteGaps(note).isEmpty()) {
                return@forEach
            }
            val base = noteBaseIso(note) ?: return@forEach
            val interval = noteIntervalDays(note)
            val days = daysBetween(base, todayIso) ?: return@forEach
            if (days >= interval) list.add(Due(note, days - interval))
        }
        return list.sortedByDescending { it.over }.map { it.note }
    }

    // ---------- Datums- und Texthelfer ----------

    /** Ganze Tage von `fromIso` bis `toIso` (positiv, wenn `toIso` später liegt). */
    fun daysBetween(fromIso: String, toIso: String): Int? {
        val from = normalizeIsoDate(fromIso) ?: return null
        val to = normalizeIsoDate(toIso) ?: return null
        return ((daysSinceEpoch(to) - daysSinceEpoch(from))).toInt()
    }

    /** Wochentag als 0 = Montag … 6 = Sonntag. */
    fun weekdayIndex(isoDate: String): Int? {
        val normalized = normalizeIsoDate(isoDate) ?: return null
        val parts = normalized.split("-")
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US)
        calendar.clear()
        calendar.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
        return (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7
    }

    /** Kurzes Datum für Anzeigen wie „22.12.“. */
    fun formatShortDate(isoDate: String): String? {
        val normalized = normalizeIsoDate(isoDate) ?: return null
        val parts = normalized.split("-")
        return "${parts[2]}.${parts[1]}."
    }

    /** Datum wie `fmtD` der Web-App: „22.12.2026“. */
    fun formatDisplayDate(isoDate: String): String {
        val normalized = normalizeIsoDate(isoDate) ?: return isoDate
        val parts = normalized.split("-")
        return "${parts[2]}.${parts[1]}.${parts[0]}"
    }

    /** Uhrzeit aus Minuten seit Mitternacht wie `fmtMin` der Web-App. */
    fun formatMinutes(minutes: Int): String = String.format(Locale.US, "%02d:%02d", minutes / 60, minutes % 60)

    /** „HH:MM“ als Minuten seit Mitternacht; ungültige Werte ergeben null. */
    fun parseMinutes(raw: String?): Int? {
        val value = raw?.trim().orEmpty()
        if (!TIME_RE.matches(value)) return null
        val (hour, minute) = value.split(":").map { it.toInt() }
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }

    /** Minuten aus einer Uhrzeit heute für `nowMinutes` (lokale Zeit). */
    fun minutesOfDay(nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Int {
        val calendar = Calendar.getInstance(timeZone, Locale.GERMANY)
        calendar.timeInMillis = nowMillis
        return calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
    }

    fun normalizeIsoDate(raw: String?): String? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        val parts = value.split("-")
        if (parts.size != 3 || parts[0].length != 4 || parts[1].length != 2 || parts[2].length != 2) return null
        val year = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val day = parts[2].toIntOrNull() ?: return null
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US)
        calendar.isLenient = false
        calendar.clear()
        calendar.set(year, month - 1, day)
        return runCatching { formatIso(calendar) }.getOrNull()
    }

    fun addDaysIso(isoDate: String, days: Int): String? {
        val normalized = normalizeIsoDate(isoDate) ?: return null
        val parts = normalized.split("-")
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US)
        calendar.clear()
        calendar.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
        calendar.add(Calendar.DAY_OF_MONTH, days)
        return formatIso(calendar)
    }

    private fun addLernUnits(log: Map<String, Int>?, dayIso: String, units: Int): Map<String, Int> {
        val updated = LinkedHashMap(log.orEmpty())
        updated[dayIso] = (updated[dayIso] ?: 0) + units
        if (updated.size > LERN_LOG_DAYS) {
            val keep = updated.keys.sorted().takeLast(LERN_LOG_DAYS).toSet()
            updated.keys.retainAll(keep)
        }
        return updated
    }

    private fun daysSinceEpoch(normalizedIso: String): Long {
        val parts = normalizedIso.split("-")
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US)
        calendar.clear()
        calendar.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
        return calendar.timeInMillis / DAY_MILLIS
    }

    private fun formatIso(calendar: Calendar): String = String.format(
        Locale.US,
        "%04d-%02d-%02d",
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH) + 1,
        calendar.get(Calendar.DAY_OF_MONTH),
    )

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

    private fun JsonObject.boolean(key: String): Boolean? =
        (this[key] as? JsonPrimitive)?.booleanOrNull

    private fun JsonObject.with(key: String, value: JsonPrimitive): JsonObject {
        val map = LinkedHashMap<String, kotlinx.serialization.json.JsonElement>(this)
        map[key] = value
        return JsonObject(map)
    }

    private val DATE_LABEL = Regex("^\\d{2}\\.\\d{2}\\.\\d{4}$")
    private val TIME_RE = Regex("^\\d{2}:\\d{2}$")
    private val HEADER_RE = Regex("^nummer\\b", RegexOption.IGNORE_CASE)
    private val QUOTE_RE = Regex("^\\d+\\s*/\\s*\\d+$")
}

/** Ein Slot eines Lernplans, bevor er als Termin angelegt wird. */
data class CoachLernplanSlot(
    val dateIso: String,
    val startMin: Int,
    val endMin: Int,
    val topic: String,
    val topicId: String,
)
