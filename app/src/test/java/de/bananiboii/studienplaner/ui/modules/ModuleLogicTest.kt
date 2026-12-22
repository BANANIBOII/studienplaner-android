package de.bananiboii.studienplaner.ui.modules

import de.bananiboii.studienplaner.data.Link
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Note
import de.bananiboii.studienplaner.data.NoteGap
import de.bananiboii.studienplaner.data.Topic
import de.bananiboii.studienplaner.data.TopicGap
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModuleLogicTest {

    private fun localMillis(year: Int, month: Int, day: Int): Long {
        val cal = Calendar.getInstance(TimeZone.getDefault(), Locale.GERMANY)
        cal.clear()
        cal.set(year, month - 1, day, 12, 0, 0)
        return cal.timeInMillis
    }

    @Test
    fun moduleListSortsActiveAndPutsArchivedAtEndOnlyWhenShown() {
        val modules = mapOf(
            "Physik" to Module(grade = 2.3, ects = 8.0, topics = listOf(Topic(id = "p1"), Topic(id = "p2"), Topic(id = "p3"))),
            "mathe" to Module(color = "#2dd4bf", grade = null, ects = 5.0, topics = listOf(Topic(id = "m1"))),
            "Alt" to Module(color = "#f59e0b", archived = true, ects = 4.0),
        )

        val active = ModuleLogic.moduleList(modules, showArchived = false)
        assertEquals(listOf("mathe", "Physik"), active.map { it.name })
        val mathe = active[0]
        assertEquals(0xFF2DD4BFL, mathe.colorArgb)
        assertNull(mathe.gradeLabel)
        assertEquals("5", mathe.ectsLabel)
        assertEquals(1, mathe.topicCount)
        assertFalse(mathe.archived)
        assertEquals("2,3", active[1].gradeLabel)
        assertEquals("8", active[1].ectsLabel)
        assertEquals(3, active[1].topicCount)
        assertEquals(0xFF64748BL, active[1].colorArgb)

        val all = ModuleLogic.moduleList(modules, showArchived = true)
        assertEquals(listOf("mathe", "Physik", "Alt"), all.map { it.name })
        val archived = all.last()
        assertTrue(archived.archived)
        assertEquals("4", archived.ectsLabel)
        assertEquals(0, archived.topicCount)
        assertEquals(1, ModuleLogic.archivedCount(modules))
    }

    @Test
    fun gradeAndEctsFormattingUsesGermanDecimalComma() {
        assertEquals("1,3", ModuleLogic.formatGrade(1.3))
        assertEquals("2,0", ModuleLogic.formatGrade(2.0))
        assertEquals("1,25", ModuleLogic.formatGrade(1.25))
        assertNull(ModuleLogic.formatGrade(null))
        assertNull(ModuleLogic.formatGrade(0.0))

        assertEquals("5", ModuleLogic.formatEcts(5.0))
        assertEquals("7,5", ModuleLogic.formatEcts(7.5))
        assertNull(ModuleLogic.formatEcts(null))
    }

    @Test
    fun detailMapsTopicsNotesGapsAndLinks() {
        val module = Module(
            color = "#2dd4bf",
            grade = 1.7,
            ects = 6.0,
            topics = listOf(
                Topic(
                    id = "t1",
                    title = "Ableitungen",
                    stand = "gut",
                    sicher = "3",
                    prio = "hoch",
                    luecken = listOf(
                        TopicGap(id = "g1", text = "Kettenregel", done = false),
                        TopicGap(id = "g2", text = "Produktregel", done = true),
                    ),
                ),
                Topic(id = "t2", title = "Integrale"),
            ),
            notes = listOf(
                Note(
                    id = "n1",
                    date = "2026-12-01",
                    done = "Grundlagen",
                    todo = "Übungsblatt 3",
                    unklar = "Grenzwert?",
                    unklarList = listOf(NoteGap(id = "ng1", text = "Stetigkeit")),
                    topicId = "t1",
                ),
                Note(
                    id = "n2",
                    created = localMillis(2026, 12, 22),
                    unklarList = listOf(NoteGap(id = "ng2", text = "Intuition", done = true)),
                ),
            ),
            links = listOf(
                Link(id = "l1", title = "Skript", url = "https://example.com/skript"),
                Link(id = "l2", title = null, url = "https://example.com/2"),
                Link(id = "l3", title = null, url = null),
            ),
        )

        val detail = ModuleLogic.detail("Mathe", module)

        assertEquals("Mathe", detail.summary.name)
        assertEquals(0xFF2DD4BFL, detail.summary.colorArgb)
        assertFalse(detail.summary.archived)
        assertEquals("1,7", detail.summary.gradeLabel)
        assertEquals("6", detail.summary.ectsLabel)
        assertEquals(2, detail.summary.topicCount)
        assertEquals(2, detail.summary.noteCount)
        assertEquals(4, detail.summary.gapCount)
        assertEquals(2, detail.summary.linkCount)

        val topic = detail.topics[0]
        assertEquals("Ableitungen", topic.title)
        assertEquals(listOf("Stand: gut", "Sicherheit: 3", "Priorität: hoch"), topic.meta)
        assertEquals(2, topic.gapCount)

        val firstNote = detail.notes[0]
        assertEquals("01.12.2026", firstNote.dateLabel)
        assertEquals("Ableitungen", firstNote.topicTitle)
        assertEquals("Grundlagen", firstNote.done)
        assertEquals("Übungsblatt 3", firstNote.todo)
        assertEquals("Grenzwert?", firstNote.unklar)
        assertEquals(1, firstNote.gapCount)

        val secondNote = detail.notes[1]
        assertEquals("22.12.2026", secondNote.dateLabel)
        assertNull(secondNote.topicTitle)
        assertEquals(1, secondNote.gapCount)

        assertEquals(
            listOf("topic:t1:g1", "topic:t1:g2", "note:n1:ng1", "note:n2:ng2"),
            detail.gaps.map { it.id },
        )
        val firstGap = detail.gaps[0]
        assertEquals("Kettenregel", firstGap.text)
        assertFalse(firstGap.done)
        assertEquals(GapSource.TOPIC, firstGap.sourceType)
        assertEquals("Ableitungen", firstGap.sourceTitle)
        assertTrue(detail.gaps[1].done)
        assertEquals(GapSource.NOTE, detail.gaps[2].sourceType)
        assertEquals("01.12.2026", detail.gaps[2].sourceTitle)
        assertEquals("22.12.2026", detail.gaps[3].sourceTitle)
        assertTrue(detail.gaps[3].done)

        assertEquals(listOf("l1", "l2"), detail.links.map { it.id })
        assertEquals("Skript", detail.links[0].title)
        assertEquals("https://example.com/skript", detail.links[0].url)
        assertEquals("https://example.com/2", detail.links[1].title)
        assertEquals("https://example.com/2", detail.links[1].url)
    }

    @Test
    fun emptyModuleDetailUsesFallbackColorAndEmptyLists() {
        val detail = ModuleLogic.detail("Leer", Module(archived = true))

        assertEquals(0xFF64748BL, detail.summary.colorArgb)
        assertTrue(detail.summary.archived)
        assertNull(detail.summary.gradeLabel)
        assertNull(detail.summary.ectsLabel)
        assertEquals(0, detail.summary.topicCount)
        assertTrue(detail.topics.isEmpty())
        assertTrue(detail.notes.isEmpty())
        assertTrue(detail.gaps.isEmpty())
        assertTrue(detail.links.isEmpty())
    }

    @Test
    fun isoDatesAreFormattedAndInvalidValuesRejected() {
        assertEquals("01.12.2026", ModuleLogic.formatIsoDate("2026-12-01"))
        assertNull(ModuleLogic.formatIsoDate("2026-13-01"))
        assertNull(ModuleLogic.formatIsoDate("kein Datum"))
        assertNull(ModuleLogic.formatIsoDate(null))
    }

    @Test
    fun detailIncludesModuleGapsLegacyNoteTextAndTopicDone() {
        val module = Module(
            color = "#2dd4bf",
            luecken = listOf(TopicGap(id = "mg1", text = "Modullücke", done = true)),
            topics = listOf(
                Topic(
                    id = "t1",
                    title = "Thema",
                    stand = "fertig",
                    luecken = listOf(TopicGap(id = "tg1", text = "Themenlücke", done = false)),
                ),
            ),
            notes = listOf(
                Note(id = "n1", date = "2026-12-22", done = "Text", unklar = "Altlücke", unklarList = null),
            ),
        )

        val detail = ModuleLogic.detail("Mathe", module)

        assertTrue(detail.topics.single().done)
        assertEquals(listOf("module:mg1", "topic:t1:tg1", "note-text:n1"), detail.gaps.map { it.id })
        assertEquals(GapSource.MODULE, detail.gaps[0].sourceType)
        assertTrue(detail.gaps[0].done)
        assertEquals("Modullücke", detail.gaps[0].text)
        assertEquals(GapSource.TOPIC, detail.gaps[1].sourceType)
        assertEquals(GapSource.NOTE, detail.gaps[2].sourceType)
        assertEquals("Altlücke", detail.gaps[2].text)
        assertEquals(3, detail.summary.gapCount)
        assertEquals(1, detail.notes.single().gapCount)
        assertEquals("Altlücke", detail.notes.single().unklar)
    }

    @Test
    fun overviewUsesOnlyExistingGradesAndWeightsByEcts() {
        val modules = mapOf(
            "Mathe" to Module(grade = 1.7, ects = 5.0),
            "Physik" to Module(grade = 2.7, ects = 10.0),
            "Alt" to Module(grade = 3.0, ects = 0.0),
            "Offen" to Module(grade = null, ects = 4.0),
            "Ungueltig" to Module(grade = 0.0, ects = 5.0),
            "Archiviert" to Module(grade = 2.0, ects = 5.0, archived = true),
        )

        val overview = ModuleLogic.overview(modules)!!

        assertEquals(4, overview.gradedCount)
        assertEquals("2,3", overview.averageLabel)
        assertEquals("20", overview.achievedEctsLabel)
        assertNull(ModuleLogic.overview(mapOf("Offen" to Module(grade = null, ects = 5.0))))
        assertTrue(ModuleLogic.overview(emptyMap()) == null)
    }

    @Test
    fun overviewFallsBackToSimpleMeanWithoutEcts() {
        val modules = mapOf(
            "A" to Module(grade = 2.0, ects = null),
            "B" to Module(grade = 3.0, ects = null),
        )

        val overview = ModuleLogic.overview(modules)!!

        assertEquals(2, overview.gradedCount)
        assertEquals("2,5", overview.averageLabel)
        assertEquals("0", overview.achievedEctsLabel)
    }
}
