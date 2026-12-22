package de.bananiboii.studienplaner.data

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/** Lokaler Stand eines Kontos: aktuelles Dokument, gemeinsamer Stand und letzter Server-Zeitstempel. */
data class LocalUserData(
    val doc: UserData,
    val base: UserData?,
    val remoteStamp: String?,
    val pendingUpload: Boolean,
    val lastSyncAtMillis: Long? = null,
)

interface UserDataLocalStore {
    fun load(userId: String): LocalUserData?
    fun save(userId: String, state: LocalUserData)
    fun clear(userId: String)
}

/**
 * Eigenes Format und eigene Schlüssel, damit nichts mit der Web-App kollidiert.
 * Die Web-App nutzt `studienplaner-v1`, `studienplaner-sync-base` usw. im Browser-Speicher;
 * hier liegen app-private SharedPreferences mit eigenem Format-Kennzeichen und Schlüssel-Präfix.
 */
object UserDataLocalFormat {
    const val FORMAT = "de.bananiboii.studienplaner.android.userdata"
    const val VERSION = 1

    fun encode(state: LocalUserData): String {
        val out = LinkedHashMap<String, JsonElement>()
        out["format"] = JsonPrimitive(FORMAT)
        out["formatVersion"] = JsonPrimitive(VERSION)
        out["doc"] = UserDataJson.toJson(state.doc)
        out["base"] = state.base?.let { UserDataJson.toJson(it) } ?: JsonNull
        out["remoteStamp"] = state.remoteStamp?.let { JsonPrimitive(it) } ?: JsonNull
        out["pendingUpload"] = JsonPrimitive(state.pendingUpload)
        out["lastSyncAtMillis"] = state.lastSyncAtMillis?.let { JsonPrimitive(it) } ?: JsonNull
        return JsonObject(out).toString()
    }

    fun decode(text: String): LocalUserData? {
        val root = try {
            Json.parseToJsonElement(text) as? JsonObject
        } catch (_: Exception) {
            null
        } ?: return null
        val format = (root["format"] as? JsonPrimitive)?.contentOrNull
        val version = (root["formatVersion"] as? JsonPrimitive)?.intOrNull
        if (format != FORMAT || version != VERSION) return null
        val docObject = root["doc"] as? JsonObject ?: return null
        val doc = try {
            UserDataJson.parse(docObject)
        } catch (_: Exception) {
            return null
        }
        val base = (root["base"] as? JsonObject)?.let {
            try {
                UserDataJson.parse(it)
            } catch (_: Exception) {
                return null
            }
        }
        val remoteStamp = (root["remoteStamp"] as? JsonPrimitive)?.contentOrNull
        val pending = (root["pendingUpload"] as? JsonPrimitive)?.booleanOrNull ?: false
        val lastSync = (root["lastSyncAtMillis"] as? JsonPrimitive)?.longOrNull
        return LocalUserData(
            doc = doc,
            base = base,
            remoteStamp = remoteStamp,
            pendingUpload = pending,
            lastSyncAtMillis = lastSync,
        )
    }
}

class SharedPreferencesUserDataStore(context: Context) : UserDataLocalStore {
    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun load(userId: String): LocalUserData? {
        val raw = preferences.getString(key(userId), null) ?: return null
        val decoded = try {
            UserDataLocalFormat.decode(raw)
        } catch (_: Exception) {
            null
        }
        if (decoded == null) {
            preferences.edit().remove(key(userId)).apply()
        }
        return decoded
    }

    override fun save(userId: String, state: LocalUserData) {
        preferences.edit().putString(key(userId), UserDataLocalFormat.encode(state)).apply()
    }

    override fun clear(userId: String) {
        preferences.edit().remove(key(userId)).apply()
    }

    private fun key(userId: String): String = "$KEY_PREFIX$userId"

    companion object {
        const val PREFERENCES_NAME = "studienplaner_android_userdata_v1"
        private const val KEY_PREFIX = "android_userdata_v1_"
    }
}
