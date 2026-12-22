package de.bananiboii.studienplaner.ui.coach

import de.bananiboii.studienplaner.data.Card
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Note
import de.bananiboii.studienplaner.data.NoteGap
import de.bananiboii.studienplaner.data.Settings
import de.bananiboii.studienplaner.data.Topic
import de.bananiboii.studienplaner.data.TopicGap
import de.bananiboii.studienplaner.data.TopicQuote
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.modules.GapSource
import de.bananiboii.studienplaner.ui.week.WeekLogic
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoachLogicTest {
    @Test
    fun overviewGroupsDueCardsBySubjectWithCounts() {
        val modules = mapOf(
            "Mathe" to Module(color = "#2dd4bf"),
            "Physik" to Module(color = "#f59e0b"),
        )
        val data = UserData(
            modules = modules,
            cards = listOf(
                Card(id = "c1", title = "Vektorräume", module = "Mathe", nextReview = "2026-12-22"),
                Card(id = "c2", title = "Basiswechsel", module = "Mathe"),
                Card(id = "c3", title = "Mechanik", module = "Physik", nextReview = "2026-12-23"),
                Card(id = "c4", title = "Optik", module = "Physik", nextReview = "2026-12-21"),
                Card(id = "c5", title = "Moodle-Link", color = "#f59e0b"),
            ),
        )

        val overview = CoachLogic.overview(data, "2026-12-22")

        assertEquals(4, overview.dueCardCount)
        assertEquals(listOf("Mathe", "Physik", null), overview.cardGroups.map { it.module })
        assertEquals(listOf(2, 1, 1), overview.cardGroups.map { it.cards.size })
        assertEquals(listOf("Basiswechsel", "Vektorräume"), overview.cardGroups[0].cards.map { it.title })
        assertEquals(listOf("Optik"), overview.cardGroups[1].cards.map { it.title })
        assertEquals(WeekLogic.parseColorArgb("#2dd4bf"), overview.cardGroups[0].colorArgb)
        assertEquals(WeekLogic.parseColorArgb("#f59e0b"), overview.cardGroups[2].cards.single().colorArgb)
        assertEquals(0, overview.gapCount)
    }

    @Test
    fun isDueChecksMissingPastTodayAndFutureDates() {
        assertTrue(CoachLogic.isDue(null, "2026-12-22"))
        assertTrue(CoachLogic.isDue("", "2026-12-22"))
        assertTrue(CoachLogic.isDue("kein-datum", "2026-12-22"))
        assertTrue(CoachLogic.isDue("2026-12-21", "2026-12-22"))
        assertTrue(CoachLogic.isDue("2026-12-22", "2026-12-22"))
        assertFalse(CoachLogic.isDue("2026-12-23", "2026-12-22"))
    }

    @Test
    fun knownAdvancesStagesAndSetsNextReview() {
        val extras = JsonObject(mapOf("extra" to JsonPrimitive("keep")))
        var data = UserData(
            cards = listOf(
                Card(
                    id = "c1",
                    title = "Karte",
                    url = "https://example.org",
                    note = "Notiz",
                    color = "#2dd4bf",
                    module = "Mathe",
                    extras = extras,
                ),
            ),
            updatedAt = 1L,
        )

        data = CoachLogic.reviewCard(data, "c1", CardReviewResult.KNOWN, "2026-12-22", 1000L)
        var card = data.cards.single()
        assertEquals("2026-12-25", card.nextReview)
        assertEquals(3, card.wdhIv)
        assertEquals(1000L, data.updatedAt)
        assertEquals(extras, card.extras)
        assertEquals("Mathe", card.module)
        assertEquals("https://example.org", card.url)
        assertEquals("Notiz", card.note)

        data = CoachLogic.reviewCard(data, "c1", CardReviewResult.KNOWN, "2026-12-25", 2000L)
        card = data.cards.single()
        assertEquals("2027-01-01", card.nextReview)
        assertEquals(7, card.wdhIv)

        data = CoachLogic.reviewCard(data, "c1", CardReviewResult.KNOWN, "2027-01-01", 3000L)
        card = data.cards.single()
        assertEquals("2027-01-22", card.nextReview)
        assertEquals(21, card.wdhIv)

        data = CoachLogic.reviewCard(data, "c1", CardReviewResult.KNOWN, "2027-01-22", 4000L)
        card = data.cards.single()
        assertEquals("2027-02-12", card.nextReview)
        assertEquals(21, card.wdhIv)
    }

    @Test
    fun againSetsOneDayAndNextKnownStartsAtThreeDays() {
        var data = UserData(
            cards = listOf(Card(id = "c1", title = "Karte", wdhIv = 21, nextReview = "2026-12-22")),
        )

        data = CoachLogic.reviewCard(data, "c1", CardReviewResult.AGAIN, "2026-12-22", 1000L)
        var card = data.cards.single()
        assertEquals("2026-12-23", card.nextReview)
        assertEquals(1, card.wdhIv)
        assertFalse(CoachLogic.isDue(card.nextReview, "2026-12-22"))

        data = CoachLogic.reviewCard(data, "c1", CardReviewResult.KNOWN, "2026-12-23", 2000L)
        card = data.cards.single()
        assertEquals("2026-12-26", card.nextReview)
        assertEquals(3, card.wdhIv)
    }

    @Test
    fun reviewKeepsUnknownIdAndDoesNotChangeOtherCards() {
        val other = Card(id = "c2", title = "Andere", nextReview = "2026-12-22")
        val data = UserData(cards = listOf(Card(id = "c1", title = "Karte"), other))

        val unchanged = CoachLogic.reviewCard(data, "fehlt", CardReviewResult.KNOWN, "2026-12-22", 1000L)
        assertEquals(data, unchanged)

        val changed = CoachLogic.reviewCard(data, "c1", CardReviewResult.KNOWN, "2026-12-22", 1000L)
        assertEquals(other, changed.cards.first { it.id == "c2" })
        assertEquals(2, changed.cards.size)
    }

    @Test
    fun overviewListsOpenGapsPerSubjectAndSkipsDoneOnes() {
        val data = UserData(
            modules = mapOf(
                "Mathe" to Module(
                    color = "#2dd4bf",
                    luecken = listOf(
                        TopicGap(id = "mg1", text = "Modullücke", done = false),
                        TopicGap(id = "mg2", text = "Erledigt", done = true),
                    ),
                    topics = listOf(
                        Topic(
                            id = "t1",
                            title = "Vektorräume",
                            luecken = listOf(
                                TopicGap(id = "tg1", text = "Basiswechsel", done = false),
                                TopicGap(id = "tg2", text = "Fertig", done = true),
                            ),
                        ),
                    ),
                    notes = listOf(
                        Note(
                            id = "n1",
                            date = "2026-12-22",
                            unklar = "Alt",
                            unklarList = listOf(
                                NoteGap(id = "ng1", text = "Lücke Notiz", done = false),
                                NoteGap(id = "ng2", text = "Erledigt", done = true),
                            ),
                        ),
                    ),
                ),
                "Physik" to Module(color = "#f59e0b"),
            ),
        )

        val overview = CoachLogic.overview(data, "2026-12-22")

        assertEquals(0, overview.dueCardCount)
        assertEquals(3, overview.gapCount)
        assertFalse(overview.isEmpty)
        val group = overview.gapGroups.single()
        assertEquals("Mathe", group.module)
        assertEquals(listOf("Modullücke", "Basiswechsel", "Lücke Notiz"), group.gaps.map { it.text })
        assertEquals(
            listOf(GapSource.MODULE, GapSource.TOPIC, GapSource.NOTE),
            group.gaps.map { it.sourceType },
        )
        assertEquals("Vektorräume", group.gaps[1].sourceTitle)
        assertEquals("22.12.2026", group.gaps[2].sourceTitle)
    }

    @Test
    fun emptyOverviewAndDateHelpers() {
        val overview = CoachLogic.overview(UserData(), "2026-12-22")
        assertTrue(overview.isEmpty)
        assertEquals(0, overview.dueCardCount)
        assertEquals(0, overview.gapCount)

        assertEquals("2026-12-31", CoachLogic.addDaysIso("2026-12-22", 9))
        assertEquals("2027-01-01", CoachLogic.addDaysIso("2026-12-25", 7))
        assertEquals("2024-02-29", CoachLogic.normalizeIsoDate("2024-02-29"))
        assertEquals(null, CoachLogic.normalizeIsoDate("2026-02-30"))
        assertNotNull(CoachLogic.addDaysIso("2026-12-22", 1))
    }

    @Test
    fun reviewCardCountsLearnUnitForCardModuleAndKeepsSixtyDays() {
        val start = CoachLogic.addDaysIso("2026-12-22", -60)!!
        val log = LinkedHashMap<String, Int>()
        var day = start
        repeat(60) {
            log[day] = 1
            day = CoachLogic.addDaysIso(day, 1)!!
        }
        assertEquals("2026-12-22", day)
        val data = UserData(
            modules = mapOf(
                "Mathe" to Module(color = "#2dd4bf", lernLog = log),
                "Physik" to Module(color = "#f59e0b", lernLog = mapOf("2026-12-22" to 2)),
            ),
            cards = listOf(
                Card(id = "c1", title = "Karte", module = "Mathe", nextReview = "2026-12-22"),
                Card(id = "c2", title = "Ohne Fach", nextReview = "2026-12-22"),
                Card(id = "c3", title = "Unbekanntes Fach", module = "Chemie", nextReview = "2026-12-22"),
            ),
        )

        var reviewed = CoachLogic.reviewCard(data, "c1", CardReviewResult.KNOWN, "2026-12-22", 1000L)
        val matheLog = reviewed.modules.getValue("Mathe").lernLog!!
        assertEquals(60, matheLog.size)
        assertEquals(1, matheLog["2026-12-22"])
        assertEquals(1, matheLog["2026-10-24"])
        assertEquals(null, matheLog[start])
        assertEquals(mapOf("2026-12-22" to 2), reviewed.modules.getValue("Physik").lernLog)
        assertEquals("2026-12-25", reviewed.cards.first { it.id == "c1" }.nextReview)
        assertEquals(3, reviewed.cards.first { it.id == "c1" }.wdhIv)

        reviewed = CoachLogic.reviewCard(reviewed, "c1", CardReviewResult.AGAIN, "2026-12-22", 2000L)
        assertEquals(2, reviewed.modules.getValue("Mathe").lernLog!!["2026-12-22"])
        assertEquals(1, reviewed.modules.getValue("Mathe").lernLog!!["2026-10-24"])

        val noModule = CoachLogic.reviewCard(reviewed, "c2", CardReviewResult.KNOWN, "2026-12-22", 3000L)
        assertEquals(reviewed.modules, noModule.modules)
        val unknownModule = CoachLogic.reviewCard(reviewed, "c3", CardReviewResult.KNOWN, "2026-12-22", 3000L)
        assertEquals(reviewed.modules, unknownModule.modules)
        assertEquals(3, unknownModule.cards.first { it.id == "c3" }.wdhIv)

        val fresh = CoachLogic.reviewCard(
            UserData(
                modules = mapOf("Mathe" to Module(color = "#2dd4bf")),
                cards = listOf(Card(id = "c1", module = "Mathe")),
            ),
            "c1",
            CardReviewResult.AGAIN,
            "2026-12-22",
            1000L,
        )
        assertEquals(mapOf("2026-12-22" to 1), fresh.modules.getValue("Mathe").lernLog)
    }

    @Test
    fun practiceQueueOrdersDueCardsWithQuestionAndAnswer() {
        val data = UserData(
            modules = mapOf("Mathe" to Module(color = "#2dd4bf")),
            cards = listOf(
                Card(
                    id = "c1",
                    title = " Vektorräume ",
                    note = " Definition ",
                    url = "https://example.org/v",
                    module = "Mathe",
                    nextReview = "2026-12-22",
                ),
                Card(id = "c2", title = "Basiswechsel", module = "Mathe"),
                Card(id = "c3", title = "Später", module = "Mathe", nextReview = "2026-12-23"),
                Card(id = "c4", title = "Ohne Fach", note = "Antwort", color = "#f59e0b"),
            ),
        )

        val queue = CoachLogic.practiceQueue(data, "2026-12-22")
        assertEquals(listOf("c2", "c1", "c4"), queue.map { it.id })
        assertEquals("Vektorräume", queue[1].question)
        assertEquals("Definition", queue[1].answer)
        assertEquals("https://example.org/v", queue[1].url)
        assertEquals("Mathe", queue[1].module)
        assertEquals(WeekLogic.parseColorArgb("#2dd4bf"), queue[1].colorArgb)
        assertEquals(null, queue[0].answer)
        assertEquals(null, queue[2].module)

        val again = CoachLogic.reviewCard(data, "c1", CardReviewResult.AGAIN, "2026-12-22", 1000L)
        assertFalse(CoachLogic.isDue(again.cards.first { it.id == "c1" }.nextReview, "2026-12-22"))
        assertEquals("Vektorräume", CoachLogic.practiceCard(again, "c1")?.question)
        assertEquals("Definition", CoachLogic.practiceCard(again, "c1")?.answer)
        assertEquals(null, CoachLogic.practiceCard(again, "fehlt"))
    }

    @Test
    fun topicModulesShowProgressStatusAndConfidence() {
        val data = UserData(
            modules = mapOf(
                "Mathe" to Module(
                    color = "#2dd4bf",
                    topics = listOf(
                        Topic(
                            id = "t1",
                            title = "Vektorräume",
                            stand = "fertig",
                            sicher = "sicher",
                            nextReview = "2026-12-25",
                            quote = TopicQuote(r = 4, g = 5),
                            luecken = listOf(
                                TopicGap(id = "g1", text = "Basiswechsel", done = false),
                                TopicGap(id = "g2", text = "Erledigt", done = true),
                            ),
                        ),
                        Topic(
                            id = "t2",
                            title = "Basiswechsel",
                            stand = "dran",
                            sicher = "wackelig",
                            nextReview = "2026-12-22",
                            quote = TopicQuote(r = 1, g = 0),
                        ),
                        Topic(id = "t3", title = "Lineare Abbildungen", stand = "offen", sicher = "üben"),
                        Topic(id = "t4", title = " Ohne Stand ", nextReview = "kein-datum"),
                    ),
                ),
                "Physik" to Module(
                    color = "#f59e0b",
                    topics = listOf(Topic(id = "p1", title = "Mechanik", stand = " Fertig ", sicher = "SICHER")),
                ),
                "Alt" to Module(archived = true, topics = listOf(Topic(id = "a1", title = "Alt"))),
                "Leer" to Module(color = "#60a5fa"),
            ),
        )

        val modules = CoachLogic.topicModules(data, "2026-12-22")
        assertEquals(listOf("Mathe", "Physik"), modules.map { it.module })
        val mathe = modules[0]
        assertEquals(1, mathe.doneCount)
        assertEquals(4, mathe.totalCount)
        assertEquals(0.25, mathe.progress.toDouble(), 0.0001)
        assertEquals(1, mathe.secureCount)
        assertEquals(1, mathe.wobblyCount)
        assertEquals(1, mathe.practiceCount)
        assertEquals(WeekLogic.parseColorArgb("#2dd4bf"), mathe.colorArgb)
        val topics = mathe.topics
        assertEquals(CoachTopicState.DONE, topics[0].state)
        assertEquals(CoachConfidence.SECURE, topics[0].confidence)
        assertEquals(3, topics[0].dueInDays)
        assertEquals(4, topics[0].quoteRight)
        assertEquals(5, topics[0].quoteTotal)
        assertEquals(1, topics[0].openGapCount)
        assertEquals(CoachTopicState.IN_PROGRESS, topics[1].state)
        assertEquals(CoachConfidence.WOBBLY, topics[1].confidence)
        assertEquals(0, topics[1].dueInDays)
        assertEquals(null, topics[1].quoteRight)
        assertEquals(null, topics[1].quoteTotal)
        assertEquals(CoachTopicState.OPEN, topics[2].state)
        assertEquals(CoachConfidence.PRACTICE, topics[2].confidence)
        assertEquals(null, topics[2].dueInDays)
        assertEquals(CoachTopicState.OPEN, topics[3].state)
        assertEquals(null, topics[3].confidence)
        assertEquals(null, topics[3].dueInDays)
        assertEquals("Ohne Stand", topics[3].title)
        val physik = modules[1]
        assertEquals(1, physik.doneCount)
        assertEquals(1, physik.totalCount)
        assertEquals(1.0, physik.progress.toDouble(), 0.0001)
        assertEquals(CoachConfidence.SECURE, physik.topics.single().confidence)
        assertTrue(CoachLogic.topicModules(UserData(), "2026-12-22").isEmpty())
    }

    @Test
    fun statsBuildsHistoryStreakQuotesAndDueCards() {
        val repeatDates = JsonObject(
            mapOf(
                "wiederholt" to JsonArray(
                    listOf(JsonPrimitive("2026-12-21"), JsonPrimitive("2026-12-20"), JsonPrimitive("2026-12-22")),
                ),
            ),
        )
        val otherRepeat = JsonObject(
            mapOf(
                "wiederholt" to JsonArray(listOf(JsonPrimitive("2026-12-18"), JsonPrimitive("2026-12-01"))),
            ),
        )
        val data = UserData(
            modules = mapOf(
                "Mathe" to Module(
                    color = "#2dd4bf",
                    lernLog = mapOf(
                        "2026-12-22" to 2,
                        "2026-12-21" to 1,
                        "2026-12-20" to 1,
                        "2026-12-18" to 3,
                        "2026-12-09" to 1,
                        "2026-12-08" to 5,
                        "2026-12-17" to 0,
                    ),
                    notes = listOf(
                        Note(id = "n1", date = "2026-12-20", checked = true, checkedAt = "2026-12-22"),
                        Note(id = "n2", date = "2026-12-19", checked = true),
                        Note(id = "n3", date = "2026-12-22", checked = false),
                        Note(id = "n4", date = "2026-12-22", checked = true, checkedAt = "", extras = repeatDates),
                    ),
                    topics = listOf(
                        Topic(id = "t1", quote = TopicQuote(r = 4, g = 5)),
                        Topic(id = "t2", quote = TopicQuote(r = 2, g = 2)),
                        Topic(id = "t3", quote = TopicQuote(r = 0, g = 0)),
                    ),
                ),
                "Physik" to Module(
                    color = "#f59e0b",
                    lernLog = mapOf("2026-12-22" to 1),
                    notes = listOf(
                        Note(id = "n5", date = "2026-12-18", checked = true, extras = otherRepeat),
                    ),
                    topics = listOf(Topic(id = "p1", quote = TopicQuote(r = 3, g = 4))),
                ),
                "Alt" to Module(
                    archived = true,
                    topics = listOf(Topic(id = "a1", quote = TopicQuote(r = 5, g = 5))),
                ),
            ),
            cards = listOf(
                Card(id = "c1", title = "Heute", nextReview = "2026-12-22"),
                Card(id = "c2", title = "Ohne Termin"),
                Card(id = "c3", title = "Morgen", nextReview = "2026-12-23"),
            ),
            settings = Settings(coachGoal = 4),
        )

        val stats = CoachLogic.stats(data, "2026-12-22")
        assertEquals(CoachLogic.HISTORY_DAYS, stats.history.size)
        assertEquals("2026-12-09", stats.history.first().isoDate)
        assertEquals(2, stats.history.first().weekdayIndex)
        assertEquals("2026-12-22", stats.history.last().isoDate)
        assertEquals(1, stats.history.last().weekdayIndex)
        assertEquals(2, stats.history.last().checked)
        assertEquals(1, stats.history.last().reviewed)
        assertEquals(3, stats.history.last().learned)
        assertEquals(6, stats.history.last().total)
        val dec18 = stats.history.first { it.isoDate == "2026-12-18" }
        assertEquals(1, dec18.checked)
        assertEquals(1, dec18.reviewed)
        assertEquals(3, dec18.learned)
        assertEquals(5, dec18.total)
        val dec17 = stats.history.first { it.isoDate == "2026-12-17" }
        assertEquals(0, dec17.total)
        assertEquals(4, stats.goal)
        assertEquals(6, stats.todayTotal)
        assertEquals(16, stats.weekTotal)
        assertEquals(5, stats.streak)
        assertEquals(6, stats.maxTotal)
        assertEquals(13, stats.reviewUnits)
        assertEquals(2, stats.dueCards)
        assertEquals(9, stats.quoteRight)
        assertEquals(11, stats.quoteTotal)
        assertEquals(3, stats.quoteTopics)
        assertEquals(82, stats.quotePercent)

        val tomorrow = CoachLogic.stats(data, "2026-12-23")
        assertEquals(0, tomorrow.todayTotal)
        assertEquals(5, tomorrow.streak)
        assertEquals(16, tomorrow.weekTotal)
        assertEquals(3, tomorrow.dueCards)
    }

    @Test
    fun coachGoalDefaultsAndClamps() {
        assertEquals(3, CoachLogic.coachGoal(UserData()))
        assertEquals(3, CoachLogic.coachGoal(UserData(settings = Settings(coachGoal = 0))))
        assertEquals(1, CoachLogic.coachGoal(UserData(settings = Settings(coachGoal = -2))))
        assertEquals(7, CoachLogic.coachGoal(UserData(settings = Settings(coachGoal = 7))))
        val empty = CoachLogic.stats(UserData(), "2026-12-22")
        assertEquals(CoachLogic.HISTORY_DAYS, empty.history.size)
        assertEquals(0, empty.todayTotal)
        assertEquals(0, empty.streak)
        assertEquals(3, empty.maxTotal)
        assertEquals(null, empty.quotePercent)
    }

    @Test
    fun dateHelpersForTopicsAndHistory() {
        assertEquals(3, CoachLogic.daysBetween("2026-12-22", "2026-12-25"))
        assertEquals(0, CoachLogic.daysBetween("2026-12-22", "2026-12-22"))
        assertEquals(-1, CoachLogic.daysBetween("2026-12-22", "2026-12-21"))
        assertEquals(null, CoachLogic.daysBetween("2026-12-22", "kein-datum"))
        assertEquals(1, CoachLogic.weekdayIndex("2026-12-22"))
        assertEquals(0, CoachLogic.weekdayIndex("2026-12-21"))
        assertEquals(6, CoachLogic.weekdayIndex("2026-12-20"))
        assertEquals(null, CoachLogic.weekdayIndex("2026-02-30"))
        assertEquals("22.12.", CoachLogic.formatShortDate("2026-12-22"))
        assertEquals(null, CoachLogic.formatShortDate("x"))
    }
}
