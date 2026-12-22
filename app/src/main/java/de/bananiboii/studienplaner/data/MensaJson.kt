package de.bananiboii.studienplaner.data

import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/**
 * Liest und schreibt die Antwort der Supabase-Funktion `mensa`.
 * Felder: `datum`, `angefragt`, `gerichte` (`label`, `name`, `tags`, `preis.bed/gast/stud`,
 * `allergene`, `bilder`), `symbole`, `quelle` und bei leeren Tagen `hinweis`.
 */
internal object MensaJson {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(raw: String): JsonElement = json.parseToJsonElement(raw)

    fun parseDay(obj: JsonObject, requestedDate: String): MensaDay? {
        val dishesElement = obj["gerichte"]
        val dishesArray = dishesElement as? JsonArray
        val note = obj.str("hinweis")
        if (dishesElement != null && dishesArray == null) return null
        if (dishesArray == null && note == null) return null
        val dishes = dishesArray?.mapNotNull { (it as? JsonObject)?.let(::parseDish) }.orEmpty()
        val datum = obj.str("datum")?.takeIf { it.isNotBlank() } ?: requestedDate
        val requested = obj.str("angefragt")?.takeIf { it.isNotBlank() } ?: requestedDate
        return MensaDay(
            date = requestedDate,
            datum = datum,
            requested = requested,
            dishes = dishes,
            note = note?.takeIf { it.isNotBlank() },
            symbols = obj.bool("symbole"),
            source = obj.str("quelle")?.takeIf { it.isNotBlank() },
            loaded = true,
        )
    }

    private fun parseDish(obj: JsonObject): MensaDish? {
        val name = obj.str("name").orEmpty()
        val label = obj.str("label").orEmpty()
        if (name.isBlank() && label.isBlank()) return null
        val priceObj = obj["preis"] as? JsonObject
        val price = MensaPrice(
            bed = priceObj?.str("bed").orEmpty(),
            gast = priceObj?.str("gast").orEmpty(),
            stud = priceObj?.str("stud").orEmpty(),
        )
        val tags = (obj["tags"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.lowercase(Locale.ROOT) }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        val images = (obj["bilder"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        return MensaDish(
            label = label,
            name = name,
            tags = tags,
            price = price,
            allergens = obj.str("allergene").orEmpty(),
            images = images,
        )
    }

    fun encodeDay(day: MensaDay): JsonObject {
        val out = LinkedHashMap<String, JsonElement>()
        out["date"] = JsonPrimitive(day.date)
        out["datum"] = JsonPrimitive(day.datum)
        out["angefragt"] = JsonPrimitive(day.requested)
        out["gerichte"] = JsonArray(day.dishes.map(::encodeDish))
        day.note?.let { out["hinweis"] = JsonPrimitive(it) }
        day.symbols?.let { out["symbole"] = JsonPrimitive(it) }
        day.source?.let { out["quelle"] = JsonPrimitive(it) }
        return JsonObject(out)
    }

    private fun encodeDish(dish: MensaDish): JsonObject {
        val price = LinkedHashMap<String, JsonElement>()
        price["bed"] = JsonPrimitive(dish.price.bed)
        price["gast"] = JsonPrimitive(dish.price.gast)
        price["stud"] = JsonPrimitive(dish.price.stud)
        val out = LinkedHashMap<String, JsonElement>()
        out["label"] = JsonPrimitive(dish.label)
        out["name"] = JsonPrimitive(dish.name)
        out["tags"] = JsonArray(dish.tags.map { JsonPrimitive(it) })
        out["preis"] = JsonObject(price)
        out["allergene"] = JsonPrimitive(dish.allergens)
        out["bilder"] = JsonArray(dish.images.map { JsonPrimitive(it) })
        return JsonObject(out)
    }

    fun decodeDay(obj: JsonObject): MensaDay? {
        val requestedDate = obj.str("date")?.takeIf { it.isNotBlank() } ?: return null
        return parseDay(obj, requestedDate)
    }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim()

    private fun JsonObject.bool(key: String): Boolean? =
        (this[key] as? JsonPrimitive)?.booleanOrNull
}
