package de.bananiboii.studienplaner.reminders

import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.data.UserData
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderLogicTest {

    private val berlin = TimeZone.getTimeZone("Europe/Berlin")

    private fun at(iso: String, hour: Int, minute: Int = 0): Long {
        val parts = iso.split("-")
        val cal = Calendar.getInstance(berlin, Locale.GERMANY)
        cal.clear()
        cal.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt(), hour, minute, 0)
        return cal.timeInMillis
    }

    private fun event(
        id: String = "evt-1",
        name: String = "Mathe",
        date: String = "2026-12-23",
        start: Int = 10 * 60,
        end: Int = 11 * 60,
        room: String? = "A101",
        cancelled: Boolean? = null,
    ) = Event(
        id = id,
        name = name,
        date = date,
        start = start,
        end = end,
        room = room,
        cancelled = cancelled,
    )

    private fun todo(
        id: String = "todo-1",
        title: String = "Blatt 3",
        type: String = "todo",
        date: String? = "2026-12-24",
        endDate: String? = null,
        time: String? = null,
        done: Boolean = false,
    ) = Todo(
        id = id,
        title = title,
        type = type,
        date = date,
        endDate = endDate,
        time = time,
        done = done,
    )

    @Test
    fun defaultSettingsAreEnabledDayBeforeAtEight() {
        val settings = ReminderSettings()

        assertTrue(settings.enabled)
        assertEquals(8 * 60, settings.timeMinutes)
        assertEquals(ReminderLead.DAY_BEFORE, settings.lead)
        assertEquals("08:00", ReminderLogic.formatClock(settings.timeMinutes))
    }

    @Test
    fun defaultPlanForEventHasDayBeforeAndSameDayAtFixedTime() {
        val data = UserData(events = listOf(event()))
        val now = at("2026-12-22", 6)

        val plan = ReminderLogic.buildPlan(data, ReminderSettings(), now, berlin)

        assertEquals(2, plan.size)
        assertEquals(at("2026-12-22", 8), plan[0].triggerAtMillis)
        assertEquals("Morgen: Mathe", plan[0].title)
        assertEquals("Termin um 10:00 Uhr, Raum A101", plan[0].text)
        assertEquals(at("2026-12-23", 8), plan[1].triggerAtMillis)
        assertEquals("Heute: Mathe", plan[1].title)
    }

    @Test
    fun configurableTimeAndDisabledRemindersAreRespected() {
        val data = UserData(events = listOf(event()))
        val now = at("2026-12-22", 6)
        val custom = ReminderSettings(timeMinutes = 18 * 60 + 30)

        val plan = ReminderLogic.buildPlan(data, custom, now, berlin)

        assertEquals(2, plan.size)
        assertEquals(at("2026-12-22", 18, 30), plan[0].triggerAtMillis)
        assertEquals(at("2026-12-23", 18, 30), plan[1].triggerAtMillis)
        assertTrue(ReminderLogic.buildPlan(data, ReminderSettings(enabled = false), now, berlin).isEmpty())
    }

    @Test
    fun leadOffKeepsOnlySameDayReminder() {
        val data = UserData(events = listOf(event()))
        val now = at("2026-12-22", 6)

        val plan = ReminderLogic.buildPlan(
            data,
            ReminderSettings(lead = ReminderLead.OFF),
            now,
            berlin,
        )

        assertEquals(1, plan.size)
        assertEquals(at("2026-12-23", 8), plan[0].triggerAtMillis)
        assertEquals("Heute: Mathe", plan[0].title)
    }

    @Test
    fun leadOneHourBeforeAddsHourBeforeEventStart() {
        val data = UserData(events = listOf(event()))
        val now = at("2026-12-22", 6)

        val plan = ReminderLogic.buildPlan(
            data,
            ReminderSettings(lead = ReminderLead.ONE_HOUR_BEFORE),
            now,
            berlin,
        )

        assertEquals(2, plan.size)
        val dayOf = plan.first { it.triggerAtMillis == at("2026-12-23", 8) }
        val before = plan.first { it.triggerAtMillis == at("2026-12-23", 9) }
        assertEquals("Heute: Mathe", dayOf.title)
        assertEquals("Gleich: Mathe", before.title)
        assertEquals("Beginnt um 10:00 Uhr, Raum A101", before.text)
    }

    @Test
    fun taskUsesEndDateAndTimeForOneHourReminder() {
        val data = UserData(
            todos = listOf(
                todo(
                    title = "Projektabgabe",
                    type = "abgabe",
                    date = "2026-12-20",
                    endDate = "2026-12-24",
                    time = "14:30",
                ),
            ),
        )
        val now = at("2026-12-22", 6)

        val plan = ReminderLogic.buildPlan(
            data,
            ReminderSettings(lead = ReminderLead.ONE_HOUR_BEFORE),
            now,
            berlin,
        )

        assertEquals(2, plan.size)
        val dayOf = plan.first { it.triggerAtMillis == at("2026-12-24", 8) }
        val before = plan.first { it.triggerAtMillis == at("2026-12-24", 13, 30) }
        assertEquals("Heute fällig: Projektabgabe", dayOf.title)
        assertEquals("Abgabe um 14:30 Uhr", dayOf.text)
        assertEquals("Gleich fällig: Projektabgabe", before.title)
    }

    @Test
    fun taskWithoutTimeGetsSameDayReminderButNoOneHourReminder() {
        val data = UserData(todos = listOf(todo(title = "Lesen", type = "klausur")))
        val now = at("2026-12-22", 6)

        val plan = ReminderLogic.buildPlan(
            data,
            ReminderSettings(lead = ReminderLead.ONE_HOUR_BEFORE),
            now,
            berlin,
        )

        assertEquals(1, plan.size)
        assertEquals(at("2026-12-24", 8), plan[0].triggerAtMillis)
        assertEquals("Heute fällig: Lesen", plan[0].title)
        assertEquals("Klausur", plan[0].text)
    }

    @Test
    fun doneTasksAndPastOrCancelledEventsAreSkipped() {
        val data = UserData(
            events = listOf(
                event(id = "past", name = "Alt", date = "2026-12-21"),
                event(id = "cancelled", name = "Fällt aus", cancelled = true),
                event(id = "future", name = "Zukunft"),
            ),
            todos = listOf(
                todo(id = "done", title = "Fertig", date = "2026-12-24", done = true),
                todo(id = "open", title = "Offen", date = "2026-12-24"),
            ),
        )
        val now = at("2026-12-22", 6)

        val plan = ReminderLogic.buildPlan(data, ReminderSettings(), now, berlin)

        val titles = plan.map { it.title }
        assertTrue(titles.any { it == "Morgen: Zukunft" })
        assertTrue(titles.any { it == "Morgen fällig: Offen" })
        assertFalse(titles.any { it.contains("Alt") })
        assertFalse(titles.any { it.contains("Fällt aus") })
        assertFalse(titles.any { it.contains("Fertig") })
    }

    @Test
    fun eventThatAlreadyEndedTodayIsSkippedEvenWithLaterReminderTime() {
        val data = UserData(
            events = listOf(
                event(
                    name = "Früh",
                    date = "2026-12-22",
                    start = 8 * 60,
                    end = 9 * 60,
                ),
            ),
        )
        val now = at("2026-12-22", 10)
        val settings = ReminderSettings(timeMinutes = 20 * 60)

        val plan = ReminderLogic.buildPlan(data, settings, now, berlin)

        assertTrue(plan.isEmpty())
    }

    @Test
    fun sameDayReminderAtOrAfterEventEndIsSkipped() {
        val data = UserData(
            events = listOf(
                event(
                    name = "Kurz",
                    date = "2026-12-22",
                    start = 7 * 60,
                    end = 8 * 60,
                ),
            ),
        )
        val now = at("2026-12-22", 5)

        val plan = ReminderLogic.buildPlan(
            data,
            ReminderSettings(timeMinutes = 8 * 60, lead = ReminderLead.ONE_HOUR_BEFORE),
            now,
            berlin,
        )

        assertEquals(1, plan.size)
        assertEquals(at("2026-12-22", 6), plan[0].triggerAtMillis)
        assertEquals("Gleich: Kurz", plan[0].title)
    }

    @Test
    fun expiredTriggerTimesAreFiltered() {
        val data = UserData(events = listOf(event(date = "2026-12-22")))
        val now = at("2026-12-22", 9)

        val plan = ReminderLogic.buildPlan(data, ReminderSettings(), now, berlin)

        assertTrue(plan.isEmpty())
    }

    @Test
    fun invalidDatesAndTimesAreSkipped() {
        val data = UserData(
            events = listOf(
                event(id = "bad-date", date = "2026-02-30"),
                event(id = "bad-time", start = 11 * 60, end = 10 * 60),
            ),
            todos = listOf(todo(id = "bad-task", date = "25.12.2026")),
        )
        val now = at("2026-12-22", 6)

        val plan = ReminderLogic.buildPlan(data, ReminderSettings(), now, berlin)

        assertTrue(plan.isEmpty())
    }

    @Test
    fun dayBeforeReminderKeepsLocalClockAcrossDaylightSavingChange() {
        val data = UserData(events = listOf(event(date = "2026-03-30")))
        val now = at("2026-03-28", 6)

        val plan = ReminderLogic.buildPlan(data, ReminderSettings(), now, berlin)

        assertEquals(2, plan.size)
        assertEquals(at("2026-03-29", 8), plan[0].triggerAtMillis)
        assertEquals(at("2026-03-30", 8), plan[1].triggerAtMillis)
    }

    @Test
    fun planCodecRoundTripsAndIgnoresBrokenData() {
        val plan = listOf(
            PlannedReminder(1_000, 1_700_000_000_000L, "Heute: Mathe", "Termin um 10:00 Uhr"),
            PlannedReminder(1_001, 1_700_100_000_000L, "Morgen fällig: Blatt", "Aufgabe"),
        )

        assertEquals(plan, ReminderPlanCodec.decode(ReminderPlanCodec.encode(plan)))
        assertTrue(ReminderPlanCodec.decode(null).isEmpty())
        assertTrue(ReminderPlanCodec.decode("").isEmpty())
        assertTrue(ReminderPlanCodec.decode("kein json").isEmpty())
        assertTrue(ReminderPlanCodec.decode("[{\"id\":0}]").isEmpty())
    }

    @Test
    fun normalizedTimeStaysInRange() {
        val low = ReminderSettings(timeMinutes = -5).normalized()
        val high = ReminderSettings(timeMinutes = 5000).normalized()

        assertEquals(0, low.timeMinutes)
        assertEquals(23 * 60 + 59, high.timeMinutes)
        assertNotNull(ReminderLogic.formatClock(high.timeMinutes))
    }
}
