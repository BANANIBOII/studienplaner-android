package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserDataJsonTest {

    private val fixture = """
        {
          "events": [
            {
              "id": "e1", "name": "Mathe", "date": "2026-12-22", "start": 480, "end": 570,
              "room": "A1", "desc": "Vorlesung", "topicId": "t1", "cancelled": false,
              "short": "MA", "dozent": "Dr. X", "icsUid": "u1", "icsKey": "u1#1", "icsCal": "Plan",
              "reminders": [
                { "id": "r1", "before": 10, "title": "Erinnerung", "body": "", "repeat": "once", "on": true, "unknownReminder": "keep" }
              ],
              "futureEventField": "keep"
            }
          ],
          "modules": {
            "Mathe": {
              "color": "#2dd4bf", "archived": false, "grade": 2.3, "ects": 5,
              "topics": [
                {
                  "id": "t1", "title": "Vektorräume", "stand": "dran", "sicher": "wackelig", "prio": "hoch",
                  "aufschub": 1, "nichtHeute": "2026-12-21", "zuletzt": "2026-12-20", "wdhIv": 3,
                  "nextReview": "2026-12-25", "quote": { "r": 4, "g": 5, "datum": "2026-12-20" },
                  "luecken": [{ "id": "lg1", "text": "Basiswechsel", "done": false, "unknownGap": 1 }],
                  "kiNotiz": "KI-Notiz", "unknownTopic": "keep"
                }
              ],
              "notes": [
                {
                  "id": "n1", "date": "2026-12-22", "done": "Text der Mitschrift", "todo": "",
                  "unklar": "Lücke 1",
                  "unklarList": [{ "id": "u1", "text": "Lücke 1", "done": false, "unknownNoteGap": true }],
                  "created": 1766400000000, "topicId": "t1", "unknownNote": 7
                }
              ],
              "links": [{ "id": "l1", "title": "Skript", "url": "https://example.org", "unknownLink": true }],
              "kind": "vl", "zu": "", "notebookUrl": "https://notebook.example",
              "lernLog": { "2026-12-22": 2 },
              "unknownModule": { "nested": [1, 2, 3] }
            }
          },
          "todos": [
            {
              "id": "d1", "title": "Blatt 1", "type": "abgabe", "module": "Mathe", "priority": "hoch",
              "date": "2026-12-23", "endDate": "2026-12-24", "time": "10:00", "duration": 90,
              "done": false,
              "subs": [{ "id": "s1", "title": "Teil a", "done": true, "unknownSub": "keep" }],
              "unknownTodo": "keep"
            },
            {
              "id": "d2", "title": "Klausur Mathe", "type": "klausur", "priority": "mittel",
              "date": "2027-01-20", "done": false
            }
          ],
          "cards": [
            { "id": "c1", "title": "Moodle", "url": "https://moodle.example", "note": "Notiz", "color": "#f59e0b",
              "module": "Mathe", "nextReview": "2026-12-25", "wdhIv": 3, "unknownCard": 1 }
          ],
          "trash": [
            {
              "id": "tr1", "type": "topic",
              "data": { "topic": { "id": "t0", "title": "Alt" }, "noteIds": ["n0"] },
              "extra": { "module": "Mathe" }, "deletedAt": 1766400000000, "unknownTrash": "keep"
            }
          ],
          "settings": {
            "semester": "WiSe 2026/27",
            "plan": { "todo": "#60a5fa", "abgabe": "#f59e0b", "klausur": "#f43f5e", "done": "#22c55e", "unknownPlan": "x" },
            "presets": [{ "id": "p1", "name": "Eigen", "colors": { "dark": { "accent": "#111111" }, "light": {} }, "unknownPreset": "keep" }],
            "coachGoal": 3,
            "breaks": [{ "id": "b1", "name": "Ferien", "from": "2026-12-24", "to": "2027-01-06", "unknownBreak": true }],
            "kinds": [{ "id": "vl", "label": "Vorlesung", "unknownKind": "keep" }],
            "kindGone": { "k1": "Alt" },
            "planHead": "normal",
            "icsSync": { "at": 1766400000000, "name": "Plan", "added": 1, "updated": 2, "removed": 0 },
            "unknownSetting": { "a": 1 }
          },
          "updatedAt": 1766400000000,
          "geraetStand": { "dark": true, "unknownDevice": 1 },
          "futureRootField": { "x": [true, null, 2.5] }
        }
    """.trimIndent()

    private fun JsonElement?.text(): String? = (this as? JsonPrimitive)?.contentOrNull

    @Test
    fun parseMapsAllFieldsOfTheWebApp() {
        val data = UserDataJson.parse(fixture)

        val event = data.events.single()
        assertEquals("e1", event.id)
        assertEquals("Mathe", event.name)
        assertEquals("2026-12-22", event.date)
        assertEquals(480, event.start)
        assertEquals(570, event.end)
        assertEquals("A1", event.room)
        assertEquals("Vorlesung", event.desc)
        assertEquals("t1", event.topicId)
        assertEquals(false, event.cancelled)
        assertEquals("MA", event.short)
        assertEquals("Dr. X", event.dozent)
        assertEquals("u1", event.icsUid)
        assertEquals("u1#1", event.icsKey)
        assertEquals("Plan", event.icsCal)
        val reminder = event.reminders!!.single()
        assertEquals("r1", reminder.id)
        assertEquals(10, reminder.before)
        assertEquals("Erinnerung", reminder.title)
        assertEquals("once", reminder.repeat)
        assertEquals(true, reminder.on)
        assertEquals("keep", reminder.extras["unknownReminder"].text())

        val module = data.modules.getValue("Mathe")
        assertEquals("#2dd4bf", module.color)
        assertEquals(false, module.archived)
        assertEquals(2.3, module.grade!!, 0.0001)
        assertEquals(5.0, module.ects!!, 0.0001)
        assertEquals("vl", module.kind)
        assertEquals("", module.zu)
        assertEquals("https://notebook.example", module.notebookUrl)
        assertEquals(2, module.lernLog!!["2026-12-22"])
        assertEquals("nested", (module.extras["unknownModule"] as JsonObject).keys.single())

        val topic = module.topics.single()
        assertEquals("t1", topic.id)
        assertEquals("Vektorräume", topic.title)
        assertEquals("dran", topic.stand)
        assertEquals("wackelig", topic.sicher)
        assertEquals("hoch", topic.prio)
        assertEquals(1, topic.aufschub)
        assertEquals("2026-12-21", topic.nichtHeute)
        assertEquals("2026-12-20", topic.zuletzt)
        assertEquals(3, topic.wdhIv)
        assertEquals("2026-12-25", topic.nextReview)
        assertEquals(4, topic.quote?.r)
        assertEquals(5, topic.quote?.g)
        assertEquals("2026-12-20", topic.quote?.datum)
        val gap = topic.luecken!!.single()
        assertEquals("lg1", gap.id)
        assertEquals("Basiswechsel", gap.text)
        assertEquals(false, gap.done)
        assertEquals("KI-Notiz", topic.kiNotiz)
        assertEquals("keep", topic.extras["unknownTopic"].text())

        val note = module.notes.single()
        assertEquals("n1", note.id)
        assertEquals("2026-12-22", note.date)
        assertEquals("Text der Mitschrift", note.done)
        assertEquals("", note.todo)
        assertEquals("Lücke 1", note.unklar)
        val noteGap = note.unklarList!!.single()
        assertEquals("u1", noteGap.id)
        assertEquals("Lücke 1", noteGap.text)
        assertEquals(false, noteGap.done)
        assertEquals(true, noteGap.extras.containsKey("unknownNoteGap"))
        assertEquals(1766400000000L, note.created)
        assertEquals("t1", note.topicId)
        assertNull(note.checked)

        val link = module.links!!.single()
        assertEquals("l1", link.id)
        assertEquals("Skript", link.title)
        assertEquals("https://example.org", link.url)
        assertTrue(link.extras.containsKey("unknownLink"))

        val todoAbgabe = data.todos[0]
        assertEquals("d1", todoAbgabe.id)
        assertEquals("abgabe", todoAbgabe.type)
        assertEquals("Mathe", todoAbgabe.module)
        assertEquals("hoch", todoAbgabe.priority)
        assertEquals("2026-12-23", todoAbgabe.date)
        assertEquals("2026-12-24", todoAbgabe.endDate)
        assertEquals("10:00", todoAbgabe.time)
        assertEquals(90, todoAbgabe.duration)
        assertEquals(false, todoAbgabe.done)
        val subtask = todoAbgabe.subs!!.single()
        assertEquals("Teil a", subtask.title)
        assertEquals(true, subtask.done)
        assertTrue(subtask.extras.containsKey("unknownSub"))
        assertTrue(todoAbgabe.extras.containsKey("unknownTodo"))

        val todoKlausur = data.todos[1]
        assertEquals("klausur", todoKlausur.type)
        assertEquals("2027-01-20", todoKlausur.date)
        assertNull(todoKlausur.module)
        assertNull(todoKlausur.subs)

        val card = data.cards.single()
        assertEquals("c1", card.id)
        assertEquals("Moodle", card.title)
        assertEquals("https://moodle.example", card.url)
        assertEquals("Notiz", card.note)
        assertEquals("#f59e0b", card.color)
        assertEquals("Mathe", card.module)
        assertEquals("2026-12-25", card.nextReview)
        assertEquals(3, card.wdhIv)
        assertEquals(1, (card.extras["unknownCard"] as JsonPrimitive).content.toInt())

        val trash = data.trash.single()
        assertEquals("tr1", trash.id)
        assertEquals("topic", trash.type)
        assertTrue(trash.data is JsonObject)
        assertEquals("Mathe", (trash.extra as JsonObject)["module"].text())
        assertEquals(1766400000000L, trash.deletedAt)
        assertEquals("keep", trash.extras["unknownTrash"].text())

        val settings = data.settings
        assertEquals("WiSe 2026/27", settings.semester)
        assertEquals("#60a5fa", settings.plan?.todo)
        assertEquals("#f59e0b", settings.plan?.abgabe)
        assertEquals("#f43f5e", settings.plan?.klausur)
        assertEquals("#22c55e", settings.plan?.done)
        assertEquals("x", settings.plan?.extras?.get("unknownPlan").text())
        assertEquals(3, settings.coachGoal)
        val preset = settings.presets!!.single()
        assertEquals("p1", preset.id)
        assertEquals("Eigen", preset.name)
        assertNotNull(preset.colors?.get("dark"))
        assertTrue(preset.extras.containsKey("unknownPreset"))
        val entry = settings.breaks!!.single()
        assertEquals("Ferien", entry.name)
        assertEquals("2026-12-24", entry.from)
        assertEquals("2027-01-06", entry.to)
        assertTrue(entry.extras.containsKey("unknownBreak"))
        val kind = settings.kinds!!.single()
        assertEquals("vl", kind.id)
        assertEquals("Vorlesung", kind.label)
        assertTrue(kind.extras.containsKey("unknownKind"))
        assertEquals("Alt", settings.kindGone!!["k1"])
        assertEquals("normal", settings.planHead)
        assertEquals("Plan", settings.icsSync?.get("name").text())
        assertTrue(settings.extras.containsKey("unknownSetting"))

        assertEquals(1766400000000L, data.updatedAt)
        assertEquals("1", (data.extras["geraetStand"] as JsonObject)["unknownDevice"].text())
        assertTrue(data.extras.containsKey("futureRootField"))
    }

    @Test
    fun roundTripKeepsAllFieldsAndUnknownFields() {
        val original = Json.parseToJsonElement(fixture).jsonObject
        val parsed = UserDataJson.parse(fixture)
        val written = UserDataJson.toJson(parsed)

        assertTrue("Roundtrip muss feldgleich sein", jsonEquals(original, written))

        // Auch nach einem zweiten Durchlauf bleibt alles erhalten.
        val again = UserDataJson.toJson(UserDataJson.parse(UserDataJson.encode(parsed)))
        assertTrue(jsonEquals(original, again))
    }

    @Test
    fun legacyHistoryAndFutureAreDroppedButOtherUnknownRootFieldsStay() {
        val text = """
            {"events":[],"modules":{},"todos":[],"cards":[],"trash":[],"settings":{},"updatedAt":1,
             "history":[1],"future":[2],"keepMe":true}
        """.trimIndent()
        val data = UserDataJson.parse(text)
        assertFalse(data.extras.containsKey("history"))
        assertFalse(data.extras.containsKey("future"))
        assertEquals("true", data.extras["keepMe"].text())
        val written = UserDataJson.toJson(data)
        assertFalse(written.containsKey("history"))
        assertFalse(written.containsKey("future"))
        assertEquals("true", written["keepMe"].text())
    }

    @Test
    fun moduleLevelGapsAreReadAndWritten() {
        val text = """
            {"modules":{"Mathe":{"color":"#2dd4bf","ects":5,"topics":[],"notes":[],
             "luecken":[{"id":"mg1","text":"Modullücke","done":true,"unknownGap":1}],
             "unknownModule":"keep"}}}
        """.trimIndent()
        val data = UserDataJson.parse(text)
        val module = data.modules.getValue("Mathe")
        val gap = module.luecken!!.single()
        assertEquals("mg1", gap.id)
        assertEquals("Modullücke", gap.text)
        assertTrue(gap.done)
        assertEquals("1", gap.extras["unknownGap"].text())
        assertEquals("keep", module.extras["unknownModule"].text())

        val written = UserDataJson.toJson(data)
        val original = Json.parseToJsonElement(text).jsonObject
        assertTrue(jsonEquals(original["modules"]!!, written["modules"]!!))
    }
}
