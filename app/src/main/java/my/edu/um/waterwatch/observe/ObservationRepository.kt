package my.edu.um.waterwatch.observe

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
     * Stores [observation]. Returns normally on success and throws on failure.
     */
    suspend fun submit(observation: Observation)
}
