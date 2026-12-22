package de.bananiboii.studienplaner.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Kalender-Export wie `buildICS`/`exportICS` der Web-App: Termine und Fristen als
 * RFC-5545-Datei mit denselben Feldern, Escaping und Zeilenfaltung.
 */
object IcsExport {

    fun buildICS(doc: UserData, nowMillis: Long = System.currentTimeMillis()): String {
        val now = icsStamp(nowMillis)
        val lines = mutableListOf(
            "BEGIN:VCALENDAR",
            "VERSION:2.0",
            "PRODID:-//Studienplaner//DE",
            "CALSCALE:GREGORIAN",
            "X-WR-CALNAME:Studienplaner",
            "METHOD:PUBLISH",
        )
        for (e in doc.events) {
            if (e.date.isNullOrBlank() || e.cancelled == true) continue
            val uid = e.icsUid?.takeIf { it.isNotEmpty() } ?: "${e.id}@studienplaner"
            lines += "BEGIN:VEVENT"
            lines += "UID:$uid"
            lines += "DTSTAMP:$now"
            lines += "DTSTART:${icsTime(e.date, e.start)}"
            lines += "DTEND:${icsTime(e.date, e.end)}"
            lines += "SUMMARY:${icsEsc(e.name)}"
            val room = e.room
            if (!room.isNullOrEmpty()) lines += "LOCATION:${icsEsc(room)}"
            val desc = e.desc
            if (!desc.isNullOrEmpty()) lines += "DESCRIPTION:${icsEsc(desc)}"
            lines += "END:VEVENT"
        }
        for (t in doc.todos) {
            val date = t.date
            if (date.isNullOrBlank()) continue
            val label = categoryLabel(t.type)
            lines += "BEGIN:VEVENT"
            lines += "UID:${t.id}@studienplaner"
            lines += "DTSTAMP:$now"
            lines += "DTSTART;VALUE=DATE:${date.replace("-", "")}"
            lines += "DTEND;VALUE=DATE:${addOneDay(date).replace("-", "")}"
            lines += "SUMMARY:${icsEsc("$label: ${t.title}${if (t.done) " (erledigt)" else ""}")}"
            val desc = listOfNotNull(
                t.module?.takeIf { it.isNotEmpty() },
                (t.extras["desc"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotEmpty() },
            ).joinToString(" · ")
            if (desc.isNotEmpty()) lines += "DESCRIPTION:${icsEsc(desc)}"
            lines += "END:VEVENT"
        }
        lines += "END:VCALENDAR"
        return lines.joinToString("\r\n") { icsFold(it) } + "\r\n"
    }

    fun fileName(nowMillis: Long): String {
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return "studienplaner-${format.format(Date(nowMillis))}.ics"
    }

    fun eventCount(doc: UserData): Int = doc.events.size

    fun deadlineCount(doc: UserData): Int = doc.todos.count { !it.date.isNullOrBlank() }

    fun categoryLabel(type: String?): String = when (type) {
        "abgabe" -> "Abgabe"
        "klausur" -> "Klausur"
        else -> "To-Do"
    }

    fun icsEsc(value: String?): String = (value ?: "")
        .replace("\\", "\\\\")
        .replace(";", "\\;")
        .replace(",", "\\,")
        .replace("\r\n", "\n")
        .replace("\n", 92.toChar().toString() + "n")

    fun icsStamp(millis: Long): String {
        val format = SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US)
        format.timeZone = TimeZone.getTimeZone("UTC")
        return format.format(Date(millis))
    }

    fun icsTime(date: String, minutes: Int): String {
        val m = minutes.coerceIn(0, 24 * 60)
        val day = if (m == 24 * 60) addOneDay(date) else date
        val mm = if (m == 24 * 60) 0 else m
        return "${day.replace("-", "")}T${pad(mm / 60)}${pad(mm % 60)}00"
    }

    fun icsFold(line: String): String {
        if (line.length <= 74) return line
        val out = StringBuilder()
        var rest = line
        while (rest.length > 74) {
            out.append(rest, 0, 74).append("\r\n ")
            rest = rest.substring(74)
        }
        return out.append(rest).toString()
    }

    private fun addOneDay(date: String): String {
        val parts = date.split("-")
        if (parts.size != 3) return date
        val y = parts[0].toIntOrNull() ?: return date
        val m = parts[1].toIntOrNull() ?: return date
        val d = parts[2].toIntOrNull() ?: return date
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(y, m - 1, d)
        cal.add(Calendar.DAY_OF_MONTH, 1)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    private fun pad(value: Int): String = value.toString().padStart(2, '0')
}
