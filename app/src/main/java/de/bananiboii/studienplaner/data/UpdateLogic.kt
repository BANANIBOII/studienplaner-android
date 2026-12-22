package de.bananiboii.studienplaner.data

import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val size: Long,
    val sha256: String,
)

enum class UpdateError {
    NO_NETWORK,
    NOT_FOUND,
    SERVER_ERROR,
    INVALID_DATA,
    DOWNLOAD_FAILED,
    CHECKSUM_MISMATCH,
    INSTALL_FAILED,
}

sealed interface UpdatePhase {
    data object Idle : UpdatePhase
    data object Checking : UpdatePhase
    data class UpToDate(val info: UpdateInfo) : UpdatePhase
    data class Available(val info: UpdateInfo) : UpdatePhase
    data class Downloading(val info: UpdateInfo, val progress: Float?) : UpdatePhase
    data class ReadyToInstall(val info: UpdateInfo) : UpdatePhase
    data class PermissionRequired(val info: UpdateInfo) : UpdatePhase
    data class Failed(val error: UpdateError, val info: UpdateInfo? = null) : UpdatePhase
}

data class UpdateUiState(
    val phase: UpdatePhase = UpdatePhase.Idle,
)

fun UpdatePhase.infoOrNull(): UpdateInfo? = when (this) {
    is UpdatePhase.Available -> info
    is UpdatePhase.Downloading -> info
    is UpdatePhase.ReadyToInstall -> info
    is UpdatePhase.PermissionRequired -> info
    is UpdatePhase.UpToDate -> info
    is UpdatePhase.Failed -> info
    UpdatePhase.Idle, UpdatePhase.Checking -> null
}

/** Reine Logik für Update-Prüfung, Vergleich, Prüfsumme und Tagesintervall. */
object UpdateLogic {

    const val VERSION_URL = "https://raw.githubusercontent.com/BANANIBOII/studienplaner-updates/main/version.json"
    const val APK_URL = "https://github.com/BANANIBOII/studienplaner-updates/raw/main/studienplaner.apk"

    const val CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L

    private val SHA256_REGEX = Regex("^[0-9a-fA-F]{64}$")
    private val json = Json { ignoreUnknownKeys = true }

    /** Liest `version.json`; bei fehlenden oder ungültigen Pflichtfeldern `null`. */
    fun parseVersionJson(text: String): UpdateInfo? {
        val root = try {
            json.parseToJsonElement(text) as? JsonObject
        } catch (_: Exception) {
            null
        } ?: return null

        val versionCode = (root["versionCode"] as? JsonPrimitive)?.intOrNull?.takeIf { it > 0 } ?: return null
        val sha256 = (root["sha256"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf {
            SHA256_REGEX.matches(it)
        } ?: return null
        val versionName = (root["versionName"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf {
            it.isNotEmpty()
        } ?: "Build $versionCode"
        val size = (root["size"] as? JsonPrimitive)?.longOrNull?.takeIf { it >= 0L } ?: 0L

        return UpdateInfo(
            versionCode = versionCode,
            versionName = versionName,
            size = size,
            sha256 = sha256.lowercase(Locale.ROOT),
        )
    }

    fun isUpdateAvailable(currentVersionCode: Int, info: UpdateInfo): Boolean =
        info.versionCode > currentVersionCode

    /** Automatische Prüfung: beim Start erlaubt, danach höchstens einmal in 24 Stunden. */
    fun isCheckDue(lastCheckMillis: Long?, nowMillis: Long): Boolean {
        if (lastCheckMillis == null || lastCheckMillis <= 0L) return true
        if (nowMillis < lastCheckMillis) return true
        return nowMillis - lastCheckMillis >= CHECK_INTERVAL_MS
    }

    fun checksumMatches(expectedSha256: String, actualSha256: String): Boolean {
        val expected = expectedSha256.trim()
        if (!SHA256_REGEX.matches(expected)) return false
        return expected.equals(actualSha256.trim(), ignoreCase = true)
    }

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).toHex()

    fun sha256Hex(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
        return digest.digest().toHex()
    }

    private fun ByteArray.toHex(): String = joinToString(separator = "") { byte ->
        "%02x".format(Locale.ROOT, byte.toInt() and 0xFF)
    }
}
