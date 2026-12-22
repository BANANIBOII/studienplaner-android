package de.bananiboii.studienplaner.data

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IcsExportTest {

    @Test
    fun exportContainsEventsAndDeadlinesLikeWeb() {
        val slash = 92.toChar().toString()
        val lf = 10.toChar().toString()
        val crlf = 13.toChar().toString() + lf
        val doc = UserData(
            events = listOf(
                Event(
                    id = "e1",
                    name = "Mathe, Übung; Teil" + slash + "1" + lf + "Zeile",
                    date = "2026-12-22",
                    start = 9 * 60 + 30,
                    end = 11 * 60,
                    room = "Raum 1, A",
                    desc = "Thema; Wiederholung",
                    icsUid = "custom-uid@example",
                ),
                Event(id = "e2", name = "Fällt aus", date = "2026-12-23", cancelled = true),
                Event(id = "e3", name = "Ohne Datum", date = ""),
            ),
            todos = listOf(
                Todo(
                    id = "t1",
                    title = "Blatt 3",
                    type = "abgabe",
                    module = "Mathe",
                    date = "2026-12-31",
                    done = true,
                    extras = JsonObject(mapOf("desc" to JsonPrimitive("Kapitel 2"))),
                ),
                Todo(id = "t2", title = "Ohne Datum", type = "klausur"),
                Todo(id = "t3", title = "Lernen", type = "unbekannt", date = "2027-01-05"),
            ),
        )
        val ics = IcsExport.buildICS(doc, nowMillis = 0L)

        assertTrue(
            ics.startsWith(
                "BEGIN:VCALENDAR" + crlf + "VERSION:2.0" + crlf + "PRODID:-//Studienplaner//DE" + crlf +
                    "CALSCALE:GREGORIAN" + crlf,
            ),
        )
        assertTrue(ics.contains("X-WR-CALNAME:Studienplaner" + crlf + "METHOD:PUBLISH" + crlf))
        assertTrue(ics.contains("UID:custom-uid@example" + crlf + "DTSTAMP:19700101T000000Z" + crlf))
        assertTrue(ics.contains("DTSTART:20261222T093000" + crlf + "DTEND:20261222T110000" + crlf))
        val summary = "SUMMARY:Mathe" + slash + ", Übung" + slash + "; Teil" + slash + slash + "1" + slash + "nZeile"
        assertTrue(ics.contains(summary + crlf))
        assertTrue(ics.contains("LOCATION:Raum 1" + slash + ", A" + crlf))
        assertTrue(ics.contains("DESCRIPTION:Thema" + slash + "; Wiederholung" + crlf))
        assertFalse(ics.contains("Fällt aus"))
        assertFalse(ics.contains("Ohne Datum"))
        assertTrue(ics.contains("UID:t1@studienplaner" + crlf))
        assertTrue(ics.contains("DTSTART;VALUE=DATE:20261231" + crlf + "DTEND;VALUE=DATE:20270101" + crlf))
        assertTrue(ics.contains("SUMMARY:Abgabe: Blatt 3 (erledigt)" + crlf))
        assertTrue(ics.contains("DESCRIPTION:Mathe · Kapitel 2" + crlf))
        assertTrue(ics.contains("UID:t3@studienplaner" + crlf))
        assertTrue(ics.contains("SUMMARY:To-Do: Lernen" + crlf))
        assertTrue(ics.endsWith("END:VCALENDAR" + crlf))
        assertEquals(3, IcsExport.eventCount(doc))
        assertEquals(2, IcsExport.deadlineCount(doc))
    }

    @Test
    fun icsTimeHandlesFullDayAndClamps() {
        assertEquals("20261222T093000", IcsExport.icsTime("2026-12-22", 9 * 60 + 30))
        assertEquals("20261223T000000", IcsExport.icsTime("2026-12-22", 24 * 60))
        assertEquals("20261222T000000", IcsExport.icsTime("2026-12-22", -5))
        assertEquals("20261223T000000", IcsExport.icsTime("2026-12-22", 5000))
        assertEquals("20270101T000000", IcsExport.icsTime("2026-12-31", 24 * 60))
    }

    @Test
    fun foldingUses74CharsAndCrLfSpace() {
        val crlf = 13.toChar().toString() + 10.toChar().toString()
        val short = "x".repeat(74)
        assertEquals(short, IcsExport.icsFold(short))
        val long = "a".repeat(75)
        assertEquals("a".repeat(74) + crlf + " a", IcsExport.icsFold(long))
        val veryLong = "b".repeat(150)
        val folded = IcsExport.icsFold(veryLong)
        assertTrue(folded.startsWith("b".repeat(74) + crlf + " "))
        val lines = IcsExport.buildICS(
            UserData(events = listOf(Event(id = "e", name = "L".repeat(120), date = "2026-12-22", start = 0, end = 60))),
            nowMillis = 0L,
        ).split(crlf)
        assertTrue(lines.any { it.startsWith(" ") })
        assertTrue(lines.all { it.length <= 75 })
    }

    @Test
    fun fileNameAndStampUseDateAndUtc() {
        val cal = Calendar.getInstance(Locale.GERMANY)
        cal.clear()
        cal.set(2026, Calendar.DECEMBER, 22, 12, 0, 0)
        assertEquals("studienplaner-2026-12-22.ics", IcsExport.fileName(cal.timeInMillis))
        assertEquals("19700101T000000Z", IcsExport.icsStamp(0L))
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US)
        utc.clear()
        utc.set(2026, Calendar.DECEMBER, 22, 21, 45, 30)
        assertEquals("20261222T214530Z", IcsExport.icsStamp(utc.timeInMillis))
    }
}
