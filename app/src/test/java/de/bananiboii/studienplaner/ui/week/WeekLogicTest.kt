package de.bananiboii.studienplaner.ui.week

import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.UserData
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeekLogicTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun millis(year: Int, month: Int, day: Int): Long {
        val cal = Calendar.getInstance(utc, java.util.Locale.GERMANY)
        cal.clear()
        cal.set(year, month - 1, day, 12, 0, 0)
        return cal.timeInMillis
    }

    private fun event(
        id: String,
        name: String = "Mathe",
        date: String = "2026-12-22",
        start: Int = 8 * 60,
        end: Int = 9 * 60 + 30,
        room: String? = "A1",
        cancelled: Boolean? = null,
    ) = Event(id = id, name = name, date = date, start = start, end = end, room = room, cancelled = cancelled)

    @Test
    fun mondayOfTuesdayIsMondayAndWeekInfoIsCorrect() {
        val today = millis(2026, 12, 22)
        val info = WeekLogic.weekInfo(today, 0, utc)

        assertEquals("2026-12-21", WeekLogic.isoDate(info.mondayMillis, utc))
        assertEquals(52, info.weekNumber)
        assertEquals("KW 52", info.weekLabel)
        assertEquals("21.12. – 27.12.2026", info.rangeLabel)
        assertEquals(7, info.days.size)
        assertEquals("2026-12-21", info.days.first().iso)
        assertEquals("2026-12-27", info.days.last().iso)
        assertEquals(listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"), WeekLogic.WEEKDAY_SHORT)
        assertTrue(info.days[1].isToday)
        assertEquals(22, info.days[1].dayOfMonth)
        assertEquals(6, info.days.count { !it.isToday })
    }

    @Test
    fun mondayOfSundayAndWeekOffsets() {
        val sunday = millis(2026, 12, 27)
        assertEquals("2026-12-21", WeekLogic.isoDate(WeekLogic.mondayOf(sunday, utc), utc))

        val today = millis(2026, 12, 22)
        val next = WeekLogic.weekInfo(today, 1, utc)
        assertEquals("2026-12-28", WeekLogic.isoDate(next.mondayMillis, utc))
        assertEquals(53, next.weekNumber)
        val previous = WeekLogic.weekInfo(today, -1, utc)
        assertEquals("2026-12-14", WeekLogic.isoDate(previous.mondayMillis, utc))
        assertEquals(51, previous.weekNumber)
        assertTrue(previous.days.none { it.isToday })
    }

    @Test
    fun yearBoundaryWeekHasCorrectNumberAndRange() {
        val today = millis(2026, 1, 1)
        val info = WeekLogic.weekInfo(today, 0, utc)

        assertEquals("2025-12-29", WeekLogic.isoDate(info.mondayMillis, utc))
        assertEquals(1, info.weekNumber)
        assertEquals("29.12.2025 – 04.01.2026", info.rangeLabel)
    }

    @Test
    fun formatTimeAndColorParsing() {
        assertEquals("08:00", WeekLogic.formatTime(8 * 60))
        assertEquals("09:30", WeekLogic.formatTime(9 * 60 + 30))
        assertEquals("00:00", WeekLogic.formatTime(0))

        assertEquals(0xFF2DD4BFL, WeekLogic.parseColorArgb("#2dd4bf"))
        assertEquals(0xFFAABBCCL, WeekLogic.parseColorArgb("#abc"))
        assertEquals(0x80FF0000L, WeekLogic.parseColorArgb("#80FF0000"))
        assertNull(WeekLogic.parseColorArgb("rot"))
        assertNull(WeekLogic.parseColorArgb("#12345"))
        assertNull(WeekLogic.parseColorArgb(null))
    }

    @Test
    fun moduleColorComesFromModuleWithWebFallback() {
        val modules = mapOf(
            "Mathe" to Module(color = "#2dd4bf"),
            "Ohne Farbe" to Module(color = null),
            "Kaputt" to Module(color = "nope"),
        )
        assertEquals(0xFF2DD4BFL, WeekLogic.moduleColorArgb("Mathe", modules))
        assertEquals(0xFF64748BL, WeekLogic.moduleColorArgb("Ohne Farbe", modules))
        assertEquals(0xFF64748BL, WeekLogic.moduleColorArgb("Kaputt", modules))
        assertEquals(0xFF64748BL, WeekLogic.moduleColorArgb("Unbekannt", modules))
    }

    @Test
    fun gridRangeDefaultsAndExpandsToWholeHours() {
        val empty = WeekLogic.gridRange(emptyList())
        assertEquals(7 * 60, empty.startMin)
        assertEquals(20 * 60, empty.endMin)

        val range = WeekLogic.gridRange(
            listOf(
                event("a", start = 7 * 60 + 45, end = 9 * 60 + 15),
                event("b", start = 18 * 60 + 30, end = 20 * 60),
            ),
        )
        assertEquals(7 * 60, range.startMin)
        assertEquals(20 * 60, range.endMin)
    }

    @Test
    fun layoutDayPlacesOverlappingEventsSideBySide() {
        val modules = mapOf("Mathe" to Module(color = "#2dd4bf"))
        val range = GridRange(8 * 60, 18 * 60)
        val positioned = WeekLogic.layoutDay(
            listOf(
                event("a", name = "Mathe", start = 8 * 60, end = 9 * 60 + 30, room = "A1"),
                event("b", name = "Physik", start = 8 * 60 + 30, end = 9 * 60, room = "B2"),
                event("c", name = "Mathe", start = 10 * 60, end = 11 * 60, room = "  "),
            ),
            modules,
            range,
        )

        assertEquals(listOf("a", "b", "c"), positioned.map { it.id })
        val a = positioned.first { it.id == "a" }
        val b = positioned.first { it.id == "b" }
        val c = positioned.first { it.id == "c" }
        assertEquals(0, a.lane)
        assertEquals(1, b.lane)
        assertEquals(2, a.lanes)
        assertEquals(2, b.lanes)
        assertEquals(0, c.lane)
        assertEquals(1, c.lanes)
        assertEquals("Mathe", a.title)
        assertEquals("08:00–09:30", a.timeLabel)
        assertEquals("A1", a.room)
        assertEquals(0xFF2DD4BFL, a.colorArgb)
        assertEquals(0xFF64748BL, b.colorArgb)
        assertNull(c.room)
        assertFalse(a.cancelled)
    }

    @Test
    fun layoutDaySkipsInvalidEventsAndKeepsCancelledFlag() {
        val range = GridRange(8 * 60, 18 * 60)
        val positioned = WeekLogic.layoutDay(
            listOf(
                event("zero", start = 9 * 60, end = 9 * 60),
                event("backwards", start = 10 * 60, end = 9 * 60),
                event("early", start = 6 * 60, end = 8 * 60 + 30),
                event("late", start = 17 * 60 + 30, end = 19 * 60),
                event("off", start = 20 * 60, end = 21 * 60),
                event("cancelled", start = 12 * 60, end = 13 * 60, cancelled = true),
            ),
            emptyMap(),
            range,
        )

        assertEquals(listOf("early", "cancelled", "late"), positioned.map { it.id })
        val early = positioned.first { it.id == "early" }
        assertEquals(8 * 60, early.startMin)
        assertEquals(8 * 60 + 30, early.endMin)
        assertEquals("08:00–08:30", early.timeLabel)
        val late = positioned.first { it.id == "late" }
        assertEquals(18 * 60, late.endMin)
        assertTrue(positioned.first { it.id == "cancelled" }.cancelled)
    }

    @Test
    fun layoutDayUsesLanesForNestedOverlaps() {
        val range = GridRange(8 * 60, 18 * 60)
        val positioned = WeekLogic.layoutDay(
            listOf(
                event("a", start = 8 * 60, end = 9 * 60 + 30),
                event("b", start = 8 * 60 + 15, end = 10 * 60),
                event("c", start = 8 * 60 + 30, end = 9 * 60),
                event("d", start = 10 * 60, end = 11 * 60),
            ),
            emptyMap(),
            range,
        )

        val byId = positioned.associateBy { it.id }
        assertEquals(listOf("a", "b", "c", "d"), positioned.map { it.id })
        assertEquals(3, byId.getValue("a").lanes)
        assertEquals(3, byId.getValue("b").lanes)
        assertEquals(3, byId.getValue("c").lanes)
        assertEquals(setOf(0, 1, 2), setOf(byId.getValue("a").lane, byId.getValue("b").lane, byId.getValue("c").lane))
        assertEquals(1, byId.getValue("d").lanes)
        assertEquals(0, byId.getValue("d").lane)
    }

    @Test
    fun scheduleForWeekPicksOnlyEventsOfThatWeekAndShowsEmptyWeeks() {
        val modules = mapOf("Mathe" to Module(color = "#2dd4bf"))
        val data = UserData(
            events = listOf(
                event("mon", date = "2026-12-21"),
                event("tue", name = "Physik", date = "2026-12-22"),
                event("sun", date = "2026-12-27"),
                event("next", date = "2026-12-28"),
                event("prev", date = "2026-12-20"),
            ),
            modules = modules,
        )
        val today = millis(2026, 12, 22)

        val current = WeekLogic.scheduleForWeek(data, today, 0, utc)
        assertTrue(current.hasEvents)
        assertEquals(7, current.days.size)
        assertEquals(listOf("mon"), current.days[0].events.map { it.id })
        assertEquals(listOf("tue"), current.days[1].events.map { it.id })
        assertTrue(current.days[1].info.isToday)
        assertEquals(listOf("sun"), current.days[6].events.map { it.id })
        assertEquals(0xFF64748BL, current.days[1].events.single().colorArgb)

        val next = WeekLogic.scheduleForWeek(data, today, 1, utc)
        assertEquals(listOf("next"), next.days[0].events.map { it.id })
        assertTrue(next.hasEvents)

        val empty = WeekLogic.scheduleForWeek(data, today, 3, utc)
        assertFalse(empty.hasEvents)
        assertTrue(empty.days.all { it.events.isEmpty() })

        val emptyDoc = WeekLogic.scheduleForWeek(UserData(), today, 0, utc)
        assertFalse(emptyDoc.hasEvents)
        assertEquals(7 * 60, emptyDoc.range.startMin)
        assertEquals(20 * 60, emptyDoc.range.endMin)
    }

    @Test
    fun axisLabelsShowEveryHalfHourLikeWeb() {
        val labels = WeekLogic.axisLabels(GridRange(7 * 60, 20 * 60))

        assertEquals(27, labels.size)
        assertEquals(AxisLabel(7 * 60, "07:00", half = false), labels.first())
        assertEquals(AxisLabel(7 * 60 + 30, "07:30", half = true), labels[1])
        assertEquals(AxisLabel(12 * 60, "12:00", half = false), labels.first { it.minute == 12 * 60 })
        assertEquals(AxisLabel(20 * 60, "20:00", half = false), labels.last())
        assertEquals(14, labels.count { !it.half })
        assertEquals(13, labels.count { it.half })
    }

    @Test
    fun nowLineIsOnlyShownTodayAndInsideTheRange() {
        val range = GridRange(7 * 60, 20 * 60)

        assertEquals(90, WeekLogic.nowLineOffset(range, 8 * 60 + 30, isToday = true))
        assertEquals(0, WeekLogic.nowLineOffset(range, 7 * 60, isToday = true))
        assertEquals(13 * 60, WeekLogic.nowLineOffset(range, 20 * 60, isToday = true))
        assertNull(WeekLogic.nowLineOffset(range, 8 * 60 + 30, isToday = false))
        assertNull(WeekLogic.nowLineOffset(range, 6 * 60 + 59, isToday = true))
        assertNull(WeekLogic.nowLineOffset(range, 20 * 60 + 1, isToday = true))
    }

    @Test
    fun minutesOfDayUsesLocalTime() {
        assertEquals(12 * 60, WeekLogic.minutesOfDay(millis(2026, 12, 22), utc))
    }

    @Test
    fun dayInfoReturnsWeekdayWeekNumberOffsetAndTitle() {
        val today = millis(2026, 12, 22)

        val tuesday = WeekLogic.dayInfo(today, 0, utc)
        assertEquals("2026-12-22", tuesday.day.iso)
        assertEquals(1, tuesday.day.weekdayIndex)
        assertTrue(tuesday.day.isToday)
        assertEquals("Dienstag, 22.12.", tuesday.title)
        assertEquals("22.12.2026", tuesday.dateLabel)
        assertEquals(52, tuesday.weekNumber)
        assertEquals("KW 52", tuesday.weekLabel)
        assertEquals(0, tuesday.weekOffset)

        val friday = WeekLogic.dayInfo(today, 3, utc)
        assertEquals("2026-12-25", friday.day.iso)
        assertEquals(4, friday.day.weekdayIndex)
        assertFalse(friday.day.isToday)
        assertEquals("Freitag, 25.12.", friday.title)
        assertEquals(0, friday.weekOffset)

        val mondayBefore = WeekLogic.dayInfo(today, -1, utc)
        assertEquals("2026-12-21", mondayBefore.day.iso)
        assertEquals(0, mondayBefore.day.weekdayIndex)
        assertEquals("Montag, 21.12.", mondayBefore.title)
        assertEquals(0, mondayBefore.weekOffset)

        val nextWeek = WeekLogic.dayInfo(today, 7, utc)
        assertEquals("2026-12-29", nextWeek.day.iso)
        assertEquals(1, nextWeek.weekOffset)
        assertEquals(53, nextWeek.weekNumber)
        assertEquals("Dienstag, 29.12.", nextWeek.title)

        val inTwoWeeks = WeekLogic.dayInfo(today, 14, utc)
        assertEquals("2027-01-05", inTwoWeeks.day.iso)
        assertEquals(2, inTwoWeeks.weekOffset)
        assertEquals(1, inTwoWeeks.weekNumber)

        val weekBefore = WeekLogic.dayInfo(today, -8, utc)
        assertEquals("2026-12-14", weekBefore.day.iso)
        assertEquals(-1, weekBefore.weekOffset)
    }

    @Test
    fun scheduleForDayShowsOnlyThatDayAndKeepsCancelledFlag() {
        val today = millis(2026, 12, 22)
        val data = UserData(
            events = listOf(
                event("mon", date = "2026-12-21"),
                event("tue", date = "2026-12-22", cancelled = true),
                event("wed", date = "2026-12-23"),
            ),
        )

        val day = WeekLogic.scheduleForDay(data, today, 0, utc)
        assertEquals("2026-12-22", day.info.iso)
        assertTrue(day.info.isToday)
        assertEquals(listOf("tue"), day.events.map { it.id })
        assertTrue(day.events.single().cancelled)

        val previous = WeekLogic.scheduleForDay(data, today, -1, utc)
        assertEquals("2026-12-21", previous.info.iso)
        assertEquals(listOf("mon"), previous.events.map { it.id })
        assertFalse(previous.events.single().cancelled)

        val empty = WeekLogic.scheduleForDay(data, today, 5, utc)
        assertEquals("2026-12-27", empty.info.iso)
        assertTrue(empty.events.isEmpty())
    }

    @Test
    fun gridHeightAndPositionsScaleWithHourHeight() {
        val range = GridRange(7 * 60, 20 * 60)

        assertEquals(780f, WeekLogic.gridHeightDp(range, 60f), 0.001f)
        assertEquals(624f, WeekLogic.gridHeightDp(range, 48f), 0.001f)
        assertEquals(1092f, WeekLogic.gridHeightDp(range, 84f), 0.001f)

        assertEquals(0f, WeekLogic.yDp(7 * 60, range, 60f), 0.001f)
        assertEquals(60f, WeekLogic.yDp(8 * 60, range, 60f), 0.001f)
        assertEquals(48f, WeekLogic.yDp(8 * 60, range, 48f), 0.001f)
        assertEquals(84f, WeekLogic.yDp(8 * 60, range, 84f), 0.001f)
        assertEquals(30f, WeekLogic.yDp(7 * 60 + 30, range, 60f), 0.001f)
    }

    @Test
    fun zoomIsClampedBetweenOneAndTwoAndRoundedToHundredths() {
        assertEquals(1f, WeekLogic.clampZoom(0.4f), 0.0001f)
        assertEquals(1f, WeekLogic.clampZoom(1f), 0.0001f)
        assertEquals(1.23f, WeekLogic.clampZoom(1.234f), 0.0001f)
        assertEquals(1.5f, WeekLogic.clampZoom(1.5f), 0.0001f)
        assertEquals(2f, WeekLogic.clampZoom(2.6f), 0.0001f)
        assertEquals(1f, WeekLogic.clampZoom(Float.NaN), 0.0001f)
    }

    @Test
    fun hourHeightFillsTheAvailableHeightAndScalesWithZoomLikeWeb() {
        val range = GridRange(7 * 60, 20 * 60)

        // 13 Stunden im sichtbaren Bereich: 480 dp -> 36 dp je Stunde (abgerundet, wie planHourPx)
        assertEquals(36f, WeekLogic.baseHourHeightDp(480f, range), 0.001f)
        assertEquals(36f, WeekLogic.hourHeightDp(480f, range, 1f), 0.001f)
        assertEquals(54f, WeekLogic.hourHeightDp(480f, range, 1.5f), 0.001f)
        assertEquals(72f, WeekLogic.hourHeightDp(480f, range, 2f), 0.001f)
        // Zoom unter 1 und über 2 wird begrenzt
        assertEquals(36f, WeekLogic.hourHeightDp(480f, range, 0.5f), 0.001f)
        assertEquals(72f, WeekLogic.hourHeightDp(480f, range, 3f), 0.001f)
        // sehr kleiner Bereich: mindestens 20 dp je Stunde
        assertEquals(20f, WeekLogic.baseHourHeightDp(100f, range), 0.001f)
        // 60 dp je Stunde bei 780 dp Höhe
        assertEquals(60f, WeekLogic.baseHourHeightDp(780f, range), 0.001f)
    }

    @Test
    fun eventHeightMatchesWebFormula() {
        val range = GridRange(7 * 60, 20 * 60)

        // 90 Minuten bei 60 dp je Stunde = 90 dp, minus 2 dp Abstand
        assertEquals(88f, WeekLogic.eventHeightDp(8 * 60, 9 * 60 + 30, range, 60f), 0.001f)
        // kurze Termine: mindestens 26 dp, minus 2 dp
        assertEquals(24f, WeekLogic.eventHeightDp(8 * 60, 8 * 60 + 15, range, 60f), 0.001f)
        assertEquals(24f, WeekLogic.eventHeightDp(8 * 60, 8 * 60 + 5, range, 30f), 0.001f)
        // doppelte Stundenhöhe durch Zoom verdoppelt die Dauer
        assertEquals(178f, WeekLogic.eventHeightDp(8 * 60, 9 * 60 + 30, range, 120f), 0.001f)
    }

    @Test
    fun nowLinePositionUsesMinuteOfDayNotOffset() {
        val range = GridRange(7 * 60, 20 * 60)
        val hour = 60f
        val now = 10 * 60 + 30
        val offset = WeekLogic.nowLineOffset(range, now, true)
        assertEquals(210, offset)
        // yDp erwartet Minuten seit Mitternacht; Offset + Rasterbeginn ergibt die richtige Höhe
        assertEquals(210f, WeekLogic.yDp(range.startMin + (offset ?: 0), range, hour), 0.001f)
        assertEquals(105f, WeekLogic.yDp(range.startMin + (offset ?: 0), range, 30f), 0.001f)
    }

    @Test
    fun topbarSubtitleMatchesWebFormat() {
        val today = millis(2026, 12, 22)
        val week = WeekLogic.weekInfo(today, 0, utc)
        val day = WeekLogic.dayInfo(today, 0, utc)

        assertEquals("KW 52 · 21.12. – 27.12.", WeekLogic.weekTopbarSub(week))
        assertEquals("KW 52 · 22.12.", WeekLogic.dayTopbarSub(day))
        assertEquals("21.12.", WeekLogic.formatShortDate(week.days.first()))

        val nextWeek = WeekLogic.weekInfo(today, 1, utc)
        assertEquals("KW 53 · 28.12. – 03.01.", WeekLogic.weekTopbarSub(nextWeek))
    }

    @Test
    fun weekdayTapOpensDayAndDayHeadGoesBackToItsWeek() {
        // heute = Dienstag (Index 1)
        val todayWeekday = 1
        assertEquals(0, WeekLogic.dayOffsetForWeekTap(0, 1, todayWeekday))
        assertEquals(-1, WeekLogic.dayOffsetForWeekTap(0, 0, todayWeekday))
        assertEquals(5, WeekLogic.dayOffsetForWeekTap(0, 6, todayWeekday))
        assertEquals(6, WeekLogic.dayOffsetForWeekTap(1, 0, todayWeekday))
        assertEquals(-2, WeekLogic.dayOffsetForWeekTap(-1, 6, todayWeekday))

        assertEquals(0, WeekLogic.weekOffsetForDayOffset(0, todayWeekday))
        assertEquals(0, WeekLogic.weekOffsetForDayOffset(-1, todayWeekday))
        assertEquals(0, WeekLogic.weekOffsetForDayOffset(5, todayWeekday))
        assertEquals(1, WeekLogic.weekOffsetForDayOffset(6, todayWeekday))
        assertEquals(-1, WeekLogic.weekOffsetForDayOffset(-2, todayWeekday))
        assertEquals(-1, WeekLogic.weekOffsetForDayOffset(-7, todayWeekday))

        // Jeder Tag jeder Woche führt beim Tippen auf den Tag und zurück in dieselbe Woche
        for (weekOffset in -3..3) {
            for (weekday in 0..6) {
                val dayOffset = WeekLogic.dayOffsetForWeekTap(weekOffset, weekday, todayWeekday)
                assertEquals(weekOffset, WeekLogic.weekOffsetForDayOffset(dayOffset, todayWeekday))
            }
        }
    }

    @Test
    fun eventDozentComesFromFieldOrDescriptionLikeWeb() {
        val range = GridRange(8 * 60, 18 * 60)
        val positioned = WeekLogic.layoutDay(
            listOf(
                Event(id = "own", name = "Mathe", date = "2026-12-22", start = 8 * 60, end = 9 * 60, dozent = "  Prof. Müller "),
                Event(id = "desc", name = "Mathe", date = "2026-12-22", start = 9 * 60, end = 10 * 60, desc = "Art: Vorlesung\nDozent: Dr. Weber"),
                Event(id = "empty", name = "Mathe", date = "2026-12-22", start = 10 * 60, end = 11 * 60, dozent = "  ", desc = "Dozent: Fallback"),
                Event(id = "none", name = "Mathe", date = "2026-12-22", start = 11 * 60, end = 12 * 60),
            ),
            emptyMap(),
            range,
        ).associateBy { it.id }

        assertEquals("Prof. Müller", positioned.getValue("own").dozent)
        assertEquals("Dr. Weber", positioned.getValue("desc").dozent)
        assertNull(positioned.getValue("empty").dozent)
        assertNull(positioned.getValue("none").dozent)
    }
}
