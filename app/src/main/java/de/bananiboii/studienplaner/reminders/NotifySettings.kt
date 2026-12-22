package de.bananiboii.studienplaner.reminders

import de.bananiboii.studienplaner.data.UserData
import java.util.Locale
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

/** Einstellung eines Moduls für die Modul-Erinnerungen (`settings.notify.mods[name]`). */
data class ModuleNotifySetting(
    val on: Boolean? = null,
    val lead: Int? = null,
)

/** Eine Zeile in der Modul-Liste der Einstellungen. */
data class NotifyModuleOption(
    val name: String,
    val defaultOn: Boolean,
    val on: Boolean,
    val lead: Int?,
)

/**
 * Web-kompatible Benachrichtigungs-Einstellungen aus `settings.notify`:
 * globale Vorwarnzeit (`lead`), Modul-Erinnerungen (`mods`) und Fristen am Morgen (`fristen`).
 * Die übrigen Bereiche der Web-App (Ruhezeit, Mensa, Briefing, eigene Erinnerungen) bleiben
 * als rohe JSON-Felder erhalten.
 */
data class NotifySettings(
    val lead: Int = DEFAULT_LEAD,
    val mods: Map<String, ModuleNotifySetting> = emptyMap(),
    val fristenOn: Boolean = true,
    val fristenTimeMinutes: Int = DEFAULT_FRISTEN_TIME,
) {
    fun moduleEffectiveLead(moduleName: String): Int =
        mods[moduleName]?.lead?.coerceIn(0, MAX_LEAD) ?: lead

    companion object {
        const val DEFAULT_LEAD = 15
        const val DEFAULT_FRISTEN_TIME = 8 * 60
        const val MAX_LEAD = 180

        fun parse(raw: JsonObject?): NotifySettings {
            if (raw == null) return NotifySettings()
            val lead = (raw["lead"] as? JsonPrimitive)
                ?.let { it.intOrNull ?: it.doubleOrNull?.toInt() }
                ?.coerceIn(0, MAX_LEAD)
                ?: DEFAULT_LEAD
            val mods = LinkedHashMap<String, ModuleNotifySetting>()
            (raw["mods"] as? JsonObject)?.forEach { (name, value) ->
                val obj = value as? JsonObject ?: return@forEach
                val on = (obj["on"] as? JsonPrimitive)?.booleanOrNull
                val moduleLead = (obj["lead"] as? JsonPrimitive)
                    ?.let { it.intOrNull ?: it.doubleOrNull?.toInt() }
                    ?.coerceIn(0, MAX_LEAD)
                mods[name] = ModuleNotifySetting(on = on, lead = moduleLead)
            }
            val fristen = raw["fristen"] as? JsonObject
            val fristenOn = (fristen?.get("on") as? JsonPrimitive)?.booleanOrNull ?: true
            val fristenTime = parseClock((fristen?.get("time") as? JsonPrimitive)?.contentOrNull)
                ?: DEFAULT_FRISTEN_TIME
            return NotifySettings(
                lead = lead,
                mods = mods,
                fristenOn = fristenOn,
                fristenTimeMinutes = fristenTime,
            )
        }

        private fun parseClock(raw: String?): Int? {
            val match = Regex("""^(\d{1,2}):(\d{2})$""").matchEntire(raw?.trim().orEmpty()) ?: return null
            val hours = match.groupValues[1].toIntOrNull() ?: return null
            val minutes = match.groupValues[2].toIntOrNull() ?: return null
            if (hours !in 0..23 || minutes !in 0..59) return null
            return hours * 60 + minutes
        }

        /** Wie `modKindOf` der Web-App: Modul-Art aus `module.kind`, sonst aus Name/Beschreibung. */
        fun moduleKindOf(name: String, data: UserData): String {
            val kind = data.modules[name]?.kind?.trim()
            if (!kind.isNullOrEmpty()) return kind
            val desc = data.events.firstOrNull { it.name == name && !it.desc.isNullOrBlank() }?.desc.orEmpty()
            val haystack = "$name $desc".lowercase(Locale.GERMANY)
            return when {
                haystack.contains("tutorium") -> "tut"
                haystack.contains("übung") || haystack.contains("uebung") -> "ueb"
                else -> "vl"
            }
        }

        /** Vorlesungen sind standardmäßig an, Übungen und Tutorien aus (wie im Web). */
        fun moduleDefaultOn(name: String, data: UserData): Boolean = moduleKindOf(name, data) == "vl"

        fun moduleOn(name: String, data: UserData): Boolean {
            val notify = parse(data.settings.notify)
            return notify.mods[name]?.on ?: moduleDefaultOn(name, data)
        }

        /** Module für die Einstellungen: alle Modulnamen und Termin-Fächer, alphabetisch. */
        fun moduleOptions(data: UserData, notify: NotifySettings): List<NotifyModuleOption> {
            val names = (data.events.map { it.name } + data.modules.keys)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .sortedWith(compareBy<String> { it.lowercase(Locale.GERMANY) })
            return names.map { name ->
                val defaultOn = moduleDefaultOn(name, data)
                val setting = notify.mods[name]
                NotifyModuleOption(
                    name = name,
                    defaultOn = defaultOn,
                    on = setting?.on ?: defaultOn,
                    lead = setting?.lead?.coerceIn(0, MAX_LEAD),
                )
            }
        }
    }
}

