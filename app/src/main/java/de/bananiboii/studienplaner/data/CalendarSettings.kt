package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/**
 * Kalender-Optionen wie in der Web-App. Sie stehen im Gerätestand unter `geraetStand.cal`
 * (`style`, `w`, `h`, `fold`); `fold` klappt den Kalender auf eine Woche ein.
 */
object CalendarSettings {
    const val DEFAULT_STYLE = "bar"
    const val DEFAULT_WIDTH = 100
    const val DEFAULT_HEIGHT = 100
    const val DEFAULT_FOLD = false

    /** `geraetStand.cal.fold` wie `calSet().fold` der Web-App; ohne Wert aufgeklappt. */
    fun readFold(data: UserData): Boolean {
        val cal = DeviceStand.stand(data)[DeviceStand.FIELD_CAL] as? JsonObject ?: return DEFAULT_FOLD
        return (cal["fold"] as? JsonPrimitive)?.booleanOrNull ?: DEFAULT_FOLD
    }

    /**
     * Schreibt `geraetStand.cal.fold` wie `calfold` der Web-App (`state.settings.cal.fold`).
     * Die übrigen Kalender-Felder (`style`, `w`, `h` und unbekannte Werte) bleiben erhalten.
     */
    fun withFold(data: UserData, fold: Boolean): UserData {
        val oldCal = DeviceStand.stand(data)[DeviceStand.FIELD_CAL] as? JsonObject
        val merged = LinkedHashMap<String, JsonElement>()
        merged["style"] = oldCal?.get("style") ?: JsonPrimitive(DEFAULT_STYLE)
        merged["w"] = oldCal?.get("w") ?: JsonPrimitive(DEFAULT_WIDTH)
        merged["h"] = oldCal?.get("h") ?: JsonPrimitive(DEFAULT_HEIGHT)
        oldCal?.forEach { (key, value) -> if (key != "fold") merged[key] = value }
        merged["fold"] = JsonPrimitive(fold)
        return DeviceStand.withField(data, DeviceStand.FIELD_CAL, JsonObject(merged))
    }
}
