package de.bananiboii.studienplaner.ui.modules

import de.bananiboii.studienplaner.data.Event
import de.bananiboii.studienplaner.data.GradeGoal
import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.data.Note
import de.bananiboii.studienplaner.data.Settings
import de.bananiboii.studienplaner.data.UserData
import de.bananiboii.studienplaner.data.UserDataJson
import de.bananiboii.studienplaner.ui.week.WeekLogic
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.serialization.json.JsonObject

data class ModuleListItem(
    val name: String,
    val colorArgb: Long,
    val gradeLabel: String?,
    val ectsLabel: String?,
    val topicCount: Int,
    val archived: Boolean,
)

data class ModuleTopicItem(
    val id: String,
    val title: String,
    val meta: List<String>,
    val gapCount: Int,
    val done: Boolean,
    val noteCount: Int = 0,
)

data class ModuleNoteItem(
    val id: String,
    val dateLabel: String?,
    val topicTitle: String?,
    val done: String?,
    val todo: String?,
    val unklar: String?,
    val gapCount: Int,
)

enum class GapSource { MODULE, TOPIC, NOTE }

data class ModuleGapItem(
    val id: String,
    val text: String,
    val done: Boolean,
    val sourceType: GapSource,
    val sourceTitle: String,
)

data class ModuleLinkItem(
    val id: String,
    val title: String,
    val url: String?,
)

data class ModuleSummary(
    val name: String,
    val colorArgb: Long,
    val archived: Boolean,
    val gradeLabel: String?,
    val ectsLabel: String?,
    val topicCount: Int,
    val noteCount: Int,
    val gapCount: Int,
    val linkCount: Int,
)

data class ModuleDetail(
    val summary: ModuleSummary,
    val topics: List<ModuleTopicItem>,
    val notes: List<ModuleNoteItem>,
    val gaps: List<ModuleGapItem>,
    val links: List<ModuleLinkItem>,
)

/** Durchschnitt und erreichte ECTS aus den vorhandenen Noten (ohne Prognosen). */
data class ModuleOverview(
    val gradedCount: Int,
    val averageLabel: String,
    val achievedEctsLabel: String,
)

/** Art einer Veranstaltung (Web-App: `kindList`, `kindLabel`). */
data class ModuleKind(
    val id: String,
    val label: String,
)

/** Treffer der Suche in einer Mitschrift. */
data class ModuleSearchNote(
    val moduleName: String,
    val noteId: String,
    val dateLabel: String?,
    val done: String?,
    val todo: String?,
)

/** Ergebnis von Suche und Filtern für die Modulliste. */
data class ModuleListResult(
    val modules: List<ModuleListItem>,
    val notes: List<ModuleSearchNote>,
    val searching: Boolean,
)

/** Leistungsstand-Filter: alle Module, nur Module ohne gültige Note oder nur benotete Module. */
enum class ModuleStatusFilter { ALL, OPEN, GRADED }

/** Zustand des Notenziels (Web-App: `gradeGoalLineDaten` und `gradeGoalDaten`). */
enum class GoalState { NO_GRADES, REACHED, UNREACHABLE, SAFE, NEEDED }

/** Kennzahlen des Notenziels wie in der Web-App (`gradeGoalStats`). */
data class ModuleGoalOverview(
    val avg: Double,
    val ects: Int,
    val scenario: Double,
    val goalAvgLabel: String,
    val goalEctsLabel: String,
    val doneEcts: Double,
    val doneEctsLabel: String,
    val missingEcts: Double,
    val missingEctsLabel: String,
    val need: Double,
    val needLabel: String,
    val averageLabel: String?,
    val gradedCount: Int,
    val openCount: Int,
    val openEcts: Double,
    val openEctsLabel: String,
    val pct: Int,
    val state: GoalState,
    val bestSchnittLabel: String?,
)

/** Was ein einzelnes Modul zum Notenziel beiträgt. */
enum class ModuleGoalStatus {
    GRADED,
    GRADED_NO_ECTS,
    OPEN_NEEDED,
    OPEN_SAFE,
    OPEN_UNREACHABLE,
    OPEN_REACHED,
    OPEN_NO_ECTS,
}

data class ModuleGoalHint(
    val status: ModuleGoalStatus,
    val gradeLabel: String? = null,
    val ectsLabel: String? = null,
    val needLabel: String? = null,
)

