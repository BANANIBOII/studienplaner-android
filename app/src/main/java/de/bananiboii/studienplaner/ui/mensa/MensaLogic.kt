package de.bananiboii.studienplaner.ui.mensa

import de.bananiboii.studienplaner.data.MensaDay
import de.bananiboii.studienplaner.data.MensaDish
import de.bananiboii.studienplaner.data.MensaException
import de.bananiboii.studienplaner.data.MensaFailure
import de.bananiboii.studienplaner.data.MensaPrice
import de.bananiboii.studienplaner.ui.week.WeekLogic
import java.io.IOException
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class MensaDayInfo(
    val iso: String,
    val weekdayName: String,
    val dateLabel: String,
    val isToday: Boolean,
)

data class MensaDayItem(
    val info: MensaDayInfo,
    val data: MensaDay,
)

/**
 * Reine Rechenlogik für den Mensa-Bildschirm.
 * Die Woche geht wie in der Web-App von Montag bis Freitag; am Wochenende ist die nächste Woche dran.
 */
object MensaLogic {
    val WEEKDAYS = listOf("Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag")

    private val MEAT_TAGS = setOf("schwein", "rind", "gefluegel", "lamm")
    private val DESSERT_RE = Regex(
        "vanille|zimt|kuchen|pudding|(^|\\s)eis(\\s|$)|dessert|nachspeise|kirsch|schoko|creme|mousse|gri(ß|ss)|michel|waffel|apfel|obst|beeren|dampfnudel|muffin|crumble|strudel|kompott|sahne|nachtisch",
        RegexOption.IGNORE_CASE,
    )

    private const val COLOR_MEAT = 0xFFEF4444L
    private const val COLOR_FISH = 0xFF3B82F6L
    private const val COLOR_VEGETARIAN = 0xFF22C55EL
    private const val COLOR_VEGAN = 0xFF15803DL
    private const val COLOR_DESSERT = 0xFFEAB308L
    private const val COLOR_OTHER = 0xFF94A3B8L
    private const val COLOR_GLUTEN_FREE = 0xFF0D9488L

    fun currentWeekStart(
        todayMillis: Long,
        weekOffset: Int,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long {
        val todayCal = Calendar.getInstance(timeZone, Locale.GERMANY)
        todayCal.timeInMillis = todayMillis
        val dayOfWeek = todayCal.get(Calendar.DAY_OF_WEEK)
        val weekendShift = if (dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY) 7 else 0
        return WeekLogic.addDays(WeekLogic.mondayOf(todayMillis, timeZone), weekendShift + weekOffset * 7, timeZone)
    }

    fun weekDays(
        todayMillis: Long,
        weekOffset: Int,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): List<MensaDayInfo> {
        val todayIso = WeekLogic.isoDate(todayMillis, timeZone)
        val monday = currentWeekStart(todayMillis, weekOffset, timeZone)
        return (0 until 5).map { index ->
            val dayMillis = WeekLogic.addDays(monday, index, timeZone)
            val cal = Calendar.getInstance(timeZone, Locale.GERMANY)
            cal.timeInMillis = dayMillis
            val iso = WeekLogic.isoDate(dayMillis, timeZone)
            MensaDayInfo(
                iso = iso,
                weekdayName = WEEKDAYS[index],
                dateLabel = String.format(
                    Locale.GERMANY,
                    "%02d.%02d.%04d",
                    cal.get(Calendar.DAY_OF_MONTH),
                    cal.get(Calendar.MONTH) + 1,
                    cal.get(Calendar.YEAR),
                ),
                isToday = iso == todayIso,
            )
        }
    }

    fun rangeLabel(days: List<MensaDayInfo>): String {
        val first = days.firstOrNull()?.iso ?: return ""
        val last = days.lastOrNull()?.iso ?: return ""
        val startParts = first.split("-")
        val endParts = last.split("-")
        if (startParts.size != 3 || endParts.size != 3) return "$first – $last"
        val start = if (startParts[0] == endParts[0] && startParts[1] == endParts[1]) {
            "${startParts[2]}.${startParts[1]}."
        } else {
            "${startParts[2]}.${startParts[1]}.${startParts[0]}"
        }
        return "$start – ${endParts[2]}.${endParts[1]}.${endParts[0]}"
    }

    fun buildDayItems(infos: List<MensaDayInfo>, loaded: List<MensaDay>): List<MensaDayItem> {
        val byDate = loaded.associateBy { it.date }
        return infos.map { info ->
            MensaDayItem(info = info, data = byDate[info.iso] ?: MensaDay(date = info.iso))
        }
    }

    fun errorFor(error: Throwable): MensaError {
        if (error is MensaException) {
            return when (error.failure) {
                MensaFailure.NO_NETWORK -> MensaError.NO_NETWORK
                MensaFailure.UNAVAILABLE -> MensaError.UNAVAILABLE
                MensaFailure.INVALID_RESPONSE -> MensaError.INVALID_RESPONSE
            }
        }
        return if (error is IOException) MensaError.NO_NETWORK else MensaError.UNAVAILABLE
    }

    fun tagLabel(tag: String): String {
        val key = tag.trim().lowercase(Locale.ROOT)
        return when (key) {
            "vegan" -> "Vegan"
            "vegetarisch" -> "Vegetarisch"
            "glutenfrei" -> "Glutenfrei"
            "schwein" -> "Schwein"
            "rind" -> "Rind"
            "gefluegel" -> "Geflügel"
            "fisch" -> "Fisch"
            "lamm" -> "Lamm"
            else -> if (key.isEmpty()) "" else key.substring(0, 1).uppercase(Locale.GERMANY) + key.substring(1)
        }
    }

    fun tagColorArgb(tag: String): Long = when (tag.trim().lowercase(Locale.ROOT)) {
        "vegan" -> COLOR_VEGAN
        "vegetarisch" -> COLOR_VEGETARIAN
        "glutenfrei" -> COLOR_GLUTEN_FREE
        "fisch" -> COLOR_FISH
        "schwein", "rind", "gefluegel", "lamm" -> COLOR_MEAT
        else -> COLOR_OTHER
    }

    /** Farbe je Gericht wie in der Web-App: Fleisch rot, Fisch blau, vegetarisch grün, vegan dunkelgrün, Dessert gelb. */
    fun dishColorArgb(dish: MensaDish): Long {
        val tags = dish.tags.map { it.lowercase(Locale.ROOT) }
        if (DESSERT_RE.containsMatchIn(dish.name)) return COLOR_DESSERT
        if (tags.any { it in MEAT_TAGS }) return COLOR_MEAT
        if (tags.contains("fisch")) return COLOR_FISH
        if (tags.contains("vegan")) return COLOR_VEGAN
        if (tags.contains("vegetarisch")) return COLOR_VEGETARIAN
        return COLOR_OTHER
    }

    /** Hauptpreis: Studierende, sonst Gäste, sonst Bedienstete. */
    fun primaryPrice(price: MensaPrice): String =
        price.stud.ifBlank { price.gast.ifBlank { price.bed } }
}
