package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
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
    fun newTopicIsCreatedLinkedAndMarkedDran() {
        val data = UserData(modules = mapOf("Mathe" to module()))
        val saved = UserDataEdits.saveModuleNote(
            data = data,
            moduleName = "Mathe",
            noteId = null,
            dateIso = "2026-12-08",
            text = "Neues Thema notiert",
            topicId = null,
            gaps = emptyList(),
            nowMillis = 5000L,
            newNoteId = "note-neu",
            newTopicTitle = "  Stochastik  ",
            newTopicId = "topic-neu",
        )

        val savedModule = saved.modules.getValue("Mathe")
        val note = savedModule.notes.first { it.id == "note-neu" }
        assertEquals("topic-neu", note.topicId)
        assertEquals("Neues Thema notiert", note.done)
        val fresh = savedModule.topics.first { it.id == "topic-neu" }
        assertEquals("Stochastik", fresh.title)
        assertEquals("dran", fresh.stand)
        assertEquals(3, savedModule.topics.size)
        // Nicht ausgewählte Themen bleiben unverändert; die Eingabe bleibt unverändert.
        assertEquals("offen", savedModule.topics.first { it.id == "t1" }.stand)
        assertEquals(2, data.modules.getValue("Mathe").topics.size)
        // Feldnamen wie im Web: id, title, stand (ohne Zusatzfelder).
        val parsed = UserDataJson.parse(UserDataJson.toJson(saved))
        val roundTrip = parsed.modules.getValue("Mathe").topics.first { it.id == "topic-neu" }
        assertEquals(Topic(id = "topic-neu", title = "Stochastik", stand = "dran"), roundTrip)
    }

    @Test
    fun newTopicTitleMatchesExistingTopicIgnoringCase() {
        val saved = UserDataEdits.saveModuleNote(
            data = UserData(modules = mapOf("Mathe" to module())),
            moduleName = "Mathe",
            noteId = null,
            dateIso = "2026-12-08",
            text = "Regeln wiederholt",
            topicId = null,
            gaps = emptyList(),
            nowMillis = 5000L,
            newNoteId = "note-neu",
            newTopicTitle = "ableitung: regeln",
            newTopicId = "darf-nicht-entstehen",
        )

        val savedModule = saved.modules.getValue("Mathe")
        assertEquals(2, savedModule.topics.size)
        assertTrue(savedModule.topics.none { it.id == "darf-nicht-entstehen" })
        assertEquals("t1", savedModule.notes.first { it.id == "note-neu" }.topicId)
        assertEquals("dran", savedModule.topics.first { it.id == "t1" }.stand)
    }

    @Test
    fun similarNewTopicTitleRenamesTopicOfEditedNote() {
        val base = module().let { m ->
            m.copy(notes = m.notes + Note(id = "n3", date = "2026-12-02", done = "alt", topicId = "t1", created = 5L))
        }
        val saved = UserDataEdits.saveModuleNote(
            data = UserData(modules = mapOf("Mathe" to base)),
            moduleName = "Mathe",
            noteId = "n3",
            dateIso = "2026-12-02",
            text = "alt",
            topicId = null,
            gaps = emptyList(),
            nowMillis = 7000L,
            newTopicTitle = "Ableitung: Regel",
        )

        val savedModule = saved.modules.getValue("Mathe")
        assertEquals(2, savedModule.topics.size)
        assertEquals("Ableitung: Regel", savedModule.topics.first { it.id == "t1" }.title)
        assertEquals("dran", savedModule.topics.first { it.id == "t1" }.stand)
        assertEquals("t1", savedModule.notes.first { it.id == "n3" }.topicId)
    }

    @Test
    fun noteWithOnlyNewTopicIsSaved() {
        val saved = UserDataEdits.saveModuleNote(
            data = UserData(modules = mapOf("Mathe" to module())),
            moduleName = "Mathe",
            noteId = null,
            dateIso = "2026-12-08",
            text = "   ",
            topicId = null,
            gaps = emptyList(),
            nowMillis = 5000L,
            newNoteId = "note-neu",
            newTopicTitle = "Stochastik",
            newTopicId = "topic-neu",
        )

        val note = saved.modules.getValue("Mathe").notes.first { it.id == "note-neu" }
        assertEquals("", note.done)
        assertEquals("topic-neu", note.topicId)
    }

    @Test
    fun emptyFormLeavesDataUnchangedAndMissingModuleIsCreated() {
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
        // Wie `ensureModule` im Web: eine Notiz für ein fehlendes Modul legt es mit Palettenfarbe an.
        val created = UserDataEdits.saveModuleNote(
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
        val physics = created.modules.getValue("Physik")
        assertEquals("#f59e0b", physics.color)
        assertEquals("Text", physics.notes.single().done)
        assertEquals("note-neu", physics.notes.single().id)
        assertEquals(9000L, created.updatedAt)
        // Eine geänderte, fehlende Notiz wird nicht als neue angelegt.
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

    @Test
    fun deleteModuleNoteMovesToTrashAndRestoreBringsItBack() {
        val note = Note(
            id = "n1",
            date = "2026-12-01",
            done = "Alt",
            topicId = "t1",
            created = 10L,
            unklar = "Frage",
            unklarList = listOf(NoteGap(id = "g1", text = "Frage", done = false)),
        )
        val base = module().copy(
            topics = listOf(Topic(id = "t1", title = "Ableitung: Regeln", stand = "dran")),
            notes = listOf(note),
        )
        val data = UserData(modules = mapOf("Mathe" to base), updatedAt = 100L)

        val deleted = UserDataEdits.deleteModuleNote(data, "Mathe", "n1", 2000L)

        assertEquals(2000L, deleted.updatedAt)
        assertTrue(deleted.modules.getValue("Mathe").notes.isEmpty())
        val item = deleted.trash.single()
        assertEquals("note", item.type)
        assertEquals(2000L, item.deletedAt)
        assertEquals(JsonPrimitive("Mathe"), (item.extra as JsonObject)["module"])
        val trashData = item.data as JsonObject
        assertEquals("n1", trashData["id"]?.let { (it as JsonPrimitive).contentOrNull })
        assertEquals("Alt", trashData["done"]?.let { (it as JsonPrimitive).contentOrNull })
        assertEquals("t1", trashData["topicId"]?.let { (it as JsonPrimitive).contentOrNull })

        val stored = UserDataJson.parse(UserDataJson.toJson(deleted))
        val restored = UserDataEdits.restoreTrash(stored, stored.trash.single().id, 3000L)
        assertEquals(3000L, restored.updatedAt)
        assertTrue(restored.trash.isEmpty())
        assertEquals(note, restored.modules.getValue("Mathe").notes.single())

        // Fehlt das Modul, wird es beim Wiederherstellen wie `ensureModule` neu angelegt.
        val withoutModule = UserData(trash = deleted.trash, updatedAt = 100L)
        val recreated = UserDataEdits.restoreTrash(withoutModule, deleted.trash.single().id, 4000L)
        assertEquals(note, recreated.modules.getValue("Mathe").notes.single())
        assertEquals("#2dd4bf", recreated.modules.getValue("Mathe").color)
        assertTrue(recreated.trash.isEmpty())

        // Zweites Löschen einer fehlenden Notiz ändert nichts.
        assertSame(deleted, UserDataEdits.deleteModuleNote(deleted, "Mathe", "n1", 5000L))
    }
}
