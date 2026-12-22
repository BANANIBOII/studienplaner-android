package de.bananiboii.studienplaner.ui.chat

import de.bananiboii.studienplaner.data.KiChatMessage
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Note
import de.bananiboii.studienplaner.data.Todo
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.data.UserDataEdits
import de.bananiboii.studienplaner.reminders.CustomReminder
import de.bananiboii.studienplaner.reminders.NotifySettings
import de.bananiboii.studienplaner.reminders.NotifySettingsEdits
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

/**
 * Vorschlagskarten im KI-Chat, abgeglichen mit `kiVorschlagKarteUI`, `kiSonderKarteUI`,
 * `kiProposalProblem`, `kiProposalText`, `kiChatEditUI` und `kiChatAnlegen` der Web-App.
 *
 * Die Web-App kennt drei Arten von Vorschlägen:
 * - `anlegen`: Aufgabe/Erinnerung anlegen (Art `todo`, `abgabe`, `klausur`, `erinnerung`),
 * - `erledigt` / `verschieben`: eine bestehende Aufgabe per `ziel_id` ändern,
 * - Sonderkarten `notiz`, `termin_ausfall`, `termin_verschieben`, `termin_wiederherstellen`.
 *
 * Ein Tipp auf „Anlegen“/„Ausführen“ prüft zuerst, zeigt dann die Bestätigung und wendet erst
 * nach „Übernehmen“ an. „Bearbeiten“ gibt es nur für `anlegen` (wie `kiChatEditDaten`).
 * Einen Verwerfen-Knopf für Vorschlagskarten gibt es im Web nicht; „Abbrechen“ lässt alles
 * unverändert.
 */
object KiProposalLogic {

    const val TYP_ANLEGEN = "anlegen"

    private val SONDER_TYPEN = setOf(
        "notiz",
        "termin_ausfall",
        "termin_verschieben",
        "termin_wiederherstellen",
    )
    private val TERMIN_TYPEN = setOf(
        "termin_ausfall",
        "termin_verschieben",
        "termin_wiederherstellen",
    )

    val ART_LABELS: List<Pair<String, String>> = listOf(
        "todo" to "To-Do",
        "abgabe" to "Abgabe",
        "klausur" to "Klausur",
        "erinnerung" to "Erinnerung",
    )
    val REPEAT_LABELS: List<Pair<String, String>> = listOf(
        "einmal" to "einmalig",
        "woechentlich" to "jede Woche",
        "gerade_kw" to "gerade KW",
        "ungerade_kw" to "ungerade KW",
    )
    val PRIORITY_VALUES: List<String> = listOf("hoch", "mittel", "niedrig")

    private val ART_LABEL = ART_LABELS.toMap()
    private val REP_LABEL = REPEAT_LABELS.toMap()
    private val CAT_LABEL = mapOf("todo" to "To-Do", "abgabe" to "Abgabe", "klausur" to "Klausur")

    private val PALETTE = listOf(
        "#2dd4bf", "#f59e0b", "#60a5fa", "#a78bfa",
        "#f472b6", "#34d399", "#fb923c", "#f87171",
    )

    private val ISO_DATE = Regex("""^\d{4}-\d{2}-\d{2}$""")
    private val WEEKDAYS = arrayOf("So.", "Mo.", "Di.", "Mi.", "Do.", "Fr.", "Sa.")

    data class ProposalCard(
        val messageId: String,
        val kopf: String,
        val titel: String,
        val zeile: String,
        val rep: String,
        val actionLabel: String,
        val editable: Boolean,
        val special: Boolean,
    )

    data class ProposalEdit(
        val art: String,
        val titel: String,
        val datum: String,
        val uhrzeit: String,
        val prioritaet: String,
        val dauer: String,
        val wiederholung: String,
    )

    data class ApplyResult(
        val data: UserData,
        val problem: String,
    ) {
        val ok: Boolean get() = problem.isEmpty()
    }

    fun newId(prefix: String): String = generateId(prefix)

    private fun generateId(prefix: String): String = "$prefix-${UUID.randomUUID()}"

    // ---------- Karte ----------

