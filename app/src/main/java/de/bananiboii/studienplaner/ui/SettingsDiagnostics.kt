package de.bananiboii.studienplaner.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.data.UserDataJson
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

/** Zahlen, Speicher, Abgleich und Verbindung für die Diagnose-Karte wie in der Web-App. */
data class DiagnosticsSnapshot(
    val events: Int,
    val todos: Int,
    val modules: Int,
    val notes: Int,
    val topics: Int,
    val trash: Int,
    val appKb: Int,
    val localKb: Int,
    val stands: Int,
    val signedIn: Boolean,
    val lastSyncAtMillis: Long?,
    val conflicts: Int,
    val online: Boolean,
)

object DiagnosticsLogic {
    fun snapshot(
        doc: UserData?,
        signedIn: Boolean,
        lastSyncAtMillis: Long?,
        conflicts: Int,
        online: Boolean,
        localKb: Int,
        stands: Int,
    ): DiagnosticsSnapshot {
        val data = doc ?: UserData()
        return DiagnosticsSnapshot(
            events = data.events.size,
            todos = data.todos.size,
            modules = data.modules.size,
            notes = data.modules.values.sumOf { it.notes.size },
            topics = data.modules.values.sumOf { it.topics.size },
            trash = data.trash.size,
            appKb = appDataKb(data),
            localKb = localKb,
            stands = stands,
            signedIn = signedIn,
            lastSyncAtMillis = lastSyncAtMillis,
            conflicts = conflicts,
            online = online,
        )
    }

    fun appDataKb(doc: UserData): Int {
        val length = UserDataJson.toJson(doc).toString().length
        return maxOf(1, (length / 1024.0).roundToInt())
    }

    fun formatShortAt(millis: Long?): String {
        if (millis == null) return "noch nicht"
        return SimpleDateFormat("dd.MM., HH:mm", Locale.GERMANY).format(Date(millis))
    }

    fun formatDeviceTime(raw: String?): String {
        val millis = parseIsoMillis(raw) ?: return "–"
        return SimpleDateFormat("dd.MM.yyyy, HH:mm", Locale.GERMANY).format(Date(millis))
    }

    fun formatKeyDate(raw: String?): String {
        val millis = parseIsoMillis(raw) ?: return raw.orEmpty()
        return SimpleDateFormat("dd.MM.yyyy, HH:mm:ss", Locale.GERMANY).format(Date(millis))
    }

    /** ISO-Zeitstempel von Supabase (z. B. `2026-12-22T21:45:30.123456+00:00`) in Millisekunden. */
    fun parseIsoMillis(raw: String?): Long? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        val normalized = text.replace(Regex("(\\.\\d{3})\\d+"), "$1")
        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
        )
        for (pattern in formats) {
            try {
                val format = SimpleDateFormat(pattern, Locale.US)
                format.timeZone = TimeZone.getTimeZone("UTC")
                val parsed = format.parse(normalized) ?: continue
                return parsed.time
            } catch (_: Exception) {
                // Nächstes Format probieren.
            }
        }
        return null
    }
}

object DeviceNetwork {
    fun isOnline(context: Context): Boolean {
        val manager = context.applicationContext
            .getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}

object LocalStorageUsage {
    /** Größe der App-SharedPreferences unter `studienplaner*` in KB (wie `localKB("studienplaner")` im Web). */
    fun localKb(context: Context): Int {
        val dir = File(context.applicationContext.dataDir, "shared_prefs")
        val files = dir.listFiles()?.filter { it.name.startsWith("studienplaner") } ?: emptyList()
        val bytes = files.sumOf { it.length() }
        return (bytes / 1024.0).roundToInt()
    }
}
