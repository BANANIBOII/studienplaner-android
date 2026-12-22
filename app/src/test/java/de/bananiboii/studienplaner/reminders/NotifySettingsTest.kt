package de.bananiboii.studienplaner.reminders

import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Settings
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.data.UserDataEdits
import de.bananiboii.studienplaner.data.UserDataJson
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotifySettingsTest {

    private fun parse(raw: String): JsonObject = Json.parseToJsonElement(raw).jsonObject

    @Test
    fun parseReadsWebFieldsAndFallsBackToDefaults() {
        val empty = NotifySettings.parse(null)
        assertEquals(15, empty.lead)
        assertTrue(empty.fristenOn)
        assertEquals(8 * 60, empty.fristenTimeMinutes)
        assertTrue(empty.mods.isEmpty())

        val full = NotifySettings.parse(
            parse(
                """{"lead":30,"mods":{"Mathe":{"on":true,"lead":45},"Physik":{"on":false}},"fristen":{"on":false,"time":"07:45"}}""",
            ),
        )
        assertEquals(30, full.lead)
        assertEquals(ModuleNotifySetting(on = true, lead = 45), full.mods["Mathe"])
        assertEquals(ModuleNotifySetting(on = false, lead = null), full.mods["Physik"])
        assertFalse(full.fristenOn)
        assertEquals(7 * 60 + 45, full.fristenTimeMinutes)
        assertEquals(45, full.moduleEffectiveLead("Mathe"))
        assertEquals(30, full.moduleEffectiveLead("Physik"))
        assertEquals(30, full.moduleEffectiveLead("Unbekannt"))

        val clamped = NotifySettings.parse(parse("""{"lead":999,"mods":{"Mathe":{"on":true,"lead":-5}}}"""))
        assertEquals(180, clamped.lead)
        assertEquals(0, clamped.mods["Mathe"]?.lead)
    }

    @Test
    fun editsPreserveOtherWebFieldsAndRoundTripThroughUserDataJson() {
        val raw = parse(
            """{"lead":15,"quiet":{"on":true,"from":"22:00","to":"07:00"},"mensa":{"on":true,"time":"07:30"},"custom":[{"id":"c1"}],"mods":{"Mathe":{"on":true,"lead":20,"extra":"x"}},"fristen":{"on":true,"time":"08:00","note":"y"}}""",
        )
        var notify = NotifySettingsEdits.setGlobalLead(raw, 500)
        assertEquals(180, NotifySettings.parse(notify).lead)
        notify = NotifySettingsEdits.setModuleOn(notify, "Mathe", false)
        assertEquals(false, NotifySettings.parse(notify).mods["Mathe"]?.on)
        assertEquals(20, NotifySettings.parse(notify).mods["Mathe"]?.lead)
        notify = NotifySettingsEdits.setModuleLead(notify, "Mathe", null)
        assertEquals(JsonNull, notify["mods"]?.jsonObject?.get("Mathe")?.jsonObject?.get("lead"))
        notify = NotifySettingsEdits.setModuleLead(notify, "Neu", 25)
        notify = NotifySettingsEdits.setModuleOn(notify, "Neu", true)
        assertEquals(25, NotifySettings.parse(notify).mods["Neu"]?.lead)
        assertTrue(NotifySettings.parse(notify).mods["Neu"]?.on == true)
        notify = NotifySettingsEdits.setFristenOn(notify, false)
        notify = NotifySettingsEdits.setFristenTime(notify, 7 * 60 + 5)
        assertEquals("07:05", notify["fristen"]?.jsonObject?.get("time")?.jsonPrimitive?.content)
        assertFalse(NotifySettings.parse(notify).fristenOn)

        // Übrige Web-Felder und unbekannte Felder bleiben erhalten.
        assertTrue(notify.containsKey("quiet"))
        assertTrue(notify.containsKey("mensa"))
        assertTrue(notify.containsKey("custom"))
        assertEquals("x", notify["mods"]?.jsonObject?.get("Mathe")?.jsonObject?.get("extra")?.jsonPrimitive?.content)
        assertEquals("y", notify["fristen"]?.jsonObject?.get("note")?.jsonPrimitive?.content)

        // Über UserDataEdits ändern und über UserDataJson speichern und wieder lesen.
        val doc = UserData(settings = Settings(semester = "SoSe 2027", notify = raw))
        val updated = UserDataEdits.updateNotify(doc, 1_000L) { NotifySettingsEdits.setModuleOn(it, "Mathe", false) }
        assertEquals("SoSe 2027", updated.settings.semester)
        val roundTrip = UserDataJson.parse(UserDataJson.toJson(updated))
        assertEquals(false, NotifySettings.parse(roundTrip.settings.notify).mods["Mathe"]?.on)
        assertEquals(
            "x",
            roundTrip.settings.notify?.get("mods")?.jsonObject?.get("Mathe")?.jsonObject?.get("extra")?.jsonPrimitive?.content,
        )
        assertTrue(roundTrip.settings.notify?.containsKey("quiet") == true)

        // Unveränderte Änderung erzeugt kein neues Dokument.
        val unchanged = UserDataEdits.updateNotify(updated, 2_000L) { it }
        assertEquals(updated, unchanged)
    }

    @Test
    fun parseReadsQuietBriefingAndCustomReminders() {
        val defaults = NotifySettings.parse(null)
        assertFalse(defaults.quiet.on)
        assertEquals(22 * 60, defaults.quiet.fromMinutes)
        assertEquals(7 * 60, defaults.quiet.toMinutes)
        assertFalse(defaults.briefing.on)
        assertEquals(7 * 60, defaults.briefing.timeMinutes)
        assertTrue(defaults.custom.isEmpty())

        val parsed = NotifySettings.parse(
            parse(
                """{"quiet":{"on":true,"from":"23:15","to":"06:30"},"briefing":{"on":true,"time":"06:45"},"custom":[{"id":"c1","title":"Losgehen","body":"Bus","time":"07:30","days":[1,3,5],"on":true},{"id":"c2","title":"Einmal","time":"09:00","date":"2026-12-24","on":false,"kw":"even"},{"id":"daily-briefing","title":"Tagesbriefing","time":"07:00","days":[0,1,2,3,4,5,6],"briefing":true},{"title":"ohne id"}]}""",
            ),
        )
        assertTrue(parsed.quiet.on)
        assertEquals(23 * 60 + 15, parsed.quiet.fromMinutes)
        assertEquals(6 * 60 + 30, parsed.quiet.toMinutes)
        assertTrue(parsed.briefing.on)
        assertEquals(6 * 60 + 45, parsed.briefing.timeMinutes)
        assertEquals(3, parsed.custom.size)
        val first = parsed.custom[0]
        assertEquals("c1", first.id)
        assertEquals("Losgehen", first.title)
        assertEquals("Bus", first.body)
        assertEquals(7 * 60 + 30, first.timeMinutes)
        assertEquals(setOf(1, 3, 5), first.days)
        assertEquals(null, first.date)
        assertEquals(true, first.on)
        assertFalse(first.briefing)
        val second = parsed.custom[1]
        assertEquals("2026-12-24", second.date)
        assertEquals("even", second.kw)
        assertFalse(second.on)
        assertTrue(parsed.custom[2].briefing)
    }

    @Test
    fun editsForQuietBriefingAndCustomPreserveOtherFields() {
        val raw = parse(
            """{"lead":15,"quiet":{"on":false,"from":"22:00","to":"07:00","note":"q"},"briefing":{"on":false,"time":"07:00","x":1},"custom":[{"id":"c1","title":"Alt","time":"07:30","days":[1],"extra":"keep"}],"mensa":{"on":true}}""",
        )
        var notify = NotifySettingsEdits.setQuietOn(raw, true)
        notify = NotifySettingsEdits.setQuietFrom(notify, 23 * 60)
        notify = NotifySettingsEdits.setQuietTo(notify, 6 * 60 + 5)
        notify = NotifySettingsEdits.setBriefingOn(notify, true)
        notify = NotifySettingsEdits.setBriefingTime(notify, 6 * 60 + 50)
        var parsed = NotifySettings.parse(notify)
        assertTrue(parsed.quiet.on)
        assertEquals("23:00", notify["quiet"]?.jsonObject?.get("from")?.jsonPrimitive?.content)
        assertEquals("06:05", notify["quiet"]?.jsonObject?.get("to")?.jsonPrimitive?.content)
        assertEquals("q", notify["quiet"]?.jsonObject?.get("note")?.jsonPrimitive?.content)
        assertTrue(parsed.briefing.on)
        assertEquals(6 * 60 + 50, parsed.briefing.timeMinutes)
        assertEquals("1", notify["briefing"]?.jsonObject?.get("x")?.jsonPrimitive?.content)

        notify = NotifySettingsEdits.upsertCustom(
            notify,
            CustomReminder(id = "c1", title = "Neu", body = "Text", timeMinutes = 8 * 60, days = setOf(2, 4), on = true),
        )
        parsed = NotifySettings.parse(notify)
        assertEquals(1, parsed.custom.size)
        assertEquals("Neu", parsed.custom[0].title)
        assertEquals(setOf(2, 4), parsed.custom[0].days)
        assertEquals("keep", notify["custom"]?.let { (it as kotlinx.serialization.json.JsonArray)[0] }?.jsonObject?.get("extra")?.jsonPrimitive?.content)

        notify = NotifySettingsEdits.upsertCustom(
            notify,
            CustomReminder(id = "c2", title = "Einmal", timeMinutes = 9 * 60, date = "2026-12-24", on = true),
        )
        parsed = NotifySettings.parse(notify)
        assertEquals(2, parsed.custom.size)
        assertEquals("2026-12-24", parsed.custom[1].date)
        assertEquals(emptySet<Int>(), parsed.custom[1].days)

        notify = NotifySettingsEdits.setCustomOn(notify, "c1", false)
        assertFalse(NotifySettings.parse(notify).custom[0].on)
        assertEquals("keep", (notify["custom"] as kotlinx.serialization.json.JsonArray)[0].jsonObject["extra"]?.jsonPrimitive?.content)
        notify = NotifySettingsEdits.deleteCustom(notify, "c1")
        parsed = NotifySettings.parse(notify)
        assertEquals(listOf("c2"), parsed.custom.map { it.id })
        assertTrue(notify.containsKey("mensa"))
        assertEquals(raw, NotifySettingsEdits.deleteCustom(raw, "unbekannt"))
    }

    @Test
    fun moduleOptionsUseWebDefaultByKindAndExplicitSwitch() {
        val data = UserData(
            events = listOf(
                Event(id = "e1", name = "Mathe", date = "2026-12-23"),
                Event(id = "e2", name = "Übung Mathe", date = "2026-12-24"),
                Event(id = "e3", name = "Tutorium Physik", date = "2026-12-24"),
            ),
            modules = mapOf(
                "Mathe" to Module(kind = "vl"),
                "Übung Mathe" to Module(kind = "ueb"),
                "Tutorium Physik" to Module(kind = "tut"),
                "Seminar" to Module(kind = "sonst"),
            ),
        )
        val notify = NotifySettings.parse(
            parse("""{"mods":{"Übung Mathe":{"on":true,"lead":5},"Mathe":{"on":false}}}"""),
        )
        val options = NotifySettings.moduleOptions(data, notify)
        assertEquals(listOf("Mathe", "Seminar", "Tutorium Physik", "Übung Mathe"), options.map { it.name })
        val byName = options.associateBy { it.name }
        assertEquals(false, byName.getValue("Mathe").on)
        assertEquals(true, byName.getValue("Mathe").defaultOn)
        assertEquals(true, byName.getValue("Übung Mathe").on)
        assertEquals(false, byName.getValue("Übung Mathe").defaultOn)
        assertEquals(5, byName.getValue("Übung Mathe").lead)
        assertEquals(false, byName.getValue("Tutorium Physik").on)
        assertEquals(false, byName.getValue("Seminar").on)

        // Ohne Eintrag: Vorlesung an, Übung/Tutorium/Sonstiges aus.
        val plain = NotifySettings.moduleOptions(data, NotifySettings.parse(null)).associateBy { it.name }
        assertEquals(true, plain.getValue("Mathe").on)
        assertEquals(false, plain.getValue("Übung Mathe").on)
        assertEquals(false, plain.getValue("Tutorium Physik").on)
        assertEquals(false, plain.getValue("Seminar").on)
    }

    @Test
    fun moduleKindFallsBackToNameAndDescriptionLikeWeb() {
        val data = UserData(
            events = listOf(Event(id = "e", name = "Analysis", desc = "Art: Übung")),
            modules = mapOf("Linear" to Module(kind = "tut"), "Algebra" to Module()),
        )

        assertEquals("ueb", NotifySettings.moduleKindOf("Analysis", data))
        assertEquals("tut", NotifySettings.moduleKindOf("Linear", data))
        assertEquals("vl", NotifySettings.moduleKindOf("Algebra", data))
        assertEquals("vl", NotifySettings.moduleKindOf("Unbekannt", data))
        assertTrue(NotifySettings.moduleOn("Algebra", data))
        assertFalse(NotifySettings.moduleOn("Analysis", data))
    }
}
