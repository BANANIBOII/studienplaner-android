package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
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
}
