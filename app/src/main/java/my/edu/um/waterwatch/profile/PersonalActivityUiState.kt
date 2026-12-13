package my.edu.um.waterwatch.profile

import my.edu.um.waterwatch.observe.model.WaterChecklist
import java.time.Instant

/**
 * The FR2.3 summary numbers.
 *
 * @property cleanUpsJoined Null when clean-up data is unavailable, so the UI can
 *   say so instead of showing a misleading zero.
 */
data class ActivityStats(
    val observationCount: Int,
    val uniqueSitesVisited: Int,
    val cleanUpsJoined: Int?,
)

/**
 * Calculates the summary from stored activity only.
 *
 * - Observations: every stored water observation. Failed submissions are never stored.
 * - Sites visited: distinct site ids among water observations, so repeat visits count once.
 *   Wildlife sightings are kept out of the FR2.3 numbers.
 * - Clean-ups: passed through unchanged, including null for "unavailable".
 */
fun PersonalActivity.toStats(): ActivityStats = ActivityStats(
    observationCount = observations.size,
    uniqueSitesVisited = observations.map { it.siteId }.distinct().size,
    cleanUpsJoined = cleanUpsJoined,
)

/** Who is signed in. Only [NotSignedIn] exists until authentication is implemented. */
sealed interface ProfileState {
    data object NotSignedIn : ProfileState
}

/**
 * One row of the observation history.
 *
 * @property siteName Null when the site is no longer in the site list.
 */
data class ObservationHistoryItem(
    val localId: String,
    val deviceTime: Instant,
    val siteName: String?,
    val checklist: WaterChecklist,
    val offSite: Boolean,
    val photoUri: String?,
)

data class WildlifeHistoryItem(
    val localId: String,
    val deviceTime: Instant,
    val speciesId: String,
    val count: Int,
    val siteName: String?,
    val photoUri: String?,
)

data class PersonalActivityContent(
    val profile: ProfileState,
    val stats: ActivityStats,
    val observationHistory: List<ObservationHistoryItem>,
    val wildlifeHistory: List<WildlifeHistoryItem>,
)

sealed interface PersonalActivityUiState {
    data object Loading : PersonalActivityUiState

    data object Error : PersonalActivityUiState

    data class Ready(val content: PersonalActivityContent) : PersonalActivityUiState
}
