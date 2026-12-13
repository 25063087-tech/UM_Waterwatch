package my.edu.um.waterwatch.sites.map

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import my.edu.um.waterwatch.R
import my.edu.um.waterwatch.core.ui.theme.WaterWatchTheme

@Composable
fun MapScreen(
    modifier: Modifier = Modifier,
    viewModel: MapViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Box(modifier = modifier.fillMaxSize()) {
        MapLibreMap(
            markers = state.markers,
            markerColour = MaterialTheme.colorScheme.primary,
            cameraRequest = state.cameraRequest,
            onCameraRequestHandled = viewModel::onCameraRequestHandled,
            onMarkerClick = viewModel::onMarkerSelected,
            onMapClick = viewModel::onMarkerDismissed,
            contentDescription = stringResource(R.string.map_title),
            modifier = Modifier.fillMaxSize(),
        )
        MapOverlay(
            selectedMarker = state.selectedMarker,
            onRecenter = viewModel::onRecenterRequested,
            onDismissMarker = viewModel::onMarkerDismissed,
        )
    }
}

/** Controls drawn over the map. Kept separate so it can be previewed without a MapView. */
@Composable
private fun MapOverlay(
    selectedMarker: MapMarker?,
    onRecenter: () -> Unit,
    onDismissMarker: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                // Bottom inset keeps MapLibre's logo and attribution button (OpenStreetMap credit) visible.
                .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 48.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SmallFloatingActionButton(onClick = onRecenter) {
                Icon(Icons.Filled.Home, contentDescription = stringResource(R.string.map_recenter))
            }
            if (selectedMarker != null) MarkerCard(selectedMarker, onDismissMarker)
        }
    }
}

@Composable
private fun MarkerCard(marker: MapMarker, onDismiss: () -> Unit) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Filled.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(stringResource(marker.titleRes), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(marker.descriptionRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.map_coordinates, marker.position.latitude, marker.position.longitude),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.map_close_marker))
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MapOverlayPreview() {
    WaterWatchTheme {
        MapOverlay(selectedMarker = DemoMapMarkers.TEST_MARKER, onRecenter = {}, onDismissMarker = {})
    }
}
