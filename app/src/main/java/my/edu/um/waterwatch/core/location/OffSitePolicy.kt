package my.edu.um.waterwatch.core.location

/**
 * Rule for flagging an observation that was recorded away from its site.
 *
 * A distance of exactly [THRESHOLD_METRES] stays on site. Anything farther is off site.
 */
object OffSitePolicy {
    const val THRESHOLD_METRES = 100.0

    fun isOffSite(distanceMetres: Double): Boolean = distanceMetres > THRESHOLD_METRES
}
