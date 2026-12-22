package de.bananiboii.studienplaner.ui.coach

import de.bananiboii.studienplaner.data.Card
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Note
import de.bananiboii.studienplaner.data.NoteGap
import de.bananiboii.studienplaner.data.Topic
import de.bananiboii.studienplaner.data.TopicGap
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.ui.modules.GapSource
import de.bananiboii.studienplaner.ui.week.WeekLogic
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
        assertEquals("2026-12-22", group.gaps[2].sourceTitle)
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
}
