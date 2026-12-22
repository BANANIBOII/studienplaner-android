package de.bananiboii.studienplaner.ui.coach

import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.modules.GapSource
import de.bananiboii.studienplaner.ui.modules.ModuleLogic
import de.bananiboii.studienplaner.ui.week.WeekLogic
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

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

/**
 * Reine Logik für den Lerncoach: fällige Karten nach Fach gruppiert und offene Wissenslücken.
 * Die Wiederholungsstufen entsprechen der Web-App: 3, 7, 21 Tage; „Nochmal“ setzt auf 1 Tag.
 * Gespeichert werden dieselben Felder wie bei den Themen der Web-App: `nextReview` und `wdhIv`.
 */
object CoachLogic {
    val STAGES: List<Int> = listOf(3, 7, 21)
    const val AGAIN_DAYS: Int = 1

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

    /** Setzt `nextReview` und `wdhIv` der Karte; alle übrigen Felder bleiben erhalten. */
    fun reviewCard(
        data: UserData,
        cardId: String,
        result: CardReviewResult,
        todayIso: String,
        nowMillis: Long,
    ): UserData {
        val card = data.cards.firstOrNull { it.id == cardId } ?: return data
        val interval = nextIntervalDays(card.wdhIv, result)
        val nextReview = addDaysIso(todayIso, interval) ?: return data
        val updated = card.copy(nextReview = nextReview, wdhIv = interval)
        return data.copy(
            cards = data.cards.map { if (it.id == cardId) updated else it },
            updatedAt = nowMillis,
        )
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

    private fun formatIso(calendar: Calendar): String = String.format(
        Locale.US,
        "%04d-%02d-%02d",
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH) + 1,
        calendar.get(Calendar.DAY_OF_MONTH),
    )
}
