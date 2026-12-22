package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsEditsTest {

    @Test
    fun nextSemesterLabelMatchesWeb() {
        assertEquals("SoSe 2027", SettingsEdits.nextSemesterLabel("WiSe 2026/27"))
        assertEquals("SoSe 2027", SettingsEdits.nextSemesterLabel("wise 2026/2027"))
        assertEquals("WiSe 2027/28", SettingsEdits.nextSemesterLabel("SoSe 2027"))
        assertEquals("", SettingsEdits.nextSemesterLabel("Sommersemester"))
        assertEquals("", SettingsEdits.nextSemesterLabel(null))
    }

    @Test
    fun breaksAddSortValidateAndRemove() {
        var doc = UserData()
        var (next, error) = SettingsEdits.addBreak(doc, "Weihnachten", "2026-12-23", "2027-01-02", "b1", 10L)
        assertNull(error)
        doc = next
        val added = SettingsEdits.addBreak(doc, "  Feiertag  ", "2026-10-03", "", "b2", 20L)
        assertNull(added.second)
        doc = added.first
        assertEquals(listOf("b2", "b1"), doc.settings.breaks?.map { it.id })
        assertEquals("2026-10-03", doc.settings.breaks?.first()?.to)
        assertEquals("Feiertag", SettingsEdits.breakOn(doc, "2026-10-03")?.name)
        assertNull(SettingsEdits.breakOn(doc, "2026-10-04"))
        assertEquals("Weihnachten", SettingsEdits.breakOn(doc, "2026-12-23")?.name)
        assertEquals("Weihnachten", SettingsEdits.breakOn(doc, "2027-01-02")?.name)
        assertNull(SettingsEdits.breakOn(doc, "2027-01-03"))

        val badOrder = SettingsEdits.addBreak(doc, "Kaputt", "2026-12-10", "2026-12-01", "b3", 30L)
        assertNotNull(badOrder.second)
        assertEquals(doc, badOrder.first)
        val missingName = SettingsEdits.addBreak(doc, "  ", "2026-12-10", "", "b4", 30L)
        assertNotNull(missingName.second)
        val badDate = SettingsEdits.addBreak(doc, "Kaputt", "2026-02-30", "", "b5", 30L)
        assertNotNull(badDate.second)

        val removed = SettingsEdits.removeBreak(doc, "b1", 40L)
        assertEquals(listOf("b2"), removed.settings.breaks?.map { it.id })
    }

    @Test
    fun kindsDefaultsAddRenameDeleteAndKeepGoneName() {
        val settings = Settings()
        assertEquals(listOf("vl", "ueb", "tut", "sonst"), SettingsEdits.kindList(settings).map { it.id })
        assertEquals("Vorlesung", SettingsEdits.kindLabel("vl", settings))

        var (doc, error) = SettingsEdits.addKind(UserData(), "Praktikum", "k1", 10L)
        assertNull(error)
        assertEquals(listOf("vl", "ueb", "tut", "sonst", "k1"), SettingsEdits.kindList(doc.settings).map { it.id })

        val duplicate = SettingsEdits.addKind(doc, "praktikum", "k2", 20L)
        assertEquals("Diese Art gibt es schon", duplicate.second)
        assertEquals(doc, duplicate.first)

        doc = SettingsEdits.renameKind(doc, "k1", "Labor", 30L)
        assertEquals("Labor", SettingsEdits.kindLabel("k1", doc.settings))
        val blank = SettingsEdits.renameKind(doc, "k1", "   ", 40L)
        assertEquals(doc, blank)

        val deleted = SettingsEdits.deleteKind(doc, "ueb", 50L)
        assertNull(deleted.second)
        doc = deleted.first
        assertFalse(SettingsEdits.kindList(doc.settings).any { it.id == "ueb" })
        assertEquals("Übung", doc.settings.kindGone?.get("ueb"))
        assertEquals("Übung", SettingsEdits.kindLabel("ueb", doc.settings))

        var last = UserData(settings = Settings(kinds = listOf(Kind(id = "only", label = "Einzig"))))
        val lastDelete = SettingsEdits.deleteKind(last, "only", 60L)
        assertEquals("Mindestens eine Art muss bleiben", lastDelete.second)
        assertEquals(last, lastDelete.first)
    }

    @Test
    fun semesterStandAndSwitchMatchWeb() {
        val doc = UserData(
            events = listOf(
                Event(id = "e1", name = "Alt", date = "2026-10-01"),
                Event(id = "e2", name = "Neu", date = "2027-04-01"),
                Event(id = "e3", name = "Andere", date = "2026-10-20"),
            ),
            todos = listOf(
                Todo(id = "t1", title = "Erledigt alt", date = "2026-09-20", done = true),
                Todo(id = "t2", title = "Erledigt neu", date = "2027-01-10", done = true),
                Todo(id = "t3", title = "Offen alt", date = "2026-09-25", done = false),
                Todo(id = "t4", title = "Spät", module = "Spät", date = "2027-02-01", done = false),
                Todo(id = "t5", title = "Offen alt 2", module = "Offen", date = "2026-10-14", done = false),
            ),
            modules = mapOf(
                "Alt" to Module(),
                "Neu" to Module(),
                "Offen" to Module(),
                "Spät" to Module(),
                "Archiviert" to Module(archived = true),
            ),
            trash = listOf(TrashItem(id = "tr1", data = JsonPrimitive("x"))),
            settings = Settings(semester = "WiSe 2026/27"),
        )
        val stand = SettingsEdits.semesterStand(doc, "2026-10-15")
        assertEquals("2026-10-15", stand.stichtag)
        assertEquals(1, stand.termine)
        assertEquals(1, stand.erledigt)
        assertEquals(2, stand.offen)
        assertEquals(listOf("Alt", "Offen"), stand.module)
        assertEquals(1, stand.papierkorb)

        val options = SemesterSwitchOptions(
            ab = "2026-10-15",
            semester = "SoSe 2027",
            termine = true,
            erledigt = true,
            offen = false,
            archiv = true,
            papierkorb = true,
        )
        val (next, before) = SettingsEdits.applySemesterSwitch(doc, options, 99L)
        assertEquals(stand, before)
        assertEquals(listOf("e2", "e3"), next.events.map { it.id })
        assertEquals(listOf("t2", "t3", "t4", "t5"), next.todos.map { it.id })
        assertTrue(next.modules.getValue("Alt").archived == true)
        assertTrue(next.modules.getValue("Offen").archived == true)
        assertNull(next.modules.getValue("Neu").archived)
        assertNull(next.modules.getValue("Spät").archived)
        assertTrue(next.trash.isEmpty())
        assertEquals("SoSe 2027", next.settings.semester)
        assertEquals(99L, next.updatedAt)

        val onlyLabel = SettingsEdits.applySemesterSwitch(
            doc,
            SemesterSwitchOptions(
                ab = "2026-10-15",
                semester = "SoSe 2027",
                termine = false,
                erledigt = false,
                offen = false,
                archiv = false,
                papierkorb = false,
            ),
            100L,
        ).first
        assertEquals(doc.events, onlyLabel.events)
        assertEquals(doc.todos, onlyLabel.todos)
        assertEquals(doc.modules, onlyLabel.modules)
        assertEquals(doc.trash, onlyLabel.trash)
        assertEquals("SoSe 2027", onlyLabel.settings.semester)

        val renamed = SettingsEdits.setSemester(doc, "  SoSe 2027  ", 5L)
        assertEquals("SoSe 2027", renamed.settings.semester)
    }
}
