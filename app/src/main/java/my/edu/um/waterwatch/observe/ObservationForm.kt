package my.edu.um.waterwatch.observe

import my.edu.um.waterwatch.observe.model.LitterAmount
import my.edu.um.waterwatch.observe.model.Presence
import my.edu.um.waterwatch.observe.model.WaterChecklist
import my.edu.um.waterwatch.observe.model.WaterClarity
import my.edu.um.waterwatch.observe.model.WaterColour
import my.edu.um.waterwatch.observe.model.WaterSmell

/** The seven FR2.1 checklist categories, in display order. */
enum class ChecklistField { Colour, Clarity, Smell, Litter, OilFilm, Algae, DeadFish }

/**
 * What the user has entered so far. Checklist answers are null until chosen.
 * The photo and note are optional and never block submission.
 */
data class ObservationForm(
    val colour: WaterColour? = null,
    val clarity: WaterClarity? = null,
    val smell: WaterSmell? = null,
    val litter: LitterAmount? = null,
    val oilFilm: Presence? = null,
    val algae: Presence? = null,
    val deadFish: Presence? = null,
    val photoUri: String? = null,
    val note: String = "",
) {
    /** Required checklist categories that have no answer yet, in display order. */
    val missingFields: List<ChecklistField>
        get() = ChecklistField.entries.filter { answerFor(it) == null }

    val answeredCount: Int
        get() = ChecklistField.entries.size - missingFields.size

    /** The note to store: trimmed, or null when blank. */
    val normalizedNote: String?
        get() = note.trim().takeIf { it.isNotEmpty() }

    fun answerFor(field: ChecklistField): Enum<*>? = when (field) {
        ChecklistField.Colour -> colour
        ChecklistField.Clarity -> clarity
        ChecklistField.Smell -> smell
        ChecklistField.Litter -> litter
        ChecklistField.OilFilm -> oilFilm
        ChecklistField.Algae -> algae
        ChecklistField.DeadFish -> deadFish
    }

    /** Returns the completed checklist, or null if any category is unanswered. */
    fun toChecklistOrNull(): WaterChecklist? {
        return WaterChecklist(
            colour = colour ?: return null,
            clarity = clarity ?: return null,
            smell = smell ?: return null,
            litter = litter ?: return null,
            oilFilm = oilFilm ?: return null,
            algae = algae ?: return null,
            deadFish = deadFish ?: return null,
        )
    }

    companion object {
        const val NOTE_MAX_LENGTH = 500
    }
}