    /** Karte unter einer Antwort; `null` bei Nutzer-Nachricht, fehlendem oder erledigtem Vorschlag. */
    fun card(message: KiChatMessage): ProposalCard? {
        if (message.isUser) return null
        val v = message.vorschlag as? JsonObject ?: return null
        if (v.bool("erledigt")) return null
        val typ = v.str("typ")
        return if (typ in SONDER_TYPEN) sonderCard(message.id, typ, v) else normalCard(message.id, typ, v)
    }

    /** Nur erledigte Vorschläge mit `ziel_datum` zeigen „Im Kalender zeigen“ (wie `kiChatUI`). */
    fun calendarIso(message: KiChatMessage): String? {
        if (message.isUser) return null
        val v = message.vorschlag as? JsonObject ?: return null
        if (!v.bool("erledigt")) return null
        return v.str("ziel_datum").takeIf { it.isNotEmpty() }
    }

    private fun normalCard(id: String, typ: String, v: JsonObject): ProposalCard {
        val aendern = typ == "erledigt" || typ == "verschieben"
        val datum = v.str("datum")
        val uhrzeit = v.str("uhrzeit")
        val wann = listOf(
            dateLabel(datum),
            if (uhrzeit.isNotEmpty()) "um $uhrzeit Uhr" else "",
        ).filter { it.isNotEmpty() }.joinToString(" ")
        val kopf = when (typ) {
            "erledigt" -> "Als erledigt markieren"
            "verschieben" -> "Verschieben"
            else -> ART_LABEL[v.str("art")] ?: "Aufgabe"
        }
        val titel = if (aendern) v.str("ziel_titel") else v.str("titel")
        val zeile = when {
            typ == "erledigt" -> ""
            typ == "verschieben" && datum.isEmpty() && uhrzeit.isEmpty() -> ""
            else -> wann
        }
        val rep = if (!aendern && v.str("art") == "erinnerung") {
            " · " + (REP_LABEL[v.str("wiederholung")] ?: "einmalig")
        } else {
            ""
        }
        return ProposalCard(
            messageId = id,
            kopf = kopf,
            titel = titel,
            zeile = zeile,
            rep = rep,
            actionLabel = if (aendern) "Ausführen" else "Anlegen",
            editable = !aendern,
            special = false,
        )
    }

    private fun sonderCard(id: String, typ: String, v: JsonObject): ProposalCard {
        val kopf: String
        val titel: String
        val zeile: String
        if (typ == "notiz") {
            kopf = "Notiz"
            titel = v.str("modul")
            zeile = "${dateLabel(v.str("datum"))} · ${v.str("text")}"
        } else {
            kopf = when (typ) {
                "termin_verschieben" -> "Vorlesung verschieben"
                "termin_wiederherstellen" -> "Ausfall zurücknehmen"
                else -> "Vorlesung ausfallen lassen"
            }
            titel = v.str("modul")
            val von = v.str("von")
            val bis = v.str("bis")
            val zeitraum = if (von == bis) dateLabel(von) else "${dateLabel(von)} – ${dateLabel(bis)}"
            val ersatz = v.str("ersatz_datum")
            val zusatz = if (ersatz.isNotEmpty() && typ != "termin_wiederherstellen") {
                " → Ersatz ${dateLabel(ersatz)}" +
                    (if (v.str("ersatz_uhrzeit").isNotEmpty()) " um ${v.str("ersatz_uhrzeit")}" else "")
            } else {
                ""
            }
            zeile = zeitraum + zusatz
        }
        return ProposalCard(
            messageId = id,
            kopf = kopf,
            titel = titel,
            zeile = zeile,
            rep = "",
            actionLabel = if (typ == "notiz") "Anlegen" else "Ausführen",
            editable = false,
            special = true,
        )
    }

    // ---------- Prüfung und Bestätigung ----------

