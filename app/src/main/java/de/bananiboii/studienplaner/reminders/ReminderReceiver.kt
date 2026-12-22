package de.bananiboii.studienplaner.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Zeigt die lokale Benachrichtigung, wenn ein geplanter Alarm ausgelöst wird. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_REMINDER) return
        val id = intent.getIntExtra(EXTRA_ID, 0)
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val text = intent.getStringExtra(EXTRA_TEXT).orEmpty()
        if (id == 0 || title.isBlank()) return
        if (id != ReminderLogic.TEST_REMINDER_ID) {
            val settings = ReminderPreferenceStore(context).loadSettings()
            if (!settings.enabled) return
        }
        ReminderNotifications.showReminder(context, id, title, text)
    }

    companion object {
        const val ACTION_REMINDER = "de.bananiboii.studienplaner.action.REMINDER"
        const val EXTRA_ID = "reminder_id"
        const val EXTRA_TITLE = "reminder_title"
        const val EXTRA_TEXT = "reminder_text"
    }
}
