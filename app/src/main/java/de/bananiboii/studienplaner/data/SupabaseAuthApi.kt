package de.bananiboii.studienplaner.data

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

private const val DEFAULT_EXPIRES_IN_SECONDS = 3600L

private val JsonMediaType = "application/json; charset=utf-8".toMediaType()
private val EmptyRequestBody = ByteArray(0).toRequestBody(null)
private val SupabaseJson = Json { ignoreUnknownKeys = true }

internal fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(20, TimeUnit.SECONDS)
    .writeTimeout(20, TimeUnit.SECONDS)
    .callTimeout(30, TimeUnit.SECONDS)
    .build()

/**
 * Zugriff auf Supabase Auth und PostgREST mit dem öffentlichen Anon-Key.
 * Nutzt dieselben Endpunkte wie die Web-App (supabase-js).
 */
class SupabaseAuthApi(
    baseUrl: String,
    private val anonKey: String,
    private val client: OkHttpClient = defaultHttpClient(),
    private val clock: () -> Long = { System.currentTimeMillis() / 1000L },
) : AuthApi {

    private val baseUrl = baseUrl.trimEnd('/')
    private val json = SupabaseJson

    override suspend fun signInWithPassword(email: String, password: String): AuthSession =
        withContext(Dispatchers.IO) {
            val url = "$baseUrl/auth/v1/token".toHttpUrl().newBuilder()
                .addQueryParameter("grant_type", "password")
                .build()
            val request = Request.Builder()
                .url(url)
                .header("apikey", anonKey)
                .header("Content-Type", "application/json")
                .post(
                    json.encodeToString(PasswordGrantRequest(email = email, password = password))
                        .toRequestBody(JsonMediaType),
                )
                .build()
            val token = executeTokenRequest(request, isSignIn = true)
            token.toSession(fallbackEmail = email)
        }

    override suspend fun refreshSession(current: AuthSession): AuthSession =
        withContext(Dispatchers.IO) {
            val url = "$baseUrl/auth/v1/token".toHttpUrl().newBuilder()
                .addQueryParameter("grant_type", "refresh_token")
                .build()
            val request = Request.Builder()
                .url(url)
                .header("apikey", anonKey)
                .header("Content-Type", "application/json")
                .post(
                    json.encodeToString(RefreshTokenRequest(refreshToken = current.refreshToken))
                        .toRequestBody(JsonMediaType),
                )
                .build()
            val token = executeTokenRequest(request, isSignIn = false)
            token.toSession(fallbackEmail = current.email)
        }

    override suspend fun signOut(accessToken: String) {
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("$baseUrl/auth/v1/logout".toHttpUrl())
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $accessToken")
                .post(EmptyRequestBody)
                .build()
            try {
                client.newCall(request).execute().close()
            } catch (_: IOException) {
                // Offline: lokal ist bereits abgemeldet.
            }
        }
    }

    override suspend fun fetchUserDataUpdatedAt(accessToken: String, userId: String): UserDataLookup =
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
            val response = try {
                client.newCall(request).execute()
            } catch (e: IOException) {
                throw AuthException(AuthFailure.NO_NETWORK, e)
            }
            response.use {
                val body = it.body.string()
                if (it.code == 401) throw AuthException(AuthFailure.SESSION_EXPIRED)
                if (!it.isSuccessful) throw AuthException(mapRestFailure(it.code))
                val rows = try {
                    json.parseToJsonElement(body).jsonArray
                } catch (e: Exception) {
                    throw AuthException(AuthFailure.UNKNOWN, e)
                }
                if (rows.isEmpty()) return@use UserDataLookup.NotFound
                val first = try {
                    rows.first().jsonObject
                } catch (e: Exception) {
                    throw AuthException(AuthFailure.UNKNOWN, e)
                }
                val updatedAtElement = first["updated_at"]
                val updatedAt = if (updatedAtElement == null || updatedAtElement is JsonNull) {
                    null
                } else {
                    (updatedAtElement as? JsonPrimitive)?.contentOrNull
                }
                UserDataLookup.Found(updatedAt)
            }
        }

    private fun executeTokenRequest(request: Request, isSignIn: Boolean): TokenResponse {
        val response = try {
            client.newCall(request).execute()
        } catch (e: IOException) {
            throw AuthException(AuthFailure.NO_NETWORK, e)
        }
        return response.use {
            val body = it.body.string()
            if (!it.isSuccessful) throw mapTokenFailure(it.code, body, isSignIn)
            try {
                json.decodeFromString<TokenResponse>(body)
            } catch (e: Exception) {
                throw AuthException(AuthFailure.UNKNOWN, e)
            }
        }
    }

    private fun TokenResponse.toSession(fallbackEmail: String): AuthSession {
        val userId = user?.id?.takeIf { it.isNotBlank() }
        if (accessToken.isBlank() || refreshToken.isBlank() || userId == null) {
            throw AuthException(AuthFailure.UNKNOWN)
        }
        return AuthSession(
            accessToken = accessToken,
            refreshToken = refreshToken,
            expiresAtEpochSeconds = expiresAt ?: (clock() + (expiresIn ?: DEFAULT_EXPIRES_IN_SECONDS)),
            userId = userId,
            email = user?.email?.takeIf { it.isNotBlank() } ?: fallbackEmail,
        )
    }

    private fun mapTokenFailure(code: Int, body: String, isSignIn: Boolean): AuthException {
        val failure = when {
            isSignIn && parseErrorCode(body) == "email_not_confirmed" -> AuthFailure.EMAIL_NOT_CONFIRMED
            !isSignIn && code in 400..403 -> AuthFailure.SESSION_EXPIRED
            code == 429 -> AuthFailure.TOO_MANY_REQUESTS
            isSignIn && code in 400..499 -> AuthFailure.INVALID_CREDENTIALS
            code >= 500 -> AuthFailure.SERVER
            else -> AuthFailure.UNKNOWN
        }
        return AuthException(failure)
    }

    private fun mapRestFailure(code: Int): AuthFailure = when {
        code == 429 -> AuthFailure.TOO_MANY_REQUESTS
        code >= 500 -> AuthFailure.SERVER
        else -> AuthFailure.UNKNOWN
    }

    private fun parseErrorCode(body: String): String? = try {
        val obj = json.parseToJsonElement(body).jsonObject
        (obj["error_code"] as? JsonPrimitive)?.contentOrNull
    } catch (_: Exception) {
        null
    }
}

@Serializable
private data class PasswordGrantRequest(
    val email: String,
    val password: String,
)

@Serializable
private data class RefreshTokenRequest(
    @SerialName("refresh_token") val refreshToken: String,
)

@Serializable
private data class TokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("expires_in") val expiresIn: Long? = null,
    @SerialName("expires_at") val expiresAt: Long? = null,
    val user: TokenUser? = null,
)

@Serializable
private data class TokenUser(
    val id: String,
    val email: String? = null,
)
