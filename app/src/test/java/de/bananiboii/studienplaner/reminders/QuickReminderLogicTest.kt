package de.bananiboii.studienplaner.reminders

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickReminderLogicTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance(utc, Locale.GERMANY)
        cal.clear()
        cal.set(year, month - 1, day, hour, minute, 0)
        return cal.timeInMillis
    }

    private fun weekdayIndex(instant: Long): Int {
        val cal = Calendar.getInstance(utc, Locale.GERMANY)
        cal.timeInMillis = instant
        return (cal.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
    }

    @Test
    fun parsesClockTimes() {
        assertEquals(450, QuickReminderLogic.parseTime("07:30"))
        assertEquals(0, QuickReminderLogic.parseTime("0:00"))
        assertEquals(23 * 60 + 59, QuickReminderLogic.parseTime("23:59"))
        assertNull(QuickReminderLogic.parseTime("24:00"))
        assertNull(QuickReminderLogic.parseTime("07:60"))
        assertNull(QuickReminderLogic.parseTime("abc"))
    }

    @Test
    fun defaultDateIsTodayBeforeHalfPastSevenAndTomorrowAfter() {
        assertEquals("2026-12-22", QuickReminderLogic.defaultDateIso(millis(2026, 12, 22, 7, 0), utc))
        assertEquals("2026-12-23", QuickReminderLogic.defaultDateIso(millis(2026, 12, 22, 7, 30), utc))
    }

    @Test
    fun onceTriggerAcceptsFutureAndRejectsPastOrInvalid() {
        val now = millis(2026, 12, 22, 8, 0)
        assertEquals(
            millis(2026, 12, 23, 7, 30),
            QuickReminderLogic.onceTrigger("2026-12-23", 7 * 60 + 30, now, utc) ?: 0L,
        )
        assertNull(QuickReminderLogic.onceTrigger("2026-12-22", 7 * 60 + 30, now, utc))
        assertNull(QuickReminderLogic.onceTrigger("2026-13-40", 7 * 60 + 30, now, utc))
        assertNull(QuickReminderLogic.onceTrigger("morgen", 7 * 60 + 30, now, utc))
    }

    @Test
    fun weeklyTriggerPicksNextChosenDay() {
        val now = millis(2026, 12, 22, 8, 0)
        val today = weekdayIndex(now)
        val nextDay = (today + 1) % 7
        assertEquals(
            millis(2026, 12, 23, 7, 30),
            QuickReminderLogic.weeklyTrigger(setOf(nextDay), 7 * 60 + 30, now, utc) ?: 0L,
        )
        // Später heute zählt noch für heute, früher heute rutscht auf die nächste Woche.
        assertEquals(
            millis(2026, 12, 22, 9, 0),
            QuickReminderLogic.weeklyTrigger(setOf(today), 9 * 60, now, utc) ?: 0L,
        )
        assertEquals(
            millis(2026, 12, 29, 7, 30),
            QuickReminderLogic.weeklyTrigger(setOf(today), 7 * 60 + 30, now, utc) ?: 0L,
        )
        assertNull(QuickReminderLogic.weeklyTrigger(emptySet(), 7 * 60, now, utc))
    }

    @Test
    fun nextQuickIdSkipsIdsAlreadyInUse() {
        assertEquals(QuickReminderLogic.QUICK_ID_BASE, QuickReminderLogic.nextQuickId(emptyList()))
        assertEquals(
            QuickReminderLogic.QUICK_ID_BASE + 1,
            QuickReminderLogic.nextQuickId(listOf(QuickReminderLogic.QUICK_ID_BASE, 1000, 990001)),
        )
    }
}
