package de.bananiboii.studienplaner.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class EventDropLogicTest {
    private val lecture = Event(
        id = "ev-a",
        name = "Mathe",
        date = "2026-12-21",
        start = 600,
        end = 720,
        room = "R 1",
    )
    private val later = Event(
        id = "ev-b",
        name = "Mathe",
        date = "2026-12-28",
        start = 600,
        end = 720,
        room = "R 1",
    )
    private val wrongWeekday = Event(
        id = "ev-c",
        name = "Mathe",
        date = "2026-12-22",
        start = 600,
        end = 720,
    )
    private val wrongTime = Event(
        id = "ev-d",
        name = "Mathe",
        date = "2027-01-04",
        start = 660,
        end = 720,
    )
    private val events = listOf(lecture, later, wrongWeekday, wrongTime)

    @Test
    fun dropMinuteRoundsToQuarterHoursAndClampsToRange() {
        val rangeStart = 420
        val rangeEnd = 1200
        assertEquals(420, EventDropLogic.dropMinute(0f, 60f, rangeStart, rangeEnd))
        assertEquals(435, EventDropLogic.dropMinute(15f, 60f, rangeStart, rangeEnd))
        assertEquals(600, EventDropLogic.dropMinute(180f, 60f, rangeStart, rangeEnd))
        assertEquals(1185, EventDropLogic.dropMinute(5000f, 60f, rangeStart, rangeEnd))
        assertEquals(420, EventDropLogic.dropMinute(-200f, 60f, rangeStart, rangeEnd))
        assertEquals(420, EventDropLogic.dropMinute(100f, 0f, rangeStart, rangeEnd))
    }

    @Test
    fun seriesOfFindsOnlyLaterTermsWithSameNameTimeAndWeekday() {
        assertEquals(listOf("ev-b"), EventDropLogic.seriesOf(events, lecture).map { it.id })
        assertTrue(EventDropLogic.seriesOf(events, later).isEmpty())
    }

    @Test
    fun moveChangesOnlyTheDraggedTerm() {
        val result = EventDropLogic.apply(events, "ev-a", "2026-12-23", 795, DropMode.MOVE, "new-id")
        val moved = result.first { it.id == "ev-a" }
        assertEquals("2026-12-23", moved.date)
        assertEquals(795, moved.start)
        assertEquals(915, moved.end)
        assertEquals("R 1", moved.room)
        assertEquals(events.size, result.size)
        assertEquals(later, result.first { it.id == "ev-b" })
    }

    @Test
    fun copyAddsTermWithNewIdAndKeepsDuration() {
        val result = EventDropLogic.apply(events, "ev-a", "2026-12-22", 900, DropMode.COPY, "copy-id")
        assertEquals(events.size + 1, result.size)
        val copy = result.first { it.id == "copy-id" }
        assertEquals("Mathe", copy.name)
        assertEquals("2026-12-22", copy.date)
        assertEquals(900, copy.start)
        assertEquals(1020, copy.end)
        assertEquals("R 1", copy.room)
        assertEquals(lecture, result.first { it.id == "ev-a" })
    }

    @Test
    fun seriesMovesDraggedTermAndLaterTermsByDayDifference() {
        val result = EventDropLogic.apply(events, "ev-a", "2026-12-23", 780, DropMode.SERIES, "unused")
        val first = result.first { it.id == "ev-a" }
        assertEquals("2026-12-23", first.date)
        assertEquals(780, first.start)
        assertEquals(900, first.end)
        val second = result.first { it.id == "ev-b" }
        assertEquals("2026-12-30", second.date)
        assertEquals(780, second.start)
        assertEquals(900, second.end)
        assertEquals(wrongWeekday, result.first { it.id == "ev-c" })
        assertEquals(wrongTime, result.first { it.id == "ev-d" })
    }

    @Test
    fun invalidDateOrUnknownTermKeepsSameList() {
        assertSame(events, EventDropLogic.apply(events, "ev-a", "22.12.2026", 600, DropMode.MOVE, "x"))
        assertSame(events, EventDropLogic.apply(events, "missing", "2026-12-22", 600, DropMode.MOVE, "x"))
    }

    @Test
    fun targetLabelFormatsGermanDateAndTime() {
        assertEquals("28.12.2026 · 09:30 Uhr", EventDropLogic.targetLabel("2026-12-28", 570))
        assertEquals("1.1.2027 · 00:00 Uhr", EventDropLogic.targetLabel("2027-01-01", 0))
    }

    @Test
    fun userDataEditUpdatesEventsAndTimestamp() {
        val data = UserData(events = events, updatedAt = 1L)
        val dropped = UserDataEdits.applyEventDrop(
            data = data,
            eventId = "ev-a",
            dateIso = "2026-12-22",
            startMin = 840,
            mode = DropMode.COPY,
            nowMillis = 99L,
            newId = "fixed-id",
        )
        assertNotSame(data, dropped)
        assertEquals(99L, dropped.updatedAt)
        assertEquals(events.size + 1, dropped.events.size)
        assertEquals("fixed-id", dropped.events.last().id)
        assertEquals(960, dropped.events.last().end)
        assertSame(data, UserDataEdits.applyEventDrop(data, "missing", "2026-12-22", 840, DropMode.MOVE, 99L))
    }

    @Test
    fun seriesOfIgnoresInvalidDates() {
        val broken = Event(id = "bad", name = "Mathe", date = "kein-datum", start = 600, end = 720)
        assertNull(EventDropLogic.seriesOf(listOf(broken, lecture), broken).firstOrNull())
    }
}
