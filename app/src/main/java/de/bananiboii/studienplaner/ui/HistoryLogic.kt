package de.bananiboii.studienplaner.ui

import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.data.UserDataJson
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/**
 * Rückgängig/Wiederholen wie in der Web-App: Momentaufnahmen des Dokuments ohne Gerätestand,
 * `updatedAt`, `history` und `future`. Der Verlauf bleibt im Arbeitsspeicher (max. 20 Schritte).
 */
object HistoryLogic {
    const val HISTORY_MAX = 20
    private const val DEFAULT_LABEL = "Änderung"

    private val json = Json { ignoreUnknownKeys = true }

    /** Dokument als JSON ohne `geraetStand`, `updatedAt`, `history` und `future`. */
    fun snapshot(doc: UserData): String {
        val map = LinkedHashMap<String, JsonElement>()
        map.putAll(UserDataJson.toJson(doc))
        map.remove("geraetStand")
        map.remove("history")
        map.remove("future")
        map.remove("updatedAt")
        return JsonObject(map).toString()
    }

    /** Stellt eine Momentaufnahme wieder her und behält den Gerätestand des aktuellen Dokuments. */
    fun restore(snapshot: String, current: UserData): UserData {
        val parsed = UserDataJson.parse(snapshot)
        val stand = current.extras["geraetStand"] ?: return parsed
        val extras = LinkedHashMap<String, JsonElement>()
        extras.putAll(parsed.extras)
        extras["geraetStand"] = stand
        return parsed.copy(extras = JsonObject(extras))
    }

    /** Hinweis wie `diffLabel` der Web-App: was sich zwischen zwei Momentaufnahmen geändert hat. */
    fun diffLabel(prev: String, cur: String): String {
        val a = runCatching { json.parseToJsonElement(prev) as? JsonObject }.getOrNull() ?: return DEFAULT_LABEL
        val b = runCatching { json.parseToJsonElement(cur) as? JsonObject }.getOrNull() ?: return DEFAULT_LABEL
        for ((key, noun) in listOf("todos" to "Aufgabe", "events" to "Termin", "cards" to "Karte")) {
            val x = a.arrayOfObjects(key)
            val y = b.arrayOfObjects(key)
            if (x.size > y.size) return "$noun gelöscht"
            if (x.size < y.size) return "$noun hinzugefügt"
            val index = x.indices.firstOrNull { x[it].toString() != y[it].toString() } ?: continue
            val title = y[index].string("title").orEmpty()
            if (key == "todos" && x[index].bool("done") != y[index].bool("done")) {
                val done = y[index].bool("done") == true
                return "${if (done) "Aufgabe erledigt" else "Aufgabe wieder offen"}: $title"
            }
            return "$noun geändert" + if (title.isNotEmpty()) ": $title" else ""
        }
        val ma = (a["modules"] as? JsonObject)?.keys?.toList().orEmpty()
        val mb = (b["modules"] as? JsonObject)?.keys?.toList().orEmpty()
        if (ma.size != mb.size) return if (ma.size > mb.size) "Protokoll gelöscht" else "Protokoll angelegt"
        val na = noteCount(a["modules"] as? JsonObject, ma)
        val nb = noteCount(b["modules"] as? JsonObject, mb)
        if (na != nb) return if (na > nb) "Protokoll-Eintrag gelöscht" else "Protokoll-Eintrag hinzugefügt"
        return DEFAULT_LABEL
    }

    private fun JsonObject.arrayOfObjects(key: String): List<JsonObject> =
        (this[key] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()

    private fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull

    private fun noteCount(modules: JsonObject?, names: List<String>): Int =
        names.sumOf { name -> ((modules?.get(name) as? JsonObject)?.get("notes") as? JsonArray)?.size ?: 0 }
}
