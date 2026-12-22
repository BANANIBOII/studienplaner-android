package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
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
    const val FIELD_FONT = "font"
    const val FIELD_START_TAB = "startTab"
    const val FIELD_CHECK_SIDE = "checkSide"
    const val FIELD_DYN_DAY = "dynDay"
    const val FIELD_DAY_SLOTS = "daySlots"
    const val FIELD_SCROLLBARS = "scrollbars"
    const val LAYOUT_DASH = "dash"
    const val NAV_LEFT = "left"
    const val NAV_BOTTOM = "bottom"
    const val CHECK_LEFT = "left"
    const val CHECK_RIGHT = "right"
    const val START_DASHBOARD = "dashboard"
    const val START_STUNDENPLAN = "stundenplan"
    const val START_KALENDER = "kalender"
    const val START_PROTOKOLLE = "protokolle"
    const val START_EINSTELLUNGEN = "einstellungen"
    val START_TABS = listOf(START_DASHBOARD, START_STUNDENPLAN, START_KALENDER, START_PROTOKOLLE, START_EINSTELLUNGEN)

    /** Startseite wie `settings.startTab` der Web-App; unbekannte Werte fallen auf `dashboard` zurück. */
    fun normalizeStartTab(raw: String?): String = raw?.takeIf { it in START_TABS } ?: START_DASHBOARD

    fun startTab(data: UserData): String =
        normalizeStartTab((stand(data)[FIELD_START_TAB] as? JsonPrimitive)?.contentOrNull)

    /** Schriftart wie `settings.font`; Standard ist Inter. */
    fun font(data: UserData): String {
        val raw = (stand(data)[FIELD_FONT] as? JsonPrimitive)?.contentOrNull
        return AppFont.fromKey(raw).storageKey
    }

    /** Haken bei Listen wie `settings.checkSide`: "left" oder "right". */
    fun checkSide(data: UserData): String =
        if ((stand(data)[FIELD_CHECK_SIDE] as? JsonPrimitive)?.contentOrNull == CHECK_RIGHT) CHECK_RIGHT else CHECK_LEFT

    fun isCheckRight(data: UserData): Boolean = checkSide(data) == CHECK_RIGHT

    /** Automatisch nach Tageszeit wie `settings.dynDay`. */
    fun dynDay(data: UserData): Boolean =
        (stand(data)[FIELD_DYN_DAY] as? JsonPrimitive)?.booleanOrNull == true

    /** Tageszeit-Abschnitte wie `settings.daySlots` (4 Einträge, leere = Vorgabe). */
    fun daySlots(data: UserData): List<DaySlotSetting?> =
        DayTimeDesign.parse(stand(data)[FIELD_DAY_SLOTS])

    fun scrollbars(data: UserData): Boolean =
        (stand(data)[FIELD_SCROLLBARS] as? JsonPrimitive)?.booleanOrNull != false

    fun stand(data: UserData): JsonObject = data.extras[KEY] as? JsonObject ?: JsonObject(emptyMap())

    /** Ob das Feld im Gerätestand des Dokuments ausdrücklich gesetzt ist. */
    fun has(data: UserData, field: String): Boolean = stand(data).containsKey(field)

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
