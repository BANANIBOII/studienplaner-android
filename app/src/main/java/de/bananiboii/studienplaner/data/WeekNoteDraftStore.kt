package de.bananiboii.studienplaner.data

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/** Entwurf einer neuen Notiz wie im Web in `localStorage` (`{ text, topic }`). */
data class WeekNoteDraft(
    val text: String = "",
    val topic: String = "",
)

/** Schlüssel und JSON des Notiz-Entwurfs wie `noteFormDaten`/`input`-Listener der Web-App. */
object WeekNoteDrafts {
    fun key(moduleName: String, dateIso: String): String = "studienplaner-draft-$moduleName-$dateIso"

    fun encode(draft: WeekNoteDraft): String =
        JsonObject(
            mapOf(
                "text" to JsonPrimitive(draft.text),
                "topic" to JsonPrimitive(draft.topic),
            ),
        ).toString()

    fun decode(raw: String?): WeekNoteDraft? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val obj = Json.parseToJsonElement(raw).jsonObject
            WeekNoteDraft(
                text = (obj["text"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                topic = (obj["topic"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
            )
        }.getOrNull()
    }
}

/**
 * Speichert Notiz-Entwürfe nur auf diesem Gerät (SharedPreferences statt `localStorage` des Webs).
 * Der Schlüssel entspricht der Web-App; Entwürfe werden nicht synchronisiert.
 */
class WeekNoteDraftStore(context: Context) {
    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun load(moduleName: String, dateIso: String): WeekNoteDraft? =
        WeekNoteDrafts.decode(preferences.getString(WeekNoteDrafts.key(moduleName, dateIso), null))

    fun save(moduleName: String, dateIso: String, draft: WeekNoteDraft) {
        preferences.edit()
            .putString(WeekNoteDrafts.key(moduleName, dateIso), WeekNoteDrafts.encode(draft))
            .apply()
    }

    fun clear(moduleName: String, dateIso: String) {
        preferences.edit().remove(WeekNoteDrafts.key(moduleName, dateIso)).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "studienplaner-drafts"
    }
}
