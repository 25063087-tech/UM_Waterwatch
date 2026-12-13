package my.edu.um.waterwatch.profile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ActivityStatsTest {
    @Test
    fun `empty activity gives zero counts and unavailable clean-ups`() {
        val stats = PersonalActivity(emptyList(), emptyList(), cleanUpsJoined = null).toStats()

        assertEquals(0, stats.observationCount)
        assertEquals(0, stats.uniqueSitesVisited)
        assertNull(stats.cleanUpsJoined)
    }

    @Test
    fun `repeat visits to a site count once`() {
        val activity = PersonalActivity(
            observations = listOf(
                observation("1", "site-a", 1),
                observation("2", "site-a", 2),
                observation("3", "site-b", 3),
                observation("4", "site-a", 4),
            ),
            wildlifeSightings = emptyList(),
            cleanUpsJoined = null,
        )

        val stats = activity.toStats()

        assertEquals(4, stats.observationCount)
        assertEquals(2, stats.uniqueSitesVisited)
    }

    @Test
    fun `wildlife sightings are not counted as observations or site visits`() {
        val activity = PersonalActivity(
            observations = listOf(observation("1", "site-a", 1)),
            wildlifeSightings = listOf(sighting("w1", "site-b", 2), sighting("w2", "site-c", 3)),
            cleanUpsJoined = null,
        )

        val stats = activity.toStats()

        assertEquals(1, stats.observationCount)
        assertEquals(1, stats.uniqueSitesVisited)
    }

    @Test
    fun `clean-up count is passed through when known`() {
        assertEquals(3, PersonalActivity(emptyList(), emptyList(), cleanUpsJoined = 3).toStats().cleanUpsJoined)
    }
}
