package my.edu.um.waterwatch.sites.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import my.edu.um.waterwatch.core.model.Coordinates
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.location.LocationComponentActivationOptions
import org.maplibre.android.location.engine.LocationEngineRequest
import org.maplibre.android.location.modes.CameraMode
import org.maplibre.android.location.modes.RenderMode
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

private const val MARKER_SOURCE_ID = "waterwatch-markers"
private const val MARKER_LAYER_ID = "waterwatch-markers-layer"
private const val MARKER_ID_PROPERTY = "id"

/** One update a second while the map is visible. Quality is set by [HighAccuracyLocationEngine]. */
private val USER_LOCATION_REQUEST = LocationEngineRequest.Builder(1_000L)
    .setPriority(LocationEngineRequest.PRIORITY_HIGH_ACCURACY)
    .setFastestInterval(1_000L)
    .build()

fun Coordinates.toLatLng(): LatLng = LatLng(latitude, longitude)

/** Animates the camera to [target]. A null [zoom] keeps the current zoom. Reusable for sites and directions. */
fun MapLibreMap.animateCameraTo(
    target: Coordinates,
    zoom: Double? = null,
    durationMs: Int = MapConfig.CAMERA_ANIMATION_MS,
) {
    val update = if (zoom == null) {
        CameraUpdateFactory.newLatLng(target.toLatLng())
    } else {
        CameraUpdateFactory.newLatLngZoom(target.toLatLng(), zoom)
    }
    animateCamera(update, durationMs)
}

/** Keeps the MapView's saved state across tab switches, rotation and process death. */
private class MapSavedState(var bundle: Bundle?) {
    var liveMapView: MapView? = null

    fun snapshot(): Bundle? = liveMapView?.let { view -> Bundle().also(view::onSaveInstanceState) } ?: bundle

    companion object {
        val Saver = Saver<MapSavedState, Bundle>(
            save = { it.snapshot() },
            restore = { MapSavedState(it) },
        )
    }
}

/**
 * Embeds a MapLibre [MapView] in Compose.
 *
 * The view gets every lifecycle callback from the host lifecycle and is
 * destroyed when it leaves composition, for example when the user switches tab.
 */
@Composable
fun MapLibreMap(
    markers: List<MapMarker>,
    markerColour: androidx.compose.ui.graphics.Color,
    cameraRequest: CameraRequest?,
    onCameraRequestHandled: (CameraRequest) -> Unit,
    onMarkerClick: (String) -> Unit,
    onMapClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val savedState = rememberSaveable(saver = MapSavedState.Saver) { MapSavedState(null) }
    val currentOnMarkerClick by rememberUpdatedState(onMarkerClick)
    val currentOnMapClick by rememberUpdatedState(onMapClick)
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }

    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context).apply {
            onCreate(savedState.bundle)
            savedState.liveMapView = this
            getMapAsync { mapLibreMap ->
                if (savedState.bundle == null) {
                    mapLibreMap.cameraPosition = CameraPosition.Builder()
                        .target(MapConfig.INITIAL_CENTER.toLatLng())
                        .zoom(MapConfig.INITIAL_ZOOM)
                        .build()
                }
                mapLibreMap.addOnMapClickListener { point ->
                    val screenPoint = mapLibreMap.projection.toScreenLocation(point)
                    val markerId = mapLibreMap.queryRenderedFeatures(screenPoint, MARKER_LAYER_ID)
                        .firstNotNullOfOrNull { it.getStringProperty(MARKER_ID_PROPERTY) }
                    if (markerId != null) currentOnMarkerClick(markerId) else currentOnMapClick()
                    markerId != null
                }
                mapLibreMap.setStyle(Style.Builder().fromUri(MapConfig.STYLE_URL)) { loaded ->
                    addMarkerLayer(loaded, markerColour.toArgb())
                    enableUserLocationIfPermitted(context, mapLibreMap, loaded)
                    style = loaded
                }
                map = mapLibreMap
            }
        }
    }

    DisposableEffect(lifecycle, mapView) {
        val controller = MapViewLifecycleController(
            object : MapViewLifecycleController.Callbacks {
                override fun onStart() = mapView.onStart()

                override fun onResume() = mapView.onResume()

                override fun onPause() = mapView.onPause()

                override fun onStop() = mapView.onStop()

                override fun onDestroy() = mapView.onDestroy()
            },
        )
        val observer = LifecycleEventObserver { _, _ -> controller.moveTo(lifecycle.currentState) }
        val memoryCallbacks = object : ComponentCallbacks2 {
            override fun onTrimMemory(level: Int) {
                @Suppress("DEPRECATION")
                if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) mapView.onLowMemory()
            }

            override fun onConfigurationChanged(newConfig: Configuration) = Unit

            @Deprecated("Deprecated in Java")
            override fun onLowMemory() = mapView.onLowMemory()
        }
        lifecycle.addObserver(observer)
        context.applicationContext.registerComponentCallbacks(memoryCallbacks)

        onDispose {
            context.applicationContext.unregisterComponentCallbacks(memoryCallbacks)
            lifecycle.removeObserver(observer)
            savedState.bundle = savedState.snapshot()
            savedState.liveMapView = null
            map = null
            style = null
            controller.moveTo(androidx.lifecycle.Lifecycle.State.DESTROYED)
        }
    }

    LaunchedEffect(style, markers) {
        style?.let { updateMarkers(it, markers) }
    }

    LaunchedEffect(map, cameraRequest) {
        val readyMap = map ?: return@LaunchedEffect
        val request = cameraRequest ?: return@LaunchedEffect
        readyMap.animateCameraTo(request.target, request.zoom)
        onCameraRequestHandled(request)
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier.semantics { this.contentDescription = contentDescription },
    )
}

private fun addMarkerLayer(style: Style, colour: Int) {
    if (style.getSource(MARKER_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(MARKER_SOURCE_ID))
    }
    if (style.getLayer(MARKER_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(MARKER_LAYER_ID, MARKER_SOURCE_ID).withProperties(
                circleRadius(10f),
                circleColor(colour),
                circleStrokeColor(Color.WHITE),
                circleStrokeWidth(3f),
            ),
        )
    }
}

private fun updateMarkers(style: Style, markers: List<MapMarker>) {
    val features = markers.map { marker ->
        Feature.fromGeometry(Point.fromLngLat(marker.position.longitude, marker.position.latitude)).apply {
            addStringProperty(MARKER_ID_PROPERTY, marker.id)
        }
    }
    style.getSourceAs<GeoJsonSource>(MARKER_SOURCE_ID)?.setGeoJson(FeatureCollection.fromFeatures(features))
}

/**
 * Shows the user's position only if location permission was already granted,
 * for example from the Log tab. The map never asks for permission itself.
 */
@SuppressLint("MissingPermission") // Checked immediately before use.
private fun enableUserLocationIfPermitted(
    context: Context,
    map: MapLibreMap,
    style: Style,
) {
    val granted = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
    if (!granted) return
    try {
        map.locationComponent.apply {
            activateLocationComponent(
                LocationComponentActivationOptions.Builder(context, style)
                    .locationEngine(HighAccuracyLocationEngine(context))
                    .locationEngineRequest(USER_LOCATION_REQUEST)
                    .build(),
            )
            isLocationComponentEnabled = true
            cameraMode = CameraMode.NONE
            renderMode = RenderMode.NORMAL
        }
    } catch (_: SecurityException) {
        // Permission was revoked between the check and activation: show the map without location.
    }
}
