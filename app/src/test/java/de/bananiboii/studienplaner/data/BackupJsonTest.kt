package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Test

class BackupJsonTest {

    private fun doc(): UserData = UserData(
        events = listOf(
            Event(
                id = "e1",
                name = "Mathe",
                date = "2026-12-22",
                start = 480,
                end = 600,
                extras = JsonObject(mapOf("extraFeld" to JsonPrimitive("bleibt"))),
            ),
        ),
        modules = mapOf("Mathe" to Module(color = "#2dd4bf", ects = 5.0, topics = listOf(Topic(id = "t1", title = "Ableitung")))),
        todos = listOf(Todo(id = "d1", title = "Üben", date = "2026-12-23")),
        cards = listOf(Card(id = "c1", title = "Karte", url = "https://example.org")),
        trash = listOf(TrashItem(id = "tr1", type = "todo", data = JsonObject(emptyMap()), deletedAt = 5L)),
        settings = Settings(
            semester = "WiSe 2026/27",
            plan = PlanColors(todo = "#111111", abgabe = "#222222", klausur = "#333333", done = "#444444"),
            presets = listOf(Preset(id = "p1", name = "Mein Design", colors = JsonObject(emptyMap()))),
            coachGoal = 4,
            extras = JsonObject(mapOf("unbekannt" to JsonPrimitive(7))),
        ),
        updatedAt = 1000L,
    )

    private fun parse(text: String): JsonObject = Json.parseToJsonElement(text) as JsonObject

    private fun str(element: kotlinx.serialization.json.JsonElement?): String? =
        (element as? JsonPrimitive)?.contentOrNull

    @Test
    fun exportBackupUsesWebFormatAndParts() {
        val design = DeviceDesign(AppLook.EXPRESSIV, DesignColors(dark = ThemeColors(accent = "#38bdf8")))
        val out = parse(BackupJson.exportBackup(doc(), design, darkTheme = true, choice = BackupExportChoice()))
        assertEquals("studienplaner-backup", str(out["format"]))
        assertEquals(2, (out["version"] as JsonPrimitive).intOrNull)
        val plan = out["plan"] as JsonObject
        assertEquals(1, (plan["events"] as JsonArray).size)
        assertEquals(1, (plan["modules"] as JsonObject).size)
        assertEquals(1, (plan["todos"] as JsonArray).size)
        assertEquals(1, (plan["cards"] as JsonArray).size)
        val d = out["design"] as JsonObject
        assertEquals(true, (d["dark"] as JsonPrimitive).booleanOrNull)
        val colors = d["colors"] as JsonObject
        assertEquals("#38bdf8", str((colors["dark"] as JsonObject)["accent"]))
        assertEquals("Mein Design", str(((d["presets"] as JsonArray)[0] as JsonObject)["name"]))
        assertEquals("#111111", str((d["plan"] as JsonObject)["todo"]))
        val e = out["einstellungen"] as JsonObject
        assertEquals("WiSe 2026/27", str(e["semester"]))
        assertEquals(4, (e["coachGoal"] as JsonPrimitive).intOrNull)
        assertEquals(7, (e["unbekannt"] as JsonPrimitive).intOrNull)
        assertNull(e["plan"])
        assertNull(e["presets"])
    }

    @Test
    fun exportBackupWritesOnlyChosenParts() {
        val out = parse(
            BackupJson.exportBackup(
                doc(),
                DeviceDesign(),
                darkTheme = false,
                choice = BackupExportChoice(plan = true, design = false, einstellungen = false),
            ),
        )
        assertNotNull(out["plan"])
        assertNull(out["design"])
        assertNull(out["einstellungen"])
    }

    @Test
    fun readBackupRoundTripsExport() {
        val text = BackupJson.exportBackup(doc(), DeviceDesign(), darkTheme = false, choice = BackupExportChoice())
        val parts = BackupJson.readBackup(text)
        assertEquals(listOf("plan", "design", "einstellungen"), parts.available)
        assertNotNull(parts.plan)
        assertNotNull(parts.design)
        assertNotNull(parts.einstellungen)
    }

    @Test
    fun readBackupReadsFullCopyAndLegacyState() {
        val full = parse(BackupJson.exportFullCopy(doc(), "2026-12-22T10:00:00.000Z"))
        assertEquals("studienplaner", str(full["app"]))
        assertEquals("2026-12-22T10:00:00.000Z", str(full["exported"]))
        val fromCopy = BackupJson.readBackup(full)
        assertEquals(listOf("plan", "design", "einstellungen"), fromCopy.available)
        val legacy = parse("""{"events":[],"modules":{},"todos":[],"settings":{"semester":"SoSe 2027","plan":{"todo":"#101010"}}}""")
        val fromLegacy = BackupJson.readBackup(legacy)
        assertEquals(listOf("plan", "design", "einstellungen"), fromLegacy.available)
        assertEquals("SoSe 2027", str((fromLegacy.einstellungen as JsonObject)["semester"]))
        assertEquals("#101010", str(((fromLegacy.design as JsonObject)["plan"] as JsonObject)["todo"]))
    }

