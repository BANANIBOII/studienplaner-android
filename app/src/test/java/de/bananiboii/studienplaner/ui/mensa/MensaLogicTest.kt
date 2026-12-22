package de.bananiboii.studienplaner.ui.mensa

import de.bananiboii.studienplaner.data.MensaDay
import de.bananiboii.studienplaner.data.MensaDish
import de.bananiboii.studienplaner.data.MensaException
import de.bananiboii.studienplaner.data.MensaFailure
import de.bananiboii.studienplaner.data.MensaPrice
import java.io.IOException
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MensaLogicTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun millis(year: Int, month: Int, day: Int): Long {
        val cal = Calendar.getInstance(utc, Locale.GERMANY)
        cal.clear()
        cal.set(year, month - 1, day, 12, 0, 0)
        return cal.timeInMillis
    }

    @Test
    fun tuesdayShowsMondayToFridayAndHighlightsToday() {
        val infos = MensaLogic.weekDays(millis(2026, 12, 22), 0, utc)

        assertEquals(
            listOf("2026-12-21", "2026-12-22", "2026-12-23", "2026-12-24", "2026-12-25"),
            infos.map { it.iso },
        )
        assertEquals(listOf("Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag"), infos.map { it.weekdayName })
        assertEquals("21.12.2026", infos.first().dateLabel)
        assertEquals("25.12.2026", infos.last().dateLabel)
        assertEquals(listOf(false, true, false, false, false), infos.map { it.isToday })
        assertEquals("21.12. – 25.12.2026", MensaLogic.rangeLabel(infos))
    }

    @Test
    fun weekendShowsNextWeekAndOffsetsChangeWeek() {
        val saturday = millis(2026, 12, 26)
        val current = MensaLogic.weekDays(saturday, 0, utc)
        assertEquals("2026-12-28", current.first().iso)
        assertEquals("2027-01-01", current.last().iso)
        assertEquals("28.12.2026 – 01.01.2027", MensaLogic.rangeLabel(current))
        assertTrue(current.none { it.isToday })

        val previous = MensaLogic.weekDays(saturday, -1, utc)
        assertEquals("2026-12-21", previous.first().iso)
        assertEquals("2026-12-25", previous.last().iso)

        val next = MensaLogic.weekDays(saturday, 1, utc)
        assertEquals("2027-01-04", next.first().iso)
        assertEquals("2027-01-08", next.last().iso)
    }

    @Test
    fun buildDayItemsUsesLoadedDayAndPlaceholdersForMissingDays() {
        val infos = MensaLogic.weekDays(millis(2026, 12, 22), 0, utc)
        val loaded = listOf(MensaDay(date = "2026-12-22", dishes = listOf(MensaDish(name = "Pasta")), loaded = true))

        val items = MensaLogic.buildDayItems(infos, loaded)

        assertEquals(5, items.size)
        assertFalse(items[0].data.loaded)
        assertEquals("2026-12-21", items[0].data.date)
        assertTrue(items[1].data.loaded)
        assertEquals("Pasta", items[1].data.dishes.single().name)
        assertFalse(items[4].data.loaded)
    }

    @Test
    fun labelsColorsAndPricesFollowTheData() {
        assertEquals("Vegan", MensaLogic.tagLabel("vegan"))
        assertEquals("Vegetarisch", MensaLogic.tagLabel("vegetarisch"))
        assertEquals("Glutenfrei", MensaLogic.tagLabel("glutenfrei"))
        assertEquals("Geflügel", MensaLogic.tagLabel("gefluegel"))
        assertEquals("Bio", MensaLogic.tagLabel("bio"))
        assertEquals("", MensaLogic.tagLabel(" "))

        assertEquals(0xFF15803DL, MensaLogic.dishColorArgb(MensaDish(name = "Pasta", tags = listOf("vegan"))))
        assertEquals(0xFF22C55EL, MensaLogic.dishColorArgb(MensaDish(name = "Rahm", tags = listOf("vegetarisch"))))
        assertEquals(0xFFEF4444L, MensaLogic.dishColorArgb(MensaDish(name = "Schnitzel", tags = listOf("schwein"))))
        assertEquals(0xFF3B82F6L, MensaLogic.dishColorArgb(MensaDish(name = "Lachs", tags = listOf("fisch"))))
        assertEquals(0xFFEAB308L, MensaLogic.dishColorArgb(MensaDish(name = "Apfelkuchen")))
        assertEquals(0xFF94A3B8L, MensaLogic.dishColorArgb(MensaDish(name = "Wasser")))

        assertEquals("2,43 €", MensaLogic.primaryPrice(MensaPrice(stud = "2,43 €", gast = "4,86 €", bed = "4,57 €")))
        assertEquals("4,86 €", MensaLogic.primaryPrice(MensaPrice(gast = "4,86 €", bed = "4,57 €")))
        assertEquals("4,57 €", MensaLogic.primaryPrice(MensaPrice(bed = "4,57 €")))
        assertEquals("", MensaLogic.primaryPrice(MensaPrice()))
    }

    @Test
    fun failuresMapToClearMessages() {
        assertEquals(MensaError.NO_NETWORK, MensaLogic.errorFor(MensaException(MensaFailure.NO_NETWORK)))
        assertEquals(MensaError.UNAVAILABLE, MensaLogic.errorFor(MensaException(MensaFailure.UNAVAILABLE)))
        assertEquals(MensaError.INVALID_RESPONSE, MensaLogic.errorFor(MensaException(MensaFailure.INVALID_RESPONSE)))
        assertEquals(MensaError.NO_NETWORK, MensaLogic.errorFor(IOException("offline")))
        assertEquals(MensaError.UNAVAILABLE, MensaLogic.errorFor(IllegalStateException("other")))
    }
}
