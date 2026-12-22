package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Ein Eintrag, den beide Geräte seit dem letzten gemeinsamen Stand unterschiedlich geändert haben. */
data class MergeConflict(
    val kind: String,
    val mod: String? = null,
    val id: String,
    val local: JsonElement,
    val remote: JsonElement,
) {
    fun kindLabel(): String = when (kind) {
        "event" -> "Termin"
        "todo" -> "Aufgabe"
        "card" -> "Karte"
        "note" -> "Mitschrift"
        "topic" -> "Thema"
        else -> "Eintrag"
    }

    fun localTitle(): String = extractTitle(local)

    fun remoteTitle(): String = extractTitle(remote)
}

data class MergeResult(
    val doc: UserData,
    val conflicts: List<MergeConflict>,
)

/**
 * Drei-Wege-Abgleich wie in der Web-App (`mergeDocs`, `mergeModules`, `mergeList`):
 * - Gemeinsamer Stand ist `base` (der Stand nach dem letzten Abgleich, ohne Papierkorb).
 * - Pro Eintrag (events, todos, cards, Notizen, Themen) gilt die Änderung der Seite, die sich
 *   gegenüber `base` geändert hat. Haben beide Seiten denselben Eintrag unterschiedlich geändert,
 *   bleibt der lokale Eintrag stehen und die andere Fassung wird als Konflikt gemeldet.
 * - Wurde ein Eintrag auf einer Seite gelöscht und auf der anderen nicht geändert, ist er weg.
 * - Module werden pro Modul und darin pro Notiz/Thema zusammengeführt; ein leerer Modulblock
 *   überschreibt nie einen vollen.
 * - Unbekannte Felder werden mitgeführt.
 */
object UserDataMerge {
    private val MERGE_KIND = mapOf("events" to "event", "todos" to "todo", "cards" to "card")

    fun merge(base: UserData?, local: UserData, remote: UserData): MergeResult {
        val conflicts = ArrayList<MergeConflict>()
        val baseJson = base?.let { UserDataJson.toJson(it) } ?: JsonObject(emptyMap())
        val localJson = UserDataJson.toJson(local)
        val remoteJson = UserDataJson.toJson(remote)
        val out = LinkedHashMap<String, JsonElement>()
        val keys = LinkedHashSet<String>()
        keys.addAll(localJson.keys)
        keys.addAll(remoteJson.keys)
        for (key in keys) {
            val hasLocal = localJson.containsKey(key)
            val hasRemote = remoteJson.containsKey(key)
            val l = localJson[key]
            val r = remoteJson[key]
            val b = baseJson[key]
            when {
                key == "modules" -> {
                    val mergedModules = mergeModules(b, l, r, conflicts)
                    if (mergedModules != null) out[key] = mergedModules
                }
                l is JsonArray && r is JsonArray &&
                    (hasIds(l) || l.isEmpty()) && (hasIds(r) || r.isEmpty()) -> {
                    out[key] = JsonArray(mergeList(b, l, r, MERGE_KIND[key], null, conflicts))
                }
                !hasRemote -> out[key] = l!!
                !hasLocal -> out[key] = r!!
                else -> out[key] = if (jsonEquals(l, b)) r!! else l!!
            }
        }
        val mergedUpdatedAt = maxOf(local.updatedAt, remote.updatedAt)
        out["updatedAt"] = JsonPrimitive(mergedUpdatedAt)
        val doc = UserDataJson.parse(JsonObject(out))
        return MergeResult(doc = doc, conflicts = conflicts)
    }

    private fun mergeModules(
        base: JsonElement?,
        local: JsonElement?,
        remote: JsonElement?,
        conflicts: MutableList<MergeConflict>,
    ): JsonElement? {
        val lObj = local as? JsonObject
        val rObj = remote as? JsonObject
        val bObj = base as? JsonObject ?: JsonObject(emptyMap())
        val lEmpty = lObj == null || lObj.isEmpty()
        val rEmpty = rObj == null || rObj.isEmpty()
        if (lEmpty) return remote
        if (rEmpty) return local
        val left = lObj ?: return remote
        val right = rObj ?: return local
        val out = LinkedHashMap<String, JsonElement>()
        val keys = LinkedHashSet<String>()
        keys.addAll(left.keys)
        keys.addAll(right.keys)
        keys.addAll(bObj.keys)
        for (name in keys) {
            val baseModule = bObj[name]
            val localModule = left[name]?.takeUnless { it is JsonNull }
            val remoteModule = right[name]?.takeUnless { it is JsonNull }
            if (localModule == null && remoteModule == null) continue
            if (localModule == null) {
                out[name] = remoteModule!!
                continue
            }
            if (remoteModule == null) {
                out[name] = localModule
                continue
            }
            val pickElement = if (jsonEquals(localModule, baseModule)) remoteModule else localModule
            val pick = pickElement as? JsonObject ?: JsonObject(emptyMap())
            val baseModuleObj = baseModule as? JsonObject
            val localObj = localModule as? JsonObject
            val remoteObj = remoteModule as? JsonObject
            val notes = mergeIds(
                localObj?.get("notes"), remoteObj?.get("notes"), "note", name, baseModuleObj, conflicts,
            )
            val topics = mergeIds(
                localObj?.get("topics"), remoteObj?.get("topics"), "topic", name, baseModuleObj, conflicts,
            )
            val merged = LinkedHashMap<String, JsonElement>()
            merged.putAll(pick)
            merged["notes"] = notes
            merged["topics"] = topics
            out[name] = JsonObject(merged)
        }
        return JsonObject(out)
    }

