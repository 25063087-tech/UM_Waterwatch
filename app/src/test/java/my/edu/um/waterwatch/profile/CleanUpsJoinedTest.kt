package my.edu.um.waterwatch.profile

import org.junit.Assert.assertEquals
import org.junit.Test

/** FR2.3: "Clean-ups joined" counts the clean-up events the user registered for. */
class CleanUpsJoinedTest {
    private val cleanUps = setOf("cleanup-dec", "cleanup-jan")

    @Test
    fun noRegistrations_isZero() {
        assertEquals(0, countCleanUpsJoined(emptyList(), cleanUps))
    }

    @Test
    fun eachRegisteredCleanUpCounts() {
        assertEquals(2, countCleanUpsJoined(listOf("cleanup-dec", "cleanup-jan"), cleanUps))
    }

    @Test
    fun talksAndMonitoringSessions_doNotCount() {
        assertEquals(1, countCleanUpsJoined(listOf("cleanup-dec", "talk-1", "monitoring-1"), cleanUps))
    }

    @Test
    fun aRegistrationForAnEventThatNoLongerExists_doesNotCount() {
        assertEquals(0, countCleanUpsJoined(listOf("deleted-event"), cleanUps))
    }

    @Test
    fun theSameEventIsCountedOnce() {
        assertEquals(1, countCleanUpsJoined(listOf("cleanup-dec", "cleanup-dec"), cleanUps))
    }
}