/** Reine Rechenlogik für Modulliste, Kennzahlen, Moduldetails, Suche, Filter und Notenziel. */
object ModuleLogic {
    private val DEFAULT_KINDS = listOf(
        ModuleKind("vl", "Vorlesung"),
        ModuleKind("ueb", "Übung"),
        ModuleKind("tut", "Tutorium"),
        ModuleKind("sonst", "Sonstiges"),
    )
    private val KIND_FALLBACK = mapOf(
        "vl" to "Vorlesung",
        "ueb" to "Übung",
        "tut" to "Tutorium",
        "sonst" to "Sonstiges",
    )

    fun moduleList(modules: Map<String, Module>, showArchived: Boolean): List<ModuleListItem> {
        val entries = modules.entries.sortedBy { it.key.lowercase(Locale.GERMANY) }
        val active = entries.filter { it.value.archived != true }.map { toListItem(it.key, it.value) }
        if (!showArchived) return active
        val archived = entries.filter { it.value.archived == true }.map { toListItem(it.key, it.value) }
        return active + archived
    }

    fun archivedCount(modules: Map<String, Module>): Int = modules.values.count { it.archived == true }

    /**
     * Kennzahlen wie die Übersicht der Web-App: nur Module mit gültiger Note (1,0–5,0) zählen.
     * Der Schnitt ist mit ECTS gewichtet, wenn es ECTS gibt; sonst einfacher Mittelwert.
     * Erreichte ECTS sind die Summe der ECTS der benoteten Module.
     */
    fun overview(modules: Map<String, Module>): ModuleOverview? {
        var count = 0
        var simpleSum = 0.0
        var weightedSum = 0.0
        var weight = 0.0
        var ectsSum = 0.0
        modules.values.forEach { module ->
            val grade = module.grade ?: return@forEach
            if (!grade.isFinite() || grade < 1.0 || grade > 5.0) return@forEach
            val ects = module.ects?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
            count += 1
            simpleSum += grade
            ectsSum += ects
            if (ects > 0.0) {
                weightedSum += grade * ects
                weight += ects
            }
        }
        if (count == 0) return null
        val average = if (weight > 0.0) weightedSum / weight else simpleSum / count
        val roundedAverage = Math.round(average * 10.0) / 10.0
        return ModuleOverview(
            gradedCount = count,
            averageLabel = formatGrade(roundedAverage) ?: "–",
            achievedEctsLabel = formatEcts(ectsSum) ?: "0",
        )
    }

    // ---------- Arten, Dozenten, Kürzel (wie die Web-App) ----------

    /** Arten aus den Einstellungen (`settings.kinds`) oder die vier Standard-Arten. */
    fun kindList(settings: Settings): List<ModuleKind> {
        val own = settings.kinds.orEmpty().mapNotNull { kind ->
            val id = kind.id?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            ModuleKind(id, kind.label?.trim()?.takeIf { it.isNotEmpty() } ?: id)
        }
        return own.ifEmpty { DEFAULT_KINDS }
    }

    fun kindLabel(kindId: String, settings: Settings): String =
        kindList(settings).firstOrNull { it.id == kindId }?.label
            ?: settings.kindGone?.get(kindId)?.takeIf { it.isNotBlank() }
            ?: KIND_FALLBACK[kindId]
            ?: kindId.ifBlank { KIND_FALLBACK.getValue("vl") }

    /** Arten für die Filterleiste: bekannte Arten und Arten, die Module tatsächlich haben. */
    fun filterKinds(modules: Map<String, Module>, events: List<Event>, settings: Settings): List<ModuleKind> {
        val ids = LinkedHashSet(kindList(settings).map { it.id })
        modules.forEach { (name, module) ->
            ids.add(moduleKindOf(name, module, events))
        }
        return ids.map { id -> ModuleKind(id, kindLabel(id, settings)) }
    }

    /** Zerlegt die ICS-Beschreibung („Art: Vorlesung\nDozent: …“) wie `parseEventDesc` der Web-App. */
    fun parseEventDesc(desc: String?): Map<String, String> {
        val info = LinkedHashMap<String, String>()
        desc.orEmpty().split(Regex("\\r?\\n|\\\\n")).forEach { line ->
            val index = line.indexOf(':')
            if (index > 0) {
                info[line.substring(0, index).trim().lowercase(Locale.GERMANY)] = line.substring(index + 1).trim()
            }
        }
        return info
    }

