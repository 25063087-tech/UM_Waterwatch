package my.edu.um.waterwatch.core.location

import my.edu.um.waterwatch.core.model.Coordinates

/**
 * Picks the site closest to [origin].
 *
 * The site type is generic so this helper does not depend on a Firestore
 * document shape. [positionOf] supplies each candidate's coordinates.
 * Equal distances keep the earlier candidate. An empty collection returns null.
 */
fun <T> nearestSite(
    origin: Coordinates,
    sites: Iterable<T>,
    positionOf: (T) -> Coordinates,
): T? {
    return sites.minByOrNull { site ->
        GeoDistance.metresBetween(origin, positionOf(site))
    }
}
