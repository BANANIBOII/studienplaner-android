package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MensaJsonTest {

    @Test
    fun parseDayReadsAllFieldsOfTheMensaFunction() {
        val raw = """
            {"datum":"2026-12-22","angefragt":"2026-12-22","gerichte":[
              {"name":"Pasta mit Soja-Bolognese","tags":["vegan"],"label":"Essen 2",
               "preis":{"bed":"4,57 €","gast":"4,86 €","stud":"2,43 €"},
               "bilder":["https://example.test/veg.png"],"allergene":"1,Wz,So,Sel"}
            ],"symbole":true,"quelle":"gespeichert"}
        """.trimIndent()
        val obj = MensaJson.parse(raw) as JsonObject

        val day = MensaJson.parseDay(obj, "2026-12-22")

        assertNotNull(day)
        day!!
        assertTrue(day.loaded)
        assertTrue(day.matchesDate)
        assertEquals("2026-12-22", day.date)
        assertEquals("2026-12-22", day.datum)
        assertEquals("2026-12-22", day.requested)
        assertEquals(true, day.symbols)
        assertEquals("gespeichert", day.source)
        assertNull(day.note)
        val dish = day.dishes.single()
        assertEquals("Essen 2", dish.label)
        assertEquals("Pasta mit Soja-Bolognese", dish.name)
        assertEquals(listOf("vegan"), dish.tags)
        assertEquals("4,57 €", dish.price.bed)
        assertEquals("4,86 €", dish.price.gast)
        assertEquals("2,43 €", dish.price.stud)
        assertEquals("1,Wz,So,Sel", dish.allergens)
        assertEquals(listOf("https://example.test/veg.png"), dish.images)
    }

    @Test
    fun parseDayReadsEmptyDayWithHinweisAndDetectsDifferentDate() {
        val raw = """{"datum":"2026-12-24","angefragt":"2026-12-24","gerichte":[],"hinweis":"Für diesen Tag ist noch kein Speiseplan online."}"""
        val day = MensaJson.parseDay(MensaJson.parse(raw) as JsonObject, "2026-12-24")

        assertNotNull(day)
        day!!
        assertTrue(day.loaded)
        assertTrue(day.dishes.isEmpty())
        assertEquals("Für diesen Tag ist noch kein Speiseplan online.", day.note)
        assertFalse(MensaJson.parseDay(MensaJson.parse(raw) as JsonObject, "2026-12-25")!!.matchesDate)
    }

    @Test
    fun parseDayRejectsUnknownResponses() {
        assertNull(MensaJson.parseDay(MensaJson.parse("""{"fehler":"kaputt"}""") as JsonObject, "2026-12-22"))
        assertNull(MensaJson.parseDay(MensaJson.parse("""{"datum":"2026-12-22"}""") as JsonObject, "2026-12-22"))
        assertNull(
            MensaJson.parseDay(
                MensaJson.parse("""{"datum":"2026-12-22","gerichte":null}""") as JsonObject,
                "2026-12-22",
            ),
        )
    }

    @Test
    fun cacheFormatRoundTripKeepsWeekAndDishes() {
        val day = MensaDay(
            date = "2026-12-22",
            datum = "2026-12-22",
            requested = "2026-12-22",
            dishes = listOf(
                MensaDish(
                    label = "Essen 1",
                    name = "Schweineragout",
                    tags = listOf("schwein"),
                    price = MensaPrice(bed = "4,83 €", gast = "7,26 €", stud = "3,63 €"),
                    allergens = "4,7,12,Wz,Mi,Sen,7,Wz,Ei",
                    images = listOf("https://example.test/s.png"),
                ),
            ),
            symbols = true,
            source = "gespeichert",
            loaded = true,
        )
        val week = MensaCachedWeek(
            weekStart = "2026-12-21",
            days = listOf(day),
            savedAt = 1234L,
        )

        val encoded = MensaCacheFormat.encode(listOf(week))
        val decoded = MensaCacheFormat.decode(encoded)

        assertEquals(1, decoded.size)
        val back = decoded.getValue("2026-12-21")
        assertEquals("2026-12-21", back.weekStart)
        assertEquals(1234L, back.savedAt)
        val backDay = back.days.single()
        assertTrue(backDay.loaded)
        assertEquals("2026-12-22", backDay.date)
        assertEquals("2026-12-22", backDay.datum)
        val backDish = backDay.dishes.single()
        assertEquals("Essen 1", backDish.label)
        assertEquals("Schweineragout", backDish.name)
        assertEquals(listOf("schwein"), backDish.tags)
        assertEquals("3,63 €", backDish.price.stud)
        assertEquals("4,7,12,Wz,Mi,Sen,7,Wz,Ei", backDish.allergens)
        assertEquals(listOf("https://example.test/s.png"), backDish.images)
    }

    @Test
    fun cacheFormatKeepsOnlyNewestWeeksAndRejectsWrongFormat() {
        val weeks = (1..8).map { index ->
            val monday = String.format("2026-01-%02d", index)
            MensaCachedWeek(
                weekStart = monday,
                days = listOf(MensaDay(date = monday, note = "Kein Plan", loaded = true)),
                savedAt = index.toLong(),
            )
        }

        val decoded = MensaCacheFormat.decode(MensaCacheFormat.encode(weeks))

        assertEquals(MensaCacheFormat.MAX_WEEKS, decoded.size)
        assertFalse(decoded.containsKey("2026-01-01"))
        assertFalse(decoded.containsKey("2026-01-02"))
        assertTrue(decoded.containsKey("2026-01-03"))
        assertTrue(decoded.containsKey("2026-01-08"))
        assertTrue(MensaCacheFormat.decode("kein json").isEmpty())
        assertTrue(MensaCacheFormat.decode("""{"format":"anders","formatVersion":1,"weeks":{}}""").isEmpty())
    }
}
