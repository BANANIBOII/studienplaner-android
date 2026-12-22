package de.bananiboii.studienplaner.data

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Darstellung wie in der Web-App: Design-Art (`look`), Farben je Modus (`colors`) und
 * Design-Vorlagen. Die Namen der Schlüssel und Werte entsprechen dem Gerätestand der Web-App
 * (`studienplaner-device-v1` im localStorage): `look` = `glass`, `m3`, `papier`, `expressiv`;
 * `colors` = `{ dark: {...}, light: {...} }` mit `accent`, `bg`, `card`, `text`, `muted`, `now`, `line`.
 */
enum class AppLook(val storageKey: String) {
    GLASS("glass"),
    M3("m3"),
    PAPIER("papier"),
    EXPRESSIV("expressiv");

    companion object {
        fun fromKey(key: String?): AppLook = entries.firstOrNull { it.storageKey == key } ?: GLASS
    }
}

/** Farben eines Modus (Schlüssel wie `THEME_DEFAULTS` der Web-App). Fehlende Werte gelten als Standard. */
data class ThemeColors(
    val accent: String? = null,
    val bg: String? = null,
    val card: String? = null,
    val text: String? = null,
    val muted: String? = null,
    val now: String? = null,
    val line: String? = null,
) {
    fun isEmpty(): Boolean =
        accent == null && bg == null && card == null && text == null && muted == null && now == null && line == null

    /** Gespeicherte Schlüssel wie in der Web-App; nicht gesetzte Schlüssel fehlen. */
    fun toMap(): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        accent?.let { out["accent"] = it }
        bg?.let { out["bg"] = it }
        card?.let { out["card"] = it }
        text?.let { out["text"] = it }
        muted?.let { out["muted"] = it }
        now?.let { out["now"] = it }
        line?.let { out["line"] = it }
        return out
    }

    fun toJson(): JsonObject = JsonObject(toMap().mapValues { JsonPrimitive(it.value) })

    /** Füllt fehlende Schlüssel aus den Standardfarben der Web-App auf. */
    fun mergedWithDefaults(dark: Boolean): ThemeColors {
        val d = if (dark) DARK_DEFAULTS else LIGHT_DEFAULTS
        return ThemeColors(
            accent = accent ?: d.accent,
            bg = bg ?: d.bg,
            card = card ?: d.card,
            text = text ?: d.text,
            muted = muted ?: d.muted,
            now = now ?: d.now,
            line = line ?: d.line,
        )
    }

    /** Setzt einen Schlüssel oder entfernt ihn (`null` = wieder Standard). */
    fun with(key: String, value: String?): ThemeColors {
        val v = value?.trim()?.takeIf { it.isNotEmpty() }
        return when (key) {
            "accent" -> copy(accent = v)
            "bg" -> copy(bg = v)
            "card" -> copy(card = v)
            "text" -> copy(text = v)
            "muted" -> copy(muted = v)
            "now" -> copy(now = v)
            "line" -> copy(line = v)
            else -> this
        }
    }

    fun value(key: String): String? = when (key) {
        "accent" -> accent
        "bg" -> bg
        "card" -> card
        "text" -> text
        "muted" -> muted
        "now" -> now
        "line" -> line
        else -> null
    }

    companion object {
        // Standardfarben der Web-App (`THEME_DEFAULTS`).
        val DARK_DEFAULTS = ThemeColors("#2dd4bf", "#0b0d10", "#14171c", "#eef1f5", "#9aa4b2", "#f43f5e", "#232830")
        val LIGHT_DEFAULTS = ThemeColors("#0f766e", "#f6f7f9", "#ffffff", "#111827", "#6b7280", "#e11d48", "#e5e7eb")

        /** Alle Schlüssel, die die Web-App speichert (Reihenfolge der Liste). */
        val COLOR_KEYS = listOf("accent", "bg", "card", "text", "muted", "now", "line")

        /** Schlüssel mit eigener Farbwahl in den Einstellungen (`THEME_LABELS` der Web-App). */
        val EDITABLE_KEYS = listOf("accent", "bg", "card", "text", "now")

        fun fromJson(element: JsonElement?): ThemeColors {
            val o = element as? JsonObject ?: return ThemeColors()
            fun str(key: String): String? = (o[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            return ThemeColors(
                accent = str("accent"),
                bg = str("bg"),
                card = str("card"),
                text = str("text"),
                muted = str("muted"),
                now = str("now"),
                line = str("line"),
            )
        }
    }
}

/** Farben für hell und dunkel (`settings.colors` der Web-App). */
data class DesignColors(
    val dark: ThemeColors = ThemeColors(),
    val light: ThemeColors = ThemeColors(),
) {
    fun forMode(isDark: Boolean): ThemeColors = if (isDark) dark else light

    fun withMode(dark: Boolean, colors: ThemeColors): DesignColors = if (dark) copy(dark = colors) else copy(light = colors)

    fun toJson(): JsonObject = JsonObject(
        linkedMapOf(
            "dark" to dark.toJson(),
            "light" to light.toJson(),
        ),
    )

    fun toStorageJson(): String = toJson().toString()

    companion object {
        fun fromJson(element: JsonElement?): DesignColors {
            val o = element as? JsonObject ?: return DesignColors()
            return DesignColors(dark = ThemeColors.fromJson(o["dark"]), light = ThemeColors.fromJson(o["light"]))
        }

        fun fromStorage(text: String?): DesignColors {
            if (text.isNullOrBlank()) return DesignColors()
            return try {
                fromJson(Json.parseToJsonElement(text))
            } catch (_: Exception) {
                DesignColors()
            }
        }
    }
}

/** Design-Vorlage: Name und Farben für hell und dunkel (eingebaute wie `BUILTIN_PRESETS` der Web-App). */
data class DesignPreset(val name: String, val colors: DesignColors) {
    fun isActive(current: DesignColors): Boolean =
        current.dark.toMap() == colors.dark.toMap() && current.light.toMap() == colors.light.toMap()
}

/** Die 15 eingebauten Designs der Web-App in derselben Reihenfolge (Nummern bleiben stabil). */
object DesignPresets {
    val BUILTIN: List<DesignPreset> = listOf(
        preset("Standard Türkis", ThemeColors(), ThemeColors()),
        preset("Ozean", ThemeColors("#38bdf8", "#07131f", "#0f2033", "#e0f2fe", "#7c9bb5", "#fb7185", "#1b3349"), ThemeColors("#0369a1", "#eef6fb", "#ffffff", "#0c2233", "#5b7487", "#e11d48", "#d6e6f0")),
        preset("Waldgrün", ThemeColors("#84cc16", "#0c1409", "#141f11", "#ecfccb", "#8a9f78", "#f97316", "#23321b"), ThemeColors("#4d7c0f", "#f4f7ee", "#ffffff", "#1c2612", "#6b7a58", "#ea580c", "#e1e8d6")),
        preset("Sonnenuntergang", ThemeColors("#fb923c", "#170c0a", "#24130f", "#fde8dc", "#b08a7c", "#facc15", "#33201b"), ThemeColors("#c2410c", "#fdf4ef", "#ffffff", "#2a140c", "#8a6558", "#eab308", "#f0dfd6")),
        preset("Nacht Lila", ThemeColors("#a78bfa", "#0d0a18", "#17132a", "#ede9fe", "#9488b8", "#f472b6", "#241e3d"), ThemeColors("#7c3aed", "#f5f3ff", "#ffffff", "#1e1538", "#6e6395", "#db2777", "#e4dff5")),
        preset("Graphit", ThemeColors("#cbd5e1", "#0b0d10", "#14171c", "#f1f5f9", "#8b95a5", "#f87171", "#1f242c"), ThemeColors("#334155", "#f4f5f7", "#ffffff", "#111827", "#6b7280", "#dc2626", "#e5e7eb")),
        preset("Kirsche", ThemeColors("#fb7185", "#150a0e", "#22121a", "#ffe4e9", "#b07d8c", "#fde047", "#321a24"), ThemeColors("#be123c", "#fff1f4", "#ffffff", "#2a0c16", "#8a5a68", "#ca8a04", "#f5d9e0")),
        preset("Salbei & Sand", ThemeColors("#a3b18a", "#11130e", "#1b1f16", "#eef0e6", "#9ca38a", "#e76f51", "#262c1e"), ThemeColors("#588157", "#f5f3ea", "#ffffff", "#2b2d21", "#6f7460", "#bc4749", "#e3e0d2")),
        preset("Blau Klassik", ThemeColors("#60a5fa", "#0b1120", "#131c33", "#e2e8f0", "#8093b3", "#f472b6", "#1e2a45"), ThemeColors("#2563eb", "#f1f5fd", "#ffffff", "#0f172a", "#64748b", "#e11d48", "#dde6f5")),
        preset("Mint", ThemeColors("#2dd4bf", "#071513", "#0e211e", "#d9fbf4", "#7aa89f", "#fbbf24", "#17302b"), ThemeColors("#0f766e", "#f0fbf8", "#ffffff", "#0b2a26", "#5a7d77", "#d97706", "#d5ebe5")),
        preset("Rosé", ThemeColors("#f9a8d4", "#140a10", "#21121b", "#fce7f3", "#b08aa0", "#fde047", "#311b28"), ThemeColors("#db2777", "#fdf2f8", "#ffffff", "#3b0a22", "#8f5a74", "#ca8a04", "#f5d4e5")),
        preset("Kaffee", ThemeColors("#d6a77a", "#120d09", "#1d1510", "#f5ebe0", "#a08a78", "#f87171", "#2e221a"), ThemeColors("#8b5a2b", "#faf6f1", "#ffffff", "#2b1d12", "#7d6a58", "#b91c1c", "#ebe1d4")),
        preset("Polarlicht", ThemeColors("#5eead4", "#060b14", "#0d1626", "#e6fbff", "#7f9bb5", "#c084fc", "#17243a"), ThemeColors("#0d9488", "#f2f8fb", "#ffffff", "#0b1f2e", "#5a7285", "#9333ea", "#dbe8f0")),
        preset("Mitternacht", ThemeColors("#fcd34d", "#05070f", "#0c1224", "#e8ecf8", "#7d88a8", "#f472b6", "#1a2238"), ThemeColors("#92400e", "#f7f5ef", "#ffffff", "#1f1a10", "#7a6f58", "#be185d", "#e8e2d3")),
        preset("Frühlingswiese", ThemeColors("#a3e635", "#0a1108", "#131d10", "#f0fde4", "#8ea27a", "#fb7185", "#1f2b18"), ThemeColors("#4d7c0f", "#f7fbef", "#ffffff", "#1a2510", "#66784f", "#e11d48", "#e0ebd0")),
    )

    private fun preset(name: String, dark: ThemeColors, light: ThemeColors) = DesignPreset(name, DesignColors(dark, light))
}

/** Darstellung auf diesem Gerät: Design-Art und Farben (gehört nicht in die Cloud, wie im Web). */
data class DeviceDesign(
    val look: AppLook = AppLook.GLASS,
    val colors: DesignColors = DesignColors(),
)

/** Parst `#rgb` oder `#rrggbb` (wie die Farbfelder der Web-App) zu ARGB; `null` bei ungültigem Wert. */
fun parseHexColor(value: String?): Long? {
    val raw = value?.trim()?.removePrefix("#") ?: return null
    val hex = when (raw.length) {
        3 -> raw.map { "$it$it" }.joinToString("")
        6 -> raw
        8 -> raw.takeLast(6)
        else -> return null
    }
    val rgb = hex.toLongOrNull(16) ?: return null
    return 0xFF000000L or rgb
}

/**
 * Gerätestand der Darstellung mit denselben Namen wie im localStorage der Web-App:
 * Datei `studienplaner-device-v1`, Schlüssel `look`, `colors` und `themeMode`.
 * Hell/Dunkel/System wird aus dem bisherigen Speicher `studienplaner_settings` übernommen.
 */
class DesignPreferenceStore(context: Context) {
    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val legacy =
        context.applicationContext.getSharedPreferences(LEGACY_PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun loadDesign(): DeviceDesign = DeviceDesign(look = loadLook(), colors = loadColors())

    fun loadLook(): AppLook = AppLook.fromKey(preferences.getString(KEY_LOOK, null))

    fun saveLook(look: AppLook) {
        preferences.edit().putString(KEY_LOOK, look.storageKey).apply()
    }

    fun loadColors(): DesignColors = DesignColors.fromStorage(preferences.getString(KEY_COLORS, null))

    fun saveColors(colors: DesignColors) {
        preferences.edit().putString(KEY_COLORS, colors.toStorageJson()).apply()
    }

    fun loadThemeMode(): ThemeMode {
        val stored = preferences.getString(KEY_THEME_MODE, null)
        if (stored != null) return ThemeMode.fromKey(stored)
        val old = legacy.getString(LEGACY_KEY_THEME_MODE, null) ?: return ThemeMode.SYSTEM
        val mode = ThemeMode.fromKey(old)
        preferences.edit().putString(KEY_THEME_MODE, mode.storageKey).apply()
        legacy.edit().remove(LEGACY_KEY_THEME_MODE).apply()
        return mode
    }

    fun saveThemeMode(mode: ThemeMode) {
        preferences.edit().putString(KEY_THEME_MODE, mode.storageKey).apply()
    }

    companion object {
        const val PREFERENCES_NAME = "studienplaner-device-v1"
        const val KEY_LOOK = "look"
        const val KEY_COLORS = "colors"
        const val KEY_THEME_MODE = "themeMode"
        private const val LEGACY_PREFERENCES_NAME = "studienplaner_settings"
        private const val LEGACY_KEY_THEME_MODE = "theme_mode"
    }
}
