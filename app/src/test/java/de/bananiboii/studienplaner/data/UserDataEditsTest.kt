package de.bananiboii.studienplaner.data

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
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

    @Test
    fun upsertTodoAddsNewTodoAndEditsExistingWithoutLosingFields() {
        val now = utcMillis(2026, 12, 22, 12, 0)
        val existing = todo("t1", done = true).copy(
            doneAt = "2026-12-22T09:00:00.000Z",
            priority = "hoch",
            endDate = "2026-12-23",
            subs = listOf(Subtask(id = "s1", title = "Teil 1")),
            extras = JsonObject(mapOf("extraTodo" to JsonPrimitive("bleibt"))),
        )
        val data = UserData(todos = listOf(existing, todo("t2")), updatedAt = 100L)
        val edited = existing.copy(title = "Blatt neu", type = "abgabe", date = "2026-12-24", module = "Physik")

        val updated = UserDataEdits.upsertTodo(data, edited, now)

        assertEquals(now, updated.updatedAt)
        assertEquals(listOf("t1", "t2"), updated.todos.map { it.id })
        val first = updated.todos[0]
        assertEquals("Blatt neu", first.title)
        assertEquals("abgabe", first.type)
        assertEquals("2026-12-24", first.date)
        assertEquals("Physik", first.module)
        assertTrue(first.done)
        assertEquals("2026-12-22T09:00:00.000Z", first.doneAt)
        assertEquals("hoch", first.priority)
        assertEquals(listOf("s1"), first.subs?.map { it.id })
        assertEquals("bleibt", (first.extras["extraTodo"] as JsonPrimitive).content)

        val created = Todo(
            id = "todo-neu",
            title = "Neu",
            type = "klausur",
            date = "2026-12-25",
            module = null,
            done = false,
        )
        val added = UserDataEdits.upsertTodo(updated, created, now + 1000)

        assertEquals(now + 1000, added.updatedAt)
        assertEquals(listOf("t1", "t2", "todo-neu"), added.todos.map { it.id })
        assertEquals(created, added.todos[2])
    }

    @Test
    fun deleteEventMovesToTrashAndRestoreBringsItBack() {
        val now = utcMillis(2026, 12, 22, 13, 0)
        val event = Event(
            id = "e1",
            name = "Mathe",
            date = "2026-12-22",
            start = 480,
            end = 540,
            room = "A1",
            desc = "Kurz",
            topicId = "top1",
            cancelled = true,
        )
        val data = UserData(events = listOf(event), todos = listOf(todo("t1")), updatedAt = 100L)

        val deleted = UserDataEdits.deleteEvent(data, "e1", now)

        assertEquals(now, deleted.updatedAt)
        assertTrue(deleted.events.isEmpty())
        assertEquals(listOf("t1"), deleted.todos.map { it.id })
        val item = deleted.trash.single()
        assertEquals("event", item.type)
        assertEquals(now, item.deletedAt)
        assertNull(item.extra)
        assertTrue(item.data is JsonObject)

        val stored = UserDataJson.parse(UserDataJson.toJson(deleted))
        val trashId = stored.trash.single().id
        val restored = UserDataEdits.restoreTrash(stored, trashId, now + 1000)

        assertEquals(now + 1000, restored.updatedAt)
        assertTrue(restored.trash.isEmpty())
        assertEquals(listOf("e1"), restored.events.map { it.id })
        val back = restored.events.single()
        assertEquals("Mathe", back.name)
        assertEquals("2026-12-22", back.date)
        assertEquals(480, back.start)
        assertEquals(540, back.end)
        assertEquals("A1", back.room)
        assertEquals("Kurz", back.desc)
        assertEquals("top1", back.topicId)
        assertEquals(true, back.cancelled)
    }

    @Test
    fun deleteTodoMovesToTrashRestoresAndCanBeDeletedForever() {
        val now = utcMillis(2026, 12, 22, 14, 0)
        val data = UserData(todos = listOf(todo("t1"), todo("t2")), updatedAt = 100L)

        val deleted = UserDataEdits.deleteTodo(data, "t1", now)

        assertEquals(now, deleted.updatedAt)
        assertEquals(listOf("t2"), deleted.todos.map { it.id })
        val item = deleted.trash.single()
        assertEquals("todo", item.type)
        assertEquals(now, item.deletedAt)
        assertNull(item.extra)

        val stored = UserDataJson.parse(UserDataJson.toJson(deleted))
        val trashId = stored.trash.single().id
        val restored = UserDataEdits.restoreTrash(stored, trashId, now + 1000)

        assertEquals(now + 1000, restored.updatedAt)
        assertTrue(restored.trash.isEmpty())
        assertEquals(listOf("t2", "t1"), restored.todos.map { it.id })
        val back = restored.todos.first { it.id == "t1" }
        assertEquals("Blatt t1", back.title)
        assertEquals("todo", back.type)
        assertEquals("2026-12-22", back.date)
        assertFalse(back.done)

        val deletedAgain = UserDataEdits.deleteTodo(restored, "t1", now + 2000)
        val secondTrashId = deletedAgain.trash.single().id
        val permanent = UserDataEdits.deleteTrashItem(deletedAgain, secondTrashId, now + 3000)

        assertEquals(now + 3000, permanent.updatedAt)
        assertTrue(permanent.trash.isEmpty())
        assertEquals(listOf("t2"), permanent.todos.map { it.id })
    }

    @Test
    fun restoreTrashIgnoresUnsupportedTypesAndPermanentDeleteRemovesThem() {
        val now = utcMillis(2026, 12, 22, 15, 0)
        val item = TrashItem(
            id = "tr-card",
            type = "card",
            data = JsonObject(mapOf("id" to JsonPrimitive("c1"), "title" to JsonPrimitive("Moodle"))),
            deletedAt = now,
        )
        val data = UserData(trash = listOf(item), updatedAt = 100L)

        assertSame(data, UserDataEdits.restoreTrash(data, "tr-card", now + 1000))

        val removed = UserDataEdits.deleteTrashItem(data, "tr-card", now + 2000)
        assertTrue(removed.trash.isEmpty())
        assertEquals(now + 2000, removed.updatedAt)
        assertEquals(emptyList<Event>(), removed.events)
    }
}
