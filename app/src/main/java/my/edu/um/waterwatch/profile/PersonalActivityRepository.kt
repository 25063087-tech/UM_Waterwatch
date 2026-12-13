package my.edu.um.waterwatch.profile

import kotlinx.coroutines.flow.Flow
import my.edu.um.waterwatch.observe.model.Observation
import my.edu.um.waterwatch.wildlife.model.WildlifeSighting

/**
 * Everything the signed-in user has contributed.
 *
 * @property cleanUpsJoined Number of clean-up events joined, or null when that
 *   data is not available. It is null today: events and participation are not
 *   implemented, and no number is ever invented for it.
 */
data class PersonalActivity(
    val observations: List<Observation>,
    val wildlifeSightings: List<WildlifeSighting>,
    val cleanUpsJoined: Int?,
)

/**
 * Data access for the signed-in user's activity.
 *
 * Track 6 owns the Firestore schema. The Firestore implementation will query
 * the user's own documents. Until then the app binds
 * [LocalPersonalActivityRepository], which reads what was submitted on this device.
 */
interface PersonalActivityRepository {
    /** Emits the current activity and again whenever it changes. */
    fun observeActivity(): Flow<PersonalActivity>
}
