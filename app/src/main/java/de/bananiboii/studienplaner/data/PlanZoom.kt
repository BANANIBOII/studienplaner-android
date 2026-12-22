package de.bananiboii.studienplaner.data

import android.content.Context
import kotlin.math.roundToInt

/**
 * Zoom des Stundenplan-Rasters wie `zoomY` der Web-App: 1.0 bis 2.0, auf 0.01 gerundet.
 * Maßgeblich ist der Gerätestand `geraetStand.zoomY` im Dokument (wie in der Web-App);
 * lokal wird derselbe Wert unter demselben Feldnamen als Zwischenspeicher gemerkt.
 */
object PlanZoom {
    const val MIN = 1f
    const val MAX = 2f
    const val DEFAULT = 1f

    /** Rundet auf 0.01 und hält den Zoom zwischen 1.0 und 2.0 (wie `clampZoom` der Web-App). */
    fun normalize(value: Float): Float {
        if (!value.isFinite()) return DEFAULT
        val clamped = value.coerceIn(MIN, MAX)
        return (clamped * 100f).roundToInt() / 100f
    }

    /** Liest einen Rohwert aus dem Gerätestand; `null`, wenn er fehlt oder ungültig ist. */
    fun fromRaw(raw: Double?): Float? {
        if (raw == null || !raw.isFinite()) return null
        return normalize(raw.toFloat())
    }
}

/** Speichert den Zoom-Stand wie die Web-App im Gerätefeld `zoomY` (Schlüssel `studienplaner-device-v1`). */
class PlanZoomPreferenceStore(context: Context) {
    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val legacy =
        context.applicationContext.getSharedPreferences(LEGACY_PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun load(): Float {
        val value = if (preferences.contains(KEY_ZOOM_Y)) {
            preferences.getFloat(KEY_ZOOM_Y, PlanZoom.DEFAULT)
        } else {
            legacy.getFloat(LEGACY_KEY_ZOOM_Y, PlanZoom.DEFAULT)
        }
        if (!value.isFinite()) return PlanZoom.DEFAULT
        return PlanZoom.normalize(value)
    }

    fun save(zoom: Float) {
        preferences.edit().putFloat(KEY_ZOOM_Y, PlanZoom.normalize(zoom)).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "studienplaner-device-v1"
        const val KEY_ZOOM_Y = "zoomY"
        const val LEGACY_PREFERENCES_NAME = "studienplaner_plan"
        const val LEGACY_KEY_ZOOM_Y = "zoom_y"
    }
}
