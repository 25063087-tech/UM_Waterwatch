package my.edu.um.waterwatch.profile

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import my.edu.um.waterwatch.observe.InMemoryObservationRepository
import my.edu.um.waterwatch.wildlife.InMemoryWildlifeSightingRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalPersonalActivityRepositoryTest {
    private val observations = InMemoryObservationRepository()
    private val sightings = InMemoryWildlifeSightingRepository()
    private val repository = LocalPersonalActivityRepository(observations, sightings)

    @Test
    fun `starts empty with clean-ups unavailable`() = runTest {
        val activity = repository.observeActivity().first()

        assertTrue(activity.observations.isEmpty())
        assertTrue(activity.wildlifeSightings.isEmpty())
        assertNull(activity.cleanUpsJoined)
    }

    @Test
    fun `reflects stored submissions without duplicating a retried one`() = runTest {
        observations.submit(observation("1", "site-a", 1))
        observations.submit(observation("1", "site-a", 1))
        sightings.submit(sighting("w1", "site-a", 2))

        val activity = repository.observeActivity().first()

        assertEquals(listOf("1"), activity.observations.map { it.localId })
        assertEquals(listOf("w1"), activity.wildlifeSightings.map { it.localId })
    }
}
