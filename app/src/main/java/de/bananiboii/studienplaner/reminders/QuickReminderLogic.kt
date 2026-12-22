package de.bananiboii.studienplaner.reminders

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Reine Rechenlogik für die Schnell-Erinnerung wie `qkrem` der Web-App:
 * einmalig an einem Datum oder wöchentlich an gewählten Wochentagen (0 = Montag … 6 = Sonntag).
 */
object QuickReminderLogic {
    const val QUICK_ID_BASE = 800_000
    const val QUICK_ID_END = 900_000
    const val DEFAULT_TIME = "07:30"
    private const val DEFAULT_TIME_MINUTES = 7 * 60 + 30

    enum class Repeat { ONCE, WEEKLY }

    /** Vorgabedatum: heute, ab 7:30 Uhr morgen (wie `quickReminderDaten` im Web). */
    fun defaultDateIso(nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val cal = Calendar.getInstance(timeZone, Locale.GERMANY)
        cal.timeInMillis = nowMillis
        val minutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        if (minutes >= DEFAULT_TIME_MINUTES) cal.add(Calendar.DAY_OF_MONTH, 1)
        return isoOf(cal)
    }

    /** Uhrzeit "HH:MM" → Minuten seit Mitternacht; `null` bei ungültiger Eingabe. */
    fun parseTime(text: String): Int? {
        val match = Regex("^(\\d{1,2}):(\\d{2})$").find(text.trim()) ?: return null
        val hours = match.groupValues[1].toIntOrNull() ?: return null
        val minutes = match.groupValues[2].toIntOrNull() ?: return null
        if (hours !in 0..23 || minutes !in 0..59) return null
        return hours * 60 + minutes
    }

    /** Einmalige Erinnerung: Datum (JJJJ-MM-TT) und Uhrzeit → Zeitpunkt; `null`, wenn ungültig oder vorbei. */
    fun onceTrigger(
        dateIso: String,
        timeMinutes: Int,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long? {
        if (timeMinutes !in 0 until 24 * 60) return null
        val match = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$").find(dateIso.trim()) ?: return null
        val cal = Calendar.getInstance(timeZone, Locale.GERMANY)
        cal.isLenient = false
        cal.clear()
        cal.set(
            match.groupValues[1].toInt(),
            match.groupValues[2].toInt() - 1,
            match.groupValues[3].toInt(),
            timeMinutes / 60,
            timeMinutes % 60,
            0,
        )
        val millis = try {
            cal.timeInMillis
        } catch (_: Exception) {
            return null
        }
        if (millis <= nowMillis) return null
        return millis
    }

    /** Nächster Zeitpunkt für die gewählten Wochentage (0 = Mo … 6 = So); `null`, wenn keiner gewählt ist. */
    fun weeklyTrigger(
        days: Set<Int>,
        timeMinutes: Int,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long? {
        if (days.isEmpty() || timeMinutes !in 0 until 24 * 60) return null
        val validDays = days.filter { it in 0..6 }.toSet()
        if (validDays.isEmpty()) return null
        for (offset in 0..7) {
            val cal = Calendar.getInstance(timeZone, Locale.GERMANY)
            cal.timeInMillis = nowMillis
            cal.add(Calendar.DAY_OF_MONTH, offset)
            cal.set(Calendar.HOUR_OF_DAY, timeMinutes / 60)
            cal.set(Calendar.MINUTE, timeMinutes % 60)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val weekday = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
            if (weekday in validDays && cal.timeInMillis > nowMillis) return cal.timeInMillis
        }
        return null
    }

    /** Nächste freie Alarm-ID für Schnell-Erinnerungen. */
    fun nextQuickId(existingIds: Collection<Int>): Int {
        val used = existingIds.filter { it in QUICK_ID_BASE until QUICK_ID_END }.toSet()
        var id = QUICK_ID_BASE
        while (id in used) id += 1
        if (id >= QUICK_ID_END) {
            // Alle Plätze belegt: den ältesten Platz wiederverwenden.
            return QUICK_ID_BASE
        }
        return id
    }

    private fun isoOf(cal: Calendar): String {
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        format.timeZone = cal.timeZone
        return format.format(Date(cal.timeInMillis))
    }
}
