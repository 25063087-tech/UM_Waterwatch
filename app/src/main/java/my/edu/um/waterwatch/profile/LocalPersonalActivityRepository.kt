package my.edu.um.waterwatch.profile

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import my.edu.um.waterwatch.observe.InMemoryObservationRepository
import my.edu.um.waterwatch.wildlife.InMemoryWildlifeSightingRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * TEMPORARY. Activity submitted on this device during the current session.
 *
 * There is no sign-in yet, so there is no user id: everything stored by the
 * in-memory repositories is treated as this user's. It reuses that storage
 * rather than keeping a copy. Clean-up participation is unavailable, so it is
 * reported as null, not zero.
 */
@Singleton
class LocalPersonalActivityRepository @Inject constructor(
    private val observations: InMemoryObservationRepository,
    private val wildlifeSightings: InMemoryWildlifeSightingRepository,
) : PersonalActivityRepository {
    override fun observeActivity(): Flow<PersonalActivity> = combine(
        observations.observeSubmitted(),
        wildlifeSightings.observeSubmitted(),
    ) { observed, sightings ->
        PersonalActivity(
            observations = observed,
            wildlifeSightings = sightings,
            cleanUpsJoined = null,
        )
    }
}