    /** Wortgleiche Prüfung wie `kiProposalProblem`; leerer Text heißt: kein Problem. */
    fun problem(v: JsonObject?, doc: UserData): String {
        if (v == null) return "Der Vorschlag ist unvollständig. Bitte neu formulieren."
        val typ = v.str("typ")
        if (typ == "notiz") {
            if (v.str("text").trim().isEmpty()) {
                return "Der Text der Notiz fehlt. Bitte über „Bearbeiten“ ergänzen."
            }
            val modul = v.str("modul")
            if (modul.isEmpty() || !doc.modules.containsKey(modul)) {
                return "Das Modul der Notiz ist unklar. Bitte über „Bearbeiten“ ein vorhandenes Modul wählen."
            }
            if (!ISO_DATE.matches(v.str("datum"))) return "Das Datum der Notiz fehlt."
            return ""
        }
        if (typ in TERMIN_TYPEN) {
            if (v.str("modul").isEmpty()) return "Welche Vorlesung gemeint ist, ist unklar."
            if (!ISO_DATE.matches(v.str("von"))) return "Das Datum der Vorlesung fehlt."
            return ""
        }
        if (typ == "erledigt" || typ == "verschieben") {
            val todo = doc.todos.firstOrNull { it.id == v.str("ziel_id") }
                ?: return "Die gemeinte Aufgabe gibt es nicht mehr."
            if (typ == "erledigt" && todo.done) return "Diese Aufgabe ist schon erledigt."
            return ""
        }
        if (v.str("titel").trim().isEmpty()) return "Der Titel fehlt. Bitte über „Bearbeiten“ ergänzen."
        val datum = v.str("datum")
        if (datum.isNotEmpty() && !ISO_DATE.matches(datum)) return "Das Datum ist ungültig."
        return ""
    }

    /** Bestätigungstext wie `kiProposalText`, endet immer mit `\n\nÜbernehmen?`. */
    fun confirmationText(v: JsonObject, doc: UserData, todayIso: String): String {
        val lines = ArrayList<String>()
        val typ = v.str("typ")
        val art = v.str("art")
        when {
            typ == "notiz" -> {
                lines.add("Notiz zu „${v.str("modul")}“ am ${fmtDate(v.str("datum"))}:")
                lines.add("„${v.str("text")}“")
            }
            typ == "termin_ausfall" ->
                lines.add("Vorlesung „${v.str("modul")}“ am ${fmtDate(v.str("von"))} als ausgefallen eintragen.")
            typ == "termin_verschieben" -> {
                val ziel = if (v.str("ersatz_datum").isNotEmpty()) {
                    fmtDate(v.str("ersatz_datum"))
                } else {
                    "einen neuen Termin"
                }
                lines.add("Vorlesung „${v.str("modul")}“ vom ${fmtDate(v.str("von"))} auf $ziel verschieben.")
            }
            typ == "termin_wiederherstellen" ->
                lines.add("Vorlesung „${v.str("modul")}“ am ${fmtDate(v.str("von"))} wiederherstellen.")
            typ == "erledigt" -> {
                val todo = doc.todos.firstOrNull { it.id == v.str("ziel_id") }
                lines.add("„${todo?.title ?: v.str("ziel_id")}“ als erledigt markieren.")
            }
            typ == "verschieben" -> {
                val todo = doc.todos.firstOrNull { it.id == v.str("ziel_id") }
                val ziel = if (v.str("datum").isNotEmpty()) fmtDate(v.str("datum")) else "einen neuen Tag"
                lines.add("„${todo?.title ?: v.str("ziel_id")}“ auf $ziel verschieben.")
            }
            art == "erinnerung" -> {
                val datum = v.str("datum")
                val uhrzeit = v.str("uhrzeit")
                val rep = v.str("wiederholung")
                lines.add(
                    "Erinnerung „${v.str("titel")}“" +
                        (if (datum.isNotEmpty()) " am ${fmtDate(datum)}" else "") +
                        " um ${uhrzeit.ifEmpty { "08:00" }}" +
                        (if (rep.isNotEmpty() && rep != "einmal") " (wiederholt)" else "") + ".",
                )
            }
            else -> {
                val datum = v.str("datum").ifEmpty { todayIso }
                val uhrzeit = v.str("uhrzeit")
                val modul = v.str("modul")
                val artLabel = CAT_LABEL[art] ?: "Aufgabe"
                lines.add(
                    "Neue $artLabel: „${v.str("titel")}“ am ${fmtDate(datum)}" +
                        (if (uhrzeit.isNotEmpty()) " um $uhrzeit" else "") +
                        (if (modul.isNotEmpty()) " · $modul" else "") + ".",
                )
            }
        }
        val modul = v.str("modul")
        if (modul.isNotEmpty() && !doc.modules.containsKey(modul)) {
            lines.add("")
            lines.add("Hinweis: „$modul“ gibt es noch nicht und wird neu angelegt.")
        }
        val titel = v.str("titel")
        val datum = v.str("datum")
        if (titel.isNotEmpty() && datum.isNotEmpty() &&
            doc.todos.any { !it.done && it.title.trim().equals(titel.trim(), ignoreCase = true) && it.date == datum }
        ) {
            lines.add("")
            lines.add("Hinweis: Eine gleichnamige offene Aufgabe gibt es an diesem Tag schon.")
        }
        return lines.joinToString("\n") + "\n\nÜbernehmen?"
    }

