package de.bananiboii.studienplaner.data

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response

private val SettingsAccountJson = Json { ignoreUnknownKeys = true }
private val SettingsAccountMediaType = "application/json; charset=utf-8".toMediaType()

/** Ein Eintrag der Geräte-Liste aus der Edge Function `geraete` wie in der Web-App. */
data class AccountDevice(
    val id: String,
    val name: String,
    val aktuell: Boolean = false,
    val aktiv: String? = null,
    val angelegt: String? = null,
    val push: Boolean = false,
)

class DeviceApiException(
    val messageText: String,
    val sessionExpired: Boolean = false,
) : Exception(messageText)

interface UserSecretsApi {
    suspend fun fetchUpdatedAt(accessToken: String, userId: String): String?
    suspend fun saveKey(accessToken: String, userId: String, key: String)
    suspend fun deleteKey(accessToken: String, userId: String)
}

interface DevicesApi {
    suspend fun listDevices(accessToken: String): List<AccountDevice>
    suspend fun signOutDevice(accessToken: String, id: String)
}

object UserSecretsJson {
    /** `[{ "updated_at": "..." }]` oder `[]` aus PostgREST; die Key-Spalte wird nie gelesen. */
    fun parseUpdatedAt(body: String): String? {
        val array = runCatching { Json.parseToJsonElement(body) as? JsonArray }.getOrNull() ?: return null
        val row = array.firstOrNull() as? JsonObject ?: return null
        return (row["updated_at"] as? JsonPrimitive)?.contentOrNull
    }

