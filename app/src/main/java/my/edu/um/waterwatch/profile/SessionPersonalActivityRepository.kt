package my.edu.um.waterwatch.profile

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import my.edu.um.waterwatch.core.firebase.FirebaseSession
import my.edu.um.waterwatch.observe.FirestoreObservationRepository
import my.edu.um.waterwatch.wildlife.FirestoreWildlifeSightingRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The Me tab's data: the signed-in user's own Firestore documents, or what was
 * submitted on this device when nobody who may write is signed in.
 *
 * Switches when the user signs in or out. Clean-ups joined stays null until
 * events are implemented, as in [LocalPersonalActivityRepository].
 */
@Singleton
class SessionPersonalActivityRepository @Inject constructor(
    private val session: FirebaseSession,
    private val observations: FirestoreObservationRepository,
    private val sightings: FirestoreWildlifeSightingRepository,
    private val local: LocalPersonalActivityRepository,
) : PersonalActivityRepository {
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeActivity(): Flow<PersonalActivity> =
        session.observeWriterUid().flatMapLatest { uid ->
            if (uid == null) {
                local.observeActivity()
            } else {
                combine(observations.observeMine(uid), sightings.observeMine(uid)) { observed, seen ->
                    PersonalActivity(observations = observed, wildlifeSightings = seen, cleanUpsJoined = null)
                }
            }
        }
}
