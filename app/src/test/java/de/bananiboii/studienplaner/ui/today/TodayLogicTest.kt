package de.bananiboii.studienplaner.ui.today

import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Note
import de.bananiboii.studienplaner.data.PlanColors
import de.bananiboii.studienplaner.data.Settings
import de.bananiboii.studienplaner.data.Subtask
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.data.UserData
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TodayLogicTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance(utc, Locale.GERMANY)
        cal.clear()
        cal.set(year, month - 1, day, hour, minute, 0)
        return cal.timeInMillis
    }

    private fun event(
        id: String,
        name: String = "Mathe",
        date: String = "2026-12-22",
        start: Int = 8 * 60,
        end: Int = 9 * 60,
        room: String? = "A1",
        cancelled: Boolean? = null,
    ) = Event(id = id, name = name, date = date, start = start, end = end, room = room, cancelled = cancelled)

    private fun task(
        id: String,
        title: String,
        type: String = "todo",
        date: String? = "2026-12-22",
        endDate: String? = null,
        time: String? = null,
        module: String? = null,
        done: Boolean = false,
    ) = Todo(
        id = id,
        title = title,
        type = type,
        module = module,
        date = date,
        endDate = endDate,
        time = time,
        done = done,
    )

    private fun todo(
        id: String,
        title: String,
        type: String = "todo",
        date: String? = "2026-12-22",
        endDate: String? = null,
        time: String? = null,
        module: String? = null,
        priority: String? = null,
        done: Boolean = false,
        doneAt: String? = null,
        subs: List<Subtask>? = null,
    ) = Todo(
        id = id,
        title = title,
        type = type,
        module = module,
        priority = priority,
        date = date,
        endDate = endDate,
        time = time,
        done = done,
        doneAt = doneAt,
        subs = subs,
    )

    private fun heroLineTexts(hero: DashHero): List<String> =
        hero.lines.map { line -> line.joinToString("") { it.text } }

    @Test
    fun overviewSortsTodayEventsAndHighlightsRunningEvent() {
        val now = millis(2026, 12, 22, 9, 45)
        val data = UserData(
            events = listOf(
                event("c", name = "Chemie", start = 11 * 60, end = 12 * 60, room = "C3"),
                event("a", name = "Mathe", start = 8 * 60, end = 9 * 60),
                event("other", name = "Morgen", date = "2026-12-23", start = 8 * 60, end = 9 * 60),
                event("b", name = "Physik", start = 9 * 60 + 30, end = 11 * 60, room = "B1"),
            ),
            modules = mapOf("Mathe" to Module(color = "#2dd4bf")),
        )

        val overview = TodayLogic.overview(data, now, utc)

        assertEquals("Dienstag, 22. Dezember 2026", overview.dateLabel)
        assertEquals(listOf("a", "b", "c"), overview.events.map { it.id })

        val a = overview.events[0]
        assertTrue(a.isPast)
        assertFalse(a.isNext)
        assertEquals("08:00–09:00", a.timeLabel)
        assertEquals(0xFF2DD4BFL, a.colorArgb)

        val b = overview.events[1]
        assertTrue(b.isNext)
        assertTrue(b.isNow)
        assertFalse(b.isPast)
        assertEquals("09:30–11:00", b.timeLabel)
        assertEquals("B1", b.room)
        assertEquals(0xFF64748BL, b.colorArgb)

        val c = overview.events[2]
        assertFalse(c.isNext)
        assertFalse(c.isNow)
        assertFalse(c.isPast)

        val next = overview.nextEvent!!
        assertEquals("b", next.id)
        assertEquals("Physik", next.title)
    }

    @Test
    fun cancelledEventIsNotHighlightedAndNextFutureEventIsNotNow() {
        val data = UserData(
            events = listOf(
                event("cancelled", start = 8 * 60, end = 9 * 60, cancelled = true),
                event("later", start = 9 * 60, end = 10 * 60),
            ),
        )
        val overview = TodayLogic.overview(data, millis(2026, 12, 22, 8, 0), utc)

        assertEquals(listOf("cancelled", "later"), overview.events.map { it.id })
        val cancelled = overview.events[0]
        assertTrue(cancelled.cancelled)
        assertFalse(cancelled.isNext)
        val later = overview.events[1]
        assertTrue(later.isNext)
        assertFalse(later.isNow)
        assertEquals("later", overview.nextEvent!!.id)
    }

    @Test
    fun emptyDayHasFriendlyEmptyResultAndDefaultGroupColors() {
        val overview = TodayLogic.overview(UserData(settings = Settings(plan = null)), millis(2026, 12, 22, 10, 0), utc)

        assertTrue(overview.events.isEmpty())
        assertNull(overview.nextEvent)
        assertFalse(overview.hasTasks)
        assertEquals(listOf(DueGroup.TODO, DueGroup.ABGABE, DueGroup.KLAUSUR), overview.taskSections.map { it.group })
        assertTrue(overview.taskSections.all { it.tasks.isEmpty() })
        assertEquals(0xFF60A5FAL, overview.taskSections[0].colorArgb)
        assertEquals(0xFFF59E0BL, overview.taskSections[1].colorArgb)
        assertEquals(0xFFF43F5EL, overview.taskSections[2].colorArgb)
    }

    @Test
    fun dueTasksAreFilteredGroupedAndSorted() {
        val data = UserData(
            modules = mapOf("Mathe" to Module(color = "#2dd4bf")),
            settings = Settings(plan = PlanColors(todo = "#112233", abgabe = "#445566", klausur = "#778899")),
            todos = listOf(
                task("t1", "Blatt", type = "todo", date = "2026-12-22", time = "23:59", module = "Mathe"),
                task("t2", "Projekt", type = "abgabe", date = "2026-12-23"),
                task("t3", "Klausur Mathe", type = "klausur", date = "2026-12-20", endDate = "2026-12-24"),
                task("t4", "Fertig", type = "todo", date = "2026-12-22", done = true),
                task("t5", "Alt", type = "todo", date = "2026-12-21"),
                task("t6", "Fern", type = "abgabe", date = "2027-01-06"),
                task("t7", "Ohne Datum", type = "todo", date = null),
                task("t8", "Grenze", type = "todo", date = "2027-01-05"),
                task("t9", "Unbekannt", type = "etwas", date = "2026-12-25"),
            ),
        )

        val overview = TodayLogic.overview(data, millis(2026, 12, 22, 10, 0), utc)

        assertTrue(overview.hasTasks)
        assertEquals(listOf("t1", "t4", "t9", "t8"), overview.taskSections[0].tasks.map { it.id })
        assertEquals(listOf("t2"), overview.taskSections[1].tasks.map { it.id })
        assertEquals(listOf("t3"), overview.taskSections[2].tasks.map { it.id })
        assertEquals(0xFF112233L, overview.taskSections[0].colorArgb)
        assertEquals(0xFF445566L, overview.taskSections[1].colorArgb)
        assertEquals(0xFF778899L, overview.taskSections[2].colorArgb)

        val first = overview.taskSections[0].tasks[0]
        assertEquals("Heute", first.dueLabel)
        assertEquals("23:59", first.time)
        assertEquals("Mathe", first.module)
        assertEquals(0xFF2DD4BFL, first.moduleColorArgb)
        assertEquals(DueGroup.TODO, first.group)
        assertFalse(first.done)

        val done = overview.taskSections[0].tasks[1]
        assertEquals("t4", done.id)
        assertTrue(done.done)
        assertEquals("Heute", done.dueLabel)

        assertEquals("Fr, 25.12.", overview.taskSections[0].tasks[2].dueLabel)
        assertEquals(DueGroup.TODO, overview.taskSections[0].tasks[2].group)
        assertFalse(overview.taskSections[0].tasks[2].done)
        assertEquals("Di, 05.01.", overview.taskSections[0].tasks[3].dueLabel)

        val abgabe = overview.taskSections[1].tasks.single()
        assertEquals("Morgen", abgabe.dueLabel)
        assertEquals(DueGroup.ABGABE, abgabe.group)

        val klausur = overview.taskSections[2].tasks.single()
        assertEquals("Do, 24.12.", klausur.dueLabel)
        assertEquals("2026-12-24", klausur.dueIso)
        assertEquals(DueGroup.KLAUSUR, klausur.group)
    }

    @Test
    fun durationTextFormatsLikeWeb() {
        assertEquals("0 Min", TodayLogic.durationText(-5))
        assertEquals("45 Min", TodayLogic.durationText(45))
        assertEquals("59 Min", TodayLogic.durationText(59))
        assertEquals("1 Std", TodayLogic.durationText(60))
        assertEquals("1 Std und 30 Min", TodayLogic.durationText(90))
        assertEquals("2 Std und 5 Min", TodayLogic.durationText(125))
    }

    @Test
    fun heroShowsRunningLectureGreetingCountersAndWeekTodo() {
        val data = UserData(
            events = listOf(
                event("a", name = "Mathe", start = 8 * 60, end = 9 * 60),
                event("b", name = "Physik", start = 9 * 60 + 30, end = 11 * 60),
                event("c", name = "Chemie", start = 11 * 60, end = 12 * 60),
            ),
            todos = listOf(
                task("t1", "Blatt", date = "2026-12-22"),
                task("t2", "Lernen", date = "2026-12-24"),
                task("t3", "Fertig", date = "2026-12-22", done = true),
                task("t4", "Ohne Datum", date = null),
            ),
        )
        val hero = TodayLogic.dashHero(data, millis(2026, 12, 22, 9, 45), utc)
        assertEquals("Dienstag, 22. Dezember", hero.dateLabel)
        assertEquals("Guten Morgen!", hero.hi)
        assertEquals("Du bist mitten in der Vorlesung.", hero.title)
        assertEquals(
            listOf(
                "Gerade dran: Physik.",
                "Als Nächstes: Chemie um 11:00.",
                "Vergiss nicht: Blatt heute (und 1 weitere diese Woche).",
            ),
            heroLineTexts(hero),
        )
        assertTrue(hero.lines[0][1].bold)
        assertEquals("Physik", hero.lines[0][1].text)
        assertTrue(hero.lines[2][1].bold)
        assertEquals(3, hero.eventsCount)
        assertEquals(2, hero.openCount)
        assertTrue(hero.hasProgress)
        assertEquals(1, hero.pastCount)
        assertEquals(3, hero.totalCount)
        assertEquals(33, hero.progressPct)
    }

    @Test
    fun heroShowsUpcomingLecturesOpenTasksAndGreetingByHour() {
        val events = listOf(
            event("a", name = "Mathe", start = 10 * 60 + 15, end = 11 * 60),
            event("b", name = "Physik", start = 12 * 60, end = 13 * 60),
            event("c", name = "Mathe", start = 13 * 60 + 15, end = 14 * 60),
        )
        val hero = TodayLogic.dashHero(UserData(events = events), millis(2026, 12, 22, 9, 45), utc)
        assertEquals("Noch 3 Vorlesungen, dann bist du durch.", hero.title)
        assertEquals(
            listOf("Als Nächstes: Mathe um 10:15.", "Es stehen noch 2 Module für heute an."),
            heroLineTexts(hero),
        )
        assertEquals(0, hero.pastCount)
        assertEquals(0, hero.progressPct)
        assertTrue(hero.hasProgress)

        val oneUpcoming = TodayLogic.dashHero(
            UserData(events = listOf(event("a", name = "Mathe", start = 10 * 60, end = 11 * 60))),
            millis(2026, 12, 22, 9, 45),
            utc,
        )
        assertEquals("Noch eine Vorlesung, dann bist du durch.", oneUpcoming.title)

        val openToday = TodayLogic.dashHero(
            UserData(todos = listOf(task("t", "Blatt", date = "2026-12-22"))),
            millis(2026, 12, 22, 9, 45),
            utc,
        )
        assertEquals("Heute ist nur noch etwas offen.", openToday.title)
        assertFalse(openToday.hasProgress)
        assertEquals(0, openToday.eventsCount)
        assertEquals(1, openToday.openCount)

        val free = TodayLogic.dashHero(UserData(), millis(2026, 12, 22, 9, 45), utc)
        assertEquals("Für heute fertig.", free.title)
        assertTrue(free.lines.isEmpty())
        assertEquals("Gute Nacht!", TodayLogic.dashHero(UserData(), millis(2026, 12, 22, 3, 0), utc).hi)
        assertEquals("Hallo!", TodayLogic.dashHero(UserData(), millis(2026, 12, 22, 12, 0), utc).hi)
        assertEquals("Guten Abend!", TodayLogic.dashHero(UserData(), millis(2026, 12, 22, 18, 0), utc).hi)
    }

    @Test
    fun heroCountsCancelledEventsForProgressButSkipsThemInTitleAndTasksUntilSunday() {
        val data = UserData(
            events = listOf(
                event("x", name = "Ausfall", date = "2026-12-23", start = 8 * 60, end = 9 * 60, cancelled = true),
                event("y", name = "Physik", date = "2026-12-23", start = 10 * 60, end = 11 * 60),
            ),
            todos = listOf(
                task("alt", "Überfällig", date = "2026-12-20"),
                task("sonntag", "Sonntag", date = "2026-12-27"),
                task("naechste", "Nächste Woche", date = "2026-12-28"),
                task("morgen", "Morgen", date = "2026-12-24"),
            ),
        )
        val hero = TodayLogic.dashHero(data, millis(2026, 12, 23, 9, 30), utc)
        assertEquals("Mittwoch, 23. Dezember", hero.dateLabel)
        assertEquals("Noch eine Vorlesung, dann bist du durch.", hero.title)
        // „Vergiss nicht“ nimmt nur offene Aufgaben von heute bis Sonntag (ohne überfällige und ohne nächste Woche).
        assertEquals(
            listOf(
                "Als Nächstes: Physik um 10:00.",
                "Vergiss nicht: Morgen am Donnerstag (und 1 weitere diese Woche).",
            ),
            heroLineTexts(hero),
        )
        // Zähler: alle offenen Einträge mit Datum bis Sonntag (überfällige eingeschlossen, ohne Datum nicht).
        assertEquals(3, hero.openCount)
        assertEquals(2, hero.eventsCount)
        assertEquals(1, hero.pastCount)
        assertEquals(50, hero.progressPct)

        // „Vergiss nicht“ nimmt nur offene Aufgaben von heute bis Sonntag, sortiert nach Datum.
        val withToday = data.copy(todos = data.todos + task("heute", "Heute", date = "2026-12-23"))
        val heroWithToday = TodayLogic.dashHero(withToday, millis(2026, 12, 23, 9, 30), utc)
        assertEquals(4, heroWithToday.openCount)
        assertEquals(
            "Vergiss nicht: Heute heute (und 2 weitere diese Woche).",
            heroLineTexts(heroWithToday).last(),
        )
    }

    @Test
    fun openTodosFilterSortAndMapLikeWeb() {
        val data = UserData(
            modules = mapOf("Mathe" to Module(color = "#2dd4bf")),
            todos = listOf(
                todo(
                    "t1",
                    "Blatt",
                    date = "2026-12-24",
                    priority = "niedrig",
                    time = "10:00",
                    module = "Mathe",
                    subs = listOf(Subtask(id = "s1", done = true), Subtask(id = "s2", done = false)),
                ),
                todo("t2", "Hoch", date = "2026-12-22", priority = "hoch"),
                todo("t3", "Projekt", type = "abgabe", date = "2026-12-22", endDate = "2026-12-24"),
                todo("t4", "Niedrig", date = "2026-12-22", priority = "niedrig"),
                todo("t5", "Fertig", date = "2026-12-22", done = true),
                todo("t6", "Naechste Woche", date = "2026-12-28"),
                todo("t7", "Ohne Datum", date = null),
                todo("t8", "Alt Klausur", type = "klausur", date = "2026-12-20"),
                todo("t9", "Klausur", type = "klausur", date = "2026-12-25"),
                todo("t10", "Etwas", type = "etwas", date = "2026-12-23"),
            ),
        )
        val open = TodayLogic.dashOpenTodos(data, "2026-12-22")
        assertEquals(listOf("t8", "t2", "t3", "t4", "t10", "t1", "t9"), open.map { it.id })
        val t8 = open.first { it.id == "t8" }
        assertEquals("Klausur", t8.typeLabel)
        assertEquals("20.12.2026", t8.dueLabel)
        assertTrue(t8.canCheck)
        val t2 = open.first { it.id == "t2" }
        assertEquals("hoch", t2.priority)
        assertEquals("To-Do", t2.typeLabel)
        assertNull(t2.subsText)
        assertNull(t2.time)
        val t3 = open.first { it.id == "t3" }
        assertEquals("Abgabe", t3.typeLabel)
        assertEquals("22.12.2026 – 24.12.2026", t3.dueLabel)
        assertEquals("mittel", t3.priority)
        val t1 = open.first { it.id == "t1" }
        assertEquals("1/2 Unterpunkte", t1.subsText)
        assertEquals("10:00", t1.time)
        assertEquals("Mathe", t1.module)
        assertEquals(0xFF2DD4BFL, t1.moduleColorArgb)
        assertEquals("niedrig", t1.priority)
        assertFalse(open.first { it.id == "t9" }.canCheck)
        assertEquals("To-Do", open.first { it.id == "t10" }.typeLabel)

        assertEquals(0, TodayLogic.dashOpenTodoOverflow(8))
        assertEquals(1, TodayLogic.dashOpenTodoOverflow(9))
        assertEquals(4, TodayLogic.dashOpenTodoOverflow(12))
    }

    @Test
    fun quickTodoBuildsWebFields() {
        val created = TodayLogic.quickTodo("  Blatt  ", "2026-12-22", "todo-1")
        assertEquals(
            Todo(
                id = "todo-1",
                title = "Blatt",
                type = "todo",
                priority = "mittel",
                date = "2026-12-22",
                time = "",
                duration = 60,
                done = false,
            ),
            created,
        )
        assertEquals("", TodayLogic.quickTodo("Ohne Datum", "", "todo-2").date)
    }

    @Test
    fun nextDeadlinesShowsAllOpenDeadlinesLikeWeb() {
        val todos = (1..5).map { i -> Todo(id = "k$i", title = "K$i", type = "klausur", date = "2027-01-0$i") }
        val list = TodayLogic.nextDeadlines(UserData(todos = todos), "2026-12-22")
        assertEquals(5, list.size)
        assertEquals(listOf("k1", "k2", "k3", "k4", "k5"), list.map { it.id })
    }

    @Test
    fun nextWorkdaySkipsWeekendOnlyWhenHidden() {
        val friday = millis(2026, 12, 25, 10, 0)
        assertEquals(DashNextDay("2026-12-28", "Montag"), TodayLogic.nextWorkday(friday, weekendVisible = false, timeZone = utc))
        assertEquals(DashNextDay("2026-12-26", "Samstag"), TodayLogic.nextWorkday(friday, weekendVisible = true, timeZone = utc))
        val saturday = millis(2026, 12, 26, 10, 0)
        assertEquals(DashNextDay("2026-12-28", "Montag"), TodayLogic.nextWorkday(saturday, weekendVisible = false, timeZone = utc))
        assertEquals(DashNextDay("2026-12-27", "Sonntag"), TodayLogic.nextWorkday(saturday, weekendVisible = true, timeZone = utc))
    }

    @Test
    fun reviewCoversRangesAndSectionsLikeWeb() {
        val data = UserData(
            modules = mapOf(
                "Mathe" to Module(
                    notes = listOf(
                        Note(id = "n1", date = "2026-12-22", done = "Ableitung", todo = "Üben"),
                        Note(id = "n2", date = "2026-11-01", done = "Alt"),
                    ),
                ),
            ),
            todos = listOf(
                todo("d1", "Heute erledigt", done = true, doneAt = "2026-12-24"),
                todo("d2", "Montag erledigt", done = true, date = "2026-12-21"),
                todo("d3", "Letzte Woche", type = "etwas", done = true, doneAt = "2026-12-20"),
                todo("d4", "Alt", done = true, date = "2026-10-01"),
                todo("offen", "Offen", date = "2026-12-24"),
            ),
            events = listOf(
                event("e1", name = "Mathe", date = "2026-12-24", start = 600, end = 660, room = "A1"),
                event("e2", name = "Physik", date = "2026-12-21", start = 480, end = 540, room = null),
                event("e3", name = "Chemie", date = "2026-10-05", start = 480, end = 540, room = null),
            ),
        )
        val week = TodayLogic.review(data, "woche", "2026-12-24")
        assertEquals(listOf("d1", "d2"), week.done.map { it.id })
        assertEquals("To-Do", week.done[0].typeLabel)
        assertEquals("24.12.2026", week.done[0].dateLabel)
        assertEquals(listOf("Ableitung"), week.notes.map { it.text })
        assertEquals("Mathe", week.notes[0].module)
        assertEquals("22.12.2026", week.notes[0].dateLabel)
        assertEquals("Üben", week.notes[0].todo)
        assertEquals(listOf("e1", "e2"), week.events.map { it.id })
        assertEquals("10:00", week.events[0].timeLabel)
        assertEquals("A1", week.events[0].room)
        assertNull(week.events[1].room)

        val fourWeeks = TodayLogic.review(data, "4wochen", "2026-12-24")
        assertEquals(listOf("d1", "d2", "d3"), fourWeeks.done.map { it.id })
        assertEquals("Aufgabe", fourWeeks.done[2].typeLabel)
        assertEquals(listOf("Ableitung"), fourWeeks.notes.map { it.text })
        assertEquals(listOf("e1", "e2"), fourWeeks.events.map { it.id })

        val all = TodayLogic.review(data, "alles", "2026-12-24")
        assertEquals(listOf("d1", "d2", "d3", "d4"), all.done.map { it.id })
        assertEquals(listOf("Ableitung", "Alt"), all.notes.map { it.text })
        assertEquals(listOf("e1", "e2", "e3"), all.events.map { it.id })
    }
}
