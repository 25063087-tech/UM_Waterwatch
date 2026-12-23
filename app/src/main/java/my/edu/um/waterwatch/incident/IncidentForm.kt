package my.edu.um.waterwatch.incident

import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.core.model.Incident
import my.edu.um.waterwatch.core.model.IncidentAssignee
import my.edu.um.waterwatch.core.model.IncidentHistoryEntry
import my.edu.um.waterwatch.core.model.IncidentStatus
import my.edu.um.waterwatch.core.model.IncidentType
import my.edu.um.waterwatch.core.model.UserRole
import my.edu.um.waterwatch.observe.rankSitesByDistance
import my.edu.um.waterwatch.sites.ObservationSite
import java.time.Instant
import java.util.UUID

internal const val DESCRIPTION_LIMIT = 2_000

internal data class IncidentForm(
    val id: String = UUID.randomUUID().toString(),
    val type: IncidentType? = null,
    val position: Coordinates? = null,
    val photoUri: String? = null,
    val description: String = "",
) {
    val ready: Boolean
        get() = type != null && position != null && position.latitude in -90.0..90.0 &&
            position.longitude in -180.0..180.0 && description.isNotBlank() &&
            description.length <= DESCRIPTION_LIMIT

    fun report(uid: String, time: Instant, sites: List<ObservationSite> = emptyList()): Incident {
        require(ready && uid.isNotBlank())
        val fix = requireNotNull(position)
        val nearest = rankSitesByDistance(fix, sites).firstOrNull()
        return Incident(
            id = id,
            type = requireNotNull(type),
            position = fix,
            siteId = nearest?.takeUnless { it.isOffSite }?.site?.id,
            description = description.trim(),
            reporterUid = uid,
            deviceTime = time,
            history = listOf(IncidentHistoryEntry(IncidentStatus.NEW, uid, time)),
        )
    }
}

internal fun isIncidentAdmin(role: String?) = role == UserRole.ADMIN.wire

// Firestore's disk cache can outlive an account. Only a server-backed admin
// snapshot may expose another person's report.
internal fun Incident.visibleTo(uid: String, admin: Boolean, cached: Boolean) =
    reporterUid == uid || (admin && !cached)

/** The assignment is chosen once. The same team owns all subsequent steps. */
internal fun Incident.nextEntry(
    actor: String,
    role: String?,
    team: IncidentAssignee,
    time: Instant,
): IncidentHistoryEntry {
    require(actor.isNotBlank() && isIncidentAdmin(role))
    val next = when (status) {
        IncidentStatus.NEW -> IncidentStatus.ASSIGNED
        IncidentStatus.ASSIGNED -> IncidentStatus.IN_PROGRESS
        IncidentStatus.IN_PROGRESS -> IncidentStatus.RESOLVED
        IncidentStatus.RESOLVED -> error("Already resolved")
    }
    require(if (status == IncidentStatus.NEW) assignedTo == null else assignedTo == team)
    return IncidentHistoryEntry(next, actor, time, team)
}
