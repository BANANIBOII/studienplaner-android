package de.bananiboii.studienplaner.ui.today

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

class TodayLogicTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance(utc, Locale.GERMANY)
        cal.clear()
        cal.set(year, month - 1, day, hour, minute, 0)
        return cal.timeInMillis
    }

    private fun event(
        id: String,
        name: String = "Mathe",
        date: String = "2026-12-22",
        start: Int = 8 * 60,
        end: Int = 9 * 60,
        room: String? = "A1",
        cancelled: Boolean? = null,
    ) = Event(id = id, name = name, date = date, start = start, end = end, room = room, cancelled = cancelled)

    private fun task(
        id: String,
        title: String,
        type: String = "todo",
        date: String? = "2026-12-22",
        endDate: String? = null,
        time: String? = null,
        module: String? = null,
        done: Boolean = false,
    ) = Todo(
        id = id,
        title = title,
        type = type,
        module = module,
        date = date,
        endDate = endDate,
        time = time,
        done = done,
    )

    @Test
    fun overviewSortsTodayEventsAndHighlightsRunningEvent() {
        val now = millis(2026, 12, 22, 9, 45)
        val data = UserData(
            events = listOf(
                event("c", name = "Chemie", start = 11 * 60, end = 12 * 60, room = "C3"),
                event("a", name = "Mathe", start = 8 * 60, end = 9 * 60),
                event("other", name = "Morgen", date = "2026-12-23", start = 8 * 60, end = 9 * 60),
                event("b", name = "Physik", start = 9 * 60 + 30, end = 11 * 60, room = "B1"),
            ),
            modules = mapOf("Mathe" to Module(color = "#2dd4bf")),
        )

        val overview = TodayLogic.overview(data, now, utc)

        assertEquals("Dienstag, 22. Dezember 2026", overview.dateLabel)
        assertEquals(listOf("a", "b", "c"), overview.events.map { it.id })

        val a = overview.events[0]
        assertTrue(a.isPast)
        assertFalse(a.isNext)
        assertEquals("08:00–09:00", a.timeLabel)
        assertEquals(0xFF2DD4BFL, a.colorArgb)

        val b = overview.events[1]
        assertTrue(b.isNext)
        assertTrue(b.isNow)
        assertFalse(b.isPast)
        assertEquals("09:30–11:00", b.timeLabel)
        assertEquals("B1", b.room)
        assertEquals(0xFF64748BL, b.colorArgb)

        val c = overview.events[2]
        assertFalse(c.isNext)
        assertFalse(c.isNow)
        assertFalse(c.isPast)

        val next = overview.nextEvent!!
        assertEquals("b", next.id)
        assertEquals("Physik", next.title)
    }

    @Test
    fun cancelledEventIsNotHighlightedAndNextFutureEventIsNotNow() {
        val data = UserData(
            events = listOf(
                event("cancelled", start = 8 * 60, end = 9 * 60, cancelled = true),
                event("later", start = 9 * 60, end = 10 * 60),
            ),
        )
        val overview = TodayLogic.overview(data, millis(2026, 12, 22, 8, 0), utc)

        assertEquals(listOf("cancelled", "later"), overview.events.map { it.id })
        val cancelled = overview.events[0]
        assertTrue(cancelled.cancelled)
        assertFalse(cancelled.isNext)
        val later = overview.events[1]
        assertTrue(later.isNext)
        assertFalse(later.isNow)
        assertEquals("later", overview.nextEvent!!.id)
    }

    @Test
    fun emptyDayHasFriendlyEmptyResultAndDefaultGroupColors() {
        val overview = TodayLogic.overview(UserData(settings = Settings(plan = null)), millis(2026, 12, 22, 10, 0), utc)

        assertTrue(overview.events.isEmpty())
        assertNull(overview.nextEvent)
        assertFalse(overview.hasTasks)
        assertEquals(listOf(DueGroup.TODO, DueGroup.ABGABE, DueGroup.KLAUSUR), overview.taskSections.map { it.group })
        assertTrue(overview.taskSections.all { it.tasks.isEmpty() })
        assertEquals(0xFF60A5FAL, overview.taskSections[0].colorArgb)
        assertEquals(0xFFF59E0BL, overview.taskSections[1].colorArgb)
        assertEquals(0xFFF43F5EL, overview.taskSections[2].colorArgb)
    }

    @Test
    fun dueTasksAreFilteredGroupedAndSorted() {
        val data = UserData(
            modules = mapOf("Mathe" to Module(color = "#2dd4bf")),
            settings = Settings(plan = PlanColors(todo = "#112233", abgabe = "#445566", klausur = "#778899")),
            todos = listOf(
                task("t1", "Blatt", type = "todo", date = "2026-12-22", time = "23:59", module = "Mathe"),
                task("t2", "Projekt", type = "abgabe", date = "2026-12-23"),
                task("t3", "Klausur Mathe", type = "klausur", date = "2026-12-20", endDate = "2026-12-24"),
                task("t4", "Fertig", type = "todo", date = "2026-12-22", done = true),
                task("t5", "Alt", type = "todo", date = "2026-12-21"),
                task("t6", "Fern", type = "abgabe", date = "2027-01-06"),
                task("t7", "Ohne Datum", type = "todo", date = null),
                task("t8", "Grenze", type = "todo", date = "2027-01-05"),
                task("t9", "Unbekannt", type = "etwas", date = "2026-12-25"),
            ),
        )

        val overview = TodayLogic.overview(data, millis(2026, 12, 22, 10, 0), utc)

        assertTrue(overview.hasTasks)
        assertEquals(listOf("t1", "t4", "t9", "t8"), overview.taskSections[0].tasks.map { it.id })
        assertEquals(listOf("t2"), overview.taskSections[1].tasks.map { it.id })
        assertEquals(listOf("t3"), overview.taskSections[2].tasks.map { it.id })
        assertEquals(0xFF112233L, overview.taskSections[0].colorArgb)
        assertEquals(0xFF445566L, overview.taskSections[1].colorArgb)
        assertEquals(0xFF778899L, overview.taskSections[2].colorArgb)

        val first = overview.taskSections[0].tasks[0]
        assertEquals("Heute", first.dueLabel)
        assertEquals("23:59", first.time)
        assertEquals("Mathe", first.module)
        assertEquals(0xFF2DD4BFL, first.moduleColorArgb)
        assertEquals(DueGroup.TODO, first.group)
        assertFalse(first.done)

        val done = overview.taskSections[0].tasks[1]
        assertEquals("t4", done.id)
        assertTrue(done.done)
        assertEquals("Heute", done.dueLabel)

        assertEquals("Fr, 25.12.", overview.taskSections[0].tasks[2].dueLabel)
        assertEquals(DueGroup.TODO, overview.taskSections[0].tasks[2].group)
        assertFalse(overview.taskSections[0].tasks[2].done)
        assertEquals("Di, 05.01.", overview.taskSections[0].tasks[3].dueLabel)

        val abgabe = overview.taskSections[1].tasks.single()
        assertEquals("Morgen", abgabe.dueLabel)
        assertEquals(DueGroup.ABGABE, abgabe.group)

        val klausur = overview.taskSections[2].tasks.single()
        assertEquals("Do, 24.12.", klausur.dueLabel)
        assertEquals("2026-12-24", klausur.dueIso)
        assertEquals(DueGroup.KLAUSUR, klausur.group)
    }
}