    // ---------- Bearbeiten ----------

    fun isEditable(v: JsonObject?): Boolean =
        v != null && !v.bool("erledigt") && v.str("typ") == TYP_ANLEGEN

    fun editValues(v: JsonObject): ProposalEdit {
        val dauer = v.int("dauer")
        return ProposalEdit(
            art = v.str("art").ifEmpty { "todo" },
            titel = v.str("titel"),
            datum = v.str("datum"),
            uhrzeit = v.str("uhrzeit"),
            prioritaet = v.str("prioritaet").ifEmpty { "mittel" },
            dauer = if (dauer != null && dauer > 0) dauer.toString() else "",
            wiederholung = v.str("wiederholung").ifEmpty { "einmal" },
        )
    }

    /** Baut den geänderten Vorschlag wie das Formular `kichatedit` der Web-App. */
    fun edited(original: JsonObject, edit: ProposalEdit): JsonObject {
        val out = LinkedHashMap<String, JsonElement>()
        original.forEach { (key, value) -> out[key] = value }
        out["art"] = JsonPrimitive(edit.art.ifEmpty { original.str("art") })
        out["titel"] = JsonPrimitive(edit.titel.trim())
        out["datum"] = JsonPrimitive(edit.datum.trim())
        out["uhrzeit"] = JsonPrimitive(edit.uhrzeit.trim())
        out["wiederholung"] = JsonPrimitive(edit.wiederholung.ifEmpty { "einmal" })
        out["prioritaet"] = JsonPrimitive(edit.prioritaet.ifEmpty { "mittel" })
        val number = edit.dauer.trim().toDoubleOrNull()
        val dauer = if (number != null && number > 0.0) {
            minOf(600, Math.round(number).toInt())
        } else {
            0
        }
        out["dauer"] = JsonPrimitive(dauer)
        return JsonObject(out)
    }

    // ---------- Übernahme in den Gerätestand ----------

    /** Ziel-Felder, die vor der lokalen Änderung in `ki_chat.vorschlag` gespeichert werden. */
    fun zielFields(v: JsonObject, todoId: String, todayIso: String): Map<String, String> {
        val typ = v.str("typ")
        val art = v.str("art")
        return when {
            typ in TERMIN_TYPEN -> mapOf("ziel_datum" to v.str("ersatz_datum").ifEmpty { v.str("von") })
            typ == "notiz" -> mapOf("ziel_datum" to v.str("datum"))
            typ != "erledigt" && typ != "verschieben" && art != "erinnerung" -> mapOf(
                "ziel_id" to todoId,
                "ziel_datum" to v.str("datum").ifEmpty { todayIso },
            )
            else -> emptyMap()
        }
    }

    /** Vorschlag mit `erledigt: true` und Ziel-Feldern wie `kiMarkErledigt(..., true, ziel)`. */
    fun markedDone(v: JsonObject, ziel: Map<String, String>): JsonObject {
        val out = LinkedHashMap<String, JsonElement>()
        v.forEach { (key, value) -> out[key] = value }
        out["erledigt"] = JsonPrimitive(true)
        ziel.forEach { (key, value) -> out[key] = JsonPrimitive(value) }
        return JsonObject(out)
    }

