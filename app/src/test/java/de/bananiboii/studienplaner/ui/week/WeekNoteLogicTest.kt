package de.bananiboii.studienplaner.ui.week

import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Note
import de.bananiboii.studienplaner.data.NoteGap
import de.bananiboii.studienplaner.data.Topic
import de.bananiboii.studienplaner.data.WeekNoteDraft
import de.bananiboii.studienplaner.data.WeekNoteDrafts
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeekNoteLogicTest {

    private val module = Module(
        topics = listOf(
            Topic(id = "t1", title = "Ableitung: Regeln", stand = "offen"),
            Topic(id = "t2", title = "Ableitung: Anwendungen", stand = "dran"),
            Topic(id = "t3", title = "Integral", stand = "dran"),
        ),
        notes = listOf(
            Note(id = "n1", date = "2026-12-08", done = "alt", created = 10L, topicId = "t1"),
            Note(
                id = "n2",
                date = "2026-12-08",
                done = "neu",
                created = 20L,
                topicId = "t2",
                unklar = "Frage A\nFrage B",
                extras = JsonObject(mapOf("unklarErledigt" to JsonPrimitive(true))),
            ),
            Note(
                id = "n3",
                date = "2026-12-08",
                done = "Liste",
                created = 15L,
                unklarList = listOf(
                    NoteGap(id = "g1", text = "Offen", done = false),
                    NoteGap(id = "g2", text = "Erledigt", done = true),
                ),
            ),
            Note(id = "n4", date = "2026-12-01", done = "anderer Tag", created = 30L),
        ),
    )

    @Test
    fun latestNotePicksNewestOnDay() {
        assertEquals("n2", WeekNoteLogic.latestNote(module, "2026-12-08")?.id)
        assertEquals("n4", WeekNoteLogic.latestNote(module, "2026-12-01")?.id)
        assertNull(WeekNoteLogic.latestNote(module, "2026-12-09"))
    }

    @Test
    fun hasNoteChecksDay() {
        assertTrue(WeekNoteLogic.hasNote(module, "2026-12-08"))
        assertFalse(WeekNoteLogic.hasNote(module, "2026-12-09"))
        assertFalse(WeekNoteLogic.hasNote(null, "2026-12-08"))
    }

    @Test
    fun noteGapsUsesNewListOrLegacyLines() {
        val list = WeekNoteLogic.noteGaps(module.notes.first { it.id == "n3" })
        assertEquals(listOf("Offen", "Erledigt"), list.map { it.text })
        assertEquals(listOf(false, true), list.map { it.done })

        val legacy = WeekNoteLogic.noteGaps(module.notes.first { it.id == "n2" })
        assertEquals(listOf("Frage A", "Frage B"), legacy.map { it.text })
        assertTrue(legacy.all { it.done })
        assertTrue(legacy.all { it.id.startsWith("n2-u") })

        val empty = WeekNoteLogic.noteGaps(module.notes.first { it.id == "n1" })
        assertTrue(empty.isEmpty())
        assertTrue(WeekNoteLogic.noteGaps(null).isEmpty())
    }

    @Test
    fun topicGroupAndSubSplitAtFirstColon() {
        assertEquals("Ableitung", WeekNoteLogic.topicGroup("Ableitung: Regeln"))
        assertEquals("Regeln", WeekNoteLogic.topicSub("Ableitung: Regeln"))
        assertEquals("Integral", WeekNoteLogic.topicGroup("Integral"))
        assertEquals("Integral", WeekNoteLogic.topicSub("Integral"))
        assertEquals("A", WeekNoteLogic.topicGroup("A : B: C"))
        assertEquals("B: C", WeekNoteLogic.topicSub("A : B: C"))
        assertEquals("", WeekNoteLogic.topicGroup("   "))
    }

    @Test
    fun topicByTitleMatchesIgnoringCaseAndWhitespace() {
        assertEquals("t1", WeekNoteLogic.topicByTitle(module, "  ableitung: REGELN ")?.id)
        assertNull(WeekNoteLogic.topicByTitle(module, "Neues Thema"))
        assertNull(WeekNoteLogic.topicByTitle(module, "   "))
    }

    @Test
    fun initialGroupUsesNoteTopic() {
        assertEquals("Ableitung", WeekNoteLogic.initialGroup(module, module.notes.first { it.id == "n1" }))
        assertEquals("Integral", WeekNoteLogic.initialGroup(module, module.notes.first { it.id == "n4" }.copy(topicId = "t3")))
        assertEquals("", WeekNoteLogic.initialGroup(module, module.notes.first { it.id == "n4" }))
        assertEquals("", WeekNoteLogic.initialGroup(module, null))
    }

    @Test
    fun historyExcludesEditingNoteNewestFirst() {
        assertEquals(
            listOf("n2", "n3", "n1"),
            WeekNoteLogic.history(module, "2026-12-08", null).map { it.id },
        )
        assertEquals(
            listOf("n3", "n1"),
            WeekNoteLogic.history(module, "2026-12-08", "n2").map { it.id },
        )
        assertTrue(WeekNoteLogic.history(module, "2026-12-09", null).isEmpty())
    }

    @Test
    fun duplicateChecksSameDayAndTopic() {
        assertTrue(WeekNoteLogic.isDuplicate(module, "2026-12-08", "t1"))
        assertTrue(WeekNoteLogic.isDuplicate(module, "2026-12-08", null))
        assertFalse(WeekNoteLogic.isDuplicate(module, "2026-12-08", "t3"))
        assertFalse(WeekNoteLogic.isDuplicate(module, "2026-12-09", "t1"))

        // Neuer Themenname im Formular: Treffer auf bestehendes Thema zählt, wirklich neues Thema nie.
        assertTrue(WeekNoteLogic.isDuplicate(module, "2026-12-08", null, "Ableitung: Regeln"))
        assertTrue(WeekNoteLogic.isDuplicate(module, "2026-12-08", null, "  ableitung: regeln "))
        assertFalse(WeekNoteLogic.isDuplicate(module, "2026-12-08", null, "Integral"))
        assertFalse(WeekNoteLogic.isDuplicate(module, "2026-12-08", null, "Neues Thema"))
    }

    @Test
    fun changedGapTextCountsAsOpenAndContentCheck() {
        val draft = NoteGapDraft(id = "g", text = "Neu", done = true, origText = "Alt")
        assertFalse(WeekNoteLogic.gapDone(draft))
        assertTrue(WeekNoteLogic.gapDone(draft.copy(text = " Alt ")))
        assertFalse(WeekNoteLogic.gapDone(draft.copy(done = false)))

        assertFalse(WeekNoteLogic.hasContent("  ", null, listOf(NoteGapDraft())))
        assertTrue(WeekNoteLogic.hasContent("", "t1", listOf(NoteGapDraft())))
        assertTrue(WeekNoteLogic.hasContent("", null, listOf(NoteGapDraft(text = "Frage"))))
        assertTrue(WeekNoteLogic.hasContent("Text", null, emptyList()))
        assertTrue(WeekNoteLogic.hasContent("", null, listOf(NoteGapDraft()), "Neues Thema"))
        assertFalse(WeekNoteLogic.hasContent("  ", null, listOf(NoteGapDraft()), "   "))
    }

    @Test
    fun draftKeyAndJsonMatchWeb() {
        assertEquals("studienplaner-draft-Mathe-2026-12-08", WeekNoteDrafts.key("Mathe", "2026-12-08"))
        val encoded = WeekNoteDrafts.encode(WeekNoteDraft(text = "Zeile 1\nZeile 2", topic = "Ableitung: Regeln"))
        assertEquals("{\"text\":\"Zeile 1\\nZeile 2\",\"topic\":\"Ableitung: Regeln\"}", encoded)
        assertEquals(
            WeekNoteDraft(text = "Zeile 1\nZeile 2", topic = "Ableitung: Regeln"),
            WeekNoteDrafts.decode(encoded),
        )
        assertEquals(WeekNoteDraft(), WeekNoteDrafts.decode("{}"))
        assertNull(WeekNoteDrafts.decode(null))
        assertNull(WeekNoteDrafts.decode(""))
        assertNull(WeekNoteDrafts.decode("kein json"))
    }
}
