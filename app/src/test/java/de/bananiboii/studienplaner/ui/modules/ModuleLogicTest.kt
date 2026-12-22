package de.bananiboii.studienplaner.ui.modules

import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.GradeGoal
import de.bananiboii.studienplaner.data.Kind
import de.bananiboii.studienplaner.data.Link
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Note
import de.bananiboii.studienplaner.data.NoteGap
import de.bananiboii.studienplaner.data.Settings
import de.bananiboii.studienplaner.data.Topic
import de.bananiboii.studienplaner.data.TopicGap
import de.bananiboii.studienplaner.data.UserData
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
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
        assertEquals(1, topic.noteCount)
        assertEquals(0, detail.topics[1].noteCount)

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

    @Test
    fun kindAndDozentHelpersMirrorTheWebApp() {
        val settings = Settings(
            kinds = listOf(Kind(id = "vl", label = "Vorlesung"), Kind(id = "sem", label = "Seminar")),
            kindGone = mapOf("alt" to "Altes Fach"),
        )
        assertEquals(listOf("vl", "sem"), ModuleLogic.kindList(settings).map { it.id })
        assertEquals("Seminar", ModuleLogic.kindLabel("sem", settings))
        assertEquals("Altes Fach", ModuleLogic.kindLabel("alt", settings))
        assertEquals("Tutorium", ModuleLogic.kindLabel("tut", settings))
        assertEquals("xyz", ModuleLogic.kindLabel("xyz", settings))
        assertEquals(listOf("vl", "ueb", "tut", "sonst"), ModuleLogic.kindList(Settings()).map { it.id })

        val descInfo = ModuleLogic.parseEventDesc("Art: Übung\nDozent: Dr. Muster\nRaum: A1")
        assertEquals("Übung", descInfo["art"])
        assertEquals("Dr. Muster", descInfo["dozent"])
        assertEquals("Dr. Muster", ModuleLogic.dozentOf(Event(id = "e1", desc = "Art: Übung\nDozent: Dr. Muster")))
        assertEquals("Frau Prof", ModuleLogic.dozentOf(Event(id = "e2", dozent = " Frau Prof ", desc = "Dozent: Dr. Muster")))
        assertEquals("", ModuleLogic.dozentOf(Event(id = "e3", desc = "nur Text")))

        val events = listOf(
            Event(id = "e1", name = "Mathe I", desc = "Art: Vorlesung\nDozent: Dr. Muster", short = "MA1"),
            Event(id = "e2", name = "Mathe I", dozent = "Dr. Muster", short = "MA1"),
            Event(id = "e3", name = "Mathe I", desc = "Dozent: Frau Prof"),
            Event(id = "e4", name = "Mathe Übung", desc = "Art: Übung"),
            Event(id = "e5", name = "Tutorium Mathe"),
        )
        assertEquals(listOf("Dr. Muster", "Frau Prof"), ModuleLogic.moduleDozenten("Mathe I", events))
        assertEquals(listOf("MA1"), ModuleLogic.moduleShortCodes("Mathe I", events))
        assertEquals("vl", ModuleLogic.moduleKindOf("Mathe I", Module(), events))
        assertEquals("ueb", ModuleLogic.moduleKindOf("Mathe Übung", Module(), events))
        assertEquals("tut", ModuleLogic.moduleKindOf("Tutorium Mathe", Module(), events))
        assertEquals("sem", ModuleLogic.moduleKindOf("Mathe I", Module(kind = "sem"), events))
    }

    @Test
    fun browseFiltersByKindStatusArchiveAndSearchesFields() {
        val modules = mapOf(
            "Mathe I" to Module(
                kind = "vl",
                ects = 5.0,
                grade = 2.0,
                topics = listOf(Topic(id = "t1", title = "Vektorräume")),
                notes = listOf(
                    Note(id = "n1", date = "2026-12-01", done = "Ableitung geübt", todo = "Stochastik wiederholen"),
                    Note(id = "n2", date = "2026-12-20", done = "Ableitung Grenzwerte", todo = ""),
                ),
            ),
            "Mathe Übung" to Module(
                ects = 3.0,
                grade = null,
                notes = listOf(Note(id = "n3", date = "2026-12-10", done = "Übungsblatt Ableitung", todo = "")),
            ),
            "Alt" to Module(kind = "vl", ects = 4.0, grade = 1.0, archived = true),
        )
        val events = listOf(
            Event(id = "e1", name = "Mathe I", dozent = "Dr. Muster", short = "MA1"),
            Event(id = "e2", name = "Mathe Übung", desc = "Art: Übung\nDozent: Frau Prof"),
        )
        val settings = Settings()

        assertEquals(
            listOf("vl", "ueb", "tut", "sonst"),
            ModuleLogic.filterKinds(modules, events, settings).map { it.id },
        )

        val all = ModuleLogic.browse(modules, events, settings, "", null, ModuleStatusFilter.ALL, showArchived = true)
        assertEquals(listOf("Alt", "Mathe I", "Mathe Übung"), all.modules.map { it.name })
        assertFalse(all.searching)

        val noArchive = ModuleLogic.browse(modules, events, settings, "", null, ModuleStatusFilter.ALL, showArchived = false)
        assertEquals(listOf("Mathe I", "Mathe Übung"), noArchive.modules.map { it.name })

        val open = ModuleLogic.browse(modules, events, settings, "", null, ModuleStatusFilter.OPEN, showArchived = true)
        assertEquals(listOf("Mathe Übung"), open.modules.map { it.name })
        val graded = ModuleLogic.browse(modules, events, settings, "", null, ModuleStatusFilter.GRADED, showArchived = false)
        assertEquals(listOf("Mathe I"), graded.modules.map { it.name })

        val lecture = ModuleLogic.browse(modules, events, settings, "", "vl", ModuleStatusFilter.ALL, showArchived = false)
        assertEquals(listOf("Mathe I"), lecture.modules.map { it.name })
        val exercise = ModuleLogic.browse(modules, events, settings, "", "ueb", ModuleStatusFilter.ALL, showArchived = false)
        assertEquals(listOf("Mathe Übung"), exercise.modules.map { it.name })

        val byDozent = ModuleLogic.browse(modules, events, settings, "muster", null, ModuleStatusFilter.ALL, showArchived = false)
        assertTrue(byDozent.searching)
        assertEquals(listOf("Mathe I"), byDozent.modules.map { it.name })
        assertTrue(byDozent.notes.isEmpty())
        val byShort = ModuleLogic.browse(modules, events, settings, "ma1", null, ModuleStatusFilter.ALL, showArchived = false)
        assertEquals(listOf("Mathe I"), byShort.modules.map { it.name })
        val byTopic = ModuleLogic.browse(modules, events, settings, "vektor", null, ModuleStatusFilter.ALL, showArchived = false)
        assertEquals(listOf("Mathe I"), byTopic.modules.map { it.name })

        val byNote = ModuleLogic.browse(modules, events, settings, "ableitung", null, ModuleStatusFilter.ALL, showArchived = false)
        assertTrue(byNote.modules.isEmpty())
        assertEquals(listOf("n2", "n3", "n1"), byNote.notes.map { it.noteId })
        assertEquals("20.12.2026", byNote.notes.first().dateLabel)
        assertEquals("Mathe I", byNote.notes.first().moduleName)
        assertEquals("Stochastik wiederholen", byNote.notes.last().todo)

        val byNoteInExercise = ModuleLogic.browse(modules, events, settings, "ableitung", "ueb", ModuleStatusFilter.ALL, showArchived = false)
        assertEquals(listOf("n3"), byNoteInExercise.notes.map { it.noteId })

        val noHit = ModuleLogic.browse(modules, events, settings, "zzz", null, ModuleStatusFilter.ALL, showArchived = false)
        assertTrue(noHit.searching)
        assertTrue(noHit.modules.isEmpty())
        assertTrue(noHit.notes.isEmpty())
    }

    @Test
    fun gradeGoalReadsSettingsAndFallsBackToWebDeviceState() {
        val fromSettings = ModuleLogic.gradeGoal(
            UserData(settings = Settings(gradeGoal = GradeGoal(avg = 2.2, ects = 120, scenario = 2.5))),
        )
        assertEquals(2.2, fromSettings.avg, 0.0001)
        assertEquals(120, fromSettings.ects)
        assertEquals(2.5, fromSettings.scenario, 0.0001)

        val default = ModuleLogic.gradeGoal(UserData())
        assertEquals(2.5, default.avg, 0.0001)
        assertEquals(180, default.ects)
        assertEquals(2.0, default.scenario, 0.0001)

        val geraet = UserData(
            extras = JsonObject(
                mapOf(
                    "geraetStand" to JsonObject(
                        mapOf(
                            "gradeGoal" to JsonObject(
                                mapOf("avg" to JsonPrimitive(1.7), "ects" to JsonPrimitive(90)),
                            ),
                        ),
                    ),
                ),
            ),
        )
        val fallback = ModuleLogic.gradeGoal(geraet)
        assertEquals(1.7, fallback.avg, 0.0001)
        assertEquals(90, fallback.ects)
        assertEquals(2.0, fallback.scenario, 0.0001)

        val settingsWins = geraet.copy(settings = Settings(gradeGoal = GradeGoal(avg = 3.0, ects = 60, scenario = 2.0)))
        assertEquals(60, ModuleLogic.gradeGoal(settingsWins).ects)

        val invalid = ModuleLogic.normalizeGradeGoal(GradeGoal(avg = 0.5, ects = 500, scenario = 7.0))
        assertEquals(2.5, invalid.avg, 0.0001)
        assertEquals(180, invalid.ects)
        assertEquals(2.0, invalid.scenario, 0.0001)
    }

    @Test
    fun goalOverviewComputesNeedAndStatesLikeTheWebApp() {
        val modules = mapOf(
            "Mathe" to Module(grade = 1.7, ects = 5.0),
            "Physik" to Module(grade = 2.7, ects = 10.0),
            "Offen" to Module(grade = null, ects = 5.0),
            "OffenOhneEcts" to Module(grade = null, ects = null),
        )
        val overview = ModuleLogic.goalOverview(modules, GradeGoal(avg = 2.5, ects = 30, scenario = 2.0))
        assertEquals(15.0, overview.doneEcts, 0.0001)
        assertEquals(30, overview.ects)
        assertEquals(15.0, overview.missingEcts, 0.0001)
        assertEquals(2.6333, overview.need, 0.001)
        assertEquals("2,6", overview.needLabel)
        assertEquals("15", overview.missingEctsLabel)
        assertEquals("30", overview.goalEctsLabel)
        assertEquals("2,5", overview.goalAvgLabel)
        assertEquals("2,4", overview.averageLabel)
        assertEquals(50, overview.pct)
        assertEquals(GoalState.NEEDED, overview.state)
        assertNull(overview.bestSchnittLabel)
        assertEquals(1, overview.openCount)
        assertEquals("5", overview.openEctsLabel)
        assertEquals(2, overview.gradedCount)

        val unreachable = ModuleLogic.goalOverview(
            mapOf("A" to Module(grade = 3.0, ects = 10.0)),
            GradeGoal(avg = 1.0, ects = 20, scenario = 2.0),
        )
        assertEquals(GoalState.UNREACHABLE, unreachable.state)
        assertEquals(-1.0, unreachable.need, 0.0001)
        assertEquals("2,0", unreachable.bestSchnittLabel)

        val safe = ModuleLogic.goalOverview(
            mapOf("A" to Module(grade = 1.0, ects = 10.0)),
            GradeGoal(avg = 3.9, ects = 20, scenario = 2.0),
        )
        assertEquals(GoalState.SAFE, safe.state)
        assertEquals("6,8", safe.needLabel)

        val reached = ModuleLogic.goalOverview(
            mapOf("A" to Module(grade = 2.0, ects = 20.0), "B" to Module(grade = null, ects = 5.0)),
            GradeGoal(avg = 2.5, ects = 20, scenario = 2.0),
        )
        assertEquals(GoalState.REACHED, reached.state)
        assertEquals(0.0, reached.missingEcts, 0.0001)
        assertEquals(100, reached.pct)

        val noGrades = ModuleLogic.goalOverview(
            mapOf("A" to Module(grade = null, ects = 5.0)),
            GradeGoal(),
        )
        assertEquals(GoalState.NO_GRADES, noGrades.state)
        assertEquals(0, noGrades.pct)
        assertNull(noGrades.averageLabel)
        assertEquals("2,5", noGrades.needLabel)
        assertEquals("180", noGrades.missingEctsLabel)
    }

    @Test
    fun goalHintTellsWhatEachModuleContributes() {
        val modules = mapOf(
            "Mathe" to Module(grade = 1.7, ects = 5.0),
            "OhneEcts" to Module(grade = 2.3, ects = 0.0),
            "Offen" to Module(grade = null, ects = 5.0),
            "OffenOhneEcts" to Module(grade = null, ects = null),
        )
        val overview = ModuleLogic.goalOverview(modules, GradeGoal(avg = 2.5, ects = 30, scenario = 2.0))
        val graded = ModuleLogic.goalHint(modules.getValue("Mathe"), overview)
        assertEquals(ModuleGoalStatus.GRADED, graded.status)
        assertEquals("1,7", graded.gradeLabel)
        assertEquals("5", graded.ectsLabel)
        val gradedNoEcts = ModuleLogic.goalHint(modules.getValue("OhneEcts"), overview)
        assertEquals(ModuleGoalStatus.GRADED_NO_ECTS, gradedNoEcts.status)
        assertEquals("2,3", gradedNoEcts.gradeLabel)
        val open = ModuleLogic.goalHint(modules.getValue("Offen"), overview)
        assertEquals(ModuleGoalStatus.OPEN_NEEDED, open.status)
        assertEquals("5", open.ectsLabel)
        assertEquals("2,7", open.needLabel)
        val openNoEcts = ModuleLogic.goalHint(modules.getValue("OffenOhneEcts"), overview)
        assertEquals(ModuleGoalStatus.OPEN_NO_ECTS, openNoEcts.status)

        val safeOverview = ModuleLogic.goalOverview(
            mapOf("A" to Module(grade = 1.0, ects = 10.0)),
            GradeGoal(avg = 3.9, ects = 20, scenario = 2.0),
        )
        assertEquals(ModuleGoalStatus.OPEN_SAFE, ModuleLogic.goalHint(Module(grade = null, ects = 5.0), safeOverview).status)
        val unreachableOverview = ModuleLogic.goalOverview(
            mapOf("A" to Module(grade = 3.0, ects = 10.0)),
            GradeGoal(avg = 1.0, ects = 20, scenario = 2.0),
        )
        assertEquals(ModuleGoalStatus.OPEN_UNREACHABLE, ModuleLogic.goalHint(Module(grade = null, ects = 5.0), unreachableOverview).status)
        val reachedOverview = ModuleLogic.goalOverview(
            mapOf("A" to Module(grade = 2.0, ects = 20.0)),
            GradeGoal(avg = 2.5, ects = 20, scenario = 2.0),
        )
        assertEquals(ModuleGoalStatus.OPEN_REACHED, ModuleLogic.goalHint(Module(grade = null, ects = 5.0), reachedOverview).status)
    }
}
