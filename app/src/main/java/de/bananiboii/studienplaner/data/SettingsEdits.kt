package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.JsonElement
import java.util.Locale

/** Stand und Optionen des Semesterwechsels wie `semesterStand`/`applySemesterWechsel` der Web-App. */
data class SemesterStand(
    val stichtag: String,
    val termine: Int,
    val erledigt: Int,
    val offen: Int,
    val module: List<String>,
    val papierkorb: Int,
)

data class SemesterSwitchOptions(
    val ab: String,
    val semester: String,
    val termine: Boolean = true,
    val erledigt: Boolean = true,
    val offen: Boolean = false,
    val archiv: Boolean = true,
    val papierkorb: Boolean = false,
)

data class SettingsKind(val id: String, val label: String)

/**
 * Reine Änderungen an Einstellungen mit denselben Speicherfeldern wie die Web-App:
 * `settings.semester`, `settings.breaks`, `settings.kinds`, `settings.kindGone`, `settings.icsSync`.
 */
object SettingsEdits {

    private val DEFAULT_KINDS = listOf(
        SettingsKind("vl", "Vorlesung"),
        SettingsKind("ueb", "Übung"),
        SettingsKind("tut", "Tutorium"),
        SettingsKind("sonst", "Sonstiges"),
    )

    fun kindList(settings: Settings): List<SettingsKind> {
        val own = settings.kinds.orEmpty().mapNotNull { k ->
            val id = k.id?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            SettingsKind(id, k.label?.trim()?.takeIf { it.isNotEmpty() } ?: id)
        }
        return own.ifEmpty { DEFAULT_KINDS }
    }

    fun kindLabel(kindId: String, settings: Settings): String =
        kindList(settings).firstOrNull { it.id == kindId }?.label
            ?: settings.kindGone?.get(kindId)?.takeIf { it.isNotBlank() }
            ?: DEFAULT_KINDS.firstOrNull { it.id == kindId }?.label
            ?: kindId

    /** Semester-Bezeichnung wie `settings.semester` (leer = Standard). */
    fun setSemester(data: UserData, value: String, nowMillis: Long): UserData {
        val text = value.trim().take(40)
        return data.copy(settings = data.settings.copy(semester = text), updatedAt = nowMillis)
    }

    // ---------- Vorlesungsfreie Zeit ----------

    fun breakOn(data: UserData, isoDate: String): BreakEntry? =
        data.settings.breaks.orEmpty().firstOrNull { b ->
            val from = b.from.orEmpty()
            val to = b.to?.takeIf { it.isNotEmpty() } ?: from
            from.isNotEmpty() && from <= isoDate && isoDate <= to
        }

    private fun validIsoDate(value: String): Boolean {
        if (!Regex("\\d{4}-\\d{2}-\\d{2}").matches(value)) return false
        return runCatching {
            val format = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val date = format.parse(value) ?: return@runCatching false
            format.format(date) == value
        }.getOrDefault(false)
    }

    /** Legt einen Zeitraum an; Ende leer = ein Tag, Ende vor Anfang wird abgelehnt. */
    fun addBreak(
        data: UserData,
        name: String,
        from: String,
        to: String,
        id: String,
        nowMillis: Long,
    ): Pair<UserData, String?> {
        val n = name.trim().take(80)
        val f = from.trim()
        val t = to.trim().ifEmpty { f }
        if (n.isEmpty()) return data to "Bitte eine Bezeichnung eingeben"
        if (!validIsoDate(f) || !validIsoDate(t)) return data to "Bitte gültige Daten eingeben"
        if (t < f) return data to "Das Ende darf nicht vor dem Anfang liegen"
        val entry = BreakEntry(id = id, name = n, from = f, to = t)
        val list = (data.settings.breaks.orEmpty() + entry).sortedBy { it.from.orEmpty() }
        return data.copy(settings = data.settings.copy(breaks = list), updatedAt = nowMillis) to null
    }

    fun removeBreak(data: UserData, id: String, nowMillis: Long): UserData {
        val list = data.settings.breaks.orEmpty()
        val rest = list.filter { it.id != id }
        if (rest.size == list.size) return data
        return data.copy(settings = data.settings.copy(breaks = rest), updatedAt = nowMillis)
    }

    // ---------- Modul-Arten ----------

    /** Benennt eine Art um; leerer Name wird ignoriert (wie `kindlabel` im Web). */
    fun renameKind(data: UserData, id: String, label: String, nowMillis: Long): UserData {
        val text = label.trim().take(40)
        if (text.isEmpty()) return data
        val list = kindList(data.settings).map { if (it.id == id) it.copy(label = text) else it }
        return withKinds(data, list, data.settings.kindGone, nowMillis)
    }

