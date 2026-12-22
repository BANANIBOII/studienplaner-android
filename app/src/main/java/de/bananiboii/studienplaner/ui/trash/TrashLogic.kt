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

enum class TrashKind { EVENT, TODO, CARD, OTHER }

data class TrashEntry(
    val item: TrashItem,
    val kind: TrashKind,
    val title: String,
    val deletedAtLabel: String,
) {
    val canRestore: Boolean get() = kind == TrashKind.EVENT || kind == TrashKind.TODO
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
        "card" -> TrashKind.CARD
        else -> TrashKind.OTHER
    }

    fun titleOf(item: TrashItem): String {
        val obj = item.data as? JsonObject ?: return ""
        val key = when {
            obj.containsKey("name") -> "name"
            obj.containsKey("title") -> "title"
            else -> return ""
        }
        val text = (obj[key] as? JsonPrimitive)?.contentOrNull ?: return ""
        return text.trim().lineSequence().firstOrNull()?.take(80) ?: ""
    }

    fun formatDeletedAt(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val format = SimpleDateFormat("dd.MM.yyyy, HH:mm", Locale.GERMANY)
        format.timeZone = timeZone
        return format.format(Date(millis))
    }
}
