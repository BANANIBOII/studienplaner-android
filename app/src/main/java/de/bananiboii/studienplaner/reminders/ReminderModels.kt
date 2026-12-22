package de.bananiboii.studienplaner.reminders

/**
 * Zusätzliche Erinnerung vor Termin oder Aufgabe.
 * Die Erinnerung am Tag selbst kommt immer zur gewählten Uhrzeit, solange Erinnerungen aktiv sind.
 */
enum class ReminderLead {
    OFF,
    DAY_BEFORE,
    ONE_HOUR_BEFORE,
}

data class ReminderSettings(
    val enabled: Boolean = true,
    val timeMinutes: Int = 8 * 60,
    val lead: ReminderLead = ReminderLead.DAY_BEFORE,
) {
    fun normalized(): ReminderSettings = copy(timeMinutes = timeMinutes.coerceIn(0, 23 * 60 + 59))

    companion object {
        const val DEFAULT_TIME_MINUTES = 8 * 60
        val DEFAULT_LEAD = ReminderLead.DAY_BEFORE
    }
}

/** Ein geplanter lokaler Alarm; `id` ist zugleich Alarm- und Benachrichtigungs-ID. */
data class PlannedReminder(
    val id: Int,
    val triggerAtMillis: Long,
    val title: String,
    val text: String,
)
