package de.bananiboii.studienplaner.ui.today

import de.bananiboii.studienplaner.data.Card
import de.bananiboii.studienplaner.data.DashCardLayout
import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Note
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.data.Topic
import de.bananiboii.studienplaner.data.UserData
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DashOrderTest {

    private val defaultSections = listOf("now", "events", "plan", "tasks", "count", "next", "ready", "coach", "more")

    @Test
    fun defaultOrderFollowsWebMobileSectionsPlusEvents() {
        assertEquals(
            listOf("now", "plan", "tasks", "count", "next", "ready", "coach", "more"),
            TodayLogic.DASH_SECTIONS.filter { it != "events" },
        )
        assertEquals(defaultSections, TodayLogic.dashSectionOrder(emptyList()))
    }

    @Test
    fun savedOrderKeepsKnownSectionsAndAppendsMissingOnes() {
        assertEquals(
            listOf("tasks", "now", "events", "plan", "count", "next", "ready", "coach", "more"),
            TodayLogic.dashSectionOrder(listOf("tasks", "unbekannt", "tasks", "now")),
        )
        assertEquals(
            listOf("events", "now", "plan", "tasks", "count", "next", "ready", "coach", "more"),
            TodayLogic.dashSectionOrder(listOf("events")),
        )
    }

    @Test
    fun webTodoSectionIsMappedToTasks() {
        assertEquals(
            listOf("tasks", "now", "events", "plan", "count", "next", "ready", "coach", "more"),
            TodayLogic.dashSectionOrder(listOf("todo", "now")),
        )
        val layouts = mapOf("todo" to DashCardLayout(c = 1, r = 1, w = 6, h = 12))
        val cards = TodayLogic.dashLayout(UserData(), listOf("now", "plan", "todo", "count", "next", "ready", "coach", "more"), layouts)
        assertEquals("tasks", cards[2].id)
        assertEquals(6, cards[2].w)
        assertEquals(12, cards[2].h)
        assertEquals(listOf("now", "plan", "tasks", "count", "next", "ready", "coach", "more", "events"), cards.map { it.id })
    }

    @Test
    fun oldSavedOrderWithoutWidthsKeepsWorking() {
        val cards = TodayLogic.dashLayout(UserData(), listOf("tasks", "unbekannt", "tasks", "now"), emptyMap())
        assertEquals(listOf("tasks", "now") + defaultSections.filter { it != "tasks" && it != "now" }, cards.map { it.id })
        assertTrue(cards.all { it.w == 12 })
        assertEquals(8, cards.first { it.id == "count" }.h)
        assertEquals(10, cards.last().h)
    }

    @Test
    fun savedWidthsFromLayoutsDashAreUsed() {
        val layouts = mapOf(
            "now" to DashCardLayout(c = 1, r = 1, w = 7, h = 4),
            "events" to DashCardLayout(c = 8, r = 1, w = 5, h = 8),
        )
        val cards = TodayLogic.dashLayout(UserData(), listOf("now", "events", "tasks"), layouts)
        assertEquals(listOf("now", "events", "tasks", "plan", "count", "next", "ready", "coach", "more"), cards.map { it.id })
        assertEquals(7, cards[0].w)
        assertEquals(5, cards[1].w)
        assertEquals(1, cards[0].r)
        assertEquals(1, cards[0].c)
        assertEquals(8, cards[1].c)
        assertEquals(9, cards[2].r)
        assertEquals(12, cards[2].w)
        assertEquals("plan", cards[3].id)
        assertEquals(19, cards[3].r)
        assertEquals(12, cards[3].w)
        assertEquals("count", cards[4].id)
        assertEquals(39, cards[4].r)
        assertEquals(1, cards[4].c)
        assertEquals("next", cards[5].id)
        assertEquals(47, cards[5].r)
        assertEquals(12, cards[5].w)
    }

    @Test
    fun webLayoutWithoutOrderSortsByRowAndColumn() {
        val layouts = mapOf(
            "tasks" to DashCardLayout(c = 1, r = 2, w = 12, h = 4),
            "events" to DashCardLayout(c = 1, r = 1, w = 12, h = 4),
        )
        val cards = TodayLogic.dashLayout(UserData(), emptyList(), layouts)
        assertEquals(listOf("events", "tasks", "now", "plan", "count", "next", "ready", "coach", "more"), cards.map { it.id })
    }

    @Test
    fun placementUsesTwelveColumns() {
        val placed = TodayLogic.placeDashCards(
            listOf(
                DashCardSpec(id = "a", w = 7, h = 4),
                DashCardSpec(id = "b", w = 5, h = 4),
                DashCardSpec(id = "c", w = 12, h = 4),
                DashCardSpec(id = "d", w = 6, h = 2),
                DashCardSpec(id = "e", w = 6, h = 2),
            ),
        )
        assertEquals(listOf(1, 8, 1, 1, 7), placed.map { it.c })
        assertEquals(listOf(1, 1, 5, 9, 9), placed.map { it.r })
        assertEquals(listOf(7, 5, 12, 6, 6), placed.map { it.w })
    }

    @Test
    fun widthsAreClampedToOneToTwelve() {
        assertEquals(1, TodayLogic.clampDashWidth(0))
        assertEquals(1, TodayLogic.clampDashWidth(-3))
        assertEquals(12, TodayLogic.clampDashWidth(99))
        assertEquals(9, TodayLogic.clampDashWidth(9))
    }

    @Test
    fun countdownAndWebSectionsAreVisibleAndOnlyOptionalOnesAreAddable() {
        val hidden = TodayLogic.dashLayout(UserData(), emptyList(), emptyMap())
        assertEquals(defaultSections, hidden.map { it.id })
        // Auch eine gespeicherte Reihenfolge ohne Countdown blendet die Karte nicht aus (wie Web am Handy).
        val withoutCount = TodayLogic.dashLayout(UserData(), listOf("events", "now", "tasks"), emptyMap())
        assertTrue(withoutCount.any { it.id == "count" })
        val addable = listOf("mensa", "rueck", "links")
        for (id in addable) {
            val shown = TodayLogic.dashLayout(UserData(), listOf(id), emptyMap())
            assertTrue(shown.any { it.id == id })
            val hiddenByDefault = TodayLogic.dashLayout(UserData(), emptyList(), emptyMap())
            assertFalse(hiddenByDefault.any { it.id == id })
        }
        assertEquals(addable, TodayLogic.DASH_ADDABLE_SECTIONS)
        assertEquals(false, "count" in TodayLogic.DASH_ADDABLE_SECTIONS)
        assertEquals(8, TodayLogic.defaultDashHeight("count"))
        assertEquals(12, TodayLogic.defaultDashHeight("ready"))
        assertEquals(8, TodayLogic.defaultDashHeight("mensa"))
        assertEquals(8, TodayLogic.defaultDashHeight("rueck"))
    }

    @Test
    fun cockpitComputesReadinessAndWeekLoadLikeWeb() {
        val data = UserData(
            modules = mapOf(
                "Mathe" to Module(
                    color = "#3b82f6",
                    topics = listOf(
                        Topic(id = "t1", title = "Ableitung", stand = "fertig"),
                        Topic(id = "t2", title = "Integral", stand = "offen"),
                    ),
                    notes = listOf(Note(id = "n1", date = "2026-12-20", unklar = "Lücke 1\nLücke 2")),
                ),
            ),
            todos = listOf(
                Todo(id = "k", title = "Klausur", type = "klausur", module = "Mathe", date = "2026-12-24"),
                Todo(id = "a1", title = "Lernen", type = "todo", date = "2026-12-22", time = "10:00", duration = 90),
                Todo(id = "a2", title = "Üben", type = "todo", date = "2026-12-22", time = "12:00"),
            ),
            events = listOf(Event(id = "e1", name = "Mathe", date = "2026-12-22", start = 480, end = 600)),
        )
        val cockpit = TodayLogic.cockpit(data, "2026-12-22")
        assertNotNull(cockpit)
        cockpit!!
        assertEquals(1, cockpit.ready.size)
        val item = cockpit.ready[0]
        assertEquals("Mathe", item.name)
        assertEquals(43, item.score)
        assertEquals("kritisch", item.status)
        assertEquals(2, item.days)
        assertEquals("1 Thema durchgehen", item.next)
        assertEquals(43, cockpit.avg)
        assertEquals(7, cockpit.load.size)
        assertEquals(4.5f, cockpit.load[0].hours, 0.001f)
        assertFalse(cockpit.load[0].warn)
        assertEquals(1, cockpit.load[2].exams)
        assertTrue(cockpit.load[2].warn)
        assertEquals("2026-12-24", cockpit.warn.single().dateIso)
        assertNull(TodayLogic.cockpit(UserData(), "2026-12-22"))
    }

    @Test
    fun weekReviewCountsFromMondayAndKeepsLastFourDone() {
        val data = UserData(
            modules = mapOf(
                "Mathe" to Module(
                    notes = listOf(
                        Note(id = "n1", date = "2026-12-21"),
                        Note(id = "n2", date = "2026-12-20"),
                    ),
                ),
            ),
            todos = listOf(
                Todo(id = "d1", title = "Erledigt 1", done = true, doneAt = "2026-12-22"),
                Todo(id = "d2", title = "Erledigt 2", done = true, date = "2026-12-23"),
                Todo(id = "old", title = "Alt", done = true, date = "2026-12-20"),
                Todo(id = "open", title = "Offen", date = "2026-12-24"),
            ),
            events = listOf(
                Event(id = "e1", name = "Mathe", date = "2026-12-24", start = 480, end = 600),
                Event(id = "e2", name = "Alt", date = "2026-12-19", start = 480, end = 600),
            ),
        )
        val review = TodayLogic.weekReview(data, "2026-12-24")
        assertEquals(2, review.doneCount)
        assertEquals(1, review.notesCount)
        assertEquals(1, review.eventsCount)
        assertEquals(listOf("Erledigt 2", "Erledigt 1"), review.done.map { it.title })
    }

    @Test
    fun customCardsAppearInGrid() {
        val data = UserData(cards = listOf(Card(id = "c1", title = "Moodle", url = "https://moodle.example")))
        val cards = TodayLogic.dashLayout(data, listOf("now", "events", "tasks"), emptyMap())
        assertEquals(
            listOf("now", "events", "tasks", "plan", "count", "next", "ready", "coach", "more", "card-c1"),
            cards.map { it.id },
        )
        assertEquals(12, cards.last().w)
        assertEquals("card-c1", TodayLogic.customCardId("c1"))
        assertTrue(TodayLogic.isCustomCardId("card-c1"))
        assertFalse(TodayLogic.isCustomCardId("now"))
    }

    @Test
    fun nextDeadlinesListsOnlyOpenExamsAndSubmissionsFromToday() {
        val data = UserData(
            todos = listOf(
                Todo(id = "a", title = "Abgabe 1", type = "abgabe", date = "2026-12-24"),
                Todo(id = "k", title = "Klausur", type = "klausur", date = "2026-12-22", time = "10:00"),
                Todo(id = "old", title = "Alt", type = "klausur", date = "2026-12-21"),
                Todo(id = "done", title = "Fertig", type = "klausur", date = "2026-12-23", done = true),
                Todo(id = "t", title = "To-Do", type = "todo", date = "2026-12-22"),
                Todo(id = "nodate", title = "Ohne Datum", type = "klausur"),
            ),
        )
        val list = TodayLogic.nextDeadlines(data, "2026-12-22")
        assertEquals(listOf("k", "a"), list.map { it.id })
        assertEquals(0, list[0].days)
        assertEquals("Heute", list[0].big)
        assertEquals("22.12.2026", list[0].dateLabel)
        assertEquals(DueGroup.KLAUSUR, list[0].group)
        assertEquals(2, list[1].days)
        assertEquals("2", list[1].big)
        assertEquals(DueGroup.ABGABE, list[1].group)
        assertEquals("24.12.2026", list[1].dateLabel)
    }

    @Test
    fun countdownGroupsTakeNextThreeOpenEntries() {
        val data = UserData(
            todos = listOf(
                Todo(id = "t1", title = "T1", type = "todo", date = "2026-12-22"),
                Todo(id = "t2", title = "T2", type = "todo", date = "2026-12-23"),
                Todo(id = "t3", title = "T3", type = "todo", date = "2026-12-24"),
                Todo(id = "t4", title = "T4", type = "todo", date = "2026-12-25"),
                Todo(id = "t5", title = "T5 ohne Datum", type = "todo"),
                Todo(id = "told", title = "Alt", type = "todo", date = "2026-12-20"),
                Todo(id = "tdone", title = "Fertig", type = "todo", date = "2026-12-22", done = true),
                Todo(id = "k1", title = "K1", type = "klausur", date = "2026-12-22"),
            ),
        )
        val groups = TodayLogic.countdownGroups(data, "2026-12-22")
        assertEquals(listOf(DueGroup.TODO, DueGroup.ABGABE, DueGroup.KLAUSUR), groups.map { it.group })
        assertEquals(listOf("t1", "t2", "t3"), groups[0].items.map { it.id })
        assertTrue(groups[1].items.isEmpty())
        assertEquals(listOf("k1"), groups[2].items.map { it.id })
        assertEquals(0, groups[0].items[0].days)
        assertTrue(groups[0].items[0].hasDate)

        val withNoDate = TodayLogic.countdownGroups(
            UserData(
                todos = listOf(
                    Todo(id = "n", title = "Ohne", type = "todo"),
                    Todo(id = "d", title = "Mit", type = "todo", date = "2026-12-23"),
                ),
            ),
            "2026-12-22",
        )
        assertEquals(listOf("d", "n"), withNoDate[0].items.map { it.id })
        assertEquals(null, withNoDate[0].items[1].days)
        assertFalse(withNoDate[0].items[1].hasDate)
    }
}
