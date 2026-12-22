package de.bananiboii.studienplaner.ui.calendar

import de.bananiboii.studienplaner.data.BreakEntry
import de.bananiboii.studienplaner.data.Settings
import de.bananiboii.studienplaner.data.UserData
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalendarBreakTest {

    private fun millis(year: Int, month: Int, day: Int, tz: TimeZone): Long =
        Calendar.getInstance(tz).apply {
            clear()
            set(year, month - 1, day, 12, 0, 0)
        }.timeInMillis

    @Test
    fun monthMarksBreakDaysFromSettings() {
        val tz = TimeZone.getTimeZone("UTC")
        val doc = UserData(
            settings = Settings(
                breaks = listOf(
                    BreakEntry(id = "b1", name = "Weihnachten", from = "2026-12-23", to = "2027-01-02"),
                    BreakEntry(id = "b2", name = "Feiertag", from = "2026-12-09", to = "2026-12-09"),
                ),
            ),
        )
        val month = CalendarLogic.monthForOffset(millis(2026, 12, 22, tz), 0, doc, tz)
        assertEquals("Weihnachten", month.days.first { it.iso == "2026-12-23" }.breakName)
        assertEquals("Weihnachten", month.days.first { it.iso == "2026-12-31" }.breakName)
        assertEquals("Feiertag", month.days.first { it.iso == "2026-12-09" }.breakName)
        assertNull(month.days.first { it.iso == "2026-12-22" }.breakName)
        assertNull(month.days.first { it.iso == "2026-12-08" }.breakName)

        val week = CalendarLogic.weekForDate("2026-12-23", millis(2026, 12, 22, tz), doc, tz)
        assertEquals("Weihnachten", week.days.first { it.iso == "2026-12-23" }.breakName)
        assertNull(week.days.first { it.iso == "2026-12-22" }.breakName)
    }
}
