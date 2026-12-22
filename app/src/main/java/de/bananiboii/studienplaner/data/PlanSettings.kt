package de.bananiboii.studienplaner.data

import kotlin.math.roundToInt
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

/** Eine eigene Leiste/Pause im Stundenplan (`settings.planMarks` wie in der Web-App). */
data class PlanMark(
    val id: String,
    val time: String = "",
    val end: String = "",
    val label: String = "",
    val extras: JsonObject = JsonObject(emptyMap()),
)

/**
 * Stundenplan-Optionen wie in der Web-App. Die Geräte-Optionen stehen im Gerätestand
 * (`geraetStand`: `weekend`, `autoRange`, `dayStart`, `dayEnd`, `planStep`, `planLines`,
 * `planBounds`, `planLook.grid/now`), die Leisten & Pausen in `settings.planMarks`.
 */
data class PlanOptions(
    val weekend: Boolean = false,
    val autoRange: Boolean = false,
    val dayStart: Double = DEFAULT_DAY_START,
    val dayEnd: Double = DEFAULT_DAY_END,
    val planStep: Int = DEFAULT_STEP,
    val planLines: Boolean = false,
    val planBounds: Boolean = true,
    val gridColor: String = "",
    val nowColor: String = "",
    val marks: List<PlanMark> = emptyList(),
    val todoColor: Long = DEFAULT_TODO,
    val abgabeColor: Long = DEFAULT_ABGABE,
    val klausurColor: Long = DEFAULT_KLAUSUR,
    val doneColor: Long = DEFAULT_DONE,
) {
    val gridColorArgb: Long? get() = PlanSettings.parseHexArgb(gridColor)
    val nowColorArgb: Long? get() = PlanSettings.parseHexArgb(nowColor)
    val dayStartMin: Int get() = (dayStart * 60.0).roundToInt()
    val dayEndMin: Int get() = (dayEnd * 60.0).roundToInt()

    /** Kategorie-Farbe wie `catColor(type)` der Web-App; Unbekanntes fällt auf To-Do zurück. */
    fun categoryColor(type: String): Long = when (type) {
        "abgabe" -> abgabeColor
        "klausur" -> klausurColor
        "done" -> doneColor
        else -> todoColor
    }

    companion object {
        val PLAN_STEPS = listOf(5, 10, 15, 20, 30, 45, 60, 90, 120)
        const val DEFAULT_DAY_START = 7.0
        const val DEFAULT_DAY_END = 20.0
        const val DEFAULT_STEP = 30
        const val DEFAULT_TODO = 0xFF60A5FAL
        const val DEFAULT_ABGABE = 0xFFF59E0BL
        const val DEFAULT_KLAUSUR = 0xFFF43F5EL
        const val DEFAULT_DONE = 0xFF22C55EL
    }
}

/** Liest und schreibt die Stundenplan-Optionen an denselben Stellen wie die Web-App. */
object PlanSettings {
    const val CATEGORY_TODO = "todo"
    const val CATEGORY_ABGABE = "abgabe"
    const val CATEGORY_KLAUSUR = "klausur"
    const val CATEGORY_DONE = "done"
    const val DEFAULT_TODO_HEX = "#60a5fa"
    const val DEFAULT_ABGABE_HEX = "#f59e0b"
    const val DEFAULT_KLAUSUR_HEX = "#f43f5e"
    const val DEFAULT_DONE_HEX = "#22c55e"

    fun defaultCategoryHex(key: String): String = when (key) {
        CATEGORY_ABGABE -> DEFAULT_ABGABE_HEX
        CATEGORY_KLAUSUR -> DEFAULT_KLAUSUR_HEX
        CATEGORY_DONE -> DEFAULT_DONE_HEX
        else -> DEFAULT_TODO_HEX
    }

    /** Kategorie-Farbe aus `settings.plan` wie `catColor`/`seiteDarstDaten` der Web-App. */
    fun categoryColorHex(data: UserData, key: String): String {
        val plan = data.settings.plan
        val raw = when (key) {
            CATEGORY_ABGABE -> plan?.abgabe
            CATEGORY_KLAUSUR -> plan?.klausur
            CATEGORY_DONE -> plan?.done
            else -> plan?.todo
        }
        return raw?.takeIf { it.isNotBlank() } ?: defaultCategoryHex(key)
    }

    /** Schreibt eine Kategorie-Farbe in `settings.plan[key]`; sie gilt auf allen Geräten gleich. */
    fun withCategoryColor(data: UserData, key: String, hex: String): UserData {
        if (key !in listOf(CATEGORY_TODO, CATEGORY_ABGABE, CATEGORY_KLAUSUR, CATEGORY_DONE)) return data
        val clean = hex.trim().lowercase()
        if (parseHexArgb(clean) == null) return data
        val cur = data.settings.plan ?: PlanColors()
        val updated = cur.copy(
            todo = if (key == CATEGORY_TODO) clean else (cur.todo ?: DEFAULT_TODO_HEX),
            abgabe = if (key == CATEGORY_ABGABE) clean else (cur.abgabe ?: DEFAULT_ABGABE_HEX),
            klausur = if (key == CATEGORY_KLAUSUR) clean else (cur.klausur ?: DEFAULT_KLAUSUR_HEX),
            done = if (key == CATEGORY_DONE) clean else (cur.done ?: DEFAULT_DONE_HEX),
        )
        return data.copy(settings = data.settings.copy(plan = updated))
    }

