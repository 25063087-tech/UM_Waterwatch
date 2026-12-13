package my.edu.um.waterwatch.wildlife

import kotlinx.coroutines.test.runTest
import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.wildlife.model.SightingLocation
import my.edu.um.waterwatch.wildlife.model.WildlifeSighting
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class InMemoryWildlifeSightingRepositoryTest {
    private fun sighting(id: String, count: Int = 1) = WildlifeSighting(
        localId = id,
        speciesId = "demo_bird",
        count = count,
        photoUri = null,
        location = SightingLocation("site", Coordinates(0.0, 0.0), 10.0, false),
        deviceTime = Instant.EPOCH,
    )

    @Test
    fun storesSightings_inOrder() = runTest {
        val repo = InMemoryWildlifeSightingRepository()
        repo.submit(sighting("a"))
        repo.submit(sighting("b"))
        assertEquals(listOf("a", "b"), repo.submitted().map { it.localId })
    }

    @Test
    fun sameLocalIdTwice_keepsOneCopy() = runTest {
        val repo = InMemoryWildlifeSightingRepository()
        repo.submit(sighting("a", count = 1))
        repo.submit(sighting("a", count = 2))
        assertEquals(1, repo.submitted().size)
        assertEquals(2, repo.submitted().single().count)
    }
}
