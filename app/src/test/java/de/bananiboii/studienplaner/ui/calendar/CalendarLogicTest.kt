package de.bananiboii.studienplaner.ui.calendar

import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.PlanColors
import de.bananiboii.studienplaner.data.Settings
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
        // Wie im Web: immer 42 Zellen (6 Wochen), Tage der Nachbarmonate gehören dazu.
        assertEquals(6, month.weeks.size)
        assertTrue(month.weeks.all { row -> row.size == 7 && row.all { it != null } })

        val firstRow = month.weeks.first()
        assertEquals("2026-11-30", firstRow[0]?.iso)
        assertFalse(firstRow[0]?.inMonth ?: true)
        assertEquals("2026-12-01", firstRow[1]?.iso)
        assertTrue(firstRow[1]?.inMonth ?: false)
        assertEquals(1, firstRow[1]?.weekdayIndex)
        assertEquals("2026-12-06", firstRow[6]?.iso)
        assertEquals("2026-12-31", month.weeks[4][3]?.iso)
        assertTrue(month.weeks[4][3]?.inMonth ?: false)
        assertEquals("2027-01-01", month.weeks[4][4]?.iso)
        assertFalse(month.weeks[4][4]?.inMonth ?: true)
        assertEquals("2027-01-10", month.weeks.last()[6]?.iso)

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
        assertEquals(4, next.weeks.first().indexOfFirst { it?.inMonth == true })
        assertEquals("2026-12-28", next.weeks.first()[0]?.iso)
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

        // Mehrtägige To-Dos stehen wie `todosOn` im Web an jedem Tag ihres Zeitraums (t3 ab 22.).
        val day22 = CalendarLogic.entriesForDay(data, "2026-12-22")
        assertEquals(listOf("e1", "t3", "e2", "t1", "t2"), day22.map { it.id })
        assertEquals(
            listOf(
                CalendarEntryKind.EVENT,
                CalendarEntryKind.KLAUSUR,
                CalendarEntryKind.EVENT,
                CalendarEntryKind.ABGABE,
                CalendarEntryKind.TODO,
            ),
            day22.map { it.kind },
        )
        assertEquals("08:00–09:30", day22[0].timeLabel)
        assertEquals("08:00", day22[1].timeLabel)
        assertEquals("10:00–11:00", day22[2].timeLabel)
        assertEquals("23:59", day22[3].timeLabel)
        assertEquals("A1", day22[0].subtitle)
        assertNull(day22[1].subtitle)
        assertNull(day22[2].subtitle)
        assertEquals("Mathe", day22[3].subtitle)
        assertNull(day22[4].timeLabel)
        assertEquals("Blatt", day22[4].title)

        val day23 = CalendarLogic.entriesForDay(data, "2026-12-23")
        assertEquals(listOf("t3"), day23.map { it.id })
        assertEquals(CalendarEntryKind.KLAUSUR, day23.single().kind)
        assertEquals("08:00", day23.single().timeLabel)
        assertEquals(listOf("t1"), CalendarLogic.entriesForDay(data, "2026-12-20").map { it.id })
        assertEquals(listOf("t1"), CalendarLogic.entriesForDay(data, "2026-12-21").map { it.id })
        assertTrue(CalendarLogic.entriesForDay(data, "kein Datum").isEmpty())

        val byDate = CalendarLogic.entriesByDate(data)
        assertTrue(byDate.containsKey("2026-12-20"))
        assertTrue(byDate.containsKey("2026-12-21"))
        assertEquals(5, byDate["2026-12-22"]?.size)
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
            modules = mapOf("Mathe" to Module(color = "#a78bfa")),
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
        assertTrue(day22.markerColors.isEmpty())
        assertTrue(day22.eventDotColors.isEmpty())
        assertEquals(0, day22.entryCount)
        val day23 = month.days.first { it.iso == "2026-12-23" }
        assertEquals(listOf(CalendarEntryKind.EVENT), day23.markers)
        assertEquals(1, day23.entryCount)

        // Im Web bleibt der ausgefallene Termin in der Tagesliste und behält dort die Modulfarbe.
        val dayEntries = CalendarLogic.entriesForDay(data, "2026-12-22")
        assertEquals(1, dayEntries.size)
        assertTrue(dayEntries.single().cancelled)
        assertEquals(0xFFA78BFAL, dayEntries.single().colorArgb)
        assertEquals(0xFFA78BFAL, dayEntries.single().moduleColorArgb)
    }

    @Test
    fun eventsUseExactModuleColorAndWebFallbacks() {
        val today = millis(2026, 12, 22)
        val data = UserData(
            modules = mapOf(
                "Mathe" to Module(color = "#A78BFA"),
                "OhneFarbe" to Module(),
            ),
            events = listOf(
                Event(id = "e1", name = "Mathe", date = "2026-12-22", start = 480, end = 570),
                Event(id = "e2", name = "Fremd", date = "2026-12-22", start = 600, end = 660),
                Event(id = "e3", name = "OhneFarbe", date = "2026-12-22", start = 720, end = 780),
            ),
        )
        val entries = CalendarLogic.entriesForDay(data, "2026-12-22")
        assertEquals(listOf("e1", "e2", "e3"), entries.map { it.id })
        // colorOf im Web: Modulfarbe, sonst #64748b.
        assertEquals(0xFFA78BFAL, entries[0].colorArgb)
        assertEquals(0xFFA78BFAL, entries[0].moduleColorArgb)
        assertEquals(0xFF64748BL, entries[1].colorArgb)
        assertNull(entries[1].moduleColorArgb)
        assertEquals(0xFF64748BL, entries[2].colorArgb)
        assertNull(entries[2].moduleColorArgb)

        // Monatspunkte im Web: Modulfarbe, sonst null (= var(--accent)).
        val day = CalendarLogic.monthForOffset(today, 0, data, utc).days.first { it.iso == "2026-12-22" }
        assertEquals(listOf<Long?>(0xFFA78BFAL, null, null), day.eventDotColors)
        assertEquals(0xFFA78BFAL, day.markerColors[day.markers.indexOf(CalendarEntryKind.EVENT)])
        assertTrue(day.markerColors.all { it != 0L })
    }

    @Test
    fun calendarUsesRawPlanColorsAndDoneColorForMonthMarkers() {
        val data = UserData(
            modules = mapOf("Mathe" to Module(color = "#a78bfa")),
            todos = listOf(
                Todo(id = "t1", title = "Offen", type = "todo", date = "2026-12-22"),
                Todo(id = "t2", title = "Fertig", type = "abgabe", date = "2026-12-22", done = true),
                Todo(id = "t3", title = "Klausur", type = "klausur", module = "Mathe", date = "2026-12-23"),
            ),
            settings = Settings(
                plan = PlanColors(todo = "#112233", abgabe = "#445566", klausur = "#778899", done = "#abcdef"),
            ),
        )
        val entries22 = CalendarLogic.entriesForDay(data, "2026-12-22")
        val open = entries22.first { it.id == "t1" }
        val done = entries22.first { it.id == "t2" }
        assertEquals(CalendarEntryKind.TODO, open.kind)
        assertEquals(0xFF112233L, open.colorArgb)
        assertEquals(0xFF445566L, done.colorArgb)
        assertTrue(done.done)
        assertNull(open.subtitleColorArgb)

        val klausur = CalendarLogic.entriesForDay(data, "2026-12-23").single()
        assertEquals(CalendarEntryKind.KLAUSUR, klausur.kind)
        assertEquals(0xFF778899L, klausur.colorArgb)
        assertEquals(0xFFA78BFAL, klausur.subtitleColorArgb)

        val month = CalendarLogic.monthForOffset(millis(2026, 12, 22), 0, data, utc)
        val day22 = month.days.first { it.iso == "2026-12-22" }
        assertEquals(
            0xFF112233L,
            day22.markerColors[day22.markers.indexOf(CalendarEntryKind.TODO)],
        )
        // Erledigte Aufgabe nutzt wie `calColor` der Web-App die done-Farbe.
        assertEquals(
            0xFFABCDEFL,
            day22.markerColors[day22.markers.indexOf(CalendarEntryKind.ABGABE)],
        )
        val day23 = month.days.first { it.iso == "2026-12-23" }
        assertEquals(
            0xFF778899L,
            day23.markerColors[day23.markers.indexOf(CalendarEntryKind.KLAUSUR)],
        )
    }

    @Test
    fun foldedWeekStartsMondayAndFormatsRangeLikeWeb() {
        val today = millis(2026, 12, 22)
        val data = UserData(
            events = listOf(Event(id = "e1", name = "Mathe", date = "2026-12-23", start = 480, end = 570)),
        )
        val week = CalendarLogic.weekForDate("2026-12-22", today, data, utc)
        assertEquals(
            listOf(
                "2026-12-21", "2026-12-22", "2026-12-23", "2026-12-24",
                "2026-12-25", "2026-12-26", "2026-12-27",
            ),
            week.days.map { it.iso },
        )
        assertEquals((0..6).toList(), week.days.map { it.weekdayIndex })
        assertEquals("21. Dez – 27. Dez 2026", week.label)
        assertTrue(week.days[1].isToday)
        assertFalse(week.days[2].isToday)
        assertEquals(listOf(CalendarEntryKind.EVENT), week.days[2].markers)
        assertEquals(1, week.days[2].entryCount)
        assertTrue(week.days.all { it.inMonth })

        val cross = CalendarLogic.weekForDate("2026-12-31", today, data, utc)
        assertEquals("2026-12-28", cross.days.first().iso)
        assertEquals("2027-01-03", cross.days.last().iso)
        assertEquals("28. Dez – 3. Jan 2027", cross.label)
        assertTrue(cross.days.first().inMonth)
        assertFalse(cross.days.last().inMonth)

        assertEquals("2026-12-21", CalendarLogic.mondayIso("2026-12-22"))
        assertEquals("2027-01-04", CalendarLogic.addDaysIso("2026-12-28", 7))
        assertNull(CalendarLogic.addDaysIso("kein Datum", 7))
        assertEquals(1, CalendarLogic.monthOffsetForIso(today, "2027-01-05", utc))
        assertEquals(-1, CalendarLogic.monthOffsetForIso(today, "2026-11-30", utc))
    }

    @Test
    fun adjacentMonthCellsShowEntriesButStayOutOfMonthDays() {
        val today = millis(2026, 12, 22)
        val data = UserData(
            events = listOf(Event(id = "e1", name = "Mathe", date = "2027-01-02", start = 480, end = 540)),
        )
        val month = CalendarLogic.monthForOffset(today, 0, data, utc)
        val cell = month.weeks.flatten().filterNotNull().first { it.iso == "2027-01-02" }
        assertFalse(cell.inMonth)
        assertEquals(1, cell.entryCount)
        assertTrue(month.days.none { it.iso == "2027-01-02" })
        assertTrue(month.weeks.flatten().filterNotNull().first { it.iso == "2026-12-22" }.isToday)
    }

    @Test
    fun dayPanelListsEventsOpenTodosByTimeAndDoneLast() {
        val data = UserData(
            modules = mapOf("Mathe" to Module(color = "#a78bfa")),
            events = listOf(
                Event(id = "e2", name = "Physik", date = "2026-12-22", start = 600, end = 660, room = "B2"),
                Event(id = "e1", name = "Mathe", date = "2026-12-22", start = 480, end = 570, room = "A1"),
            ),
            todos = listOf(
                Todo(id = "t1", title = "Ohne Zeit", type = "todo", date = "2026-12-22"),
                Todo(id = "t2", title = "Abends", type = "abgabe", module = "Mathe", date = "2026-12-22", time = "23:59"),
                Todo(id = "t3", title = "Klausur morgen", type = "klausur", date = "2026-12-23"),
                Todo(id = "t4", title = "Erledigt", type = "todo", date = "2026-12-22", time = "08:00", done = true),
                Todo(id = "t5", title = "Frueh", type = "todo", date = "2026-12-23", time = "07:00"),
                Todo(id = "t6", title = "Zeitraum", type = "todo", date = "2026-12-20", endDate = "2026-12-23", time = "12:00"),
            ),
        )
        val panel = CalendarLogic.dayPanel(data, todayIso = "2026-12-22", iso = "2026-12-22")
        assertFalse(panel.isEmpty)
        assertEquals(listOf("e1", "e2"), panel.events.map { it.id })
        assertEquals("08:00–09:30", panel.events[0].timeLabel)
        assertEquals("A1", panel.events[0].subtitle)
        assertEquals(0xFFA78BFAL, panel.events[0].colorArgb)
        // Offene Aufgaben nach Uhrzeit (ohne Uhrzeit zuerst), Zeitraum-Aufgaben zählen mit.
        assertEquals(listOf("t1", "t6", "t2"), panel.openTodos.map { it.todo.id })
        assertEquals(listOf("t4"), panel.doneTodos.map { it.todo.id })
        val t2 = panel.openTodos[2]
        assertEquals("Abgabe", t2.typeLabel)
        assertEquals(0xFFA78BFAL, t2.moduleColorArgb)
        assertTrue(t2.canCheck)

        // Am 23.12.: Klausur dieses Tages (ohne Uhrzeit zuerst), dann 07:00 und der Zeitraum bis 12:00.
        val next = CalendarLogic.dayPanel(data, todayIso = "2026-12-22", iso = "2026-12-23")
        assertEquals(listOf("t3", "t5", "t6"), next.openTodos.map { it.todo.id })
        assertFalse(next.openTodos.first().canCheck)
        assertTrue(next.openTodos.last().canCheck)
        assertTrue(next.doneTodos.isEmpty())

        val empty = CalendarLogic.dayPanel(data, todayIso = "2026-12-22", iso = "2026-12-25")
        assertTrue(empty.isEmpty)
        assertTrue(empty.events.isEmpty() && empty.openTodos.isEmpty() && empty.doneTodos.isEmpty())
        assertTrue(CalendarLogic.dayPanel(data, todayIso = "2026-12-22", iso = "kein Datum").isEmpty)
    }

    @Test
    fun rowDoubleTapNeedsSameRowWithin450Ms() {
        assertTrue(CalendarLogic.isRowDoubleTap("t1", 1000L, "t1", 1450L))
        assertFalse(CalendarLogic.isRowDoubleTap("t1", 1000L, "t1", 1451L))
        assertFalse(CalendarLogic.isRowDoubleTap("t1", 1000L, "t2", 1100L))
        assertFalse(CalendarLogic.isRowDoubleTap(null, 0L, "t1", 10L))
        assertFalse(CalendarLogic.isRowDoubleTap("t1", 1000L, "t1", 900L))
    }

    @Test
    fun dayLabelFormatsGermanWeekdayAndDate() {
        assertEquals("Dienstag, 22. Dezember 2026", CalendarLogic.dayLabel("2026-12-22"))
        assertEquals("kein Datum", CalendarLogic.dayLabel("kein Datum"))
    }

    @Test
    fun monthCellMarksFollowWebRulesForSpansDoneAndColors() {
        val today = millis(2026, 12, 22)
        val data = UserData(
            modules = mapOf("Mathe" to Module(color = "#a78bfa")),
            events = listOf(Event(id = "e1", name = "Mathe", date = "2026-12-22", start = 480, end = 570, room = "A1")),
            todos = listOf(
                Todo(id = "t1", title = "Klausur", type = "klausur", date = "2026-12-22"),
                Todo(id = "t2", title = "Fertig", type = "todo", date = "2026-12-22", done = true),
                Todo(id = "t3", title = "Projekt", type = "abgabe", date = "2026-12-20", endDate = "2026-12-22"),
                Todo(id = "t4", title = "Lang", type = "todo", date = "2026-12-22", endDate = "2026-12-23"),
            ),
            settings = Settings(
                plan = PlanColors(todo = "#112233", abgabe = "#445566", klausur = "#778899", done = "#abcdef"),
            ),
        )
        val month = CalendarLogic.monthForOffset(today, 0, data, utc)
        val day22 = month.days.first { it.iso == "2026-12-22" }

        // `todosOn` + done zuletzt, Farben wie `calColor` (erledigt → done).
        assertEquals(listOf("t1", "t3", "t4", "t2"), day22.todoMarks.map { it.id })
        val klausur = day22.todoMarks[0]
        assertEquals(CalendarEntryKind.KLAUSUR, klausur.kind)
        assertEquals(0xFF778899L, klausur.colorArgb)
        assertFalse(klausur.done)
        assertFalse(klausur.hasSpan)
        assertTrue(klausur.showInBar)

        val submission = day22.todoMarks[1]
        assertEquals(0xFF445566L, submission.colorArgb)
        assertTrue(submission.hasSpan)
        assertTrue(submission.isContinuation)
        assertTrue(submission.showInBar)

        val spanTodo = day22.todoMarks[2]
        assertEquals(0xFF112233L, spanTodo.colorArgb)
        assertTrue(spanTodo.hasSpan)
        assertFalse(spanTodo.isContinuation)
        assertFalse(spanTodo.showInBar)

        val done = day22.todoMarks[3]
        assertTrue(done.done)
        assertEquals(0xFFABCDEFL, done.colorArgb)

        // Höchste offene Art (Klausur > Abgabe > To-Do) und Zeitraum-Regel für Rahmen/Ring.
        assertEquals(0xFF778899L, day22.topOpenColorArgb)
        assertTrue(day22.hasSpan)
        assertEquals(5, day22.entryCount)

        val day20 = month.days.first { it.iso == "2026-12-20" }
        assertEquals(listOf("t3"), day20.todoMarks.map { it.id })
        assertFalse(day20.todoMarks.single().isContinuation)
        assertFalse(day20.todoMarks.single().showInBar)
        assertEquals(0xFF445566L, day20.topOpenColorArgb)
        assertTrue(day20.hasSpan)

        val day23 = month.days.first { it.iso == "2026-12-23" }
        assertEquals(listOf("t4"), day23.todoMarks.map { it.id })
        assertTrue(day23.todoMarks.single().isContinuation)
        assertTrue(day23.todoMarks.single().showInBar)
        assertEquals(0xFF112233L, day23.topOpenColorArgb)

        val day25 = month.days.first { it.iso == "2026-12-25" }
        assertNull(day25.topOpenColorArgb)
        assertFalse(day25.hasSpan)
        assertTrue(day25.todoMarks.isEmpty())

        assertEquals(listOf("t1", "t3", "t4", "t2"), CalendarLogic.todosOn(data, "2026-12-22").map { it.id })
        assertEquals(listOf("t3"), CalendarLogic.todosOn(data, "2026-12-21").map { it.id })
        assertTrue(CalendarLogic.todosOn(data, "kein Datum").isEmpty())
    }

    @Test
    fun searchFiltersAndSortsTodosAndEventsLikeWeb() {
        val data = UserData(
            modules = linkedMapOf(
                "Mathe" to Module(color = "#a78bfa"),
                "Physik" to Module(color = "#60a5fa"),
            ),
            todos = listOf(
                Todo(id = "t1", title = "Blatt 1", type = "todo", module = "Mathe", date = "2026-12-22", time = "23:59", priority = "niedrig"),
                Todo(id = "t2", title = "Blatt 2", type = "todo", module = "Mathe", date = "2026-12-22", priority = "hoch"),
                Todo(id = "t3", title = "Projekt", type = "abgabe", module = "Physik", date = "2026-12-24"),
                Todo(id = "t4", title = "Klausur Mathe", type = "klausur", module = "Mathe", date = "2026-12-23", done = true),
                Todo(id = "t5", title = "Ohne Datum", type = "todo", module = "Mathe"),
            ),
            events = listOf(
                Event(id = "e1", name = "Mathe", date = "2026-12-22", start = 600, end = 690, room = "A1"),
                Event(id = "e2", name = "Physik", date = "2026-12-22", start = 480, end = 570, room = "B2"),
                Event(id = "e3", name = "Mathe", date = "2026-12-23", start = 480, end = 570),
                Event(id = "e4", name = "Fremd", date = "2026-12-22", start = 480, end = 570),
            ),
        )

        // Suche in Titel + CAT_LABEL (deutsch, ohne Groß/klein); Abgabe trifft auch "Projekt".
        val byLabel = CalendarLogic.search(data, "ABGABE", "", "", "", "")
        assertEquals(listOf("t3"), byLabel.todoHits.map { it.id })
        assertTrue(byLabel.eventHits.isEmpty())
        assertEquals(1, byLabel.total)

        // Raum-Suche nur bei Terminen (Name + Raum); Modul wird bei Aufgaben nicht durchsucht.
        val byRoom = CalendarLogic.search(data, "a1", "", "", "", "")
        assertTrue(byRoom.todoHits.isEmpty())
        assertEquals(listOf("e1"), byRoom.eventHits.map { it.id })
        assertEquals("Vorlesung · 22.12.2026 · 10:00 · A1", byRoom.eventHits.single().subtitle)
        assertEquals(0xFFA78BFAL, byRoom.eventHits.single().colorArgb)
        assertEquals("Mathe", byRoom.eventHits.single().title)
        assertEquals("2026-12-22", byRoom.eventHits.single().dateIso)

        val byMathe = CalendarLogic.search(data, "mathe", "", "", "", "")
        assertEquals(listOf("t4"), byMathe.todoHits.map { it.id })
        assertEquals(listOf("e1", "e3"), byMathe.eventHits.map { it.id })

        // Art-Filter: Aufgaben nur To-Dos, Vorlesungen nur Termine.
        val onlyTodos = CalendarLogic.search(data, "", "", "", "todo", "")
        assertEquals(listOf("t2", "t1", "t5"), onlyTodos.todoHits.map { it.id })
        assertTrue(onlyTodos.eventHits.isEmpty())
        assertEquals("To-Do · 22.12.2026 · 23:59", onlyTodos.todoHits[1].subtitle)
        assertEquals("To-Do · ohne Datum", onlyTodos.todoHits[2].subtitle)

        val onlyLectures = CalendarLogic.search(data, "", "", "", "vorlesung", "")
        assertTrue(onlyLectures.todoHits.isEmpty())
        assertEquals(listOf("e2", "e4", "e1", "e3"), onlyLectures.eventHits.map { it.id })
        assertEquals("Vorlesung · 22.12.2026 · 08:00 · B2", onlyLectures.eventHits[0].subtitle)
        assertEquals("Vorlesung · 22.12.2026 · 08:00", onlyLectures.eventHits[1].subtitle)
        assertEquals(0xFF64748BL, onlyLectures.eventHits[1].colorArgb)

        // Modul-Filter: Aufgaben über module, Termine über name.
        val mathe = CalendarLogic.search(data, "", "", "", "", "Mathe")
        assertEquals(listOf("t2", "t1", "t4", "t5"), mathe.todoHits.map { it.id })
        assertEquals(listOf("e1", "e3"), mathe.eventHits.map { it.id })
        // Trefferfarbe bei Aufgaben ist catColor(type), auch bei erledigten.
        assertEquals(0xFFF43F5EL, mathe.todoHits[2].colorArgb)
        assertEquals("Klausur · 23.12.2026", mathe.todoHits[2].subtitle)

        val submission = CalendarLogic.search(data, "", "", "", "abgabe", "Physik")
        assertEquals(listOf("t3"), submission.todoHits.map { it.id })
        assertTrue(submission.eventHits.isEmpty())

        // Datumsbereich gilt für `date` (nicht `endDate`) und schließt Aufgaben ohne Datum aus.
        val day22 = CalendarLogic.search(data, "", "2026-12-22", "2026-12-22", "", "")
        assertEquals(listOf("t2", "t1"), day22.todoHits.map { it.id })
        assertEquals(listOf("e2", "e4", "e1"), day22.eventHits.map { it.id })
    }

    @Test
    fun overviewItemsFilterByCategoryShowDoneSortAndCheckRules() {
        val data = UserData(
            modules = mapOf(
                "Mathe" to Module(color = "#a78bfa"),
                "OhneFarbe" to Module(),
            ),
            todos = listOf(
                Todo(id = "t1", title = "Offen", type = "todo", module = "Mathe", date = "2026-12-24"),
                Todo(id = "t2", title = "Fertig", type = "abgabe", module = "OhneFarbe", date = "2026-12-22", done = true),
                Todo(id = "t3", title = "Klausur heute", type = "klausur", date = "2026-12-22"),
                Todo(id = "t4", title = "Klausur morgen", type = "klausur", date = "2026-12-23"),
                Todo(id = "t5", title = "Ohne Datum", type = "todo", priority = "niedrig"),
            ),
            settings = Settings(
                plan = PlanColors(todo = "#112233", abgabe = "#445566", klausur = "#778899", done = "#abcdef"),
            ),
        )

        val open = CalendarLogic.overviewItems(data, "alle", showDone = false, todayIso = "2026-12-22")
        assertEquals(listOf("t3", "t4", "t1", "t5"), open.map { it.todo.id })
        val todayExam = open[0]
        assertEquals("Klausur", todayExam.typeLabel)
        assertEquals("mittel", todayExam.priorityLabel)
        assertEquals(0xFF778899L, todayExam.colorArgb)
        assertTrue(todayExam.canCheck)
        assertNull(todayExam.moduleColorArgb)
        val tomorrowExam = open[1]
        assertFalse(tomorrowExam.canCheck)
        val openTodo = open[2]
        assertEquals("To-Do", openTodo.typeLabel)
        assertEquals(0xFF112233L, openTodo.colorArgb)
        assertEquals(0xFFA78BFAL, openTodo.moduleColorArgb)
        assertTrue(openTodo.canCheck)
        assertEquals("niedrig", open[3].priorityLabel)

        val withDone = CalendarLogic.overviewItems(data, "alle", showDone = true, todayIso = "2026-12-22")
        assertEquals(listOf("t2", "t3", "t4", "t1", "t5"), withDone.map { it.todo.id })
        val doneAbgabe = withDone[0]
        assertTrue(doneAbgabe.todo.done)
        assertEquals("Abgabe", doneAbgabe.typeLabel)
        // `todoRow` nutzt catColor(t.type), nicht die done-Farbe.
        assertEquals(0xFF445566L, doneAbgabe.colorArgb)
        assertEquals(0xFF64748BL, doneAbgabe.moduleColorArgb)
        assertTrue(doneAbgabe.canCheck)

        val exams = CalendarLogic.overviewItems(data, "klausur", showDone = false, todayIso = "2026-12-22")
        assertEquals(listOf("t3", "t4"), exams.map { it.todo.id })
        val todos = CalendarLogic.overviewItems(data, "todo", showDone = false, todayIso = "2026-12-22")
        assertEquals(listOf("t1", "t5"), todos.map { it.todo.id })
        val abgaben = CalendarLogic.overviewItems(data, "abgabe", showDone = false, todayIso = "2026-12-22")
        assertTrue(abgaben.isEmpty())
        assertEquals(4, CalendarLogic.openTodoCount(data))
    }

    @Test
    fun moduleNamesSortGermanAndDotDateFormatsLikeWeb() {
        assertEquals(
            listOf("Chemie", "Mathe", "Physik"),
            CalendarLogic.sortedModuleNames(listOf("Physik", "Mathe", "Chemie")),
        )
        assertEquals("22.12.2026", CalendarLogic.formatDotDate("2026-12-22"))
        assertEquals("01.01.2027", CalendarLogic.formatDotDate("2027-01-01"))
        assertEquals("kein Datum", CalendarLogic.formatDotDate("kein Datum"))
    }

    @Test
    fun multiDaySpansFollowWebOverlayRulesForEdgesOrderAndColors() {
        val today = millis(2026, 12, 22)
        val data = UserData(
            todos = listOf(
                Todo(id = "t1", title = "Kurz", type = "todo", date = "2026-12-20", endDate = "2026-12-23"),
                Todo(id = "t2", title = "Lang", type = "klausur", date = "2026-12-16", endDate = "2026-12-29", done = true),
                Todo(id = "t3", title = "EinTag", type = "abgabe", date = "2026-12-22", endDate = "2026-12-22"),
            ),
            settings = Settings(
                plan = PlanColors(todo = "#112233", abgabe = "#445566", klausur = "#778899", done = "#abcdef"),
            ),
        )
        val month = CalendarLogic.monthForOffset(today, 0, data, utc)
        fun day(iso: String) = month.days.first { it.iso == iso }

        // Start am Sonntag: t1 beginnt hier (alle vier Kanten), t2 läuft bereits darüber.
        val start = day("2026-12-20")
        assertEquals(listOf("t1", "t2"), start.spans.map { it.id })
        assertTrue(start.hasSpan)
        val s20 = start.spans[0]
        assertEquals(0, s20.index)
        assertEquals(0xFF112233L, s20.colorArgb)
        assertFalse(s20.done)
        assertTrue(s20.left && s20.right && s20.top && s20.bottom)
        val s20t2 = start.spans[1]
        assertEquals(1, s20t2.index)
        assertTrue(s20t2.done)
        assertFalse(s20t2.left)
        assertTrue(s20t2.right && s20t2.top)
        assertFalse(s20t2.bottom)
        assertFalse(day("2026-12-15").hasSpan)
        assertTrue(day("2026-12-15").spans.isEmpty())
        assertTrue(day("2026-12-22").spans.none { it.id == "t3" })

        // 21.12. (Montag): Reihenfolge wie todosOn, Index 0/1, Überlappung mit unterschiedlichem Inset.
        val d21 = day("2026-12-21")
        assertEquals(listOf("t1", "t2"), d21.spans.map { it.id })
        assertEquals(listOf(0, 1), d21.spans.map { it.index })
        val s21t1 = d21.spans[0]
        assertTrue(s21t1.left)
        assertFalse(s21t1.right)
        assertTrue(s21t1.top)
        assertTrue(s21t1.bottom)
        val s21t2 = d21.spans[1]
        assertTrue(s21t2.left)
        assertFalse(s21t2.right)
        assertTrue(s21t2.top)
        assertFalse(s21t2.bottom)
        assertTrue(s21t2.done)
        assertEquals(0xFFABCDEFL, s21t2.colorArgb)

        // 23.12. (Ende von t1, Mitte von t2): Endkante rechts, keine linke Kante in der Wochenmitte.
        val d23 = day("2026-12-23")
        assertEquals(listOf("t1", "t2"), d23.spans.map { it.id })
        val s23t1 = d23.spans[0]
        assertFalse(s23t1.left)
        assertTrue(s23t1.right)
        assertTrue(s23t1.top)
        assertTrue(s23t1.bottom)
        val s23t2 = d23.spans[1]
        assertFalse(s23t2.left)
        assertFalse(s23t2.right)
        assertFalse(s23t2.top)
        assertTrue(s23t2.bottom)

        // Außerhalb der ersten/letzten sieben Tage keine oberen/unteren Kanten.
        val d25 = day("2026-12-25")
        assertEquals(listOf("t2"), d25.spans.map { it.id })
        val s25 = d25.spans.single()
        assertEquals(0, s25.index)
        assertFalse(s25.left)
        assertFalse(s25.right)
        assertFalse(s25.top)
        assertTrue(s25.bottom)

        // 29.12. (Dienstag, Ende): rechte Kante, untere Kante, kein oberer Rahmen mehr.
        val d29 = day("2026-12-29")
        val s29 = d29.spans.single()
        assertEquals("t2", s29.id)
        assertFalse(s29.left)
        assertTrue(s29.right)
        assertFalse(s29.top)
        assertTrue(s29.bottom)
        assertTrue(day("2026-12-30").spans.isEmpty())

        // Wochenansicht nutzt dieselben Span-Regeln.
        val week = CalendarLogic.weekForDate("2026-12-21", today, data, utc)
        assertEquals(d21.spans, week.days.first { it.iso == "2026-12-21" }.spans)
    }

    @Test
    fun datePickerUsesUtcMidnightAndRoundTripsIso() {
        assertEquals(0L, CalendarLogic.isoToUtcMillis("1970-01-01"))
        val millis = CalendarLogic.isoToUtcMillis("2026-12-22")
        assertTrue(millis != null)
        assertEquals("2026-12-22", CalendarLogic.utcMillisToIso(millis!!))
        assertEquals(
            millis,
            CalendarLogic.isoToUtcMillis("22.12.2026"),
        )
        assertEquals(
            "2027-01-01",
            CalendarLogic.utcMillisToIso(CalendarLogic.isoToUtcMillis("2027-01-01")!!),
        )
        assertNull(CalendarLogic.isoToUtcMillis(""))
        assertNull(CalendarLogic.isoToUtcMillis("2026-02-30"))
    }
}
