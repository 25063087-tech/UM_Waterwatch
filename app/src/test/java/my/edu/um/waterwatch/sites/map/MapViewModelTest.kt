package my.edu.um.waterwatch.sites.map

import kotlinx.coroutines.test.runTest
import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.sites.DemoSiteRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapViewModelTest {
    private val vm = MapViewModel(DemoSiteRepository())

    @Test
    fun loadedMarkersUseTheSameSiteIdsAsTheLogForm() = runTest {
        vm.refreshSites()
        assertEquals(DemoSiteRepository.DEMO_SITES.map { it.id }, vm.uiState.value.markers.map { it.id })
        assertEquals(DemoSiteRepository.DEMO_SITES.map { it.name }, vm.uiState.value.markers.map { it.siteName })
    }

    @Test
    fun startsWithOnlyTheDemoTestMarker_atTheInitialCentre() {
        val markers = vm.uiState.value.markers

        assertEquals(listOf(DemoMapMarkers.TEST_MARKER), markers)
        assertEquals(MapConfig.INITIAL_CENTER, markers.single().position)
        assertNull(vm.uiState.value.selectedMarker)
        assertNull(vm.uiState.value.cameraRequest)
    }

    @Test
    fun initialCameraSettings_matchTheRequirement() {
        assertEquals(Coordinates(3.1209, 101.6538), MapConfig.INITIAL_CENTER)
        assertEquals(13.0, MapConfig.INITIAL_ZOOM, 0.0)
        assertEquals("https://tiles.openfreemap.org/styles/liberty", MapConfig.STYLE_URL)
    }

    @Test
    fun selectingAMarker_selectsItAndMovesTheCameraToIt() {
        vm.onMarkerSelected(DemoMapMarkers.TEST_MARKER.id)

        val state = vm.uiState.value
        assertEquals(DemoMapMarkers.TEST_MARKER, state.selectedMarker)
        assertEquals(DemoMapMarkers.TEST_MARKER.position, state.cameraRequest?.target)
        assertEquals(MapConfig.FOCUS_ZOOM, state.cameraRequest?.zoom)
    }

    @Test
    fun unknownMarkerId_isIgnored() {
        vm.onMarkerSelected("not-a-marker")

        assertNull(vm.uiState.value.selectedMarker)
        assertNull(vm.uiState.value.cameraRequest)
    }

    @Test
    fun dismissing_clearsTheSelection() {
        vm.onMarkerSelected(DemoMapMarkers.TEST_MARKER.id)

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
