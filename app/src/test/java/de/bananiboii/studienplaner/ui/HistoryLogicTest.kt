package de.bananiboii.studienplaner.ui

import de.bananiboii.studienplaner.data.DeviceStand
import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.data.UserData
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryLogicTest {

    @Test
    fun snapshotLeavesOutDeviceStateTimestampHistoryAndFuture() {
        val doc = UserData(
            todos = listOf(Todo(id = "t1", title = "Mathe")),
            updatedAt = 123L,
            extras = buildJsonObject {
                putJsonObject("geraetStand") { put("zoomY", 1.5) }
                put("history", JsonArray(emptyList()))
                put("future", JsonArray(emptyList()))
            },
        )
        val snap = HistoryLogic.snapshot(doc)
        assertFalse(snap.contains("geraetStand"))
        assertFalse(snap.contains("updatedAt"))
        assertFalse(snap.contains("history"))
        assertFalse(snap.contains("future"))
        assertTrue(snap.contains("Mathe"))
    }

    @Test
    fun restoreBringsBackSnapshotAndKeepsCurrentDeviceState() {
        val before = UserData(
            todos = listOf(Todo(id = "t1", title = "Alt")),
            extras = buildJsonObject { putJsonObject("geraetStand") { put("zoomY", 1.25) } },
        )
        val current = before.copy(
            todos = listOf(Todo(id = "t1", title = "Neu")),
            extras = buildJsonObject { putJsonObject("geraetStand") { put("zoomY", 1.75) } },
        )
        val restored = HistoryLogic.restore(HistoryLogic.snapshot(before), current)
        assertEquals("Alt", restored.todos.single().title)
        assertEquals(1.75f, DeviceStand.zoomY(restored) ?: 0f, 0.0001f)
    }

    @Test
    fun diffLabelDescribesChangesLikeWeb() {
        val base = UserData()
        val withTodo = base.copy(todos = listOf(Todo(id = "t1", title = "Mathe")))
        assertEquals(
            "Aufgabe hinzugefügt",
            HistoryLogic.diffLabel(HistoryLogic.snapshot(base), HistoryLogic.snapshot(withTodo)),
        )
        val done = withTodo.copy(todos = listOf(Todo(id = "t1", title = "Mathe", done = true)))
        assertEquals(
            "Aufgabe erledigt: Mathe",
            HistoryLogic.diffLabel(HistoryLogic.snapshot(withTodo), HistoryLogic.snapshot(done)),
        )
        val reopened = withTodo.copy(todos = listOf(Todo(id = "t1", title = "Mathe", done = false)))
        assertEquals(
            "Aufgabe wieder offen: Mathe",
            HistoryLogic.diffLabel(HistoryLogic.snapshot(done), HistoryLogic.snapshot(reopened)),
        )
        assertEquals(
            "Aufgabe gelöscht",
            HistoryLogic.diffLabel(HistoryLogic.snapshot(withTodo), HistoryLogic.snapshot(base)),
        )
        val event = base.copy(events = listOf(Event(id = "e1", name = "Vorlesung")))
        assertEquals(
            "Termin hinzugefügt",
            HistoryLogic.diffLabel(HistoryLogic.snapshot(base), HistoryLogic.snapshot(event)),
        )
        val eventChanged = base.copy(events = listOf(Event(id = "e1", name = "Vorlesung", room = "A1")))
        assertEquals(
            "Termin geändert",
            HistoryLogic.diffLabel(HistoryLogic.snapshot(event), HistoryLogic.snapshot(eventChanged)),
        )
    }
}
