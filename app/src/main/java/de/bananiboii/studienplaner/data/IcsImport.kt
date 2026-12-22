package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Ein aus einer ICS-Datei gelesener Termin (wie `parseICSCalendar` der Web-App). */
data class IcsEvent(
    val name: String,
    val date: String,
    val start: Int,
    val end: Int,
    val room: String?,
    val desc: String?,
    val icsUid: String,
    val icsKey: String,
    val icsCal: String,
    val cancelled: Boolean,
)

data class IcsCalendar(
    val calName: String,
    val events: List<IcsEvent>,
)

data class IcsSyncResult(
    val added: Int,
    val updated: Int,
    val removed: Int,
)

/**
 * ICS-Import und Abgleich wie `parseICSCalendar`, `parseICS` und `syncICS` der Web-App.
 * Ersetzen setzt die Termine auf die nicht abgesagten Termine der Datei; Abgleichen
 * aktualisiert über UID/RECURRENCE-ID, legt neue an und entfernt nur Termine derselben
 * Kalenderdatei, die fehlen oder abgesagt sind.
 */
object IcsImport {

    private fun unfoldAndSplit(text: String): List<String> =
        text.replace(Regex("\\r?\\n[ \\t]"), "").split(Regex("\\r?\\n"))

    private val dateRegex = Regex("(\\d{4})(\\d{2})(\\d{2})T(\\d{2})(\\d{2})")

    private fun parseDate(v: String?): Pair<String, Int>? {
        val m = dateRegex.find(v ?: return null) ?: return null
        val g = m.groupValues
        return "${g[1]}-${g[2]}-${g[3]}" to (g[4].toInt() * 60 + g[5].toInt())
    }

    private fun unescape(s: String?): String =
        (s ?: "").replace("\\n", "\n").replace(Regex("\\\\([,;\\\\])"), "$1")

    fun parseCalendar(text: String): IcsCalendar {
        val out = ArrayList<Map<String, String>>()
        var calName = ""
        var cur: MutableMap<String, String>? = null
        for (line in unfoldAndSplit(text)) {
            if (line.startsWith("X-WR-CALNAME:")) calName = unescape(line.substring(13)).trim()
            if (line == "BEGIN:VEVENT") {
                cur = LinkedHashMap()
                continue
            }
            if (line == "END:VEVENT") {
                cur?.let { out.add(it) }
                cur = null
                continue
            }
            val c = cur ?: continue
            val i = line.indexOf(':')
            if (i < 0) continue
            c[line.substring(0, i).substringBefore(';')] = line.substring(i + 1)
        }
        val events = out.mapNotNull { e ->
            val s = parseDate(e["DTSTART"]) ?: return@mapNotNull null
            val en = parseDate(e["DTEND"]) ?: return@mapNotNull null
            val icsUid = unescape(e["UID"])
            val rec = unescape(e["RECURRENCE-ID"])
            IcsEvent(
                name = unescape(e["SUMMARY"]).ifEmpty { "Ohne Titel" },
                date = s.first,
                start = s.second,
                end = en.second,
                room = unescape(e["LOCATION"]).takeIf { it.isNotEmpty() },
                desc = unescape(e["DESCRIPTION"]).takeIf { it.isNotEmpty() },
                icsUid = icsUid,
                icsKey = icsUid + if (rec.isNotEmpty()) "#$rec" else "",
                icsCal = calName,
                cancelled = Regex("CANCELLED", RegexOption.IGNORE_CASE).containsMatchIn(e["STATUS"].orEmpty()),
            )
        }
        return IcsCalendar(calName, events)
    }

    /** Nur nicht abgesagte Termine, mit neuen IDs (für „Ersetzen“). */
    fun parseEvents(text: String, idFor: () -> String): List<Event> =
        parseCalendar(text).events.filter { !it.cancelled }.map { it.toEvent(idFor()) }

    fun IcsEvent.toEvent(id: String, template: Event? = null): Event = Event(
        id = id,
        name = name,
        date = date,
        start = start,
        end = end,
        room = room,
        desc = desc,
        icsUid = icsUid,
        icsKey = icsKey,
        icsCal = icsCal,
        cancelled = template?.cancelled,
        topicId = template?.topicId,
        short = template?.short,
        dozent = template?.dozent,
        reminders = template?.reminders,
        extras = template?.extras ?: JsonObject(emptyMap()),
    )

    private fun keyOf(e: Event): String = e.icsKey?.takeIf { it.isNotEmpty() } ?: e.icsUid.orEmpty()

    private fun keyOf(e: IcsEvent): String = e.icsKey.ifEmpty { e.icsUid }

    /** Abgleich wie `syncICS`; gibt die neuen Termine und den Zähler zurück. */
    fun sync(
        current: List<Event>,
        parsed: IcsCalendar,
        idFor: () -> String,
    ): Pair<List<Event>, IcsSyncResult> {
        val events = parsed.events.filter { keyOf(it).isNotEmpty() }
        val activeKeys = events.filter { !it.cancelled }.map { keyOf(it) }.toSet()
        val cancelledKeys = events.filter { it.cancelled }.map { keyOf(it) }.toSet()

        var added = 0
        var updated = 0
        var removed = 0
        val result = current.toMutableList()
        for (ev in events) {
            if (ev.cancelled) continue
            val key = keyOf(ev)
            var index = result.indexOfFirst { keyOf(it) == key }
            if (index < 0) {
                index = result.indexOfFirst {
                    keyOf(it).isEmpty() && it.name == ev.name && it.date == ev.date && it.start == ev.start && it.end == ev.end
                }
            }
            if (index >= 0) {
                val old = result[index]
                result[index] = ev.toEvent(
                    id = old.id,
                    template = old,
                ).copy(icsUid = ev.icsUid.ifEmpty { old.icsUid }, icsKey = ev.icsKey.ifEmpty { old.icsKey }, icsCal = ev.icsCal)
                updated++
            } else {
                result.add(ev.toEvent(idFor()))
                added++
            }
        }

        val cal = parsed.calName
        val kept = result.filter { e ->
            val key = keyOf(e)
            if (key.isEmpty()) return@filter true
            if (cal.isNotEmpty() && !e.icsCal.isNullOrEmpty() && e.icsCal != cal) return@filter true
            if (key !in activeKeys || key in cancelledKeys) {
                removed++
                false
            } else {
                true
            }
        }
        return kept to IcsSyncResult(added, updated, removed)
    }

    fun syncInfo(at: Long, name: String, result: IcsSyncResult): JsonObject = JsonObject(
        linkedMapOf(
            "at" to JsonPrimitive(at),
            "name" to JsonPrimitive(name),
            "added" to JsonPrimitive(result.added),
            "updated" to JsonPrimitive(result.updated),
            "removed" to JsonPrimitive(result.removed),
        ),
    )

    fun syncAt(icsSync: JsonObject?): Long? =
        (icsSync?.get("at") as? JsonPrimitive)?.contentOrNull?.toLongOrNull()

    fun syncName(icsSync: JsonObject?): String =
        (icsSync?.get("name") as? JsonPrimitive)?.contentOrNull.orEmpty()

    fun syncCount(icsSync: JsonObject?, key: String): Int =
        (icsSync?.get(key) as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: 0
}
