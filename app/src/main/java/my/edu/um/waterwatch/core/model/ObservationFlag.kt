package my.edu.um.waterwatch.core.model

import java.time.Instant

/**
 * One person's report that an observation is wrong or unsuitable (FR6.2). Stored at
 * `observationFlags/{observationId}_{reporterUid}`, so nobody can flag the same
 * observation twice, even offline.
 *
 * The observation itself is never changed by a flag. Admins decide, and each decision is
 * added to [reviews]; [status] is the latest one. Members read only their own flags.
 */
data class ObservationFlag(
    val observationId: String,
    val reporterUid: String,
    val reason: FlagReason,
    val note: String? = null,
    val status: FlagStatus = FlagStatus.OPEN,
    val reviews: List<FlagDecision> = emptyList(),
    val createdAt: Instant? = null,
    val reviewedAt: Instant? = null,
    val demo: Boolean = false,
) {
    val id: String get() = "${observationId}_$reporterUid"
}

/** One admin decision. As in incident history, [at] is the admin's device time. */
data class FlagDecision(
    val status: FlagStatus,
    val byUid: String,
    val at: Instant,
    val note: String? = null,
)

enum class FlagReason(override val wire: String) : WireEnum {
    /** The answers do not match what was there. */
    INCORRECT("incorrect"),
    WRONG_PLACE("wrong_place"),

    /** An unsuitable photo or note. */
    INAPPROPRIATE("inappropriate"),

    /** Needs a note. */
    OTHER("other"),
}

enum class FlagStatus(override val wire: String) : WireEnum {
    OPEN("open"),

    /** The flag was right: the observation is left out of conditions, charts and photos. */
    UPHELD("upheld"),

    /** The observation is fine and stays. */
    DISMISSED("dismissed"),
}
