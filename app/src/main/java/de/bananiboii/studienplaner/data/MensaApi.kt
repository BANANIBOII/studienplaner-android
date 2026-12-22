package de.bananiboii.studienplaner.data

/** Preise einer Mahlzeit, wie die Supabase-Funktion `mensa` sie liefert. */
data class MensaPrice(
    val bed: String = "",
    val gast: String = "",
    val stud: String = "",
)

/** Ein Gericht aus der Antwort der Supabase-Funktion `mensa`. */
data class MensaDish(
    val label: String = "",
    val name: String = "",
    val tags: List<String> = emptyList(),
    val price: MensaPrice = MensaPrice(),
    val allergens: String = "",
    val images: List<String> = emptyList(),
)

/**
 * Antwort der Supabase-Funktion `mensa` für einen Tag (`?tag=YYYY-MM-DD`).
 * `date` ist der angefragte Tag, `datum` der Tag, den die Funktion tatsächlich geliefert hat.
 */
data class MensaDay(
    val date: String,
    val datum: String = "",
    val requested: String = "",
    val dishes: List<MensaDish> = emptyList(),
    val note: String? = null,
    val symbols: Boolean? = null,
    val source: String? = null,
    val loaded: Boolean = false,
) {
    val matchesDate: Boolean get() = datum.isBlank() || datum == date
}

enum class MensaFailure {
    NO_NETWORK,
    UNAVAILABLE,
    INVALID_RESPONSE,
}

class MensaException(val failure: MensaFailure, cause: Throwable? = null) : Exception(failure.name, cause)

interface MensaApi {
    suspend fun fetchDay(dateIso: String): MensaDay
}
