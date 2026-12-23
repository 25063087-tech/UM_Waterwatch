package my.edu.um.waterwatch.sites.map

import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.core.model.WaterBody
import my.edu.um.waterwatch.core.model.WaterBodyType

/**
 * A water body drawn on the map (FR4.1). Not a Firestore model.
 *
 * @property points For a lake, a closed ring (the last point equals the first).
 *   For a stream, a line from one end to the other.
 */
data class MapOutline(
    val id: String,
    val type: WaterBodyType,
    val points: List<Coordinates>,
)

private const val MIN_LAKE_POINTS = 3
private const val MIN_STREAM_POINTS = 2

/**
 * The outline to draw, or null when there is not enough of it to draw: a lake needs
 * at least 3 distinct points and a stream at least 2. Missing outlines are normal
 * (streams are not traced yet), so they are skipped rather than treated as errors.
 */
internal fun WaterBody.toMapOutlineOrNull(): MapOutline? = when (type) {
    WaterBodyType.LAKE -> {
        val ring = outline.dropLastWhile { outline.size > 1 && it == outline.first() }
        if (ring.distinct().size < MIN_LAKE_POINTS) null else MapOutline(id, type, ring + ring.first())
    }
    WaterBodyType.STREAM ->
        if (outline.distinct().size < MIN_STREAM_POINTS) null else MapOutline(id, type, outline)
}