    /**
     * Wendet den Vorschlag lokal an wie `kiLokalAnlegen` der Web-App. Gibt bei einem Fehler
     * denselben Text wie im Web zurück und lässt die Daten unverändert.
     */
    fun apply(
        data: UserData,
        v: JsonObject,
        nowMillis: Long,
        todayIso: String,
        todoId: String,
        newId: (String) -> String = { prefix -> generateId(prefix) },
    ): ApplyResult {
        val typ = v.str("typ")
        val art = v.str("art")
        if (typ in TERMIN_TYPEN) {
            return applyTermin(data, v, typ, nowMillis, newId)
        }
        if (typ == "notiz") {
            val modulName = v.str("modul")
            val existing = data.modules[modulName]
            val module = existing ?: Module(color = PALETTE[data.modules.size % PALETTE.size])
            val note = Note(
                id = newId("note"),
                date = v.str("datum"),
                done = v.str("text"),
                todo = "",
                created = nowMillis,
            )
            val modules = LinkedHashMap(data.modules)
            modules[modulName] = module.copy(notes = module.notes + note)
            return ApplyResult(data.copy(modules = modules, updatedAt = nowMillis), "")
        }
        if (typ == "erledigt" || typ == "verschieben") {
            val zielId = v.str("ziel_id")
            val todo = data.todos.firstOrNull { it.id == zielId }
            if (todo == null || todo.done) return ApplyResult(data, "Die Aufgabe gibt es nicht mehr")
            val updated = if (typ == "erledigt") {
                todo.copy(done = true, doneAt = todayIso)
            } else {
                todo.copy(
                    date = if (v.str("datum").isNotEmpty()) v.str("datum") else todo.date,
                    time = if (v.str("uhrzeit").isNotEmpty()) v.str("uhrzeit") else todo.time,
                )
            }
            return ApplyResult(
                data.copy(
                    todos = data.todos.map { if (it.id == zielId) updated else it },
                    updatedAt = nowMillis,
                ),
                "",
            )
        }
        if (art == "erinnerung") {
            val rep = v.str("wiederholung").ifEmpty { "einmal" }
            val datum = v.str("datum")
            val uhrzeit = v.str("uhrzeit").ifEmpty { "08:00" }
            val timeMinutes = NotifySettings.parseClock(uhrzeit) ?: (8 * 60)
            val reminder: CustomReminder
            if (rep == "einmal" && datum.isNotEmpty()) {
                reminder = CustomReminder(
                    id = newId("rem"),
                    title = v.str("titel"),
                    body = "",
                    timeMinutes = timeMinutes,
                    date = datum,
                    on = true,
                )
            } else {
                if (datum.isEmpty()) return ApplyResult(data, "Bitte ein Datum nennen")
                val weekday = weekdayIndex(datum) ?: return ApplyResult(data, "Bitte ein Datum nennen")
                val kw = when (rep) {
                    "gerade_kw" -> "even"
                    "ungerade_kw" -> "odd"
                    else -> null
                }
                reminder = CustomReminder(
                    id = newId("rem"),
                    title = v.str("titel"),
                    body = "",
                    timeMinutes = timeMinutes,
                    days = setOf(weekday),
                    on = true,
                    kw = kw,
                )
            }
            val updated = UserDataEdits.updateNotify(data, nowMillis) { raw ->
                NotifySettingsEdits.upsertCustom(raw, reminder)
            }
            return ApplyResult(updated, "")
        }
        val todo = Todo(
            id = todoId,
            title = v.str("titel"),
            type = if (art == "abgabe" || art == "klausur") art else "todo",
            module = v.str("modul"),
            priority = v.str("prioritaet").ifEmpty { "mittel" },
            date = v.str("datum").ifEmpty { todayIso },
            time = v.str("uhrzeit"),
            duration = v.int("dauer")?.takeIf { it > 0 } ?: 60,
            done = false,
        )
        return ApplyResult(data.copy(todos = data.todos + todo, updatedAt = nowMillis), "")
    }

