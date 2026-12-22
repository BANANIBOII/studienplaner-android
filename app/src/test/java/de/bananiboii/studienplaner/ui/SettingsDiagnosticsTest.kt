package de.bananiboii.studienplaner.ui

import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Note
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.data.Topic
import de.bananiboii.studienplaner.data.TrashItem
import de.bananiboii.studienplaner.data.UserData
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsDiagnosticsTest {

    private fun utcMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US)
        cal.clear()
        cal.set(year, month - 1, day, hour, minute, second)
        return cal.timeInMillis
    }

    @Test
    fun snapshotCountsLikeWeb() {
        val doc = UserData(
            events = listOf(Event(id = "e1"), Event(id = "e2")),
            todos = listOf(Todo(id = "t1")),
            modules = mapOf(
                "A" to Module(notes = listOf(Note(id = "n1", todo = "x"), Note(id = "n2", todo = "y")), topics = listOf(Topic(id = "tp1"))),
                "B" to Module(notes = listOf(Note(id = "n3", todo = "z")), topics = listOf(Topic(id = "tp2"), Topic(id = "tp3"))),
            ),
            trash = listOf(TrashItem(id = "tr1", type = "event", data = JsonObject(emptyMap()))),
        )
        val snap = DiagnosticsLogic.snapshot(
            doc = doc,
            signedIn = true,
            lastSyncAtMillis = 1234L,
            conflicts = 2,
            online = false,
            localKb = 7,
            stands = 4,
        )
        assertEquals(2, snap.events)
        assertEquals(1, snap.todos)
        assertEquals(2, snap.modules)
        assertEquals(3, snap.notes)
        assertEquals(3, snap.topics)
        assertEquals(1, snap.trash)
        assertEquals(7, snap.localKb)
        assertEquals(4, snap.stands)
        assertTrue(snap.signedIn)
        assertEquals(2, snap.conflicts)
        assertEquals(false, snap.online)
        assertEquals(1, DiagnosticsLogic.appDataKb(UserData()))
        assertEquals(1, DiagnosticsLogic.snapshot(null, false, null, 0, true, 0, 0).appKb)
    }

    @Test
    fun parseIsoMillisHandlesSupabaseTimestamps() {
        val expected = utcMillis(2026, 12, 22, 21, 45, 30) + 123L
        assertEquals(expected, DiagnosticsLogic.parseIsoMillis("2026-12-22T21:45:30.123456+00:00"))
        assertEquals(expected, DiagnosticsLogic.parseIsoMillis("2026-12-22T21:45:30.123Z"))
        assertEquals(utcMillis(2026, 12, 22, 21, 45, 30), DiagnosticsLogic.parseIsoMillis("2026-12-22T21:45:30+00:00"))
        assertEquals(0L, DiagnosticsLogic.parseIsoMillis("1970-01-01T00:00:00Z"))
        assertNull(DiagnosticsLogic.parseIsoMillis(null))
        assertNull(DiagnosticsLogic.parseIsoMillis(""))
        assertNull(DiagnosticsLogic.parseIsoMillis("kein datum"))
    }

    @Test
    fun formatsDatesLikeWebInLocalTime() {
        val oldZone = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            val millis = utcMillis(2026, 12, 22, 21, 45, 30)
            assertEquals("22.12., 21:45", DiagnosticsLogic.formatShortAt(millis))
            assertEquals("22.12.2026, 21:45", DiagnosticsLogic.formatDeviceTime("2026-12-22T21:45:30+00:00"))
            assertEquals("22.12.2026, 21:45:30", DiagnosticsLogic.formatKeyDate("2026-12-22T21:45:30.123456+00:00"))
            assertEquals("–", DiagnosticsLogic.formatDeviceTime(null))
            assertEquals("–", DiagnosticsLogic.formatDeviceTime("kaputt"))
        } finally {
            TimeZone.setDefault(oldZone)
        }
    }
}