    /** Dozent: eigene Eingabe (`ev.dozent`) hat Vorrang vor dem Wert aus der ICS-Beschreibung. */
    fun dozentOf(event: Event): String {
        event.dozent?.let { return it.trim() }
        return parseEventDesc(event.desc)["dozent"].orEmpty()
    }

    /** Art eines Moduls: `module.kind` oder aus Name und ICS-Art erkannt (`modKindOf` der Web-App). */
    fun moduleKindOf(name: String, module: Module?, events: List<Event>): String {
        module?.kind?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        val art = events.firstOrNull { it.name == name && !it.desc.isNullOrBlank() }
            ?.let { parseEventDesc(it.desc)["art"] }
            .orEmpty()
        val text = "$name $art"
        return when {
            text.contains("tutorium", ignoreCase = true) -> "tut"
            text.contains("übung", ignoreCase = true) -> "ueb"
            else -> "vl"
        }
    }

    /** Alle Dozenten der Termine eines Moduls (ohne Doppelte). */
    fun moduleDozenten(name: String, events: List<Event>): List<String> =
        events.asSequence()
            .filter { it.name == name }
            .map { dozentOf(it) }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()

    /** Kürzel der Termine eines Moduls (Web-App: `short`, dient als „Nummer“ der Veranstaltung). */
    fun moduleShortCodes(name: String, events: List<Event>): List<String> =
        events.asSequence()
            .filter { it.name == name }
            .mapNotNull { it.short?.trim()?.takeIf { code -> code.isNotEmpty() } }
            .distinct()
            .toList()

    // ---------- Suche und Filter ----------

    /**
     * Filtert die Module nach Art, Leistungsstand und Archiv und sucht – wie die Web-App – in
     * Modulnamen und Mitschriften. Zusätzlich werden Dozenten, Kürzel der Termine, Themen und
     * Links durchsucht. Mitschrift-Treffer werden nach Datum absteigend sortiert.
     */
    fun browse(
        modules: Map<String, Module>,
        events: List<Event>,
        settings: Settings,
        query: String,
        kindFilter: String?,
        statusFilter: ModuleStatusFilter,
        showArchived: Boolean,
    ): ModuleListResult {
        val q = query.trim().lowercase(Locale.GERMANY)
        val entries = modules.entries.sortedBy { it.key.lowercase(Locale.GERMANY) }
        val allowed = entries.filter { (name, module) ->
            if (module.archived == true && !showArchived) return@filter false
            if (kindFilter != null && moduleKindOf(name, module, events) != kindFilter) return@filter false
            val graded = isGradeOk(module.grade)
            when (statusFilter) {
                ModuleStatusFilter.ALL -> true
                ModuleStatusFilter.OPEN -> !graded
                ModuleStatusFilter.GRADED -> graded
            }
        }
        if (q.isEmpty()) {
            return ModuleListResult(
                modules = allowed.map { toListItem(it.key, it.value) },
                notes = emptyList(),
                searching = false,
            )
        }
        val moduleHits = ArrayList<ModuleListItem>()
        val noteHits = ArrayList<Pair<String, ModuleSearchNote>>()
        for ((name, module) in allowed) {
            if (moduleMatches(name, module, events, settings, q)) {
                moduleHits.add(toListItem(name, module))
            }
            for (note in module.notes) {
                if (!noteMatches(note, q)) continue
                val dateLabel = note.date?.trim()?.takeIf { it.isNotEmpty() }?.let { formatIsoDate(it) ?: it }
                    ?: note.created?.let { formatDateFromMillis(it) }
                val hit = ModuleSearchNote(
                    moduleName = name,
                    noteId = note.id,
                    dateLabel = dateLabel,
                    done = note.done?.trim()?.takeIf { it.isNotEmpty() },
                    todo = note.todo?.trim()?.takeIf { it.isNotEmpty() },
                )
                noteHits.add(note.date?.trim().orEmpty() to hit)
            }
        }
        return ModuleListResult(
            modules = moduleHits,
            notes = noteHits.sortedByDescending { it.first }.map { it.second },
            searching = true,
        )
    }

