package de.bananiboii.studienplaner.ui.trash

import de.bananiboii.studienplaner.data.TrashItem
import de.bananiboii.studienplaner.data.UserData
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

enum class TrashKind { EVENT, TODO, MODULE, CARD, NOTE, OTHER }

data class TrashEntry(
    val item: TrashItem,
    val kind: TrashKind,
    val title: String,
    val deletedAtLabel: String,
) {
    val canRestore: Boolean
        get() = kind == TrashKind.EVENT || kind == TrashKind.TODO || kind == TrashKind.MODULE || kind == TrashKind.NOTE
}

/** Reine Anzeigelogik für den Papierkorb: Art, Titel und Löschdatum. */
object TrashLogic {

    fun entries(data: UserData, timeZone: TimeZone = TimeZone.getDefault()): List<TrashEntry> =
        data.trash
            .sortedWith(compareByDescending<TrashItem> { it.deletedAt }.thenBy { it.id })
            .map { item ->
                TrashEntry(
                    item = item,
                    kind = kindOf(item.type),
                    title = titleOf(item),
                    deletedAtLabel = formatDeletedAt(item.deletedAt, timeZone),
                )
            }

    fun kindOf(type: String?): TrashKind = when (type?.trim()?.lowercase(Locale.ROOT)) {
        "event" -> TrashKind.EVENT
        "todo" -> TrashKind.TODO
        "module" -> TrashKind.MODULE
        "card" -> TrashKind.CARD
        "note" -> TrashKind.NOTE
        else -> TrashKind.OTHER
    }

    fun titleOf(item: TrashItem): String {
        val obj = item.data as? JsonObject
        val extra = item.extra as? JsonObject
        val candidates = listOf(
            obj?.get("name") as? JsonPrimitive,
            obj?.get("title") as? JsonPrimitive,
            extra?.get("name") as? JsonPrimitive,
            extra?.get("title") as? JsonPrimitive,
            extra?.get("module") as? JsonPrimitive,
        )
        val text = candidates.mapNotNull { it?.contentOrNull?.trim()?.takeIf { value -> value.isNotEmpty() } }
            .firstOrNull() ?: return ""
        return text.lineSequence().firstOrNull()?.take(80) ?: ""
    }

    fun formatDeletedAt(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val format = SimpleDateFormat("dd.MM.yyyy, HH:mm", Locale.GERMANY)
        format.timeZone = timeZone
        return format.format(Date(millis))
    }
}
