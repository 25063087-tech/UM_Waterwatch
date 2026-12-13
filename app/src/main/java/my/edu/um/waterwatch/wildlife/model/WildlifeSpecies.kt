package my.edu.um.waterwatch.wildlife.model

import androidx.annotation.StringRes
import my.edu.um.waterwatch.R

/** Which drawn picture a species tile shows. The picture is decorative; the name is always shown. */
enum class SpeciesIllustration { Bird, Fish, Turtle, Frog, Lizard, Snake, Insect, Mammal, Unknown }

/**
 * One option the user can pick in the wildlife sighting form.
 *
 * @property id Stable identifier stored with a sighting. It is a local value,
 *   not a Firestore value: map it explicitly once Track 6 publishes the schema.
 */
data class WildlifeSpecies(
    val id: String,
    @param:StringRes val nameRes: Int,
    val illustration: SpeciesIllustration,
)

/**
 * The species options shown in the wildlife sighting form. This is the ONLY
 * place the list is defined.
 *
 * TEMPORARY DEMO DATA. The project has no approved UM species list yet, so
 * these are broad animal groups for testing the flow. They are not a verified
 * record of wildlife found at UM. Replace [species] with the official list
 * (and set [IS_DEMO] to false) when it is supplied.
 */
object WildlifeSpeciesCatalog {
    const val IS_DEMO: Boolean = true

    val species: List<WildlifeSpecies> = listOf(
        WildlifeSpecies("demo_bird", R.string.species_demo_bird, SpeciesIllustration.Bird),
        WildlifeSpecies("demo_fish", R.string.species_demo_fish, SpeciesIllustration.Fish),
        WildlifeSpecies("demo_turtle", R.string.species_demo_turtle, SpeciesIllustration.Turtle),
        WildlifeSpecies("demo_frog", R.string.species_demo_frog, SpeciesIllustration.Frog),
        WildlifeSpecies("demo_lizard", R.string.species_demo_lizard, SpeciesIllustration.Lizard),
        WildlifeSpecies("demo_snake", R.string.species_demo_snake, SpeciesIllustration.Snake),
        WildlifeSpecies("demo_insect", R.string.species_demo_insect, SpeciesIllustration.Insect),
        WildlifeSpecies("demo_mammal", R.string.species_demo_mammal, SpeciesIllustration.Mammal),
        WildlifeSpecies("demo_other", R.string.species_demo_other, SpeciesIllustration.Unknown),
    )

    fun byId(id: String): WildlifeSpecies? = species.firstOrNull { it.id == id }
}
