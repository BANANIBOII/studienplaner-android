package de.bananiboii.studienplaner.reminders

import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Settings
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.data.UserData
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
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

    private fun parse(raw: String): JsonObject = Json.parseToJsonElement(raw) as JsonObject

    /**
     * Dokument für die Tests der bisherigen Erinnerungen: Modul-Erinnerungen und Fristen am Morgen
     * sind aus, damit diese Tests unabhängig von den Web-Standardwerten bleiben.
     */
    private fun legacyData(
        events: List<Event> = emptyList(),
        todos: List<Todo> = emptyList(),
    ): UserData {
        val notify = buildJsonObject {
            put("fristen", buildJsonObject { put("on", false) })
            put("mods", buildJsonObject {
                events.map { it.name }.filter { it.isNotBlank() }.distinct().forEach { name ->
                    put(name, buildJsonObject { put("on", false) })
                }
            })
        }
        return UserData(events = events, todos = todos, settings = Settings(notify = notify))
    }

    private fun webData(
        notifyJson: String,
        events: List<Event> = emptyList(),
        todos: List<Todo> = emptyList(),
        modules: Map<String, Module> = emptyMap(),
    ): UserData = UserData(
        events = events,
        todos = todos,
        modules = modules,
        settings = Settings(notify = parse(notifyJson)),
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
        val data = legacyData(events = listOf(event()))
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
        val data = legacyData(events = listOf(event()))
        val now = at("2026-12-22", 6)
        val custom = ReminderSettings(timeMinutes = 9 * 60 + 30)

        val plan = ReminderLogic.buildPlan(data, custom, now, berlin)

        assertEquals(2, plan.size)
        assertEquals(at("2026-12-22", 9, 30), plan[0].triggerAtMillis)
        assertEquals(at("2026-12-23", 9, 30), plan[1].triggerAtMillis)
        assertTrue(ReminderLogic.buildPlan(data, ReminderSettings(enabled = false), now, berlin).isEmpty())
    }

    @Test
    fun leadOffKeepsOnlySameDayReminder() {
        val data = legacyData(events = listOf(event()))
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
        val data = legacyData(events = listOf(event()))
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
        val data = legacyData(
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
        val data = legacyData(todos = listOf(todo(title = "Lesen", type = "klausur")))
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
        val data = legacyData(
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
        val data = legacyData(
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
        val data = legacyData(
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
        val data = legacyData(events = listOf(event(date = "2026-12-22")))
        val now = at("2026-12-22", 9)

        val plan = ReminderLogic.buildPlan(data, ReminderSettings(), now, berlin)

        assertTrue(plan.isEmpty())
    }

    @Test
    fun invalidDatesAndTimesAreSkipped() {
        val data = legacyData(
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
        val data = legacyData(events = listOf(event(date = "2026-03-30")))
        val now = at("2026-03-28", 6)

        val plan = ReminderLogic.buildPlan(data, ReminderSettings(), now, berlin)

        assertEquals(2, plan.size)
        assertEquals(at("2026-03-29", 8), plan[0].triggerAtMillis)
        assertEquals(at("2026-03-30", 8), plan[1].triggerAtMillis)
    }

    @Test
    fun webDefaultsEnableModuleRemindersForLecturesOnly() {
        val data = webData(
            notifyJson = """{"fristen":{"on":false}}""",
            events = listOf(
                event(id = "vl", name = "Mathe"),
                event(id = "ueb", name = "Übung Mathe", date = "2026-12-24"),
            ),
        )
        val now = at("2026-12-22", 6)

        val plan = ReminderLogic.buildPlan(data, ReminderSettings(lead = ReminderLead.OFF), now, berlin)

        val titles = plan.map { it.title }
        assertTrue(titles.contains("In 15 Min: Mathe"))
        assertFalse(titles.contains("In 15 Min: Übung Mathe"))
        assertTrue(titles.contains("Heute: Mathe"))
        assertTrue(titles.contains("Heute: Übung Mathe"))
        val beforeLecture = plan.first { it.title == "In 15 Min: Mathe" }
        assertEquals(at("2026-12-23", 9, 45), beforeLecture.triggerAtMillis)
        assertEquals("Beginnt um 10:00 Uhr, Raum A101", beforeLecture.text)
    }

    @Test
    fun moduleReminderUsesModuleSwitchAndOwnLead() {
        val data = webData(
            notifyJson = """{"lead":15,"fristen":{"on":false},"mods":{"Mathe":{"on":true,"lead":30},"Physik":{"on":false},"Übung Mathe":{"on":true}}}""",
            events = listOf(
                event(id = "m", name = "Mathe"),
                event(id = "p", name = "Physik"),
                event(id = "u", name = "Übung Mathe"),
            ),
            modules = mapOf("Übung Mathe" to Module(kind = "ueb")),
        )
        val now = at("2026-12-22", 6)

        val plan = ReminderLogic.buildPlan(data, ReminderSettings(lead = ReminderLead.OFF), now, berlin)

        val mathe = plan.first { it.title == "In 30 Min: Mathe" }
        assertEquals(at("2026-12-23", 9, 30), mathe.triggerAtMillis)
        val uebung = plan.first { it.title == "In 15 Min: Übung Mathe" }
        assertEquals(at("2026-12-23", 9, 45), uebung.triggerAtMillis)
        assertFalse(plan.any { it.title.contains("Physik") && it.title.startsWith("In ") })
        assertTrue(plan.any { it.title == "Heute: Physik" })
    }

    @Test
    fun moduleReminderTextIncludesRoomAndDozent() {
        val withDozent = event().copy(dozent = "Müller")
        val data = webData(
            notifyJson = """{"fristen":{"on":false}}""",
            events = listOf(withDozent, event(id = "e2", name = "Physik", room = null)),
        )
        val now = at("2026-12-22", 6)

        val plan = ReminderLogic.buildPlan(data, ReminderSettings(lead = ReminderLead.OFF), now, berlin)

        val mathe = plan.first { it.title == "In 15 Min: Mathe" }
        assertEquals("Beginnt um 10:00 Uhr, Raum A101, Müller", mathe.text)
        val physik = plan.first { it.title == "In 15 Min: Physik" }
        assertEquals("Beginnt um 10:00 Uhr", physik.text)
    }

    @Test
    fun moduleReminderWithZeroLeadStartsAtEventBegin() {
        val data = webData(
            notifyJson = """{"lead":0,"fristen":{"on":false}}""",
            events = listOf(event()),
        )
        val now = at("2026-12-22", 6)

        val plan = ReminderLogic.buildPlan(data, ReminderSettings(lead = ReminderLead.OFF), now, berlin)

        val nowReminder = plan.first { it.title == "Jetzt: Mathe" }
        assertEquals(at("2026-12-23", 10), nowReminder.triggerAtMillis)
    }

    @Test
    fun fristenMorningListsOpenTasksOfTheWeek() {
        val data = webData(
            notifyJson = """{"lead":15,"fristen":{"on":true,"time":"08:00"},"mods":{"Mathe":{"on":false}}}""",
            events = listOf(event()),
            todos = listOf(
                todo(id = "t1", title = "Blatt 3", date = "2026-12-23"),
                todo(id = "t2", title = "Projekt", type = "abgabe", date = "2026-12-24"),
                todo(id = "t3", title = "Fertig", date = "2026-12-23", done = true),
                todo(id = "t4", title = "Nächste Woche", date = "2026-12-28"),
            ),
        )
        val now = at("2026-12-22", 6)

        val plan = ReminderLogic.buildPlan(data, ReminderSettings(lead = ReminderLead.OFF), now, berlin)

        val fristen = plan.filter { it.title == "Fristen diese Woche" }
        assertEquals(
            listOf(
                at("2026-12-22", 8),
                at("2026-12-23", 8),
                at("2026-12-24", 8),
                at("2026-12-28", 8),
            ),
            fristen.map { it.triggerAtMillis },
        )
        assertEquals("Blatt 3 (morgen) · Projekt (Do 24.12.)", fristen[0].text)
        assertEquals("Blatt 3 (heute) · Projekt (morgen)", fristen[1].text)
        assertEquals("Projekt (heute)", fristen[2].text)
        assertTrue(fristen[3].text.contains("Nächste Woche (heute)"))
        assertFalse(fristen.any { it.text.contains("Fertig") })

        val disabled = webData(
            notifyJson = """{"fristen":{"on":false}}""",
            todos = listOf(todo(id = "t1", title = "Blatt 3", date = "2026-12-23")),
        )
        val offPlan = ReminderLogic.buildPlan(disabled, ReminderSettings(lead = ReminderLead.OFF), now, berlin)
        assertTrue(offPlan.none { it.title == "Fristen diese Woche" })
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
