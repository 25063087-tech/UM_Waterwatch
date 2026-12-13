package my.edu.um.waterwatch.core.model

/**
 * A geographic position in degrees.
 *
 * This is a location value used by the app. It is not a Firestore field
 * and it is not Firebase's GeoPoint type.
 */
data class Coordinates(
    val latitude: Double,
    val longitude: Double,
)
