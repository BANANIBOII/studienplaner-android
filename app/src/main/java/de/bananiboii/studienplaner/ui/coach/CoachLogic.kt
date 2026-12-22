package de.bananiboii.studienplaner.ui.coach

import de.bananiboii.studienplaner.data.Topic
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.modules.GapSource
import de.bananiboii.studienplaner.ui.modules.ModuleLogic
import de.bananiboii.studienplaner.ui.week.WeekLogic
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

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

/**
 * Reine Logik für den Lerncoach: fällige Karten (Üben mit Warteschlange), offene Wissenslücken,
 * Themen je Modul mit Fortschritt und Statistik.
 * Die Wiederholungsstufen entsprechen der Web-App: 3, 7, 21 Tage; „Nochmal“ setzt auf 1 Tag.
 * Gespeichert werden dieselben Felder wie in der Web-App: `nextReview`, `wdhIv` und `lernLog`.
 */
object CoachLogic {
    val STAGES: List<Int> = listOf(3, 7, 21)
    const val AGAIN_DAYS: Int = 1
    const val HISTORY_DAYS: Int = 14
    private const val DEFAULT_GOAL: Int = 3
    private const val LERN_LOG_DAYS: Int = 60
    private const val DAY_MILLIS: Long = 86_400_000L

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
                        CoachGapItem(
                            id = "$name:${gap.id}",
                            text = gap.text,
                            sourceType = gap.sourceType,
                            sourceTitle = gap.sourceTitle,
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
                if (name == moduleName) module.copy(lernLog = addLernUnit(module.lernLog, today)) else module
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
        val confidence = when (topic.sicher?.trim()?.lowercase(Locale.GERMANY)) {
            "sicher" -> CoachConfidence.SECURE
            "wackelig" -> CoachConfidence.WOBBLY
            "ueben", "üben" -> CoachConfidence.PRACTICE
            else -> null
        }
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

    /**
     * Statistik wie die Lernbalken der Web-App: Tagesziel aus `settings.coachGoal`, Verlauf der
     * letzten 14 Tage aus `lernLog` (gelernt), `wiederholt` der Notizen (aufgefrischt) und
     * abgehakten Notizen (Haken an `checkedAt` oder `date`). Dazu die Trefferquote aus `quote`
     * der Themen und die heute fälligen Karten.
     */
    fun stats(data: UserData, todayIso: String): CoachStats {
        val today = normalizeIsoDate(todayIso) ?: todayIso
        val checkedByDay = HashMap<String, Int>()
        val reviewedByDay = HashMap<String, Int>()
        val learnedByDay = HashMap<String, Int>()
        data.modules.values.forEach { module ->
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
        data.modules.values.filter { it.archived != true }.forEach { module ->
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
        return CoachStats(
            goal = goal,
            todayTotal = history.lastOrNull()?.total ?: 0,
            weekTotal = history.takeLast(7).sumOf { it.total },
            streak = streak,
            maxTotal = maxOf(goal, history.maxOfOrNull { it.total } ?: 0),
            history = history,
            dueCards = overview(data, today).dueCardCount,
            reviewUnits = history.sumOf { it.reviewed + it.learned },
            quoteRight = quoteRight,
            quoteTotal = quoteTotal,
            quoteTopics = quoteTopics,
        )
    }

    /** Tagesziel aus den Einstellungen: wie im Web mindestens 1, ohne Angabe oder 0 gilt 3. */
    fun coachGoal(data: UserData): Int {
        val raw = data.settings.coachGoal
        val value = if (raw == null || raw == 0) DEFAULT_GOAL else raw
        return value.coerceAtLeast(1)
    }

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

    private fun addLernUnit(log: Map<String, Int>?, dayIso: String): Map<String, Int> {
        val updated = LinkedHashMap(log.orEmpty())
        updated[dayIso] = (updated[dayIso] ?: 0) + 1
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
}
