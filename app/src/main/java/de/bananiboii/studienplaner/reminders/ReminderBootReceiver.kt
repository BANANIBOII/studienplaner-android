package de.bananiboii.studienplaner.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Setzt die gespeicherten Erinnerungen nach einem Neustart oder App-Update wieder. */
class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> ReminderScheduler(context).restoreAfterBoot()
        }
    }
}
