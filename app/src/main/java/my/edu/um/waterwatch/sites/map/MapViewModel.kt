package my.edu.um.waterwatch.sites.map

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CancellationException
import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.core.model.SiteCondition
import my.edu.um.waterwatch.sites.ObservationSite
import my.edu.um.waterwatch.sites.SiteRepository
import my.edu.um.waterwatch.sites.WaterBodyRepository
import javax.inject.Inject

/**
 * A site pin on the map. Not a Firestore model.
 *
 * @property id The site id, the same one the Log form and the site page use.
 * @property condition Shown as the pin colour plus a text label (FR4.1).
 */
data class MapMarker(
    val id: String,
    val siteName: String,
    val position: Coordinates,
    val condition: SiteCondition,
)

internal fun ObservationSite.toMapMarker(): MapMarker =
    MapMarker(id = id, siteName = name, position = position, condition = condition)

/**
 * A one-off request to move the camera. [id] makes two requests for the same
 * target distinct, so tapping "back to start" twice moves the camera twice.
 */
data class CameraRequest(
    val target: Coordinates,
    val zoom: Double?,
    val id: Long,
)

data class MapUiState(
    val markers: List<MapMarker> = emptyList(),
    val outlines: List<MapOutline> = emptyList(),
    val selectedMarkerId: String? = null,
    val cameraRequest: CameraRequest? = null,
    val sitesUnavailable: Boolean = false,
) {
    val selectedMarker: MapMarker? get() = markers.firstOrNull { it.id == selectedMarkerId }
}

/**
 * State holder for the map destination.
 *
 * Pins are the sites from [SiteRepository]: Firestore for a signed-in UM user, the
 * demo sites otherwise. The map is empty until they load. Water-body outlines from
 * [WaterBodyRepository] are drawn under the pins when they exist.
 */
@HiltViewModel
class MapViewModel @Inject constructor(
    private val sites: SiteRepository,
    private val waterBodies: WaterBodyRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(MapUiState())
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    private var nextRequestId = 0L

    /** Loads the pins and the outlines. An outline failure never hides the pins. */
    suspend fun refreshSites() {
        loadSites()
        loadOutlines()
    }

    private suspend fun loadOutlines() {
        val outlines = try {
            waterBodies.getWaterBodies().mapNotNull { it.toMapOutlineOrNull() }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // Outlines are context only; the pins and Browse sites still work without them.
            emptyList()
        }
        _uiState.update { it.copy(outlines = outlines) }
    }

    private suspend fun loadSites() {
        try {
            val markers = sites.getSitesWithConditions().map(ObservationSite::toMapMarker)
            _uiState.update { state ->
                state.copy(
                    markers = markers,
                    selectedMarkerId = state.selectedMarkerId?.takeIf { id -> markers.any { it.id == id } },
                    sitesUnavailable = false,
                )
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            _uiState.update { it.copy(markers = emptyList(), selectedMarkerId = null, sitesUnavailable = true) }
        }
    }

    fun onMarkerSelected(markerId: String) {
        val marker = _uiState.value.markers.firstOrNull { it.id == markerId } ?: return
        _uiState.update { it.copy(selectedMarkerId = marker.id) }
        moveCameraTo(marker.position, MapConfig.FOCUS_ZOOM)
    }

    fun onMarkerDismissed() {
        _uiState.update { it.copy(selectedMarkerId = null) }
    }

    fun onRecenterRequested() {
        moveCameraTo(MapConfig.INITIAL_CENTER, MapConfig.INITIAL_ZOOM)
    }

    /** Asks the map to animate to [target]. Pass null [zoom] to keep the current zoom. */
    fun moveCameraTo(target: Coordinates, zoom: Double? = null) {
        _uiState.update { it.copy(cameraRequest = CameraRequest(target, zoom, nextRequestId++)) }
    }

    /** Called by the map once it has started the animation for [request]. */
    fun onCameraRequestHandled(request: CameraRequest) {
        _uiState.update { if (it.cameraRequest == request) it.copy(cameraRequest = null) else it }
    }
}