    private fun mergeIds(
        x: JsonElement?,
        y: JsonElement?,
        kind: String,
        mod: String,
        baseModule: JsonObject?,
        conflicts: MutableList<MergeConflict>,
    ): JsonElement {
        val left = x as? JsonArray
        val right = y as? JsonArray
        if (left == null || right == null || !hasIds(left) || !hasIds(right)) {
            return if (x == null || x is JsonNull) JsonArray(emptyList()) else x
        }
        val baseList = baseModule?.get(if (kind == "note") "notes" else "topics") as? JsonArray
        return JsonArray(mergeList(baseList, left, right, kind, mod, conflicts))
    }

    private fun mergeList(
        base: JsonElement?,
        local: JsonArray,
        remote: JsonArray,
        kind: String?,
        mod: String?,
        conflicts: MutableList<MergeConflict>,
    ): List<JsonElement> {
        val baseById = byId(base as? JsonArray)
        val localById = byId(local)
        val remoteById = byId(remote)
        val out = ArrayList<JsonElement>()
        val seen = HashSet<String>()
        val combined = ArrayList<JsonElement>(local.size + remote.size)
        combined.addAll(local)
        combined.addAll(remote)
        for (element in combined) {
            val obj = element as? JsonObject ?: continue
            val key = idKey(obj) ?: continue
            if (!seen.add(key)) continue
            val l = localById[key]
            val r = remoteById[key]
            val b = baseById[key]
            val keep: JsonObject?
            if (l != null && r != null) {
                if (b != null && kind != null && !jsonEquals(l, b) && !jsonEquals(r, b) && !jsonEquals(l, r)) {
                    conflicts.add(MergeConflict(kind = kind, mod = mod, id = key, local = l, remote = r))
                    keep = l
                } else {
                    keep = when {
                        !jsonEquals(l, b) -> l
                        !jsonEquals(r, b) -> r
                        else -> l
                    }
                }
            } else if (l != null) {
                // Auf dem anderen Gerät gelöscht, außer hier geändert.
                keep = if (b == null || !jsonEquals(l, b)) l else null
            } else if (r != null) {
                // Hier gelöscht, außer auf dem anderen Gerät geändert.
                keep = if (b == null || !jsonEquals(r, b)) r else null
            } else {
                keep = null
            }
            if (keep != null) out.add(keep)
        }
        return out
    }

    private fun hasIds(arr: JsonArray): Boolean = arr.all { element ->
        element is JsonObject && element.containsKey("id")
    }

    private fun idKey(obj: JsonObject): String? {
        val element = obj["id"] ?: return null
        if (element is JsonPrimitive && element !is JsonNull) {
            return element.contentOrNull ?: element.toString()
        }
        return element.toString()
    }

    private fun byId(arr: JsonArray?): Map<String, JsonObject> {
        val map = LinkedHashMap<String, JsonObject>()
        arr?.forEach { element ->
            val obj = element as? JsonObject ?: return@forEach
            val key = idKey(obj) ?: return@forEach
            map[key] = obj
        }
        return map
    }
}

/** Gemeinsamer Stand für den Abgleich: ohne Papierkorb, ohne Gerätestand und ohne Verlauf (wie `syncBase` der Web-App). */
internal fun coreOf(data: UserData): UserData = data.copy(
    trash = emptyList(),
    extras = JsonObject(data.extras.filterKeys { it != "geraetStand" && it != "history" && it != "future" }),
)

/** Für den Inhaltsvergleich ohne den gerätespezifischen Web-Stand `geraetStand`. */
internal fun stripGeraetStand(data: UserData): UserData = data.copy(
    extras = JsonObject(data.extras.filterKeys { it != "geraetStand" }),
)

private fun extractTitle(element: JsonElement): String {
    val obj = element as? JsonObject ?: return ""
    val key = when {
        obj.containsKey("title") -> "title"
        obj.containsKey("name") -> "name"
        obj.containsKey("done") -> "done"
        else -> return ""
    }
    val text = (obj[key] as? JsonPrimitive)?.contentOrNull ?: return ""
    return text.lineSequence().firstOrNull()?.take(80) ?: ""
}
