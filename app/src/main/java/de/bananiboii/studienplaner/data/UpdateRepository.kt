package de.bananiboii.studienplaner.data

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

sealed interface UpdateFetchResult {
    data class Found(val info: UpdateInfo) : UpdateFetchResult
    data class Failed(val error: UpdateError) : UpdateFetchResult
}

/** Lädt `version.json` und die APK aus dem öffentlichen Update-Repo und prüft die SHA-256-Summe. */
class UpdateRepository(
    private val client: OkHttpClient = defaultUpdateHttpClient(),
    private val versionUrl: String = UpdateLogic.VERSION_URL,
    private val apkUrl: String = UpdateLogic.APK_URL,
) {

    suspend fun fetchLatest(): UpdateFetchResult = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(versionUrl)
            .header("Cache-Control", "no-cache")
            .get()
            .build()
        try {
            client.newCall(request).execute().use { response ->
                if (response.code == 404) {
                    return@use UpdateFetchResult.Failed(UpdateError.NOT_FOUND)
                }
                if (!response.isSuccessful) {
                    return@use UpdateFetchResult.Failed(UpdateError.SERVER_ERROR)
                }
                val body = response.body.string()
                val info = UpdateLogic.parseVersionJson(body)
                    ?: return@use UpdateFetchResult.Failed(UpdateError.INVALID_DATA)
                UpdateFetchResult.Found(info)
            }
        } catch (_: IOException) {
            UpdateFetchResult.Failed(UpdateError.NO_NETWORK)
        } catch (_: Exception) {
            UpdateFetchResult.Failed(UpdateError.INVALID_DATA)
        }
    }

    /**
     * Lädt die APK in eine temporäre Datei, prüft die SHA-256-Summe und benennt erst danach
     * in `target` um. Bei Fehler oder falscher Prüfsumme bleibt keine installierbare Datei zurück.
     * Rückgabe `null` bedeutet erfolgreich geprüft.
     */
    suspend fun downloadAndVerify(
        info: UpdateInfo,
        target: File,
        onProgress: (Float?) -> Unit,
    ): UpdateError? = withContext(Dispatchers.IO) {
        val parent = target.parentFile
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            return@withContext UpdateError.DOWNLOAD_FAILED
        }
        val temp = File(target.path + ".part")
        if (temp.exists()) temp.delete()

        val request = Request.Builder()
            .url(apkUrl)
            .header("Cache-Control", "no-cache")
            .get()
            .build()
        val response = try {
            client.newCall(request).execute()
        } catch (_: IOException) {
            return@withContext UpdateError.NO_NETWORK
        }

        val transferError: UpdateError? = response.use { res ->
            if (res.code == 404) return@use UpdateError.NOT_FOUND
            if (!res.isSuccessful) return@use UpdateError.DOWNLOAD_FAILED
            val body = res.body
            val total = body.contentLength().takeIf { it > 0L } ?: info.size.takeIf { it > 0L }
            try {
                body.byteStream().use { input ->
                    FileOutputStream(temp).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var lastPercent = -1
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (total != null) {
                                val percent = ((downloaded * 100L) / total).coerceIn(0L, 100L).toInt()
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    onProgress(percent / 100f)
                                }
                            } else if (lastPercent < 0) {
                                lastPercent = 0
                                onProgress(null)
                            }
                        }
                        output.flush()
                    }
                }
                null
            } catch (_: IOException) {
                UpdateError.NO_NETWORK
            } catch (_: Exception) {
                UpdateError.DOWNLOAD_FAILED
            }
        }
        if (transferError != null) {
            temp.delete()
            return@withContext transferError
        }

        val actual = try {
            temp.inputStream().use { UpdateLogic.sha256Hex(it) }
        } catch (_: Exception) {
            temp.delete()
            return@withContext UpdateError.DOWNLOAD_FAILED
        }
        if (!UpdateLogic.checksumMatches(info.sha256, actual)) {
            temp.delete()
            target.delete()
            return@withContext UpdateError.CHECKSUM_MISMATCH
        }
        if (target.exists()) target.delete()
        if (!temp.renameTo(target)) {
            temp.delete()
            target.delete()
            return@withContext UpdateError.DOWNLOAD_FAILED
        }
        onProgress(1f)
        null
    }
}

private fun defaultUpdateHttpClient(): OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(10, TimeUnit.SECONDS)
    .readTimeout(20, TimeUnit.SECONDS)
    .writeTimeout(20, TimeUnit.SECONDS)
    .build()
