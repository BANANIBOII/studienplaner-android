package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

/**
 * Lage einer Dashboard-Karte im 12-Spalten-Raster wie `settings.layouts.dash` der Web-App
 * (`c` = Spalte 1–12, `r` = Zeile ab 1, `w` = Breite in Spalten, `h` = Höhe in Zeilen).
 */
data class DashCardLayout(
    val c: Int = 1,
    val r: Int = 1,
    val w: Int = 12,
    val h: Int = 6,
) {
    companion object {
        const val COLS = 12

        fun normalized(c: Int, r: Int, w: Int, h: Int): DashCardLayout {
            val width = w.coerceIn(1, COLS)
            return DashCardLayout(
                c = c.coerceIn(1, COLS - width + 1),
                r = r.coerceAtLeast(1),
                w = width,
                h = h.coerceAtLeast(1),
            )
        }
    }
}

/**
 * Gerätestand der Web-App (`geraetStand` im Dokument). Zoom (`zoomY`), Leiste (`navSide`),
 * Dashboard-Reihenfolge (`dashOrder`) und Dashboard-Raster (`layouts.dash`) stehen dort in
 * denselben Feldern wie in der Web-App. Alle übrigen Felder des Gerätestands bleiben erhalten.
 */
object DeviceStand {
    const val KEY = "geraetStand"
    const val FIELD_ZOOM_Y = "zoomY"
    const val FIELD_FONT_SCALE = "fontScale"
    const val FIELD_NAV_SIDE = "navSide"
    const val FIELD_DASH_ORDER = "dashOrder"
    const val FIELD_LAYOUTS = "layouts"
    const val FIELD_WEEKEND = "weekend"
    const val FIELD_AUTO_RANGE = "autoRange"
    const val FIELD_DAY_START = "dayStart"
    const val FIELD_DAY_END = "dayEnd"
    const val FIELD_PLAN_STEP = "planStep"
    const val FIELD_PLAN_LINES = "planLines"
    const val FIELD_PLAN_BOUNDS = "planBounds"
    const val FIELD_PLAN_LOOK = "planLook"
    const val FIELD_CAL = "cal"
    const val LAYOUT_DASH = "dash"
    const val NAV_LEFT = "left"
    const val NAV_BOTTOM = "bottom"

    fun stand(data: UserData): JsonObject = data.extras[KEY] as? JsonObject ?: JsonObject(emptyMap())

    /** Zoom wie `geraetStand.zoomY`; `null`, wenn dort keiner steht. */
    fun zoomY(data: UserData): Float? {
        val raw = (stand(data)[FIELD_ZOOM_Y] as? JsonPrimitive)?.doubleOrNull ?: return null
        return PlanZoom.fromRaw(raw)
    }

    /** Schriftgröße wie `geraetStand.fontScale` (80–150 %, Schritt 5); `null`, wenn dort keine steht. */
    fun fontScale(data: UserData): Int? {
        val raw = (stand(data)[FIELD_FONT_SCALE] as? JsonPrimitive)?.let { it.intOrNull ?: it.doubleOrNull?.toInt() }
            ?: return null
        return FontScale.normalize(raw)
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

    /** Dashboard-Raster wie `geraetStand.layouts.dash` der Web-App (Spalte, Zeile, Breite, Höhe). */
    fun dashLayouts(data: UserData): Map<String, DashCardLayout> {
        val layouts = stand(data)[FIELD_LAYOUTS] as? JsonObject ?: return emptyMap()
        val dash = layouts[LAYOUT_DASH] as? JsonObject ?: return emptyMap()
        val out = LinkedHashMap<String, DashCardLayout>()
        dash.forEach { (id, value) ->
            val obj = value as? JsonObject ?: return@forEach
            val c = (obj["c"] as? JsonPrimitive)?.intOrNull ?: 1
            val r = (obj["r"] as? JsonPrimitive)?.intOrNull ?: 1
            val w = (obj["w"] as? JsonPrimitive)?.intOrNull ?: DashCardLayout.COLS
            val h = (obj["h"] as? JsonPrimitive)?.intOrNull ?: 6
            out[id] = DashCardLayout.normalized(c, r, w, h)
        }
        return out
    }

    /** Setzt ein Feld im Gerätestand; alle anderen Felder bleiben erhalten. */
    fun withField(data: UserData, field: String, value: JsonElement): UserData {
        val merged = LinkedHashMap<String, JsonElement>()
        merged.putAll(stand(data))
        merged[field] = value
        return withStand(data, JsonObject(merged))
    }

    /**
     * Schreibt Reihenfolge (`dashOrder`) und Raster (`layouts.dash`) wie die Web-App.
     * Andere Felder des Gerätestands und andere Layout-Bereiche (z. B. `plan`) bleiben erhalten.
     */
    fun withDashLayout(
        data: UserData,
        order: List<String>,
        layouts: Map<String, DashCardLayout>,
    ): UserData {
        val merged = LinkedHashMap<String, JsonElement>()
        merged.putAll(stand(data))

        val layoutRoot = LinkedHashMap<String, JsonElement>()
        (merged[FIELD_LAYOUTS] as? JsonObject)?.forEach { (key, value) -> layoutRoot[key] = value }
        if (layouts.isEmpty()) {
            layoutRoot.remove(LAYOUT_DASH)
        } else {
            val dash = LinkedHashMap<String, JsonElement>()
            layouts.forEach { (id, layout) ->
                val obj = LinkedHashMap<String, JsonElement>()
                obj["c"] = JsonPrimitive(layout.c)
                obj["r"] = JsonPrimitive(layout.r)
                obj["w"] = JsonPrimitive(layout.w)
                obj["h"] = JsonPrimitive(layout.h)
                dash[id] = JsonObject(obj)
            }
            layoutRoot[LAYOUT_DASH] = JsonObject(dash)
        }
        if (layoutRoot.isEmpty()) {
            merged.remove(FIELD_LAYOUTS)
        } else {
            merged[FIELD_LAYOUTS] = JsonObject(layoutRoot)
        }
        merged[FIELD_DASH_ORDER] = dashOrderValue(order)
        return withStand(data, JsonObject(merged))
    }

    /** „Zurücksetzen“: leert Reihenfolge und Dashboard-Raster, andere Layout-Bereiche bleiben. */
    fun clearDashLayout(data: UserData): UserData = withDashLayout(data, emptyList(), emptyMap())

    private fun withStand(data: UserData, stand: JsonObject): UserData {
        val extras = LinkedHashMap<String, JsonElement>()
        extras.putAll(data.extras)
        extras[KEY] = stand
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
