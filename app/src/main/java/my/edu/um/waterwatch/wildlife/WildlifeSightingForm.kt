package my.edu.um.waterwatch.wildlife

import my.edu.um.waterwatch.wildlife.model.WildlifeSpecies
import my.edu.um.waterwatch.wildlife.model.WildlifeSpeciesCatalog

/** Required parts of the form, in display order. */
enum class WildlifeField { Species, Count }

/**
 * What the user has entered so far.
 *
 * The count is kept as typed so the field can be briefly empty while editing;
 * [count] is null whenever the text is not a whole number from 1 to [MAX_COUNT].
 */
data class WildlifeSightingForm(
    val speciesId: String? = null,
    val countText: String = DEFAULT_COUNT.toString(),
    val photoUri: String? = null,
) {
    val species: WildlifeSpecies?
        get() = speciesId?.let(WildlifeSpeciesCatalog::byId)

    val count: Int?
        get() = parseCount(countText)

    val missingFields: List<WildlifeField>
        get() = buildList {
            if (species == null) add(WildlifeField.Species)
            if (count == null) add(WildlifeField.Count)
        }

    val isComplete: Boolean
        get() = missingFields.isEmpty()

    companion object {
        const val DEFAULT_COUNT = 1
        const val MAX_COUNT = 9_999
        const val MAX_COUNT_DIGITS = 4

        /** A whole number from 1 to [MAX_COUNT] written with digits only, or null. */
        fun parseCount(text: String): Int? {
            if (text.isEmpty() || text.length > MAX_COUNT_DIGITS || !text.all { it in '0'..'9' }) return null
            return text.toInt().takeIf { it in 1..MAX_COUNT }
        }

        /** Keeps only ASCII digits and at most [MAX_COUNT_DIGITS] of them. */
        fun sanitizeCountInput(text: String): String =
            text.filter { it in '0'..'9' }.take(MAX_COUNT_DIGITS)
    }
}
