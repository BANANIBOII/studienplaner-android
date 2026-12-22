package de.bananiboii.studienplaner.ui.modules

import de.bananiboii.studienplaner.data.Link
import de.bananiboii.studienplaner.data.Module
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import java.util.UUID

data class ModuleDraft(
    val name: String,
    val color: String,
    val ects: Double?,
    val grade: Double?,
    val archived: Boolean,
)

data class ModuleFormErrors(
    val nameEmpty: Boolean = false,
    val nameTaken: Boolean = false,
    val ects: Boolean = false,
    val grade: Boolean = false,
) {
    val hasErrors: Boolean get() = nameEmpty || nameTaken || ects || grade
}

data class ModuleValidation(
    val draft: ModuleDraft?,
    val errors: ModuleFormErrors,
)

data class LinkDraft(
    val title: String,
    val url: String,
)

data class LinkFormErrors(
    val title: Boolean = false,
    val url: Boolean = false,
) {
    val hasErrors: Boolean get() = title || url
}

data class LinkValidation(
    val draft: LinkDraft?,
    val errors: LinkFormErrors,
)

data class GoalFormErrors(
    val avg: Boolean = false,
    val ects: Boolean = false,
) {
    val hasErrors: Boolean get() = avg || ects
}

data class GoalValidation(
    val avg: Double?,
    val ects: Int?,
    val errors: GoalFormErrors,
)

/**
 * Reine Formularlogik für Module und Links: Name, Farbe aus der Palette der Web-App,
 * ECTS, Note oder „noch offen“, Archiv-Schalter sowie Link-Name und -Adresse.
 */
object ModuleEditLogic {

    /** Palette der Web-App (`PALETTE` in `01-kern.js`). */
    val PALETTE: List<String> = listOf(
        "#2dd4bf",
        "#f59e0b",
        "#60a5fa",
        "#a78bfa",
        "#f472b6",
        "#34d399",
        "#fb923c",
        "#f87171",
    )

    /** Palette mit der bisherigen Farbe zuerst, falls sie nicht in der Palette liegt. */
    fun paletteFor(currentColor: String?): List<String> {
        val current = currentColor?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
            ?: return PALETTE
        return if (current in PALETTE) PALETTE else listOf(current) + PALETTE
    }

    fun initialColor(module: Module?): String {
        val current = module?.color?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
        return current ?: PALETTE.first()
    }

    fun gradeIsOpen(grade: Double?): Boolean = grade == null || !(grade.isFinite() && grade in 1.0..5.0)

    fun formatNumberForInput(value: Double?): String {
        if (value == null || !value.isFinite()) return ""
        return DecimalFormat("0.#", DecimalFormatSymbols(Locale.GERMANY)).format(value)
    }

    fun formatGradeForInput(value: Double?): String {
        if (value == null || !value.isFinite() || value < 1.0 || value > 5.0) return ""
        return DecimalFormat("0.0#", DecimalFormatSymbols(Locale.GERMANY)).format(value)
    }

    private fun parseDecimal(text: String): Double? {
        val raw = text.trim().replace(',', '.')
        if (raw.isEmpty()) return null
        return raw.toDoubleOrNull()
    }

    fun validate(
        nameText: String,
        color: String,
        ectsText: String,
        gradeOpen: Boolean,
        gradeText: String,
        archived: Boolean,
        existingName: String?,
        modules: Map<String, Module>,
    ): ModuleValidation {
        val name = nameText.trim()
        val nameEmpty = name.isEmpty()
        val nameTaken = !nameEmpty && (
            if (existingName == null) {
                modules.containsKey(name)
            } else {
                name != existingName && modules.containsKey(name)
            }
        )

        val ectsRaw = parseDecimal(ectsText)
        val ectsBad = ectsText.isNotBlank() && (ectsRaw == null || !ectsRaw.isFinite() || ectsRaw < 0.0 || ectsRaw > 60.0)
        val ects = if (ectsText.isBlank() || ectsBad) null else Math.round(ectsRaw!! * 10.0) / 10.0

        val gradeRaw = parseDecimal(gradeText)
        val gradeBad = !gradeOpen && (gradeRaw == null || !gradeRaw.isFinite() || gradeRaw < 1.0 || gradeRaw > 5.0)
        val grade = if (gradeOpen || gradeBad) null else Math.round(gradeRaw!! * 10.0) / 10.0

        val errors = ModuleFormErrors(
            nameEmpty = nameEmpty,
            nameTaken = nameTaken,
            ects = ectsBad,
            grade = gradeBad,
        )
        val draft = if (!errors.hasErrors) {
            ModuleDraft(
                name = name,
                color = color.trim().ifEmpty { PALETTE.first() }.lowercase(Locale.ROOT),
                ects = ects,
                grade = grade,
                archived = archived,
            )
        } else {
            null
        }
        return ModuleValidation(draft = draft, errors = errors)
    }

    /** Baut das Modul; beim Ändern bleiben Themen, Notizen, Links, Wissenslücken und Extras erhalten. */
    fun buildModule(existing: Module?, draft: ModuleDraft): Module {
        if (existing != null) {
            return existing.copy(
                color = draft.color,
                archived = draft.archived,
                grade = draft.grade,
                ects = draft.ects,
            )
        }
        return Module(
            color = draft.color,
            archived = draft.archived,
            grade = draft.grade,
            ects = draft.ects,
            topics = emptyList(),
            notes = emptyList(),
        )
    }

    /** Nur http- und https-Adressen sind als Link gültig (wie in der Web-App). */
    fun normalizeHttpUrl(raw: String): String? {
        val url = raw.trim()
        if (url.isEmpty()) return null
        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
            return null
        }
        return url
    }

    /** Prüft Ziel-Schnitt (1,0–5,0) und Ziel-ECTS (1–400) wie die Eingabefelder der Web-App. */
    fun validateGoal(avgText: String, ectsText: String): GoalValidation {
        val avgRaw = parseDecimal(avgText)
        val avgBad = avgRaw == null || !avgRaw.isFinite() || avgRaw < 1.0 || avgRaw > 5.0
        val avg = if (avgBad) null else Math.round(avgRaw!! * 10.0) / 10.0
        val ectsRaw = parseDecimal(ectsText)
        val ectsBad = ectsRaw == null || !ectsRaw.isFinite() || ectsRaw < 1.0 || ectsRaw > 400.0
        val ects = if (ectsBad) null else Math.round(ectsRaw!!).toInt()
        val errors = GoalFormErrors(avg = avgBad, ects = ectsBad)
        return GoalValidation(avg = avg, ects = ects, errors = errors)
    }

    fun validateLink(titleText: String, urlText: String): LinkValidation {
        val title = titleText.trim()
        val url = normalizeHttpUrl(urlText)
        val errors = LinkFormErrors(title = title.isEmpty(), url = url == null)
        val draft = if (!errors.hasErrors) LinkDraft(title = title, url = url!!) else null
        return LinkValidation(draft = draft, errors = errors)
    }

    fun buildLink(existing: Link?, draft: LinkDraft): Link {
        if (existing != null) {
            return existing.copy(title = draft.title, url = draft.url)
        }
        return Link(id = newLinkId(), title = draft.title, url = draft.url)
    }

    fun newLinkId(): String = "link-${UUID.randomUUID()}"

    /** Adresse zum Öffnen: bestehende Links ohne Schema bekommen `https://` davor. */
    fun openableUrl(raw: String?): String? {
        val url = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
            return url
        }
        return "https://$url"
    }
}