    private fun moduleMatches(
        name: String,
        module: Module,
        events: List<Event>,
        settings: Settings,
        q: String,
    ): Boolean {
        val fields = ArrayList<String>()
        fields.add(name)
        fields.add(kindLabel(moduleKindOf(name, module, events), settings))
        module.zu?.let { fields.add(it) }
        fields.addAll(moduleDozenten(name, events))
        fields.addAll(moduleShortCodes(name, events))
        module.topics.forEach { fields.add(it.title) }
        module.links.orEmpty().forEach { link ->
            link.title?.let { fields.add(it) }
            link.url?.let { fields.add(it) }
        }
        return fields.any { it.lowercase(Locale.GERMANY).contains(q) }
    }

    private fun noteMatches(note: Note, q: String): Boolean {
        val fields = ArrayList<String>()
        note.done?.let { fields.add(it) }
        note.todo?.let { fields.add(it) }
        note.unklar?.let { fields.add(it) }
        note.unklarList.orEmpty().forEach { fields.add(it.text) }
        return fields.any { it.lowercase(Locale.GERMANY).contains(q) }
    }

    // ---------- Notenziel (settings.gradeGoal wie in der Web-App) ----------

    /**
     * Notenziel aus `settings.gradeGoal`. Fehlt es dort, wird der Gerätestand der Web-App
     * (`geraetStand.gradeGoal`) gelesen; sonst gelten die Standardwerte der Web-App.
     */
    fun gradeGoal(data: UserData): GradeGoal {
        val raw = data.settings.gradeGoal ?: geraetStandGoal(data)
        return normalizeGradeGoal(raw)
    }

    private fun geraetStandGoal(data: UserData): GradeGoal? {
        val stand = data.extras["geraetStand"] as? JsonObject ?: return null
        val raw = stand["gradeGoal"] as? JsonObject ?: return null
        return UserDataJson.parseGradeGoal(raw)
    }

    /** Grenzen und Standardwerte wie `gradeGoal()` der Web-App. */
    fun normalizeGradeGoal(goal: GradeGoal?): GradeGoal {
        val avg = goal?.avg?.takeIf { it.isFinite() && it >= 1.0 && it <= 5.0 } ?: GradeGoal.DEFAULT_AVG
        val ects = goal?.ects?.takeIf { it in 1..400 } ?: GradeGoal.DEFAULT_ECTS
        val scenario = goal?.scenario?.takeIf { it.isFinite() && it >= 1.0 && it <= 5.0 } ?: GradeGoal.DEFAULT_SCENARIO
        return GradeGoal(
            avg = avg,
            ects = ects,
            scenario = scenario,
            extras = goal?.extras ?: JsonObject(emptyMap()),
        )
    }

    fun goalOverview(data: UserData): ModuleGoalOverview = goalOverview(data.modules, gradeGoal(data))

    /**
     * Rechnet das Notenziel wie `gradeGoalStats` der Web-App: erreichte ECTS und gewichteter
     * Schnitt aus den benoteten Modulen, fehlende ECTS und der in ihnen nötige Schnitt.
     */
    fun goalOverview(modules: Map<String, Module>, goal: GradeGoal): ModuleGoalOverview {
        val g = normalizeGradeGoal(goal)
        var gradedCount = 0
        var simpleSum = 0.0
        var weight = 0.0
        var sumProd = 0.0
        var done = 0.0
        var openCount = 0
        var openEcts = 0.0
        modules.values.forEach { module ->
            val grade = module.grade
            if (isGradeOk(grade)) {
                val gradeValue = grade!!
                val ects = module.ects?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
                gradedCount += 1
                simpleSum += gradeValue
                done += ects
                if (ects > 0.0) {
                    weight += ects
                    sumProd += gradeValue * ects
                }
            } else {
                val ects = module.ects?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
                if (ects > 0.0) {
                    openCount += 1
                    openEcts += Math.round(ects).toDouble()
                }
            }
        }
        val missing = maxOf(0.0, g.ects - done)
        val need = if (missing > 0.0) (g.avg * g.ects - sumProd) / missing else 0.0
        val average = if (weight > 0.0) sumProd / weight else if (gradedCount > 0) simpleSum / gradedCount else 0.0
        val state = when {
            gradedCount == 0 -> GoalState.NO_GRADES
            done >= g.ects -> GoalState.REACHED
            need < 1.0 -> GoalState.UNREACHABLE
            need > 5.0 -> GoalState.SAFE
            else -> GoalState.NEEDED
        }
        val pct = minOf(100, Math.round(done / g.ects * 100.0).toInt())
        return ModuleGoalOverview(
            avg = g.avg,
            ects = g.ects,
            scenario = g.scenario,
            goalAvgLabel = formatOne(g.avg),
            goalEctsLabel = formatEcts(g.ects.toDouble()) ?: "0",
            doneEcts = done,
            doneEctsLabel = formatEcts(done) ?: "0",
            missingEcts = missing,
            missingEctsLabel = formatEcts(missing) ?: "0",
            need = need,
            needLabel = formatOne(need),
            averageLabel = if (gradedCount > 0) formatOne(average) else null,
            gradedCount = gradedCount,
            openCount = openCount,
            openEcts = openEcts,
            openEctsLabel = formatEcts(openEcts) ?: "0",
            pct = pct,
            state = state,
            bestSchnittLabel = if (state == GoalState.UNREACHABLE) {
                formatOne((sumProd + missing) / g.ects)
            } else {
                null
            },
        )
    }