    private fun applyTermin(
        data: UserData,
        v: JsonObject,
        typ: String,
        nowMillis: Long,
        newId: (String) -> String,
    ): ApplyResult {
        val modul = v.str("modul")
        val von = v.str("von")
        val bis = v.str("bis")
        if (typ == "termin_wiederherstellen") {
            val treffer = data.events.any { event ->
                event.name == modul && event.cancelled == true && event.date >= von && event.date <= bis
            }
            if (!treffer) return ApplyResult(data, "Diese Vorlesung gibt es in dem Zeitraum nicht")
            val events = data.events.map { event ->
                if (event.name == modul && event.cancelled == true && event.date >= von && event.date <= bis) {
                    event.copy(cancelled = false)
                } else {
                    event
                }
            }
            return ApplyResult(data.copy(events = events, updatedAt = nowMillis), "")
        }
        val treffer = data.events.firstOrNull { event ->
            event.name == modul && event.cancelled != true && event.date >= von && event.date <= bis
        } ?: return ApplyResult(data, "Diese Vorlesung gibt es in dem Zeitraum nicht")
        val events = data.events.map { event ->
            if (event.name == modul && event.date >= von && event.date <= bis) {
                event.copy(cancelled = true)
            } else {
                event
            }
        }.toMutableList()
        val ersatz = v.str("ersatz_datum")
        if (ersatz.isNotEmpty()) {
            val start = NotifySettings.parseClock(v.str("ersatz_uhrzeit")) ?: treffer.start
            val duration = treffer.end - treffer.start
            events.add(
                treffer.copy(
                    id = newId("evt"),
                    date = ersatz,
                    start = start,
                    end = start + duration,
                    cancelled = false,
                ),
            )
        }
        return ApplyResult(data.copy(events = events, updatedAt = nowMillis), "")
    }

    // ---------- Datum und Text ----------

    /** Wie `kiDateLabel`: `Di., 22.12.` oder `ohne Datum`. */
    fun dateLabel(raw: String): String {
        if (raw.isEmpty()) return "ohne Datum"
        val parts = parseIso(raw) ?: return "ohne Datum"
        val weekday = WEEKDAYS[weekdayIndex(raw) ?: return "ohne Datum"]
        return String.format(Locale.US, "%s, %02d.%02d.", weekday, parts.third, parts.second)
    }

    /** Wie `fmtD`: `22.12.2026`. */
    fun fmtDate(raw: String): String {
        val parts = parseIso(raw) ?: return raw
        return String.format(Locale.US, "%02d.%02d.%04d", parts.third, parts.second, parts.first)
    }

    /** Wochentag wie `getDay()` in JavaScript: 0 = Sonntag … 6 = Samstag. */
    fun weekdayIndex(raw: String): Int? {
        val parts = parseIso(raw) ?: return null
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.GERMANY).apply {
            clear()
            set(parts.first, parts.second - 1, parts.third, 12, 0, 0)
        }
        return cal.get(Calendar.DAY_OF_WEEK) - 1
    }

    private fun parseIso(raw: String): Triple<Int, Int, Int>? {
        if (!ISO_DATE.matches(raw)) return null
        val parts = raw.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val month = parts.getOrNull(1)?.toIntOrNull() ?: return null
        val day = parts.getOrNull(2)?.toIntOrNull() ?: return null
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.GERMANY).apply {
            clear()
            set(year, month - 1, day, 12, 0, 0)
        }
        if (cal.get(Calendar.YEAR) != year ||
            cal.get(Calendar.MONTH) != month - 1 ||
            cal.get(Calendar.DAY_OF_MONTH) != day
        ) {
            return null
        }
        return Triple(year, month, day)
    }

    private fun JsonObject.str(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

    private fun JsonObject.bool(key: String): Boolean =
        (this[key] as? JsonPrimitive)?.booleanOrNull == true

    private fun JsonObject.int(key: String): Int? =
        (this[key] as? JsonPrimitive)?.let { it.intOrNull ?: it.doubleOrNull?.toInt() }
}
