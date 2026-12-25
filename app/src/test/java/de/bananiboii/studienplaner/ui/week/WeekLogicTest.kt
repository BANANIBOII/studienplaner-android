package de.bananiboii.studienplaner.ui.week

import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.PlanColors
import de.bananiboii.studienplaner.data.PlanMark
import de.bananiboii.studienplaner.data.PlanSettings
import de.bananiboii.studienplaner.data.Settings
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.data.UserData
import java.util.Calendar
import java.util.TimeZone
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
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

    private fun todo(
        id: String,
        title: String = "Aufgabe",
        type: String = "todo",
        date: String? = "2026-12-22",
        endDate: String? = null,
        time: String? = null,
        duration: Int? = null,
        done: Boolean = false,
        priority: String? = null,
    ) = Todo(
        id = id,
        title = title,
        type = type,
        date = date,
        endDate = endDate,
        time = time,
        duration = duration,
        done = done,
        priority = priority,
    )

    private fun withStand(vararg fields: Pair<String, kotlinx.serialization.json.JsonElement>): UserData =
        UserData(
            extras = buildJsonObject {
                putJsonObject("geraetStand") {
                    fields.forEach { (key, value) -> put(key, value) }
                }
            },
        )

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
        assertEquals("Dienstag, 22.12.2026", WeekLogic.dashboardTopbarSub(today, utc))
        assertEquals("21.12.", WeekLogic.formatShortDate(week.days.first()))

        val nextWeek = WeekLogic.weekInfo(today, 1, utc)
        assertEquals("KW 53 · 28.12. – 03.01.", WeekLogic.weekTopbarSub(nextWeek))
    }

    @Test
    fun dayOffsetForIsoCountsDaysFromToday() {
        val today = millis(2026, 12, 22)
        assertEquals(0, WeekLogic.dayOffsetForIso(today, "2026-12-22", utc))
        assertEquals(3, WeekLogic.dayOffsetForIso(today, "2026-12-25", utc))
        assertEquals(-1, WeekLogic.dayOffsetForIso(today, "2026-12-21", utc))
        assertEquals(40, WeekLogic.dayOffsetForIso(today, "2027-01-31", utc))
        assertEquals(0, WeekLogic.dayOffsetForIso(today, "kein Datum", utc))
        assertEquals(0, WeekLogic.dayOffsetForIso(today, "2026-02-30", utc))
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

    @Test
    fun timedTodosAppearOnStartAndEndDayWithWebKindsColorsAndLabels() {
        val data = UserData(
            todos = listOf(
                todo("t1", title = "Lesen", time = "09:00", duration = 45),
                todo("t2", title = "Abgabe 2", type = "abgabe", time = "10:00"),
                todo("t3", title = "Klausur Mathe", type = "klausur", time = "11:00"),
                todo("t4", title = "Fertig", time = "12:00", done = true),
                todo("t5", title = "Projekt", time = "13:00", endDate = "2026-12-24"),
            ),
            settings = Settings(
                plan = PlanColors(todo = "#112233", abgabe = "#445566", klausur = "#778899", done = "#aabbcc"),
            ),
        )
        val today = millis(2026, 12, 22)
        val week = WeekLogic.scheduleForWeek(data, today, 0, utc)
        val tue = week.days[1].events.associateBy { it.id }

        val t1 = tue.getValue("t1")
        assertEquals(WeekLogic.KIND_TODO, t1.kind)
        assertEquals(9 * 60, t1.startMin)
        assertEquals(9 * 60 + 45, t1.endMin)
        assertEquals("09:00–09:45", t1.timeLabel)
        assertEquals(0xFF112233L, t1.colorArgb)
        assertFalse(t1.done)

        val t2 = tue.getValue("t2")
        assertEquals(WeekLogic.KIND_ABGABE, t2.kind)
        assertEquals(0xFF445566L, t2.colorArgb)
        assertEquals(10 * 60 + 60, t2.endMin)

        val t3 = tue.getValue("t3")
        assertEquals(WeekLogic.KIND_KLAUSUR, t3.kind)
        assertEquals(0xFF778899L, t3.colorArgb)
        assertEquals(11 * 60, t3.startMin)

        val t4 = tue.getValue("t4")
        assertTrue(t4.done)
        assertEquals(0xFFAABBCCL, t4.colorArgb)

        // Zeitraum: Blöcke am Starttag (Di) und Endtag (Do), nicht dazwischen
        assertEquals(13 * 60, tue.getValue("t5").startMin)
        assertTrue(week.days[2].events.none { it.id == "t5" })
        assertEquals(13 * 60, week.days[3].events.first { it.id == "t5" }.startMin)
        assertTrue(week.days[6].events.isEmpty())
        assertTrue(week.hasEvents)
    }

    @Test
    fun remindersFromNotifyCustomAppearInGridLikeWeb() {
        val custom = JsonArray(
            listOf(
                buildJsonObject {
                    put("id", "r1"); put("title", "Trinken"); put("time", "08:15"); put("on", true)
                    put("days", JsonArray(listOf(JsonPrimitive(2))))
                },
                buildJsonObject {
                    put("id", "r2"); put("time", "14:00"); put("on", true); put("date", "2026-12-22")
                },
                buildJsonObject {
                    put("id", "r3"); put("title", "Aus"); put("time", "09:00"); put("on", false); put("date", "2026-12-22")
                },
                buildJsonObject {
                    put("id", "r4"); put("title", "Falscher Tag"); put("time", "09:00"); put("on", true)
                    put("days", JsonArray(listOf(JsonPrimitive(3))))
                },
                buildJsonObject {
                    put("id", "r5"); put("title", "G"); put("time", "10:00"); put("on", true)
                    put("days", JsonArray(listOf(JsonPrimitive(2)))); put("kw", "even")
                },
                buildJsonObject {
                    put("id", "r6"); put("title", "U"); put("time", "11:00"); put("on", true)
                    put("days", JsonArray(listOf(JsonPrimitive(2)))); put("kw", "odd")
                },
                buildJsonObject {
                    put("id", "r7"); put("title", "Rand"); put("time", "20:00"); put("on", true); put("date", "2026-12-22")
                },
                buildJsonObject {
                    put("id", "r8"); put("title", "Früh"); put("time", "06:45"); put("on", true); put("date", "2026-12-22")
                },
            ),
        )
        val data = UserData(settings = Settings(notify = buildJsonObject { put("custom", custom) }))
        val today = millis(2026, 12, 22)
        val week = WeekLogic.scheduleForWeek(data, today, 0, utc)
        val reminders = week.days[1].events
            .filter { it.kind == WeekLogic.KIND_ERINNERUNG }
            .associateBy { it.id }

        // KW 52 ist gerade: "even" passt, "odd" nicht; 20:00 liegt am Rand (Start >= END_MIN)
        assertEquals(setOf("erin-r1", "erin-r2", "erin-r5", "erin-r8"), reminders.keys)
        val r1 = reminders.getValue("erin-r1")
        assertEquals("Trinken", r1.title)
        assertEquals(8 * 60 + 15, r1.startMin)
        assertEquals(8 * 60 + 45, r1.endMin)
        assertEquals("Erinnerung", reminders.getValue("erin-r2").title)
        assertEquals(14 * 60, reminders.getValue("erin-r2").startMin)
        assertEquals(10 * 60, reminders.getValue("erin-r5").startMin)
        // Vor Beginn begonnen, aber hineinreichend: auf den Rasterbeginn gekürzt
        assertEquals(7 * 60, reminders.getValue("erin-r8").startMin)
        assertEquals(7 * 60 + 15, reminders.getValue("erin-r8").endMin)

        val day = WeekLogic.scheduleForDay(data, today, 0, utc)
        assertEquals(
            setOf("erin-r1", "erin-r2", "erin-r5", "erin-r8"),
            day.events.filter { it.kind == WeekLogic.KIND_ERINNERUNG }.map { it.id }.toSet(),
        )
        assertTrue(week.hasEvents)
    }

    @Test
    fun untimedTodosBecomeBarsChipsAndDayTintLikeWeb() {
        val data = UserData(
            todos = listOf(
                todo("u1", title = "Lesen", date = "2026-12-22"),
                todo("u2", title = "Projekt", type = "abgabe", date = "2026-12-23", endDate = "2026-12-25"),
                todo("u3", title = "Klausur Physik", type = "klausur", date = "2026-12-23"),
                todo("u4", title = "Klausur Mathe", type = "klausur", date = "2026-12-22"),
                todo("u5", title = "Fertig", date = "2026-12-22", done = true),
                todo("u6", title = "Terminiert", date = "2026-12-22", time = "09:00"),
            ),
        )
        val today = millis(2026, 12, 22)
        val week = WeekLogic.scheduleForWeek(data, today, 0, utc)

        // Balken: Aufgaben ohne Uhrzeit und Zeiträume; Terminiertes steht im Raster
        assertEquals(setOf("u1", "u2", "u3", "u4", "u5"), week.bars.map { it.id }.toSet())
        val project = week.bars.first { it.id == "u2" }
        assertEquals(2, project.startIndex)
        assertEquals(4, project.endIndex)
        assertEquals("23.12.2026 – 25.12.2026", project.dateLabel)
        assertEquals("abgabe", project.type)
        assertEquals(0xFFF59E0BL, project.colorArgb)
        val doneBar = week.bars.first { it.id == "u5" }
        assertTrue(doneBar.done)
        assertEquals(0xFF22C55EL, doneBar.colorArgb)
        assertEquals(0xFFF43F5EL, week.bars.first { it.id == "u3" }.colorArgb)
        assertEquals("22.12.2026", week.bars.first { it.id == "u1" }.dateLabel)

        // Chips der Tagesansicht: ohne Uhrzeit, erledigt zuletzt
        val tueChips = week.days[1].chips
        assertEquals(setOf("u1", "u4", "u5"), tueChips.map { it.id }.toSet())
        assertEquals("u5", tueChips.last().id)
        val mathe = tueChips.first { it.id == "u4" }
        assertTrue(mathe.done.not())
        assertEquals(0xFFF43F5EL, mathe.colorArgb)
        assertTrue(mathe.checkable)
        assertTrue(tueChips.first { it.id == "u1" }.checkable)
        val physics = week.days[2].chips.first { it.id == "u3" }
        assertFalse(physics.checkable)
        assertEquals(setOf("u2", "u3"), week.days[2].chips.map { it.id }.toSet())
        assertEquals("abgabe", project.type)

        // Tageskopf-Tönung: offene Aufgaben, Zeiträume ausgenommen
        val tueTint = week.days[1].tint!!
        assertTrue(tueTint.open)
        assertEquals(0xFF60A5FAL, tueTint.firstOpenColor)
        assertEquals(0xFF22C55EL, tueTint.doneColor)
        assertTrue(tueTint.colors.contains(0xFF60A5FAL))
        assertTrue(tueTint.colors.contains(0xFFF43F5EL))
        assertEquals(3, tueTint.colors.size)
        val wedTint = week.days[2].tint!!
        assertTrue(wedTint.open)
        assertEquals(listOf(0xFFF43F5EL), wedTint.colors)
        assertEquals(0xFFF43F5EL, wedTint.firstOpenColor)

        val dayTue = WeekLogic.scheduleForDay(data, today, 0, utc)
        assertEquals(setOf("u1", "u4", "u5"), dayTue.chips.map { it.id }.toSet())
        val dayWed = WeekLogic.scheduleForDay(data, today, 1, utc)
        assertEquals(setOf("u2", "u3"), dayWed.chips.map { it.id }.toSet())

        // Sind alle Aufgaben fertig, zeigt der Kopf die Farbe „erledigt“
        val doneData = UserData(
            todos = listOf(todo("d1", title = "Fertig", type = "abgabe", date = "2026-12-22", done = true)),
        )
        val doneTint = WeekLogic.scheduleForDay(doneData, today, 0, utc).tint!!
        assertFalse(doneTint.open)
        assertNull(doneTint.firstOpenColor)
        assertEquals(listOf(0xFF22C55EL), doneTint.colors)
    }

    @Test
    fun autoRangeWeekendAndDayBoundsWorkLikeWeb() {
        val base = UserData(
            events = listOf(
                event("early", date = "2026-12-22", start = 6 * 60 + 10, end = 7 * 60 + 40),
                event("sun", date = "2026-12-27", start = 21 * 60 + 30, end = 22 * 60 + 30),
            ),
            todos = listOf(todo("late", title = "Spät", date = "2026-12-22", time = "18:00", duration = 120)),
        )
        val today = millis(2026, 12, 22)

        val normal = WeekLogic.scheduleForWeek(base, today, 0, utc)
        assertEquals(GridRange(7 * 60, 20 * 60), normal.range)
        assertEquals(5, normal.visibleDayCount)
        // Sonntag ist ohne „Samstag und Sonntag“ nicht sichtbar
        val sundayOnly = UserData(events = listOf(event("sun", date = "2026-12-27", start = 10 * 60, end = 11 * 60)))
        assertFalse(WeekLogic.scheduleForWeek(sundayOnly, today, 0, utc).hasEvents)

        val auto = base.copy(
            extras = buildJsonObject {
                putJsonObject("geraetStand") { put("autoRange", true) }
            },
        )
        val autoWeek = WeekLogic.scheduleForWeek(auto, today, 0, utc)
        assertEquals(GridRange(340, 1230), autoWeek.range)
        val autoOptions = PlanSettings.read(auto)
        assertEquals(GridRange(340, 1230), WeekLogic.rangeFor(auto, autoOptions, listOf("2026-12-22")))
        // Tag ohne Termine/Aufgaben fällt auf Beginn/Ende zurück
        assertEquals(GridRange(7 * 60, 20 * 60), WeekLogic.rangeFor(auto, autoOptions, listOf("2026-12-21")))

        val weekendAuto = base.copy(
            extras = buildJsonObject {
                putJsonObject("geraetStand") {
                    put("autoRange", true)
                    put("weekend", true)
                }
            },
        )
        val withWeekend = WeekLogic.scheduleForWeek(weekendAuto, today, 0, utc)
        assertEquals(GridRange(340, 23 * 60), withWeekend.range)
        assertEquals(7, withWeekend.visibleDayCount)

        val sundayWeekend = sundayOnly.copy(
            extras = buildJsonObject {
                putJsonObject("geraetStand") { put("weekend", true) }
            },
        )
        assertTrue(WeekLogic.scheduleForWeek(sundayWeekend, today, 0, utc).hasEvents)

        val customRange = base.copy(
            extras = buildJsonObject {
                putJsonObject("geraetStand") {
                    put("dayStart", 8.5)
                    put("dayEnd", 18)
                }
            },
        )
        assertEquals(GridRange(8 * 60 + 30, 18 * 60), WeekLogic.scheduleForWeek(customRange, today, 0, utc).range)
    }

    @Test
    fun axisTicksModuleBoundsAndMarkBandsMatchWeb() {
        val range = GridRange(7 * 60, 20 * 60)
        val hourly = WeekLogic.axisTicks(range, hourHeightDp = 60f, stepMin = 60)
        assertEquals(14, hourly.size)
        assertEquals(AxisLabel(7 * 60, "07:00", false), hourly.first())
        assertEquals(AxisLabel(20 * 60, "20:00", false), hourly.last())

        val bounds = listOf(AxisBoundary(8 * 60, 0xFF2DD4BFL), AxisBoundary(9 * 60, null))
        val withBounds = WeekLogic.axisTicks(range, 60f, stepMin = 30, bounds = bounds)
        assertTrue(withBounds.none { it.minute == 8 * 60 || it.minute == 9 * 60 })
        assertTrue(withBounds.any { it.minute == 8 * 60 + 30 && it.half })

        val fine = WeekLogic.axisTicks(range, 30f, stepMin = 5)
        assertEquals(7 * 60, fine.first().minute)
        assertTrue(fine.all { it.minute % 30 == 0 })
        assertTrue(fine.size < 157)

        val modules = mapOf(
            "Mathe" to Module(color = "#2dd4bf"),
            "Physik" to Module(color = "#ff0000"),
            "Chemie" to Module(color = "#00ff00"),
        )
        val events = listOf(
            event("a", name = "Mathe", date = "2026-12-22", start = 8 * 60, end = 9 * 60 + 30),
            event("e", name = "Chemie", date = "2026-12-22", start = 8 * 60, end = 8 * 60 + 45),
            event("b", name = "Physik", date = "2026-12-22", start = 8 * 60 + 30, end = 10 * 60),
            event("c", name = "Mathe", date = "2026-12-23", start = 15 * 60, end = 16 * 60),
            event("d", name = "Mathe", date = "2026-12-22", start = 5 * 60, end = 23 * 60),
        )
        val boundary = WeekLogic.axisBoundaryMins(events, modules, range, listOf("2026-12-22"))
            .associateBy { it.minute }
        assertEquals(setOf(8 * 60, 8 * 60 + 30, 8 * 60 + 45, 9 * 60 + 30, 10 * 60), boundary.keys)
        // Zwei Module zugleich → neutral (null); sonst die Farbe des einen Moduls
        assertNull(boundary.getValue(8 * 60).colorArgb)
        assertEquals(0xFFFF0000L, boundary.getValue(8 * 60 + 30).colorArgb)
        assertEquals(0xFF00FF00L, boundary.getValue(8 * 60 + 45).colorArgb)
        assertEquals(0xFF2DD4BFL, boundary.getValue(9 * 60 + 30).colorArgb)
        assertEquals(0xFFFF0000L, boundary.getValue(10 * 60).colorArgb)

        val marks = listOf(
            PlanMark("a", time = "12:00", label = "Mittag"),
            PlanMark("b", time = "12:30", end = "13:15", label = "Pause"),
            PlanMark("c", time = "05:00", label = "Früh"),
            PlanMark("d", time = "06:45", end = "07:30", label = "Rand"),
            PlanMark("e", time = "kaputt"),
            PlanMark("f", time = "13:00", end = "12:00", label = "Rückwärts"),
        )
        val bands = WeekLogic.planMarkBands(marks, range)
        assertEquals(4, bands.size)
        assertFalse(bands[0].band)
        assertEquals(12 * 60, bands[0].fromMin)
        assertEquals("Mittag", bands[0].label)
        assertTrue(bands[1].band)
        assertEquals(12 * 60 + 30, bands[1].fromMin)
        assertEquals(13 * 60 + 15, bands[1].toMin)
        assertTrue(bands[2].band)
        assertEquals(7 * 60, bands[2].fromMin)
        assertEquals(7 * 60 + 30, bands[2].toMin)
        assertFalse(bands[3].band)
        assertEquals(13 * 60, bands[3].fromMin)
    }
}