    /** Was ein Modul zum Notenziel beiträgt (benotet oder offen, mit nötigem Schnitt). */
    fun goalHint(module: Module, overview: ModuleGoalOverview): ModuleGoalHint {
        val grade = module.grade?.takeIf { isGradeOk(it) }
        val ects = module.ects?.takeIf { it.isFinite() && it > 0.0 }
        val ectsLabel = ects?.let { formatEcts(it) }
        if (grade != null) {
            val gradeLabel = formatGrade(grade)
            return if (ects != null) {
                ModuleGoalHint(ModuleGoalStatus.GRADED, gradeLabel = gradeLabel, ectsLabel = ectsLabel)
            } else {
                ModuleGoalHint(ModuleGoalStatus.GRADED_NO_ECTS, gradeLabel = gradeLabel)
            }
        }
        if (ects == null) return ModuleGoalHint(ModuleGoalStatus.OPEN_NO_ECTS)
        return when (overview.state) {
            GoalState.NO_GRADES, GoalState.NEEDED ->
                ModuleGoalHint(ModuleGoalStatus.OPEN_NEEDED, ectsLabel = ectsLabel, needLabel = overview.needLabel)
            GoalState.SAFE -> ModuleGoalHint(ModuleGoalStatus.OPEN_SAFE, ectsLabel = ectsLabel)
            GoalState.UNREACHABLE -> ModuleGoalHint(ModuleGoalStatus.OPEN_UNREACHABLE, ectsLabel = ectsLabel)
            GoalState.REACHED -> ModuleGoalHint(ModuleGoalStatus.OPEN_REACHED, ectsLabel = ectsLabel)
        }
    }

    // ---------- Detail ----------

