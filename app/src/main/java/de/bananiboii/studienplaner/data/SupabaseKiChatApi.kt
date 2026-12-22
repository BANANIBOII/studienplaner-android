package de.bananiboii.studienplaner.data

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

private val KiChatMediaType = "application/json; charset=utf-8".toMediaType()
private val KiChatJson = Json { ignoreUnknownKeys = true }

// Die Funktion ki-chat probiert bis zu drei Gemini-Modelle (je 25 s); deshalb länger warten als beim Rest.
private val KiChatHttpClient: OkHttpClient = defaultHttpClient().newBuilder()
    .readTimeout(90, TimeUnit.SECONDS)
    .callTimeout(90, TimeUnit.SECONDS)
    .build()

/**
 * Zugriff auf die Tabelle `ki_chat` (Verlauf) und die Supabase-Funktion `ki-chat`.
 * Gleiche Spalten, Reihenfolge und Fehlerkennungen wie in der Web-App.
 * Der Gemini-Schlüssel bleibt in `user_secrets`; diese App liest und schreibt ihn nie.
 */
class SupabaseKiChatApi(
    baseUrl: String,
    private val anonKey: String,
    private val client: OkHttpClient = KiChatHttpClient,
) : KiChatApi {
    private val baseUrl = baseUrl.trimEnd('/')

    override suspend fun fetchLatest(accessToken: String, userId: String, limit: Int): List<KiChatMessage> =
        withContext(Dispatchers.IO) {
            val rows = fetchPage(accessToken, userId, limit, beforeErstellt = null)
            rows.sortedWith(compareBy<KiChatMessage>({ it.erstellt }, { it.id }))
        }

    override suspend fun fetchOlder(
        accessToken: String,
        userId: String,
        beforeErstellt: String,
        limit: Int,
    ): List<KiChatMessage> = withContext(Dispatchers.IO) {
        val rows = fetchPage(accessToken, userId, limit, beforeErstellt)
        rows.sortedWith(compareBy<KiChatMessage>({ it.erstellt }, { it.id }))
    }

    private fun fetchPage(
        accessToken: String,
        userId: String,
        limit: Int,
        beforeErstellt: String?,
    ): List<KiChatMessage> {
        val urlBuilder = "$baseUrl/rest/v1/ki_chat".toHttpUrl().newBuilder()
            .addQueryParameter("select", "id,rolle,text,optionen,vorschlag,erstellt")
            .addQueryParameter("user_id", "eq.$userId")
            .addQueryParameter("order", "erstellt.desc,id.desc")
            .addQueryParameter("limit", limit.toString())
        if (beforeErstellt != null) {
            urlBuilder.addQueryParameter("erstellt", "lte.$beforeErstellt")
        }
        val request = Request.Builder()
            .url(urlBuilder.build())
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $accessToken")
            .header("Accept", "application/json")
            .get()
            .build()
        val response = try {
            client.newCall(request).execute()
        } catch (e: IOException) {
            throw AuthException(AuthFailure.NO_NETWORK, e)
        }
        return response.use {
            val body = it.body.string()
            if (it.code == 401) throw AuthException(AuthFailure.SESSION_EXPIRED)
            if (!it.isSuccessful) throw AuthException(mapRestFailure(it.code))
            parseRows(body)
        }
    }

    override suspend fun sendMessage(accessToken: String, text: String): KiChatReply =
        withContext(Dispatchers.IO) {
            val body = JsonObject(mapOf<String, kotlinx.serialization.json.JsonElement>("text" to JsonPrimitive(text)))
                .toString()
                .toRequestBody(KiChatMediaType)
            val request = Request.Builder()
                .url("$baseUrl/functions/v1/ki-chat".toHttpUrl())
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $accessToken")
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .post(body)
                .build()
            val response = try {
                client.newCall(request).execute()
            } catch (e: IOException) {
                throw AuthException(AuthFailure.NO_NETWORK, e)
            }
            response.use {
                val raw = it.body.string()
                val obj = try {
                    KiChatJson.parseToJsonElement(raw) as? JsonObject
                } catch (_: Exception) {
                    null
                }
                val fehler = (obj?.get("fehler") as? JsonPrimitive)?.contentOrNull
                if (it.code == 401 || fehler == "anmelden") throw AuthException(AuthFailure.SESSION_EXPIRED)
                if (!it.isSuccessful || fehler != null) throw KiChatException(mapFunctionFailure(fehler, it.code))
                val antwort = (obj?.get("antwort") as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                if (obj == null || antwort.isEmpty()) throw KiChatException(KiChatFailure.INVALID_RESPONSE)
                val optionen = (obj["optionen"] as? JsonArray)
                    ?.mapNotNull { item -> (item as? JsonPrimitive)?.contentOrNull?.trim() }
                    ?.filter { option -> option.isNotEmpty() }
                    .orEmpty()
                val id = (obj["id"] as? JsonPrimitive)?.contentOrNull?.takeIf { value -> value.isNotBlank() }
                KiChatReply(id = id, antwort = antwort, optionen = optionen)
            }
        }

    override suspend fun clearHistory(accessToken: String, userId: String) {
        withContext(Dispatchers.IO) {
            val url = "$baseUrl/rest/v1/ki_chat".toHttpUrl().newBuilder()
                .addQueryParameter("user_id", "eq.$userId")
                .build()
            val request = Request.Builder()
                .url(url)
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $accessToken")
                .delete()
                .build()
            val response = try {
                client.newCall(request).execute()
            } catch (e: IOException) {
                throw AuthException(AuthFailure.NO_NETWORK, e)
            }
            response.use {
                it.body.string()
                if (it.code == 401) throw AuthException(AuthFailure.SESSION_EXPIRED)
                if (!it.isSuccessful) throw AuthException(mapRestFailure(it.code))
            }
        }
    }

    override suspend fun updateVorschlag(
        accessToken: String,
        userId: String,
        messageId: String,
        vorschlag: JsonObject,
    ) {
        withContext(Dispatchers.IO) {
            val url = "$baseUrl/rest/v1/ki_chat".toHttpUrl().newBuilder()
                .addQueryParameter("id", "eq.$messageId")
                .addQueryParameter("user_id", "eq.$userId")
                .build()
            val body = JsonObject(mapOf<String, kotlinx.serialization.json.JsonElement>("vorschlag" to vorschlag))
                .toString()
                .toRequestBody(KiChatMediaType)
            val request = Request.Builder()
                .url(url)
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $accessToken")
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .patch(body)
                .build()
            val response = try {
                client.newCall(request).execute()
            } catch (e: IOException) {
                throw AuthException(AuthFailure.NO_NETWORK, e)
            }
            response.use {
                it.body.string()
                if (it.code == 401) throw AuthException(AuthFailure.SESSION_EXPIRED)
                if (!it.isSuccessful) throw AuthException(mapRestFailure(it.code))
            }
        }
    }

    private fun parseRows(text: String): List<KiChatMessage> {
        val element = try {
            KiChatJson.parseToJsonElement(text)
        } catch (e: Exception) {
            throw AuthException(AuthFailure.UNKNOWN, e)
        }
        val rows = element as? JsonArray ?: throw AuthException(AuthFailure.UNKNOWN)
        return rows.mapNotNull { row ->
            val obj = row as? JsonObject ?: return@mapNotNull null
            val id = (obj["id"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val rolle = (obj["rolle"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val textValue = (obj["text"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            val optionen = (obj["optionen"] as? JsonArray)
                ?.mapNotNull { item -> (item as? JsonPrimitive)?.contentOrNull?.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
            val vorschlag = obj["vorschlag"]?.takeIf { it !is JsonNull }
            val erstellt = (obj["erstellt"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            KiChatMessage(
                id = id,
                rolle = rolle,
                text = textValue,
                optionen = optionen,
                vorschlag = vorschlag,
                erstellt = erstellt,
            )
        }
    }

    private fun mapFunctionFailure(fehler: String?, code: Int): KiChatFailure = when {
        fehler == "kein-key" -> KiChatFailure.NO_KEY
        fehler == "leer" -> KiChatFailure.EMPTY
        fehler == "ki-nicht-erreichbar" -> KiChatFailure.UNAVAILABLE
        code == 404 || code == 405 || code >= 500 -> KiChatFailure.UNAVAILABLE
        else -> KiChatFailure.UNAVAILABLE
    }

    private fun mapRestFailure(code: Int): AuthFailure = when {
        code == 429 -> AuthFailure.TOO_MANY_REQUESTS
        code >= 500 -> AuthFailure.SERVER
        else -> AuthFailure.UNKNOWN
    }
}
