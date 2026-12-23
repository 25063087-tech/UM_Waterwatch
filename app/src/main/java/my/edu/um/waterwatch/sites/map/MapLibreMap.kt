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
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.model.Coordinates
import my.edu.um.waterwatch.core.model.SiteCondition
import my.edu.um.waterwatch.core.model.WaterBodyType
import my.edu.um.waterwatch.core.ui.components.badgeColour
import my.edu.um.waterwatch.core.ui.components.labelRes
import my.edu.um.waterwatch.core.ui.theme.Ink
import my.edu.um.waterwatch.core.ui.theme.LakeBlue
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
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.textAnchor
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.PropertyFactory.textFont
import org.maplibre.android.style.layers.PropertyFactory.textHaloColor
import org.maplibre.android.style.layers.PropertyFactory.textHaloWidth
import org.maplibre.android.style.layers.PropertyFactory.textOffset
import org.maplibre.android.style.layers.PropertyFactory.textSize
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory.fillColor
import org.maplibre.android.style.layers.PropertyFactory.fillOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineOpacity
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Polygon
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point

private const val MARKER_SOURCE_ID = "waterwatch-markers"
private const val MARKER_LAYER_ID = "waterwatch-markers-layer"
private const val LABEL_LAYER_ID = "waterwatch-marker-labels"
private const val CONDITION_PROPERTY = "condition"
private const val LABEL_PROPERTY = "label"

/** A font the OpenFreeMap Liberty style serves glyphs for. */
private const val LABEL_FONT = "Noto Sans Regular"

/** Pin labels sit on the light map tiles in both themes, so they use the theme's dark ink. */
private val LABEL_TEXT_COLOUR = Ink.toArgb()

private const val OUTLINE_SOURCE_ID = "waterwatch-water-bodies"
private const val OUTLINE_FILL_LAYER_ID = "waterwatch-water-body-fill"
private const val OUTLINE_LINE_LAYER_ID = "waterwatch-water-body-line"
private val OUTLINE_COLOUR = LakeBlue.toArgb()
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
    outlines: List<MapOutline>,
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
                    val markerId = mapLibreMap.queryRenderedFeatures(screenPoint, MARKER_LAYER_ID, LABEL_LAYER_ID)
                        .firstNotNullOfOrNull { it.getStringProperty(MARKER_ID_PROPERTY) }
                    if (markerId != null) currentOnMarkerClick(markerId) else currentOnMapClick()
                    markerId != null
                }
                mapLibreMap.setStyle(Style.Builder().fromUri(MapConfig.STYLE_URL)) { loaded ->
                    addMarkerLayers(loaded)
                    addOutlineLayers(loaded)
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
        style?.let { updateMarkers(it, markers) { marker -> context.pinLabel(marker) } }
    }

    LaunchedEffect(style, outlines) {
        style?.let { updateOutlines(it, outlines) }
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

/** "Site name: Condition", so a pin never relies on colour alone (FR4.1, accessibility). */
private fun Context.pinLabel(marker: MapMarker): String =
    getString(R.string.map_pin_label, marker.siteName, getString(marker.condition.labelRes()))

/** Each condition's colour from Track 5's palette, matched on the feature's stored condition value. */
private fun conditionColourExpression(): Expression = Expression.match(
    Expression.get(CONDITION_PROPERTY),
    Expression.color(SiteCondition.NO_DATA.badgeColour().toArgb()),
    *SiteCondition.entries.map { Expression.stop(it.wire, Expression.color(it.badgeColour().toArgb())) }.toTypedArray(),
)

private fun addMarkerLayers(style: Style) {
    if (style.getSource(MARKER_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(MARKER_SOURCE_ID))
    }
    if (style.getLayer(MARKER_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(MARKER_LAYER_ID, MARKER_SOURCE_ID).withProperties(
                circleRadius(10f),
                circleColor(conditionColourExpression()),
                circleStrokeColor(Color.WHITE),
                circleStrokeWidth(3f),
            ),
        )
    }
    if (style.getLayer(LABEL_LAYER_ID) == null) {
        style.addLayer(
            SymbolLayer(LABEL_LAYER_ID, MARKER_SOURCE_ID).withProperties(
                textField(Expression.get(LABEL_PROPERTY)),
                textFont(arrayOf(LABEL_FONT)),
                textSize(12f),
                textAnchor(Property.TEXT_ANCHOR_TOP),
                textOffset(arrayOf(0f, 1.1f)),
                textColor(LABEL_TEXT_COLOUR),
                textHaloColor(Color.WHITE),
                textHaloWidth(1.5f),
            ),
        )
    }
}

/**
 * Lakes as a light fill with a border, streams as a line. Added below the pins so a
 * pin is never hidden by an outline. Must run after [addMarkerLayers].
 */
private fun addOutlineLayers(style: Style) {
    if (style.getSource(OUTLINE_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(OUTLINE_SOURCE_ID))
    }
    if (style.getLayer(OUTLINE_FILL_LAYER_ID) == null) {
        style.addLayerBelow(
            FillLayer(OUTLINE_FILL_LAYER_ID, OUTLINE_SOURCE_ID)
                .withFilter(Expression.eq(Expression.geometryType(), Expression.literal("Polygon")))
                .withProperties(fillColor(OUTLINE_COLOUR), fillOpacity(0.15f)),
            MARKER_LAYER_ID,
        )
    }
    if (style.getLayer(OUTLINE_LINE_LAYER_ID) == null) {
        style.addLayerBelow(
            LineLayer(OUTLINE_LINE_LAYER_ID, OUTLINE_SOURCE_ID).withProperties(
                lineColor(OUTLINE_COLOUR),
                lineWidth(3f),
                lineOpacity(0.8f),
            ),
            MARKER_LAYER_ID,
        )
    }
}

private fun updateOutlines(style: Style, outlines: List<MapOutline>) {
    val features = outlines.map { outline ->
        val points = outline.points.map { Point.fromLngLat(it.longitude, it.latitude) }
        val geometry = when (outline.type) {
            WaterBodyType.LAKE -> Polygon.fromLngLats(listOf(points))
            WaterBodyType.STREAM -> LineString.fromLngLats(points)
        }
        Feature.fromGeometry(geometry)
    }
    style.getSourceAs<GeoJsonSource>(OUTLINE_SOURCE_ID)?.setGeoJson(FeatureCollection.fromFeatures(features))
}

private fun updateMarkers(style: Style, markers: List<MapMarker>, labelOf: (MapMarker) -> String) {
    val features = markers.map { marker ->
        Feature.fromGeometry(Point.fromLngLat(marker.position.longitude, marker.position.latitude)).apply {
            addStringProperty(MARKER_ID_PROPERTY, marker.id)
            addStringProperty(CONDITION_PROPERTY, marker.condition.wire)
            addStringProperty(LABEL_PROPERTY, labelOf(marker))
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
