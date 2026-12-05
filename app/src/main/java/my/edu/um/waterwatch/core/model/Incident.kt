package my.edu.um.waterwatch.core.model

import java.time.Instant

/**
 * An urgent incident report (FR3.1). Stored at `incidents/{id}`.
 *
 * The reporter creates it with status [IncidentStatus.NEW]. Admins change [status]
 * and [assignedTo] and append to [history] (FR3.2). [photoUrl] is null until the
 * queued upload finishes, so an incident can be reported offline.
 *
 * [reporterUid] must stay hidden from other members. Security rules are per document,
 * so members may read only their own incidents.
 */
data class Incident(
    val id: String,
    val type: IncidentType,
    val position: Coordinates,
    val description: String,
    val reporterUid: String,
    val deviceTime: Instant,
    val status: IncidentStatus = IncidentStatus.NEW,
    val siteId: String? = null,
    val photoUrl: String? = null,
    val assignedTo: IncidentAssignee? = null,
    val history: List<IncidentHistoryEntry> = emptyList(),
    val createdAt: Instant? = null,
    val statusUpdatedAt: Instant? = null,
    val demo: Boolean = false,
)

/**
 * One status change. Firestore cannot put a server timestamp inside an array, so
 * [at] is the admin's device time. The incident's statusUpdatedAt is the server time
 * of the latest change.
 */
data class IncidentHistoryEntry(
    val status: IncidentStatus,
    val byUid: String,
    val at: Instant,
    val assignedTo: IncidentAssignee? = null,
)

enum class IncidentType(override val wire: String) : WireEnum {
    DISCHARGE("discharge"),
    OIL_CHEMICAL_FILM("oil_chemical_film"),
    LITTER_BUILDUP("litter_buildup"),
    BLOCKED_TRASH_TRAP("blocked_trash_trap"),
    DEAD_FISH("dead_fish"),
    ANIMAL_RELEASE("animal_release"),
    OTHER("other"),
}

enum class IncidentStatus(override val wire: String) : WireEnum {
    NEW("new"),
    ASSIGNED("assigned"),
    IN_PROGRESS("in_progress"),
    RESOLVED("resolved"),
}

enum class IncidentAssignee(override val wire: String) : WireEnum {
    WATER_WARRIORS("water_warriors"),
    JPPHB("jpphb"),
}