    fun detail(name: String, module: Module): ModuleDetail {
        val color = WeekLogic.parseColorArgb(module.color) ?: WeekLogic.FALLBACK_COLOR
        val topics = module.topics.map { topic ->
            val meta = buildList {
                topic.stand?.trim()?.takeIf { it.isNotEmpty() }?.let { add("Stand: $it") }
                topic.sicher?.trim()?.takeIf { it.isNotEmpty() }?.let { add("Sicherheit: $it") }
                topic.prio?.trim()?.takeIf { it.isNotEmpty() }?.let { add("Priorität: $it") }
            }
            ModuleTopicItem(
                id = topic.id,
                title = topic.title.trim().ifEmpty { "Ohne Titel" },
                meta = meta,
                gapCount = topic.luecken?.size ?: 0,
                done = isTopicDone(topic.stand),
                noteCount = module.notes.count { it.topicId == topic.id },
            )
        }

        val gaps = ArrayList<ModuleGapItem>()

        module.luecken.orEmpty().forEach { gap ->
            val text = gap.text.trim()
            if (text.isNotEmpty()) {
                gaps.add(
                    ModuleGapItem(
                        id = "module:${gap.id}",
                        text = text,
                        done = gap.done,
                        sourceType = GapSource.MODULE,
                        sourceTitle = name,
                    ),
                )
            }
        }

        module.topics.forEach { topic ->
            val topicTitle = topic.title.trim().ifEmpty { "Ohne Titel" }
            topic.luecken.orEmpty().forEach { gap ->
                val text = gap.text.trim()
                if (text.isNotEmpty()) {
                    gaps.add(
                        ModuleGapItem(
                            id = "topic:${topic.id}:${gap.id}",
                            text = text,
                            done = gap.done,
                            sourceType = GapSource.TOPIC,
                            sourceTitle = topicTitle,
                        ),
                    )
                }
            }
        }

        val notes = module.notes.map { note ->
            val dateLabel = note.date?.trim()?.takeIf { it.isNotEmpty() }?.let { formatIsoDate(it) ?: it }
                ?: note.created?.let { formatDateFromMillis(it) }
            val topicTitle = note.topicId?.let { id ->
                module.topics.firstOrNull { it.id == id }?.title?.trim()?.takeIf { it.isNotEmpty() }
            }
            val noteSource = dateLabel ?: topicTitle ?: "ohne Datum"
            val unklarText = note.unklar?.trim()?.takeIf { it.isNotEmpty() }
            val unklarItems = note.unklarList.orEmpty()
            val legacyUnklar = unklarText != null && unklarItems.isEmpty()
            if (legacyUnklar) {
                gaps.add(
                    ModuleGapItem(
                        id = "note-text:${note.id}",
                        text = unklarText!!,
                        done = false,
                        sourceType = GapSource.NOTE,
                        sourceTitle = noteSource,
                    ),
                )
            }
            unklarItems.forEach { gap ->
                val text = gap.text.trim()
                if (text.isNotEmpty()) {
                    gaps.add(
                        ModuleGapItem(
                            id = "note:${note.id}:${gap.id}",
                            text = text,
                            done = gap.done,
                            sourceType = GapSource.NOTE,
                            sourceTitle = noteSource,
                        ),
                    )
                }
            }
            ModuleNoteItem(
                id = note.id,
                dateLabel = dateLabel,
                topicTitle = topicTitle,
                done = note.done?.trim()?.takeIf { it.isNotEmpty() },
                todo = note.todo?.trim()?.takeIf { it.isNotEmpty() },
                unklar = unklarText,
                gapCount = unklarItems.count { it.text.isNotBlank() } + if (legacyUnklar) 1 else 0,
            )
        }

        val links = module.links.orEmpty().mapNotNull { link ->
            val url = link.url?.trim()?.takeIf { it.isNotEmpty() }
            val title = link.title?.trim()?.takeIf { it.isNotEmpty() } ?: url
            if (title == null) {
                null
            } else {
                ModuleLinkItem(id = link.id, title = title, url = url)
            }
        }

        return ModuleDetail(
            summary = ModuleSummary(
                name = name,
                colorArgb = color,
                archived = module.archived == true,
                gradeLabel = formatGrade(module.grade),
                ectsLabel = formatEcts(module.ects),
                topicCount = module.topics.size,
                noteCount = module.notes.size,
                gapCount = gaps.size,
                linkCount = links.size,
            ),
            topics = topics,
            notes = notes,
            gaps = gaps,
            links = links,
        )
    }

    private fun isTopicDone(stand: String?): Boolean =
        stand?.trim()?.equals("fertig", ignoreCase = true) == true

    private fun isGradeOk(grade: Double?): Boolean = grade != null && grade.isFinite() && grade >= 1.0 && grade <= 5.0

    private fun formatOne(value: Double): String {
        val rounded = Math.round(value * 10.0) / 10.0
        val fixed = if (rounded == 0.0) 0.0 else rounded
        return DecimalFormat("0.0", DecimalFormatSymbols(Locale.GERMANY)).format(fixed)
    }

    fun formatGrade(grade: Double?): String? {
        if (grade == null || grade <= 0.0) return null
        return DecimalFormat("0.0#", DecimalFormatSymbols(Locale.GERMANY)).format(grade)
    }

    fun formatEcts(ects: Double?): String? {
        if (ects == null) return null
        return DecimalFormat("0.#", DecimalFormatSymbols(Locale.GERMANY)).format(ects)
    }

    fun formatIsoDate(iso: String?): String? {
        val raw = iso?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        return try {
            val date = parser.parse(raw) ?: return null
            SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY).format(date)
        } catch (_: Exception) {
            null
        }
    }

    private fun formatDateFromMillis(millis: Long): String =
        SimpleDateFormat("dd.MM.yyyy", Locale.GERMANY).format(Date(millis))

    private fun toListItem(name: String, module: Module): ModuleListItem =
        ModuleListItem(
            name = name,
            colorArgb = WeekLogic.parseColorArgb(module.color) ?: WeekLogic.FALLBACK_COLOR,
            gradeLabel = formatGrade(module.grade),
            ectsLabel = formatEcts(module.ects),
            topicCount = module.topics.size,
            archived = module.archived == true,
        )
}
