package de.bananiboii.studienplaner.data

import android.content.Context

/**
 * Zoom des Stundenplan-Rasters wie `zoomY` der Web-App: 1.0 bis 2.0.
 * Wird wie bisher nur auf diesem Gerät gemerkt (SharedPreferences, nicht in der Cloud).
 */
object PlanZoom {
    const val MIN = 1f
    const val MAX = 2f
    const val DEFAULT = 1f
}

/** Speichert den Zoom-Stand des Stundenplans auf diesem Gerät (Schlüssel `zoom_y`). */
class PlanZoomPreferenceStore(context: Context) {
    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun load(): Float {
        val value = preferences.getFloat(KEY_ZOOM_Y, PlanZoom.DEFAULT)
        if (!value.isFinite()) return PlanZoom.DEFAULT
        return value.coerceIn(PlanZoom.MIN, PlanZoom.MAX)
    }

    fun save(zoom: Float) {
        preferences.edit().putFloat(KEY_ZOOM_Y, zoom.coerceIn(PlanZoom.MIN, PlanZoom.MAX)).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "studienplaner_plan"
        const val KEY_ZOOM_Y = "zoom_y"
    }
}
