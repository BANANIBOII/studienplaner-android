package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/** Kalender-Optionen aus `geraetStand.cal` wie `calSet()` der Web-App. */
data class CalendarPrefs(
    val style: String = CalendarSettings.DEFAULT_STYLE,
    val width: Int = CalendarSettings.DEFAULT_WIDTH,
    val height: Int = CalendarSettings.DEFAULT_HEIGHT,
    val fold: Boolean = CalendarSettings.DEFAULT_FOLD,
)

/**
 * Kalender-Optionen wie in der Web-App. Sie stehen im Gerätestand unter `geraetStand.cal`
 * (`style`, `w`, `h`, `fold`); `fold` klappt den Kalender auf eine Woche ein.
 */
object CalendarSettings {
    const val DEFAULT_STYLE = "bar"
    const val DEFAULT_WIDTH = 100
    const val DEFAULT_HEIGHT = 100
    const val DEFAULT_FOLD = false

    const val STYLE_PILL = "pill"
    const val STYLE_BAR = "bar"
    const val STYLE_RING = "ring"
    val STYLES = listOf(STYLE_PILL, STYLE_BAR, STYLE_RING)

    const val WIDTH_MIN = 60
    const val WIDTH_MAX = 120
    const val HEIGHT_MIN = 60
    const val HEIGHT_MAX = 200
    const val STEP = 5

    /** `calSet()` im Web: Standardwerte, überschrieben von gespeicherten Werten. */
    fun read(data: UserData): CalendarPrefs {
        val cal = DeviceStand.stand(data)[DeviceStand.FIELD_CAL] as? JsonObject ?: return CalendarPrefs()
        return CalendarPrefs(
            style = (cal["style"] as? JsonPrimitive)?.contentOrNull ?: DEFAULT_STYLE,
            width = (cal["w"] as? JsonPrimitive)?.intOrNull ?: DEFAULT_WIDTH,
            height = (cal["h"] as? JsonPrimitive)?.intOrNull ?: DEFAULT_HEIGHT,
            fold = (cal["fold"] as? JsonPrimitive)?.booleanOrNull ?: DEFAULT_FOLD,
        )
    }

    /** `geraetStand.cal.fold` wie `calSet().fold` der Web-App; ohne Wert aufgeklappt. */
    fun readFold(data: UserData): Boolean = read(data).fold

    /** Schreibt `geraetStand.cal.style` wie `calstyle` der Web-App. */
    fun withStyle(data: UserData, style: String): UserData =
        write(data) { cal -> cal["style"] = JsonPrimitive(style) }

    /** Schreibt `geraetStand.cal.w` wie der Breiten-Regler der Web-App (`60`–`120`, Schritt `5`). */
    fun withWidth(data: UserData, width: Int): UserData =
        write(data) { cal -> cal["w"] = JsonPrimitive(width.coerceIn(WIDTH_MIN, WIDTH_MAX)) }

    /** Schreibt `geraetStand.cal.h` wie der Höhen-Regler der Web-App (`60`–`200`, Schritt `5`). */
    fun withHeight(data: UserData, height: Int): UserData =
        write(data) { cal -> cal["h"] = JsonPrimitive(height.coerceIn(HEIGHT_MIN, HEIGHT_MAX)) }

    /**
     * Schreibt `geraetStand.cal.fold` wie `calfold` der Web-App (`state.settings.cal.fold`).
     * Die übrigen Kalender-Felder (`style`, `w`, `h` und unbekannte Werte) bleiben erhalten.
     */
    fun withFold(data: UserData, fold: Boolean): UserData =
        write(data) { cal -> cal["fold"] = JsonPrimitive(fold) }

    /**
     * „Standard“ wie `calreset` der Web-App: `style = "bar"`, `w = 100`, `h = 100`, `fold = false`.
     * Unbekannte Felder in `geraetStand.cal` bleiben erhalten.
     */
    fun reset(data: UserData): UserData = write(data) { cal ->
        cal["style"] = JsonPrimitive(DEFAULT_STYLE)
        cal["w"] = JsonPrimitive(DEFAULT_WIDTH)
        cal["h"] = JsonPrimitive(DEFAULT_HEIGHT)
        cal["fold"] = JsonPrimitive(DEFAULT_FOLD)
    }

    private fun write(data: UserData, change: (MutableMap<String, JsonElement>) -> Unit): UserData {
        val oldCal = DeviceStand.stand(data)[DeviceStand.FIELD_CAL] as? JsonObject
        val merged = LinkedHashMap<String, JsonElement>()
        merged["style"] = oldCal?.get("style") ?: JsonPrimitive(DEFAULT_STYLE)
        merged["w"] = oldCal?.get("w") ?: JsonPrimitive(DEFAULT_WIDTH)
        merged["h"] = oldCal?.get("h") ?: JsonPrimitive(DEFAULT_HEIGHT)
        merged["fold"] = oldCal?.get("fold") ?: JsonPrimitive(DEFAULT_FOLD)
        oldCal?.forEach { (key, value) ->
            if (key != "style" && key != "w" && key != "h" && key != "fold") merged[key] = value
        }
        change(merged)
        return DeviceStand.withField(data, DeviceStand.FIELD_CAL, JsonObject(merged))
    }
}
