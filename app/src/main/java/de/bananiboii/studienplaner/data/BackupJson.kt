package de.bananiboii.studienplaner.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/** Gewählte Teile beim Speichern eines Backups (wie im Dialog der Web-App). */
data class BackupExportChoice(
    val plan: Boolean = true,
    val design: Boolean = true,
    val einstellungen: Boolean = true,
) {
    fun any(): Boolean = plan || design || einstellungen
}

/** Teile einer Backup-Datei wie in der Web-App (`format: "studienplaner-backup"`, `version: 2`). */
data class BackupParts(
    val plan: JsonObject? = null,
    val design: JsonObject? = null,
    val einstellungen: JsonObject? = null,
) {
    val available: List<String>
        get() = buildList {
            if (plan != null) add(PART_PLAN)
            if (design != null) add(PART_DESIGN)
            if (einstellungen != null) add(PART_SETTINGS)
        }

    companion object {
        const val PART_PLAN = "plan"
        const val PART_DESIGN = "design"
        const val PART_SETTINGS = "einstellungen"
    }
}

/**
 * Sicherung als JSON-Datei wie die Web-App: „Backup speichern“ (Teile `plan`, `design`,
 * `einstellungen`), „Vollständige Kopie“ (`app`, `exported`, `data`) und „Backup wiederherstellen“.
 * Die Web-App nutzt für Sicherungen kein Supabase; nach dem Einspielen werden die Daten wie
 * gewohnt über `user_data` mit der Cloud abgeglichen.
 */
object BackupJson {
    const val FORMAT = "studienplaner-backup"
    const val VERSION = 2
    const val APP_TAG = "studienplaner"

    /** Schlüssel, die in der Web-App zum Design gehören (der Rest gehört zu „Einstellungen“). */
    val DESIGN_KEYS = setOf("dark", "colors", "plan", "zoomY", "dash", "presets")

    private val pretty = Json { prettyPrint = true }

    fun exportBackup(doc: UserData, design: DeviceDesign, darkTheme: Boolean, choice: BackupExportChoice): String {
        val out = LinkedHashMap<String, JsonElement>()
        out["format"] = JsonPrimitive(FORMAT)
        out["version"] = JsonPrimitive(VERSION)
        if (choice.plan) out[BackupParts.PART_PLAN] = planPart(doc)
        if (choice.design) out[BackupParts.PART_DESIGN] = designPart(doc, design, darkTheme)
        if (choice.einstellungen) out[BackupParts.PART_SETTINGS] = settingsPart(doc)
        return pretty.encodeToString(JsonElement.serializer(), JsonObject(out))
    }

    /** Vollständige Kopie aller Daten wie „Vollständige Kopie“ in der Web-App. */
    fun exportFullCopy(doc: UserData, exportedIso: String): String {
        val data = LinkedHashMap<String, JsonElement>(UserDataJson.toJson(doc))
        data.remove("geraetStand")
        val out = LinkedHashMap<String, JsonElement>()
        out["app"] = JsonPrimitive(APP_TAG)
        out["exported"] = JsonPrimitive(exportedIso)
        out["data"] = JsonObject(data)
        return pretty.encodeToString(JsonElement.serializer(), JsonObject(out))
    }

    /** Liest eine Backup-Datei: neues Format mit Teilen, vollständige Kopie oder altes Format. */
    fun readBackup(text: String): BackupParts {
        val root = try {
            Json.parseToJsonElement(text) as? JsonObject
        } catch (_: Exception) {
            null
        } ?: throw IllegalArgumentException("Die Datei konnte nicht gelesen werden.")
        return readBackup(root)
    }

    fun readBackup(root: JsonObject): BackupParts {
        if (root.text("format") == FORMAT) {
            return BackupParts(
                plan = root.obj("plan"),
                design = root.obj("design"),
                einstellungen = root.obj("einstellungen"),
            )
        }
        if (root.text("app") == APP_TAG) {
            val data = root.obj("data") ?: throw IllegalArgumentException("Falsches Format")
            return fromFullState(data)
        }
        return fromFullState(root)
    }

