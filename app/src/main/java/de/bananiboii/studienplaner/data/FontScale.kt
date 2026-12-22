package de.bananiboii.studienplaner.data

import android.content.Context

/**
 * Schriftgröße der Web-App (`fontScale`): 80 bis 150 %, Schritt 5. Maßgeblich ist der
 * Gerätestand `geraetStand.fontScale` im Dokument; lokal liegt derselbe Wert unter
 * `studienplaner-device-v1` (Schlüssel `fontScale`) wie die übrigen Geräte-Einstellungen.
 */
object FontScale {
    const val MIN = 80
    const val MAX = 150
    const val STEP = 5
    const val DEFAULT = 100

    fun normalize(value: Int): Int {
        val clamped = value.coerceIn(MIN, MAX)
        val steps = ((clamped - MIN) + STEP / 2) / STEP
        return (MIN + steps * STEP).coerceIn(MIN, MAX)
    }
}

class FontScalePreferenceStore(context: Context) {
    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun load(): Int = FontScale.normalize(preferences.getInt(KEY_FONT_SCALE, FontScale.DEFAULT))

    fun save(value: Int) {
        preferences.edit().putInt(KEY_FONT_SCALE, FontScale.normalize(value)).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "studienplaner-device-v1"
        const val KEY_FONT_SCALE = "fontScale"
    }
}