/** Änderungen an `settings.notify`; alle übrigen Web-Felder bleiben erhalten. */
object NotifySettingsEdits {
    fun setGlobalLead(raw: JsonObject, minutes: Int): JsonObject {
        val out = LinkedHashMap<String, JsonElement>(raw)
        out["lead"] = JsonPrimitive(minutes.coerceIn(0, NotifySettings.MAX_LEAD))
        return JsonObject(out)
    }

    fun setModuleOn(raw: JsonObject, moduleName: String, on: Boolean): JsonObject =
        updateModule(raw, moduleName) { entry -> entry["on"] = JsonPrimitive(on) }

    fun setModuleLead(raw: JsonObject, moduleName: String, minutes: Int?): JsonObject =
        updateModule(raw, moduleName) { entry ->
            entry["lead"] = if (minutes == null) {
                JsonNull
            } else {
                JsonPrimitive(minutes.coerceIn(0, NotifySettings.MAX_LEAD))
            }
        }

    fun setFristenOn(raw: JsonObject, on: Boolean): JsonObject =
        updateFristen(raw) { fristen -> fristen["on"] = JsonPrimitive(on) }

    fun setFristenTime(raw: JsonObject, minutes: Int): JsonObject {
        val clamped = minutes.coerceIn(0, 23 * 60 + 59)
        val clock = String.format(Locale.US, "%02d:%02d", clamped / 60, clamped % 60)
        return updateFristen(raw) { fristen -> fristen["time"] = JsonPrimitive(clock) }
    }

    private inline fun updateModule(
        raw: JsonObject,
        moduleName: String,
        change: (LinkedHashMap<String, JsonElement>) -> Unit,
    ): JsonObject {
        val mods = LinkedHashMap<String, JsonElement>()
        (raw["mods"] as? JsonObject)?.forEach { (key, value) -> mods[key] = value }
        val entry = LinkedHashMap<String, JsonElement>()
        (mods[moduleName] as? JsonObject)?.forEach { (key, value) -> entry[key] = value }
        change(entry)
        mods[moduleName] = JsonObject(entry)
        val out = LinkedHashMap<String, JsonElement>(raw)
        out["mods"] = JsonObject(mods)
        return JsonObject(out)
    }

    private inline fun updateFristen(
        raw: JsonObject,
        change: (LinkedHashMap<String, JsonElement>) -> Unit,
    ): JsonObject {
        val fristen = LinkedHashMap<String, JsonElement>()
        (raw["fristen"] as? JsonObject)?.forEach { (key, value) -> fristen[key] = value }
        change(fristen)
        val out = LinkedHashMap<String, JsonElement>(raw)
        out["fristen"] = JsonObject(fristen)
        return JsonObject(out)
    }
}
