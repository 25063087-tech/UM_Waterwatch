package my.edu.um.waterwatch.observe.model

/*
 * Answer values for the FR2.1 water observation checklist.
 *
 * The seven categories are fixed by FR2.1. Litter amount options (None, Some,
 * A lot) come from FR2.1. The options for colour, clarity and smell are a
 * frontend proposal and must be confirmed with Track 6 before they are mapped
 * to Firestore values. Enum names are not Firestore values. Map them
 * explicitly in the Firestore repository rather than storing `name`.
 */

enum class WaterColour { Clear, Brown, Green, Grey }

enum class WaterClarity { Clear, Cloudy, Murky }

enum class WaterSmell { None, Earthy, Sewage, Chemical }

enum class LitterAmount { None, Some, ALot }

/** Answer for a category that records whether something was seen. */
enum class Presence { Absent, Present }

/**
 * A complete checklist. Every field is answered: an observation is never
 * stored with a category left blank, so "not seen" is distinct from "not checked".
 */
data class WaterChecklist(
    val colour: WaterColour,
    val clarity: WaterClarity,
    val smell: WaterSmell,
    val litter: LitterAmount,
    val oilFilm: Presence,
    val algae: Presence,
    val deadFish: Presence,
)
