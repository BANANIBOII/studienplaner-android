package de.bananiboii.studienplaner.data

import android.content.Context

enum class ThemeMode(val storageKey: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.storageKey == key } ?: SYSTEM
    }
}

class ThemePreferenceStore(context: Context) {
    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun load(): ThemeMode = ThemeMode.fromKey(preferences.getString(KEY_THEME_MODE, null))

    fun save(mode: ThemeMode) {
        preferences.edit().putString(KEY_THEME_MODE, mode.storageKey).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "studienplaner_settings"
        const val KEY_THEME_MODE = "theme_mode"
    }
}
