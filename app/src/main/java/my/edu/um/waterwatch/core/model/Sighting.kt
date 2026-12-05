package my.edu.um.waterwatch.core.model

import java.time.Instant

/**
 * A wildlife sighting (FR2.2). Stored at `sightings/{id}`.
 *
 * Like an observation, it carries a device-generated [id], a server [createdAt] and
 * the [deviceTime]. [position] is optional because a sighting is tied to a site.
 */
data class Sighting(
    val id: String,
    val siteId: String,
    val uid: String,
    val species: Species,
    val count: Int,
    val deviceTime: Instant,
    val position: Coordinates? = null,
    val photoUrl: String? = null,
    val createdAt: Instant? = null,
    val demo: Boolean = false,
)

enum class Species(override val wire: String) : WireEnum {
    BIRD("bird"),
    MONITOR_LIZARD("monitor_lizard"),
    TURTLE("turtle"),
    FISH("fish"),
    OTHER("other"),
}
