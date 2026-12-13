package my.edu.um.waterwatch.sites.map

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import my.edu.um.waterwatch.core.model.Coordinates
import javax.inject.Inject

/** A point drawn on the map. Not a Firestore model. */
data class MapMarker(
    val id: String,
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int,
    val position: Coordinates,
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
) {
    val selectedMarker: MapMarker? get() = markers.firstOrNull { it.id == selectedMarkerId }
}

/**
 * State holder for the map destination.
 *
 * Markers are temporary demo data. When the site schema exists, load sites
 * from [my.edu.um.waterwatch.sites.SiteRepository] and map them to [MapMarker].
 */
@HiltViewModel
class MapViewModel @Inject constructor() : ViewModel() {
    private val _uiState = MutableStateFlow(MapUiState(markers = DemoMapMarkers.ALL))
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    private var nextRequestId = 0L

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
