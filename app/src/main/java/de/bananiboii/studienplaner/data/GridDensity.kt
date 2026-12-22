package de.bananiboii.studienplaner.data

import android.content.Context

/**
 * Höhe der Stunden im Stundenplan-Raster: kompakt, normal oder groß. Entspricht dem Zoom
 * `zoomY` der Web-App, wird aber wie dort nur auf diesem Gerät gemerkt (nicht in der Cloud).
 */
enum class GridDensity(val storageKey: String, val hourHeightDp: Int) {
    COMPACT("compact", 48),
    NORMAL("normal", 60),
    LARGE("large", 84);

    companion object {
        fun fromKey(key: String?): GridDensity = entries.firstOrNull { it.storageKey == key } ?: NORMAL
    }
}

/** Speichert die gewählte Höhe der Stunden auf diesem Gerät. */
class GridDensityPreferenceStore(context: Context) {
    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun load(): GridDensity = GridDensity.fromKey(preferences.getString(KEY_GRID_DENSITY, null))

    fun save(density: GridDensity) {
        preferences.edit().putString(KEY_GRID_DENSITY, density.storageKey).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "studienplaner_plan"
        const val KEY_GRID_DENSITY = "grid_density"
    }
}
