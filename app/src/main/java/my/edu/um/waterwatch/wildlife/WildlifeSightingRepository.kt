package my.edu.um.waterwatch.wildlife

import my.edu.um.waterwatch.core.data.SaveOutcome
import my.edu.um.waterwatch.wildlife.model.WildlifeSighting

/**
 * Data access for wildlife sightings.
 *
 * Track 6 owns the Firestore schema. The Firestore implementation will map
 * [WildlifeSighting] to the published fields and upload the photo. Until then
 * the app binds [InMemoryWildlifeSightingRepository].
 */
interface WildlifeSightingRepository {
    /** Stores [sighting] and says where it ended up. Throws on failure. */
    suspend fun submit(sighting: WildlifeSighting): SaveOutcome
}
