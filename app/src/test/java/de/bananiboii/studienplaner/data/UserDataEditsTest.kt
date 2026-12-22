package de.bananiboii.studienplaner.data

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class UserDataEditsTest {

    private fun utcMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.GERMANY)
        cal.clear()
        cal.set(year, month - 1, day, hour, minute, 0)
        return cal.timeInMillis
    }

    private fun todo(id: String, done: Boolean = false) = Todo(
        id = id,
        title = "Blatt $id",
        type = "todo",
        module = "Mathe",
        priority = "hoch",
        date = "2026-12-22",
        endDate = "2026-12-23",
        time = "23:59",
        duration = 60,
        done = done,
        doneAt = null,
        subs = listOf(Subtask(id = "s1", title = "Teil 1")),
    )

    @Test
    fun toggleTodoDoneMarksDoneAndReopensWithoutLosingFields() {
        val now = utcMillis(2026, 12, 22, 10, 0)
        val data = UserData(
            events = listOf(Event(id = "e1", name = "Mathe")),
            todos = listOf(todo("t1"), todo("t2")),
            updatedAt = 100L,
        )

        val checked = UserDataEdits.toggleTodoDone(data, "t1", now)

        assertEquals(now, checked.updatedAt)
        assertEquals(listOf("e1"), checked.events.map { it.id })
        val first = checked.todos[0]
        assertTrue(first.done)
        assertEquals("2026-12-22T10:00:00.000Z", first.doneAt)
        assertEquals("Blatt t1", first.title)
        assertEquals("Mathe", first.module)
        assertEquals("hoch", first.priority)
        assertEquals("2026-12-23", first.endDate)
        assertEquals(60, first.duration)
        assertEquals(listOf("s1"), first.subs?.map { it.id })
        assertFalse(checked.todos[1].done)

        val reopened = UserDataEdits.toggleTodoDone(checked, "t1", now + 5000)

        assertEquals(now + 5000, reopened.updatedAt)
        val again = reopened.todos[0]
        assertFalse(again.done)
        assertNull(again.doneAt)
        assertEquals("Blatt t1", again.title)
        assertEquals(listOf("s1"), again.subs?.map { it.id })
    }

    @Test
    fun toggleTodoWithUnknownIdReturnsSameDocument() {
        val data = UserData(todos = listOf(todo("t1")), updatedAt = 100L)
        val result = UserDataEdits.toggleTodoDone(data, "fehlt", 200L)
        assertSame(data, result)
    }

    @Test
    fun upsertEventAddsNewEventAndReplacesExistingInPlace() {
        val now = utcMillis(2026, 12, 22, 11, 0)
        val original = Event(
            id = "e1",
            name = "Mathe",
            date = "2026-12-22",
            start = 480,
            end = 540,
            room = "A1",
            topicId = "t1",
            cancelled = false,
        )
        val other = Event(id = "e2", name = "Physik", date = "2026-12-23", start = 600, end = 660)
        val data = UserData(events = listOf(original, other), updatedAt = 100L)

        val edited = original.copy(name = "Mathe II", date = "2026-12-24", start = 540, end = 630, room = "B1", desc = "Notiz")
        val updated = UserDataEdits.upsertEvent(data, edited, now)

        assertEquals(now, updated.updatedAt)
        assertEquals(listOf("e1", "e2"), updated.events.map { it.id })
        assertEquals("Mathe II", updated.events[0].name)
        assertEquals("2026-12-24", updated.events[0].date)
        assertEquals(540, updated.events[0].start)
        assertEquals(630, updated.events[0].end)
        assertEquals("B1", updated.events[0].room)
        assertEquals("Notiz", updated.events[0].desc)
        assertEquals("t1", updated.events[0].topicId)
        assertEquals(false, updated.events[0].cancelled)
        assertEquals(other, updated.events[1])

        val created = Event(id = "evt-neu", name = "Chemie", date = "2026-12-25", start = 480, end = 570, room = "C3", desc = "Kurz")
        val added = UserDataEdits.upsertEvent(updated, created, now + 1000)

        assertEquals(now + 1000, added.updatedAt)
        assertEquals(listOf("e1", "e2", "evt-neu"), added.events.map { it.id })
        assertEquals(created, added.events[2])
    }
}
