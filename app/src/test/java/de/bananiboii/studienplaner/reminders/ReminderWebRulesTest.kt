package de.bananiboii.studienplaner.reminders

import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.EventReminder
import de.bananiboii.studienplaner.data.Settings
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.data.UserData
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderWebRulesTest {

    private val berlin = TimeZone.getTimeZone("Europe/Berlin")

    private fun at(iso: String, hour: Int, minute: Int = 0): Long {
        val parts = iso.split("-")
        val cal = Calendar.getInstance(berlin, Locale.GERMANY)
        cal.clear()
        cal.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt(), hour, minute, 0)
        return cal.timeInMillis
    }

    private fun notify(raw: String): JsonObject = Json.parseToJsonElement(raw) as JsonObject

    private fun event(
        id: String = "evt-1",
        name: String = "Mathe",
        date: String = "2026-12-23",
        start: Int = 10 * 60,
        end: Int = 11 * 60,
        reminders: List<EventReminder>? = null,
        cancelled: Boolean? = null,
    ) = Event(
        id = id,
        name = name,
        date = date,
        start = start,
        end = end,
        room = "A101",
        cancelled = cancelled,
        reminders = reminders,
    )

    private fun todo(
        id: String,
        title: String,
        type: String = "todo",
        date: String? = null,
        endDate: String? = null,
        done: Boolean = false,
    ) = Todo(id = id, title = title, type = type, date = date, endDate = endDate, done = done)

    /** Dokument, in dem die bisherigen Android-Erinnerungen und Modul-Erinnerungen aus sind. */
    private fun data(
        notifyJson: String,
        events: List<Event> = emptyList(),
        todos: List<Todo> = emptyList(),
    ): UserData {
        val mods = events.map { it.name }.filter { it.isNotBlank() }.distinct().associateWith {
            """{"on":false}"""
        }.entries.joinToString(",") { (name, value) -> "\"$name\":$value" }
        val raw = if (notifyJson.trim() == "{}") {
            """{"fristen":{"on":false},"mods":{$mods}}"""
        } else {
            notifyJson
        }
        return UserData(events = events, todos = todos, settings = Settings(notify = notify(raw)))
    }

    private val quietOnlySettings = ReminderSettings(lead = ReminderLead.OFF)

    @Test
    fun eventReminderFiresAtConfiguredMinutesBeforeWithTitleAndBody() {
        val reminder = EventReminder(id = "r1", before = 25, title = "Losgehen", body = "Mit dem Rad", repeat = "once", on = true)
        val doc = data("{}", events = listOf(event(reminders = listOf(reminder))))
        val now = at("2026-12-22", 6)

        val plan = ReminderLogic.buildPlan(doc, quietOnlySettings, now, berlin)

        val fired = plan.single { it.title == "Losgehen" }
        assertEquals(at("2026-12-23", 9, 35), fired.triggerAtMillis)
        assertEquals("Mit dem Rad", fired.text)
    }

    @Test
    fun eventReminderFallsBackToEventNameAndStartTextAndSkipsDisabledOrCancelled() {
        val noText = EventReminder(id = "r1", before = 0, title = "", body = "", repeat = "once", on = true)
        val disabled = EventReminder(id = "r2", before = 10, title = "Stumm", repeat = "once", on = false)
        val doc = data(
            "{}",
            events = listOf(
                event(id = "e1", reminders = listOf(noText, disabled)),
                event(id = "e2", date = "2026-12-24", reminders = listOf(noText.copy(id = "r3")), cancelled = true),
            ),
        )
        val now = at("2026-12-22", 6)

        val plan = ReminderLogic.buildPlan(doc, quietOnlySettings, now, berlin)

        val fired = plan.single { it.title == "Mathe" && it.text.startsWith("Beginnt") }
        assertEquals(at("2026-12-23", 10), fired.triggerAtMillis)
        assertEquals("Beginnt um 10:00 Uhr, Raum A101", fired.text)
        assertFalse(plan.any { it.title == "Stumm" })
        assertFalse(plan.any { it.triggerAtMillis == at("2026-12-24", 10) })
    }

    @Test
    fun weeklyEventReminderAppliesToLaterLessonsOfSameSeries() {
        val rule = EventReminder(id = "r1", before = 15, title = "Losgehen", body = "", repeat = "weekly", on = true)
        // 23.12.2026 ist ein Mittwoch; 30.12. ebenfalls, 24.12. ist Donnerstag.
        val doc = data(
            "{}",
            events = listOf(
                event(id = "e1", date = "2026-12-23", reminders = listOf(rule)),
                event(id = "e2", date = "2026-12-30"),
                event(id = "e3", date = "2026-12-24"),
            ),
        )
        val now = at("2026-12-22", 6)

        val plan = ReminderLogic.buildPlan(doc, quietOnlySettings, now, berlin)

        val fired = plan.filter { it.title == "Losgehen" }
        assertEquals(listOf(at("2026-12-23", 9, 45), at("2026-12-30", 9, 45)), fired.map { it.triggerAtMillis })
    }

    @Test
    fun customOnceAndWeeklyRemindersFireAndDisabledOrBriefingAreSkipped() {
        val raw = """
            {"fristen":{"on":false},"custom":[
              {"id":"once","title":"Geschenk","body":"Nicht vergessen","time":"07:30","date":"2026-12-24","on":true},
              {"id":"weekly","title":"Wäsche","body":"","time":"07:00","days":[1,4],"on":true},
              {"id":"off","title":"Aus","time":"08:00","days":[1,2,3,4,5],"on":false},
              {"id":"brief","title":"Tagesbriefing","time":"07:00","days":[0,1,2,3,4,5,6],"briefing":true,"on":true}
            ]}
        """.trimIndent()
        val doc = data(raw)
        val now = at("2026-12-22", 6) // Dienstag

        val plan = ReminderLogic.buildPlan(doc, quietOnlySettings, now, berlin)

        val once = plan.single { it.title == "Geschenk" }
        assertEquals(at("2026-12-24", 7, 30), once.triggerAtMillis)
        assertEquals("Nicht vergessen", once.text)
        val weekly = plan.filter { it.title == "Wäsche" }
        // Donnerstag 24.12. und Montag 28.12. stehen zuerst; geplant werden 30 Tage.
        assertEquals(at("2026-12-24", 7), weekly[0].triggerAtMillis)
        assertEquals(at("2026-12-28", 7), weekly[1].triggerAtMillis)
        assertTrue(weekly.all { it.text == "Erinnerung um 07:00 Uhr" })
        assertFalse(plan.any { it.title == "Aus" })
        assertFalse(plan.any { it.title == "Tagesbriefing" })
    }

    @Test
    fun briefingContainsEventsTasksOverdueAndNextExam() {
        val raw = """{"fristen":{"on":false},"briefing":{"on":true,"time":"07:00"},"mods":{"Mathe":{"on":false}}}"""
        val doc = data(
            raw,
            events = listOf(
                event(id = "e1", date = "2026-12-22", start = 9 * 60, end = 10 * 60),
                event(id = "e2", name = "Physik", date = "2026-12-22", start = 11 * 60, end = 12 * 60),
                event(id = "e3", name = "Ausfall", date = "2026-12-22", cancelled = true),
            ),
            todos = listOf(
                todo(id = "t1", title = "Blatt 3", date = "2026-12-22"),
                todo(id = "t2", title = "Alt", type = "abgabe", date = "2026-12-20"),
                todo(id = "t3", title = "Klausur Physik", type = "klausur", date = "2026-12-24"),
                todo(id = "t4", title = "Fertig", date = "2026-12-22", done = true),
            ),
        )
        val now = at("2026-12-22", 6)

        val plan = ReminderLogic.buildPlan(doc, quietOnlySettings, now, berlin)

        val briefings = plan.filter { it.title == ReminderLogic.BRIEFING_TITLE }
        assertEquals(9, briefings.size)
        assertEquals(at("2026-12-22", 7), briefings[0].triggerAtMillis)
        assertEquals(
            "Dienstag, 22.12.2026 · 2 Termine ab 09:00 Mathe · 1 Aufgabe offen · 1 überfällig · Klausur Physik: in 2 Tagen",
            briefings[0].text,
        )
        assertTrue(briefings[1].text.startsWith("Mittwoch, 23.12.2026 · Keine Termine · Keine Aufgaben · 2 überfällig · Klausur Physik: morgen"))
        assertEquals("Donnerstag, 24.12.2026 · Keine Termine · 1 Aufgabe offen · 2 überfällig · Klausur Physik: heute", briefings[2].text)
    }

    @Test
    fun briefingOffCreatesNoBriefing() {
        val doc = data("""{"fristen":{"on":false},"briefing":{"on":false,"time":"07:00"}}""")
        val plan = ReminderLogic.buildPlan(doc, quietOnlySettings, at("2026-12-22", 6), berlin)
        assertTrue(plan.none { it.title == ReminderLogic.BRIEFING_TITLE })
    }

    @Test
    fun quietTimeMovesRemindersToItsEnd() {
        val quiet = QuietSettings(on = true, fromMinutes = 22 * 60, toMinutes = 7 * 60)
        // Abend: 23:00 → nächster Tag 07:00
        assertEquals(at("2026-12-23", 7), ReminderLogic.adjustForQuiet(at("2026-12-22", 23), quiet, berlin))
        // Morgen: 06:30 → gleicher Tag 07:00
        assertEquals(at("2026-12-22", 7), ReminderLogic.adjustForQuiet(at("2026-12-22", 6, 30), quiet, berlin))
        // Genau am Ende: unverändert
        assertEquals(at("2026-12-22", 7), ReminderLogic.adjustForQuiet(at("2026-12-22", 7), quiet, berlin))
        // Tagsüber: 13:00–15:00, 14:00 → 15:00
        val dayQuiet = QuietSettings(on = true, fromMinutes = 13 * 60, toMinutes = 15 * 60)
        assertEquals(at("2026-12-22", 15), ReminderLogic.adjustForQuiet(at("2026-12-22", 14), dayQuiet, berlin))
        assertEquals(at("2026-12-22", 12, 30), ReminderLogic.adjustForQuiet(at("2026-12-22", 12, 30), dayQuiet, berlin))
        // Aus oder gleicher Anfang/Ende: unverändert
        assertEquals(at("2026-12-22", 23), ReminderLogic.adjustForQuiet(at("2026-12-22", 23), quiet.copy(on = false), berlin))
        assertEquals(at("2026-12-22", 23), ReminderLogic.adjustForQuiet(at("2026-12-22", 23), quiet.copy(toMinutes = 22 * 60), berlin))
    }

    @Test
    fun buildPlanAppliesQuietTimeToEventRemindersAndBriefing() {
        val raw = """
            {"fristen":{"on":false},"mods":{"Mathe":{"on":false}},
             "quiet":{"on":true,"from":"22:00","to":"07:00"},
             "briefing":{"on":true,"time":"23:30"},
             "custom":[{"id":"night","title":"Nacht","time":"23:00","date":"2026-12-22","on":true}]}
        """.trimIndent()
        val doc = data(
            raw,
            events = listOf(
                event(id = "e1", date = "2026-12-22", start = 23 * 60 + 30, end = 23 * 60 + 59),
            ),
            todos = listOf(todo(id = "t1", title = "Heute", date = "2026-12-22")),
        )
        val now = at("2026-12-22", 20)

        val plan = ReminderLogic.buildPlan(doc, quietOnlySettings, now, berlin)

        val custom = plan.single { it.title == "Nacht" }
        assertEquals(at("2026-12-23", 7), custom.triggerAtMillis)
        val briefing = plan.filter { it.title == ReminderLogic.BRIEFING_TITLE }
            .single { it.text.startsWith("Dienstag, 22.12.2026") }
        assertEquals(at("2026-12-23", 7), briefing.triggerAtMillis)
        // Auch Erinnerungen vor Terminen in der Ruhezeit werden ans Ende verschoben.
        val eventReminder = EventReminder(id = "r1", before = 10, title = "Gleich", repeat = "once", on = true)
        val doc2 = data(raw, events = listOf(event(id = "e1", date = "2026-12-23", start = 7 * 60 + 5, end = 8 * 60, reminders = listOf(eventReminder))))
        val plan2 = ReminderLogic.buildPlan(doc2, quietOnlySettings, now, berlin)
        assertEquals(at("2026-12-23", 7), plan2.single { it.title == "Gleich" }.triggerAtMillis)
    }
}
