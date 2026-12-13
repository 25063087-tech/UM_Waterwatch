package my.edu.um.waterwatch.wildlife

import my.edu.um.waterwatch.core.model.Sighting
import my.edu.um.waterwatch.core.model.Species
import my.edu.um.waterwatch.core.model.wireValueOf
import my.edu.um.waterwatch.wildlife.model.SightingLocation
import my.edu.um.waterwatch.wildlife.model.WildlifeSighting
import my.edu.um.waterwatch.wildlife.model.WildlifeSpeciesCatalog

/*
 * Converts between the sighting form and schema v1 (core/model). The form's
 * species ids carry a "demo_" prefix while the list is temporary; the stored
 * value is the same group without it (agreed 2026-12-13).
 */

private const val DEMO_PREFIX = "demo_"

/** The stored species for a form species id. Throws for an id the schema does not know. */
fun storedSpecies(speciesId: String): Species =
    wireValueOf<Species>(speciesId.removePrefix(DEMO_PREFIX))
        ?: throw IllegalArgumentException("Species $speciesId has no stored value in the schema")

/** The form species id for a stored species, or the catalogue's "other" if it has none. */
fun formSpeciesId(species: Species): String {
    val ids = WildlifeSpeciesCatalog.species.map { it.id }
    return ids.firstOrNull { it.removePrefix(DEMO_PREFIX) == species.wire }
        ?: ids.first { it.removePrefix(DEMO_PREFIX) == Species.OTHER.wire }
}

/** The document for [sighting] by [uid]. localId becomes the document id (NFR2). */
fun WildlifeSighting.toStored(uid: String): Sighting = Sighting(
    id = localId,
    siteId = location.siteId,
    uid = uid,
    species = storedSpecies(speciesId),
    count = count,
    deviceTime = deviceTime,
    position = location.userLocation,
    photoUrl = null,
)

/**
 * The Me tab's view of a stored sighting. Returns null for a sighting saved without
 * a position, which the form never creates. Sightings do not store the distance or
 * off-site flag (schema v1), and the Me tab does not show them, so they read as 0
 * and false.
 */
fun Sighting.toForm(): WildlifeSighting? {
    val position = position ?: return null
    return WildlifeSighting(
        localId = id,
        speciesId = formSpeciesId(species),
        count = count,
        photoUri = photoUrl,
        location = SightingLocation(
            siteId = siteId,
            userLocation = position,
            distanceFromSiteM = 0.0,
            offSiteFlag = false,
        ),
        deviceTime = deviceTime,
    )
}
