package my.edu.um.waterwatch.core.location

import my.edu.um.waterwatch.core.model.Coordinates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class OffSitePolicyTest {
    @Test
    fun identicalPoints_haveZeroDistance_andAreOnSite() {
        val point = Coordinates(latitude = 3.1209, longitude = 101.6538)
        val distance = GeoDistance.metresBetween(point, point)

        assertEquals(0.0, distance, 0.001)
        assertFalse(OffSitePolicy.isOffSite(distance))
    }

    @Test
    fun oneDegreeOfLongitudeAtTheEquator_isAboutOneHundredElevenKilometres() {
        val distance = GeoDistance.metresBetween(
            Coordinates(latitude = 0.0, longitude = 0.0),
            Coordinates(latitude = 0.0, longitude = 1.0),
        )

        assertEquals(111_195.0, distance, 1.0)
    }

    @Test
    fun exactlyOneHundredMetres_isOnSite() {
        assertFalse(OffSitePolicy.isOffSite(OffSitePolicy.THRESHOLD_METRES))
    }

    @Test
    fun beyondOneHundredMetres_isOffSite() {
        val deltaDegrees = 150.0 / 6_371_000.0 * (180.0 / PI)
        val distance = GeoDistance.metresBetween(
            Coordinates(latitude = 0.0, longitude = 0.0),
            Coordinates(latitude = deltaDegrees, longitude = 0.0),
        )

        assertTrue(distance > OffSitePolicy.THRESHOLD_METRES)
        assertTrue(OffSitePolicy.isOffSite(distance))
    }

    @Test
    fun nearestSite_picksTheCloserCandidate() {
        val origin = Coordinates(latitude = 0.0, longitude = 0.0)
        val near = Coordinates(latitude = 0.0004, longitude = 0.0)
        val far = Coordinates(latitude = 0.01, longitude = 0.0)

        val nearest = nearestSite(
            origin = origin,
            sites = listOf(far, near),
            positionOf = { it },
        )

        assertEquals(near, nearest)
    }

    @Test
    fun nearestSite_returnsNullWhenThereAreNoSites() {
        val nearest = nearestSite(
            origin = Coordinates(latitude = 0.0, longitude = 0.0),
            sites = emptyList<Coordinates>(),
            positionOf = { it },
        )

        assertNull(nearest)
    }
}
