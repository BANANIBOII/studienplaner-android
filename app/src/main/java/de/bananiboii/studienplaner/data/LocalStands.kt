package de.bananiboii.studienplaner.data

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

/** Eine lokale Sicherung wie `studienplaner-stands-v1` der Web-App. */
data class LocalStand(val t: Long, val reason: String, val data: String)

/** Reine Regeln der lokalen Stände: höchstens 5, Budget wie `fitStands` der Web-App. */
object LocalStandsLogic {
    const val MAX = 5
    const val BUDGET = 2_500_000
    const val MIN_BUDGET = 400_000
    const val SAME_WINDOW_MS = 5 * 60_000L

    fun parse(text: String?): List<LocalStand> {
        if (text.isNullOrBlank()) return emptyList()
        val array = runCatching { Json.parseToJsonElement(text) as? JsonArray }.getOrNull() ?: return emptyList()
        return array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val data = (obj["data"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
            val t = (obj["t"] as? JsonPrimitive)?.longOrNull ?: return@mapNotNull null
            val reason = (obj["reason"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } ?: "Änderung"
            LocalStand(t = t, reason = reason, data = data)
        }
    }

    fun encode(stands: List<LocalStand>): String = JsonArray(
        stands.map { stand ->
            val obj = LinkedHashMap<String, JsonPrimitive>()
            obj["t"] = JsonPrimitive(stand.t)
            obj["reason"] = JsonPrimitive(stand.reason)
            obj["data"] = JsonPrimitive(stand.data)
            JsonObject(obj)
        },
    ).toString()

    fun budget(dataLength: Int): Int = maxOf(MIN_BUDGET, minOf(BUDGET, dataLength * 16))

    fun fit(stands: List<LocalStand>, dataLength: Int): List<LocalStand> {
        val out = stands.takeLast(MAX).toMutableList()
        if (out.isEmpty()) return out
        val limit = budget(dataLength)
        while (out.size > 1 && encode(out).length > limit) out.removeAt(0)
        return out
    }

    /** Wie `storeStand`: gleicher Inhalt erzeugt keinen neuen Stand; alte werden nach Budget entfernt. */
    fun update(
        existing: List<LocalStand>,
        reason: String,
        data: String,
        nowMillis: Long,
        force: Boolean,
    ): List<LocalStand> {
        val last = existing.lastOrNull()
        val same = last != null && last.data == data
        val cleanReason = reason.ifBlank { "Änderung" }
        val next = if (same) existing else existing + LocalStand(nowMillis, cleanReason, data)
        val fitted = fit(next, data.length)
        val skip = same && !force && nowMillis - (last?.t ?: 0L) < SAME_WINDOW_MS
        return if (skip && fitted.size == existing.size) existing else fitted
    }
}

class LocalStandStore(context: Context) {
    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun all(): List<LocalStand> = LocalStandsLogic.parse(preferences.getString(KEY_STANDS, null))

    fun count(): Int = all().size

    /** Speichert den aktuellen Stand; `true`, wenn ein neuer Stand mit neuem Zeitpunkt entstanden ist. */
    fun saveDoc(doc: UserData, reason: String, force: Boolean, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val data = UserDataJson.toJson(doc).toString()
        val before = all()
        val beforeT = before.lastOrNull()?.t
        val after = LocalStandsLogic.update(before, reason, data, nowMillis, force)
        if (after != before) {
            preferences.edit().putString(KEY_STANDS, LocalStandsLogic.encode(after)).apply()
        }
        val afterT = after.lastOrNull()?.t
        return before.isEmpty() || (afterT != null && afterT != beforeT)
    }

    private companion object {
        const val PREFERENCES_NAME = "studienplaner-stands-v1"
        const val KEY_STANDS = "stands"
    }
}
