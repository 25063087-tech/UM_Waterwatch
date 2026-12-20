package my.edu.um.waterwatch.observe

import kotlinx.coroutines.test.runTest
import my.edu.um.waterwatch.core.data.SaveOutcome
import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.observe.model.LitterAmount
import my.edu.um.waterwatch.observe.model.Observation
import my.edu.um.waterwatch.observe.model.Presence
import my.edu.um.waterwatch.observe.model.WaterChecklist
import my.edu.um.waterwatch.observe.model.WaterClarity
import my.edu.um.waterwatch.observe.model.WaterColour
import my.edu.um.waterwatch.observe.model.WaterSmell
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class InMemoryObservationRepositoryTest {
    private fun observation(id: String) = Observation(
        localId = id,
        siteId = "demo-a",
        checklist = WaterChecklist(
            WaterColour.Clear,
            WaterClarity.Clear,
            WaterSmell.None,
            LitterAmount.None,
            Presence.Absent,
            Presence.Absent,
            Presence.Absent,
        ),
        userLocation = Coordinates(0.0, 0.0),
        distanceFromSiteM = 12.0,
        offSiteFlag = false,
        deviceTime = Instant.EPOCH,
        note = null,
        photoUri = null,
    )

    @Test
    fun demoStorage_neverClaimsTheServerHasIt() = runTest {
        assertEquals(SaveOutcome.DEMO_ONLY, InMemoryObservationRepository().submit(observation("a")))
    }

    @Test
    fun storesSubmissions_andResubmittingTheSameLocalIdKeepsOneCopy() = runTest {
        val repository = InMemoryObservationRepository()

        repository.submit(observation("a"))
        repository.submit(observation("b"))
        repository.submit(observation("a"))

        assertEquals(listOf("a", "b"), repository.submitted().map { it.localId })
    }
}
