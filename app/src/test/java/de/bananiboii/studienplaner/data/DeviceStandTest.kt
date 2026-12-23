package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceStandTest {

    @Test
    fun zoomYIsReadFromGeraetStandLikeWeb() {
        val doc = UserData(
            extras = buildJsonObject {
                putJsonObject("geraetStand") {
                    put("zoomY", 1.456)
                    put("navSide", "left")
                    put("layouts", JsonArray(emptyList()))
                }
            },
        )
        assertEquals(1.46f, DeviceStand.zoomY(doc) ?: 0f, 0.0001f)
        assertEquals("left", DeviceStand.navSide(doc))
        assertTrue(DeviceStand.isNavLeft(doc))
    }

    @Test
    fun missingFieldsFallBackToDefaults() {
        val doc = UserData()
        assertNull(DeviceStand.zoomY(doc))
        assertEquals("", DeviceStand.navSide(doc))
        assertFalse(DeviceStand.isNavLeft(doc))
        assertTrue(DeviceStand.dashOrder(doc).isEmpty())
    }

    @Test
    fun withFieldKeepsOtherDeviceStateFields() {
        val doc = UserData(
            extras = buildJsonObject {
                putJsonObject("geraetStand") {
                    put("navSide", "left")
                    put("dashOrder", JsonArray(listOf(JsonPrimitive("tasks"), JsonPrimitive("now"))))
                }
            },
        )
        val zoomed = DeviceStand.withField(doc, DeviceStand.FIELD_ZOOM_Y, JsonPrimitive(1.3))
        assertEquals("left", DeviceStand.navSide(zoomed))
        assertEquals(listOf("tasks", "now"), DeviceStand.dashOrder(zoomed))
        assertEquals(1.3f, DeviceStand.zoomY(zoomed) ?: 0f, 0.0001f)

        val reordered = DeviceStand.withField(zoomed, DeviceStand.FIELD_DASH_ORDER, DeviceStand.dashOrderValue(listOf("events")))
        assertEquals(listOf("events"), DeviceStand.dashOrder(reordered))
        assertEquals("left", DeviceStand.navSide(reordered))
        assertEquals(1.3f, DeviceStand.zoomY(reordered) ?: 0f, 0.0001f)
    }

    @Test
    fun dashLayoutsReadFromLayoutsDashAndClampValues() {
        val doc = UserData(
            extras = buildJsonObject {
                putJsonObject("geraetStand") {
                    put("dashOrder", JsonArray(listOf(JsonPrimitive("now"), JsonPrimitive("tasks"))))
                    putJsonObject("layouts") {
                        putJsonObject("plan") {
                            put("c", 1); put("r", 1); put("w", 12); put("h", 24)
                        }
                        putJsonObject("dash") {
                            putJsonObject("now") {
                                put("c", 9); put("r", 2); put("w", 7); put("h", 4)
                            }
                            putJsonObject("card-c1") {
                                put("c", 1); put("r", 1); put("w", 99); put("h", 0)
                            }
                        }
                    }
                }
            },
        )
        val layouts = DeviceStand.dashLayouts(doc)
        assertEquals(listOf("now", "card-c1"), layouts.keys.toList())
        val now = layouts.getValue("now")
        assertEquals(6, now.c)
        assertEquals(2, now.r)
        assertEquals(7, now.w)
        assertEquals(4, now.h)
        val custom = layouts.getValue("card-c1")
        assertEquals(1, custom.c)
        assertEquals(12, custom.w)
        assertEquals(1, custom.h)
    }

    @Test
    fun withDashLayoutWritesOrderAndGridAndKeepsOtherFields() {
        val doc = UserData(
            extras = buildJsonObject {
                putJsonObject("geraetStand") {
                    put("zoomY", 1.3)
                    put("navSide", "left")
                    putJsonObject("layouts") {
                        putJsonObject("plan") {
                            put("c", 1); put("r", 1); put("w", 12); put("h", 24)
                        }
                    }
                }
            },
        )
        val updated = DeviceStand.withDashLayout(
            data = doc,
            order = listOf("tasks", "now"),
            layouts = mapOf(
                "tasks" to DashCardLayout(c = 1, r = 1, w = 7, h = 10),
                "now" to DashCardLayout(c = 8, r = 1, w = 5, h = 4),
            ),
        )
        assertEquals(listOf("tasks", "now"), DeviceStand.dashOrder(updated))
        val layouts = DeviceStand.dashLayouts(updated)
        assertEquals(7, layouts.getValue("tasks").w)
        assertEquals(8, layouts.getValue("now").c)
        assertEquals(1.3f, DeviceStand.zoomY(updated) ?: 0f, 0.0001f)
        assertEquals("left", DeviceStand.navSide(updated))
        val stand = DeviceStand.stand(updated)
        val rawOrder = stand["dashOrder"] as JsonArray
        assertTrue(rawOrder.all { it is JsonPrimitive })
        assertTrue((stand["layouts"] as JsonObject).containsKey("plan"))

        val cleared = DeviceStand.clearDashLayout(updated)
        assertTrue(DeviceStand.dashLayouts(cleared).isEmpty())
        assertTrue(DeviceStand.dashOrder(cleared).isEmpty())
        assertEquals("left", DeviceStand.navSide(cleared))
        assertTrue((DeviceStand.stand(cleared)["layouts"] as JsonObject).containsKey("plan"))
    }

    @Test
    fun toggleNavSideSwitchesBetweenBottomAndLeftOnPhone() {
        assertEquals("left", DeviceStand.toggledNavSide(""))
        assertEquals("bottom", DeviceStand.toggledNavSide("left"))
        assertEquals("left", DeviceStand.toggledNavSide("bottom"))
    }

    @Test
    fun zoomIsClampedAndRoundedToHundredths() {
        assertEquals(1f, PlanZoom.normalize(0.2f))
        assertEquals(2f, PlanZoom.normalize(5f))
        assertEquals(1.46f, PlanZoom.normalize(1.456f), 0.0001f)
        assertEquals(PlanZoom.DEFAULT, PlanZoom.normalize(Float.NaN))
    }

    @Test
    fun planOptionsDefaultLikeWeb() {
        val opts = PlanSettings.read(UserData())
        assertFalse(opts.weekend)
        assertFalse(opts.autoRange)
        assertEquals(7.0, opts.dayStart, 0.0001)
        assertEquals(20.0, opts.dayEnd, 0.0001)
        assertEquals(30, opts.planStep)
        assertFalse(opts.planLines)
        assertTrue(opts.planBounds)
        assertEquals("", opts.gridColor)
        assertEquals("", opts.nowColor)
        assertTrue(opts.marks.isEmpty())
        assertEquals(0xFF60A5FAL, opts.todoColor)
        assertEquals(0xFFF59E0BL, opts.abgabeColor)
        assertEquals(0xFFF43F5EL, opts.klausurColor)
        assertEquals(0xFF22C55EL, opts.doneColor)

        val invalidStep = UserData(
            extras = buildJsonObject {
                putJsonObject("geraetStand") { put("planStep", 7) }
            },
        )
        assertEquals(30, PlanSettings.read(invalidStep).planStep)
    }

    @Test
    fun planOptionsReadAndWriteAtSamePlacesAsWeb() {
        val doc = UserData(
            settings = Settings(
                plan = PlanColors(todo = "#111111", abgabe = "#222222", klausur = "#333333", done = "#444444"),
                planHead = "kompakt",
                planMarks = JsonArray(
                    listOf(
                        buildJsonObject {
                            put("id", "m1")
                            put("time", "12:00")
                            put("end", "13:00")
                            put("label", "Pause")
                            put("extra", "bleibt")
                        },
                    ),
                ),
                notify = buildJsonObject { put("lead", 10) },
            ),
            extras = buildJsonObject {
                putJsonObject("geraetStand") {
                    put("weekend", true)
                    put("autoRange", true)
                    put("dayStart", 8.5)
                    put("dayEnd", 21.5)
                    put("planStep", 15)
                    put("planLines", true)
                    put("planBounds", false)
                    put("zoomY", 1.4)
                    put("navSide", "left")
                    putJsonObject("planLook") {
                        put("grid", "#112233")
                        put("now", "#445566")
                    }
                }
            },
        )
        val opts = PlanSettings.read(doc)
        assertTrue(opts.weekend)
        assertTrue(opts.autoRange)
        assertEquals(8.5, opts.dayStart, 0.0001)
        assertEquals(21.5, opts.dayEnd, 0.0001)
        assertEquals(15, opts.planStep)
        assertTrue(opts.planLines)
        assertFalse(opts.planBounds)
        assertEquals("#112233", opts.gridColor)
        assertEquals("#445566", opts.nowColor)
        assertEquals(0xFF111111L, opts.todoColor)
        assertEquals(0xFF222222L, opts.abgabeColor)
        assertEquals(0xFF333333L, opts.klausurColor)
        assertEquals(0xFF444444L, opts.doneColor)
        assertEquals(1, opts.marks.size)
        assertEquals("m1", opts.marks[0].id)
        assertEquals("Pause", opts.marks[0].label)
        assertEquals("bleibt", (opts.marks[0].extras["extra"] as JsonPrimitive).contentOrNull)

        val updated = PlanSettings.withLook(doc, grid = "#abcdef")
        val look = DeviceStand.stand(updated)["planLook"] as JsonObject
        assertEquals("#abcdef", (look["grid"] as JsonPrimitive).contentOrNull)
        assertEquals("#445566", (look["now"] as JsonPrimitive).contentOrNull)
        val updatedOpts = PlanSettings.read(updated)
        assertEquals("#abcdef", updatedOpts.gridColor)
        assertEquals("#445566", updatedOpts.nowColor)
        assertEquals(15, updatedOpts.planStep)
        assertTrue(updatedOpts.weekend)
        assertEquals("left", DeviceStand.navSide(updated))
        assertEquals(1.4f, DeviceStand.zoomY(updated) ?: 0f, 0.0001f)
        assertEquals("kompakt", updated.settings.planHead)

        val onlyNow = PlanSettings.withLook(updated, now = "#000000")
        assertEquals("#abcdef", PlanSettings.read(onlyNow).gridColor)
        assertEquals("#000000", PlanSettings.read(onlyNow).nowColor)

        val reset = PlanSettings.resetLook(updated)
        assertEquals("", PlanSettings.read(reset).gridColor)
        assertEquals("", PlanSettings.read(reset).nowColor)
        assertTrue(PlanSettings.read(reset).weekend)
        assertEquals(15, PlanSettings.read(reset).planStep)
        assertEquals(0xFF111111L, PlanSettings.read(reset).todoColor)

        val withMarks = PlanSettings.withMarks(
            doc,
            listOf(
                PlanMark("m2", time = "09:00", end = "", label = "Frühstück"),
                PlanMark("m3", time = "12:30", end = "13:00", label = "Pause"),
            ),
        )
        val marksArray = withMarks.settings.planMarks as JsonArray
        assertEquals(2, marksArray.size)
        val first = marksArray[0] as JsonObject
        assertEquals("m2", (first["id"] as JsonPrimitive).contentOrNull)
        assertEquals("", (first["end"] as JsonPrimitive).contentOrNull)
        assertEquals("kompakt", withMarks.settings.planHead)
        assertEquals(10, (withMarks.settings.notify?.get("lead") as JsonPrimitive).intOrNull)
        assertTrue(PlanSettings.read(withMarks).weekend)
        assertEquals("left", DeviceStand.navSide(withMarks))
    }

    @Test
    fun calendarFoldReadsAndWritesGeraetStandCalLikeWeb() {
        assertFalse(CalendarSettings.readFold(UserData()))
        val doc = UserData(
            extras = buildJsonObject {
                putJsonObject("geraetStand") {
                    put("zoomY", 1.3)
                    putJsonObject("cal") {
                        put("style", "pill")
                        put("w", 115)
                        put("h", 140)
                        put("fold", false)
                        put("extra", "bleibt")
                    }
                }
            },
        )
        assertFalse(CalendarSettings.readFold(doc))
        val folded = CalendarSettings.withFold(doc, true)
        assertTrue(CalendarSettings.readFold(folded))
        val cal = DeviceStand.stand(folded)["cal"] as JsonObject
        assertEquals("pill", (cal["style"] as JsonPrimitive).contentOrNull)
        assertEquals(115, (cal["w"] as JsonPrimitive).intOrNull)
        assertEquals(140, (cal["h"] as JsonPrimitive).intOrNull)
        assertEquals("bleibt", (cal["extra"] as JsonPrimitive).contentOrNull)
        assertEquals(1.3f, DeviceStand.zoomY(folded) ?: 0f, 0.0001f)

        val unfolded = CalendarSettings.withFold(folded, false)
        assertFalse(CalendarSettings.readFold(unfolded))
        assertEquals("pill", (DeviceStand.stand(unfolded)["cal"] as JsonObject)["style"].toString().trim('"'))

        // Ohne vorhandenes cal-Objekt schreibt die App dieselben Standardwerte wie `calSet` im Web.
        val fresh = CalendarSettings.withFold(UserData(), true)
        val freshCal = DeviceStand.stand(fresh)["cal"] as JsonObject
        assertEquals("bar", (freshCal["style"] as JsonPrimitive).contentOrNull)
        assertEquals(100, (freshCal["w"] as JsonPrimitive).intOrNull)
        assertEquals(100, (freshCal["h"] as JsonPrimitive).intOrNull)
        assertTrue(CalendarSettings.readFold(fresh))
    }

    @Test
    fun calendarStyleWidthHeightReadWriteAndResetLikeWeb() {
        val defaults = CalendarSettings.read(UserData())
        assertEquals("bar", defaults.style)
        assertEquals(100, defaults.width)
        assertEquals(100, defaults.height)
        assertFalse(defaults.fold)

        val doc = UserData(
            extras = buildJsonObject {
                putJsonObject("geraetStand") {
                    put("zoomY", 1.3)
                    putJsonObject("cal") {
                        put("style", "pill")
                        put("w", 115)
                        put("h", 140)
                        put("fold", true)
                        put("extra", "bleibt")
                    }
                }
            },
        )
        val prefs = CalendarSettings.read(doc)
        assertEquals("pill", prefs.style)
        assertEquals(115, prefs.width)
        assertEquals(140, prefs.height)
        assertTrue(prefs.fold)

        val styled = CalendarSettings.withStyle(doc, "ring")
        assertEquals("ring", CalendarSettings.read(styled).style)
        assertEquals(115, CalendarSettings.read(styled).width)
        assertEquals(140, CalendarSettings.read(styled).height)
        assertTrue(CalendarSettings.read(styled).fold)
        assertEquals("bleibt", (DeviceStand.stand(styled)["cal"] as JsonObject)["extra"].toString().trim('"'))
        assertEquals(1.3f, DeviceStand.zoomY(styled) ?: 0f, 0.0001f)

        // Reglergrenzen wie im Web: Breite 60–120, Höhe 60–200.
        val resized = CalendarSettings.withHeight(
            CalendarSettings.withWidth(styled, 150),
            40,
        )
        assertEquals("ring", CalendarSettings.read(resized).style)
        assertEquals(120, CalendarSettings.read(resized).width)
        assertEquals(60, CalendarSettings.read(resized).height)
        assertTrue(CalendarSettings.read(resized).fold)
        assertEquals("bleibt", (DeviceStand.stand(resized)["cal"] as JsonObject)["extra"].toString().trim('"'))

        val reset = CalendarSettings.reset(resized)
        val afterReset = CalendarSettings.read(reset)
        assertEquals("bar", afterReset.style)
        assertEquals(100, afterReset.width)
        assertEquals(100, afterReset.height)
        assertFalse(afterReset.fold)
        assertEquals("bleibt", (DeviceStand.stand(reset)["cal"] as JsonObject)["extra"].toString().trim('"'))
    }
}
