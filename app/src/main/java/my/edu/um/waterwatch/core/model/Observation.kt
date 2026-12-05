package my.edu.um.waterwatch.core.model

import java.time.Instant

/**
 * One water observation from the picture checklist (FR2.1). Stored at `observations/{id}`.
 *
 * The app generates [id] on the device before the first write, so a retried write
 * replaces itself instead of creating a duplicate (NFR2).
 *
 * [createdAt] is stamped by the server and is null until the record has synced.
 * Sort records that have not synced yet by [deviceTime].
 *
 * [distanceFromSiteM] is measured from [position] to the chosen site. [offSiteFlag]
 * is true when that distance is over 100 m (see core/location/OffSitePolicy).
 * Admins set [flagged] (FR6.2); flagged observations are left out of site conditions
 * and charts.
 */
data class Observation(
    val id: String,
    val siteId: String,
    val uid: String,
    val colour: WaterColour,
    val clarity: WaterClarity,
    val smell: WaterSmell,
    val litter: LitterLevel,
    val position: Coordinates,
    val distanceFromSiteM: Double,
    val offSiteFlag: Boolean,
    val deviceTime: Instant,
    val film: Boolean = false,
    val algae: Boolean = false,
    val deadFish: Boolean = false,
    val photoUrl: String? = null,
    val note: String? = null,
    val createdAt: Instant? = null,
    val flagged: Boolean = false,
    val flagReason: String? = null,
    val demo: Boolean = false,
)

/**
 * Water colour tile. [unusual] marks the colours that count toward Watch in
 * proposal section 6.3.
 */
enum class WaterColour(override val wire: String, val unusual: Boolean) : WireEnum {
    CLEAR("clear", unusual = false),
    GREEN("green", unusual = false),
    BROWN("brown", unusual = false),
    GREY_BLACK("grey_black", unusual = true),
    OTHER("other", unusual = true),
}

enum class WaterClarity(override val wire: String) : WireEnum {
    CLEAR("clear"),
    SLIGHTLY_MURKY("slightly_murky"),
    MURKY("murky"),
}

/** Smell tile. [bad] marks the answer that counts toward Watch in proposal section 6.3. */
enum class WaterSmell(override val wire: String, val bad: Boolean) : WireEnum {
    NONE("none", bad = false),
    SLIGHT("slight", bad = false),
    BAD("bad", bad = true),
}

enum class LitterLevel(override val wire: String) : WireEnum {
    NONE("none"),
    SOME("some"),
    A_LOT("alot"),
}