    /** Leisten & Pausen aus `settings.planMarks` (Array `{id, time, end, label}`). */
    fun marks(data: UserData): List<PlanMark> {
        val arr = data.settings.planMarks as? JsonArray ?: return emptyList()
        return arr.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            PlanMark(
                id = (obj["id"] as? JsonPrimitive)?.contentOrNull ?: "",
                time = (obj["time"] as? JsonPrimitive)?.contentOrNull ?: "",
                end = (obj["end"] as? JsonPrimitive)?.contentOrNull ?: "",
                label = (obj["label"] as? JsonPrimitive)?.contentOrNull ?: "",
                extras = JsonObject(obj.filterKeys { it != "id" && it != "time" && it != "end" && it != "label" }),
            )
        }
    }

    /** Schreibt `settings.planMarks`; alle übrigen Einstellungen bleiben erhalten. */
    fun withMarks(data: UserData, marks: List<PlanMark>): UserData {
        val array = JsonArray(
            marks.map { mark ->
                val obj = LinkedHashMap<String, JsonElement>()
                obj.putAll(mark.extras)
                obj["id"] = JsonPrimitive(mark.id)
                obj["time"] = JsonPrimitive(mark.time)
                obj["end"] = JsonPrimitive(mark.end)
                obj["label"] = JsonPrimitive(mark.label)
                JsonObject(obj)
            },
        )
        return data.copy(settings = data.settings.copy(planMarks = array))
    }

    /** Werte aus `geraetStand`, `geraetStand.planLook` und `settings` wie in der Web-App. */
    fun read(data: UserData): PlanOptions {
        val stand = DeviceStand.stand(data)
        val look = stand[DeviceStand.FIELD_PLAN_LOOK] as? JsonObject
        val plan = data.settings.plan
        val stepRaw = stand.intField(DeviceStand.FIELD_PLAN_STEP) ?: PlanOptions.DEFAULT_STEP
        val step = if (stepRaw in PlanOptions.PLAN_STEPS) stepRaw else PlanOptions.DEFAULT_STEP
        val dayStart = stand.doubleField(DeviceStand.FIELD_DAY_START) ?: PlanOptions.DEFAULT_DAY_START
        val dayEnd = stand.doubleField(DeviceStand.FIELD_DAY_END) ?: PlanOptions.DEFAULT_DAY_END
        return PlanOptions(
            weekend = stand.boolField(DeviceStand.FIELD_WEEKEND) ?: false,
            autoRange = stand.boolField(DeviceStand.FIELD_AUTO_RANGE) ?: false,
            dayStart = dayStart,
            dayEnd = dayEnd,
            planStep = step,
            planLines = stand.boolField(DeviceStand.FIELD_PLAN_LINES) ?: false,
            planBounds = stand.boolField(DeviceStand.FIELD_PLAN_BOUNDS) ?: true,
            gridColor = (look?.get("grid") as? JsonPrimitive)?.contentOrNull ?: "",
            nowColor = (look?.get("now") as? JsonPrimitive)?.contentOrNull ?: "",
            marks = marks(data),
            todoColor = parseHexArgb(plan?.todo) ?: PlanOptions.DEFAULT_TODO,
            abgabeColor = parseHexArgb(plan?.abgabe) ?: PlanOptions.DEFAULT_ABGABE,
            klausurColor = parseHexArgb(plan?.klausur) ?: PlanOptions.DEFAULT_KLAUSUR,
            doneColor = parseHexArgb(plan?.done) ?: PlanOptions.DEFAULT_DONE,
        )
    }

    /**
     * Ändert `geraetStand.planLook` (`grid` oder `now`) wie die Web-App; `null` lässt den
     * jeweiligen Wert unverändert. Andere Felder des Gerätestands bleiben erhalten.
     */
    fun withLook(data: UserData, grid: String? = null, now: String? = null): UserData {
        val stand = DeviceStand.stand(data)
        val oldLook = stand[DeviceStand.FIELD_PLAN_LOOK] as? JsonObject
        val merged = LinkedHashMap<String, JsonElement>()
        oldLook?.forEach { (key, value) -> merged[key] = value }
        if (grid != null) merged["grid"] = JsonPrimitive(grid) else if (!merged.containsKey("grid")) merged["grid"] = JsonPrimitive("")
        if (now != null) merged["now"] = JsonPrimitive(now) else if (!merged.containsKey("now")) merged["now"] = JsonPrimitive("")
        return DeviceStand.withField(data, DeviceStand.FIELD_PLAN_LOOK, JsonObject(merged))
    }

    /** „Standard“ im Stundenplan-Menü wie `planreset`: nur Hintergrund und Jetzt-Linie leeren. */
    fun resetLook(data: UserData): UserData = withLook(data, grid = "", now = "")

    /** Parst `#RGB`/`#RRGGBB`/`#AARRGGBB`; ungültige oder leere Werte ergeben `null`. */
    fun parseHexArgb(hex: String?): Long? {
        val raw = hex?.trim()?.removePrefix("#") ?: return null
        if (raw.length != 3 && raw.length != 6 && raw.length != 8) return null
        if (!raw.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) return null
        val expanded = if (raw.length == 3) raw.map { "$it$it" }.joinToString("") else raw
        val value = expanded.toLongOrNull(16) ?: return null
        return if (raw.length == 8) value else 0xFF000000L or value
    }
}

private fun JsonObject.boolField(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull

private fun JsonObject.intField(key: String): Int? =
    (this[key] as? JsonPrimitive)?.let { it.intOrNull ?: it.doubleOrNull?.toInt() }

private fun JsonObject.doubleField(key: String): Double? =
    (this[key] as? JsonPrimitive)?.doubleOrNull?.takeIf { it.isFinite() }