    @Test
    fun readBackupRejectsInvalidFiles() {
        try {
            BackupJson.readBackup("kein json")
            fail("muss fehlschlagen")
        } catch (_: IllegalArgumentException) {
        }
        try {
            BackupJson.readBackup("""{"foo":1}""")
            fail("muss fehlschlagen")
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test
    fun applyPlanReplacesDataAndKeepsSettings() {
        val original = UserData(
            events = listOf(Event(id = "alt", name = "Alt")),
            modules = mapOf("Alt" to Module(color = "#000000")),
            todos = listOf(Todo(id = "alt-todo", title = "Alt")),
            cards = listOf(Card(id = "alt-card", title = "Alt")),
            trash = listOf(TrashItem(id = "tr1", type = "todo", data = JsonObject(emptyMap()), deletedAt = 1L)),
            settings = Settings(semester = "SoSe 2027", coachGoal = 5),
        )
        val parts = BackupJson.readBackup(BackupJson.exportBackup(doc(), DeviceDesign(), false, BackupExportChoice()))
        val applied = BackupJson.applyToDoc(original, parts, setOf(BackupParts.PART_PLAN), 4242L)
        assertEquals(listOf("e1"), applied.events.map { it.id })
        assertEquals("bleibt", str(applied.events.first().extras["extraFeld"]))
        assertEquals(setOf("Mathe"), applied.modules.keys)
        assertEquals(listOf("d1"), applied.todos.map { it.id })
        assertEquals(listOf("c1"), applied.cards.map { it.id })
        assertEquals(1, applied.trash.size)
        assertEquals("SoSe 2027", applied.settings.semester)
        assertEquals(5, applied.settings.coachGoal)
        assertEquals(4242L, applied.updatedAt)
    }

    @Test
    fun applySettingsAndDesignLeavesPlanUntouched() {
        val original = UserData(
            events = listOf(Event(id = "alt", name = "Alt")),
            settings = Settings(semester = "Alt", coachGoal = 1),
        )
        val parts = BackupJson.readBackup(BackupJson.exportBackup(doc(), DeviceDesign(), false, BackupExportChoice()))
        val withSettings = BackupJson.applyToDoc(original, parts, setOf(BackupParts.PART_SETTINGS), 99L)
        assertEquals(listOf("alt"), withSettings.events.map { it.id })
        assertEquals("WiSe 2026/27", withSettings.settings.semester)
        assertEquals(4, withSettings.settings.coachGoal)
        assertEquals(7, (withSettings.settings.extras["unbekannt"] as JsonPrimitive).intOrNull)
        assertEquals(99L, withSettings.updatedAt)
        val withDesign = BackupJson.applyToDoc(original, parts, setOf(BackupParts.PART_DESIGN), 99L)
        assertEquals(listOf("alt"), withDesign.events.map { it.id })
        assertEquals("#111111", withDesign.settings.plan?.todo)
        assertEquals(listOf("p1"), withDesign.settings.presets?.map { it.id })
        assertEquals("Alt", withDesign.settings.semester)
        assertSame(original, BackupJson.applyToDoc(original, parts, emptySet(), 99L))
    }

    @Test
    fun applyDesignToDeviceReadsColorsAndDark() {
        val design = DeviceDesign(AppLook.PAPIER, DesignColors(dark = ThemeColors(accent = "#38bdf8")))
        val parts = BackupJson.readBackup(BackupJson.exportBackup(doc(), design, darkTheme = true, choice = BackupExportChoice()))
        val (device, mode) = BackupJson.applyDesignToDevice(DeviceDesign(), ThemeMode.LIGHT, parts, setOf(BackupParts.PART_DESIGN))
        assertEquals("#38bdf8", device.colors.dark.accent)
        assertEquals(AppLook.GLASS, device.look)
        assertEquals(ThemeMode.DARK, mode)
        val (sameColors, systemMode) = BackupJson.applyDesignToDevice(DeviceDesign(), ThemeMode.SYSTEM, parts, setOf(BackupParts.PART_DESIGN))
        assertEquals(ThemeMode.SYSTEM, systemMode)
        assertEquals(device.colors, sameColors.colors)
        val (untouched, untouchedMode) = BackupJson.applyDesignToDevice(DeviceDesign(), ThemeMode.LIGHT, parts, setOf(BackupParts.PART_PLAN))
        assertEquals(DeviceDesign(), untouched)
        assertEquals(ThemeMode.LIGHT, untouchedMode)
    }

    @Test
    fun designPresetsAreSavedAndDeletedInSettings() {
        val start = UserData()
        val colors = DesignColors(dark = ThemeColors(accent = "#123456")).toJson()
        val saved = UserDataEdits.saveDesignPreset(start, "  Mein Design  ", colors, 500L, newId = "preset-1")
        assertEquals(1, saved.settings.presets?.size)
        assertEquals("Mein Design", saved.settings.presets?.first()?.name)
        assertEquals("preset-1", saved.settings.presets?.first()?.id)
        val savedColors = saved.settings.presets?.first()?.colors as JsonObject
        assertEquals("#123456", str((savedColors["dark"] as JsonObject)["accent"]))
        assertEquals(500L, saved.updatedAt)
        assertSame(start, UserDataEdits.saveDesignPreset(start, "   ", colors, 500L, newId = "preset-x"))
        val deleted = UserDataEdits.deleteDesignPreset(saved, "preset-1", 600L)
        assertEquals(0, deleted.settings.presets?.size)
        assertEquals(600L, deleted.updatedAt)
        assertSame(saved, UserDataEdits.deleteDesignPreset(saved, "fehlt", 600L))
    }
}
