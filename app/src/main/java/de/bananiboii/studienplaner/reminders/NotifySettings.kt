package de.bananiboii.studienplaner.reminders

import de.bananiboii.studienplaner.data.UserData
import java.util.Locale
import kotlinx.serialization.json.JsonArray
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

/** Ruhezeit wie in der Web-App (`settings.notify.quiet`). */
data class QuietSettings(
    val on: Boolean = false,
    val fromMinutes: Int = DEFAULT_FROM,
    val toMinutes: Int = DEFAULT_TO,
) {
    fun normalized(): QuietSettings = copy(
        fromMinutes = fromMinutes.coerceIn(0, 23 * 60 + 59),
        toMinutes = toMinutes.coerceIn(0, 23 * 60 + 59),
    )

    companion object {
        const val DEFAULT_FROM = 22 * 60
        const val DEFAULT_TO = 7 * 60
    }
}

/** Tägliches Briefing wie in der Web-App (`settings.notify.briefing`). */
data class BriefingSettings(
    val on: Boolean = false,
    val timeMinutes: Int = DEFAULT_TIME,
) {
    fun normalized(): BriefingSettings = copy(timeMinutes = timeMinutes.coerceIn(0, 23 * 60 + 59))

    companion object {
        const val DEFAULT_TIME = 7 * 60
    }
}

/**
 * Feste Erinnerung aus `settings.notify.custom` wie in der Web-App:
 * einmalig (`date`) oder wöchentlich (`days`, 0 = Sonntag … 6 = Samstag), optional mit
 * Wochenparität (`kw` = "even"/"odd"). Einträge mit `briefing = true` gehören zum Tagesbriefing
 * der Web-App und werden auf dem Handy nicht doppelt geplant.
 */
data class CustomReminder(
    val id: String,
    val title: String = "",
    val body: String = "",
    val timeMinutes: Int = DEFAULT_TIME,
    val days: Set<Int> = emptySet(),
    val date: String? = null,
    val on: Boolean = true,
    val briefing: Boolean = false,
    val kw: String? = null,
) {
    companion object {
        const val DEFAULT_TIME = 7 * 60 + 30
    }
}

/**
 * Web-kompatible Benachrichtigungs-Einstellungen aus `settings.notify`:
 * globale Vorwarnzeit (`lead`), Modul-Erinnerungen (`mods`), Fristen am Morgen (`fristen`),
 * Ruhezeit (`quiet`), Tagesbriefing (`briefing`) und feste Erinnerungen (`custom`).
 * Die übrigen Bereiche der Web-App (Mensa, Vorschau, Gerätewerte) bleiben als rohe JSON-Felder erhalten.
 */