    /**
     * Wendet die gewählten Teile auf das Dokument an wie die Web-App: `plan` ersetzt Termine,
     * Module, Aufgaben und Karten; `design` übernimmt Kategorie-Farben und Vorlagen in die
     * Einstellungen; `einstellungen` ersetzt die übrigen Einstellungen. Nicht Gewähltes bleibt.
     */
    fun applyToDoc(doc: UserData, parts: BackupParts, chosen: Set<String>, nowMillis: Long): UserData {
        var changed = false
        val root = LinkedHashMap<String, JsonElement>(UserDataJson.toJson(doc))
        if (BackupParts.PART_PLAN in chosen) {
            parts.plan?.let { plan ->
                (plan["events"] as? JsonArray)?.let { root["events"] = it }
                (plan["modules"] as? JsonObject)?.let { root["modules"] = it }
                root["todos"] = (plan["todos"] as? JsonArray) ?: JsonArray(emptyList())
                root["cards"] = (plan["cards"] as? JsonArray) ?: JsonArray(emptyList())
                changed = true
            }
        }
        val settings = LinkedHashMap<String, JsonElement>()
        (root["settings"] as? JsonObject)?.let { settings.putAll(it) }
        if (BackupParts.PART_DESIGN in chosen) {
            parts.design?.let { d ->
                d["plan"]?.let {
                    settings["plan"] = it
                    changed = true
                }
                d["presets"]?.let {
                    settings["presets"] = it
                    changed = true
                }
            }
        }
        if (BackupParts.PART_SETTINGS in chosen) {
            parts.einstellungen?.let { e ->
                if (e.isNotEmpty()) {
                    e.forEach { (key, value) -> settings[key] = value }
                    changed = true
                }
            }
        }
        if (!changed) return doc
        root["settings"] = JsonObject(settings)
        val parsed = UserDataJson.parse(JsonObject(root))
        return parsed.copy(updatedAt = nowMillis)
    }

    /** Übernimmt den Design-Teil (`colors`, `dark`) in den Gerätestand; „System“ bleibt unverändert. */
    fun applyDesignToDevice(
        design: DeviceDesign,
        themeMode: ThemeMode,
        parts: BackupParts,
        chosen: Set<String>,
    ): Pair<DeviceDesign, ThemeMode> {
        if (BackupParts.PART_DESIGN !in chosen) return design to themeMode
        val d = parts.design ?: return design to themeMode
        val colors = d["colors"]?.let { DesignColors.fromJson(it) } ?: design.colors
        val dark = (d["dark"] as? JsonPrimitive)?.booleanOrNull
        val mode = when {
            dark == null || themeMode == ThemeMode.SYSTEM -> themeMode
            dark -> ThemeMode.DARK
            else -> ThemeMode.LIGHT
        }
        return design.copy(colors = colors) to mode
    }

    private fun planPart(doc: UserData): JsonObject {
        val plan = LinkedHashMap<String, JsonElement>()
        plan["events"] = JsonArray(doc.events.map { UserDataJson.eventToJson(it) })
        val moduleMap = LinkedHashMap<String, JsonElement>()
        doc.modules.forEach { (name, module) -> moduleMap[name] = UserDataJson.moduleToJson(module) }
        plan["modules"] = JsonObject(moduleMap)
        plan["todos"] = JsonArray(doc.todos.map { UserDataJson.todoToJson(it) })
        plan["cards"] = JsonArray(doc.cards.map { UserDataJson.cardToJson(it) })
        return JsonObject(plan)
    }

    private fun designPart(doc: UserData, design: DeviceDesign, darkTheme: Boolean): JsonObject {
        val settingsJson = UserDataJson.settingsToJson(doc.settings)
        val out = LinkedHashMap<String, JsonElement>()
        out["dark"] = JsonPrimitive(darkTheme)
        out["colors"] = design.colors.toJson()
        out["plan"] = settingsJson["plan"] ?: UserDataJson.planColorsToJson(doc.settings.plan ?: PlanColors())
        out["presets"] = settingsJson["presets"] ?: JsonArray(emptyList())
        return JsonObject(out)
    }

    private fun settingsPart(doc: UserData): JsonObject {
        val out = LinkedHashMap<String, JsonElement>()
        for ((key, value) in UserDataJson.settingsToJson(doc.settings)) {
            if (key !in DESIGN_KEYS) out[key] = value
        }
        return JsonObject(out)
    }

    private fun fromFullState(state: JsonObject): BackupParts {
        val events = state["events"] as? JsonArray
        val modules = state["modules"] as? JsonObject
        if (events == null || modules == null) throw IllegalArgumentException("Falsches Format")
        val settings = state.obj("settings") ?: JsonObject(emptyMap())
        val plan = LinkedHashMap<String, JsonElement>()
        plan["events"] = events
        plan["modules"] = modules
        plan["todos"] = (state["todos"] as? JsonArray) ?: JsonArray(emptyList())
        plan["cards"] = (state["cards"] as? JsonArray) ?: JsonArray(emptyList())
        val design = LinkedHashMap<String, JsonElement>()
        val rest = LinkedHashMap<String, JsonElement>()
        for ((key, value) in settings) {
            if (key in DESIGN_KEYS) design[key] = value else rest[key] = value
        }
        return BackupParts(plan = JsonObject(plan), design = JsonObject(design), einstellungen = JsonObject(rest))
    }

    private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
}
