package de.bananiboii.studienplaner.data

import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

private val UserDataMediaType = "application/json; charset=utf-8".toMediaType()
private val UserDataApiJson = Json { ignoreUnknownKeys = true }

/**
 * PostgREST-Zugriff auf `user_data` (Tabelle user_id, data, updated_at) mit dem Anon-Key.
 * Schreiben prüft `updated_at` als erwarteten Stand (optimistische Sperre) statt blind zu überschreiben.
 */
class SupabaseUserDataApi(
    baseUrl: String,
    private val anonKey: String,
    private val client: OkHttpClient = defaultHttpClient(),
) : UserDataApi {
    private val baseUrl = baseUrl.trimEnd('/')

    override suspend fun fetchUserDataStamp(accessToken: String, userId: String): RemoteStamp =
        withContext(Dispatchers.IO) {
            val url = "$baseUrl/rest/v1/user_data".toHttpUrl().newBuilder()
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
            val rows = executeRows(request)
            if (rows.isEmpty()) {
                RemoteStamp.NotFound
            } else {
                RemoteStamp.Found(updatedAtOf(rows.first()))
            }
        }

    override suspend fun fetchUserDataDocument(accessToken: String, userId: String): RemoteDocument =
        withContext(Dispatchers.IO) {
            val url = "$baseUrl/rest/v1/user_data".toHttpUrl().newBuilder()
                .addQueryParameter("select", "updated_at,data")
                .addQueryParameter("user_id", "eq.$userId")
                .build()
            val request = Request.Builder()
                .url(url)
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()
            val rows = executeRows(request)
            if (rows.isEmpty()) {
                RemoteDocument.NotFound
            } else {
                val row = rows.first()
                RemoteDocument.Found(
                    updatedAt = updatedAtOf(row),
                    data = row["data"] as? JsonObject,
                )
            }
        }

    override suspend fun insertUserData(
        accessToken: String,
        userId: String,
        data: JsonObject,
        newUpdatedAt: String,
    ): RemoteWrite = withContext(Dispatchers.IO) {
        val body = LinkedHashMap<String, JsonElement>()
        body["user_id"] = JsonPrimitive(userId)
        body["data"] = data
        body["updated_at"] = JsonPrimitive(newUpdatedAt)
        val request = Request.Builder()
            .url("$baseUrl/rest/v1/user_data".toHttpUrl())
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $accessToken")
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .header("Prefer", "return=representation")
            .post(JsonObject(body).toString().toRequestBody(UserDataMediaType))
            .build()
        executeWrite(request, newUpdatedAt, conflictOnEmpty = false)
    }

    override suspend fun updateUserData(
        accessToken: String,
        userId: String,
        expectedUpdatedAt: String?,
        data: JsonObject,
        newUpdatedAt: String,
    ): RemoteWrite = withContext(Dispatchers.IO) {
        val urlBuilder = "$baseUrl/rest/v1/user_data".toHttpUrl().newBuilder()
            .addQueryParameter("user_id", "eq.$userId")
        if (expectedUpdatedAt != null) {
            urlBuilder.addQueryParameter("updated_at", "eq.$expectedUpdatedAt")
        } else {
            urlBuilder.addQueryParameter("updated_at", "is.null")
        }
        val body = LinkedHashMap<String, JsonElement>()
        body["data"] = data
        body["updated_at"] = JsonPrimitive(newUpdatedAt)
        val request = Request.Builder()
            .url(urlBuilder.build())
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $accessToken")
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .header("Prefer", "return=representation")
            .patch(JsonObject(body).toString().toRequestBody(UserDataMediaType))
            .build()
        executeWrite(request, newUpdatedAt, conflictOnEmpty = true)
    }

    private fun executeRows(request: Request): List<JsonObject> {
        val response = try {
            client.newCall(request).execute()
        } catch (e: IOException) {
            throw AuthException(AuthFailure.NO_NETWORK, e)
        }
        return response.use {
            val text = it.body.string()
            if (it.code == 401) throw AuthException(AuthFailure.SESSION_EXPIRED)
            if (!it.isSuccessful) throw AuthException(mapRestFailure(it.code))
            parseRows(text)
        }
    }

    private fun executeWrite(request: Request, newUpdatedAt: String, conflictOnEmpty: Boolean): RemoteWrite {
        val response = try {
            client.newCall(request).execute()
        } catch (e: IOException) {
            throw AuthException(AuthFailure.NO_NETWORK, e)
        }
        return response.use {
            val text = it.body.string()
            if (it.code == 401) throw AuthException(AuthFailure.SESSION_EXPIRED)
            if (it.code == 409 && !conflictOnEmpty) return@use RemoteWrite.Conflict
            if (!it.isSuccessful) throw AuthException(mapRestFailure(it.code))
            val rows = parseRows(text)
            if (rows.isEmpty() && conflictOnEmpty) {
                RemoteWrite.Conflict
            } else {
                RemoteWrite.Written(rows.firstOrNull()?.let { row -> updatedAtOf(row) } ?: newUpdatedAt)
            }
        }
    }

    private fun parseRows(text: String): List<JsonObject> = try {
        val element = UserDataApiJson.parseToJsonElement(text)
        (element as? JsonArray)?.mapNotNull { it as? JsonObject } ?: emptyList()
    } catch (e: Exception) {
        throw AuthException(AuthFailure.UNKNOWN, e)
    }

    private fun updatedAtOf(row: JsonObject): String? =
        (row["updated_at"] as? JsonPrimitive)?.contentOrNull

    private fun mapRestFailure(code: Int): AuthFailure = when {
        code == 429 -> AuthFailure.TOO_MANY_REQUESTS
        code >= 500 -> AuthFailure.SERVER
        else -> AuthFailure.UNKNOWN
    }
}
