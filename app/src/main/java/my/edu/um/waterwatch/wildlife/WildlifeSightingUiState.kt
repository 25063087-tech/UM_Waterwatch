package my.edu.um.waterwatch.wildlife

import androidx.annotation.StringRes
import my.edu.um.waterwatch.core.data.SaveOutcome

/** What to show after a successful submission. */
data class SightingReceipt(
    val localId: String,
    @param:StringRes val speciesNameRes: Int,
    val count: Int,
    val siteName: String,
    val distanceM: Double,
    val offSite: Boolean,
    /** Whether the server has it, it is waiting on the phone, or it is demo-only. */
    val outcome: SaveOutcome,
)

sealed interface WildlifeSubmissionState {
    data object Idle : WildlifeSubmissionState

    data object Submitting : WildlifeSubmissionState

    data class Success(val receipt: SightingReceipt) : WildlifeSubmissionState

    data object Failed : WildlifeSubmissionState
}

/**
 * @property location Imported from the observation page. A sighting needs a
 *   located site, like an observation; an off-site one is allowed but flagged.
 */
data class WildlifeSightingUiState(
    val form: WildlifeSightingForm = WildlifeSightingForm(),
    val location: SharedLocation = SharedLocation.Locating,
    val submission: WildlifeSubmissionState = WildlifeSubmissionState.Idle,
) {
    val hasLocatedSite: Boolean
        get() = location is SharedLocation.Located

    val isSubmitting: Boolean
        get() = submission == WildlifeSubmissionState.Submitting

    val canSubmit: Boolean
        get() = form.isComplete && hasLocatedSite && !isSubmitting
}
