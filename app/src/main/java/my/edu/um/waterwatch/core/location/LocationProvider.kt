package my.edu.um.waterwatch.core.location

import my.edu.um.waterwatch.core.model.Coordinates

/**
 * Reads the device location.
 *
 * The platform location client, permission flow, and Play services dependency
 * are intentionally not included in this skeleton.
 */
interface LocationProvider {
    /**
     * Returns the latest fix, or null when permission or a fix is unavailable.
     */
    suspend fun currentLocation(): Coordinates?
}
