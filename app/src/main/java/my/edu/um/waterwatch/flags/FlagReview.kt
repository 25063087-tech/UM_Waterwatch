package my.edu.um.waterwatch.flags

import my.edu.um.waterwatch.core.model.FlagReason
import my.edu.um.waterwatch.core.model.FlagStatus
import my.edu.um.waterwatch.core.model.Observation
import my.edu.um.waterwatch.core.model.ObservationFlag

const val FLAG_NOTE_LIMIT = 500

/** Everything reported about one observation. Admins decide about the observation, not about each flag. */
data class FlagReview(
    val observationId: String,
    /** Null when the observation no longer exists, for example after demo data was replaced. */
    val observation: Observation?,
    /** Oldest first. Never empty. */
    val flags: List<ObservationFlag>,
) {
    /** Open while any flag waits for a decision, otherwise the latest decision. */
    val status: FlagStatus
        get() = if (flags.any { it.status == FlagStatus.OPEN }) {
            FlagStatus.OPEN
        } else {
            flags.maxBy { it.reviews.lastOrNull()?.at ?: java.time.Instant.MIN }.status
        }

    /** What an admin can still choose. A decision can be reversed, and both are kept on record. */
    val choices: List<FlagStatus>
        get() = listOf(FlagStatus.UPHELD, FlagStatus.DISMISSED)
            .filter { it != status && (it != FlagStatus.UPHELD || observation != null) }
}

/** Groups [flags] by observation: the open ones first, then the most recently flagged. */
internal fun groupFlags(flags: List<ObservationFlag>, observations: Map<String, Observation?>): List<FlagReview> {
    // A flag without a server time is still being saved, so it is the newest.
    fun ObservationFlag.time() = createdAt ?: java.time.Instant.MAX
    return flags.distinctBy { it.id }.groupBy { it.observationId }
        .map { (id, group) -> FlagReview(id, observations[id], group.sortedBy { it.time() }) }
        .sortedWith(
            compareByDescending<FlagReview> { it.status == FlagStatus.OPEN }
                .thenByDescending { it.flags.last().time() },
        )
}

/** A flag needs a reason, and "other" needs a note that explains it. */
internal fun isFlagComplete(reason: FlagReason?, note: String): Boolean =
    reason != null && note.trim().length <= FLAG_NOTE_LIMIT && (reason != FlagReason.OTHER || note.isNotBlank())

/** What `observations.flagReason` stores: the admin's own words, or the reasons that were reported. */
internal fun storedFlagReason(review: FlagReview, note: String): String =
    note.trim().ifEmpty { review.flags.map { it.reason.wire }.distinct().joinToString(", ") }.take(FLAG_NOTE_LIMIT)

/** False when another admin decided, or the flag changed, since [shown] was loaded. */
internal fun ObservationFlag.isUnchangedSince(shown: ObservationFlag): Boolean =
    status == shown.status && reviews.size == shown.reviews.size
