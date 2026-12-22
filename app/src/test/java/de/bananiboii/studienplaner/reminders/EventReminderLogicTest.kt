package de.bananiboii.studienplaner.reminders

import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.EventReminder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EventReminderLogicTest {

    private fun reminder(
        id: String = "r1",
        before: Int? = 25,
        title: String? = "Losgehen",
        body: String? = null,
        repeat: String? = "once",
        on: Boolean? = null,
        extras: JsonObject = JsonObject(emptyMap()),
    ) = EventReminder(id = id, before = before, title = title, body = body, repeat = repeat, on = on, extras = extras)

    private fun event(
        id: String,
        date: String,
        name: String = "Mathe",
        start: Int = 10 * 60,
        reminders: List<EventReminder>? = null,
    ) = Event(id = id, name = name, date = date, start = start, end = start + 90, reminders = reminders)

    @Test
    fun onceAppliesOnlyToTheEventItself() {
        val rule = reminder(repeat = "once")
        val src = event("e1", "2026-12-23", reminders = listOf(rule))
        val sameSeriesNextWeek = event("e2", "2026-12-30")
        val self = src.copy()

        assertTrue(EventReminderLogic.ruleApplies(src, rule, self))
        assertFalse(EventReminderLogic.ruleApplies(src, rule, sameSeriesNextWeek))
        assertFalse(EventReminderLogic.ruleApplies(src, rule, self.copy(id = "other")))
    }

    @Test
    fun weeklyAppliesToLaterEventsOfSameSeriesOnly() {
        val rule = reminder(repeat = "weekly")
        val src = event("e1", "2026-12-23", reminders = listOf(rule))

        assertTrue(EventReminderLogic.ruleApplies(src, rule, event("e2", "2026-12-30")))
        assertTrue(EventReminderLogic.ruleApplies(src, rule, event("e3", "2027-01-06")))
        assertFalse(EventReminderLogic.ruleApplies(src, rule, event("old", "2026-12-16")))
        // Anderer Wochentag, andere Startzeit oder anderer Name gelten nicht.
        assertFalse(EventReminderLogic.ruleApplies(src, rule, event("thu", "2026-12-24")))
        assertFalse(EventReminderLogic.ruleApplies(src, rule, event("late", "2026-12-30", start = 11 * 60)))
        assertFalse(EventReminderLogic.ruleApplies(src, rule, event("phys", "2026-12-30", name = "Physik")))
        // Ohne Wiederholung gilt die Regel nur für den Termin selbst.
        assertFalse(EventReminderLogic.ruleApplies(src, reminder(repeat = null), event("e2", "2026-12-30")))
    }

    @Test
    fun evenAndOddUseIsoCalendarWeekParity() {
        // 21.12.2026 liegt in KW 52 (gerade), 28.12.2026 in KW 53 (ungerade), 04.01.2027 in KW 1 (ungerade).
        assertEquals(0, EventReminderLogic.isoWeekParity("2026-12-21"))
        assertEquals(1, EventReminderLogic.isoWeekParity("2026-12-28"))
        assertEquals(1, EventReminderLogic.isoWeekParity("2027-01-04"))
        val src = event("e1", "2026-12-21", reminders = listOf(reminder(repeat = "even")))
        val evenRule = src.reminders!!.first()
        val oddRule = reminder(id = "r2", repeat = "odd")

        // KW 2 (2027-01-11) ist wieder gerade, KW 1 (2027-01-04) und KW 53 (2026-12-28) sind ungerade.
        assertTrue(EventReminderLogic.ruleApplies(src, evenRule, event("e2", "2027-01-11")))
        assertFalse(EventReminderLogic.ruleApplies(src, evenRule, event("e3", "2026-12-28")))
        assertFalse(EventReminderLogic.ruleApplies(src, evenRule, event("e4", "2027-01-04")))
        assertTrue(EventReminderLogic.ruleApplies(src, oddRule, event("e3", "2026-12-28")))
        assertTrue(EventReminderLogic.ruleApplies(src, oddRule, event("e4", "2027-01-04")))
        assertFalse(EventReminderLogic.ruleApplies(src, oddRule, event("e2", "2027-01-11")))
    }

    @Test
    fun effectiveRulesContainOwnAndInheritedRules() {
        val own = reminder(id = "own", repeat = "once")
        val series = reminder(id = "series", repeat = "weekly")
        val src = event("e1", "2026-12-23", reminders = listOf(series))
        val next = event("e2", "2026-12-30", reminders = listOf(own))
        val events = listOf(src, next)

        val effective = EventReminderLogic.effectiveRules(events, next)
        assertEquals(listOf("series", "own"), effective.map { it.reminder.id })
        assertEquals(listOf(false, true), effective.map { it.own })
        assertEquals("e1", effective.first().source.id)
    }

    @Test
    fun buildReminderClampsAndKeepsExistingIdentity() {
        val extras = JsonObject(mapOf("extra" to JsonPrimitive("x")))
        val existing = EventReminder(id = "keep", before = 5, title = "Alt", body = "Text", repeat = "weekly", on = false, extras = extras)
        val built = EventReminderLogic.buildReminder(existing, 5000, "  Neu  ", "  Body  ", ReminderRepeat.EVEN)

        assertEquals("keep", built.id)
        assertEquals(1440, built.before)
        assertEquals("Neu", built.title)
        assertEquals("Body", built.body)
        assertEquals("even", built.repeat)
        assertEquals(false, built.on)
        assertEquals(extras, built.extras)
        assertEquals(0, EventReminderLogic.buildReminder(null, -3, "T", "", ReminderRepeat.ODD).before)
        assertTrue(EventReminderLogic.buildReminder(null, 15, "T", "", ReminderRepeat.ONCE).id.startsWith("rem-"))
    }

    @Test
    fun listHelpersUpsertToggleAndRemove() {
        val a = reminder(id = "a")
        val b = reminder(id = "b")
        val list = listOf(a)
        val added = EventReminderLogic.upsert(list, b)
        assertEquals(listOf("a", "b"), added.map { it.id })
        val updated = EventReminderLogic.upsert(added, b.copy(title = "Neu"))
        assertEquals(listOf(a, b.copy(title = "Neu")), updated)
        assertEquals(listOf(false, true), EventReminderLogic.setEnabled(updated, "a", false).map { it.on != false })
        assertEquals(listOf("b"), EventReminderLogic.remove(updated, "a").map { it.id })
    }

    @Test
    fun invalidDatesReturnNull() {
        assertEquals(null, EventReminderLogic.jsWeekday("2026-02-30"))
        assertEquals(null, EventReminderLogic.isoWeekParity("kein datum"))
        assertEquals("2026-12-23", EventReminderLogic.normalizeIsoDate(" 2026-12-23 "))
        assertEquals(null, EventReminderLogic.normalizeIsoDate("23.12.2026"))
    }
}
