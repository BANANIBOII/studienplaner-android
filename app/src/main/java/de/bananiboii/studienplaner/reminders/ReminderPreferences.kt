package de.bananiboii.studienplaner.reminders

import android.content.Context

/** Lokale Einstellungen und der zuletzt geplante Alarmstand für Erinnerungen. */
class ReminderPreferenceStore(context: Context) {
    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun loadSettings(): ReminderSettings {
        val enabled = preferences.getBoolean(KEY_ENABLED, true)
        val timeMinutes = preferences.getInt(KEY_TIME, ReminderSettings.DEFAULT_TIME_MINUTES)
            .coerceIn(0, 23 * 60 + 59)
        val lead = preferences.getString(KEY_LEAD, null)
            ?.let { stored -> ReminderLead.entries.firstOrNull { it.name == stored } }
            ?: ReminderSettings.DEFAULT_LEAD
        return ReminderSettings(enabled = enabled, timeMinutes = timeMinutes, lead = lead)
    }

    fun saveSettings(settings: ReminderSettings) {
        val normalized = settings.normalized()
        preferences.edit()
            .putBoolean(KEY_ENABLED, normalized.enabled)
            .putInt(KEY_TIME, normalized.timeMinutes)
            .putString(KEY_LEAD, normalized.lead.name)
            .apply()
    }

    fun loadPlan(): List<PlannedReminder> =
        ReminderPlanCodec.decode(preferences.getString(KEY_PLAN, null))

    fun savePlan(plan: List<PlannedReminder>) {
        preferences.edit().putString(KEY_PLAN, ReminderPlanCodec.encode(plan)).apply()
    }

    /** Schnell-Erinnerungen (einmalig oder wöchentlich), getrennt von den Termin-Erinnerungen. */
    fun loadQuick(): List<PlannedReminder> =
        ReminderPlanCodec.decode(preferences.getString(KEY_QUICK, null))

    fun saveQuick(plan: List<PlannedReminder>) {
        preferences.edit().putString(KEY_QUICK, ReminderPlanCodec.encode(plan)).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "studienplaner_reminders"
        const val KEY_ENABLED = "enabled"
        const val KEY_TIME = "time_minutes"
        const val KEY_LEAD = "lead"
        const val KEY_PLAN = "planned_reminders"
        const val KEY_QUICK = "quick_reminders"
    }
}
