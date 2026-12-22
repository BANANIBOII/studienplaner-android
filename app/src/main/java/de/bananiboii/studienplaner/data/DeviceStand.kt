package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

/**
 * Gerätestand der Web-App (`geraetStand` im Dokument). Zoom (`zoomY`), Leiste (`navSide`) und
 * Dashboard-Reihenfolge (`dashOrder`) stehen dort in denselben Feldern wie in der Web-App.
 * Alle übrigen Felder des Gerätestands bleiben erhalten.
 */
object DeviceStand {
    const val KEY = "geraetStand"
    const val FIELD_ZOOM_Y = "zoomY"
    const val FIELD_NAV_SIDE = "navSide"
    const val FIELD_DASH_ORDER = "dashOrder"
    const val NAV_LEFT = "left"
    const val NAV_BOTTOM = "bottom"

    fun stand(data: UserData): JsonObject = data.extras[KEY] as? JsonObject ?: JsonObject(emptyMap())

    /** Zoom wie `geraetStand.zoomY`; `null`, wenn dort keiner steht. */
    fun zoomY(data: UserData): Float? {
        val raw = (stand(data)[FIELD_ZOOM_Y] as? JsonPrimitive)?.doubleOrNull ?: return null
        return PlanZoom.fromRaw(raw)
    }

    /** Leiste wie `geraetStand.navSide`: "left", "bottom" oder "" (automatisch). */
    fun navSide(data: UserData): String {
        val raw = (stand(data)[FIELD_NAV_SIDE] as? JsonPrimitive)?.contentOrNull ?: return ""
        return when (raw) {
            NAV_LEFT -> NAV_LEFT
            NAV_BOTTOM -> NAV_BOTTOM
            else -> ""
        }
    }

    /** Reihenfolge der Dashboard-Abschnitte wie `geraetStand.dashOrder`. */
    fun dashOrder(data: UserData): List<String> {
        val raw = stand(data)[FIELD_DASH_ORDER] as? JsonArray ?: return emptyList()
        return raw.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
    }

    /** Setzt ein Feld im Gerätestand; alle anderen Felder bleiben erhalten. */
    fun withField(data: UserData, field: String, value: JsonElement): UserData {
        val merged = LinkedHashMap<String, JsonElement>()
        merged.putAll(stand(data))
        merged[field] = value
        val extras = LinkedHashMap<String, JsonElement>()
        extras.putAll(data.extras)
        extras[KEY] = JsonObject(merged)
        return data.copy(extras = JsonObject(extras))
    }

    /**
     * „Leiste wechseln“ wie `toggleNavSide` der Web-App: auf dem Handy ist „unten“ der
     * Ausgangspunkt, der Wechsel stellt auf „links“ und beim nächsten Tipp zurück.
     */
    fun toggledNavSide(current: String): String {
        val effective = current.ifEmpty { NAV_BOTTOM }
        return if (effective == NAV_LEFT) NAV_BOTTOM else NAV_LEFT
    }

    /** „links“ nur, wenn der Gerätestand es ausdrücklich sagt; sonst die untere Leiste. */
    fun isNavLeft(data: UserData): Boolean = navSide(data) == NAV_LEFT

    fun dashOrderValue(order: List<String>): JsonArray = JsonArray(order.map { JsonPrimitive(it) })
}
