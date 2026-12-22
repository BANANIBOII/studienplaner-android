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

/** Speichert Hell/Dunkel/System im Gerätestand der Darstellung (Schlüssel `themeMode` wie im Web). */
class ThemePreferenceStore(context: Context) {
    private val store = DesignPreferenceStore(context)

    fun load(): ThemeMode = store.loadThemeMode()

    fun save(mode: ThemeMode) = store.saveThemeMode(mode)
}
