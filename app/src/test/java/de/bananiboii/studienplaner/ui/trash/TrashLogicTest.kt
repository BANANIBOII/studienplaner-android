package de.bananiboii.studienplaner.ui.trash

import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.data.TrashItem
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.data.UserDataJson
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrashLogicTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance(utc, Locale.GERMANY)
        cal.clear()
        cal.set(year, month - 1, day, hour, minute, 0)
        return cal.timeInMillis
    }

    @Test
    fun kindOfMapsTypesAndCanRestoreEventsTodosAndModules() {
        assertEquals(TrashKind.EVENT, TrashLogic.kindOf("event"))
        assertEquals(TrashKind.TODO, TrashLogic.kindOf("Todo"))
        assertEquals(TrashKind.MODULE, TrashLogic.kindOf("module"))
        assertEquals(TrashKind.CARD, TrashLogic.kindOf("card"))
        assertEquals(TrashKind.NOTE, TrashLogic.kindOf("note"))
        assertEquals(TrashKind.OTHER, TrashLogic.kindOf("topic"))
        assertEquals(TrashKind.OTHER, TrashLogic.kindOf(null))
    }

    @Test
    fun formatDeletedAtUsesGermanDateTime() {
        val millis = millis(2026, 12, 22, 10, 30)
        assertEquals("22.12.2026, 10:30", TrashLogic.formatDeletedAt(millis, utc))
    }

    @Test
    fun entriesAreSortedNewestFirstWithTypeTitleAndDate() {
        val deletedAt = millis(2026, 12, 22, 10, 30)
        val event = Event(id = "e1", name = "Mathe", date = "2026-12-22", start = 480, end = 540)
        val todo = Todo(id = "t1", title = "Blatt 1", type = "todo", date = "2026-12-23")
        val card = TrashItem(
            id = "tr-card",
            type = "card",
            data = JsonObject(mapOf("id" to JsonPrimitive("c1"), "title" to JsonPrimitive("Moodle"))),
            deletedAt = deletedAt - 1000L,
        )
        val data = UserData(
            trash = listOf(
                card,
                TrashItem(
                    id = "tr-event",
                    type = "event",
                    data = UserDataJson.eventToJson(event),
                    deletedAt = deletedAt,
                ),
                TrashItem(
                    id = "tr-todo",
                    type = "todo",
                    data = UserDataJson.todoToJson(todo),
                    deletedAt = deletedAt - 2000L,
                ),
            ),
        )

        val entries = TrashLogic.entries(data, utc)

        assertEquals(listOf("tr-event", "tr-card", "tr-todo"), entries.map { it.item.id })
        assertEquals(TrashKind.EVENT, entries[0].kind)
        assertEquals("Mathe", entries[0].title)
        assertEquals("22.12.2026, 10:30", entries[0].deletedAtLabel)
        assertTrue(entries[0].canRestore)

        assertEquals(TrashKind.CARD, entries[1].kind)
        assertEquals("Moodle", entries[1].title)
        assertFalse(entries[1].canRestore)

        assertEquals(TrashKind.TODO, entries[2].kind)
        assertEquals("Blatt 1", entries[2].title)
        assertTrue(entries[2].canRestore)

        assertTrue(TrashLogic.entries(UserData(), utc).isEmpty())
    }

    @Test
    fun titleOfHandlesBlankAndUnknownData() {
        val unknown = TrashItem(
            id = "tr-x",
            type = "topic",
            data = JsonObject(mapOf("id" to JsonPrimitive("t0"))),
            deletedAt = 1L,
        )
        assertEquals("", TrashLogic.titleOf(unknown))
        val multiline = TrashItem(
            id = "tr-y",
            type = "todo",
            data = JsonObject(mapOf("title" to JsonPrimitive("Zeile 1\nZeile 2"))),
            deletedAt = 1L,
        )
        assertEquals("Zeile 1", TrashLogic.titleOf(multiline))
    }

    @Test
    fun moduleTrashEntryUsesExtraNameAndCanRestore() {
        val deletedAt = millis(2026, 12, 22, 11, 15)
        val item = TrashItem(
            id = "tr-mod",
            type = "module",
            data = JsonObject(
                mapOf(
                    "color" to JsonPrimitive("#2dd4bf"),
                    "topics" to JsonArray(emptyList()),
                    "notes" to JsonArray(emptyList()),
                ),
            ),
            extra = JsonObject(mapOf("name" to JsonPrimitive("Mathe"))),
            deletedAt = deletedAt,
        )

        val entries = TrashLogic.entries(UserData(trash = listOf(item)), utc)

        assertEquals(TrashKind.MODULE, entries.single().kind)
        assertEquals("Mathe", entries.single().title)
        assertEquals("22.12.2026, 11:15", entries.single().deletedAtLabel)
        assertTrue(entries.single().canRestore)
    }

    @Test
    fun noteTrashEntryUsesModuleNameAndCanRestore() {
        val deletedAt = millis(2026, 12, 22, 12, 0)
        val item = TrashItem(
            id = "tr-note",
            type = "note",
            data = JsonObject(mapOf("id" to JsonPrimitive("n1"), "done" to JsonPrimitive("Text"))),
            extra = JsonObject(mapOf("module" to JsonPrimitive("Mathe"))),
            deletedAt = deletedAt,
        )

        val entries = TrashLogic.entries(UserData(trash = listOf(item)), utc)

        assertEquals(TrashKind.NOTE, entries.single().kind)
        assertEquals("Mathe", entries.single().title)
        assertEquals("22.12.2026, 12:00", entries.single().deletedAtLabel)
        assertTrue(entries.single().canRestore)
    }
}
