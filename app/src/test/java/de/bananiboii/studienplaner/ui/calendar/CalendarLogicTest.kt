package de.bananiboii.studienplaner.ui.calendar

import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.data.UserData
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalendarLogicTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun millis(year: Int, month: Int, day: Int, hour: Int = 12, minute: Int = 0): Long {
        val cal = Calendar.getInstance(utc, Locale.GERMANY)
        cal.clear()
        cal.set(year, month - 1, day, hour, minute, 0)
        return cal.timeInMillis
    }

    @Test
    fun monthGridStartsMondayHasSevenColumnsAndMarksToday() {
        val today = millis(2026, 12, 22)
        val month = CalendarLogic.monthForOffset(today, 0, UserData(), utc)

        assertEquals(2026, month.year)
        assertEquals(12, month.month)
        assertEquals("Dezember 2026", month.label)
        assertEquals(31, month.days.size)
        assertEquals(5, month.weeks.size)
        assertTrue(month.weeks.all { it.size == 7 })

        val firstRow = month.weeks.first()
        assertNull(firstRow[0])
        assertEquals("2026-12-01", firstRow[1]?.iso)
        assertEquals(1, firstRow[1]?.weekdayIndex)
        assertEquals("2026-12-06", firstRow[6]?.iso)
        assertEquals("2026-12-31", month.weeks.last()[3]?.iso)

        assertTrue(month.days.first { it.dayOfMonth == 22 }.isToday)
        assertFalse(month.days.first { it.dayOfMonth == 21 }.isToday)
        assertTrue(month.days.first { it.dayOfMonth == 22 }.markers.isEmpty())
        assertFalse(month.hasEntries)
    }

    @Test
    fun monthOffsetHandlesPreviousAndNextYear() {
        val today = millis(2026, 12, 22)

        val next = CalendarLogic.monthForOffset(today, 1, UserData(), utc)
        assertEquals(2027, next.year)
        assertEquals(1, next.month)
        assertEquals("Januar 2027", next.label)
        assertEquals(4, next.weeks.first().indexOfFirst { it != null })
        assertEquals("2027-01-01", next.days.first().iso)

        val previous = CalendarLogic.monthForOffset(today, -1, UserData(), utc)
        assertEquals(2026, previous.year)
        assertEquals(11, previous.month)
        assertEquals("November 2026", previous.label)
        assertEquals(30, previous.days.size)
    }

    @Test
    fun entriesForDayCollectsEventsAndTodosWithTimeAndSorts() {
        val data = UserData(
            events = listOf(
                Event(id = "e1", name = "Mathe", date = "2026-12-22", start = 480, end = 570, room = "A1"),
                Event(id = "e2", name = "Physik", date = "2026-12-22", start = 600, end = 660),
                Event(id = "e3", name = "Kaputt", date = "kein Datum", start = 480, end = 540),
            ),
            todos = listOf(
                Todo(
                    id = "t1",
                    title = "Projekt",
                    type = "abgabe",
                    module = "Mathe",
                    date = "2026-12-20",
                    endDate = "2026-12-22",
                    time = "23:59",
                ),
                Todo(id = "t2", title = "Blatt", type = "todo", date = "2026-12-22"),
                Todo(
                    id = "t3",
                    title = "Klausur Physik",
                    type = "klausur",
                    date = "2026-12-22",
                    endDate = "2026-12-23",
                    time = "8:00",
                ),
                Todo(id = "t4", title = "Ohne Datum", type = "todo"),
            ),
        )

        val day22 = CalendarLogic.entriesForDay(data, "2026-12-22")
        assertEquals(listOf("e1", "e2", "t1", "t2"), day22.map { it.id })
        assertEquals(
            listOf(
                CalendarEntryKind.EVENT,
                CalendarEntryKind.EVENT,
                CalendarEntryKind.ABGABE,
                CalendarEntryKind.TODO,
            ),
            day22.map { it.kind },
        )
        assertEquals("08:00–09:30", day22[0].timeLabel)
        assertEquals("10:00–11:00", day22[1].timeLabel)
        assertEquals("23:59", day22[2].timeLabel)
        assertEquals("A1", day22[0].subtitle)
        assertNull(day22[1].subtitle)
        assertEquals("Mathe", day22[2].subtitle)
        assertNull(day22[3].timeLabel)
        assertEquals("Blatt", day22[3].title)

        val day23 = CalendarLogic.entriesForDay(data, "2026-12-23")
        assertEquals(listOf("t3"), day23.map { it.id })
        assertEquals(CalendarEntryKind.KLAUSUR, day23.single().kind)
        assertEquals("08:00", day23.single().timeLabel)
        assertTrue(CalendarLogic.entriesForDay(data, "2026-12-20").isEmpty())
        assertTrue(CalendarLogic.entriesForDay(data, "kein Datum").isEmpty())

        val byDate = CalendarLogic.entriesByDate(data)
        assertFalse(byDate.containsKey("2026-12-20"))
        assertEquals(1, byDate["2026-12-23"]?.size)
    }

    @Test
    fun monthMarksEachDayWithItsEntryKindsAndCount() {
        val today = millis(2026, 12, 22)
        val data = UserData(
            events = listOf(
                Event(id = "e1", name = "Mathe", date = "2026-12-22", start = 480, end = 570),
                Event(id = "e2", name = "Physik", date = "2026-12-22", start = 600, end = 660),
            ),
            todos = listOf(
                Todo(id = "t1", title = "Projekt", type = "abgabe", date = "2026-12-22", endDate = "2026-12-22"),
                Todo(id = "t2", title = "Blatt", type = "todo", date = "2026-12-22"),
                Todo(id = "t3", title = "Klausur", type = "klausur", date = "2026-12-23"),
            ),
        )
        val month = CalendarLogic.monthForOffset(today, 0, data, utc)

        val day22 = month.days.first { it.iso == "2026-12-22" }
        assertEquals(
            listOf(CalendarEntryKind.EVENT, CalendarEntryKind.TODO, CalendarEntryKind.ABGABE),
            day22.markers,
        )
        assertEquals(4, day22.entryCount)

        val day23 = month.days.first { it.iso == "2026-12-23" }
        assertEquals(listOf(CalendarEntryKind.KLAUSUR), day23.markers)
        assertEquals(1, day23.entryCount)

        val day24 = month.days.first { it.iso == "2026-12-24" }
        assertTrue(day24.markers.isEmpty())
        assertEquals(0, day24.entryCount)
        assertTrue(month.hasEntries)
    }

    @Test
    fun cancelledEventsDoNotCountInMonthMarkersButStayInDayList() {
        val today = millis(2026, 12, 22)
        val data = UserData(
            events = listOf(
                Event(
                    id = "e1",
                    name = "Mathe",
                    date = "2026-12-22",
                    start = 480,
                    end = 570,
                    cancelled = true,
                ),
                Event(id = "e2", name = "Physik", date = "2026-12-23", start = 480, end = 570),
            ),
        )
        val month = CalendarLogic.monthForOffset(today, 0, data, utc)

        val day22 = month.days.first { it.iso == "2026-12-22" }
        assertTrue(day22.markers.isEmpty())
        assertEquals(0, day22.entryCount)
        val day23 = month.days.first { it.iso == "2026-12-23" }
        assertEquals(listOf(CalendarEntryKind.EVENT), day23.markers)
        assertEquals(1, day23.entryCount)

        val dayEntries = CalendarLogic.entriesForDay(data, "2026-12-22")
        assertEquals(1, dayEntries.size)
        assertTrue(dayEntries.single().cancelled)
    }

    @Test
    fun dayLabelFormatsGermanWeekdayAndDate() {
        assertEquals("Dienstag, 22. Dezember 2026", CalendarLogic.dayLabel("2026-12-22"))
        assertEquals("kein Datum", CalendarLogic.dayLabel("kein Datum"))
    }
}
