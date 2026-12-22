package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsStep36DataTest {

    @Test
    fun fontScaleNormalizesToWebRangeAndStep() {
        assertEquals(100, FontScale.normalize(100))
        assertEquals(80, FontScale.normalize(0))
        assertEquals(150, FontScale.normalize(200))
        assertEquals(100, FontScale.normalize(102))
        assertEquals(105, FontScale.normalize(103))
        assertEquals(80, FontScale.DEFAULT - 20)
        assertEquals(120, FontScale.normalize(120))
    }

    @Test
    fun fontScaleLivesInGeraetStandLikeWeb() {
        val doc = UserData(
            extras = buildJsonObject {
                putJsonObject("geraetStand") {
                    put("fontScale", 125)
                    put("navSide", "left")
                    put("zoomY", 1.2)
                }
            },
        )
        assertEquals(125, DeviceStand.fontScale(doc))
        assertNull(DeviceStand.fontScale(UserData()))
        val changed = DeviceStand.withField(doc, DeviceStand.FIELD_FONT_SCALE, JsonPrimitive(140))
        assertEquals(140, DeviceStand.fontScale(changed))
        assertEquals("left", DeviceStand.navSide(changed))
        assertEquals(1.2f, DeviceStand.zoomY(changed) ?: 0f, 0.0001f)
    }

    @Test
    fun categoryColorsWriteSettingsPlanAndKeepOtherValues() {
        val initial = UserData(
            settings = Settings(
                plan = PlanColors(todo = "#111111", abgabe = "#222222", klausur = "#333333", done = "#444444"),
                planHead = "kompakt",
                extras = JsonObject(mapOf("keep" to JsonPrimitive("ja"))),
            ),
        )
        assertEquals("#111111", PlanSettings.categoryColorHex(initial, PlanSettings.CATEGORY_TODO))
        val changed = PlanSettings.withCategoryColor(initial, PlanSettings.CATEGORY_KLAUSUR, "#ABCDEF")
        assertEquals("#abcdef", changed.settings.plan!!.klausur)
        assertEquals("#111111", changed.settings.plan!!.todo)
        assertEquals("#222222", changed.settings.plan!!.abgabe)
        assertEquals("#444444", changed.settings.plan!!.done)
        assertEquals("kompakt", changed.settings.planHead)
        assertEquals("ja", (changed.settings.extras["keep"] as JsonPrimitive).content)

        val parsed = UserDataJson.parse(UserDataJson.toJson(changed).toString())
        assertEquals("#abcdef", parsed.settings.plan!!.klausur)
        assertEquals("#abcdef", PlanSettings.read(parsed).klausurColor.let { String.format("#%06x", it and 0xFFFFFF) })

        val defaults = PlanSettings.withCategoryColor(UserData(settings = Settings(plan = null)), "todo", "#123456")
        assertEquals("#f59e0b", defaults.settings.plan!!.abgabe)
        assertEquals("#123456", defaults.settings.plan!!.todo)

        assertSame(initial, PlanSettings.withCategoryColor(initial, PlanSettings.CATEGORY_TODO, "nope"))
        assertSame(initial, PlanSettings.withCategoryColor(initial, "unbekannt", "#123456"))
        assertEquals("#60a5fa", PlanSettings.categoryColorHex(UserData(settings = Settings(plan = null)), "todo"))
    }

    @Test
    fun planHeadStoresNormalOrKompaktInSettings() {
        val now = 1234L
        val initial = UserData(updatedAt = 1L)
        val compact = UserDataEdits.updatePlanHead(initial, "kompakt", now)
        assertEquals("kompakt", compact.settings.planHead)
        assertEquals(now, compact.updatedAt)
        val json = UserDataJson.toJson(compact)
        assertEquals("kompakt", ((json["settings"] as JsonObject)["planHead"] as JsonPrimitive).content)
        assertEquals("kompakt", UserDataJson.parse(json.toString()).settings.planHead)

        val normal = UserDataEdits.updatePlanHead(compact, "normal", now + 1)
        assertEquals("normal", normal.settings.planHead)
        assertEquals(now + 1, normal.updatedAt)
        assertSame(normal, UserDataEdits.updatePlanHead(normal, "normal", now + 2))
        assertEquals("normal", UserDataEdits.updatePlanHead(normal, "irgendwas", now + 3).settings.planHead)
    }

    @Test
    fun resetAllClearsDataAndSettingsButKeepsDeviceStand() {
        val stand = buildJsonObject {
            put("zoomY", 1.4)
            put("fontScale", 115)
        }
        val doc = UserData(
            events = listOf(Event(id = "e1", name = "Mathe")),
            modules = mapOf("Mathe" to Module(topics = listOf(Topic(id = "t1")), notes = listOf(Note(id = "n1")))),
            todos = listOf(Todo(id = "td1", title = "Blatt")),
            cards = listOf(Card(id = "c1", title = "Karte")),
            trash = listOf(TrashItem(id = "tr1", type = "event", data = JsonObject(emptyMap()))),
            settings = Settings(
                semester = "Alt",
                planHead = "kompakt",
                planMarks = JsonObject(emptyMap()),
                gradeGoal = GradeGoal(avg = 1.7),
                notify = JsonObject(mapOf("enabled" to JsonPrimitive(true))),
                extras = JsonObject(mapOf("extra" to JsonPrimitive("weg"))),
            ),
            updatedAt = 10L,
            extras = buildJsonObject {
                put("history", JsonObject(emptyMap()))
                put("geraetStand", stand)
            },
        )
        val reset = UserDataEdits.resetAll(doc, 999L)
        assertTrue(reset.events.isEmpty())
        assertTrue(reset.modules.isEmpty())
        assertTrue(reset.todos.isEmpty())
        assertTrue(reset.cards.isEmpty())
        assertTrue(reset.trash.isEmpty())
        assertEquals(999L, reset.updatedAt)
        assertEquals("WiSe 2026/27", reset.settings.semester)
        assertEquals(3, reset.settings.coachGoal)
        assertTrue(reset.settings.presets == emptyList<Preset>())
        assertNull(reset.settings.planHead)
        assertNull(reset.settings.gradeGoal)
        assertNull(reset.settings.notify)
        assertTrue(reset.settings.extras.isEmpty())
        assertEquals(stand, reset.extras["geraetStand"])
        assertNull(reset.extras["history"])
        assertEquals(setOf("geraetStand"), reset.extras.keys)
    }

    @Test
    fun localStandsDeduplicateKeepMaxFiveAndRespectBudget() {
        val a = LocalStand(t = 1000L, reason = "Start", data = "a")
        val listA = LocalStandsLogic.update(emptyList(), "Start", "a", 1000L, force = false)
        assertEquals(listOf(a), listA)
        // gleicher Inhalt innerhalb von 5 Minuten ohne force: kein neuer Stand
        assertSame(listA, LocalStandsLogic.update(listA, "Änderung", "a", 2000L, force = false))
        // force schreibt auf, erzeugt aber keinen neuen Zeitpunkt
        assertEquals(listA, LocalStandsLogic.update(listA, "Manuell", "a", 2000L, force = true))
        // geänderter Inhalt nach 5 Minuten ergibt einen neuen Stand
        val later = LocalStandsLogic.update(listA, "Änderung", "b", 1000L + 5 * 60_000L, force = false)
        assertEquals(2, later.size)
        assertEquals(1000L + 5 * 60_000L, later.last().t)
        // gleicher Inhalt erzeugt auch nach 5 Minuten keinen neuen Stand (wie storeStand im Web)
        assertEquals(later, LocalStandsLogic.update(later, "Änderung", "b", 99_000_000L, force = false))

        var many = emptyList<LocalStand>()
        for (i in 1..7) {
            many = LocalStandsLogic.update(many, "Änderung", "data-$i", i * 10_000_000L, force = false)
        }
        assertEquals(5, many.size)
        assertEquals(listOf("data-3", "data-4", "data-5", "data-6", "data-7"), many.map { it.data })

        val big = LocalStand(t = 1L, reason = "Alt", data = "x".repeat(500_000))
        val small = LocalStand(t = 2L, reason = "Neu", data = "y")
        val fitted = LocalStandsLogic.fit(listOf(big, small), 1)
        assertEquals(listOf(small), fitted)

        val encoded = LocalStandsLogic.encode(later)
        assertEquals(later, LocalStandsLogic.parse(encoded))
        assertTrue(LocalStandsLogic.parse("kaputt").isEmpty())
    }
}
