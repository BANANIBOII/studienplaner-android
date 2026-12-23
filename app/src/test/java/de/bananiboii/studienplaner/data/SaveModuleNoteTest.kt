package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveModuleNoteTest {

    private fun module() = Module(
        color = "#123456",
        topics = listOf(
            Topic(id = "t1", title = "Ableitung: Regeln", stand = "offen"),
            Topic(id = "t2", title = "Integral: Flächen", stand = "dran"),
        ),
        notes = listOf(
            Note(
                id = "n1",
                date = "2026-12-01",
                done = "Alt",
                unklar = "alte Frage",
                extras = JsonObject(
                    mapOf("unklarErledigt" to JsonPrimitive(true), "keep" to JsonPrimitive("x")),
                ),
                created = 10L,
            ),
            Note(id = "n2", date = "2026-12-08", done = "Anderer Tag", created = 20L),
        ),
    )

    @Test
    fun newNoteStoresFormFieldsLikeWeb() {
        val data = UserData(modules = mapOf("Mathe" to module()))
        val now = 5000L
        val saved = UserDataEdits.saveModuleNote(
            data = data,
            moduleName = "Mathe",
            noteId = null,
            dateIso = "2026-12-08",
            text = "  Kettenregel  ",
            topicId = "t1",
            gaps = listOf(
                NoteGap(id = "", text = "  Wann Produktregel? ", done = false),
                NoteGap(id = "g2", text = "Beispiel", done = true),
                NoteGap(id = "", text = "   ", done = false),
            ),
            nowMillis = now,
            newNoteId = "note-neu",
        )

        val savedModule = saved.modules.getValue("Mathe")
        val note = savedModule.notes.first { it.id == "note-neu" }
        assertEquals("2026-12-08", note.date)
        assertEquals("Kettenregel", note.done)
        assertEquals("", note.todo)
        assertEquals("t1", note.topicId)
        assertEquals(now, note.created)
        assertEquals(listOf("Wann Produktregel?", "Beispiel"), note.unklarList?.map { it.text })
        assertEquals(listOf(false, true), note.unklarList?.map { it.done })
        assertTrue(note.unklarList!!.first().id.isNotBlank())
        assertEquals("Wann Produktregel?", note.unklar)
        assertEquals(listOf("n1", "n2", "note-neu"), savedModule.notes.map { it.id })
        // Ein offenes Thema, zu dem eine Notiz entsteht, ist wie im Web „dran“.
        assertEquals("dran", savedModule.topics.first { it.id == "t1" }.stand)
        assertEquals("dran", savedModule.topics.first { it.id == "t2" }.stand)
        // Die Eingabe bleibt unverändert.
        assertEquals(2, data.modules.getValue("Mathe").notes.size)
    }

    @Test
    fun existingNoteIsUpdatedAndClearsLegacyUnklarDone() {
        val data = UserData(modules = mapOf("Mathe" to module()))
        val saved = UserDataEdits.saveModuleNote(
            data = data,
            moduleName = "Mathe",
            noteId = "n1",
            dateIso = "2026-12-08",
            text = "Neu",
            topicId = "t2",
            gaps = listOf(NoteGap(id = "g9", text = "Offen", done = false)),
            nowMillis = 9000L,
            newNoteId = "darf-nicht-entstehen",
        )

        val savedModule = saved.modules.getValue("Mathe")
        assertEquals(listOf("n1", "n2"), savedModule.notes.map { it.id })
        val note = savedModule.notes.first { it.id == "n1" }
        assertEquals("2026-12-08", note.date)
        assertEquals("Neu", note.done)
        assertEquals("", note.todo)
        assertEquals("t2", note.topicId)
        assertEquals(10L, note.created)
        assertEquals(listOf("Offen"), note.unklarList?.map { it.text })
        assertEquals("Offen", note.unklar)
        assertFalse(note.extras.containsKey("unklarErledigt"))
        assertEquals(JsonPrimitive("x"), note.extras["keep"])
        // n2 (ohne Thema) bleibt unberührt.
        assertEquals("Anderer Tag", savedModule.notes.first { it.id == "n2" }.done)
    }

    @Test
    fun clearingTopicRemovesTopicIdAndLeavingFormUnchangedKeepsData() {
        val data = UserData(modules = mapOf("Mathe" to module()))
        val saved = UserDataEdits.saveModuleNote(
            data = data,
            moduleName = "Mathe",
            noteId = "n2",
            dateIso = "2026-12-08",
            text = "Ohne Thema",
            topicId = null,
            gaps = emptyList(),
            nowMillis = 9000L,
            newNoteId = "n3",
        )
        val note = saved.modules.getValue("Mathe").notes.first { it.id == "n2" }
        assertNull(note.topicId)
        // Wie im Web werden Unklar-Liste und Text beim Speichern immer gesetzt.
        assertEquals(emptyList<NoteGap>(), note.unklarList)
        assertEquals("", note.unklar)
    }

    @Test
    fun emptyFormOrUnknownModuleDoesNotChangeData() {
        val data = UserData(modules = mapOf("Mathe" to module()))
        val empty = UserDataEdits.saveModuleNote(
            data = data,
            moduleName = "Mathe",
            noteId = null,
            dateIso = "2026-12-08",
            text = "   ",
            topicId = null,
            gaps = listOf(NoteGap(id = "", text = " ", done = false)),
            nowMillis = 9000L,
            newNoteId = "note-neu",
        )
        assertTrue(empty === data)
        val unknown = UserDataEdits.saveModuleNote(
            data = data,
            moduleName = "Physik",
            noteId = null,
            dateIso = "2026-12-08",
            text = "Text",
            topicId = null,
            gaps = emptyList(),
            nowMillis = 9000L,
            newNoteId = "note-neu",
        )
        assertTrue(unknown === data)
        val unknownNote = UserDataEdits.saveModuleNote(
            data = data,
            moduleName = "Mathe",
            noteId = "gibt-es-nicht",
            dateIso = "2026-12-08",
            text = "Text",
            topicId = "t11",
            gaps = emptyList(),
            nowMillis = 9000L,
            newNoteId = "note-neu",
        )
        assertTrue(unknownNote === data)
    }
}
