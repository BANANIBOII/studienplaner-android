package de.bananiboii.studienplaner.ui.modules

import de.bananiboii.studienplaner.data.Module
import de.bananiboii.studienplaner.ui.week.WeekLogic
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

/** Reine Rechenlogik für Modulliste, Kennzahlen und Moduldetails. */
object ModuleLogic {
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
