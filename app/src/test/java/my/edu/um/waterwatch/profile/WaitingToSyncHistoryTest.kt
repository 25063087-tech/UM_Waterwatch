package my.edu.um.waterwatch.profile

import org.junit.Assert.assertEquals
import org.junit.Test

/** NFR2: the Me tab marks each record the server has not received yet. */
class WaitingToSyncHistoryTest {
    @Test
    fun eachObservationRowShowsWhetherItIsStillWaiting() {
        val activity = PersonalActivity(
            observations = listOf(
                observation("synced", "site-a", 1),
                observation("waiting", "site-a", 2).copy(waitingToSync = true),
            ),
            wildlifeSightings = emptyList(),
            cleanUpsJoined = null,
        )

        val rows = activity.toContent(siteNames = emptyMap()).observationHistory

        assertEquals(mapOf("waiting" to true, "synced" to false), rows.associate { it.localId to it.waitingToSync })
    }

    @Test
    fun eachSightingRowShowsWhetherItIsStillWaiting() {
        val activity = PersonalActivity(
            observations = emptyList(),
            wildlifeSightings = listOf(
                sighting("synced", "site-a", 1),
                sighting("waiting", "site-a", 2).copy(waitingToSync = true),
            ),
            cleanUpsJoined = null,
        )

        val rows = activity.toContent(siteNames = emptyMap()).wildlifeHistory

        assertEquals(mapOf("waiting" to true, "synced" to false), rows.associate { it.localId to it.waitingToSync })
    }

    @Test
    fun waitingRecordsStillCountTowardTheSummary() {
        val activity = PersonalActivity(
            observations = listOf(observation("waiting", "site-a", 1).copy(waitingToSync = true)),
            wildlifeSightings = emptyList(),
            cleanUpsJoined = null,
        )

        assertEquals(1, activity.toStats().observationCount)
    }
}
