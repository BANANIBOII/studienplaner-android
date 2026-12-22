package de.bananiboii.studienplaner.data

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

// Wie in der Web-App: großzügig warten, falls die Funktion den Speiseplan frisch holt.
private val MensaHttpClient: OkHttpClient = defaultHttpClient().newBuilder()
    .readTimeout(30, TimeUnit.SECONDS)
    .callTimeout(35, TimeUnit.SECONDS)
    .build()

/**
 * Ruft die vorhandene Supabase-Funktion `mensa` mit dem öffentlichen Anon-Key auf.
 * Kein Konto, keine Sitzung, keine geheimen Schlüssel, keine Schreibzugriffe.
 */
class SupabaseMensaApi(
    baseUrl: String,
    private val anonKey: String,
    private val client: OkHttpClient = MensaHttpClient,
) : MensaApi {
    private val baseUrl = baseUrl.trimEnd('/')

    override suspend fun fetchDay(dateIso: String): MensaDay = withContext(Dispatchers.IO) {
        val url = "$baseUrl/functions/v1/mensa".toHttpUrl().newBuilder()
            .addQueryParameter("tag", dateIso)
            .build()
        val request = Request.Builder()
            .url(url)
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $anonKey")
            .header("Accept", "application/json")
            .get()
            .build()
        val response = try {
            client.newCall(request).execute()
        } catch (e: IOException) {
            throw MensaException(MensaFailure.NO_NETWORK, e)
        }
        response.use { res ->
            val raw = res.body.string()
            if (!res.isSuccessful) throw MensaException(MensaFailure.UNAVAILABLE)
            val element = try {
                MensaJson.parse(raw)
            } catch (e: Exception) {
                throw MensaException(MensaFailure.INVALID_RESPONSE, e)
            }
            val obj = element as? JsonObject ?: throw MensaException(MensaFailure.INVALID_RESPONSE)
            val fehler = (obj["fehler"] as? JsonPrimitive)?.contentOrNull?.trim()
            if (!fehler.isNullOrEmpty()) throw MensaException(MensaFailure.UNAVAILABLE)
            MensaJson.parseDay(obj, dateIso) ?: throw MensaException(MensaFailure.INVALID_RESPONSE)
        }
    }
}
