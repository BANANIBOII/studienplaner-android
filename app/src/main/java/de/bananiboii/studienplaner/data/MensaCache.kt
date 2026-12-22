package de.bananiboii.studienplaner.data

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

data class MensaCachedWeek(
    val weekStart: String,
    val days: List<MensaDay>,
    val savedAt: Long,
)

interface MensaCacheStore {
    fun loadWeek(weekStart: String): MensaCachedWeek?
    fun saveWeek(week: MensaCachedWeek)
}

/** Eigenes Format und eigene Schlüssel, damit nichts mit der Web-App kollidiert. */
object MensaCacheFormat {
    const val FORMAT = "de.bananiboii.studienplaner.android.mensa"
    const val VERSION = 1
    const val MAX_WEEKS = 6

    fun encode(weeks: Collection<MensaCachedWeek>): String {
        val weekMap = LinkedHashMap<String, JsonElement>()
        weeks.sortedByDescending { it.savedAt }.take(MAX_WEEKS).forEach { week ->
            val obj = LinkedHashMap<String, JsonElement>()
            obj["weekStart"] = JsonPrimitive(week.weekStart)
            obj["savedAt"] = JsonPrimitive(week.savedAt)
            obj["days"] = JsonArray(week.days.map { MensaJson.encodeDay(it) })
            weekMap[week.weekStart] = JsonObject(obj)
        }
        val root = LinkedHashMap<String, JsonElement>()
        root["format"] = JsonPrimitive(FORMAT)
        root["formatVersion"] = JsonPrimitive(VERSION)
        root["weeks"] = JsonObject(weekMap)
        return JsonObject(root).toString()
    }

    fun decode(text: String): Map<String, MensaCachedWeek> {
        val root = try {
            Json.parseToJsonElement(text) as? JsonObject
        } catch (_: Exception) {
            null
        } ?: return emptyMap()
        val format = (root["format"] as? JsonPrimitive)?.contentOrNull
        val version = (root["formatVersion"] as? JsonPrimitive)?.intOrNull
        if (format != FORMAT || version != VERSION) return emptyMap()
        val weeks = root["weeks"] as? JsonObject ?: return emptyMap()
        val result = LinkedHashMap<String, MensaCachedWeek>()
        weeks.forEach { (_, value) ->
            val obj = value as? JsonObject ?: return@forEach
            val weekStart = (obj["weekStart"] as? JsonPrimitive)?.contentOrNull?.trim() ?: return@forEach
            if (weekStart.isBlank()) return@forEach
            val savedAt = (obj["savedAt"] as? JsonPrimitive)?.longOrNull ?: 0L
            val daysArray = obj["days"] as? JsonArray ?: return@forEach
            val days = daysArray.mapNotNull { (it as? JsonObject)?.let(MensaJson::decodeDay) }
            if (days.isNotEmpty()) {
                result[weekStart] = MensaCachedWeek(weekStart = weekStart, days = days, savedAt = savedAt)
            }
        }
        return result
    }
}

class SharedPreferencesMensaCache(context: Context) : MensaCacheStore {
    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun loadWeek(weekStart: String): MensaCachedWeek? = readAll()[weekStart]

    override fun saveWeek(week: MensaCachedWeek) {
        val weeks = readAll().toMutableMap()
        weeks[week.weekStart] = week
        val kept = weeks.values.sortedByDescending { it.savedAt }.take(MensaCacheFormat.MAX_WEEKS)
        preferences.edit().putString(KEY, MensaCacheFormat.encode(kept)).apply()
    }

    private fun readAll(): Map<String, MensaCachedWeek> {
        val raw = preferences.getString(KEY, null) ?: return emptyMap()
        return try {
            MensaCacheFormat.decode(raw)
        } catch (_: Exception) {
            emptyMap()
        }
    }

    companion object {
        const val PREFERENCES_NAME = "studienplaner_android_mensa_v1"
        private const val KEY = "mensa_cache_v1"
    }
}