    fun errorCode(body: String): String? {
        val obj = runCatching { Json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return null
        return (obj["code"] as? JsonPrimitive)?.contentOrNull
    }
}

object DevicesJson {
    fun parseList(body: String): List<AccountDevice> {
        val root = runCatching { Json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return emptyList()
        val array = root["geraete"] as? JsonArray ?: return emptyList()
        return array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val id = (obj["id"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
            AccountDevice(
                id = id,
                name = (obj["name"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                aktuell = (obj["aktuell"] as? JsonPrimitive)?.booleanOrNull == true,
                aktiv = (obj["aktiv"] as? JsonPrimitive)?.contentOrNull,
                angelegt = (obj["angelegt"] as? JsonPrimitive)?.contentOrNull,
                push = (obj["push"] as? JsonPrimitive)?.booleanOrNull == true,
            )
        }
    }

    fun parseOk(body: String): Boolean {
        val root = runCatching { Json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return false
        return (root["ok"] as? JsonPrimitive)?.booleanOrNull == true
    }

    fun parseError(body: String): String? {
        val root = runCatching { Json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return null
        return (root["fehler"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
    }
}

/**
 * Zugriff auf `user_secrets` wie die Web-App (supabase-js): nur Status (`updated_at`) lesen,
 * Key einfügen bzw. bei vorhandenem Eintrag (Fehlercode 23505) ändern, Key löschen.
 * Die Key-Spalte wird nie ausgelesen.
 */
class SupabaseUserSecretsApi(
    baseUrl: String,
    private val anonKey: String,
    private val client: OkHttpClient = defaultHttpClient(),
    private val clock: () -> Long = { System.currentTimeMillis() },
) : UserSecretsApi {
    private val baseUrl = baseUrl.trimEnd('/')

    override suspend fun fetchUpdatedAt(accessToken: String, userId: String): String? =
        withContext(Dispatchers.IO) {
            val url = "$baseUrl/rest/v1/user_secrets".toHttpUrl().newBuilder()
                .addQueryParameter("select", "updated_at")
                .addQueryParameter("user_id", "eq.$userId")
                .build()
            val request = Request.Builder()
                .url(url)
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()
            val response = execute(request)
            response.use {
                val body = it.body?.string().orEmpty()
                if (!it.isSuccessful) throw AuthException(failureFor(it.code))
                UserSecretsJson.parseUpdatedAt(body)
            }
        }

    override suspend fun saveKey(accessToken: String, userId: String, key: String) =
        withContext(Dispatchers.IO) {
            val stamp = isoUtcTimestamp(clock())
            val insert = LinkedHashMap<String, kotlinx.serialization.json.JsonElement>()
            insert["user_id"] = JsonPrimitive(userId)
            insert["gemini_key"] = JsonPrimitive(key)
            insert["updated_at"] = JsonPrimitive(stamp)
            val insertRequest = Request.Builder()
                .url("$baseUrl/rest/v1/user_secrets".toHttpUrl())
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $accessToken")
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("Prefer", "return=minimal")
                .post(JsonObject(insert).toString().toRequestBody(SettingsAccountMediaType))
                .build()
            val insertResponse = execute(insertRequest)
            val insertBody = insertResponse.use { it.body?.string().orEmpty() }
            if (insertResponse.isSuccessful) return@withContext
            if (UserSecretsJson.errorCode(insertBody) != "23505") {
                throw AuthException(failureFor(insertResponse.code))
            }

            val update = LinkedHashMap<String, kotlinx.serialization.json.JsonElement>()
            update["gemini_key"] = JsonPrimitive(key)
            update["updated_at"] = JsonPrimitive(stamp)
            val patchUrl = "$baseUrl/rest/v1/user_secrets".toHttpUrl().newBuilder()
                .addQueryParameter("user_id", "eq.$userId")
                .build()
            val patchRequest = Request.Builder()
                .url(patchUrl)
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $accessToken")
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("Prefer", "return=minimal")
                .patch(JsonObject(update).toString().toRequestBody(SettingsAccountMediaType))
                .build()
            val patchResponse = execute(patchRequest)
            patchResponse.use {
                it.body?.string()
                if (!it.isSuccessful) throw AuthException(failureFor(it.code))
            }
        }

    override suspend fun deleteKey(accessToken: String, userId: String) =
        withContext(Dispatchers.IO) {
            val url = "$baseUrl/rest/v1/user_secrets".toHttpUrl().newBuilder()
                .addQueryParameter("user_id", "eq.$userId")
                .build()
            val request = Request.Builder()
                .url(url)
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .header("Prefer", "return=minimal")
                .delete()
                .build()
            val response = execute(request)
            response.use {
                it.body?.string()
                if (!it.isSuccessful) throw AuthException(failureFor(it.code))
            }
        }

    private fun execute(request: Request): Response = try {
        client.newCall(request).execute()
    } catch (e: IOException) {
        throw AuthException(AuthFailure.NO_NETWORK, e)
    }

    private fun failureFor(code: Int): AuthFailure = when {
        code == 401 -> AuthFailure.SESSION_EXPIRED
        code == 429 -> AuthFailure.TOO_MANY_REQUESTS
        code >= 500 -> AuthFailure.SERVER
        else -> AuthFailure.UNKNOWN
    }
}

/** Zugriff auf die Edge Function `geraete` wie in der Web-App (Liste und Abmelden). */
class SupabaseDevicesApi(
    baseUrl: String,
    private val anonKey: String,
    private val client: OkHttpClient = defaultHttpClient(),
) : DevicesApi {
    private val baseUrl = baseUrl.trimEnd('/')

    override suspend fun listDevices(accessToken: String): List<AccountDevice> =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("$baseUrl/functions/v1/geraete".toHttpUrl())
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()
            val response = execute(request)
            response.use {
                val body = it.body?.string().orEmpty()
                if (it.code == 401) throw DeviceApiException("anmelden", sessionExpired = true)
                if (!it.isSuccessful) throw DeviceApiException(DevicesJson.parseError(body) ?: "fehler")
                DevicesJson.parseList(body)
            }
        }

    override suspend fun signOutDevice(accessToken: String, id: String) =
        withContext(Dispatchers.IO) {
            val body = JsonObject(mapOf("id" to JsonPrimitive(id)))
            val request = Request.Builder()
                .url("$baseUrl/functions/v1/geraete".toHttpUrl())
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $accessToken")
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .post(body.toString().toRequestBody(SettingsAccountMediaType))
                .build()
            val response = execute(request)
            response.use {
                val text = it.body?.string().orEmpty()
                if (it.code == 401) throw DeviceApiException("anmelden", sessionExpired = true)
                if (!it.isSuccessful || !DevicesJson.parseOk(text)) {
                    throw DeviceApiException(DevicesJson.parseError(text) ?: "fehler")
                }
            }
        }

    private fun execute(request: Request): Response = try {
        client.newCall(request).execute()
    } catch (e: IOException) {
        throw DeviceApiException("fehler")
    }
}
