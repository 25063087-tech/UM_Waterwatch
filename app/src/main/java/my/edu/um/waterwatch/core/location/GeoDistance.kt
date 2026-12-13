package my.edu.um.waterwatch.core.location

import my.edu.um.waterwatch.core.model.Coordinates
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Great-circle distance on a spherical Earth.
 */
object GeoDistance {
    private const val EARTH_RADIUS_METRES = 6_371_000.0
    private const val DEGREES_TO_RADIANS = PI / 180.0

    private fun Double.toRadians(): Double = this * DEGREES_TO_RADIANS

    fun metresBetween(
        from: Coordinates,
        to: Coordinates,
    ): Double {
        val lat1 = from.latitude.toRadians()
        val lat2 = to.latitude.toRadians()
        val deltaLat = lat2 - lat1
        val deltaLon = (to.longitude - from.longitude).toRadians()
        val haversine = sin(deltaLat / 2).pow(2) +
            cos(lat1) * cos(lat2) * sin(deltaLon / 2).pow(2)
        val arc = 2 * atan2(sqrt(haversine), sqrt(1 - haversine))
        return EARTH_RADIUS_METRES * arc
    }
}
