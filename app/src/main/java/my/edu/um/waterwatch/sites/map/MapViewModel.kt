package my.edu.um.waterwatch.sites.map

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.CancellationException
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.sites.SiteRepository
import javax.inject.Inject

/** A point drawn on the map. Not a Firestore model. */
data class MapMarker(
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int,
    val position: Coordinates,
    val siteName: String? = null,
)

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
    val selectedMarkerId: String? = null,
    val cameraRequest: CameraRequest? = null,
    val sitesUnavailable: Boolean = false,
) {
    val selectedMarker: MapMarker? get() = markers.firstOrNull { it.id == selectedMarkerId }
}

/**
 * State holder for the map destination.
 *
 * The original test marker remains visible until the session site list loads.
 */
@HiltViewModel
class MapViewModel @Inject constructor(private val sites: SiteRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(MapUiState(markers = DemoMapMarkers.ALL))
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    private var nextRequestId = 0L

    suspend fun refreshSites() {
        try {
            val markers = sites.getSites().map { site ->
                MapMarker(
                    id = site.id,
                    titleRes = R.string.map_test_marker_title,
                    descriptionRes = R.string.map_test_marker_description,
                    position = site.position,
                    siteName = site.name,
                )
            }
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
