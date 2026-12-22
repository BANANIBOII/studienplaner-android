package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.JsonArray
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
