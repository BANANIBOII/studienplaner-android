package de.bananiboii.studienplaner.data

import android.content.Context

/** Merkt sich, wann zuletzt nach Updates gesucht wurde (höchstens einmal pro Tag automatisch). */
class UpdatePreferenceStore(context: Context) {
    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun lastCheckMillis(): Long = preferences.getLong(KEY_LAST_CHECK, 0L)

    fun markChecked(nowMillis: Long) {
        preferences.edit().putLong(KEY_LAST_CHECK, nowMillis).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "studienplaner_updates"
        const val KEY_LAST_CHECK = "last_check_ms"
    }
}
