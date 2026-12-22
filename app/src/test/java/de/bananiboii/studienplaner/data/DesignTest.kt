package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignTest {

    @Test
    fun lookKeysMatchWebApp() {
        assertEquals(listOf("glass", "m3", "papier", "expressiv"), AppLook.entries.map { it.storageKey })
        assertEquals(AppLook.GLASS, AppLook.fromKey(null))
        assertEquals(AppLook.M3, AppLook.fromKey("m3"))
        assertEquals(AppLook.PAPIER, AppLook.fromKey("papier"))
        assertEquals(AppLook.EXPRESSIV, AppLook.fromKey("expressiv"))
        assertEquals(AppLook.GLASS, AppLook.fromKey("unbekannt"))
    }

    @Test
    fun defaultColorsAndKeysMatchWebApp() {
        assertEquals("#2dd4bf", ThemeColors.DARK_DEFAULTS.accent)
        assertEquals("#0b0d10", ThemeColors.DARK_DEFAULTS.bg)
        assertEquals("#14171c", ThemeColors.DARK_DEFAULTS.card)
        assertEquals("#f43f5e", ThemeColors.DARK_DEFAULTS.now)
        assertEquals("#0f766e", ThemeColors.LIGHT_DEFAULTS.accent)
        assertEquals("#f6f7f9", ThemeColors.LIGHT_DEFAULTS.bg)
        assertEquals("#e11d48", ThemeColors.LIGHT_DEFAULTS.now)
        assertEquals(listOf("accent", "bg", "card", "text", "muted", "now", "line"), ThemeColors.COLOR_KEYS)
        assertEquals(listOf("accent", "bg", "card", "text", "now"), ThemeColors.EDITABLE_KEYS)
    }

    @Test
    fun mergedWithDefaultsFillsMissingKeys() {
        val merged = ThemeColors(accent = "#123456").mergedWithDefaults(true)
        assertEquals("#123456", merged.accent)
        assertEquals(ThemeColors.DARK_DEFAULTS.bg, merged.bg)
        assertEquals(ThemeColors.DARK_DEFAULTS.now, merged.now)
        assertEquals(ThemeColors.LIGHT_DEFAULTS.card, ThemeColors().mergedWithDefaults(false).card)
        assertTrue(ThemeColors().isEmpty())
        assertFalse(merged.isEmpty())
    }

    @Test
    fun colorsRoundTripThroughJsonAndStorage() {
        val colors = DesignColors(
            dark = ThemeColors(accent = "#aabbcc", now = "#112233"),
            light = ThemeColors(bg = "#ffffff"),
        )
        assertEquals(colors, DesignColors.fromJson(colors.toJson()))
        assertEquals(colors, DesignColors.fromStorage(colors.toStorageJson()))
        assertEquals(DesignColors(), DesignColors.fromStorage("kaputt"))
        assertEquals(DesignColors(), DesignColors.fromStorage(null))
        val darkJson = colors.toJson()["dark"] as JsonObject
        assertEquals("#aabbcc", (darkJson["accent"] as JsonPrimitive).contentOrNull)
    }

    @Test
    fun withChangesOneKeyAndModeOnly() {
        val base = DesignColors()
        val dark = base.withMode(true, base.dark.with("accent", "#123456")).withMode(true, base.dark.with("accent", "#123456").with("bg", null))
        assertEquals("#123456", dark.dark.accent)
        assertNull(dark.dark.bg)
        assertTrue(dark.light.isEmpty())
    }

    @Test
    fun builtinPresetsMatchWebApp() {
        assertEquals(15, DesignPresets.BUILTIN.size)
        assertEquals(
            listOf("Standard Türkis", "Ozean", "Waldgrün", "Sonnenuntergang", "Nacht Lila"),
            DesignPresets.BUILTIN.take(5).map { it.name },
        )
        assertEquals("Frühlingswiese", DesignPresets.BUILTIN.last().name)
        val standard = DesignPresets.BUILTIN.first()
        assertTrue(standard.colors.dark.isEmpty() && standard.colors.light.isEmpty())
        assertTrue(standard.isActive(DesignColors()))
        val ocean = DesignPresets.BUILTIN[1]
        assertEquals("#38bdf8", ocean.colors.dark.accent)
        assertEquals("#eef6fb", ocean.colors.light.bg)
        assertFalse(ocean.isActive(DesignColors()))
        assertTrue(ocean.isActive(ocean.colors))
        assertFalse(ocean.isActive(DesignColors(dark = ocean.colors.dark)))
    }

    @Test
    fun parseHexColorReadsRgbAndRrggbb() {
        assertEquals(0xFF2DD4BF, parseHexColor("#2dd4bf"))
        assertEquals(0xFF2DD4BF, parseHexColor("2DD4BF"))
        assertEquals(0xFFFFFFFF, parseHexColor("#fff"))
        assertNull(parseHexColor("rot"))
        assertNull(parseHexColor(null))
    }
}
