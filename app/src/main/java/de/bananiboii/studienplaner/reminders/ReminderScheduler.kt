package de.bananiboii.studienplaner.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import de.bananiboii.studienplaner.data.UserData

/**
 * Plant lokale Alarme über den AlarmManager. Der jeweils geplante Stand wird gespeichert,
 * damit der Boot-Empfänger alle Erinnerungen nach einem Neustart wieder setzen kann.
 */
class ReminderScheduler(context: Context) {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val preferences = ReminderPreferenceStore(appContext)

    @Synchronized
    fun reschedule(data: UserData, settings: ReminderSettings) {
        val basePlan = if (settings.enabled) {
            ReminderLogic.buildPlan(data, settings, System.currentTimeMillis())
        } else {
            emptyList()
        }
        // Schnell-Erinnerungen bleiben unabhängig von den Termin-Erinnerungen eingeplant.
        val plan = basePlan + preferences.loadQuick()
        cancelStoredAlarms()
        ReminderNotifications.ensureChannel(appContext)
        plan.forEach { reminder ->
            scheduleAlarm(reminder.id, reminder.triggerAtMillis, reminder.title, reminder.text)
        }
        preferences.savePlan(plan)
    }

    /** Plant eine Schnell-Erinnerung (einmalig oder wöchentlich) als lokalen Alarm ein. */
    @Synchronized
    fun addQuickReminder(title: String, triggerAtMillis: Long, text: String): Boolean {
        if (triggerAtMillis <= System.currentTimeMillis()) return false
        val quick = preferences.loadQuick()
        val id = QuickReminderLogic.nextQuickId(quick.map { it.id })
        val updated = quick + PlannedReminder(
            id = id,
            triggerAtMillis = triggerAtMillis,
            title = title,
            text = text,
        )
        preferences.saveQuick(updated)
        ReminderNotifications.ensureChannel(appContext)
        scheduleAlarm(id, triggerAtMillis, title, text)
        return true
    }

    @Synchronized
    fun cancelAll() {
        cancelStoredAlarms()
        preferences.savePlan(emptyList())
        preferences.saveQuick(emptyList())
    }

    @Synchronized
    fun restoreAfterBoot() {
        val settings = preferences.loadSettings()
        val stored = preferences.loadPlan()
        cancelStoredAlarms()
        if (!settings.enabled) {
            preferences.savePlan(emptyList())
            return
        }
        val now = System.currentTimeMillis()
        val remaining = stored.filter { it.triggerAtMillis > now }
        ReminderNotifications.ensureChannel(appContext)
        remaining.forEach { reminder ->
            scheduleAlarm(reminder.id, reminder.triggerAtMillis, reminder.title, reminder.text)
        }
        preferences.savePlan(remaining)
    }

    fun scheduleTestReminder(title: String, text: String) {
        ReminderNotifications.ensureChannel(appContext)
        val triggerAt = System.currentTimeMillis() + ReminderLogic.TEST_DELAY_MS
        scheduleAlarm(ReminderLogic.TEST_REMINDER_ID, triggerAt, title, text)
    }

    private fun cancelStoredAlarms() {
        preferences.loadPlan().forEach { reminder -> cancelAlarm(reminder.id) }
    }

    private fun scheduleAlarm(id: Int, triggerAtMillis: Long, title: String, text: String) {
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_REMINDER
            putExtra(ReminderReceiver.EXTRA_ID, id)
            putExtra(ReminderReceiver.EXTRA_TITLE, title)
            putExtra(ReminderReceiver.EXTRA_TEXT, text)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val triggerAt = triggerAtMillis.coerceAtLeast(System.currentTimeMillis() + 1_000L)
        val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (exactAllowed) {
            try {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
                return
            } catch (_: SecurityException) {
                // Ohne exakte Erlaubnis als ungefähre Erinnerung planen.
            }
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
    }

    private fun cancelAlarm(id: Int) {
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_REMINDER
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            id,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }
}
