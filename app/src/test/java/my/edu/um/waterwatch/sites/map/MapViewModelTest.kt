package my.edu.um.waterwatch.sites.map

import kotlinx.coroutines.test.runTest
import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.core.model.SiteCondition
import my.edu.um.waterwatch.core.model.WaterBody
import my.edu.um.waterwatch.core.model.WaterBodyType
import my.edu.um.waterwatch.sites.DemoSiteRepository
import my.edu.um.waterwatch.sites.ObservationSite
import my.edu.um.waterwatch.sites.SiteRepository
import my.edu.um.waterwatch.sites.WaterBodyRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapViewModelTest {
    private val scoredSites = listOf(
        ObservationSite("good-site", "Good site", Coordinates(3.1, 101.6), SiteCondition.GOOD),
        ObservationSite("watch-site", "Watch site", Coordinates(3.2, 101.7), SiteCondition.WATCH),
        ObservationSite("concern-site", "Concern site", Coordinates(3.3, 101.8), SiteCondition.CONCERN),
        ObservationSite("unscored-site", "Unscored site", Coordinates(3.4, 101.9)),
    )
    private val sites = FakeSiteRepository(scoredSites)
    private val waterBodies = FakeWaterBodyRepository()
    private val vm = MapViewModel(sites, waterBodies)

    @Test
    fun startsEmpty_untilTheSitesLoad() {
        val state = vm.uiState.value

        assertTrue(state.markers.isEmpty())
        assertFalse(state.sitesUnavailable)
        assertNull(state.selectedMarker)
        assertNull(state.cameraRequest)
    }

    @Test
    fun eachPinCarriesItsSitesNamePositionAndCondition() = runTest {
        vm.refreshSites()

        val markers = vm.uiState.value.markers
        assertEquals(scoredSites.map { it.id }, markers.map { it.id })
        assertEquals(scoredSites.map { it.name }, markers.map { it.siteName })
        assertEquals(scoredSites.map { it.position }, markers.map { it.position })
        assertEquals(
            listOf(SiteCondition.GOOD, SiteCondition.WATCH, SiteCondition.CONCERN, SiteCondition.NO_DATA),
            markers.map { it.condition },
        )
    }

    @Test
    fun demoSites_useTheLogFormsIds_andAreNeverGivenAnInventedCondition() = runTest {
        val demoVm = MapViewModel(DemoSiteRepository(), FakeWaterBodyRepository())

        demoVm.refreshSites()

        val markers = demoVm.uiState.value.markers
        assertEquals(DemoSiteRepository.DEMO_SITES.map { it.id }, markers.map { it.id })
        assertTrue(markers.all { it.condition == SiteCondition.NO_DATA })
    }

    @Test
    fun failedLoad_showsSitesUnavailable_andRetryRecovers() = runTest {
        sites.failure = IllegalStateException("offline")
        vm.refreshSites()
        assertTrue(vm.uiState.value.sitesUnavailable)
        assertTrue(vm.uiState.value.markers.isEmpty())

        sites.failure = null
        vm.refreshSites()
        assertFalse(vm.uiState.value.sitesUnavailable)
        assertEquals(scoredSites.size, vm.uiState.value.markers.size)
    }

    @Test
    fun reloading_keepsTheSelection_whileTheSiteStillExists() = runTest {
        vm.refreshSites()
        vm.onMarkerSelected("watch-site")

        sites.sites = scoredSites.map { if (it.id == "watch-site") it.copy(condition = SiteCondition.CONCERN) else it }
        vm.refreshSites()
        assertEquals(SiteCondition.CONCERN, vm.uiState.value.selectedMarker?.condition)

        sites.sites = scoredSites.filter { it.id != "watch-site" }
        vm.refreshSites()
        assertNull(vm.uiState.value.selectedMarker)
    }

    @Test
    fun outlines_loadWithThePins_andUndrawableOnesAreSkipped() = runTest {
        waterBodies.bodies = listOf(
            WaterBody("lake", "Lake", WaterBodyType.LAKE, listOf(Coordinates(0.0, 0.0), Coordinates(0.0, 1.0), Coordinates(1.0, 1.0))),
            WaterBody("untraced", "Untraced stream", WaterBodyType.STREAM),
        )

        vm.refreshSites()

        assertEquals(listOf("lake"), vm.uiState.value.outlines.map { it.id })
        assertEquals(scoredSites.size, vm.uiState.value.markers.size)
    }

    @Test
    fun outlineFailure_neverHidesThePins() = runTest {
        waterBodies.failure = IllegalStateException("offline")

        vm.refreshSites()

        assertTrue(vm.uiState.value.outlines.isEmpty())
        assertEquals(scoredSites.size, vm.uiState.value.markers.size)
        assertFalse(vm.uiState.value.sitesUnavailable)
    }

    @Test
    fun initialCameraSettings_matchTheRequirement() {
        assertEquals(Coordinates(3.1209, 101.6538), MapConfig.INITIAL_CENTER)
        assertEquals(13.0, MapConfig.INITIAL_ZOOM, 0.0)
        assertEquals("https://tiles.openfreemap.org/styles/liberty", MapConfig.STYLE_URL)
    }

    @Test
    fun selectingAMarker_selectsItAndMovesTheCameraToIt() = runTest {
        vm.refreshSites()

        vm.onMarkerSelected("concern-site")

        val state = vm.uiState.value
        assertEquals("concern-site", state.selectedMarker?.id)
        assertEquals(Coordinates(3.3, 101.8), state.cameraRequest?.target)
        assertEquals(MapConfig.FOCUS_ZOOM, state.cameraRequest?.zoom)
    }

    @Test
    fun unknownMarkerId_isIgnored() = runTest {
        vm.refreshSites()

        vm.onMarkerSelected("not-a-marker")

        assertNull(vm.uiState.value.selectedMarker)
        assertNull(vm.uiState.value.cameraRequest)
    }

    @Test
    fun dismissing_clearsTheSelection() = runTest {
        vm.refreshSites()
        vm.onMarkerSelected("good-site")

        vm.onMarkerDismissed()

        assertNull(vm.uiState.value.selectedMarker)
    }

    @Test
    fun recenter_requestsTheInitialPosition_andRepeatedRequestsAreDistinct() {
        vm.onRecenterRequested()
        val first = vm.uiState.value.cameraRequest!!
        vm.onRecenterRequested()
        val second = vm.uiState.value.cameraRequest!!

        assertEquals(MapConfig.INITIAL_CENTER, first.target)
        assertEquals(MapConfig.INITIAL_ZOOM, first.zoom)
        assertNotEquals(first, second)
    }

    @Test
    fun handledRequest_isCleared_butANewerOneIsKept() {
        vm.moveCameraTo(Coordinates(1.0, 2.0))
        val old = vm.uiState.value.cameraRequest!!
        vm.moveCameraTo(Coordinates(3.0, 4.0), zoom = 15.0)
        val newer = vm.uiState.value.cameraRequest!!

        vm.onCameraRequestHandled(old)
        assertEquals(newer, vm.uiState.value.cameraRequest)

        vm.onCameraRequestHandled(newer)
        assertNull(vm.uiState.value.cameraRequest)
        assertTrue(newer.zoom == 15.0 && old.zoom == null)
    }
}

private class FakeWaterBodyRepository(var bodies: List<WaterBody> = emptyList()) : WaterBodyRepository {
    var failure: Exception? = null

    override suspend fun getWaterBodies(): List<WaterBody> {
        failure?.let { throw it }
        return bodies
    }
}

private class FakeSiteRepository(var sites: List<ObservationSite>) : SiteRepository {
    var failure: Exception? = null

    override suspend fun getSites(): List<ObservationSite> {
        failure?.let { throw it }
        return sites
    }
}