data class NotifySettings(
    val lead: Int = DEFAULT_LEAD,
    val mods: Map<String, ModuleNotifySetting> = emptyMap(),
    val fristenOn: Boolean = true,
    val fristenTimeMinutes: Int = DEFAULT_FRISTEN_TIME,
    val quiet: QuietSettings = QuietSettings(),
    val briefing: BriefingSettings = BriefingSettings(),
    val custom: List<CustomReminder> = emptyList(),
) {
    fun moduleEffectiveLead(moduleName: String): Int =
        mods[moduleName]?.lead?.coerceIn(0, MAX_LEAD) ?: lead

    companion object {
        const val DEFAULT_LEAD = 15
        const val DEFAULT_FRISTEN_TIME = 8 * 60
        const val MAX_LEAD = 180

        fun parse(raw: JsonObject?): NotifySettings {
            if (raw == null) return NotifySettings()
            val lead = intOf(raw["lead"])?.coerceIn(0, MAX_LEAD) ?: DEFAULT_LEAD
            val mods = LinkedHashMap<String, ModuleNotifySetting>()
            (raw["mods"] as? JsonObject)?.forEach { (name, value) ->
                val obj = value as? JsonObject ?: return@forEach
                val on = (obj["on"] as? JsonPrimitive)?.booleanOrNull
                val moduleLead = intOf(obj["lead"])?.coerceIn(0, MAX_LEAD)
                mods[name] = ModuleNotifySetting(on = on, lead = moduleLead)
            }
            val fristen = raw["fristen"] as? JsonObject
            val fristenOn = (fristen?.get("on") as? JsonPrimitive)?.booleanOrNull ?: true
            val fristenTime = parseClock((fristen?.get("time") as? JsonPrimitive)?.contentOrNull)
                ?: DEFAULT_FRISTEN_TIME

            val quietObj = raw["quiet"] as? JsonObject
            val quiet = QuietSettings(
                on = (quietObj?.get("on") as? JsonPrimitive)?.booleanOrNull ?: false,
                fromMinutes = parseClock((quietObj?.get("from") as? JsonPrimitive)?.contentOrNull)
                    ?: QuietSettings.DEFAULT_FROM,
                toMinutes = parseClock((quietObj?.get("to") as? JsonPrimitive)?.contentOrNull)
                    ?: QuietSettings.DEFAULT_TO,
            )

            val briefingObj = raw["briefing"] as? JsonObject
            val briefing = BriefingSettings(
                on = (briefingObj?.get("on") as? JsonPrimitive)?.booleanOrNull ?: false,
                timeMinutes = parseClock((briefingObj?.get("time") as? JsonPrimitive)?.contentOrNull)
                    ?: BriefingSettings.DEFAULT_TIME,
            )

            val custom = ArrayList<CustomReminder>()
            (raw["custom"] as? JsonArray)?.forEach { element ->
                val obj = element as? JsonObject ?: return@forEach
                val id = (obj["id"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                if (id.isEmpty()) return@forEach
                val days = LinkedHashSet<Int>()
                (obj["days"] as? JsonArray)?.forEach { day ->
                    val value = intOf(day)
                    if (value != null && value in 0..6) days.add(value)
                }
                val date = (obj["date"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
                custom.add(
                    CustomReminder(
                        id = id,
                        title = (obj["title"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                        body = (obj["body"] as? JsonPrimitive)?.contentOrNull.orEmpty(),
                        timeMinutes = parseClock((obj["time"] as? JsonPrimitive)?.contentOrNull)
                            ?: CustomReminder.DEFAULT_TIME,
                        days = days,
                        date = date,
                        on = (obj["on"] as? JsonPrimitive)?.booleanOrNull ?: true,
                        briefing = (obj["briefing"] as? JsonPrimitive)?.booleanOrNull ?: false,
                        kw = (obj["kw"] as? JsonPrimitive)?.contentOrNull,
                    ),
                )
            }

            return NotifySettings(
                lead = lead,
                mods = mods,
                fristenOn = fristenOn,
                fristenTimeMinutes = fristenTime,
                quiet = quiet,
                briefing = briefing,
                custom = custom,
            )
        }

        private fun intOf(element: JsonElement?): Int? =
            (element as? JsonPrimitive)?.let { it.intOrNull ?: it.doubleOrNull?.toInt() }

        fun parseClock(raw: String?): Int? {
            val match = Regex("""^(\d{1,2}):(\d{2})$""").matchEntire(raw?.trim().orEmpty()) ?: return null
            val hours = match.groupValues[1].toIntOrNull() ?: return null
            val minutes = match.groupValues[2].toIntOrNull() ?: return null
            if (hours !in 0..23 || minutes !in 0..59) return null
            return hours * 60 + minutes
        }

        fun formatClock(minutes: Int): String {
            val clamped = minutes.coerceIn(0, 23 * 60 + 59)
            return String.format(Locale.US, "%02d:%02d", clamped / 60, clamped % 60)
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

    fun setFristenTime(raw: JsonObject, minutes: Int): JsonObject =
        updateFristen(raw) { fristen ->
            fristen["time"] = JsonPrimitive(NotifySettings.formatClock(minutes))
        }

    fun setQuietOn(raw: JsonObject, on: Boolean): JsonObject =
        updateQuiet(raw) { quiet -> quiet["on"] = JsonPrimitive(on) }

    fun setQuietFrom(raw: JsonObject, minutes: Int): JsonObject =
        updateQuiet(raw) { quiet ->
            quiet["from"] = JsonPrimitive(NotifySettings.formatClock(minutes))
        }

    fun setQuietTo(raw: JsonObject, minutes: Int): JsonObject =
        updateQuiet(raw) { quiet ->
            quiet["to"] = JsonPrimitive(NotifySettings.formatClock(minutes))
        }

    fun setBriefingOn(raw: JsonObject, on: Boolean): JsonObject =
        updateBriefing(raw) { briefing -> briefing["on"] = JsonPrimitive(on) }

    fun setBriefingTime(raw: JsonObject, minutes: Int): JsonObject =
        updateBriefing(raw) { briefing ->
            briefing["time"] = JsonPrimitive(NotifySettings.formatClock(minutes))
        }

    /** Legt eine feste Erinnerung an oder ersetzt sie anhand der `id`; unbekannte Felder bleiben erhalten. */
    fun upsertCustom(raw: JsonObject, reminder: CustomReminder): JsonObject {
        val list = ArrayList<JsonElement>()
        var replaced = false
        (raw["custom"] as? JsonArray)?.forEach { element ->
            val obj = element as? JsonObject
            val id = (obj?.get("id") as? JsonPrimitive)?.contentOrNull
            if (obj != null && id == reminder.id) {
                list.add(customToJson(obj, reminder))
                replaced = true
            } else {
                list.add(element)
            }
        }
        if (!replaced) list.add(customToJson(null, reminder))
        val out = LinkedHashMap<String, JsonElement>(raw)
        out["custom"] = JsonArray(list)
        return JsonObject(out)
    }

    fun setCustomOn(raw: JsonObject, id: String, on: Boolean): JsonObject =
        updateCustom(raw, id) { entry -> entry["on"] = JsonPrimitive(on) }

    fun deleteCustom(raw: JsonObject, id: String): JsonObject {
        val list = (raw["custom"] as? JsonArray)?.filter { element ->
            val obj = element as? JsonObject
            val entryId = (obj?.get("id") as? JsonPrimitive)?.contentOrNull
            entryId != id
        } ?: return raw
        val out = LinkedHashMap<String, JsonElement>(raw)
        out["custom"] = JsonArray(list)
        return JsonObject(out)
    }

    private fun customToJson(existing: JsonObject?, reminder: CustomReminder): JsonObject {
        val entry = LinkedHashMap<String, JsonElement>()
        existing?.forEach { (key, value) -> entry[key] = value }
        entry["id"] = JsonPrimitive(reminder.id)
        entry["title"] = JsonPrimitive(reminder.title.trim())
        entry["body"] = JsonPrimitive(reminder.body.trim())
        entry["time"] = JsonPrimitive(NotifySettings.formatClock(reminder.timeMinutes))
        entry["on"] = JsonPrimitive(reminder.on)
        val date = reminder.date?.trim()?.takeIf { it.isNotEmpty() }
        if (date != null) {
            entry["date"] = JsonPrimitive(date)
            entry["days"] = JsonArray(emptyList())
        } else {
            entry.remove("date")
            entry["days"] = JsonArray(reminder.days.filter { it in 0..6 }.sorted().map { JsonPrimitive(it) })
        }
        if (reminder.kw != null) entry["kw"] = JsonPrimitive(reminder.kw)
        return JsonObject(entry)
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
    ): JsonObject = updateObject(raw, "fristen", change)

    private inline fun updateQuiet(
        raw: JsonObject,
        change: (LinkedHashMap<String, JsonElement>) -> Unit,
    ): JsonObject = updateObject(raw, "quiet", change)

    private inline fun updateBriefing(
        raw: JsonObject,
        change: (LinkedHashMap<String, JsonElement>) -> Unit,
    ): JsonObject = updateObject(raw, "briefing", change)

    private inline fun updateObject(
        raw: JsonObject,
        key: String,
        change: (LinkedHashMap<String, JsonElement>) -> Unit,
    ): JsonObject {
        val target = LinkedHashMap<String, JsonElement>()
        (raw[key] as? JsonObject)?.forEach { (k, value) -> target[k] = value }
        change(target)
        val out = LinkedHashMap<String, JsonElement>(raw)
        out[key] = JsonObject(target)
        return JsonObject(out)
    }

    private inline fun updateCustom(
        raw: JsonObject,
        id: String,
        change: (LinkedHashMap<String, JsonElement>) -> Unit,
    ): JsonObject {
        val list = (raw["custom"] as? JsonArray)?.map { element ->
            val obj = element as? JsonObject
            val entryId = (obj?.get("id") as? JsonPrimitive)?.contentOrNull
            if (obj != null && entryId == id) {
                val entry = LinkedHashMap<String, JsonElement>()
                obj.forEach { (key, value) -> entry[key] = value }
                change(entry)
                JsonObject(entry)
            } else {
                element
            }
        } ?: return raw
        val out = LinkedHashMap<String, JsonElement>(raw)
        out["custom"] = JsonArray(list)
        return JsonObject(out)
    }
}
