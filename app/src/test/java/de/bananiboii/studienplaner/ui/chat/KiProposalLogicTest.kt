package de.bananiboii.studienplaner.ui.chat

import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.KiChatMessage
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Settings
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.data.UserDataJson
import de.bananiboii.studienplaner.reminders.NotifySettings
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KiProposalLogicTest {

    private fun s(value: String): JsonElement = JsonPrimitive(value)
    private fun n(value: Int): JsonElement = JsonPrimitive(value)
    private fun b(value: Boolean): JsonElement = JsonPrimitive(value)
    private fun obj(vararg pairs: Pair<String, JsonElement>): JsonObject = JsonObject(mapOf(*pairs))

    private fun message(id: String = "m1", v: JsonElement?, rolle: String = "assistant") = KiChatMessage(
        id = id,
        rolle = rolle,
        text = "Antwort",
        vorschlag = v,
        erstellt = "2026-12-22T10:00:00Z",
    )

    private fun baseDoc(): UserData = UserData(
        events = listOf(
            Event(id = "e1", name = "Mathe", date = "2026-12-22", start = 480, end = 540, room = "A1"),
            Event(id = "e2", name = "Mathe", date = "2026-12-29", start = 480, end = 540, cancelled = false),
            Event(id = "e3", name = "Physik", date = "2026-12-22", start = 600, end = 660),
            Event(id = "e4", name = "Mathe", date = "2027-01-05", start = 480, end = 540, cancelled = true),
        ),
        modules = mapOf(
            "Mathe" to Module(color = "#111111"),
            "Physik" to Module(color = "#222222"),
        ),
        todos = listOf(
            Todo(id = "t1", title = "Aufgabe 1", date = "2026-12-22", time = "09:00"),
            Todo(id = "t2", title = "Fertig", done = true),
        ),
        settings = Settings(notify = obj("lead" to n(30))),
    )

    // ---------- Karte ----------

    @Test
    fun normalCardMatchesWebWords() {
        val card = KiProposalLogic.card(
            message(
                v = obj(
                    "typ" to s("anlegen"),
                    "art" to s("todo"),
                    "titel" to s("Lernen"),
                    "datum" to s("2026-12-22"),
                    "uhrzeit" to s("10:00"),
                ),
            ),
        )
        assertNotNull(card)
        assertEquals("To-Do", card!!.kopf)
        assertEquals("Lernen", card.titel)
        assertEquals("Di., 22.12. um 10:00 Uhr", card.zeile)
        assertEquals("", card.rep)
        assertEquals("Anlegen", card.actionLabel)
        assertTrue(card.editable)
        assertFalse(card.special)
    }

    @Test
    fun reminderCardShowsRepeatAndWithoutDateLabel() {
        val card = KiProposalLogic.card(
            message(
                v = obj(
                    "typ" to s("anlegen"),
                    "art" to s("erinnerung"),
                    "titel" to s("Wäsche"),
                    "wiederholung" to s("woechentlich"),
                ),
            ),
        )
        assertNotNull(card)
        assertEquals("Erinnerung", card!!.kopf)
        assertEquals("ohne Datum", card.zeile)
        assertEquals(" · jede Woche", card.rep)
        assertEquals("Anlegen", card.actionLabel)

        val unknownRepeat = KiProposalLogic.card(
            message(v = obj("typ" to s("anlegen"), "art" to s("erinnerung"), "titel" to s("X"), "wiederholung" to s("foo"))),
        )
        assertEquals(" · einmalig", unknownRepeat!!.rep)
    }

    @Test
    fun doneAndMoveCardsUseGoalTitleAndActionLabel() {
        val done = KiProposalLogic.card(
            message(
                v = obj(
                    "typ" to s("erledigt"),
                    "ziel_id" to s("t1"),
                    "ziel_titel" to s("Aufgabe 1"),
                    "datum" to s("2026-12-22"),
                ),
            ),
        )
        assertNotNull(done)
        assertEquals("Als erledigt markieren", done!!.kopf)
        assertEquals("Aufgabe 1", done.titel)
        assertEquals("", done.zeile)
        assertEquals("Ausführen", done.actionLabel)
        assertFalse(done.editable)

        val moveEmpty = KiProposalLogic.card(
            message(v = obj("typ" to s("verschieben"), "ziel_id" to s("t1"), "ziel_titel" to s("Aufgabe 1"))),
        )
        assertEquals("Verschieben", moveEmpty!!.kopf)
        assertEquals("", moveEmpty.zeile)
        assertEquals("Ausführen", moveEmpty.actionLabel)
        assertFalse(moveEmpty.editable)

        val moveWithTime = KiProposalLogic.card(
            message(
                v = obj(
                    "typ" to s("verschieben"),
                    "ziel_titel" to s("Aufgabe 1"),
                    "datum" to s("2026-12-23"),
                    "uhrzeit" to s("08:15"),
                ),
            ),
        )
        assertEquals("Mi., 23.12. um 08:15 Uhr", moveWithTime!!.zeile)
    }

    @Test
    fun specialCardsMatchWebWords() {
        val note = KiProposalLogic.card(
            message(
                v = obj(
                    "typ" to s("notiz"),
                    "modul" to s("Mathe"),
                    "datum" to s("2026-12-22"),
                    "text" to s("Satz des Pythagoras"),
                ),
            ),
        )
        assertEquals("Notiz", note!!.kopf)
        assertEquals("Mathe", note.titel)
        assertEquals("Di., 22.12. · Satz des Pythagoras", note.zeile)
        assertEquals("Anlegen", note.actionLabel)
        assertTrue(note.special)
        assertFalse(note.editable)

        val ausfall = KiProposalLogic.card(
            message(
                v = obj(
                    "typ" to s("termin_ausfall"),
                    "modul" to s("Mathe"),
                    "von" to s("2026-12-22"),
                    "bis" to s("2026-12-29"),
                    "ersatz_datum" to s("2026-12-23"),
                    "ersatz_uhrzeit" to s("14:00"),
                ),
            ),
        )
        assertEquals("Vorlesung ausfallen lassen", ausfall!!.kopf)
        assertEquals("Mathe", ausfall.titel)
        assertEquals("Di., 22.12. – Di., 29.12. → Ersatz Mi., 23.12. um 14:00", ausfall.zeile)
        assertEquals("Ausführen", ausfall.actionLabel)

        val sameDay = KiProposalLogic.card(
            message(
                v = obj(
                    "typ" to s("termin_verschieben"),
                    "modul" to s("Mathe"),
                    "von" to s("2026-12-22"),
                    "bis" to s("2026-12-22"),
                    "ersatz_datum" to s("2026-12-23"),
                ),
            ),
        )
        assertEquals("Vorlesung verschieben", sameDay!!.kopf)
        assertEquals("Di., 22.12. → Ersatz Mi., 23.12.", sameDay.zeile)

        val wieder = KiProposalLogic.card(
            message(
                v = obj(
                    "typ" to s("termin_wiederherstellen"),
                    "modul" to s("Mathe"),
                    "von" to s("2027-01-05"),
                    "bis" to s("2027-01-05"),
                    "ersatz_datum" to s("2027-01-06"),
                ),
            ),
        )
        assertEquals("Ausfall zurücknehmen", wieder!!.kopf)
        assertEquals("Di., 05.01.", wieder.zeile)
    }

    @Test
    fun doneCardIsHiddenAndCalendarDateOnlyForDoneProposals() {
        val done = message(
            v = obj("typ" to s("anlegen"), "art" to s("todo"), "titel" to s("X"), "erledigt" to b(true), "ziel_datum" to s("2026-12-22")),
        )
        assertNull(KiProposalLogic.card(done))
        assertEquals("2026-12-22", KiProposalLogic.calendarIso(done))

        val doneWithoutDate = message(v = obj("typ" to s("erledigt"), "erledigt" to b(true)))
        assertNull(KiProposalLogic.card(doneWithoutDate))
        assertNull(KiProposalLogic.calendarIso(doneWithoutDate))

        val open = message(v = obj("typ" to s("anlegen"), "art" to s("todo"), "titel" to s("X")))
        assertNull(KiProposalLogic.calendarIso(open))
        assertNull(KiProposalLogic.card(message(rolle = "user", v = obj("typ" to s("anlegen")))))
        assertNull(KiProposalLogic.card(message(v = JsonNull)))
        assertNull(KiProposalLogic.card(message(v = null)))
    }

    // ---------- Prüfung und Bestätigung ----------

    @Test
    fun problemTextsMatchWeb() {
        val doc = baseDoc()
        assertEquals("Der Vorschlag ist unvollständig. Bitte neu formulieren.", KiProposalLogic.problem(null, doc))
        assertEquals(
            "Der Text der Notiz fehlt. Bitte über „Bearbeiten“ ergänzen.",
            KiProposalLogic.problem(obj("typ" to s("notiz"), "modul" to s("Mathe"), "datum" to s("2026-12-22")), doc),
        )
        assertEquals(
            "Das Modul der Notiz ist unklar. Bitte über „Bearbeiten“ ein vorhandenes Modul wählen.",
            KiProposalLogic.problem(obj("typ" to s("notiz"), "text" to s("Hi"), "modul" to s("Neu"), "datum" to s("2026-12-22")), doc),
        )
        assertEquals(
            "Das Datum der Notiz fehlt.",
            KiProposalLogic.problem(obj("typ" to s("notiz"), "text" to s("Hi"), "modul" to s("Mathe"), "datum" to s("22.12.2026")), doc),
        )
        assertEquals(
            "Welche Vorlesung gemeint ist, ist unklar.",
            KiProposalLogic.problem(obj("typ" to s("termin_ausfall"), "von" to s("2026-12-22")), doc),
        )
        assertEquals(
            "Das Datum der Vorlesung fehlt.",
            KiProposalLogic.problem(obj("typ" to s("termin_ausfall"), "modul" to s("Mathe"), "von" to s("")), doc),
        )
        assertEquals(
            "Die gemeinte Aufgabe gibt es nicht mehr.",
            KiProposalLogic.problem(obj("typ" to s("erledigt"), "ziel_id" to s("fehlt")), doc),
        )
        assertEquals(
            "Diese Aufgabe ist schon erledigt.",
            KiProposalLogic.problem(obj("typ" to s("erledigt"), "ziel_id" to s("t2")), doc),
        )
        assertEquals(
            "Der Titel fehlt. Bitte über „Bearbeiten“ ergänzen.",
            KiProposalLogic.problem(obj("typ" to s("anlegen"), "titel" to s("  ")), doc),
        )
        assertEquals(
            "Das Datum ist ungültig.",
            KiProposalLogic.problem(obj("typ" to s("anlegen"), "titel" to s("X"), "datum" to s("22.12.2026")), doc),
        )
        assertEquals("", KiProposalLogic.problem(obj("typ" to s("anlegen"), "titel" to s("X")), doc))
        assertEquals("", KiProposalLogic.problem(obj("typ" to s("verschieben"), "ziel_id" to s("t2")), doc))
        assertEquals(
            "",
            KiProposalLogic.problem(
                obj("typ" to s("notiz"), "text" to s("Hi"), "modul" to s("Mathe"), "datum" to s("2026-12-22")),
                doc,
            ),
        )
    }

    @Test
    fun confirmationTextsMatchWeb() {
        val doc = baseDoc()
        assertEquals(
            "Neue To-Do: „Lernen“ am 22.12.2026 um 10:00 · Mathe.\n\nÜbernehmen?",
            KiProposalLogic.confirmationText(
                obj(
                    "typ" to s("anlegen"),
                    "art" to s("todo"),
                    "titel" to s("Lernen"),
                    "datum" to s("2026-12-22"),
                    "uhrzeit" to s("10:00"),
                    "modul" to s("Mathe"),
                ),
                doc,
                "2026-12-22",
            ),
        )
        assertEquals(
            "Neue Aufgabe: „Lernen“ am 22.12.2026.\n\nÜbernehmen?",
            KiProposalLogic.confirmationText(
                obj("typ" to s("anlegen"), "art" to s("foo"), "titel" to s("Lernen")),
                doc,
                "2026-12-22",
            ),
        )
        assertEquals(
            "Neue Abgabe: „Lernen“ am 22.12.2026 · Neu.\n\n" +
                "Hinweis: „Neu“ gibt es noch nicht und wird neu angelegt.\n\n" +
                "Hinweis: Eine gleichnamige offene Aufgabe gibt es an diesem Tag schon.\n\nÜbernehmen?",
            KiProposalLogic.confirmationText(
                obj(
                    "typ" to s("anlegen"),
                    "art" to s("abgabe"),
                    "titel" to s("Lernen"),
                    "datum" to s("2026-12-22"),
                    "modul" to s("Neu"),
                ),
                doc.copy(
                    todos = doc.todos + Todo(id = "t3", title = " lernen ", date = "2026-12-22", done = false),
                ),
                "2026-12-22",
            ),
        )
        assertEquals(
            "Erinnerung „Wäsche“ am 22.12.2026 um 08:00.\n\nÜbernehmen?",
            KiProposalLogic.confirmationText(
                obj("typ" to s("anlegen"), "art" to s("erinnerung"), "titel" to s("Wäsche"), "datum" to s("2026-12-22")),
                doc,
                "2026-12-22",
            ),
        )
        assertEquals(
            "Erinnerung „Wäsche“ um 07:30 (wiederholt).\n\nÜbernehmen?",
            KiProposalLogic.confirmationText(
                obj(
                    "typ" to s("anlegen"),
                    "art" to s("erinnerung"),
                    "titel" to s("Wäsche"),
                    "uhrzeit" to s("07:30"),
                    "wiederholung" to s("woechentlich"),
                ),
                doc,
                "2026-12-22",
            ),
        )
        assertEquals(
            "Notiz zu „Mathe“ am 22.12.2026:\n„Satz des Pythagoras“\n\nÜbernehmen?",
            KiProposalLogic.confirmationText(
                obj(
                    "typ" to s("notiz"),
                    "modul" to s("Mathe"),
                    "datum" to s("2026-12-22"),
                    "text" to s("Satz des Pythagoras"),
                ),
                doc,
                "2026-12-22",
            ),
        )
        assertEquals(
            "Vorlesung „Mathe“ am 22.12.2026 als ausgefallen eintragen.\n\nÜbernehmen?",
            KiProposalLogic.confirmationText(
                obj("typ" to s("termin_ausfall"), "modul" to s("Mathe"), "von" to s("2026-12-22"), "bis" to s("2026-12-22")),
                doc,
                "2026-12-22",
            ),
        )
        assertEquals(
            "Vorlesung „Mathe“ vom 22.12.2026 auf 23.12.2026 verschieben.\n\nÜbernehmen?",
            KiProposalLogic.confirmationText(
                obj(
                    "typ" to s("termin_verschieben"),
                    "modul" to s("Mathe"),
                    "von" to s("2026-12-22"),
                    "ersatz_datum" to s("2026-12-23"),
                ),
                doc,
                "2026-12-22",
            ),
        )
        assertEquals(
            "Vorlesung „Mathe“ vom 22.12.2026 auf einen neuen Termin verschieben.\n\nÜbernehmen?",
            KiProposalLogic.confirmationText(
                obj("typ" to s("termin_verschieben"), "modul" to s("Mathe"), "von" to s("2026-12-22")),
                doc,
                "2026-12-22",
            ),
        )
        assertEquals(
            "Vorlesung „Mathe“ am 05.01.2027 wiederherstellen.\n\nÜbernehmen?",
            KiProposalLogic.confirmationText(
                obj("typ" to s("termin_wiederherstellen"), "modul" to s("Mathe"), "von" to s("2027-01-05")),
                doc,
                "2026-12-22",
            ),
        )
        assertEquals(
            "„Aufgabe 1“ als erledigt markieren.\n\nÜbernehmen?",
            KiProposalLogic.confirmationText(obj("typ" to s("erledigt"), "ziel_id" to s("t1")), doc, "2026-12-22"),
        )
        assertEquals(
            "„fehlt“ als erledigt markieren.\n\nÜbernehmen?",
            KiProposalLogic.confirmationText(obj("typ" to s("erledigt"), "ziel_id" to s("fehlt")), doc, "2026-12-22"),
        )
        assertEquals(
            "„Aufgabe 1“ auf 23.12.2026 verschieben.\n\nÜbernehmen?",
            KiProposalLogic.confirmationText(
                obj("typ" to s("verschieben"), "ziel_id" to s("t1"), "datum" to s("2026-12-23")),
                doc,
                "2026-12-22",
            ),
        )
        assertEquals(
            "„Aufgabe 1“ auf einen neuen Tag verschieben.\n\nÜbernehmen?",
            KiProposalLogic.confirmationText(obj("typ" to s("verschieben"), "ziel_id" to s("t1")), doc, "2026-12-22"),
        )
    }

    // ---------- Bearbeiten ----------

    @Test
    fun editValuesAndEditedMatchWebRules() {
        val original = obj(
            "typ" to s("anlegen"),
            "art" to s("todo"),
            "titel" to s("Alt"),
            "datum" to s("2026-12-22"),
            "uhrzeit" to s("10:00"),
            "prioritaet" to s("hoch"),
            "dauer" to n(45),
            "wiederholung" to s("woechentlich"),
            "unbekannt" to s("bleibt"),
        )
        assertTrue(KiProposalLogic.isEditable(original))
        assertFalse(KiProposalLogic.isEditable(JsonObject(original + ("erledigt" to b(true)))))
        assertFalse(KiProposalLogic.isEditable(JsonObject(original + ("typ" to s("erledigt")))))

        val values = KiProposalLogic.editValues(original)
        assertEquals("todo", values.art)
        assertEquals("Alt", values.titel)
        assertEquals("2026-12-22", values.datum)
        assertEquals("10:00", values.uhrzeit)
        assertEquals("hoch", values.prioritaet)
        assertEquals("45", values.dauer)
        assertEquals("woechentlich", values.wiederholung)

        val fallback = KiProposalLogic.editValues(obj("typ" to s("anlegen")))
        assertEquals("todo", fallback.art)
        assertEquals("mittel", fallback.prioritaet)
        assertEquals("", fallback.dauer)
        assertEquals("einmal", fallback.wiederholung)

        val edited = KiProposalLogic.edited(
            original,
            KiProposalLogic.ProposalEdit(
                art = "abgabe",
                titel = "  Neu  ",
                datum = "2026-12-23",
                uhrzeit = "08:00",
                prioritaet = "",
                dauer = "12.6",
                wiederholung = "",
            ),
        )
        assertEquals("abgabe", edited["art"]?.jsonPrimitive?.content)
        assertEquals("Neu", edited["titel"]?.jsonPrimitive?.content)
        assertEquals("2026-12-23", edited["datum"]?.jsonPrimitive?.content)
        assertEquals("08:00", edited["uhrzeit"]?.jsonPrimitive?.content)
        assertEquals("mittel", edited["prioritaet"]?.jsonPrimitive?.content)
        assertEquals("einmal", edited["wiederholung"]?.jsonPrimitive?.content)
        assertEquals(13, edited["dauer"]?.jsonPrimitive?.int)
        assertEquals("anlegen", edited["typ"]?.jsonPrimitive?.content)
        assertEquals("bleibt", edited["unbekannt"]?.jsonPrimitive?.content)

        fun dauerOf(raw: String): Int = KiProposalLogic.edited(
            original,
            KiProposalLogic.ProposalEdit("todo", "X", "", "", "mittel", raw, "einmal"),
        )["dauer"]!!.jsonPrimitive.int
        assertEquals(600, dauerOf("900"))
        assertEquals(0, dauerOf("-3"))
        assertEquals(0, dauerOf(""))
        assertEquals(0, dauerOf("abc"))
    }

    // ---------- Ziel-Felder und Markierung ----------

    @Test
    fun zielFieldsAndMarkedDoneMatchWeb() {
        val today = "2026-12-22"
        assertEquals(
            mapOf("ziel_datum" to "2026-12-23"),
            KiProposalLogic.zielFields(
                obj("typ" to s("termin_ausfall"), "von" to s("2026-12-22"), "ersatz_datum" to s("2026-12-23")),
                "todo-x",
                today,
            ),
        )
        assertEquals(
            mapOf("ziel_datum" to "2026-12-22"),
            KiProposalLogic.zielFields(
                obj("typ" to s("termin_verschieben"), "von" to s("2026-12-22")),
                "todo-x",
                today,
            ),
        )
        assertEquals(
            mapOf("ziel_datum" to "2026-12-22"),
            KiProposalLogic.zielFields(obj("typ" to s("notiz"), "datum" to s("2026-12-22")), "todo-x", today),
        )
        assertEquals(
            mapOf("ziel_id" to "todo-x", "ziel_datum" to "2026-12-23"),
            KiProposalLogic.zielFields(
                obj("typ" to s("anlegen"), "art" to s("todo"), "datum" to s("2026-12-23")),
                "todo-x",
                today,
            ),
        )
        assertEquals(
            mapOf("ziel_id" to "todo-x", "ziel_datum" to "2026-12-22"),
            KiProposalLogic.zielFields(obj("typ" to s("anlegen"), "art" to s("todo")), "todo-x", today),
        )
        assertTrue(KiProposalLogic.zielFields(obj("typ" to s("anlegen"), "art" to s("erinnerung")), "todo-x", today).isEmpty())
        assertTrue(KiProposalLogic.zielFields(obj("typ" to s("erledigt")), "todo-x", today).isEmpty())
        assertTrue(KiProposalLogic.zielFields(obj("typ" to s("verschieben")), "todo-x", today).isEmpty())

        val original = obj("typ" to s("anlegen"), "art" to s("todo"), "titel" to s("X"))
        val marked = KiProposalLogic.markedDone(original, mapOf("ziel_id" to "todo-x", "ziel_datum" to "2026-12-23"))
        assertTrue(marked["erledigt"]!!.jsonPrimitive.boolean)
        assertEquals("todo-x", marked["ziel_id"]?.jsonPrimitive?.content)
        assertEquals("2026-12-23", marked["ziel_datum"]?.jsonPrimitive?.content)
        assertEquals("X", marked["titel"]?.jsonPrimitive?.content)
        assertNull(original["erledigt"])
    }

    // ---------- Lokale Anwendung ----------

    @Test
    fun applyCreatesTodoLikeWeb() {
        val doc = baseDoc()
        val result = KiProposalLogic.apply(
            data = doc,
            v = obj(
                "typ" to s("anlegen"),
                "art" to s("klausur"),
                "titel" to s("Klausur Mathe"),
                "modul" to s("Mathe"),
                "prioritaet" to s("hoch"),
                "datum" to s("2027-01-10"),
                "uhrzeit" to s("09:00"),
                "dauer" to n(90),
            ),
            nowMillis = 1000L,
            todayIso = "2026-12-22",
            todoId = "todo-new",
        )
        assertTrue(result.ok)
        val todo = result.data.todos.last()
        assertEquals("todo-new", todo.id)
        assertEquals("Klausur Mathe", todo.title)
        assertEquals("klausur", todo.type)
        assertEquals("Mathe", todo.module)
        assertEquals("hoch", todo.priority)
        assertEquals("2027-01-10", todo.date)
        assertEquals("09:00", todo.time)
        assertEquals(90, todo.duration)
        assertFalse(todo.done)
        assertEquals(1000L, result.data.updatedAt)

        val json = UserDataJson.todoToJson(todo)
        assertEquals("Mathe", json["module"]?.jsonPrimitive?.content)
        assertEquals("09:00", json["time"]?.jsonPrimitive?.content)
        assertEquals(90, json["duration"]?.jsonPrimitive?.int)
        assertFalse(json["done"]!!.jsonPrimitive.boolean)

        val minimal = KiProposalLogic.apply(
            data = doc,
            v = obj("typ" to s("anlegen"), "art" to s("foo"), "titel" to s("Aufgabe"), "dauer" to n(0)),
            nowMillis = 1000L,
            todayIso = "2026-12-22",
            todoId = "todo-min",
        ).data.todos.last()
        assertEquals("todo", minimal.type)
        assertEquals("", minimal.module)
        assertEquals("mittel", minimal.priority)
        assertEquals("2026-12-22", minimal.date)
        assertEquals("", minimal.time)
        assertEquals(60, minimal.duration)
    }

    @Test
    fun applyMarksTodoDoneAndMovesTodo() {
        val doc = baseDoc()
        val done = KiProposalLogic.apply(
            data = doc,
            v = obj("typ" to s("erledigt"), "ziel_id" to s("t1")),
            nowMillis = 1000L,
            todayIso = "2026-12-22",
            todoId = "unused",
        )
        assertTrue(done.ok)
        val t1 = done.data.todos.first { it.id == "t1" }
        assertTrue(t1.done)
        assertEquals("2026-12-22", t1.doneAt)

        val alreadyDone = KiProposalLogic.apply(
            data = doc,
            v = obj("typ" to s("erledigt"), "ziel_id" to s("t2")),
            nowMillis = 1000L,
            todayIso = "2026-12-22",
            todoId = "unused",
        )
        assertFalse(alreadyDone.ok)
        assertEquals("Die Aufgabe gibt es nicht mehr", alreadyDone.problem)

        val moved = KiProposalLogic.apply(
            data = doc,
            v = obj("typ" to s("verschieben"), "ziel_id" to s("t1"), "datum" to s("2026-12-24"), "uhrzeit" to s("11:30")),
            nowMillis = 1000L,
            todayIso = "2026-12-22",
            todoId = "unused",
        )
        assertTrue(moved.ok)
        val movedTodo = moved.data.todos.first { it.id == "t1" }
        assertEquals("2026-12-24", movedTodo.date)
        assertEquals("11:30", movedTodo.time)

        val onlyDate = KiProposalLogic.apply(
            data = doc,
            v = obj("typ" to s("verschieben"), "ziel_id" to s("t1"), "datum" to s("2026-12-24")),
            nowMillis = 1000L,
            todayIso = "2026-12-22",
            todoId = "unused",
        ).data.todos.first { it.id == "t1" }
        assertEquals("2026-12-24", onlyDate.date)
        assertEquals("09:00", onlyDate.time)

        val missing = KiProposalLogic.apply(
            data = doc,
            v = obj("typ" to s("verschieben"), "ziel_id" to s("fehlt")),
            nowMillis = 1000L,
            todayIso = "2026-12-22",
            todoId = "unused",
        )
        assertEquals("Die Aufgabe gibt es nicht mehr", missing.problem)
    }

    @Test
    fun applyCancelsLectureRangeAndAddsReplacement() {
        val doc = baseDoc()
        val result = KiProposalLogic.apply(
            data = doc,
            v = obj(
                "typ" to s("termin_ausfall"),
                "modul" to s("Mathe"),
                "von" to s("2026-12-22"),
                "bis" to s("2026-12-29"),
                "ersatz_datum" to s("2026-12-23"),
                "ersatz_uhrzeit" to s("14:30"),
            ),
            nowMillis = 1000L,
            todayIso = "2026-12-22",
            todoId = "unused",
            newId = { prefix -> "$prefix-neu" },
        )
        assertTrue(result.ok)
        assertTrue(result.data.events.first { it.id == "e1" }.cancelled == true)
        assertTrue(result.data.events.first { it.id == "e2" }.cancelled == true)
        assertTrue(result.data.events.first { it.id == "e3" }.cancelled != true)
        assertTrue(result.data.events.first { it.id == "e4" }.cancelled == true)
        val replacement = result.data.events.last()
        assertEquals("evt-neu", replacement.id)
        assertEquals("Mathe", replacement.name)
        assertEquals("2026-12-23", replacement.date)
        assertEquals(870, replacement.start)
        assertEquals(930, replacement.end)
        assertEquals("A1", replacement.room)
        assertFalse(replacement.cancelled == true)
        assertNull(doc.events.first { it.id == "e1" }.cancelled)

        val moved = KiProposalLogic.apply(
            data = doc,
            v = obj(
                "typ" to s("termin_verschieben"),
                "modul" to s("Mathe"),
                "von" to s("2026-12-22"),
                "bis" to s("2026-12-22"),
                "ersatz_datum" to s("2026-12-24"),
            ),
            nowMillis = 1000L,
            todayIso = "2026-12-22",
            todoId = "unused",
            newId = { prefix -> "$prefix-neu" },
        )
        assertTrue(moved.ok)
        val movedReplacement = moved.data.events.last()
        assertEquals(480, movedReplacement.start)
        assertEquals(540, movedReplacement.end)
        assertEquals("2026-12-24", movedReplacement.date)

        val notFound = KiProposalLogic.apply(
            data = doc,
            v = obj(
                "typ" to s("termin_ausfall"),
                "modul" to s("Mathe"),
                "von" to s("2027-02-01"),
                "bis" to s("2027-02-02"),
            ),
            nowMillis = 1000L,
            todayIso = "2026-12-22",
            todoId = "unused",
        )
        assertEquals("Diese Vorlesung gibt es in dem Zeitraum nicht", notFound.problem)
    }

    @Test
    fun applyRestoresCancelledLectureRange() {
        val doc = baseDoc()
        val result = KiProposalLogic.apply(
            data = doc,
            v = obj(
                "typ" to s("termin_wiederherstellen"),
                "modul" to s("Mathe"),
                "von" to s("2027-01-01"),
                "bis" to s("2027-01-10"),
            ),
            nowMillis = 1000L,
            todayIso = "2026-12-22",
            todoId = "unused",
        )
        assertTrue(result.ok)
        assertFalse(result.data.events.first { it.id == "e4" }.cancelled == true)
        assertTrue(result.data.events.first { it.id == "e1" }.cancelled != true)

        val none = KiProposalLogic.apply(
            data = doc,
            v = obj(
                "typ" to s("termin_wiederherstellen"),
                "modul" to s("Mathe"),
                "von" to s("2026-12-22"),
                "bis" to s("2026-12-29"),
            ),
            nowMillis = 1000L,
            todayIso = "2026-12-22",
            todoId = "unused",
        )
        assertEquals("Diese Vorlesung gibt es in dem Zeitraum nicht", none.problem)
    }

    @Test
    fun applyAddsNoteToExistingModuleWithWebFields() {
        val doc = baseDoc()
        val result = KiProposalLogic.apply(
            data = doc,
            v = obj(
                "typ" to s("notiz"),
                "modul" to s("Mathe"),
                "datum" to s("2026-12-22"),
                "text" to s("Satz des Pythagoras"),
            ),
            nowMillis = 123456L,
            todayIso = "2026-12-22",
            todoId = "unused",
            newId = { prefix -> "$prefix-neu" },
        )
        assertTrue(result.ok)
        val note = result.data.modules["Mathe"]!!.notes.single()
        assertEquals("note-neu", note.id)
        assertEquals("2026-12-22", note.date)
        assertEquals("Satz des Pythagoras", note.done)
        assertEquals("", note.todo)
        assertEquals(123456L, note.created)
        val json = UserDataJson.toJson(result.data)["modules"]!!.jsonObject["Mathe"]!!.jsonObject["notes"]!!.jsonArray[0].jsonObject
        assertEquals(setOf("id", "date", "done", "todo", "created"), json.keys)
    }

    @Test
    fun applyNotizCreatesMissingModuleWithNextPaletteColor() {
        val doc = baseDoc()
        val result = KiProposalLogic.apply(
            data = doc,
            v = obj("typ" to s("notiz"), "modul" to s("Chemie"), "datum" to s("2026-12-22"), "text" to s("Hallo")),
            nowMillis = 1000L,
            todayIso = "2026-12-22",
            todoId = "unused",
            newId = { prefix -> "$prefix-neu" },
        )
        assertTrue(result.ok)
        val module = result.data.modules["Chemie"]!!
        assertEquals("#60a5fa", module.color)
        assertTrue(module.topics.isEmpty())
        assertEquals(1, module.notes.size)
    }

    @Test
    fun applyAddsReminderToSettingsNotifyCustom() {
        val doc = baseDoc()
        val once = KiProposalLogic.apply(
            data = doc,
            v = obj(
                "typ" to s("anlegen"),
                "art" to s("erinnerung"),
                "titel" to s("Wäsche"),
                "datum" to s("2026-12-22"),
                "uhrzeit" to s("09:15"),
                "wiederholung" to s("einmal"),
            ),
            nowMillis = 1000L,
            todayIso = "2026-12-22",
            todoId = "unused",
            newId = { prefix -> "$prefix-neu" },
        )
        assertTrue(once.ok)
        assertEquals(doc.todos.size, once.data.todos.size)
        val onceNotify = UserDataJson.toJson(once.data)["settings"]!!.jsonObject["notify"]!!.jsonObject
        assertEquals(30, onceNotify["lead"]?.jsonPrimitive?.int)
        val onceRaw = onceNotify["custom"]!!.jsonArray[0].jsonObject
        assertEquals("rem-neu", onceRaw["id"]?.jsonPrimitive?.content)
        assertEquals("Wäsche", onceRaw["title"]?.jsonPrimitive?.content)
        assertEquals("", onceRaw["body"]?.jsonPrimitive?.content)
        assertEquals("09:15", onceRaw["time"]?.jsonPrimitive?.content)
        assertEquals("2026-12-22", onceRaw["date"]?.jsonPrimitive?.content)
        assertTrue(onceRaw["on"]!!.jsonPrimitive.boolean)
        val onceParsed = NotifySettings.parse(once.data.settings.notify).custom.single()
        assertEquals("2026-12-22", onceParsed.date)
        assertTrue(onceParsed.days.isEmpty())
        assertNull(onceParsed.kw)

        val weekly = KiProposalLogic.apply(
            data = doc,
            v = obj(
                "typ" to s("anlegen"),
                "art" to s("erinnerung"),
                "titel" to s("Müll"),
                "datum" to s("2026-12-21"),
                "wiederholung" to s("gerade_kw"),
            ),
            nowMillis = 1000L,
            todayIso = "2026-12-22",
            todoId = "unused",
            newId = { prefix -> "$prefix-neu" },
        )
        assertTrue(weekly.ok)
        val weeklyRaw = weekly.data.settings.notify!!["custom"]!!.jsonArray[0].jsonObject
        assertEquals("08:00", weeklyRaw["time"]?.jsonPrimitive?.content)
        assertEquals(listOf(1), weeklyRaw["days"]!!.jsonArray.map { it.jsonPrimitive.int })
        assertEquals("even", weeklyRaw["kw"]?.jsonPrimitive?.content)
        assertNull(weeklyRaw["date"])
        val weeklyError = KiProposalLogic.apply(
            data = doc,
            v = obj(
                "typ" to s("anlegen"),
                "art" to s("erinnerung"),
                "titel" to s("Müll"),
                "wiederholung" to s("woechentlich"),
            ),
            nowMillis = 1000L,
            todayIso = "2026-12-22",
            todoId = "unused",
        )
        assertEquals("Bitte ein Datum nennen", weeklyError.problem)

        val odd = KiProposalLogic.apply(
            data = doc,
            v = obj(
                "typ" to s("anlegen"),
                "art" to s("erinnerung"),
                "titel" to s("Müll"),
                "datum" to s("2026-12-20"),
                "wiederholung" to s("ungerade_kw"),
            ),
            nowMillis = 1000L,
            todayIso = "2026-12-22",
            todoId = "unused",
            newId = { prefix -> "$prefix-neu" },
        )
        val oddParsed = NotifySettings.parse(odd.data.settings.notify).custom.single()
        assertEquals(setOf(0), oddParsed.days)
        assertEquals("odd", oddParsed.kw)
    }

    // ---------- Datum und Text ----------

    @Test
    fun dateLabelsMatchGermanWebFormat() {
        assertEquals("Di., 22.12.", KiProposalLogic.dateLabel("2026-12-22"))
        assertEquals("So., 20.12.", KiProposalLogic.dateLabel("2026-12-20"))
        assertEquals("ohne Datum", KiProposalLogic.dateLabel(""))
        assertEquals("ohne Datum", KiProposalLogic.dateLabel("22.12.2026"))
        assertEquals("22.12.2026", KiProposalLogic.fmtDate("2026-12-22"))
        assertEquals(1, KiProposalLogic.weekdayIndex("2026-12-21"))
        assertEquals(0, KiProposalLogic.weekdayIndex("2026-12-20"))
        assertNull(KiProposalLogic.weekdayIndex("2026-02-30"))
    }
}