    /** Löscht eine Art; mindestens eine muss bleiben, der Name bleibt in `kindGone` erhalten. */
    fun deleteKind(data: UserData, id: String, nowMillis: Long): Pair<UserData, String?> {
        val list = kindList(data.settings)
        val gone = list.firstOrNull { it.id == id } ?: return data to null
        val rest = list.filter { it.id != id }
        if (rest.isEmpty()) return data to "Mindestens eine Art muss bleiben"
        val kindGone = LinkedHashMap<String, String>()
        kindGone.putAll(data.settings.kindGone.orEmpty())
        kindGone[id] = gone.label
        return withKinds(data, rest, kindGone, nowMillis) to null
    }

    /** Fügt eine Art hinzu; gleicher Name (ohne Groß/Klein) wird abgelehnt. */
    fun addKind(data: UserData, label: String, id: String, nowMillis: Long): Pair<UserData, String?> {
        val text = label.trim().take(40)
        if (text.isEmpty()) return data to null
        val list = kindList(data.settings)
        if (list.any { it.label.lowercase(Locale.ROOT) == text.lowercase(Locale.ROOT) }) {
            return data to "Diese Art gibt es schon"
        }
        return withKinds(data, list + SettingsKind(id, text), data.settings.kindGone, nowMillis) to null
    }

    private fun withKinds(
        data: UserData,
        list: List<SettingsKind>,
        kindGone: Map<String, String>?,
        nowMillis: Long,
    ): UserData {
        val kinds = list.map { k ->
            val old = data.settings.kinds.orEmpty().firstOrNull { it.id == k.id }
            (old ?: Kind()).copy(id = k.id, label = k.label)
        }
        return data.copy(
            settings = data.settings.copy(kinds = kinds, kindGone = kindGone?.takeIf { it.isNotEmpty() }),
            updatedAt = nowMillis,
        )
    }

    // ---------- Semesterwechsel ----------

    fun nextSemesterLabel(cur: String?): String {
        val t = cur.orEmpty().trim()
        val wise = Regex("^WiSe\\s+(\\d{4})\\s*/\\s*(\\d{2,4})$", RegexOption.IGNORE_CASE).find(t)
        if (wise != null) return "SoSe ${wise.groupValues[1].toInt() + 1}"
        val sose = Regex("^SoSe\\s+(\\d{4})$", RegexOption.IGNORE_CASE).find(t)
        if (sose != null) {
            val j = sose.groupValues[1].toInt()
            return "WiSe $j/${(j + 1).toString().takeLast(2)}"
        }
        return ""
    }

    fun semesterStand(data: UserData, stichtag: String?): SemesterStand {
        val st = stichtag?.takeIf { it.isNotBlank() } ?: isoDateNowFallback()
        fun vor(d: String?): Boolean = !d.isNullOrEmpty() && d < st
        val termine = data.events.count { vor(it.date) }
        val erledigt = data.todos.count { vor(it.date) && it.done }
        val offen = data.todos.count { vor(it.date) && !it.done }
        val module = data.modules.keys.filter { name ->
            val m = data.modules[name]
            if (m == null || m.archived == true) return@filter false
            val spaeter = data.events.any { it.name == name && !vor(it.date) }
            val todoSpaeter = data.todos.any { it.module == name && !vor(it.date) }
            !spaeter && !todoSpaeter
        }
        return SemesterStand(st, termine, erledigt, offen, module, data.trash.size)
    }

    /** Führt den Wechsel aus wie `applySemesterWechsel`; Zählungen kommen aus dem Stand davor. */
    fun applySemesterSwitch(data: UserData, options: SemesterSwitchOptions, nowMillis: Long): Pair<UserData, SemesterStand> {
        val st = options.ab.ifBlank { isoDateNowFallback() }
        val stand = semesterStand(data, st)
        fun vor(d: String?): Boolean = !d.isNullOrEmpty() && d < st
        var events = data.events
        var todos = data.todos
        var modules = data.modules
        var trash = data.trash
        if (options.termine) events = events.filter { !vor(it.date) }
        if (options.erledigt) todos = todos.filter { !(vor(it.date) && it.done) }
        if (options.offen) todos = todos.filter { !(vor(it.date) && !it.done) }
        if (options.archiv) {
            modules = modules.mapValues { (name, m) ->
                if (name in stand.module) m.copy(archived = true) else m
            }
        }
        if (options.papierkorb) trash = emptyList()
        val newSemester = options.semester.trim().take(40).takeIf { it.isNotEmpty() } ?: data.settings.semester
        val next = data.copy(
            events = events,
            todos = todos,
            modules = modules,
            trash = trash,
            settings = data.settings.copy(semester = newSemester),
            updatedAt = nowMillis,
        )
        return next to stand
    }

    private fun isoDateNowFallback(): String =
        java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date())
}
