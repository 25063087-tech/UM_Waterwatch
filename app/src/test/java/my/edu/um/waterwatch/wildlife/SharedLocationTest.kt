package my.edu.um.waterwatch.wildlife

import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.observe.LocationStatus
import my.edu.um.waterwatch.observe.ObservationUiState
import my.edu.um.waterwatch.observe.SiteOption
import my.edu.um.waterwatch.sites.ObservationSite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The sighting must get exactly the observation page's location and verification result. */
class SharedLocationTest {
    private val fix = Coordinates(3.12, 101.65)
    private val site = ObservationSite("s1", "Site 1", Coordinates(3.121, 101.65))

    private fun located(distanceM: Double) = ObservationUiState(
        locationStatus = LocationStatus.Available(fix),
        siteOptions = listOf(SiteOption(site, distanceM)),
        selectedSiteId = "s1",
    )

    @Test
    fun observationWithin100m_isVerifiedForTheSighting() {
        val shared = located(distanceM = 60.0).toSharedLocation() as SharedLocation.Located
        assertEquals(site, shared.site)
        assertEquals(fix, shared.userLocation)
        assertEquals(60.0, shared.distanceM, 0.0)
        assertFalse(shared.isOffSite)
    }

    @Test
    fun observationOffSite_isOffSiteForTheSighting() {
        val shared = located(distanceM = 450.0).toSharedLocation() as SharedLocation.Located
        assertTrue(shared.isOffSite)
    }

    @Test
    fun verificationMatchesTheObservationAtTheBoundary() {
        listOf(99.9, 100.0, 100.1).forEach { distance ->
            val observation = located(distance)
            val shared = observation.toSharedLocation() as SharedLocation.Located
            assertEquals("at $distance m", observation.selectedSite!!.isOffSite, shared.isOffSite)
        }
    }

    @Test
    fun observationLocating_isLocating() {
        assertEquals(SharedLocation.Locating, ObservationUiState(locationStatus = LocationStatus.Locating).toSharedLocation())
    }

    @Test
    fun observationWithoutUsableLocation_isMissing() {
        listOf(LocationStatus.PermissionDenied, LocationStatus.Unavailable, LocationStatus.SiteNotFound).forEach {
            assertEquals(SharedLocation.Missing, ObservationUiState(locationStatus = it).toSharedLocation())
        }
        // A fix but no selected site.
        assertEquals(SharedLocation.Missing, ObservationUiState(locationStatus = LocationStatus.Available(fix)).toSharedLocation())
    }
}
