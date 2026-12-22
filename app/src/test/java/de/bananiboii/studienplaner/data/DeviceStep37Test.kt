package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceStep37Test {

    @Test
    fun dayTimeSlotsMatchWebBoundariesAndDefaults() {
        assertEquals(0, DayTimeDesign.slotIndex(6))
        assertEquals(0, DayTimeDesign.slotIndex(10))
        assertEquals(1, DayTimeDesign.slotIndex(11))
        assertEquals(1, DayTimeDesign.slotIndex(16))
        assertEquals(2, DayTimeDesign.slotIndex(17))
        assertEquals(2, DayTimeDesign.slotIndex(20))
        assertEquals(3, DayTimeDesign.slotIndex(21))
        assertEquals(3, DayTimeDesign.slotIndex(0))
        assertEquals(3, DayTimeDesign.slotIndex(5))

        val defaults = DayTimeDesign.resolved(emptyList())
        assertEquals(listOf("b:9", "b:0", "b:3", "b:13"), defaults.map { it.preset })
        assertEquals(listOf(false, false, true, true), defaults.map { it.dark })
        assertEquals("Mint", DayTimeDesign.presetName("b:9", null))
        assertEquals("Sonnenuntergang", DayTimeDesign.presetName("b:3", null))
        assertEquals("Mitternacht", DayTimeDesign.presetName("b:13", null))
        assertEquals("#0f766e", DayTimeDesign.presetColors("b:9", null)?.light?.accent)
        assertEquals("#2dd4bf", DayTimeDesign.presetColors("b:9", null)?.dark?.accent)

        val saved = listOf<DaySlotSetting?>(
            DaySlotSetting("b:1", false),
            null,
            DaySlotSetting("u:custom", false),
            DaySlotSetting("b:13", true),
        )
        val resolved = DayTimeDesign.resolved(saved)
        assertEquals("b:1", resolved[0].preset)
        assertEquals("b:0", resolved[1].preset)
        assertEquals("u:custom", resolved[2].preset)
        assertFalse(resolved[2].dark)
        val custom = listOf(Preset(id = "custom", name = "Eigen", colors = DesignPresets.BUILTIN[2].colors.toJson()))
        assertEquals("Eigen", DayTimeDesign.presetName("u:custom", custom))
        assertEquals(DesignPresets.BUILTIN[2].colors, DayTimeDesign.presetColors("u:custom", custom))
        assertNull(DayTimeDesign.presetColors("b:99", null))
    }

    @Test
    fun daySlotsJsonKeepsEmptyEntriesAndDefaultsDarkBySlot() {
        val raw = kotlinx.serialization.json.Json.parseToJsonElement(
            """[{"preset":"b:1"},{"preset":"b:0","dark":true}]""",
        )
        val parsed = DayTimeDesign.parse(raw)
        assertEquals("b:1", parsed[0]?.preset)
        assertFalse(parsed[0]!!.dark)
        assertEquals("b:0", parsed[1]?.preset)
        assertTrue(parsed[1]!!.dark)
        assertNull(parsed.getOrNull(2))

        val encoded = DayTimeDesign.toJson(listOf(DaySlotSetting("b:1", true), null))
        assertEquals("""[{"preset":"b:1","dark":true},{}]""", encoded.toString())
    }

    @Test
    fun deviceStandReadsWebFieldsWithDefaults() {
        val doc = UserData(
            extras = buildJsonObject {
                putJsonObject("geraetStand") {
                    put("font", "serif")
                    put("startTab", "protokolle")
                    put("checkSide", "right")
                    put("dynDay", true)
                    put("navSide", "left")
                    put("scrollbars", false)
                    put(
                        "daySlots",
                        kotlinx.serialization.json.buildJsonArray {
                            add(
                                buildJsonObject {
                                    put("preset", "b:2")
                                    put("dark", true)
                                },
                            )
                        },
                    )
                }
            },
        )
        assertEquals("serif", DeviceStand.font(doc))
        assertEquals("protokolle", DeviceStand.startTab(doc))
        assertEquals("right", DeviceStand.checkSide(doc))
        assertTrue(DeviceStand.isCheckRight(doc))
        assertTrue(DeviceStand.dynDay(doc))
        assertTrue(DeviceStand.isNavLeft(doc))
        assertFalse(DeviceStand.scrollbars(doc))
        assertEquals("b:2", DeviceStand.daySlots(doc).firstOrNull()?.preset)
        assertEquals(true, DeviceStand.daySlots(doc).firstOrNull()?.dark)

        val empty = UserData()
        assertEquals("inter", DeviceStand.font(empty))
        assertEquals("dashboard", DeviceStand.startTab(empty))
        assertEquals("left", DeviceStand.checkSide(empty))
        assertFalse(DeviceStand.dynDay(empty))
        assertTrue(DeviceStand.scrollbars(empty))
        assertTrue(DeviceStand.daySlots(empty).isEmpty())
        assertFalse(DeviceStand.has(empty, DeviceStand.FIELD_FONT))
        assertEquals("dashboard", DeviceStand.normalizeStartTab("unbekannt"))
        assertEquals("einstellungen", DeviceStand.normalizeStartTab("einstellungen"))

        val updated = DeviceStand.withField(doc, DeviceStand.FIELD_FONT, JsonPrimitive("rounded"))
        assertEquals("rounded", DeviceStand.font(updated))
        assertEquals("protokolle", DeviceStand.startTab(updated))
        assertEquals(AppFont.ROUNDED, AppFont.fromKey("rounded"))
        assertEquals(AppFont.INTER, AppFont.fromKey("quatsch"))
    }
}
