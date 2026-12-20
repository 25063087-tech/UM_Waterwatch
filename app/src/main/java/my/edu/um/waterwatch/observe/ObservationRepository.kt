package my.edu.um.waterwatch.observe

import my.edu.um.waterwatch.core.data.SaveOutcome
import my.edu.um.waterwatch.observe.model.Observation

/**
 * Data access for water quality observations.
 *
 * Track 6 owns the Firestore schema. The Firestore implementation will map
 * [Observation] to the published document fields, upload the photo, and let
 * the server assign its own timestamp. Until then the app binds
 * [InMemoryObservationRepository].
 */
interface ObservationRepository {
    /**
     * Stores [observation] and says where it ended up. Throws on failure.
     */
    suspend fun submit(observation: Observation): SaveOutcome
}
