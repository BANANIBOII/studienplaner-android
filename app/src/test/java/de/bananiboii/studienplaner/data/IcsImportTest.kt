package de.bananiboii.studienplaner.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IcsImportTest {

    private val cal = listOf(
        "BEGIN:VCALENDAR",
        "X-WR-CALNAME:WS 26/27",
        "BEGIN:VEVENT",
        "UID:e1@example",
        "DTSTART:20261222T090000",
        "DTEND:20261222T103000",
        "SUMMARY:Mathe\\, Teil",
        "LOCATION:A1",
        "DESCRIPTION:Zeile 1\\nZeile 2",
        "STATUS:CONFIRMED",
        "END:VEVENT",
        "BEGIN:VEVENT",
        "UID:e2@example",
        "RECURRENCE-ID:20261223T090000",
        "DTSTART:20261223T090000",
        "DTEND:20261223T100000",
        "SUMMARY:Ana",
        " lyse",
        "STATUS:CANCELLED",
        "END:VEVENT",
        "BEGIN:VEVENT",
        "DTSTART:20261224T080000",
        "DTEND:20261224T093000",
        "END:VEVENT",
        "END:VCALENDAR",
    ).joinToString("\r\n")

    @Test
    fun parseCalendarReadsNameUidRecurrenceEscapesAndCancelled() {
        val parsed = IcsImport.parseCalendar(cal)
        assertEquals("WS 26/27", parsed.calName)
        assertEquals(3, parsed.events.size)

        val first = parsed.events[0]
        assertEquals("Mathe, Teil", first.name)
        assertEquals("2026-12-22", first.date)
        assertEquals(540, first.start)
        assertEquals(630, first.end)
        assertEquals("A1", first.room)
        assertEquals("Zeile 1\nZeile 2", first.desc)
        assertEquals("e1@example", first.icsUid)
        assertEquals("e1@example", first.icsKey)
        assertEquals("WS 26/27", first.icsCal)
        assertFalse(first.cancelled)

        val second = parsed.events[1]
        assertEquals("Analyse", second.name)
        assertEquals("e2@example#20261223T090000", second.icsKey)
        assertTrue(second.cancelled)

        val third = parsed.events[2]
        assertEquals("Ohne Titel", third.name)
        assertEquals("", third.icsUid)
        assertEquals("", third.icsKey)
        assertEquals("2026-12-24", third.date)
    }

    @Test
    fun parseEventsFiltersCancelledAndAssignsNewIds() {
        var n = 0
        val events = IcsImport.parseEvents(cal) { "new${++n}" }
        assertEquals(2, events.size)
        assertEquals(listOf("new1", "new2"), events.map { it.id })
        assertEquals(listOf("Mathe, Teil", "Ohne Titel"), events.map { it.name })
        assertNull(events.first().cancelled)
    }

    @Test
    fun syncUpdatesAddsMatchesByKeyAndDataAndRemovesOnlySameCalendar() {
        val current = listOf(
            Event(id = "e1", name = "Alt", date = "2026-12-22", start = 540, end = 600, room = "A1", icsUid = "u1", icsKey = "u1", icsCal = "WS 26/27"),
            Event(id = "m2", name = "Physik", date = "2026-12-23", start = 480, end = 570, desc = "Alt"),
            Event(id = "u4", name = "Weg", date = "2026-12-01", start = 480, end = 540, icsUid = "u4", icsKey = "u4", icsCal = "WS 26/27"),
            Event(id = "u5", name = "Anderer", date = "2026-12-02", start = 480, end = 540, icsUid = "u5", icsKey = "u5", icsCal = "Andere Datei"),
            Event(id = "u6", name = "Abgesagt", date = "2026-12-03", start = 480, end = 540, icsUid = "u6", icsKey = "u6", icsCal = "WS 26/27"),
            Event(id = "manual", name = "Von Hand", date = "2026-12-04", start = 480, end = 540),
        )
        val text = listOf(
            "BEGIN:VCALENDAR",
            "X-WR-CALNAME:WS 26/27",
            "BEGIN:VEVENT",
            "UID:u1",
            "DTSTART:20261222T080000",
            "DTEND:20261222T093000",
            "SUMMARY:Mathe",
            "LOCATION:B2",
            "END:VEVENT",
            "BEGIN:VEVENT",
            "UID:u2",
            "DTSTART:20261223T080000",
            "DTEND:20261223T093000",
            "SUMMARY:Physik",
            "DESCRIPTION:Neu",
            "END:VEVENT",
            "BEGIN:VEVENT",
            "UID:u3",
            "DTSTART:20261225T100000",
            "DTEND:20261225T110000",
            "SUMMARY:Neu",
            "END:VEVENT",
            "BEGIN:VEVENT",
            "UID:u6",
            "DTSTART:20261203T080000",
            "DTEND:20261203T090000",
            "SUMMARY:Abgesagt",
            "STATUS:CANCELLED",
            "END:VEVENT",
            "END:VCALENDAR",
        ).joinToString("\r\n")
        val parsed = IcsImport.parseCalendar(text)
        var n = 0
        val (events, result) = IcsImport.sync(current, parsed) { "new${++n}" }
        assertEquals(IcsSyncResult(added = 1, updated = 2, removed = 2), result)

        val e1 = events.first { it.id == "e1" }
        assertEquals("Mathe", e1.name)
        assertEquals(480, e1.start)
        assertEquals(570, e1.end)
        assertEquals("B2", e1.room)
        assertEquals("u1", e1.icsKey)

        val m2 = events.first { it.id == "m2" }
        assertEquals("Physik", m2.name)
        assertEquals(480, m2.start)
        assertEquals(570, m2.end)
        assertEquals("Neu", m2.desc)
        assertEquals("u2", m2.icsUid)
        assertEquals("u2", m2.icsKey)
        assertEquals("WS 26/27", m2.icsCal)

        val added = events.single { it.name == "Neu" }
        assertEquals("2026-12-25", added.date)
        assertEquals("u3", added.icsKey)
        assertTrue(events.any { it.id == "u5" })
        assertTrue(events.any { it.id == "manual" })
        assertTrue(events.none { it.id == "u4" })
        assertTrue(events.none { it.id == "u6" })

        val info = IcsImport.syncInfo(123L, "WS 26/27", result)
        assertEquals(123L, IcsImport.syncAt(info))
        assertEquals("WS 26/27", IcsImport.syncName(info))
        assertEquals(1, IcsImport.syncCount(info, "added"))
        assertEquals(2, IcsImport.syncCount(info, "updated"))
        assertEquals(2, IcsImport.syncCount(info, "removed"))
    }
}
