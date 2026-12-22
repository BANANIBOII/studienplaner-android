package de.bananiboii.studienplaner.data

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/** Schriftart der Web-App (`settings.font`, nur auf diesem Gerät): Inter, System, Serif, Rund. */
enum class AppFont(val storageKey: String, val label: String) {
    INTER("inter", "Inter"),
    SYSTEM("system", "System"),
    SERIF("serif", "Serif"),
    ROUNDED("rounded", "Rund");

    companion object {
        fun fromKey(key: String?): AppFont = entries.firstOrNull { it.storageKey == key } ?: INTER
    }
}

/** Einstellung eines Tageszeit-Abschnitts wie `settings.daySlots[i]` der Web-App. */
data class DaySlotSetting(
    val preset: String,
    val dark: Boolean,
) {
    fun toJson(): JsonObject = JsonObject(
        linkedMapOf(
            "preset" to JsonPrimitive(preset),
            "dark" to JsonPrimitive(dark),
        ),
    )
}

/**
 * Automatisch nach Tageszeit wie `DAY_SLOTS` und `slotSetting` der Web-App.
 * Die vier Abschnitte und ihre Vorgaben entsprechen der Web-App (0–5 Uhr zählt als 24–29).
 */
object DayTimeDesign {
    data class Slot(val from: Int, val to: Int, val label: String, val presetIndex: Int, val dark: Boolean) {
        val defaultPreset: String get() = "b:$presetIndex"
    }

    val SLOTS: List<Slot> = listOf(
        Slot(6, 11, "Morgen", 9, false),
        Slot(11, 17, "Tag", 0, false),
        Slot(17, 21, "Abend", 3, true),
        Slot(21, 30, "Nacht", 13, true),
    )

    const val COUNT = 4

    fun slotIndex(hour: Int): Int {
        var h = hour
        if (h in 0..5) h += 24
        val found = SLOTS.indexOfFirst { h >= it.from && h < it.to }
        return if (found in SLOTS.indices) found else 1
    }

    fun defaultFor(index: Int): DaySlotSetting {
        val d = SLOTS[index.coerceIn(0, SLOTS.lastIndex)]
        return DaySlotSetting(d.defaultPreset, d.dark)
    }

    /** Gespeicherte Einstellung eines Abschnitts, fehlende Teile aus der Vorgabe (wie `slotSetting`). */
    fun settingFor(saved: List<DaySlotSetting?>, index: Int): DaySlotSetting {
        val d = defaultFor(index)
        val s = saved.getOrNull(index) ?: return d
        return DaySlotSetting(s.preset.takeIf { it.isNotBlank() } ?: d.preset, s.dark)
    }

    fun resolved(saved: List<DaySlotSetting?>): List<DaySlotSetting> =
        (0 until COUNT).map { settingFor(saved, it) }

    /** Aktueller Abschnitt für eine Stunde (0–23). */
    fun slotAt(hour: Int, saved: List<DaySlotSetting?>): Pair<Int, DaySlotSetting> {
        val index = slotIndex(hour)
        return index to settingFor(saved, index)
    }

    fun parse(element: JsonElement?): List<DaySlotSetting?> {
        val array = element as? JsonArray ?: return emptyList()
        return array.mapIndexed { index, item ->
            val o = item as? JsonObject ?: return@mapIndexed null
            val preset = (o["preset"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            if (preset.isEmpty()) return@mapIndexed null
            val dark = (o["dark"] as? JsonPrimitive)?.booleanOrNull
                ?: defaultFor(index).dark
            DaySlotSetting(preset, dark)
        }
    }

    /** Speichert nur gesetzte Abschnitte; leere Einträge bleiben `null` wie im Web. */
    fun toJson(list: List<DaySlotSetting?>): JsonArray =
        JsonArray(list.map { it?.toJson() ?: JsonObject(emptyMap()) })

    /** Farben einer Design-ID (`b:<Nummer>` eingebaut, `u:<id>` eigene Vorlage). */
    fun presetColors(presetId: String?, customPresets: List<Preset>?): DesignColors? {
        if (presetId.isNullOrBlank() || presetId.length < 3) return null
        val kind = presetId[0]
        val key = presetId.substring(2)
        val preset = if (kind == 'b') {
            DesignPresets.BUILTIN.getOrNull(key.toIntOrNull() ?: return null)
        } else {
            customPresets.orEmpty().firstOrNull { it.id == key }?.let { p ->
                p.colors?.let { DesignPreset(p.name.orEmpty(), DesignColors.fromJson(it)) }
            }
        }
        return preset?.colors
    }

    fun presetName(presetId: String?, customPresets: List<Preset>?): String? {
        if (presetId.isNullOrBlank() || presetId.length < 3) return null
        val key = presetId.substring(2)
        return if (presetId[0] == 'b') {
            DesignPresets.BUILTIN.getOrNull(key.toIntOrNull() ?: return null)?.name
        } else {
            customPresets.orEmpty().firstOrNull { it.id == key }?.name
        }
    }
}

/**
 * Geräteeinstellungen der Web-App, die nur lokal gelten und im localStorage unter
 * `studienplaner-device-v1` liegen (neben `fontScale`, `zoomY`, `themeMode`, `look`, `colors`).
 * Im Dokument stehen dieselben Felder unter `geraetStand`.
 */
class DeviceSettingsStore(context: Context) {
    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun loadFont(): AppFont = AppFont.fromKey(preferences.getString(KEY_FONT, null))

    fun saveFont(font: AppFont) {
        preferences.edit().putString(KEY_FONT, font.storageKey).apply()
    }

    fun loadDynDay(): Boolean = preferences.getBoolean(KEY_DYN_DAY, false)

    fun saveDynDay(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_DYN_DAY, enabled).apply()
    }

    fun loadDaySlots(): List<DaySlotSetting?> {
        val raw = preferences.getString(KEY_DAY_SLOTS, null) ?: return emptyList()
        return try {
            DayTimeDesign.parse(Json.parseToJsonElement(raw))
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveDaySlots(slots: List<DaySlotSetting?>) {
        preferences.edit().putString(KEY_DAY_SLOTS, DayTimeDesign.toJson(slots).toString()).apply()
    }

    fun loadStartTab(): String = DeviceStand.normalizeStartTab(preferences.getString(KEY_START_TAB, null))

    fun saveStartTab(value: String) {
        preferences.edit().putString(KEY_START_TAB, DeviceStand.normalizeStartTab(value)).apply()
    }

    fun loadCheckSide(): String =
        if (preferences.getString(KEY_CHECK_SIDE, null) == DeviceStand.CHECK_RIGHT) DeviceStand.CHECK_RIGHT else DeviceStand.CHECK_LEFT

    fun saveCheckSide(value: String) {
        preferences.edit().putString(KEY_CHECK_SIDE, if (value == DeviceStand.CHECK_RIGHT) DeviceStand.CHECK_RIGHT else DeviceStand.CHECK_LEFT).apply()
    }

    fun loadScrollbars(): Boolean = preferences.getBoolean(KEY_SCROLLBARS, true)

    fun saveScrollbars(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_SCROLLBARS, enabled).apply()
    }

    companion object {
        const val PREFERENCES_NAME = "studienplaner-device-v1"
        const val KEY_FONT = "font"
        const val KEY_DYN_DAY = "dynDay"
        const val KEY_DAY_SLOTS = "daySlots"
        const val KEY_START_TAB = "startTab"
        const val KEY_CHECK_SIDE = "checkSide"
        const val KEY_SCROLLBARS = "scrollbars"
    }
}
